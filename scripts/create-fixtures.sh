#!/usr/bin/env bash
set -euo pipefail

ROOT=$(cd "$(dirname "$0")/.." && pwd)
FIXTURES="$ROOT/local/fixtures"
mkdir -p "$FIXTURES"

write_hex_at() {
  local file=$1
  local offset_hex=${2#0x}
  local hex=$3
  local offset=$((16#$offset_hex))
  local tmp
  tmp=$(mktemp)
  printf '%s' "$hex" | xxd -r -p > "$tmp"
  dd if="$tmp" of="$file" bs=1 seek="$offset" conv=notrunc 2>/dev/null
  rm -f "$tmp"
}

truncate -s $((0x86000)) "$FIXTURES/camera-service32.so"
truncate -s $((0x13000)) "$FIXTURES/provider32.so"

write_hex_at "$FIXTURES/camera-service32.so" 85b40 89f0baef6067d4f8c41001a889f0b8ee
write_hex_at "$FIXTURES/provider32.so" 12ee0 132816dc

echo "fixtures written to $FIXTURES"

