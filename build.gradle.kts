plugins {
    java
}

// Build metadata (MythicMobs version, patched targets) comes from
// tools/scripts/build-info.sh — this file only orchestrates. providers.exec
// runs the script at configuration time; a non-zero exit fails the build.
fun scriptOutput(vararg args: String): String =
    providers.exec {
        commandLine(listOf("bash", file("tools/scripts/build-info.sh").absolutePath, *args))
    }.standardOutput.asText.get().trim()

val detectedVersion = scriptOutput("version")
version = detectedVersion
val originalJar = file("libs/mythicmobs/MythicMobs-$detectedVersion.jar")
require(originalJar.exists()) { "MythicMobs jar not found: ${originalJar.absolutePath} (build-info.sh validated exactly one jar in libs/mythicmobs/)" }
val patchedJarName = "MythicMobs-${detectedVersion}-folia-patched.jar"

val extractDir = layout.buildDirectory.dir("extracted")
val patchedClassesDir = layout.buildDirectory.dir("classes/java/main")

// ─── Dependencies ───
// Public libraries come from Maven (Gradle resolves transitives).
// Local jars:
//   - libs/mythicmobs/MythicMobs-<VER>.jar (auto-detected above, gitignored)
//   - io.lumine:MythicLib-dist from Maven local (our MythicLib-Folia build)
repositories {
    mavenCentral()
    maven("https://maven.canvasmc.io/releases")
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://libraries.minecraft.net/")
    maven("https://maven.enginehub.org/repo/") // WorldEdit API (WEPasteSchematicMechanic, Regions)
    maven("https://jitpack.io") // VaultAPI (VaultSupport)
    maven("https://mvn.lumine.io/repository/maven-public/") // MythicCrucible-API (compile-only)
    mavenLocal()
}

dependencies {
    // Server API (Canvas — Folia fork; 26.1.2 line)
    compileOnly(libs.canvas.api)
    compileOnly(libs.bungeecord.chat)
    compileOnly(libs.jetbrains.annotations)
    compileOnly(libs.guava)

    // Decompiled sources retain Lombok annotations (e.g. MythicBukkit getters).
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)

    // Unshaded libraries: provided at runtime by the Paper library loader
    // (plugin.yml `libraries:`), compiled against the same versions bundled
    // in the original jar (see resources/plugin.yml).
    compileOnly(libs.jooq)
    compileOnly(libs.commons.math3)
    compileOnly(libs.commons.lang3)
    compileOnly(libs.caffeine)
    compileOnly(libs.jedis)

    // MythicLib-Folia (runtime provider is the MythicLib plugin itself)
    compileOnly(libs.mythiclib.dist)

    // Paper 26.1.2 server jar (build 74): NMS + CraftBukkit + Moonrise patch
    // classes referenced by the v26_1 volatilecode sources (canvas-api ships
    // none of them). Compile-only; the Canvas server provides them at runtime.
    compileOnly(files("libs/paper/paper-26.1.2-74.jar"))
    // NMS types referenced by the Paper server jar (com.mojang.serialization.Keyable, jspecify annotations)
    compileOnly(libs.datafixerupper)
    compileOnly(libs.jspecify)
    // MythicCrucible API (CrucibleSupport interface signatures; runtime provider is
    // the MythicCrucible plugin itself when installed)
    compileOnly(libs.mythiccrucible.api) { isTransitive = false }
    // Optional plugin APIs referenced by compatibility/integration classes
    compileOnly("com.sk89q.worldedit:worldedit-core:7.4.6")
    compileOnly("com.sk89q.worldedit:worldedit-bukkit:7.4.6")
    compileOnly("net.luckperms:api:5.4")
    compileOnly("com.github.MilkBowl:VaultAPI:1.7") { isTransitive = false }

    // Original MythicMobs jar (local, proprietary — internal classes we reference)
    compileOnly(files(originalJar))
}

// Target source paths touched by patches (from build-info.sh)
val patchedFiles = scriptOutput("patched-files").lines().filter { it.isNotBlank() }

// Removed classes — original-jar copies excluded from Layer 1 entirely (feature removed)
val removedFiles = scriptOutput("removed-files").lines().filter { it.isNotBlank() }

// Resource override paths (Layer 3) — excluded from Layer 1 so overrides actually win
val resourceOverrides = scriptOutput("resource-overrides").lines().filter { it.isNotBlank() }.toSet()

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))

    sourceSets.main {
        java {
            srcDir("work/patched")
            patchedFiles.forEach { include(it) }
        }
    }
}

// ─── Compile Java ───
tasks.named<JavaCompile>("compileJava") {
    options.encoding = "UTF-8"
    inputs.files(fileTree("patches"))
}

// ─── Extract original JAR ───
val extractOriginalJar = tasks.register<Copy>("extractOriginalJar") {
    from(zipTree(originalJar))
    into(extractDir)
}

// ─── Standard Jar Task (Patched) ───
tasks.named<Jar>("jar") {
    dependsOn(extractOriginalJar)
    inputs.dir("patches")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE

    archiveFileName.set(patchedJarName)

    // Layer 1: Original JAR minus patched/removed classes
    from(extractDir) {
        // Metrics trees removed entirely (no leftover empty dir entries)
        exclude("io/lumine/mythic/metrics/**")
        exclude("io/lumine/mythic/bukkit/metrics/**")
        // Every volatile adapter except v26_1 is dead on Canvas 26.1.2
        // (ServerVersion maps 26.1.2 -> v26_1 only). Keep v26_1 + disabled.
        exclude("io/lumine/mythic/core/volatilecode/v1_20_R1/**")
        exclude("io/lumine/mythic/core/volatilecode/v1_20_R3/**")
        exclude("io/lumine/mythic/core/volatilecode/v1_21_R1/**")
        exclude("io/lumine/mythic/core/volatilecode/v1_21_R3/**")
        exclude("io/lumine/mythic/core/volatilecode/v1_21_R4/**")
        exclude("io/lumine/mythic/core/volatilecode/v1_21_R5/**")
        exclude("io/lumine/mythic/core/volatilecode/v1_21_R6/**")
        exclude("io/lumine/mythic/core/volatilecode/v1_21_R7/**")
        exclude("io/lumine/mythic/core/volatilecode/v26_2/**")
        exclude("io/lumine/mythic/core/volatilecode/v26_3/**")
        exclude("io/lumine/mythic/core/volatilecode/VolatileCodeEnabled_v1_20_R1.class")
        exclude("io/lumine/mythic/core/volatilecode/VolatileCodeEnabled_v1_20_R3.class")
        exclude("io/lumine/mythic/core/volatilecode/VolatileCodeEnabled_v1_21_R1.class")
        exclude("io/lumine/mythic/core/volatilecode/VolatileCodeEnabled_v1_21_R3.class")
        exclude("io/lumine/mythic/core/volatilecode/VolatileCodeEnabled_v1_21_R4.class")
        exclude("io/lumine/mythic/core/volatilecode/VolatileCodeEnabled_v1_21_R5.class")
        exclude("io/lumine/mythic/core/volatilecode/VolatileCodeEnabled_v1_21_R6.class")
        exclude("io/lumine/mythic/core/volatilecode/VolatileCodeEnabled_v1_21_R7.class")
        exclude("io/lumine/mythic/core/volatilecode/VolatileCodeEnabled_v26_2.class")
        exclude("io/lumine/mythic/core/volatilecode/VolatileCodeEnabled_v26_3.class")
        // Shaded libraries moved to Paper `libraries:` (see resources/plugin.yml):
        // jOOQ/commons-math3/lang3/pool2/httpclient tree, relocated Caffeine and Jedis.
        exclude("io/lumine/mythic/bukkit/utils/lib/**")
        exclude("io/lumine/mythic/bukkit/utils/caffeine/**")
        exclude("io/lumine/mythic/bukkit/utils/redis/**")
        resourceOverrides.forEach { exclude(it) }
        (patchedFiles + removedFiles).forEach {
            val classPath = it.replace(".java", ".class")
            exclude(classPath)
            exclude(classPath.replace(".class", "\$*.class"))
        }
    }

    // Layer 2: Patched classes (compiled versions override originals)
    from(patchedClassesDir)

    // Layer 3: Resource overrides (only if resources/ exists)
    from("resources")
}
