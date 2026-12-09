# MythicMobs-Folia

Folia/Canvas compatibility patch layer for MythicMobsPremium
5.12.1-SNAPSHOT (build 5866), targeting Canvas 26.1.2 with our
[MythicLib-Folia](https://github.com/vanes430/MythicLib-Folia) fork.

The proprietary base jar is **not** committed: place exactly one jar at
`libs/mythicmobs/MythicMobs-5.12.1-SNAPSHOT.jar` (sha256
`531ef41d2cdb4cbe9a4069fc744311aaa2e7db935f8e99305c46fe633b54ce68`).

```bash
bash tools/scripts/decompile_src.sh   # jar -> work/decompiled/ (Vineflower, shaded lib tree excluded)
# edit only work/patched/, then:
bash tools/scripts/generate_patches.sh
bash tools/scripts/apply_patches.sh   # verify patches replay cleanly from decompiled/
./gradlew clean build                 # -> build/libs/MythicMobs-5.12.1-SNAPSHOT-folia-patched.jar
```

Requires JDK 25 and our MythicLib-Folia build published to Maven local
(`./gradlew :mythiclib-dist:publishToMavenLocal` in that repo).
See `AGENTS.md` for the hard rules.
