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


## Paper library manager (unshaded dependencies)

The patched jar is **7,151,771 bytes (~6.8 MiB)** — down from the original
premium jar's 19,924,251 bytes (~19.0 MiB), a 64% reduction. Two things
were removed from the bundle:

- **Pre-26.1 volatile adapters** (~1.3 MiB compressed): the
  `VolatileCodeEnabled_v1_20_*` / `v1_21_*` classes and their
  `core/volatilecode/v1_*` implementation trees. On Canvas 26.1.2 only
  `VolatileCodeEnabled_v26_1` is ever selected, so the rest was dead weight.
- **Shaded libraries** now resolved through Paper's library manager
  (`libraries:` in `plugin.yml`) instead of being relocated inside the jar
  under `io/lumine/mythic/bukkit/utils/lib/**`, `utils/caffeine/**` and
  `utils/redis/**` (~9.5 MiB compressed): jOOQ 3.20.5, commons-math3 3.6.1,
  commons-lang3 3.2.1, Caffeine 3.1.8 and Jedis 3.7.1 — the exact versions
  bundled in the original jar (commons-pool2 and the HTTP client tree come
  along transitively / were unreferenced). Patched sources import the
  original packages (`org.jooq.*`, `org.apache.commons.*`,
  `com.github.benmanes.caffeine.*`, `redis.clients.jedis.*`); Paper
  downloads the libraries once into the server's library cache on first
  start and shares them with other plugins using the same coordinates.

What remains bundled is MythicMobs' own code, its `api`/`core`/`bukkit`
implementation, the v26_1 volatile adapter, and the small shaded trees
that have no maintained Maven artifacts (LumineUtils helpers, Rhino,
exp4j, shaded SnakeYAML-adjacent utilities under `org/`/`com/` roots).

Requires JDK 25 and our MythicLib-Folia build published to Maven local
(`./gradlew :mythiclib-dist:publishToMavenLocal` in that repo).
See `AGENTS.md` for the hard rules.
