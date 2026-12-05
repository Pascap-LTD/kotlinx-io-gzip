pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "kotlinx-io-gzip"
include(":library")

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")
