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

    // MythicLib-Folia (runtime provider is the MythicLib plugin itself)
    compileOnly(libs.mythiclib.dist)

    // Original MythicMobs jar (local, proprietary — internal classes we reference)
    compileOnly(files(originalJar))
}

// Target source paths touched by patches (from build-info.sh)
val patchedFiles = scriptOutput("patched-files").lines().filter { it.isNotBlank() }

// Removed classes — original-jar copies excluded from Layer 1 entirely (feature removed)
val removedFiles = scriptOutput("removed-files").lines().filter { it.isNotBlank() }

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
