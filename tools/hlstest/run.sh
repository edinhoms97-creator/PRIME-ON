#!/usr/bin/env bash
# Runs the HLS bridge (src/com/primeon/app/net/HlsStream.java) against an in-memory server.
#
# The bridge is the piece that lets the progressive pipeline play .m3u8 streams; it is plain
# Java on top of the media3 DataSource interface, so it can be exercised on the JVM with the
# small fakes of this folder (android.net.Uri, DataSpec, DataSource).
set -euo pipefail
cd "$(dirname "$0")/../.."
export JAVA_HOME="${PRIMEON_JAVA_HOME:-$PWD/.toolchain/py/jdk4py/java-runtime}"
JAVA="$JAVA_HOME/bin/java"
JAVAC="$JAVA -cp .toolchain/javac/tools.jar com.sun.tools.javac.Main"
BOOT=".toolchain/android-sdk/android-28.jar"
OUT="build/hlstest"
rm -rf "$OUT"
mkdir -p "$OUT"
# shellcheck disable=SC2046
$JAVAC -encoding UTF-8 -source 8 -target 8 -nowarn -bootclasspath "$BOOT" -d "$OUT" \
  $(find tools/hlstest -name '*.java' | sort) src/com/primeon/app/net/HlsStream.java 2>&1 \
  | grep -v '^warning' || true
$JAVA -cp "$OUT" com.primeon.app.net.HlsStreamTest
