#!/bin/bash
# Gearbox Defect Analyzer v4 - Run Script (macOS / Linux)
# Requirements: Java 17+, Maven 3.6+

echo "========================================"
echo "  Gearbox Defect Analyzer v4"
echo "  AI-Powered Quality Control"
echo "========================================"

# Check Java version
JAVA_VER=$(java -version 2>&1 | head -1 | grep -oP '"\K[\d.]+' | head -1 | cut -d'.' -f1)
if [ -z "$JAVA_VER" ] || [ "$JAVA_VER" -lt 17 ]; then
    echo "ERROR: Java 17 or higher is required."
    echo "Download: https://www.oracle.com/java/technologies/downloads/"
    exit 1
fi

echo "Java $JAVA_VER found."

# Run via Maven
if command -v mvn &> /dev/null; then
    echo "Starting application..."
    mvn javafx:run -q
else
    echo "Maven not found. Trying to run JAR directly..."
    if [ -f "target/GearboxAnalyzer-4.0.0.jar" ]; then
        java -jar target/GearboxAnalyzer-4.0.0.jar
    else
        echo "ERROR: Please install Maven (https://maven.apache.org) and run:"
        echo "  mvn javafx:run"
    fi
fi
