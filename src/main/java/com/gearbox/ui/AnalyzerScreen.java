package com.gearbox.ui;

import com.gearbox.model.AnalysisResult;
import com.gearbox.model.GearboxParameter;
import com.gearbox.service.GearboxAnalysisService;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.geometry.*;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;

import java.io.File;
import java.util.*;
import java.util.stream.Collectors;

/**
 * AnalyzerScreen v4 — single-window desktop interface.
 *
 * Layout:
 *   LEFT (260px fixed): Upload controls, file list, analyze/clear buttons, export
 *   CENTER (fills rest): Welcome pane OR Results pane
 *   RIGHT (200px, batch only): Batch assembly sidebar
 *
 * Results pane shows:
 *   1. Dark header bar with Assembly No + APPROVE/REWORK badge
 *   2. 4 summary cards: Total | ✅ OK% | ❌ NOT OK% | ⚠️ Skipped%
 *   3. TabPane: All Parameters | ✅ OK | ❌ NOT OK | ⚠️ Skipped | 🤖 AI Inspector
 *   4. Auto-selects NOT OK tab if defects present
 */
public class AnalyzerScreen {

    private final GearboxAnalysisService svc = new GearboxAnalysisService();

    // State
    private List<File>           selectedFiles = new ArrayList<>();
    private List<AnalysisResult> results       = new ArrayList<>();
    private AnalysisResult       current       = null;

    // Root
    private final BorderPane root = new BorderPane();

    // Left panel widgets
    private Label            fileCountLabel;
    private ListView<String> fileListView;
    private Button           analyzeBtn;
    private Button           clearBtn;
    private ProgressBar      progressBar;
    private Label            statusLabel;
    private Label            spinnerLabel;

    // Content (center)
    private VBox    welcomePane;
    private VBox    resultsPane;
    private StackPane contentStack;

    // Results widgets (filled on each analysis)
    private Label       gbNumberLabel;
    private Label       fileNameLabel;
    private Label       decisionBadge;
    private Label       totalPct, okPct, nokPct, skipPct;
    private Label       totalVal, okVal, nokVal, skipVal;
    private TabPane     resultTabs;
    private TableView<GearboxParameter> allTable, okTable, nokTable, skipTable;
    private VBox        aiInsightsBox;
    private Label       aiConclusionLabel;
    private TextArea    aiRootArea;

    public AnalyzerScreen() {
        root.getStyleClass().add("main-root");
        root.setTop(buildHeader());
        root.setLeft(buildLeftPanel());
        root.setCenter(buildCenter());
        root.setBottom(buildFooter());
    }

    // ════════════════════════════════════════════════════════════════
    //  HEADER
    // ════════════════════════════════════════════════════════════════
    private HBox buildHeader() {
        HBox h = new HBox(14);
        h.getStyleClass().add("header");
        h.setPadding(new Insets(15, 28, 15, 28));
        h.setAlignment(Pos.CENTER_LEFT);

        Label icon = new Label("⚙️"); icon.setStyle("-fx-font-size:30px;");

        VBox titles = new VBox(2);
        Label title = new Label("Gearbox Defect Analyzer");
        title.getStyleClass().add("header-title");
        Label sub = new Label("AI-Powered Quality Control  ·  Tata Motors / Wipro PARI  ·  Upload PDF → Instant Analysis");
        sub.getStyleClass().add("header-subtitle");
        titles.getChildren().addAll(title, sub);

        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Label ver = new Label("v4.0  |  Java 17 · JavaFX 21");
        ver.getStyleClass().add("header-version");

        h.getChildren().addAll(icon, titles, sp, ver);
        return h;
    }

    // ════════════════════════════════════════════════════════════════
    //  LEFT PANEL
    // ════════════════════════════════════════════════════════════════
    private VBox buildLeftPanel() {
        VBox panel = new VBox(10);
        panel.getStyleClass().add("left-panel");
        panel.setPadding(new Insets(18, 14, 18, 14));
        panel.setPrefWidth(255);

        // Upload section title
        Label upTitle = new Label("📄  Upload PDF");
        upTitle.getStyleClass().add("panel-section-title");

        // Drop zone
        VBox dropZone = new VBox(8);
        dropZone.getStyleClass().add("drop-zone");
        dropZone.setAlignment(Pos.CENTER);
        dropZone.setPadding(new Insets(18, 10, 18, 10));
        dropZone.setMinHeight(90);

        Label dIcon = new Label("📂"); dIcon.setStyle("-fx-font-size:34px;");
        Label dTxt  = new Label("Drag & drop PDF\nor click to select");
        dTxt.getStyleClass().add("drop-zone-label");
        dTxt.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        dTxt.setWrapText(true);
        dropZone.getChildren().addAll(dIcon, dTxt);
        dropZone.setOnMouseClicked(e -> browseSingle());
        setupDragDrop(dropZone);

        // Buttons
        Button singleBtn = btn("📄  Select Single PDF", "primary-btn", e -> browseSingle());
        Button batchBtn  = btn("📦  Select Multiple PDFs", "secondary-btn", e -> browseBatch());
        singleBtn.setPrefWidth(Double.MAX_VALUE);
        batchBtn.setPrefWidth(Double.MAX_VALUE);

        // File list
        fileCountLabel = new Label("No file selected");
        fileCountLabel.setStyle("-fx-font-size:11px;-fx-text-fill:#6B7280;");

        fileListView = new ListView<>();
        fileListView.getStyleClass().add("file-list");
        fileListView.setPrefHeight(95);
        fileListView.setVisible(false);
        fileListView.setManaged(false);

        // Analyze / Clear
        analyzeBtn = btn("⚡  Analyze PDF", "analyze-btn", e -> runAnalysis());
        analyzeBtn.setPrefWidth(Double.MAX_VALUE);
        analyzeBtn.setDisable(true);

        clearBtn = btn("🗑  Clear", "clear-btn", e -> clearAll());
        clearBtn.setPrefWidth(Double.MAX_VALUE);
        clearBtn.setDisable(true);

        // Progress
        progressBar = new ProgressBar(0);
        progressBar.setPrefWidth(Double.MAX_VALUE);
        progressBar.setVisible(false);
        progressBar.setManaged(false);

        spinnerLabel = new Label("");
        spinnerLabel.setStyle("-fx-font-size:11px;-fx-text-fill:#2563EB;");
        spinnerLabel.setWrapText(true);

        statusLabel = new Label("");
        statusLabel.setStyle("-fx-font-size:11px;-fx-text-fill:#374151;");
        statusLabel.setWrapText(true);

        // Export
        Separator sep1 = new Separator();
        Label expTitle = new Label("📥  Export");
        expTitle.getStyleClass().add("panel-section-title");
        Button expBtn = btn("📥  Export to Excel", "export-btn", e -> exportExcel());
        expBtn.setPrefWidth(Double.MAX_VALUE);

        // Info
        Separator sep2 = new Separator();
        Label infoTitle = new Label("ℹ️  How It Works");
        infoTitle.getStyleClass().add("panel-section-title");
        VBox infoBox = buildInfoBox();

        panel.getChildren().addAll(
            upTitle, dropZone, singleBtn, batchBtn,
            fileCountLabel, fileListView,
            analyzeBtn, clearBtn,
            progressBar, spinnerLabel, statusLabel,
            sep1, expTitle, expBtn,
            sep2, infoTitle, infoBox
        );
        return panel;
    }

    private void setupDragDrop(VBox dropZone) {
        dropZone.setOnDragOver(ev -> {
            if (ev.getDragboard().hasFiles()) {
                ev.acceptTransferModes(javafx.scene.input.TransferMode.COPY);
                ev.consume();
            }
        });
        dropZone.setOnDragDropped(ev -> {
            var db = ev.getDragboard();
            if (db.hasFiles()) {
                List<File> pdfs = db.getFiles().stream()
                    .filter(f -> f.getName().toLowerCase().endsWith(".pdf"))
                    .collect(Collectors.toList());
                if (!pdfs.isEmpty()) {
                    setFiles(pdfs);
                    if (pdfs.size() == 1) runAnalysis();
                }
            }
            ev.setDropCompleted(true);
            ev.consume();
        });
    }

    private VBox buildInfoBox() {
        VBox b = new VBox(5);
        b.setStyle("-fx-background-color:#EFF6FF;-fx-background-radius:6;-fx-padding:10;");
        for (String[] row : new String[][]{
            {"A", "Pipe-split (| preserved)"},
            {"B", "Fitment name + regex"},
            {"C", "Look-ahead next lines"},
            {"✅", "actual in spec → OK"},
            {"❌", "out of spec → NOT OK"},
            {"⚠️", "blank/NA → SKIPPED"}
        }) {
            HBox rb = new HBox(6); rb.setAlignment(Pos.CENTER_LEFT);
            Label badge = new Label(row[0]);
            badge.setStyle("-fx-background-color:#2563EB;-fx-text-fill:white;-fx-font-size:9px;" +
                           "-fx-font-weight:bold;-fx-background-radius:3;-fx-padding:1 4;-fx-min-width:18;");
            if (row[0].length() > 1) // emoji
                badge.setStyle("-fx-font-size:11px;-fx-min-width:18;");
            Label txt = new Label(row[1]);
            txt.setStyle("-fx-font-size:10px;-fx-text-fill:#374151;");
            rb.getChildren().addAll(badge, txt);
            b.getChildren().add(rb);
        }
        return b;
    }

    // ════════════════════════════════════════════════════════════════
    //  CENTER — StackPane(welcome, results)
    // ════════════════════════════════════════════════════════════════
    private StackPane buildCenter() {
        contentStack = new StackPane();
        contentStack.setStyle("-fx-background-color:#F8FAFC;");

        welcomePane = buildWelcome();
        resultsPane = buildResultsPane();
        resultsPane.setVisible(false);

        contentStack.getChildren().addAll(welcomePane, resultsPane);
        return contentStack;
    }

    // ── Welcome ────────────────────────────────────────────────────
    private VBox buildWelcome() {
        VBox v = new VBox(28);
        v.setAlignment(Pos.CENTER);
        v.setPadding(new Insets(50, 80, 50, 80));

        Label icon  = new Label("⚙️"); icon.setStyle("-fx-font-size:64px;");
        Label title = new Label("Gearbox Defect Analyzer");
        title.setStyle("-fx-font-size:30px;-fx-font-weight:bold;-fx-text-fill:#1E3A5F;");
        Label sub = new Label("Upload a Gearbox Digital History Card PDF to instantly see\nOK · NOT OK · SKIPPED parameters with full AI Inspector analysis");
        sub.setStyle("-fx-font-size:14px;-fx-text-fill:#6B7280;-fx-text-alignment:center;");
        sub.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        sub.setWrapText(true);

        HBox cards = new HBox(16); cards.setAlignment(Pos.CENTER);
        cards.getChildren().addAll(
            wCard("✅", "OK Parameters",      "Within spec\nShown in green",            "#D1FAE5","#065F46"),
            wCard("❌", "NOT OK Parameters",  "Out of spec\nShown in red + AI insights", "#FEE2E2","#991B1B"),
            wCard("⚠️", "Skipped",            "Blank/NA values\nShown in yellow",        "#FEF3C7","#92400E"),
            wCard("🤖", "AI Inspector",        "Root causes\nRework recommendations",    "#EDE9FE","#5B21B6")
        );

        Label hint = new Label("← Select a PDF from the left panel to begin instantly");
        hint.setStyle("-fx-font-size:13px;-fx-text-fill:#9CA3AF;-fx-font-style:italic;");

        v.getChildren().addAll(icon, title, sub, cards, hint);
        return v;
    }

    private VBox wCard(String em, String t, String d, String bg, String fg) {
        VBox c = new VBox(8); c.setAlignment(Pos.TOP_CENTER);
        c.setPadding(new Insets(18, 16, 18, 16)); c.setPrefWidth(185);
        c.setStyle("-fx-background-color:"+bg+";-fx-background-radius:10;" +
                   "-fx-effect:dropshadow(gaussian,rgba(0,0,0,.07),8,0,0,2);");
        Label le = new Label(em); le.setStyle("-fx-font-size:28px;");
        Label lt = new Label(t);  lt.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:"+fg+";-fx-text-alignment:center;"); lt.setWrapText(true);
        Label ld = new Label(d);  ld.setStyle("-fx-font-size:11px;-fx-text-fill:"+fg+";-fx-opacity:0.8;-fx-text-alignment:center;"); ld.setWrapText(true); ld.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        c.getChildren().addAll(le, lt, ld);
        return c;
    }

    // ── Results pane (skeleton, filled in showResults) ─────────────
    private VBox buildResultsPane() {
        VBox v = new VBox(0); v.setFillWidth(true);

        // === Row 1: Assembly header bar ===
        HBox gbBar = new HBox(14);
        gbBar.setStyle("-fx-background-color:#1E3A5F;-fx-padding:12 22;");
        gbBar.setAlignment(Pos.CENTER_LEFT);

        Label gbIcon = new Label("🔩"); gbIcon.setStyle("-fx-font-size:24px;");
        VBox gbInfo = new VBox(2);
        gbNumberLabel = new Label("—");
        gbNumberLabel.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:white;");
        fileNameLabel = new Label("—");
        fileNameLabel.setStyle("-fx-font-size:10px;-fx-text-fill:rgba(255,255,255,.65);");
        gbInfo.getChildren().addAll(gbNumberLabel, fileNameLabel);

        Region gbSp = new Region(); HBox.setHgrow(gbSp, Priority.ALWAYS);

        decisionBadge = new Label("—");
        decisionBadge.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-padding:5 16;-fx-background-radius:20;");

        Button newBtn = btn("➕ New Analysis", "back-btn", e -> clearAll());
        gbBar.getChildren().addAll(gbIcon, gbInfo, gbSp, decisionBadge, newBtn);
        VBox.setVgrow(gbBar, Priority.NEVER);

        // === Row 2: Summary cards ===
        HBox cardsRow = buildCardsRow(); // placeholder; replaced in showResults()
        VBox.setVgrow(cardsRow, Priority.NEVER);

        // === Row 3: Tab pane ===
        resultTabs = buildTabPane();
        VBox.setVgrow(resultTabs, Priority.ALWAYS);

        v.getChildren().addAll(gbBar, cardsRow, resultTabs);
        return v;
    }

    private HBox buildCardsRow() {
        HBox row = new HBox(14);
        row.setStyle("-fx-background-color:#F8FAFC;-fx-padding:14 22 10 22;");
        row.setAlignment(Pos.CENTER_LEFT);

        totalPct = new Label("0"); okPct = new Label("0.0%");
        nokPct   = new Label("0.0%"); skipPct = new Label("0.0%");
        totalVal = new Label("0 params"); okVal = new Label("0 params");
        nokVal   = new Label("0 params"); skipVal = new Label("0 params");

        row.getChildren().addAll(
            summaryCard("📊 Total", totalPct, totalVal, "#E5E7EB","#374151"),
            summaryCard("✅ OK",    okPct,    okVal,    "#D1FAE5","#065F46"),
            summaryCard("❌ NOT OK",nokPct,   nokVal,   "#FEE2E2","#991B1B"),
            summaryCard("⚠️ Skipped",skipPct, skipVal,  "#FEF3C7","#92400E")
        );
        return row;
    }

    private VBox summaryCard(String lbl, Label pctLbl, Label valLbl, String bg, String fg) {
        VBox c = new VBox(3); c.setAlignment(Pos.CENTER_LEFT);
        c.setPadding(new Insets(12, 20, 12, 20)); c.setMinWidth(168);
        c.setStyle("-fx-background-color:"+bg+";-fx-background-radius:10;" +
                   "-fx-effect:dropshadow(gaussian,rgba(0,0,0,.05),4,0,0,1);");
        pctLbl.setStyle("-fx-font-size:24px;-fx-font-weight:bold;-fx-text-fill:"+fg+";");
        valLbl.setStyle("-fx-font-size:11px;-fx-text-fill:"+fg+";-fx-opacity:0.8;");
        Label namLbl = new Label(lbl);
        namLbl.setStyle("-fx-font-size:10px;-fx-text-fill:"+fg+";-fx-opacity:0.65;");
        c.getChildren().addAll(pctLbl, valLbl, namLbl);
        return c;
    }

    // ── Tab pane ───────────────────────────────────────────────────
    private TabPane buildTabPane() {
        TabPane tp = new TabPane();
        tp.getStyleClass().add("results-tabs");
        tp.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        allTable  = makeTable(); okTable  = makeTable();
        nokTable  = makeTable(); skipTable = makeTable();

        Tab tabAll  = tableTab("📋  All Parameters (0)", allTable,  null);
        Tab tabOk   = tableTab("✅  OK (0)",             okTable,   "#D1FAE520");
        Tab tabNok  = tableTab("❌  NOT OK (0)",         nokTable,  "#FEE2E220");
        Tab tabSkip = tableTab("⚠️  Skipped (0)",        skipTable, "#FEF3C720");
        Tab tabAI   = new Tab("🤖  AI Inspector");
        tabAI.setContent(buildAIPanel());

        tp.getTabs().addAll(tabAll, tabOk, tabNok, tabSkip, tabAI);
        return tp;
    }

    private Tab tableTab(String title, TableView<GearboxParameter> table, String bg) {
        Tab tab = new Tab(title);
        VBox wrap = new VBox(0);
        if (bg != null) wrap.setStyle("-fx-background-color:"+bg+";");
        VBox.setVgrow(table, Priority.ALWAYS);
        wrap.getChildren().add(table);
        VBox.setVgrow(wrap, Priority.ALWAYS);
        tab.setContent(wrap);
        return tab;
    }

    private TableView<GearboxParameter> makeTable() {
        TableView<GearboxParameter> t = new TableView<>();
        t.getStyleClass().add("params-table");
        t.setPlaceholder(new Label("No parameters."));
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        VBox.setVgrow(t, Priority.ALWAYS);

        // Row color by status
        t.setRowFactory(tv -> new TableRow<>() {
            @Override protected void updateItem(GearboxParameter p, boolean empty) {
                super.updateItem(p, empty);
                if (p == null || empty) { setStyle(""); return; }
                setStyle(switch (p.getStatus()) {
                    case "OK"     -> "-fx-background-color:#F0FFF4;";
                    case "NOT OK" -> "-fx-background-color:#FFF5F5;";
                    default       -> "-fx-background-color:#FFFEF0;";
                });
            }
        });

        t.getColumns().addAll(
            col("STN No.",        "stnNo",         60),
            col("Parameter Name", "parameterName", 260),
            col("Spec For",       "specFor",       140),
            col("Actual",         "actualValue",    90),
            statusCol(),
            aiSuggCol()
        );
        return t;
    }

    @SuppressWarnings("unchecked")
    private <T> TableColumn<T, String> col(String title, String prop, double w) {
        TableColumn<T, String> c = new TableColumn<>(title);
        c.setCellValueFactory(new PropertyValueFactory<>(prop));
        c.setPrefWidth(w);
        return c;
    }

    private TableColumn<GearboxParameter, String> statusCol() {
        TableColumn<GearboxParameter, String> c = new TableColumn<>("Status");
        c.setCellValueFactory(new PropertyValueFactory<>("status"));
        c.setPrefWidth(90);
        c.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String s, boolean empty) {
                super.updateItem(s, empty);
                if (empty || s == null) { setText(null); setStyle(""); return; }
                setText(s);
                setAlignment(Pos.CENTER);
                setStyle(switch (s) {
                    case "OK"     -> "-fx-text-fill:#065F46;-fx-font-weight:bold;-fx-background-color:#D1FAE5;";
                    case "NOT OK" -> "-fx-text-fill:#991B1B;-fx-font-weight:bold;-fx-background-color:#FEE2E2;";
                    default       -> "-fx-text-fill:#92400E;-fx-font-weight:bold;-fx-background-color:#FEF3C7;";
                });
            }
        });
        return c;
    }

    private TableColumn<GearboxParameter, String> aiSuggCol() {
        TableColumn<GearboxParameter, String> c = new TableColumn<>("AI Insight");
        c.setCellValueFactory(new PropertyValueFactory<>("aiSuggestion"));
        c.setPrefWidth(340);
        c.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String s, boolean empty) {
                super.updateItem(s, empty);
                if (empty) { setGraphic(null); setText(null); return; }
                Label l = new Label(s == null ? "" : s);
                l.setWrapText(true);
                l.setStyle("-fx-font-size:11px;-fx-text-fill:#374151;");
                setGraphic(l); setText(null);
            }
        });
        return c;
    }

    // ── AI Inspector panel ─────────────────────────────────────────
    private ScrollPane buildAIPanel() {
        VBox v = new VBox(16); v.setPadding(new Insets(22, 30, 22, 30)); v.setFillWidth(true);

        // Conclusion banner (updated in showResults)
        aiConclusionLabel = new Label("Upload a PDF to run AI Inspector.");
        aiConclusionLabel.setWrapText(true);
        aiConclusionLabel.setMaxWidth(Double.MAX_VALUE);
        aiConclusionLabel.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-padding:14 20;" +
            "-fx-background-color:#EFF6FF;-fx-background-radius:8;-fx-text-fill:#1E40AF;");

        // Detailed insights
        Label insTitle = new Label("⚠️  Detailed Insights per Parameter");
        insTitle.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:#7C3AED;");
        aiInsightsBox = new VBox(6);

        // Recommendations
        Label recTitle = new Label("🔧  Recommended Actions");
        recTitle.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:#059669;");
        VBox recBox = new VBox(5);
        for (String r : Arrays.asList(
            "Check torque settings on all bolts marked NOT OK",
            "Verify proper seating of components with displacement issues",
            "Inspect circlips for correct installation and sizing",
            "Document all corrective actions taken for traceability",
            "Re-check parameters after rework before dispatch"
        )) {
            HBox rb = new HBox(8); rb.setPadding(new Insets(9,12,9,12));
            rb.setStyle("-fx-background-color:#F0FFF4;-fx-background-radius:6;-fx-border-color:#6EE7B7;-fx-border-radius:6;");
            Label rl = new Label("🔧 " + r); rl.setWrapText(true); rl.setStyle("-fx-font-size:12px;");
            rb.getChildren().add(rl); recBox.getChildren().add(rb);
        }

        // Root cause
        Label rcTitle = new Label("🔍  Root Cause Narrative");
        rcTitle.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:#1E40AF;");
        aiRootArea = new TextArea("—");
        aiRootArea.setEditable(false); aiRootArea.setWrapText(true);
        aiRootArea.setPrefHeight(190); aiRootArea.getStyleClass().add("ai-text-area");

        v.getChildren().addAll(aiConclusionLabel, insTitle, aiInsightsBox, recTitle, recBox, rcTitle, aiRootArea);
        ScrollPane sp = new ScrollPane(v); sp.setFitToWidth(true);
        return sp;
    }

    // ════════════════════════════════════════════════════════════════
    //  FOOTER
    // ════════════════════════════════════════════════════════════════
    private HBox buildFooter() {
        HBox f = new HBox(); f.getStyleClass().add("footer");
        f.setPadding(new Insets(9, 28, 9, 28)); f.setAlignment(Pos.CENTER);
        Label l = new Label("Gearbox Defect Analyzer v4  |  Java 17 · JavaFX 21 · Apache PDFBox 3 · Apache POI 5 · AI Expert Engine  |  Tata Motors Quality Control");
        l.getStyleClass().add("footer-text"); f.getChildren().add(l); return f;
    }

    // ════════════════════════════════════════════════════════════════
    //  ACTIONS
    // ════════════════════════════════════════════════════════════════
    private void browseSingle() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Select Gearbox History Card PDF");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF Files", "*.pdf","*.PDF"));
        File f = fc.showOpenDialog(MainApp.primaryStage);
        if (f != null) { setFiles(List.of(f)); runAnalysis(); }
    }

    private void browseBatch() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Select Multiple Gearbox PDFs");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF Files", "*.pdf","*.PDF"));
        List<File> files = fc.showOpenMultipleDialog(MainApp.primaryStage);
        if (files != null && !files.isEmpty()) setFiles(files);
    }

    private void setFiles(List<File> files) {
        selectedFiles = new ArrayList<>(files);
        fileListView.getItems().clear();
        for (File f : selectedFiles)
            fileListView.getItems().add("📄 " + f.getName() + "  (" + (f.length()/1024) + " KB)");
        fileListView.setVisible(true); fileListView.setManaged(true);
        fileCountLabel.setText(selectedFiles.size() + " file(s) ready");
        analyzeBtn.setDisable(false); clearBtn.setDisable(false);
        analyzeBtn.setText(files.size() > 1 ? "⚡  Analyze All PDFs" : "⚡  Analyze PDF");
        statusLabel.setText("");
    }

    private void clearAll() {
        selectedFiles.clear(); results.clear(); current = null;
        fileListView.getItems().clear(); fileListView.setVisible(false); fileListView.setManaged(false);
        fileCountLabel.setText("No file selected");
        analyzeBtn.setDisable(true); analyzeBtn.setText("⚡  Analyze PDF");
        clearBtn.setDisable(true);
        progressBar.setVisible(false); progressBar.setManaged(false);
        spinnerLabel.setText(""); statusLabel.setText("");
        root.setRight(null);
        welcomePane.setVisible(true); resultsPane.setVisible(false);
    }

    private void runAnalysis() {
        if (selectedFiles.isEmpty()) return;
        analyzeBtn.setDisable(true);
        progressBar.setProgress(ProgressIndicator.INDETERMINATE_PROGRESS);
        progressBar.setVisible(true); progressBar.setManaged(true);
        spinnerLabel.setText("🔍 Analyzing PDF…");
        statusLabel.setText("");

        Task<List<AnalysisResult>> task = new Task<>() {
            @Override protected List<AnalysisResult> call() { return svc.analyzeBatch(selectedFiles); }
        };

        task.setOnSucceeded(e -> {
            progressBar.setVisible(false); progressBar.setManaged(false);
            analyzeBtn.setDisable(false);
            spinnerLabel.setText("");
            results = task.getValue();
            if (results.isEmpty()) {
                statusLabel.setStyle("-fx-font-size:11px;-fx-text-fill:#DC2626;");
                statusLabel.setText("❌ No parameters extracted. Check PDF format.");
            } else {
                statusLabel.setStyle("-fx-font-size:11px;-fx-text-fill:#059669;");
                statusLabel.setText("✅ " + results.size() + " file(s) analyzed.");
                current = results.get(0);
                showResults();
                if (results.size() > 1) buildBatchSidebar();
            }
        });

        task.setOnFailed(e -> {
            progressBar.setVisible(false); progressBar.setManaged(false);
            analyzeBtn.setDisable(false); spinnerLabel.setText("");
            statusLabel.setStyle("-fx-font-size:11px;-fx-text-fill:#DC2626;");
            Throwable ex = task.getException();
            statusLabel.setText("❌ Error: " + (ex != null ? ex.getMessage() : "unknown error"));
        });

        new Thread(task) {{ setDaemon(true); }}.start();
    }

    // ════════════════════════════════════════════════════════════════
    //  POPULATE RESULTS
    // ════════════════════════════════════════════════════════════════
    private void showResults() {
        if (current == null) return;

        welcomePane.setVisible(false);
        resultsPane.setVisible(true);

        // --- Assembly header ---
        gbNumberLabel.setText("Assembly No:  " + current.getGearboxNumber());
        fileNameLabel.setText("File: " + current.getFileName() +
            "   ·   Analyzed: " + current.getAnalysisTimestamp() +
            "   ·   Total Parameters: " + current.getTotalAll());

        boolean approve = "APPROVE".equals(current.getOverallDecision());
        boolean minor   = "MINOR".equals(current.getOverallDecision());
        decisionBadge.setText(approve ? "✅  APPROVE" : minor ? "⚠️  MINOR REWORK" : "⛔  REWORK REQUIRED");
        decisionBadge.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-padding:5 15;-fx-background-radius:20;" +
            "-fx-background-color:" + (approve ? "#D1FAE5" : minor ? "#FEF3C7" : "#FEE2E2") + ";" +
            "-fx-text-fill:"        + (approve ? "#065F46" : minor ? "#92400E" : "#991B1B") + ";");

        // --- Summary cards ---
        int tot = current.getTotalAll(), ok = current.getTotalOk(),
            nok = current.getTotalNotOk(), skip = current.getTotalSkipped();
        totalPct.setText(String.valueOf(tot));
        okPct.setText(String.format("%.1f%%", tot > 0 ? ok  *100.0/tot : 0));
        nokPct.setText(String.format("%.1f%%", tot > 0 ? nok *100.0/tot : 0));
        skipPct.setText(String.format("%.1f%%",tot > 0 ? skip*100.0/tot : 0));
        totalVal.setText(tot  + " parameters");
        okVal.setText(ok   + " parameters");
        nokVal.setText(nok  + " parameters");
        skipVal.setText(skip + " parameters");

        // --- Tables ---
        ObservableList<GearboxParameter> all  = FXCollections.observableArrayList(current.getParameters());
        ObservableList<GearboxParameter> okL  = all.filtered(p -> "OK".equals(p.getStatus()));
        ObservableList<GearboxParameter> nokL = all.filtered(p -> "NOT OK".equals(p.getStatus()));
        ObservableList<GearboxParameter> skipL= all.filtered(p -> "SKIPPED".equals(p.getStatus()));

        allTable.setItems(all);   okTable.setItems(okL);
        nokTable.setItems(nokL);  skipTable.setItems(skipL);

        // Update tab titles
        resultTabs.getTabs().get(0).setText("📋  All Parameters ("  + all.size()  + ")");
        resultTabs.getTabs().get(1).setText("✅  OK ("             + okL.size()  + ")");
        resultTabs.getTabs().get(2).setText("❌  NOT OK ("         + nokL.size() + ")");
        resultTabs.getTabs().get(3).setText("⚠️  Skipped ("       + skipL.size()+ ")");

        // --- AI Inspector ---
        String conc = current.getAiConclusion();
        aiConclusionLabel.setText(conc);
        boolean rework = conc != null && conc.contains("REWORK");
        boolean pass   = conc != null && conc.contains("PASS");
        aiConclusionLabel.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-padding:14 20;" +
            "-fx-background-radius:8;-fx-max-width:infinity;-fx-text-fill:" +
            (rework ? "#991B1B" : pass ? "#065F46" : "#92400E") +
            ";-fx-background-color:" +
            (rework ? "#FEE2E2" : pass ? "#D1FAE5" : "#FEF3C7") + ";");

        aiInsightsBox.getChildren().clear();
        if (current.getAiInsights() == null || current.getAiInsights().isEmpty()) {
            Label none = new Label("🎉 All parameters within specification — no issues detected.");
            none.setStyle("-fx-font-size:13px;-fx-text-fill:#059669;");
            aiInsightsBox.getChildren().add(none);
        } else {
            for (String ins : current.getAiInsights()) {
                HBox row = new HBox(8); row.setPadding(new Insets(9,12,9,12));
                row.setStyle("-fx-background-color:#EFF6FF;-fx-background-radius:6;-fx-border-color:#BFDBFE;-fx-border-radius:6;");
                Label lbl = new Label(ins); lbl.setWrapText(true);
                lbl.setStyle("-fx-font-size:12px;-fx-text-fill:#1E3A8A;");
                HBox.setHgrow(lbl, Priority.ALWAYS);
                row.getChildren().add(lbl);
                aiInsightsBox.getChildren().add(row);
            }
        }
        aiRootArea.setText(current.getAiRootCause() != null ? current.getAiRootCause() : "—");

        // Auto-select NOT OK tab if defects present
        if (!nokL.isEmpty()) resultTabs.getSelectionModel().select(2);
        else resultTabs.getSelectionModel().select(0);
    }

    // ── Batch sidebar ──────────────────────────────────────────────
    private void buildBatchSidebar() {
        VBox sb = new VBox(5);
        sb.setStyle("-fx-background-color:#1E3A5F;-fx-padding:14 10;");
        sb.setPrefWidth(195);

        Label t = new Label("📦  Batch Results (" + results.size() + ")");
        t.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:rgba(255,255,255,.85);-fx-padding:0 0 8 0;");
        sb.getChildren().add(t);

        for (AnalysisResult r : results) {
            String badge = "APPROVE".equals(r.getOverallDecision()) ? "✅" : "⚠️";
            Button b = new Button(badge + " " + r.getGearboxNumber() +
                "\n" + r.getTotalOk() + "OK / " + r.getTotalNotOk() + "NOK");
            b.setStyle("-fx-background-color:rgba(255,255,255,.10);-fx-text-fill:rgba(255,255,255,.88);" +
                "-fx-font-size:11px;-fx-background-radius:6;-fx-cursor:hand;-fx-padding:7 8;-fx-alignment:CENTER_LEFT;");
            b.setPrefWidth(Double.MAX_VALUE);
            b.setOnAction(e -> { current = r; showResults(); });
            sb.getChildren().add(b);
        }
        root.setRight(sb);
    }

    // ── Export ─────────────────────────────────────────────────────
    private void exportExcel() {
        if (current == null) {
            new Alert(Alert.AlertType.WARNING, "Please analyze a PDF first.", ButtonType.OK).showAndWait();
            return;
        }
        DirectoryChooser dc = new DirectoryChooser(); dc.setTitle("Select Output Folder");
        File dir = dc.showDialog(MainApp.primaryStage); if (dir == null) return;
        try {
            File out = svc.exportToExcel(current, dir.getAbsolutePath());
            Alert a = new Alert(Alert.AlertType.INFORMATION);
            a.setTitle("Export Successful"); a.setHeaderText("Excel Report Saved");
            a.setContentText("Saved to:\n" + out.getAbsolutePath()); a.showAndWait();
        } catch (Exception ex) {
            Alert a = new Alert(Alert.AlertType.ERROR); a.setTitle("Export Failed");
            a.setContentText("Error: " + ex.getMessage()); a.showAndWait();
        }
    }

    // ── Helper ─────────────────────────────────────────────────────
    private Button btn(String text, String styleClass, javafx.event.EventHandler<javafx.event.ActionEvent> h) {
        Button b = new Button(text); b.getStyleClass().add(styleClass); b.setOnAction(h); return b;
    }

    public Parent getRoot() { return root; }
}
