package com.gearbox.service;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import com.gearbox.model.GearboxParameter;


/**
 * PDFParserService v4 — Complete rewrite based on real PDF analysis.
 *
 * VERIFIED APPROACH (tested against Component_No_Report_5803623WX861837.pdf):
 *
 * PDFBox extracts lines like:
 *   "30 | Dowel Pin1 Maximum force | 6 kN | 5.231293 |"
 *   "150| Torque value (RI Shaft Bolt-1) | 4.05 to 4.95 kg-m | 0.0 |"
 *   "70 | Torque Value_Bolt1 | | 2.45 |"        (empty spec)
 *   "370| Leak Value | | |"                      (empty actual)
 *
 * Strategy:
 *  1. Split every pipe-containing line on "|"
 *  2. Scan each cell for a TARGET_FITMENT match (longest match wins)
 *  3. The NEXT non-empty cell = spec, the ONE AFTER = actual
 *  4. Deduplication: first occurrence of each parameter name wins
 *
 * Also handles PDFBox spaced-character rendering (some PDF headers):
 *  "D o w e l  P i n 1" -> collapse spaces -> "Dowel Pin1"
 */
public class PDFParserService {

    // ── 45 Target fitment names (exact from Python code) ───────────
    public static final List<String> TARGET_FITMENTS = Arrays.asList(
        "Dowel Pin1 Maximum force",
        "Drive shaft Bearing Maximum force",
        "Drive shaft Bearing Maximum displacement",
        "CS Bearing Maximum force",
        "CS Bearing Maximum displacement",
        "Dowel Pin2 Maximum force",
        "Dowel Pin2 Maximum displacement",
        "Drive Shaft Circlip groove measurment",
        "Drive Shaft Circlip thickness measurmant",
        "Drive Shaft Circlip groove(Thickness)",
        "Counter Shaft Circlip groove (Thickness)",
        "Drive Shaft Circlip thickness verification",
        "Counter Shaft Circlip thickness verification",
        "Drive Shaft Inner Race Circlip (Thickness)",
        "Torque Value_Bolt1",
        "Torque Value_Bolt2",
        "Torque Value_Bolt3",
        "Torque Value_Bolt4",
        "Controlled diemension measured value",
        "Torque Value (RI Shaft Bolt-1)",
        "Torque Value (RI Shaft Bolt-2)",
        "Torque Value (Pivot Pin-1 Bolt-1)",
        "Torque value (Pivot Pin-1 Bolt-2)",
        "Torque Value (Pivot Pin-2 Bolt-1)",
        "Torque value (Pivot Pin-2 Bolt-2)",
        "LH RAM Max Displacemet",
        "RH RAM Max Displacemet",
        "Not accessible Bolt1",
        "Torque Value_Bolt5",
        "Torque Value_Bolt6",
        "Torque Value_Bolt7",
        "Torque Value_Bolt8",
        "Torque Value_Bolt9",
        "Torque Value_Bolt10",
        "Torque Value_Bolt11",
        "Torque Value_Bolt12",
        "Torque Value_Bolt13",
        "Torque Value_Bolt14",
        "Torque Value_Bolt15",
        "Torque Value_Bolt16",
        "Torqueing values (pivot pins-1)",
        "Torqueing values(pivot pins-2)",
        "Hex Bolt Torque values",
        "Top cover Verification",
        "Leak Value"
    );

    // lowercase → canonical map
    private static final Map<String, String> LOWER_MAP = new LinkedHashMap<>();
    static {
        for (String f : TARGET_FITMENTS)
            LOWER_MAP.put(f.toLowerCase().trim(), f);
    }

    // ════════════════════════════════════════════════════════════════
    //  PUBLIC API
    // ════════════════════════════════════════════════════════════════

    /**
     * Extract raw text from all PDF pages.
     * setSortByPosition(true) preserves column order so pipes stay on correct lines.
     */
    public String extractRawText(File pdfFile) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdfFile);) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            stripper.setLineSeparator("\n");
            return stripper.getText(document);
        }
    }

    /**
     * Extract gearbox/assembly number.
     * Priority: filename → "GearBox Assembly No" label in text → part-number pattern
     */
    public String extractGearboxNumber(String rawText, String fileName) {
        // 1. Try filename first (most reliable: "Component_No_Report_5803623WX861837_...")
        if (fileName != null && !fileName.isBlank()) {
            String fn = fileName.toUpperCase().replaceAll("\\.PDF$", "");
            // Pattern: digits + UPPER_LETTERS + digits e.g. 5803623WX861837
            Matcher m = Pattern.compile("(\\d{3,}[A-Z]{1,6}\\d{3,})").matcher(fn);
            if (m.find()) return m.group(1);
            // Pattern: LETTERS + long_digits e.g. BDS0101300820235578
            Matcher m2 = Pattern.compile("([A-Z]{2,5}\\d{8,})").matcher(fn);
            if (m2.find()) return m2.group(1);
        }

        // 2. Look for "GearBox Assembly No. : 5803623WX861837" in text
        //    (may be spaced: "G e a r B o x A s s e m b l y N o ." -> collapse)
        String collapsed = collapseSpacedChars(rawText);
        Pattern gbPat = Pattern.compile(
            "(?i)(?:gearbox|assembly|component)\\s*(?:assembly\\s*)?no[.:\\s]+([A-Z0-9]{8,})",
            Pattern.CASE_INSENSITIVE);
        Matcher gbM = gbPat.matcher(collapsed);
        if (gbM.find()) return gbM.group(1).trim().toUpperCase();

        // 3. Also scan raw text for "Assembly Number | 5803623WX861837" style lines
        for (String line : rawText.split("\n")) {
            if (line.toLowerCase().contains("assembly number") && line.contains("|")) {
                String[] parts = line.split("\\|");
                for (String p : parts) {
                    String t = p.trim();
                    if (t.matches("[0-9]{5,}[A-Z]{1,6}[0-9]{5,}")) return t;
                }
            }
            // "5803623WX861837" on its own
            Matcher directM = Pattern.compile("\\b(\\d{5,}[A-Z]{1,6}\\d{5,})\\b").matcher(line);
            if (directM.find()) return directM.group(1);
        }

        return "UNKNOWN-" + System.currentTimeMillis();
    }

    /**
     * Main parsing entry point.
     * Returns deduplicated list of GearboxParameter for all TARGET_FITMENTS found.
     *
     * ALGORITHM (verified against real PDF):
     * For each line containing "|":
     *   Split on "|" → cells
     *   For each cell: check if it matches a TARGET_FITMENT (longest match wins)
     *   If matched: next cell = spec, cell after that = actual, cell before = STN
     */
    public List<GearboxParameter> parseParameters(String rawText) {
        Map<String, GearboxParameter> result = new LinkedHashMap<>();
        String[] lines = rawText.split("\n");

        for (String rawLine : lines) {
            if (!rawLine.contains("|")) continue;

            // Collapse any spaced characters: "D o w e l" → "Dowel"
            String line = collapseSpacedLine(rawLine);

            // Split on | and keep all cells (including empty ones to preserve positions)
            String[] rawParts = line.split("\\|", -1);

            // Build indexed list of trimmed cells
            List<String> cells = new ArrayList<>();
            for (String p : rawParts) cells.add(p.trim());

            // Scan each cell for a fitment match
            for (int ci = 0; ci < cells.size(); ci++) {
                String cell = cells.get(ci);
                String canonical = findBestMatch(cell);
                if (canonical == null) continue;
                if (result.containsKey(canonical)) continue; // dedup: first wins

                // Found! Now extract STN (cell before), spec (next), actual (next+1)
                String stn    = (ci > 0)          ? cleanStn(cells.get(ci - 1)) : "";
                String spec   = nextNonEmpty(cells, ci + 1);
                String actual = nextNonEmpty(cells, ci + 2);

                // Special case: if spec looks like an actual value (no range) and
                // actual is empty, treat spec as actual and spec as empty
                if (!spec.isEmpty() && actual.isEmpty() && !spec.toLowerCase().contains("to")
                        && !spec.isEmpty() && isNumericValue(spec)
                        && !isRangeSpec(spec)) {
                    actual = spec;
                    spec = "";
                }

                result.put(canonical, new GearboxParameter(stn, canonical, spec, actual));
                break; // one fitment per line
            }
        }

        return new ArrayList<>(result.values());
    }

    /** Full pipeline: PDF file → map with gearboxNumber + parameters */
    @SuppressWarnings("unchecked")
    public Map<String, Object> fullParse(File pdfFile) throws IOException {
        String raw      = extractRawText(pdfFile);
        String gbNumber = extractGearboxNumber(raw, pdfFile.getName());
        List<GearboxParameter> params = parseParameters(raw);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("rawText",       raw);
        out.put("gearboxNumber", gbNumber);
        out.put("parameters",    params);
        return out;
    }

    // ════════════════════════════════════════════════════════════════
    //  HELPERS
    // ════════════════════════════════════════════════════════════════

    /**
     * Find the best (longest) matching fitment name within a cell.
     * Uses exact lowercase comparison after normalising whitespace.
     */
    private String findBestMatch(String cell) {
        if (cell == null || cell.length() < 4) return null;
        String lower = normaliseWS(cell).toLowerCase();

        // Exact match first
        String exact = LOWER_MAP.get(lower);
        if (exact != null) return exact;

        // Contains match (for cells with extra trailing chars)
        String best = null;
        int bestLen = 0;
        for (Map.Entry<String, String> e : LOWER_MAP.entrySet()) {
            if (lower.contains(e.getKey()) && e.getKey().length() > bestLen) {
                best    = e.getValue();
                bestLen = e.getKey().length();
            }
        }
        return best;
    }

    /** Get the next non-empty cell from position start onwards */
    private String nextNonEmpty(List<String> cells, int start) {
        for (int i = start; i < cells.size(); i++) {
            String c = cells.get(i);
            if (!c.isEmpty()) return c;
        }
        return "";
    }

    /** Clean STN cell: remove underscores, dashes etc */
    private String cleanStn(String raw) {
        if (raw == null) return "";
        return raw.replaceAll("[^0-9A-Za-z]", "").trim();
    }

    /** Collapse "D o w e l  P i n 1" → "Dowel Pin1" in a single line */
    private String collapseSpacedLine(String line) {
        if (line == null) return "";
        // Check if this looks like a spaced-char line (lots of single chars separated by spaces)
        if (!line.matches(".*([A-Za-z] [A-Za-z] [A-Za-z]).*")) return line;
        // Collapse adjacent single chars
        return line.replaceAll("(?<=[A-Za-z]) (?=[A-Za-z])", "");
    }

    /** Collapse spaced chars in entire text block */
    private String collapseSpacedChars(String text) {
        if (text == null) return "";
        return text.replaceAll("(?<=[A-Za-z]) (?=[A-Za-z])", "");
    }

    /** Normalise multiple spaces to single */
    private String normaliseWS(String s) {
        if (s == null) return "";
        return s.trim().replaceAll("\\s+", " ");
    }

    /** True if string looks like a pure numeric value like "5.23", "162" */
    private boolean isNumericValue(String s) {
        return s.matches("[\\d.]+");
    }

    /** True if string looks like a range spec like "4.4 to 4.6 mkg", "331mm" */
    private boolean isRangeSpec(String s) {
        return s.toLowerCase().contains("to") || s.toLowerCase().contains("kn")
            || s.toLowerCase().contains("mm") || s.toLowerCase().contains("kg")
            || s.toLowerCase().contains("kgm") || s.toLowerCase().contains("mkg");
    }
}
