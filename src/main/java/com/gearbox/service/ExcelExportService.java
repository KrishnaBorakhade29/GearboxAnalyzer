package com.gearbox.service;

import com.gearbox.model.AnalysisResult;
import com.gearbox.model.GearboxParameter;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.*;

import java.io.*;
import java.util.*;

public class ExcelExportService {

    public File export(AnalysisResult r, String path) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            sheetParams(wb, r);
            sheetAI(wb, r);
            sheetSummary(wb, r);
            File f = new File(path);
            try (FileOutputStream fos = new FileOutputStream(f)) { wb.write(fos); }
            return f;
        }
    }

    private void sheetParams(XSSFWorkbook wb, AnalysisResult r) {
        XSSFSheet s = wb.createSheet("Parameter Analysis");
        s.setColumnWidth(0, 3500); s.setColumnWidth(1, 12000); s.setColumnWidth(2, 6500);
        s.setColumnWidth(3, 5000); s.setColumnWidth(4, 4000); s.setColumnWidth(5, 16000);

        Cell tc = s.createRow(0).createCell(0);
        tc.setCellValue("Gearbox Defect Analysis Report — " + r.getGearboxNumber());
        tc.setCellStyle(titleStyle(wb));
        s.addMergedRegion(new CellRangeAddress(0, 0, 0, 5));

        String[] hdrs = {"STN No.", "Parameter Name", "Specification", "Actual Value", "Status", "AI Suggestion"};
        Row hr = s.createRow(2);
        for (int i = 0; i < hdrs.length; i++) { Cell c = hr.createCell(i); c.setCellValue(hdrs[i]); c.setCellStyle(headerStyle(wb)); }

        int ri = 3;
        for (GearboxParameter p : r.getParameters()) {
            Row row = s.createRow(ri++);
            row.createCell(0).setCellValue(p.getStnNo());
            row.createCell(1).setCellValue(p.getParameterName());
            row.createCell(2).setCellValue(p.getSpecFor());
            row.createCell(3).setCellValue(p.getActualValue());
            Cell sc = row.createCell(4); sc.setCellValue(p.getStatus()); sc.setCellStyle(statusStyle(wb, p.getStatus()));
            row.createCell(5).setCellValue(p.getAiSuggestion());
        }
    }

    private void sheetAI(XSSFWorkbook wb, AnalysisResult r) {
        XSSFSheet s = wb.createSheet("AI Root Cause & Predictions");
        s.setColumnWidth(0, 24000);
        Cell h = s.createRow(0).createCell(0); h.setCellValue("AI Root Cause Analysis"); h.setCellStyle(titleStyle(wb));
        int ri = 2;
        for (String line : r.getAiRootCause().split("\n")) s.createRow(ri++).createCell(0).setCellValue(line);
        ri++;
        Cell ph = s.createRow(ri++).createCell(0); ph.setCellValue("Future Predictions"); ph.setCellStyle(headerStyle(wb));
        for (String p : r.getAiFuturePredictions()) s.createRow(ri++).createCell(0).setCellValue(p);
    }

    private void sheetSummary(XSSFWorkbook wb, AnalysisResult r) {
        XSSFSheet s = wb.createSheet("Summary");
        s.setColumnWidth(0, 9000); s.setColumnWidth(1, 8000);
        String[][] rows = {
            {"Gearbox Number", r.getGearboxNumber()}, {"File Name", r.getFileName()},
            {"Analysis Time", r.getAnalysisTimestamp()},
            {"Total OK", String.valueOf(r.getTotalOk())},
            {"Total NOT OK", String.valueOf(r.getTotalNotOk())},
            {"Total SKIPPED", String.valueOf(r.getTotalSkipped())},
            {"Overall Decision", r.getOverallDecision()}
        };
        for (int i = 0; i < rows.length; i++) {
            Row row = s.createRow(i);
            row.createCell(0).setCellValue(rows[i][0]);
            Cell vc = row.createCell(1); vc.setCellValue(rows[i][1]);
            if ("Overall Decision".equals(rows[i][0]))
                vc.setCellStyle(statusStyle(wb, rows[i][1].contains("APPROVE") ? "OK" : "NOT OK"));
        }
    }

    private CellStyle titleStyle(XSSFWorkbook wb) {
        CellStyle cs = wb.createCellStyle();
        cs.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
        cs.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        Font f = wb.createFont(); f.setBold(true); f.setFontHeightInPoints((short)14);
        f.setColor(IndexedColors.WHITE.getIndex()); cs.setFont(f); return cs;
    }

    private CellStyle headerStyle(XSSFWorkbook wb) {
        CellStyle cs = wb.createCellStyle();
        cs.setFillForegroundColor(IndexedColors.GREY_50_PERCENT.getIndex());
        cs.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        Font f = wb.createFont(); f.setBold(true); f.setColor(IndexedColors.WHITE.getIndex());
        cs.setFont(f); return cs;
    }

    private CellStyle statusStyle(XSSFWorkbook wb, String status) {
        CellStyle cs = wb.createCellStyle();
        Font f = wb.createFont(); f.setBold(true);
        switch (status) {
            case "OK"     -> { cs.setFillForegroundColor(IndexedColors.LIGHT_GREEN.getIndex()); f.setColor(IndexedColors.DARK_GREEN.getIndex()); }
            case "NOT OK" -> { cs.setFillForegroundColor(IndexedColors.ROSE.getIndex()); f.setColor(IndexedColors.DARK_RED.getIndex()); }
            default       -> { cs.setFillForegroundColor(IndexedColors.LIGHT_YELLOW.getIndex()); f.setColor(IndexedColors.DARK_YELLOW.getIndex()); }
        }
        cs.setFillPattern(FillPatternType.SOLID_FOREGROUND); cs.setFont(f); return cs;
    }
}
