pluginManagement {
    repositories {
        gradlePluginPortal()
        // Fallback for plugin dependencies when the Gradle Plugin Portal fails to serve them
        mavenCentral()
    }
}

plugins {
    // Downloads a matching JDK when the toolchain below (JDK 21) is not installed locally
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "C.B. Connect I.T. - Portfolio - BackEnd"
