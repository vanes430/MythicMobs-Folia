#!/bin/bash
# Build-time metadata for build.gradle.kts (invoked via providers.exec).
# Stdout is machine-read by Gradle — diagnostics go to stderr only.
# Modes:
#   version             detected MythicMobs version (exactly one jar in libs/mythicmobs/)
#   patched-files       target paths from patches/*.patch diff headers (sorted, unique)
#   removed-files       source paths from removed-classes.txt (classes excluded from the jar)
set -euo pipefail
export LC_ALL=C

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"

case "${1:-}" in
  version)
    jars=()
    for jar in "$PROJECT_ROOT/libs/mythicmobs"/MythicMobs-*.jar; do
      [ -f "$jar" ] || continue
      case "$(basename "$jar")" in
        *folia-patched*) continue ;;
      esac
      jars+=("$jar")
    done
    if [ "${#jars[@]}" -ne 1 ]; then
      echo "Error: Expected exactly 1 MythicMobs JAR in libs/mythicmobs/, found ${#jars[@]}:" >&2
      printf '  %s\n' "${jars[@]:-none}" >&2
      echo "Remove stale JARs (build.gradle.kts has the same rule) and retry." >&2
      exit 1
    fi
    name="$(basename "${jars[0]}")"
    version="${name#MythicMobs-}"
    printf '%s\n' "${version%.jar}"
    ;;
  patched-files)
    find "$PROJECT_ROOT/patches" -name '*.patch' -print0 | sort -z | while IFS= read -r -d '' patch; do
      grep -m1 '^diff --git' "$patch" | sed 's|.* b/||'
    done | sort -u
    ;;
  removed-files)
    { grep -v '^#' "$PROJECT_ROOT/removed-classes.txt" | grep -v '^$' | sort; } || true
    ;;
  resource-overrides)
    (cd "$PROJECT_ROOT/resources" && find . -type f | sed 's|^\./||' | sort)
    ;;
  *)
    echo "Usage: $0 <version|patched-files|removed-files|resource-overrides>" >&2
    exit 1
    ;;
esac
