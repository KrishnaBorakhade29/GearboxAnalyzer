package com.gearbox.model;

import java.util.*;

public class AnalysisResult {
    private String gearboxNumber;
    private String fileName;
    private List<GearboxParameter> parameters = new ArrayList<>();
    private int totalOk, totalNotOk, totalSkipped;
    private String overallDecision;   // APPROVE / REWORK / MINOR
    private String aiConclusion;
    private List<String> aiInsights = new ArrayList<>();
    private List<String> aiRecommendations = new ArrayList<>();
    private String aiRootCause;
    private List<String> aiFuturePredictions = new ArrayList<>();
    private String analysisTimestamp;

    // ── computeSummary ────────────────────────────────────────────
    public void computeSummary() {
        totalOk = 0; totalNotOk = 0; totalSkipped = 0;
        for (GearboxParameter p : parameters) {
            switch (p.getStatus()) {
                case "OK"     -> totalOk++;
                case "NOT OK" -> totalNotOk++;
                default       -> totalSkipped++;
            }
        }
        // Preliminary decision (AI engine will override)
        overallDecision = (totalNotOk == 0) ? "APPROVE" : "REWORK";
    }

    public int getTotalAll() { return parameters.size(); }

    // ── Getters / Setters ─────────────────────────────────────────
    public String  getGearboxNumber()                    { return gearboxNumber; }
    public void    setGearboxNumber(String v)            { this.gearboxNumber = v; }
    public String  getFileName()                         { return fileName; }
    public void    setFileName(String v)                 { this.fileName = v; }
    public List<GearboxParameter> getParameters()        { return parameters; }
    public void    setParameters(List<GearboxParameter> v) { this.parameters = v; }
    public int     getTotalOk()                          { return totalOk; }
    public int     getTotalNotOk()                       { return totalNotOk; }
    public int     getTotalSkipped()                     { return totalSkipped; }
    public String  getOverallDecision()                  { return overallDecision; }
    public void    setOverallDecision(String v)          { this.overallDecision = v; }
    public String  getAiConclusion()                     { return aiConclusion; }
    public void    setAiConclusion(String v)             { this.aiConclusion = v; }
    public List<String> getAiInsights()                  { return aiInsights; }
    public void    setAiInsights(List<String> v)         { this.aiInsights = v; }
    public List<String> getAiRecommendations()           { return aiRecommendations; }
    public void    setAiRecommendations(List<String> v)  { this.aiRecommendations = v; }
    public String  getAiRootCause()                      { return aiRootCause; }
    public void    setAiRootCause(String v)              { this.aiRootCause = v; }
    public List<String> getAiFuturePredictions()         { return aiFuturePredictions; }
    public void    setAiFuturePredictions(List<String> v){ this.aiFuturePredictions = v; }
    public String  getAnalysisTimestamp()                { return analysisTimestamp; }
    public void    setAnalysisTimestamp(String v)        { this.analysisTimestamp = v; }
}
