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
val fabricApiVersion = when (minecraftVersion) {
    "26.1.2" -> libs.versions.fabric.api.mc2612.get()
    "26.2" -> libs.versions.fabric.api.mc262.get()
    "26.3" -> libs.versions.fabric.api.mc263.get()
    "26.4" -> libs.versions.fabric.api.mc264.get()
    else -> error("Unsupported Minecraft version: $minecraftVersion")
}

architectury {
    platformSetupLoomIde()
    fabric()
}

val sharedMod = configurations.create("sharedMod") {
    isCanBeConsumed = false
    isTransitive = false
}
val bundledLibraries = configurations.create("bundledLibraries") {
    isCanBeConsumed = false
    exclude(group = "org.slf4j")
    exclude(group = "org.jetbrains", module = "annotations")
    // Minecraft and its text codec use the server's own Gson classes.
    exclude(group = "com.google.code.gson", module = "gson")
}
val productionMods = configurations.create("productionMods") {
    isCanBeConsumed = false
    isTransitive = false
}
configurations.named("compileClasspath") { extendsFrom(sharedMod) }
configurations.named("runtimeClasspath") { extendsFrom(sharedMod) }
configurations.named("developmentFabric") { extendsFrom(sharedMod) }

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    implementation(libs.fabric.loader)
    implementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")
    implementation(project(":common"))
    sharedMod(project(path = ":mod-common", configuration = "apiElements"))
    bundledLibraries(project(path = ":mod-common", configuration = "transformProductionFabric")) {
        isTransitive = false
    }
    bundledLibraries(project(":common"))
    bundledLibraries(libs.adventure.text.serializer.gson)
    productionMods("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")
    testImplementation(libs.kotlin.test)
}

tasks.register<net.fabricmc.loom.task.prod.ServerProductionRunTask>("prodServer") {
    description = "Runs the packaged EClean Fabric mod and required APIs on the production launcher."
    installerVersion.set(libs.versions.fabric.installer)
    val packaged = providers.gradleProperty("fabricSmokeArtifact").map { file(it) }
    val smokeApi = providers.gradleProperty("fabricSmokeApi").map { file(it) }
    val smokeGame = providers.gradleProperty("modSmokeMinecraft")
    if (smokeGame.isPresent) {
        require(packaged.isPresent && smokeApi.isPresent) { "An alternate Fabric runtime needs the packaged mod and the pinned API" }
        this.minecraftVersion.set(smokeGame)
        installPropertiesJar.set(layout.buildDirectory.file("server_properties-smoke-${smokeGame.get()}.jar"))
    }
    if (packaged.isPresent) {
        if (smokeApi.isPresent) mods.setFrom(packaged, smokeApi)
        else mods.setFrom(packaged, productionMods)
    }
    else mods.setFrom(tasks.shadowJar.flatMap { it.archiveFile }, productionMods)
    providers.gradleProperty("compatibilityMod").orNull?.let { mods.from(file(it)) }
    runDir.set(providers.gradleProperty("fabricRunDirectory")
        .map { layout.projectDirectory.dir(it) }
        .orElse(layout.projectDirectory.dir("run/production-$minecraftVersion")))
    programArgs.add("nogui")
    jvmArgs.addAll("-Xms512M", "-Xmx2G")
    javaLauncher.set(javaToolchains.launcherFor {
        languageVersion.set(JavaLanguageVersion.of(25))
    })
}

tasks {
    processResources {
        filteringCharset = Charsets.UTF_8.name()
        val properties = mapOf(
            "version" to project.version,
            "minecraftVersion" to minecraftVersion,
            "crossVersionGames" to crossVersionGames,
            "fabricLoaderVersion" to libs.versions.fabric.loader.get(),
            "fabricApiVersion" to fabricApiVersion,
        )
        inputs.properties(properties)
        filesMatching("fabric.mod.json") {
            if (crossVersionMod) {
                val predicate = crossVersionGames.joinToString(prefix = "[", postfix = "]") { "\"=$it\"" }
                filter { line: String -> line.replace("\"minecraft\": \"\${minecraftVersion}\"", "\"minecraft\": $predicate") }
            }
            expand(properties)
        }
    }
    jar { archiveClassifier.set("dev") }
    shadowJar {
        configurations = listOf(bundledLibraries)
        val suffix = if (crossVersionMod) "fabric" else "fabric-mc$minecraftVersion"
        archiveFileName.set("EClean-Modern-${project.version}-$suffix.jar")
        archiveClassifier.set("")
    }
    build { dependsOn(shadowJar) }
}
