#!/usr/bin/env bash
# Full PRIME ON build.
#
#   sources  -> javac -> D8
#   reference APK -> apktool decode -> remove paid parts -> apktool build
#   check every media3 call of the new code against the reference dex
#   dex -> D8 (min-api 28, DEX 039) -> pack -> sign
#
# Output: dist/PRIME-ON-<versionName>-<versionCode>.apk
set -euo pipefail
cd "$(dirname "$0")/.."

export JAVA_HOME="${PRIMEON_JAVA_HOME:-$PWD/.toolchain/py/jdk4py/java-runtime}"
JAVA="$JAVA_HOME/bin/java"
JAVAC="$JAVA -cp .toolchain/javac/tools.jar com.sun.tools.javac.Main"
APKTOOL="$JAVA -Xmx2g -jar .toolchain/apktool2/apktool.jar"
FRAMEWORK="-p .toolchain/framework"
# APK the build starts from: the reference APK, or the previous PRIME ON release on CI
BASE_APK="${BASE_APK:-work/xapk/base.apk}"
BOOT=".toolchain/android-sdk/android-28.jar"
KEYSTORE=".toolchain/keys/primeon.jks"
PASSFILE=".toolchain/keys/keystore.pass"

VERSION_CODE=$(sed -n 's/.*VERSION_CODE = \([0-9]*\).*/\1/p' src/com/primeon/app/App.java)
VERSION_NAME=$(sed -n 's/.*VERSION_NAME = "\([^"]*\)".*/\1/p' src/com/primeon/app/App.java)
OUT="dist/PRIME-ON-${VERSION_NAME}-${VERSION_CODE}.apk"
echo "== PRIME ON ${VERSION_NAME} (${VERSION_CODE})"

mkdir -p build dist

echo "== 1/8 compiling sources"
./tools/compile.sh >/dev/null

echo "== 2/8 decoding base APK ($BASE_APK)"
rm -rf work/app
$APKTOOL d -f $FRAMEWORK -o work/app "$BASE_APK" >/dev/null

echo "== 3/8 removing paid parts, writing manifest and logo"
python3 tools/prepare.py work/app

echo "== 4/8 checking the media3 calls against the reference dex"
mkdir -p build/tools
$JAVAC -encoding UTF-8 -source 8 -target 8 -nowarn -bootclasspath "$BOOT" \
  -cp .toolchain/apktool2/apktool.jar -d build/tools tools/java/Disassemble.java 2>/dev/null
rm -rf build/app-smali
$JAVA -cp build/tools:.toolchain/apktool2/apktool.jar Disassemble build/dex/classes.dex build/app-smali >/dev/null
python3 tools/check_app_refs.py build/app-smali work/app

echo "== 5/8 rebuilding"
$APKTOOL b $FRAMEWORK work/app -o build/primeon-raw.apk >/dev/null

echo "== 6/8 re-dexing (Android 9+)"
python3 tools/redex.py build/primeon-raw.apk build/dex/classes.dex build/final-dex

echo "== 7/8 packing"
python3 tools/pack.py build/primeon-raw.apk build/final-dex build/primeon-unsigned.apk

echo "== 8/8 signing"
if [ "${SKIP_SIGN:-0}" = "1" ]; then
  echo "signing skipped (SKIP_SIGN=1): build/primeon-unsigned.apk"
  ls -la build/primeon-unsigned.apk
  exit 0
fi
if [ ! -f "$KEYSTORE" ] && [ -n "${PRIMEON_KEYSTORE_B64:-}" ]; then
  # CI: the key comes from the repository secrets, never from the repository
  mkdir -p .toolchain/keys
  printf '%s' "$PRIMEON_KEYSTORE_B64" | base64 -d > "$KEYSTORE"
  printf '%s' "${PRIMEON_KEYSTORE_PASS:?PRIMEON_KEYSTORE_B64 is set but PRIMEON_KEYSTORE_PASS is not}" > "$PASSFILE"
  chmod 600 "$PASSFILE"
  echo "restored keystore from PRIMEON_KEYSTORE_B64"
fi
if [ ! -f "$KEYSTORE" ]; then
  mkdir -p .toolchain/keys
  PASS=$(head -c 32 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 28)
  printf '%s' "$PASS" > "$PASSFILE"
  chmod 600 "$PASSFILE"
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore "$KEYSTORE" -storetype PKCS12 \
    -storepass "$PASS" -keypass "$PASS" -alias primeon -keyalg RSA -keysize 2048 \
    -validity 10000 -dname "CN=PRIME ON, O=PRIME ON, C=BR" >/dev/null
  echo "created keystore $KEYSTORE (keep it: updates must be signed with the same key)"
fi
PASS=$(cat "$PASSFILE")
$JAVA -jar .toolchain/signer2/apksigner.jar sign --ks "$KEYSTORE" \
  --ks-pass "pass:$PASS" --key-pass "pass:$PASS" --ks-key-alias primeon \
  --out "$OUT" build/primeon-unsigned.apk
# verified against API 21 so that v1, v2 and v3 are all checked
$JAVA -jar .toolchain/signer2/apksigner.jar verify --min-sdk-version 21 --verbose --print-certs "$OUT" \
  | grep -v '^WARNING' | head -12

echo "== done: $OUT"
ls -la "$OUT"
