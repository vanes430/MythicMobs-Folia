#!/bin/bash
# Decompile MythicMobs JAR → work/decompiled/
# Always uses the latest Vineflower release (downloaded if tools/vineflower.jar
# is missing or older than the latest upstream release).
# Only MythicMobs' own io.lumine.mythic classes are extracted; the shaded
# third-party tree under io/lumine/mythic/bukkit/utils/lib/ (27 MB of
# relocated libraries) stays in the patched jar via Layer 1 and is never
# decompiled. io/lumine/mythic/lib/** (MythicLib's own classes) is likewise
# excluded — MythicLib is a separate plugin (see ../MythicLib).
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"
MM_DIR="$PROJECT_ROOT/libs/mythicmobs"

# ─── Select the MythicMobs JAR (exactly one, patched output excluded) ───
MM_JARS=()
for jar in "$MM_DIR"/MythicMobs-*.jar; do
  [ -f "$jar" ] || continue
  case "$(basename "$jar")" in
    *folia-patched*) continue ;;
  esac
  MM_JARS+=("$jar")
done
if [ "${#MM_JARS[@]}" -ne 1 ]; then
  echo "Error: Expected exactly 1 MythicMobs JAR in libs/mythicmobs/, found ${#MM_JARS[@]}:" >&2
  printf '  %s\n' "${MM_JARS[@]:-none}" >&2
  echo "Remove stale JARs (build.gradle.kts has the same rule) and retry." >&2
  exit 1
fi
ORIGINAL_JAR="${MM_JARS[0]}"
echo "MythicMobs JAR: $(basename "$ORIGINAL_JAR")"
if command -v sha256sum >/dev/null 2>&1; then
  sha256sum "$ORIGINAL_JAR" | awk '{print "  sha256: " $1}'
else
  shasum -a 256 "$ORIGINAL_JAR" | awk '{print "  sha256: " $1}'
fi

# ─── Fetch latest Vineflower ───
VINEFLOWER_JAR="$PROJECT_ROOT/tools/vineflower.jar"
VINEFLOWER_STAMP="$PROJECT_ROOT/tools/.vineflower-version"

LATEST_TAG=$(curl -fsSL "https://api.github.com/repos/Vineflower/vineflower/releases/latest" \
  | grep -m1 '"tag_name":' | sed -E 's/.*"tag_name": *"([^"]+)".*/\1/' || true)
if [ -z "$LATEST_TAG" ]; then
  # Offline / rate-limited fallback: reuse the cached Vineflower if present.
  if [ -f "$VINEFLOWER_STAMP" ] && [ -f "$VINEFLOWER_JAR" ]; then
    LATEST_TAG=$(cat "$VINEFLOWER_STAMP")
    echo "Warning: could not fetch latest Vineflower version; using cached ${LATEST_TAG}." >&2
  else
    echo "Error: Failed to fetch latest Vineflower version from GitHub." >&2
    exit 1
  fi
fi
echo "Latest Vineflower: ${LATEST_TAG}"

CURRENT_TAG=""
[ -f "$VINEFLOWER_STAMP" ] && CURRENT_TAG=$(cat "$VINEFLOWER_STAMP")
if [ ! -f "$VINEFLOWER_JAR" ] || [ "$CURRENT_TAG" != "$LATEST_TAG" ]; then
  echo "Downloading Vineflower ${LATEST_TAG}..."
  TMP_JAR="$VINEFLOWER_JAR.tmp"
  curl -fsSL "https://github.com/Vineflower/vineflower/releases/download/${LATEST_TAG}/vineflower-${LATEST_TAG}.jar" \
    -o "$TMP_JAR"
  unzip -tqq "$TMP_JAR" >/dev/null || { echo "Error: Downloaded Vineflower JAR is corrupt." >&2; rm -f "$TMP_JAR"; exit 1; }
  mv "$TMP_JAR" "$VINEFLOWER_JAR"
  echo "$LATEST_TAG" > "$VINEFLOWER_STAMP"
fi

# ─── Extract MythicMobs own classes (shaded lib tree excluded) ───
TEMP_DIR="$PROJECT_ROOT/build/temp-extract"
rm -rf "$TEMP_DIR"
mkdir -p "$TEMP_DIR"
echo "Extracting io/lumine/mythic/ classes (excluding bukkit/utils/lib shaded tree)..."
unzip -q "$ORIGINAL_JAR" -d "$TEMP_DIR" 'io/lumine/mythic/*' \
  -x 'io/lumine/mythic/bukkit/utils/lib/*' 'io/lumine/mythic/lib/*'

# ─── Decompile (to temp dir, swap in only on success) ───
mkdir -p "$PROJECT_ROOT/work"
DECOMPILED_TMP="$(mktemp -d "$PROJECT_ROOT/work/.decompiled.XXXXXX")"
trap 'rm -rf "$TEMP_DIR" "$DECOMPILED_TMP"' EXIT
JAVA_CMD="${JAVA_HOME:+$JAVA_HOME/bin/java}"
JAVA_CMD="${JAVA_CMD:-java}"
"$JAVA_CMD" -jar "$VINEFLOWER_JAR" -dgs=1 "$TEMP_DIR" "$DECOMPILED_TMP"

rm -rf "$PROJECT_ROOT/work/decompiled"
mv "$DECOMPILED_TMP" "$PROJECT_ROOT/work/decompiled"
trap - EXIT
rm -rf "$TEMP_DIR"

# ─── Report ───
find "$PROJECT_ROOT/work/decompiled" -name '*.java' | wc -l | xargs echo "Decompilation successful. files placed in work/decompiled/"
