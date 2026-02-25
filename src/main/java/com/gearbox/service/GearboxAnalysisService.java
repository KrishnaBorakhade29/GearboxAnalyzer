package com.gearbox.service;

import com.gearbox.ai.AIAnalysisEngine;
import com.gearbox.model.AnalysisResult;
import com.gearbox.model.GearboxParameter;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class GearboxAnalysisService {

    private final PDFParserService     pdfParser     = new PDFParserService();
    private final StatusCheckerService statusChecker = new StatusCheckerService();
    private final AIAnalysisEngine     aiEngine      = new AIAnalysisEngine();
    private final ExcelExportService   excelExporter = new ExcelExportService();

    /** Full pipeline: PDF → AnalysisResult with AI insights */
    @SuppressWarnings("unchecked")
    public AnalysisResult analyzePDF(File pdfFile) throws IOException {
        Map<String, Object> parsed = pdfParser.fullParse(pdfFile);

        String gearboxNo = (String) parsed.get("gearboxNumber");
        // Override with filename-based number if raw text extraction failed
        if (gearboxNo == null || gearboxNo.startsWith("UNKNOWN")) {
            gearboxNo = pdfParser.extractGearboxNumber("", pdfFile.getName());
        }

        List<GearboxParameter> params = (List<GearboxParameter>) parsed.get("parameters");
        statusChecker.processAll(params);

        AnalysisResult result = new AnalysisResult();
        result.setGearboxNumber(gearboxNo);
        result.setFileName(pdfFile.getName());
        result.setParameters(params);
        result.setAnalysisTimestamp(
            LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        result.computeSummary();

        aiEngine.analyzeResult(result);
        return result;
    }

    /** Batch: silently skip failures, log them */
    public List<AnalysisResult> analyzeBatch(List<File> files) {
        List<AnalysisResult> out = new ArrayList<>();
        for (File f : files) {
            try {
                out.add(analyzePDF(f));
            } catch (Exception e) {
                System.err.println("Skipped " + f.getName() + ": " + e.getMessage());
            }
        }
        return out;
    }

    public File exportToExcel(AnalysisResult result, String outputDir) throws IOException {
        String safe = result.getGearboxNumber().replaceAll("[^A-Za-z0-9_\\-]", "_");
        return excelExporter.export(result,
            outputDir + File.separator + "GearboxReport_" + safe + ".xlsx");
    }

    public Map<String, Object> getAIHistoricalStats() {
        return aiEngine.getHistoricalStats();
    }
}
