package com.gearbox.ai;

import com.gearbox.model.AnalysisResult;
import com.gearbox.model.GearboxParameter;

import java.util.*;
import java.util.regex.*;
import java.util.stream.Collectors;

/**
 * AIAnalysisEngine v4
 *
 * Exact Java port of Python ai_inspector() function.
 *
 * Per-parameter insight logic (from screenshots):
 *   "Torque" in name → over-torqued or under-torqued message
 *   "force" in name  → structural integrity message
 *   "displacement"   → improper seating message
 *   "Circlip"        → retention failure message
 *   else             → requires adjustment
 *   except           → out of specification. Please check values.
 *
 * Conclusion:
 *   0 NOT OK        → PASS (✅ all within spec)
 *   hasCritical OR >3 NOT OK → REWORK REQUIRED
 *   else            → MINOR ADJUSTMENTS NEEDED
 */
public class AIAnalysisEngine {

    private static final Pattern NUMS = Pattern.compile("[\\d]+\\.?[\\d]*");

    // Critical parameters that trigger REWORK even alone
    private static final Set<String> CRITICAL = new HashSet<>(Arrays.asList(
        "Leak Value",
        "Drive shaft Bearing Maximum force",
        "CS Bearing Maximum force",
        "Dowel Pin1 Maximum force",
        "Dowel Pin2 Maximum force",
        "Drive Shaft Circlip thickness verification",
        "Counter Shaft Circlip thickness verification"
    ));

    // Session history for trend analysis
    private static final List<AnalysisResult> HISTORY = new ArrayList<>();

    // ── PUBLIC API ─────────────────────────────────────────────────

    public void analyzeResult(AnalysisResult result) {
        List<GearboxParameter> notOk = result.getParameters().stream()
            .filter(p -> "NOT OK".equals(p.getStatus()))
            .collect(Collectors.toList());

        // Generate per-parameter insights and confidence
        List<String> insights = new ArrayList<>();
        for (GearboxParameter p : notOk) {
            String ins = generateInsight(p);
            insights.add(ins);
            p.setAiSuggestion(ins);
            p.setConfidence(calcConfidence(p));
        }

        // Also add suggestion labels to OK parameters (for display)
        for (GearboxParameter p : result.getParameters()) {
            if ("OK".equals(p.getStatus()) && (p.getAiSuggestion() == null || p.getAiSuggestion().isEmpty())) {
                p.setAiSuggestion("✅ Within specification");
                p.setConfidence(0.99);
            }
        }

        // Conclusion
        boolean hasCritical = notOk.stream().anyMatch(p -> CRITICAL.contains(p.getParameterName()));
        String conclusion;
        String decision;

        if (notOk.isEmpty()) {
            conclusion = "✅ PASS: All parameters are within specification. No rework required. Assembly No: " + result.getGearboxNumber();
            decision   = "APPROVE";
        } else if (hasCritical || insights.size() > 3) {
            conclusion = "⛔ REWORK REQUIRED: " + insights.size() +
                " parameter(s) out of specification. The gearbox must be reworked before dispatch. Assembly No: " + result.getGearboxNumber();
            decision = "REWORK";
        } else {
            conclusion = "⚠️ MINOR ADJUSTMENTS NEEDED: " + insights.size() +
                " parameter(s) require adjustment. Rework recommended. Assembly No: " + result.getGearboxNumber();
            decision = "MINOR";
        }

        result.setAiInsights(insights);
        result.setAiConclusion(conclusion);
        result.setOverallDecision(decision);
        result.setAiRecommendations(buildRecommendations(notOk));
        result.setAiRootCause(buildRootCause(result, notOk));
        result.setAiFuturePredictions(buildPredictions(result, notOk));

        HISTORY.add(result);
    }

    /** Historical stats for the predictions tab */
    public Map<String, Object> getHistoricalStats() {
        if (HISTORY.isEmpty()) return new LinkedHashMap<>();
        int total    = HISTORY.size();
        double avgOk = HISTORY.stream().mapToInt(AnalysisResult::getTotalOk).average().orElse(0);
        double avgNOk= HISTORY.stream().mapToInt(AnalysisResult::getTotalNotOk).average().orElse(0);
        long reworks = HISTORY.stream().filter(r -> !"APPROVE".equals(r.getOverallDecision())).count();
        double rwRate= (double) reworks / total * 100;
        String last  = HISTORY.get(HISTORY.size()-1).getGearboxNumber();

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalAnalyzed",   total);
        m.put("avgOkParams",     String.format("%.1f", avgOk));
        m.put("avgNotOkParams",  String.format("%.1f", avgNOk));
        m.put("reworkRate",      String.format("%.1f%%", rwRate));
        m.put("lastGearbox",     last);
        return m;
    }

    // ── Insight generation (exact Python ai_inspector logic) ───────

    private String generateInsight(GearboxParameter p) {
        String name   = p.getParameterName();
        String spec   = p.getSpecFor()    == null ? "" : p.getSpecFor();
        String actual = p.getActualValue() == null ? "" : p.getActualValue();

        List<String> actualNums = findNums(actual);
        List<String> specNums   = findNums(spec);

        try {
            if (actualNums.isEmpty()) {
                return "⚠️ " + name + " is out of specification. Please check values.";
            }

            double av = Double.parseDouble(actualNums.get(0));

            // "Torque" check (covers Torque Value_BoltX, Torqueing values, Hex Bolt Torque, etc.)
            if (name.toLowerCase().contains("torque") || name.toLowerCase().contains("torqueing")) {
                if (!specNums.isEmpty()) {
                    double specMax = Double.parseDouble(specNums.get(specNums.size() - 1));
                    if (av > specMax) {
                        return "⚠️ " + name + " is over-torqued (Actual: " + actual +
                               ", Max: " + specMax + "). This may lead to thread stripping or bolt failure.";
                    } else {
                        return "⚠️ " + name + " is under-torqued (Actual: " + actual +
                               ", Required: " + spec + "). This may lead to loose connections and potential failure.";
                    }
                }
                return "⚠️ " + name + " torque is out of specification (Actual: " + actual + ", Spec: " + spec + "). Check torque settings.";
            }

            // "force" check
            if (name.toLowerCase().contains("force")) {
                return "⚠️ " + name + " is out of specification (Actual: " + actual +
                       ", Spec: " + spec + "). This may affect the structural integrity of the assembly.";
            }

            // "displacement" check
            if (name.toLowerCase().contains("displacement")) {
                return "⚠️ " + name + " shows improper seating (Actual: " + actual +
                       ", Spec: " + spec + "). This may lead to misalignment and premature wear.";
            }

            // "Circlip" check
            if (name.toLowerCase().contains("circlip")) {
                return "⚠️ " + name + " is out of specification (Actual: " + actual +
                       ", Spec: " + spec + "). This may lead to improper retention and potential failure.";
            }

            // "Leak" — critical
            if (name.toLowerCase().contains("leak")) {
                return "⚠️ " + name + " exceeds allowable limits (Actual: " + actual +
                       ", Spec: " + spec + "). CRITICAL: Address immediately before dispatch.";
            }

            // Else
            return "⚠️ " + name + " requires adjustment to meet specification (Actual: " + actual + ", Spec: " + spec + ").";

        } catch (Exception e) {
            return "⚠️ " + name + " is out of specification. (Error parsing values)";
        }
    }

    // ── Recommendations ────────────────────────────────────────────
    private List<String> buildRecommendations(List<GearboxParameter> notOk) {
        List<String> r = new ArrayList<>();
        r.add("🔧 Check torque settings on all bolts marked as NOT OK");
        r.add("🔧 Verify proper seating of components with displacement issues");
        r.add("🔧 Inspect circlips for proper installation and sizing");
        r.add("🔧 Document all corrective actions for traceability");
        if (notOk.stream().anyMatch(p -> p.getParameterName().toLowerCase().contains("leak")))
            r.add("🔴 CRITICAL: Leak value exceeded — inspect sealing surfaces immediately");
        if (notOk.stream().anyMatch(p -> p.getParameterName().toLowerCase().contains("bearing")))
            r.add("🔧 Inspect bearing press-fit tooling and alignment");
        return r;
    }

    // ── Root cause narrative ───────────────────────────────────────
    private String buildRootCause(AnalysisResult result, List<GearboxParameter> notOk) {
        if (notOk.isEmpty()) {
            return "✅ No defects detected. All " + result.getTotalAll() +
                   " parameters for Assembly No " + result.getGearboxNumber() +
                   " are within specification.\nGearbox is ready for dispatch.";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("🔍 Root Cause Analysis — Assembly No: ").append(result.getGearboxNumber()).append("\n");
        sb.append("═══════════════════════════════════════════\n\n");
        sb.append("Defective parameters: ").append(notOk.size())
          .append(" / ").append(result.getTotalAll()).append(" total checked\n\n");

        // Group by category
        Map<String, List<GearboxParameter>> groups = new LinkedHashMap<>();
        for (GearboxParameter p : notOk) {
            String cat = resolveCategory(p.getParameterName());
            groups.computeIfAbsent(cat, k -> new ArrayList<>()).add(p);
        }

        int n = 1;
        for (Map.Entry<String, List<GearboxParameter>> e : groups.entrySet()) {
            sb.append(n++).append(". ").append(e.getKey()).append("\n");
            for (GearboxParameter p : e.getValue()) {
                sb.append("   • ").append(p.getParameterName())
                  .append("\n     Spec: ").append(p.getSpecFor())
                  .append("   |   Actual: ").append(p.getActualValue()).append("\n");
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    // ── Future predictions ─────────────────────────────────────────
    private List<String> buildPredictions(AnalysisResult result, List<GearboxParameter> notOk) {
        List<String> out = new ArrayList<>();
        if (notOk.isEmpty()) {
            out.add("✅ Assembly quality stable. Continue current process parameters.");
        } else {
            out.add("⚠️ IMMEDIATE: " + notOk.size() + " parameter(s) out of spec. Rework before dispatch.");
            boolean hasTorque  = notOk.stream().anyMatch(p -> p.getParameterName().toLowerCase().contains("torque"));
            boolean hasBearing = notOk.stream().anyMatch(p -> p.getParameterName().toLowerCase().contains("bearing"));
            boolean hasLeak    = notOk.stream().anyMatch(p -> p.getParameterName().toLowerCase().contains("leak"));
            boolean hasCirclip = notOk.stream().anyMatch(p -> p.getParameterName().toLowerCase().contains("circlip"));
            if (hasTorque)  out.add("🔧 TORQUE RISK: Schedule torque-wrench calibration within 24 hours.");
            if (hasBearing) out.add("🔩 BEARING RISK: Check press-fit tooling alignment at next maintenance window.");
            if (hasLeak)    out.add("💧 LEAK RISK: Inspect mating surfaces across entire production batch.");
            if (hasCirclip) out.add("🔵 CIRCLIP RISK: Verify circlip groove dimensions and circlip thickness batch.");
        }

        if (HISTORY.size() >= 3) {
            int a = HISTORY.get(HISTORY.size()-3).getTotalNotOk();
            int b = HISTORY.get(HISTORY.size()-2).getTotalNotOk();
            int c = HISTORY.get(HISTORY.size()-1).getTotalNotOk();
            if (c > b && b > a)
                out.add("🔺 WORSENING TREND: Defects increased " + a + "→" + b + "→" + c + ". Escalate to process engineer.");
            else if (c < b && b < a)
                out.add("🔽 IMPROVING TREND: Defects decreased " + a + "→" + b + "→" + c + ". Corrective actions effective.");
        }
        return out;
    }

    // ── Helpers ────────────────────────────────────────────────────
    private double calcConfidence(GearboxParameter p) {
        List<String> sn = findNums(p.getSpecFor());
        List<String> an = findNums(p.getActualValue());
        if (sn.isEmpty() || an.isEmpty()) return 0.85;
        try {
            double actual = Double.parseDouble(an.get(0));
            double max    = Double.parseDouble(sn.get(sn.size()-1));
            double min    = sn.size() >= 2 ? Double.parseDouble(sn.get(0)) : 0;
            double width  = max - min;
            if (width <= 0) return 0.85;
            double dev = Math.max(min - actual, actual - max);
            return Math.min(0.99, 0.75 + (dev / width) * 0.24);
        } catch (NumberFormatException e) { return 0.85; }
    }

    private String resolveCategory(String name) {
        String l = name.toLowerCase();
        if (l.contains("torque") || l.contains("bolt") || l.contains("hex")) return "Fastener / Torque";
        if (l.contains("bearing"))    return "Bearing Assembly";
        if (l.contains("circlip"))    return "Retention / Circlip";
        if (l.contains("dowel"))      return "Dowel / Press-Fit";
        if (l.contains("leak"))       return "Sealing / Leak";
        if (l.contains("displacement")) return "Dimensional / Clearance";
        if (l.contains("ram"))        return "Hydraulic / RAM";
        if (l.contains("pivot"))      return "Pivot Assembly";
        if (l.contains("top cover"))  return "Cover / Housing";
        return "General Assembly";
    }

    private List<String> findNums(String text) {
        List<String> r = new ArrayList<>();
        if (text == null) return r;
        Matcher m = NUMS.matcher(text);
        while (m.find()) { String s = m.group(); if (!s.equals(".")) r.add(s); }
        return r;
    }
}
