plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
    alias(libs.plugins.architectury.loom)
    alias(libs.plugins.architectury.plugin)
    id("com.gradleup.shadow")
}

apply(from = rootProject.file("gradle/convention/eclean-mod.gradle"))
apply(from = rootProject.file("gradle/convention/eclean-mod-shading.gradle"))

val minecraftVersion = providers.gradleProperty("minecraftVersion").getOrElse("26.1.2")
val crossVersionMod = extra["crossVersionModEnabled"] as Boolean
val crossVersionGames = (extra["crossVersionModGames"] as List<*>).map { it.toString() }
val neoforgeVersion = when (minecraftVersion) {
    "26.1.2" -> libs.versions.neoforge.mc2612.get()
    "26.2" -> libs.versions.neoforge.mc262.get()
    "26.3" -> libs.versions.neoforge.mc263.get()
    // Pinned so the shared build configures for 26.4. A NeoForge 26.4 artifact is not published yet.
    "26.4" -> libs.versions.neoforge.mc264.get()
    else -> error("Unsupported Minecraft version: $minecraftVersion")
}

architectury {
    platformSetupLoomIde()
    neoForge()
}

val sharedMod = configurations.create("sharedMod") {
    isCanBeConsumed = false
    isTransitive = false
}
val bundledLibraries = configurations.create("bundledLibraries") {
    isCanBeConsumed = false
    exclude(group = "org.slf4j")
    exclude(group = "org.jetbrains", module = "annotations")
    exclude(group = "com.google.code.gson", module = "gson")
}
val productionMods = configurations.create("productionMods") {
    isCanBeConsumed = false
    isTransitive = false
}
val productionInstaller = configurations.create("productionInstaller") {
    isCanBeConsumed = false
    isTransitive = false
}
configurations.named("compileClasspath") { extendsFrom(sharedMod) }
configurations.named("runtimeClasspath") { extendsFrom(sharedMod) }
configurations.named("developmentNeoForge") { extendsFrom(sharedMod) }

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    neoForge("net.neoforged:neoforge:$neoforgeVersion")
    implementation(project(":common"))
    sharedMod(project(path = ":mod-common", configuration = "apiElements"))
    bundledLibraries(project(path = ":mod-common", configuration = "transformProductionNeoForge")) {
        isTransitive = false
    }
    bundledLibraries(project(":common"))
    bundledLibraries(libs.adventure.text.serializer.gson)
    productionInstaller("net.neoforged:neoforge:$neoforgeVersion:installer")
    testImplementation(libs.kotlin.test)
}

val productionRunDirectory = providers.gradleProperty("neoforgeRunDirectory")
    .map { layout.projectDirectory.dir(it) }
    .orElse(layout.projectDirectory.dir("run/production-$minecraftVersion"))
val productionJava = javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(25)) }
val smokeInstaller = providers.gradleProperty("neoforgeSmokeInstaller").map { file(it) }
val smokeVersion = providers.gradleProperty("neoforgeSmokeVersion")
val runtimeNeoForge = smokeVersion.getOrElse(neoforgeVersion)
require(smokeInstaller.isPresent == smokeVersion.isPresent &&
    (!smokeInstaller.isPresent || providers.gradleProperty("neoforgeSmokeArtifact").isPresent)) {
    "An alternate NeoForge runtime needs the packaged mod and the pinned installer/version"
}

val installProductionServer = tasks.register<JavaExec>("installProductionServer") {
    description = "Installs the checksum-verified, fixed NeoForge production server into its run directory."
    classpath = if (smokeInstaller.isPresent) files(smokeInstaller) else productionInstaller
    mainClass.set("net.minecraftforge.installer.SimpleInstaller")
    javaLauncher.set(productionJava)
    inputs.property("neoforgeVersion", runtimeNeoForge)
    outputs.file(productionRunDirectory.map {
        it.file("libraries/net/neoforged/neoforge/$runtimeNeoForge/win_args.txt")
    })
    outputs.file(productionRunDirectory.map {
        it.file("libraries/net/neoforged/neoforge/$runtimeNeoForge/unix_args.txt")
    })
    doFirst {
        val directory = productionRunDirectory.get().asFile
        directory.mkdirs()
        workingDir(directory)
        args("--installServer", directory.absolutePath)
    }
}
val prepareProductionMods = tasks.register<Copy>("prepareProductionMods") {
    val packaged = providers.gradleProperty("neoforgeSmokeArtifact").map { file(it) }
    if (packaged.isPresent) from(packaged, productionMods)
    else from(tasks.shadowJar.flatMap { it.archiveFile }, productionMods)
    providers.gradleProperty("compatibilityMod").orNull?.let { from(file(it)) }
    into(productionRunDirectory.map { it.dir("mods") })
}
tasks.register<Exec>("prodServer") {
    description = "Runs the packaged EClean NeoForge mod on the production server."
    dependsOn(installProductionServer, prepareProductionMods)
    standardInput = System.`in`
    doFirst {
        val directory = productionRunDirectory.get().asFile
        workingDir(directory)
        val arguments = if (System.getProperty("os.name").startsWith("Windows")) "win_args.txt" else "unix_args.txt"
        commandLine(
            productionJava.get().executablePath.asFile.absolutePath,
            "-Xms512M", "-Xmx2G",
            "@libraries/net/neoforged/neoforge/$runtimeNeoForge/$arguments",
            "nogui",
        )
    }
}

tasks {
    processResources {
        filteringCharset = Charsets.UTF_8.name()
        val properties = mapOf(
            "version" to project.version,
            "minecraftVersionRange" to (if (crossVersionMod) crossVersionGames else listOf(minecraftVersion))
                .joinToString(",") { "[$it]" },
            // NeoForge itself enforces that its build and the running Minecraft match.
            "neoforgeVersionRange" to if (crossVersionMod) "[26.1.0.19-beta,26.5)" else "[$neoforgeVersion,${when (minecraftVersion) {
                "26.1.2" -> "26.1.3"
                "26.2" -> "26.3"
                "26.3" -> "26.4"
                else -> "26.5"
            }})",
        )
        inputs.properties(properties)
        filesMatching("META-INF/neoforge.mods.toml") { expand(properties) }
    }
    jar { archiveClassifier.set("dev") }
    shadowJar {
        configurations = listOf(bundledLibraries)
        val suffix = if (crossVersionMod) "neoforge" else "neoforge-mc$minecraftVersion"
        archiveFileName.set("EClean-Modern-${project.version}-$suffix.jar")
        archiveClassifier.set("")
    }
    build { dependsOn(shadowJar) }
}
