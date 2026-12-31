plugins {
    alias(libs.plugins.android.application) apply false
    // AGP 9 má Kotlin vestavěný, tady se jen určuje jeho verze.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
}
