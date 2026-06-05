#!/usr/bin/env bash
set -euo pipefail

usage() {
  echo "usage: $0 <file> <offset-hex> <expected-hex> <replacement-hex>" >&2
}

if [ "$#" -ne 4 ]; then
  usage
  exit 2
fi

file=$1
offset_hex=${2#0x}
expected_hex=$(printf '%s' "$3" | tr -d '[:space:]')
replacement_hex=$(printf '%s' "$4" | tr -d '[:space:]')

if [ ! -f "$file" ]; then
  echo "missing file: $file" >&2
  exit 1
fi

if [ -z "$replacement_hex" ] || [ $(( ${#replacement_hex} % 2 )) -ne 0 ]; then
  echo "replacement hex must contain an even number of hex digits" >&2
  exit 1
fi

offset=$((16#$offset_hex))
byte_len=$(( ${#replacement_hex} / 2 ))

actual_hex=$(dd if="$file" bs=1 skip="$offset" count="$byte_len" 2>/dev/null | xxd -p -c 9999)

if [ -n "$expected_hex" ] && [ "$actual_hex" != "$expected_hex" ]; then
  echo "byte check failed for $file at 0x$offset_hex" >&2
  echo "expected: $expected_hex" >&2
  echo "actual:   $actual_hex" >&2
  exit 1
fi

tmp=$(mktemp)
trap 'rm -f "$tmp"' EXIT
printf '%s' "$replacement_hex" | xxd -r -p > "$tmp"
dd if="$tmp" of="$file" bs=1 seek="$offset" conv=notrunc 2>/dev/null
echo "patched $file at 0x$offset_hex"

