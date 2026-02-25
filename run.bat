@echo off
echo ========================================
echo   Gearbox Defect Analyzer v4
echo   AI-Powered Quality Control
echo ========================================
echo.

where mvn >nul 2>&1
if %ERRORLEVEL% == 0 (
    echo Starting with Maven...
    mvn javafx:run
) else (
    echo Maven not found. Trying JAR...
    if exist target\GearboxAnalyzer-4.0.0.jar (
        java -jar target\GearboxAnalyzer-4.0.0.jar
    ) else (
        echo ERROR: Install Maven from https://maven.apache.org then run:
        echo   mvn javafx:run
    )
)
pause
