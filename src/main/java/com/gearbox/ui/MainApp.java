package com.gearbox.ui;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class MainApp extends Application {
    public static Stage primaryStage;

    @Override
    public void start(Stage stage) {
        primaryStage = stage;
        stage.setTitle("⚙️  Gearbox Defect Analyzer v4 — AI-Powered Quality Control");
        stage.setMinWidth(1200);
        stage.setMinHeight(750);

        AnalyzerScreen screen = new AnalyzerScreen();
        Scene scene = new Scene(screen.getRoot(), 1440, 880);
        scene.getStylesheets().add(
            getClass().getResource("/styles/main.css").toExternalForm());

        stage.setScene(scene);
        stage.centerOnScreen();
        stage.setMaximized(true);
        stage.show();
    }

    public static void main(String[] args) { launch(args); }
}
