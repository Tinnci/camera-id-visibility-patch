#!/usr/bin/env bash
# Build the camera2_alias_lsposed_config-1.0.zip KernelSU module.
#
# This script:
#   1. Builds the LSPosed hook APK (../build.sh) if not already built.
#   2. Copies the APK into this wrapper/ tree.
#   3. Packages wrapper/ + META-INF into a flashable zip.
#   4. Prints the sha256 of the resulting zip.
#
# Output: ../../build/dist/camera2_alias_lsposed_config-1.0.zip

set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
WRAPPER="$(cd "$(dirname "$0")" && pwd)"
DIST="$ROOT/../../build/dist"
APK_SRC="$ROOT/build/camera2-alias-lsposed.apk"
APK_NAME="camera2-alias-lsposed.apk"
OUT_NAME="camera2_alias_lsposed_config-1.0.zip"

mkdir -p "$DIST"

if [ ! -f "$APK_SRC" ]; then
    echo ">>> APK not found, building..."
    (cd "$ROOT" && ./build.sh)
fi

STAGING="$DIST/.staging-1.0"
rm -rf "$STAGING"
mkdir -p "$STAGING"

# Copy wrapper files (post-fs-data.sh, service.sh, module.prop, modules_config.db, README.md, META-INF/)
cp -R "$WRAPPER/." "$STAGING/"

# Copy the freshly built APK
cp "$APK_SRC" "$STAGING/$APK_NAME"

# Sanity check: must have module.prop and APK
if [ ! -f "$STAGING/module.prop" ]; then
    echo "ERROR: staging missing module.prop" >&2
    exit 1
fi
if [ ! -f "$STAGING/$APK_NAME" ]; then
    echo "ERROR: staging missing $APK_NAME" >&2
    exit 1
fi

OUT_PATH="$DIST/$OUT_NAME"
rm -f "$OUT_PATH"

(
    cd "$STAGING"
    zip -qr "$OUT_PATH" \
        module.prop \
        post-fs-data.sh \
        service.sh \
        modules_config.db \
        README.md \
        "$APK_NAME" \
        META-INF
)

rm -rf "$STAGING"

echo "=== built: $OUT_PATH"
ls -la "$OUT_PATH"
shasum -a 256 "$OUT_PATH"
