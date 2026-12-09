#!/bin/bash
# Copy work/decompiled → work/patched + apply all patches.
# Exits non-zero if any patch fails (safe for CI / build chains).
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"
DECOMPILED="$PROJECT_ROOT/work/decompiled"
PATCHED="$PROJECT_ROOT/work/patched"
PATCHES_DIR="$PROJECT_ROOT/patches"

if [ ! -d "$DECOMPILED" ]; then
  echo "Error: $DECOMPILED not found. Run decompile_src.sh first." >&2
  exit 1
fi
if [ ! -d "$PATCHES_DIR" ]; then
  echo "Error: $PATCHES_DIR not found." >&2
  exit 1
fi

echo "=== Copying work/decompiled to work/patched ==="
rm -rf "$PATCHED"
cp -a "$DECOMPILED" "$PATCHED"
echo "Done: $(find "$PATCHED" -name '*.java' | wc -l) files"
echo ""
echo "=== Applying patches ==="
ok=0; fail=0; failed_names=""
while IFS= read -r p; do
  name="${p#"$PROJECT_ROOT"/}"
  if git -C "$PROJECT_ROOT" apply --directory=work/patched "$p"; then
    echo "  OK: $name"; ok=$((ok+1))
  else
    echo "  FAIL: $name" >&2; fail=$((fail+1)); failed_names="$failed_names $name"
  fi
done < <(find "$PATCHES_DIR" -name '*.patch' | sort)
if [ $((ok + fail)) -eq 0 ]; then
  echo "Error: No patches found in $PATCHES_DIR — nothing applied." >&2
  exit 1
fi
echo ""
echo "Result: $ok applied, $fail failed"
if [ "$fail" -gt 0 ]; then
  echo "Error: $fail patch(es) failed to apply:$failed_names" >&2
  echo "Fix the failing files in work/patched/, then run generate_patches.sh." >&2
  exit 1
fi
