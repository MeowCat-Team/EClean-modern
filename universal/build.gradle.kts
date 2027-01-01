import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import java.util.zip.ZipFile

plugins {
    java
    id("com.gradleup.shadow")
    id("xyz.jpenilla.run-paper")
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }

dependencies {
    implementation(project(":paper"))
    implementation(project(":velocity"))
}

val packagedPlugin = tasks.named<ShadowJar>("shadowJar") {
    archiveFileName.set("EClean-Modern-${project.version}-universal.jar")
    // Supply each entrypoint and common library from its unshaded input exactly once.
    // Server/proxy APIs, Adventure, and logging are owned by the host classloader.
    exclude("net/kyori/**", "org/slf4j/**", "META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA")
    filesMatching("META-INF/*.kotlin_module") { duplicatesStrategy = DuplicatesStrategy.INCLUDE }
    relocate("org.bstats", "org.meowcat.eclean.relocate.bstats")
    relocate("kotlin", "org.meowcat.eclean.relocate.kotlin")
    relocate("kotlinx.serialization", "org.meowcat.eclean.relocate.serialization")
    relocate("com.charleskorn.kaml", "org.meowcat.eclean.relocate.kaml")
    relocate("org.yaml.snakeyaml", "org.meowcat.eclean.relocate.snakeyaml")
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

tasks.jar { enabled = false }
tasks.assemble { dependsOn(packagedPlugin) }

val verifyUniversalJar = tasks.register("verifyUniversalJar") {
    val archive = packagedPlugin.flatMap { it.archiveFile }
    val version = project.version.toString()
    inputs.file(archive)
    inputs.property("version", version)
    doLast {
        ZipFile(archive.get().asFile).use { jar ->
            val files = jar.entries().asSequence().filterNot { it.isDirectory }.map { it.name }.toList()
            check(files.size == files.toSet().size) { "The universal plugin contains duplicate files" }
            val required = listOf(
                "plugin.yml", "velocity-plugin.json", "lang/en_us.yml", "config/normal/config.yml",
                "config-sync/settings.yml", "config-sync/draft/default.yml",
                "org/meowcat/eclean/EClean.class", "org/meowcat/eclean/velocity/ECleanVelocity.class",
                "org/meowcat/eclean/relocate/kotlin/Unit.class",
            )
            check(files.containsAll(required) && files.any { it.startsWith("eclean/trash-search/") }) {
                "Missing entrypoint, library or resource: ${required - files.toSet()}"
            }
            fun read(name: String) = jar.getInputStream(jar.getEntry(name)).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val paper = read("plugin.yml")
            check(paper.lineSequence().toSet().containsAll(listOf(
                "version: $version", "main: org.meowcat.eclean.EClean", "folia-supported: true",
            ))) { "Paper plugin metadata does not match the universal artifact" }
            val velocity = read("velocity-plugin.json")
            check(Regex("\"version\"\\s*:\\s*\"${Regex.escape(version)}\"").containsMatchIn(velocity))
            check(Regex("\"main\"\\s*:\\s*\"org\\.meowcat\\.eclean\\.velocity\\.ECleanVelocity\"").containsMatchIn(velocity))
            val hostPackages = listOf("org/bukkit/", "io/papermc/", "com/velocitypowered/", "com/google/inject/", "net/kyori/", "org/slf4j/")
            check(files.none { file -> file.endsWith(".class") && hostPackages.any(file::startsWith) }) {
                "The universal plugin packages an API supplied by the host"
            }
            check("fabric.mod.json" !in files && "META-INF/neoforge.mods.toml" !in files) {
                "The universal plugin must not be used as a mod"
            }
        }
    }
}

tasks.check { dependsOn(verifyUniversalJar) }

runPaper { folia.registerTask() }
tasks.runServer { minecraftVersion("26.1.2") }
