plugins {
    id("buildsrc.convention.kotlin-jvm")
    alias(libs.plugins.kotlinPluginSerialization)
    alias(libs.plugins.kover)
    alias(libs.plugins.ktlint)
}

dependencies {
    implementation(project(":shared-contracts"))
    implementation(project(":shared-models"))
    implementation(libs.kotlinxSerializationJson)
    testImplementation(libs.bundles.kotest)
    testImplementation(libs.mockk)
}
