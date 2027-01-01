plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
    id("com.gradleup.shadow")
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
    shadowJar {
        archiveFileName.set("EClean-Modern-${project.version}-velocity.jar")

        // Let Shadow's Kotlin metadata transformer see every Kotlin module resource.
        filesMatching("META-INF/*.kotlin_module") { duplicatesStrategy = DuplicatesStrategy.INCLUDE }

        // The proxy provides Adventure and logging; backend-only indexes and UI resources are unnecessary here.
        exclude("net/kyori/**", "org/slf4j/**", "eclean/trash-search/**", "config/**", "config.yml", "lang/**")
        relocate("kotlin", "org.meowcat.eclean.relocate.kotlin")
        relocate("kotlinx.serialization", "org.meowcat.eclean.relocate.serialization")
        relocate("com.charleskorn.kaml", "org.meowcat.eclean.relocate.kaml")
        relocate("org.yaml.snakeyaml", "org.meowcat.eclean.relocate.snakeyaml")
    }

    assemble {
        dependsOn(shadowJar)
    }

    jar {
        enabled = false // The shaded jar is the only deployable Velocity artifact.
    }

    processResources {
        filteringCharset = Charsets.UTF_8.name()
        val pluginVersion = project.version.toString()
        inputs.property("pluginVersion", pluginVersion)
        filesMatching("velocity-plugin.json") {
            expand("version" to pluginVersion)
        }
    }
}
