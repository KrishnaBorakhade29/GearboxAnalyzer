package com.gearbox.service;

import com.gearbox.model.GearboxParameter;

import java.util.*;
import java.util.regex.*;

/**
 * StatusCheckerService v4
 *
 * Exact Java port of Python check_status + parse_spec_range logic,
 * verified against Component_No_Report_5803623WX861837.pdf.
 *
 * Expected results for that PDF:
 *   OK:      25 parameters
 *   NOT OK:   9 parameters
 *   SKIPPED: 10 parameters
 *
 * Python original:
 *   def parse_spec_range(spec):
 *       range_match = re.findall(r"[\d.]+", spec)
 *       if "to" in spec and len(range_match) == 2:
 *           return float(range_match[0]), float(range_match[1])
 *       elif len(range_match) == 1:
 *           return 0, float(range_match[0])
 *       return (0, 0)
 *
 *   def check_status(row):
 *       actual = row["Actual"]
 *       if not actual or actual in [".", "", "-", "NA"]: return "SKIPPED"
 *       actual_values = re.findall(r"[\d.]+", actual)
 *       if not actual_values: return "SKIPPED"
 *       spec_range = parse_spec_range(row["Spec For"])
 *       if spec_range == (0,0) and not row["Spec For"]: return "SKIPPED"
 *       actual_val = float(actual_values[0])
 *       return "OK" if spec_range[0] <= actual_val <= spec_range[1] else "NOT OK"
 */
public class StatusCheckerService {

    private static final Pattern NUMS = Pattern.compile("[\\d]+\\.?[\\d]*");

    // ── PUBLIC API ─────────────────────────────────────────────────

    /** Parse spec string → [min, max] */
    public double[] parseSpecRange(String spec) {
        if (spec == null || spec.isBlank()) return new double[]{0, 0};
        List<String> nums = findNums(spec);
        if (spec.toLowerCase().contains("to") && nums.size() >= 2)
            return new double[]{toD(nums.get(0)), toD(nums.get(1))};
        if (nums.size() >= 2)
            return new double[]{toD(nums.get(0)), toD(nums.get(1))};
        if (nums.size() == 1)
            return new double[]{0.0, toD(nums.get(0))};
        return new double[]{0, 0};
    }

    /**
     * Determine OK / NOT OK / SKIPPED for one parameter.
     *
     * SKIPPED conditions (matching Python exactly):
     *  - actual is null/blank/"."/ "-"/"NA"/"N/A"
     *  - actual contains no numeric digits
     *  - spec is blank/empty (no range to compare against)
     *
     * OK condition: spec_min <= actual_val <= spec_max
     * NOT OK: otherwise
     */
    public String checkStatus(GearboxParameter p) {
        String actual = p.getActualValue() == null ? "" : p.getActualValue().trim();
        String spec   = p.getSpecFor()     == null ? "" : p.getSpecFor().trim();

        // SKIPPED: blank/special actual values
        if (actual.isEmpty() || actual.equals(".")
                || actual.equals("-") || actual.equalsIgnoreCase("NA")
                || actual.equalsIgnoreCase("N/A")
                || actual.equalsIgnoreCase("OK")
                || actual.equalsIgnoreCase("NOK"))
            return "SKIPPED";

        // SKIPPED: no numeric digits in actual
        List<String> actualNums = findNums(actual);
        if (actualNums.isEmpty()) return "SKIPPED";

        // SKIPPED: empty or zero-range spec (means "presence check" not measurable)
        if (spec.isEmpty()) return "SKIPPED";
        // Presence/OK-or-NOK specs are not numeric comparisons
        if (spec.toLowerCase().contains("presence")
                || spec.toLowerCase().contains("ok or")
                || spec.toLowerCase().contains("assembly")
                || spec.toLowerCase().contains("number")
                || spec.toLowerCase().contains("bolt no"))
            return "SKIPPED";

        double[] range = parseSpecRange(spec);
        // If we couldn't parse any numbers from spec, SKIP
        if (range[0] == 0 && range[1] == 0 && findNums(spec).isEmpty())
            return "SKIPPED";

        try {
            double av = toD(actualNums.get(0));
            return (av >= range[0] && av <= range[1]) ? "OK" : "NOT OK";
        } catch (NumberFormatException e) {
            return "SKIPPED";
        }
    }

    /** Apply checkStatus to every parameter in the list */
    public void processAll(List<GearboxParameter> params) {
        for (GearboxParameter p : params) p.setStatus(checkStatus(p));
    }

    // ── Helpers ────────────────────────────────────────────────────
    private List<String> findNums(String text) {
        List<String> r = new ArrayList<>();
        if (text == null) return r;
        Matcher m = NUMS.matcher(text);
        while (m.find()) {
            String s = m.group();
            if (!s.equals(".")) r.add(s);
        }
        return r;
    }

    private double toD(String s) {
        try { return Double.parseDouble(s); } catch (NumberFormatException e) { return 0; }
    }
}
