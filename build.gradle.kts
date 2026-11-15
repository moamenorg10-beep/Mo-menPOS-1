// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.androidx.baselineprofile) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.google.devtools.ksp) apply false
    alias(libs.plugins.spotless)
    alias(libs.plugins.kover)
}

allprojects {
    dependencyLocking {
        lockAllConfigurations()
    }
}

spotless {
    kotlin {
        target("app/src/**/*.kt", "keygen/src/**/*.kt", "baselineprofile/src/**/*.kt")
        ktlint(libs.versions.ktlint.get()).customRuleSets(
            listOf("io.nlopez.compose.rules:ktlint:${libs.versions.composeRules.get()}"),
        )
    }
    kotlinGradle {
        target("*.gradle.kts", "app/*.gradle.kts", "keygen/*.gradle.kts", "baselineprofile/*.gradle.kts")
        ktlint(libs.versions.ktlint.get())
    }
}

dependencies {
    kover(project(":app"))
    kover(project(":keygen"))
}

kover {
    reports {
        verify {
            rule {
                minBound(39)
            }
        }
    }
}
