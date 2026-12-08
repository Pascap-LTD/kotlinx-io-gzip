import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.vanniktech.mavenPublish)
}

group = "eu.pascap"
version = System.getenv("RELEASE_VERSION") ?: "1.0.0"

val appleTargets = listOf("iosArm64", "iosSimulatorArm64", "watchosArm64")

kotlin {
    jvm()
    android {
        namespace = "eu.pascap.kotlinxIoGzip"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()

        withJava() // enable java compilation support
        withHostTestBuilder {}.configure {}
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }

        compilerOptions {
            jvmTarget = JvmTarget.JVM_17
        }
    }
    iosArm64()
    iosSimulatorArm64()
    watchosArm64()

    sourceSets {
        all {
            languageSettings.apply {
                // Required for CPointer etc. since Kotlin 1.9.
                optIn("kotlinx.cinterop.ExperimentalForeignApi")
                // Required for Contract API. since Kotlin 1.3.
                optIn("kotlin.contracts.ExperimentalContracts")
            }
        }
        val commonMain = getByName("commonMain")
        commonMain.dependencies {
            implementation(libs.kotlinx.io.core)
        }

        val commonTest = getByName("commonTest")
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }

        val jvmMain = getByName("jvmMain")

        androidMain {
            dependsOn(jvmMain)
        }

        val nativeMain = create("nativeMain") {
            dependsOn(commonMain)
        }
        val nativeTest = create("nativeTest") {
            dependsOn(commonTest)
        }

        appleTargets.forEach { target ->
            get("${target}Main").dependsOn(nativeMain)
            get("${target}Test").dependsOn(nativeTest)
        }
    }
}

mavenPublishing {
    publishToMavenCentral()

    signAllPublications()

    coordinates(group.toString(), "kotlinxIoGzip", version.toString())

    pom {
        name = "kotlinx-io-gzip"
        description = "Library based on okio to do gzip on kotlinx-io"
        inceptionYear = "2026"
        url = "https://github.com/Pascap-LTD/kotlinx-io-gzip/"
        licenses {
            license {
                name = "The Apache License, Version 2.0"
                url = "https://www.apache.org/licenses/LICENSE-2.0.txt"
                distribution = "https://www.apache.org/licenses/LICENSE-2.0.txt"
            }
        }
        developers {
            developer {
                id = "pascap-ltd"
                name = "Pascap LTD"
                url = "https://pascap.eu"
            }
        }
        scm {
            url = "https://github.com/Pascap-LTD/kotlinx-io-gzip/"
            connection = "scm:git:git://github.com/Pascap-LTD/kotlinx-io-gzip.git"
            developerConnection = "scm:git:ssh://git@github.com/Pascap-LTD/kotlinx-io-gzip.git"
        }
    }
}
