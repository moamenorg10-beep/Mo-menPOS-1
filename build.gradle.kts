// Root project: aggregator only. The app code and its Android config live in :app (app/build.gradle.kts).
// Declaring every module plugin here with `apply false` puts them on one shared classpath with a known version,
// so the modules can apply them without "plugin is already on the classpath" errors.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.androidx.baselineprofile) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.google.devtools.ksp) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.kover)
    alias(libs.plugins.spotless)
}

// One merged coverage report for :app and :keygen (build/reports/kover/report.xml), used by koverVerify.
dependencies {
    kover(project(":app"))
    kover(project(":keygen"))
}

spotless {
    val composeRules = "io.nlopez.compose.rules:ktlint:0.6.8"
    kotlin {
        target("**/*.kt")
        targetExclude("**/build/**", "**/.gradle/**")
        ktlint(libs.versions.ktlint.get()).customRuleSets(listOf(composeRules))
    }
    kotlinGradle {
        target("**/*.gradle.kts")
        targetExclude("**/build/**", "**/.gradle/**")
        ktlint(libs.versions.ktlint.get())
    }
}
