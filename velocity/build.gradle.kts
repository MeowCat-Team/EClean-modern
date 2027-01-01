plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
}

apply(from = rootProject.file("gradle/convention/eclean-common.gradle"))

dependencies {
    implementation(project(":common"))
    implementation(libs.kaml)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.snakeyaml)

    // Velocity supplies its API and injection/logging libraries. Do not pull its other server dependencies.
    compileOnly("com.velocitypowered:velocity-api:4.4.2") { isTransitive = false }
    compileOnly("com.google.inject:guice:7.0.0") { isTransitive = false }
    compileOnly("org.slf4j:slf4j-api:2.0.18")

    testImplementation(libs.kotlin.test)
}

tasks {
    jar { archiveClassifier.set("internal") } // Runtime input for :universal, not a plugin download.

    processResources {
        filteringCharset = Charsets.UTF_8.name()
        val pluginVersion = project.version.toString()
        inputs.property("pluginVersion", pluginVersion)
        filesMatching("velocity-plugin.json") {
            expand("version" to pluginVersion)
        }
    }
}
