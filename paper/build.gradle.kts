plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
}

apply(from = rootProject.file("gradle/convention/eclean-common.gradle"))
apply(from = rootProject.file("gradle/convention/eclean-paper.gradle"))

dependencies {
    implementation(project(":common"))

    implementation(libs.kaml)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.cron.utils)

    // paper / folia-compatible api surface
    compileOnly(libs.paper.api)
    // placeholderAPI
    compileOnly(libs.placeholderapi)
    // bstats
    implementation(libs.bstats.bukkit)

    // mock bukkit
    testImplementation(libs.kotlin.test)
    testImplementation(libs.paper.api)
    testImplementation(libs.mockbukkit)
    testImplementation(libs.slf4j.simple)
}

tasks {
    jar { archiveClassifier.set("internal") } // Runtime input for :universal, not a plugin download.

    processResources {
        filteringCharset = Charsets.UTF_8.name()
        val pluginVersion = project.version.toString()
        inputs.property("pluginVersion", pluginVersion)
        filesMatching("plugin.yml") {
            expand("version" to pluginVersion)
        }
    }
}
