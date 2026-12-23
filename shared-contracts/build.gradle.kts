@file:OptIn(org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation::class)

plugins {
    id("buildsrc.convention.kotlin-jvm")
    alias(libs.plugins.kotlinPluginSerialization)
    alias(libs.plugins.kover)
    alias(libs.plugins.ktlint)
}

kotlin {
    abiValidation {}
}

kover {
    reports {
        filters {
            excludes {
                classes("*$\$serializer")
            }
        }
        verify {
            rule {
                minBound(25)
            }
        }
    }
}

dependencies {
    api(project(":shared-models"))
    api(libs.kotlinxSerializationJson)
    testImplementation(libs.bundles.kotest)
    testImplementation(libs.mockk)
}
