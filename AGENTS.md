# AGENTS.md

Agent instructions for this repo. This file only carries the hard rules an agent must not break.

Folia/Canvas compatibility patch layer for MythicMobs. **Base:** MythicMobsPremium
5.12.1-SNAPSHOT (build 5866, sha256
`531ef41d2cdb4cbe9a4069fc744311aaa2e7db935f8e99305c46fe633b54ce68`, vendored locally as
`libs/mythicmobs/MythicMobs-5.12.1-SNAPSHOT.jar` — gitignored, exactly one jar).

## Hard rules

- Edit only `work/patched/`. Never edit `work/decompiled/` (read-only) or `patches/*.patch` directly — regenerate with `tools/scripts/generate_patches.sh`.
- Patched code: Folia schedulers only, called **directly** at the call site (`Bukkit.getGlobalRegionScheduler()`, `getRegionScheduler()`, `getAsyncScheduler()`, entity `getScheduler()`) — call them directly at each call site (repetition is fine; no helper indirection). No FoliaLib anywhere, no `Bukkit.getScheduler()` / `BukkitRunnable`, no new scheduler wrapper class.
- bStats/metrics: the bundled copy schedules through the Bukkit scheduler, which throws on Folia — remove its startup (and the classes) rather than patching around it, matching the AE/PinataParty patch policy.
- Any line added or modified in a patch must be cleaned of obfuscated identifiers: no `var1`/`var2x`/`nullxx` names on touched lines — rename those variables (within their method scope) to meaningful names. Lines you do not touch keep their decompiled names; do not rename wholesale. Strip leftover Lombok annotations (`@Generated`) when touching a file.
- Patch files are generated outputs — never hand-edit them. Headers (minimal `Subject:` + why/what) come from the `patches/meta.toml` mapping (target path → subject/body), composed by the generator (auto-sorted by depth+path and pruned on every generation). Patch numbering is deterministic from scratch on every regeneration (sequential by directory depth, then lexicographic target path; `patches/` is a pure output — delete and regenerate to reproduce it). Reference patches by target path/class, not number alone.
- Dependencies via Maven in `build.gradle.kts`; the proprietary MythicMobs jar lives in `libs/mythicmobs/` (exactly one, or build/decompile fail) and is gitignored. MythicLib classes come from our MythicLib-Folia build (`io.lumine:MythicLib-dist` from Maven local). The shaded third-party tree under `io/lumine/mythic/bukkit/utils/lib/` is never decompiled or edited — it ships via Layer 1 of the build.
- Shell scripts: `set -euo pipefail`, paths resolved from `$SCRIPT_DIR`, no hardcoded absolute paths.
- Java 25 toolchain (dev machine: GraalVM at `/opt/graalvm-25`; Gradle auto-download disabled in `~/.gradle/gradle.properties`).

## Commands

```bash
bash tools/scripts/decompile_src.sh            # MythicMobs jar → work/decompiled/ (latest Vineflower)
bash tools/scripts/apply_patches.sh            # work/decompiled → work/patched + apply patches (non-zero exit on any FAIL)
bash tools/scripts/generate_patches.sh         # regenerate patches/ (headers from patches/meta.toml, numbering by depth+path)
bash tools/scripts/generate_patches.sh <path>  # single-file diff to stdout
./gradlew clean build                          # → build/libs/MythicMobs-<VER>-folia-patched.jar
```

## Pointers

- `work/decompiled/`, `work/patched/`, `build/` are gitignored and regenerable — never commit them.
- Removed classes are inventoried in `removed-classes.txt`.
