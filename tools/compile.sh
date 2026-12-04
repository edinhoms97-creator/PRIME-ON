#!/usr/bin/env bash
# Compiles the PRIME ON sources (Java 8, no lambdas) and converts them to classes.dex.
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME="${PRIMEON_JAVA_HOME:-$PWD/.toolchain/py/jdk4py/java-runtime}"
JAVAC="$JAVA_HOME/bin/java -cp .toolchain/javac/tools.jar com.sun.tools.javac.Main"
BOOT=".toolchain/android-sdk/android-28.jar"
rm -rf build/classes-stubs build/classes-app build/dex
mkdir -p build/classes-stubs build/classes-app build/dex

$JAVAC -encoding UTF-8 -source 8 -target 8 -nowarn -bootclasspath "$BOOT" -d build/classes-stubs \
  $(find stubs -name '*.java' | sort)

$JAVAC -encoding UTF-8 -source 8 -target 8 -nowarn -bootclasspath "$BOOT" -cp build/classes-stubs \
  -d build/classes-app $(find src -name '*.java' | sort)

# D8 only receives the app classes: the media3 stubs must never end up in the APK.
$JAVA_HOME/bin/java -cp .toolchain/jadxmcp/jadx-mcp.jar com.android.tools.r8.D8 \
  --min-api 28 --lib "$BOOT" --output build/dex \
  $(find build/classes-app -name '*.class' | sort)

ls -la build/dex
