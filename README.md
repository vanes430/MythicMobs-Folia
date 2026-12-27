# MythicMobs-Folia

Folia/Canvas compatibility patch layer for MythicMobsPremium
5.14.0-SNAPSHOT-local, targeting Canvas 26.1.2 with our
[MythicLib-Folia](https://github.com/vanes430/MythicLib-Folia) fork.

The base jar lives at `libs/mythicmobs/MythicMobs-5.14.0.jar` (sha256
`664ae11591ed8d78638a711eeb95af18ecd776d032c8da6eb24888704f9efefc` —
exactly one jar in that directory). Compile-only NMS/Moonrise/CraftBukkit
classes come from the Paper 26.1.2 server jar (build 74) vendored at
`libs/paper/paper-26.1.2-74.jar` (sha256
`bfdb3db598e2d9b066f65e7e1a3be1acc8b11b3fa38360593375e8dd1d060dac`).

```bash
bash tools/scripts/decompile_src.sh   # jar -> work/decompiled/ (Vineflower, shaded lib tree excluded)
# edit only work/patched/, then:
bash tools/scripts/generate_patches.sh
bash tools/scripts/apply_patches.sh   # verify patches replay cleanly from decompiled/
./gradlew clean build                 # -> build/libs/MythicMobs-5.14.0-folia-patched.jar
```


## Paper library manager (unshaded dependencies)

The patched jar is **7,729,156 bytes (~7.4 MiB)** — down from the original
premium jar's 21,836,163 bytes (~20.8 MiB), a 65% reduction. Two things
were removed from the bundle:

- **Non-v26_1 volatile adapters**: the `VolatileCodeEnabled_v1_20_*` /
  `v1_21_*` / `v26_2` / `v26_3` classes and their `core/volatilecode/v1_*`
  / `v26_2` / `v26_3` implementation trees. On Canvas 26.1.2 only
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
