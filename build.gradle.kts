// AGP 9.x compiles Kotlin itself (built-in Kotlin support). It ships a default Kotlin Gradle
// plugin, so the version is pinned here to keep it in sync with the Compose compiler plugin.
// See https://developer.android.com/build/releases/past-releases/agp-9-0-0-release-notes
buildscript {
    dependencies {
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0")
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
}
