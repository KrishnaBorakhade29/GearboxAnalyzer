package com.gearbox.model;

public class GearboxParameter {
    private String stnNo;
    private String parameterName;
    private String specFor;
    private String actualValue;
    private String status;         // OK / NOT OK / SKIPPED
    private String aiSuggestion;
    private double confidence;

    public GearboxParameter() {}

    public GearboxParameter(String stnNo, String parameterName, String specFor, String actualValue) {
        this.stnNo         = nvl(stnNo);
        this.parameterName = nvl(parameterName);
        this.specFor       = nvl(specFor);
        this.actualValue   = nvl(actualValue);
        this.status        = "UNKNOWN";
        this.aiSuggestion  = "";
        this.confidence    = 0.0;
    }

    private static String nvl(String s) { return s == null ? "" : s.trim(); }

    // ── Getters / Setters ──────────────────────────────────────────
    public String getStnNo()                 { return stnNo; }
    public void   setStnNo(String v)         { this.stnNo = v; }
    public String getParameterName()         { return parameterName; }
    public void   setParameterName(String v) { this.parameterName = v; }
    public String getSpecFor()               { return specFor; }
    public void   setSpecFor(String v)       { this.specFor = v; }
    public String getActualValue()           { return actualValue; }
    public void   setActualValue(String v)   { this.actualValue = v; }
    public String getStatus()                { return status; }
    public void   setStatus(String v)        { this.status = v; }
    public String getAiSuggestion()          { return aiSuggestion; }
    public void   setAiSuggestion(String v)  { this.aiSuggestion = v; }
    public double getConfidence()            { return confidence; }
    public void   setConfidence(double v)    { this.confidence = v; }
}
