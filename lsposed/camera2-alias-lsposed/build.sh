#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
ANDROID_JAR="$SDK/platforms/android-35/android.jar"
BUILD_TOOLS="$SDK/build-tools/35.0.0"
OUT="$ROOT/build"
STUB_OUT="$OUT/stubs"
CLASS_OUT="$OUT/classes"
RES_FLAT="$OUT/res.zip"
UNSIGNED="$OUT/camera2-alias-lsposed-unsigned.apk"
ALIGNED="$OUT/camera2-alias-lsposed-aligned.apk"
SIGNED="$OUT/camera2-alias-lsposed.apk"
KEYSTORE="$ROOT/debug.keystore"

rm -rf "$OUT"
mkdir -p "$STUB_OUT" "$CLASS_OUT" "$OUT/apk" "$OUT/dex" "$OUT/empty-res"

javac -source 8 -target 8 -d "$STUB_OUT" $(find "$ROOT/stubs" -name '*.java' | sort)
jar cf "$OUT/xposed-stubs.jar" -C "$STUB_OUT" .

javac -source 8 -target 8 \
  -classpath "$ANDROID_JAR:$OUT/xposed-stubs.jar" \
  -d "$CLASS_OUT" \
  $(find "$ROOT/src" -name '*.java' | sort)

"$BUILD_TOOLS/d8" \
  --min-api 26 \
  --classpath "$ANDROID_JAR" \
  --output "$OUT/dex" \
  $(find "$CLASS_OUT" -name '*.class' | sort)

"$BUILD_TOOLS/aapt2" compile --dir "$ROOT/res" -o "$RES_FLAT"
"$BUILD_TOOLS/aapt2" link \
  -I "$ANDROID_JAR" \
  --manifest "$ROOT/AndroidManifest.xml" \
  -o "$UNSIGNED" \
  "$RES_FLAT"

cp "$OUT/dex/classes.dex" "$OUT/apk/classes.dex"
mkdir -p "$OUT/apk/assets"
cp "$ROOT/assets/xposed_init" "$OUT/apk/assets/xposed_init"
(cd "$OUT/apk" && zip -qr "$UNSIGNED" classes.dex assets)

"$BUILD_TOOLS/zipalign" -f 4 "$UNSIGNED" "$ALIGNED"

if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -v \
    -keystore "$KEYSTORE" \
    -storepass android \
    -alias androiddebugkey \
    -keypass android \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null
fi

"$BUILD_TOOLS/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-pass pass:android \
  --key-pass pass:android \
  --out "$SIGNED" \
  "$ALIGNED"

"$BUILD_TOOLS/apksigner" verify "$SIGNED"
shasum -a 256 "$SIGNED"
