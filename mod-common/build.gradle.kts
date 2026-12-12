plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
    alias(libs.plugins.architectury.loom)
    alias(libs.plugins.architectury.plugin)
}

apply(from = rootProject.file("gradle/convention/eclean-mod.gradle"))

val minecraftVersion = providers.gradleProperty("minecraftVersion").getOrElse("26.1.2")

architectury {
    common("fabric", "neoforge")
}

// Minecraft 26.4 changed two native APIs EClean uses: Slot gained a required Slot.Section
// argument, and command registration rejects bare Brigadier argument types and suggestion
// providers in favour of SerializableArgument and CustomSuggestion. Keep one shared
// implementation and add only the small version-specific bridges under src/mc264 or
// src/mclegacy.
val nativeVariant = if (minecraftVersion == "26.4") "mc264" else "mclegacy"
kotlin.sourceSets.named("main") {
    kotlin.srcDir(layout.projectDirectory.dir("src/$nativeVariant/kotlin"))
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    api(project(":common"))
    // Compile-only Mixin API; no loader implementation or Architectury API is required at runtime.
    compileOnly(libs.fabric.loader)
    api(libs.adventure.text.serializer.gson) {
        exclude(group = "com.google.code.gson", module = "gson")
    }
    implementation(libs.kaml)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.cron.utils)
    testImplementation(libs.kotlin.test)
}
