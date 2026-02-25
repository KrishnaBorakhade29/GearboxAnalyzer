# ⚙️ Gearbox Defect Analyzer v4

AI-Powered Quality Control Desktop Application  
Tata Motors / Wipro PARI — C8 Gear Factory

---

## 🚀 Quick Start

### Requirements
- **Java 17+** — [Download](https://www.oracle.com/java/technologies/downloads/)
- **Maven 3.6+** — [Download](https://maven.apache.org/download.cgi)

### Run
```bash
# macOS / Linux
./run.sh

# Windows
run.bat

# Manual
mvn javafx:run
```

---

## 📊 What It Does

Upload any Gearbox Digital History Card PDF → instant analysis:

| Status   | Meaning                                      |
|----------|----------------------------------------------|
| ✅ OK     | Actual value within specification range       |
| ❌ NOT OK | Actual value outside specification range      |
| ⚠️ Skipped | No spec to compare / blank/NA actual value  |

**Expected results for `Component_No_Report_5803623WX861837`:**
- **44 parameters** extracted across all 45 target fitments
- **25 ✅ OK** — bearings, circlips, pivot pin torques, hex bolt torque
- **9 ❌ NOT OK** — RI shaft bolts, dowel pin2 displacement, torque_bolt9/15/16, pivot pin-2, circlip groove
- **10 ⚠️ Skipped** — parameters with empty spec or blank actual values

---

## 🤖 AI Inspector

For each NOT OK parameter, the AI engine provides:
- **Category-specific insight** (Torque → over/under-torqued message, Force → structural integrity, Displacement → improper seating, Circlip → retention failure)
- **Root cause narrative** with grouped analysis
- **Recommended actions** (calibration, seating verification, circlip inspection)
- **Predictions** (immediate action needed, trend analysis over batch)

---

## 📐 Architecture

```
src/main/java/com/gearbox/
├── ui/
│   ├── MainApp.java           ← JavaFX application entry
│   └── AnalyzerScreen.java    ← Single-window UI (749 lines)
├── service/
│   ├── PDFParserService.java  ← Pipe-based PDF parsing
│   ├── StatusCheckerService.java ← OK/NOT OK/SKIPPED logic
│   ├── GearboxAnalysisService.java ← Orchestration
│   └── ExcelExportService.java ← XLSX export
├── ai/
│   └── AIAnalysisEngine.java  ← AI insights + root cause
└── model/
    ├── GearboxParameter.java  ← Parameter data model
    └── AnalysisResult.java    ← Analysis result model
```

---

## 🔧 Parser Algorithm (v4)

PDF lines look like: `30 | Dowel Pin1 Maximum force | 6 kN | 5.231293 |`

**Strategy:**
1. For each line containing `|`, split on `|` into cells
2. Scan each cell for a TARGET_FITMENT match (45 known fitment names)
3. Cell before match = STN number; cell after = Spec; cell after that = Actual
4. First occurrence of each fitment name wins (deduplication)

Also handles:
- PDFBox spaced-character rendering (`D o w e l → Dowel`)
- Empty spec cells (→ SKIPPED)
- Double-pipe occurrences (`||`)

---

## 📦 Stack

- **JavaFX 21** — UI framework
- **Apache PDFBox 3.0** — PDF text extraction
- **Apache POI 5.2** — Excel export
- **Java 17** — Language (switch expressions, records)
- **Maven** — Build system
