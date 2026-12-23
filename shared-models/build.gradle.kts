plugins {
    id("buildsrc.convention.kotlin-jvm")
    alias(libs.plugins.kotlinPluginSerialization)
    alias(libs.plugins.kover)
    alias(libs.plugins.ktlint)
}

dependencies {
    implementation(libs.kotlinxSerializationJson)
    testImplementation(libs.bundles.kotest)
    testImplementation(libs.mockk)
}
