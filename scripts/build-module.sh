#!/usr/bin/env bash
set -euo pipefail

usage() {
  echo "usage: $0 <profile.conf>" >&2
}

if [ "$#" -ne 1 ]; then
  usage
  exit 2
fi

ROOT=$(cd "$(dirname "$0")/.." && pwd)
PROFILE=$1

if [ ! -f "$PROFILE" ]; then
  echo "missing profile: $PROFILE" >&2
  exit 1
fi

# shellcheck disable=SC1090
source "$PROFILE"

: "${MODULE_ID:?missing MODULE_ID}"
: "${MODULE_NAME:?missing MODULE_NAME}"
: "${MODULE_VERSION:?missing MODULE_VERSION}"
: "${MODULE_VERSION_CODE:?missing MODULE_VERSION_CODE}"
: "${MODULE_AUTHOR:?missing MODULE_AUTHOR}"
: "${MODULE_DESCRIPTION:?missing MODULE_DESCRIPTION}"

if [ "${#PATCH_ENTRIES[@]}" -eq 0 ]; then
  echo "profile has no PATCH_ENTRIES" >&2
  exit 1
fi

WORK="$ROOT/build/module"
DIST="$ROOT/build/dist"
rm -rf "$WORK"
mkdir -p "$WORK" "$DIST"
cp -R "$ROOT/module/." "$WORK/"

{
  printf 'id=%s\n' "$MODULE_ID"
  printf 'name=%s\n' "$MODULE_NAME"
  printf 'version=%s\n' "$MODULE_VERSION"
  printf 'versionCode=%s\n' "$MODULE_VERSION_CODE"
  printf 'author=%s\n' "$MODULE_AUTHOR"
  printf 'description=%s\n' "$MODULE_DESCRIPTION"
} > "$WORK/module.prop"
rm -f "$WORK/module.prop.in"

for entry in "${PATCH_ENTRIES[@]}"; do
  IFS='|' read -r src dst offset expected replacement <<< "$entry"
  if [ -z "$src" ] || [ -z "$dst" ] || [ -z "$offset" ] || [ -z "$replacement" ]; then
    echo "invalid PATCH_ENTRIES item: $entry" >&2
    exit 1
  fi
  src_path=$src
  if [ "${src_path#/}" = "$src_path" ]; then
    src_path="$ROOT/$src_path"
  fi
  if [ ! -f "$src_path" ]; then
    echo "missing input blob: $src_path" >&2
    exit 1
  fi
  out_path="$WORK/$dst"
  mkdir -p "$(dirname "$out_path")"
  cp "$src_path" "$out_path"
  "$ROOT/scripts/patch-bytes.sh" "$out_path" "$offset" "$expected" "$replacement"
done

find "$WORK" -type f -name '*.sh' -exec chmod 0755 {} +
chmod 0755 "$WORK/META-INF/com/google/android/update-binary"

zip_name="${MODULE_ID}-${MODULE_VERSION}.zip"
(
  cd "$WORK"
  zip -qr "$DIST/$zip_name" .
)

sha256sum "$DIST/$zip_name" > "$DIST/$zip_name.sha256"
echo "$DIST/$zip_name"
