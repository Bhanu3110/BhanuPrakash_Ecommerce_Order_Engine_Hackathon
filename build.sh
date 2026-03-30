#!/bin/bash
# ─────────────────────────────────────────────────────────
#  E-Commerce Order Engine – Build & Run Script
#  Requires: Java 17+ (JDK)
# ─────────────────────────────────────────────────────────

set -e

SRC_DIR="src/main/java"
OUT_DIR="out"
MAIN_CLASS="com.ecommerce.cli.Main"
JAR_NAME="ecommerce-engine.jar"

echo "─────────────────────────────────────────────────────────"
echo "  E-Commerce Order Engine – Build Script"
echo "─────────────────────────────────────────────────────────"

# Check Java version
if ! command -v javac &> /dev/null; then
    echo "  ❌ javac not found. Please install JDK 17+."
    echo "     Ubuntu/Debian : sudo apt install openjdk-21-jdk"
    echo "     macOS         : brew install openjdk@21"
    echo "     Windows       : https://adoptium.net"
    exit 1
fi

JAVA_VER=$(javac -version 2>&1 | awk '{print $2}' | cut -d. -f1)
if [ "$JAVA_VER" -lt 17 ]; then
    echo "  ❌ Java 17+ required. Found Java $JAVA_VER."
    exit 1
fi
echo "  ✅ Java $JAVA_VER detected."

# Compile
echo "  🔨 Compiling..."
mkdir -p "$OUT_DIR"
find "$SRC_DIR" -name "*.java" > sources.txt
javac --release 17 -d "$OUT_DIR" @sources.txt
rm -f sources.txt
echo "  ✅ Compilation successful."

# Build JAR
echo "  📦 Packaging JAR..."
echo "Main-Class: $MAIN_CLASS" > manifest.txt
jar cfm "$JAR_NAME" manifest.txt -C "$OUT_DIR" .
rm -f manifest.txt
echo "  ✅ JAR created: $JAR_NAME"

echo ""
echo "─────────────────────────────────────────────────────────"
echo "  Run with:  java -jar $JAR_NAME"
echo "  Or:        java -cp $OUT_DIR $MAIN_CLASS"
echo "─────────────────────────────────────────────────────────"
