plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.detekt)
    alias(libs.plugins.kover)
}

android {
    namespace = "com.moamen.keygen"
    compileSdk { version = release(37) { minorApiLevel = 0 } }

    defaultConfig {
        applicationId = "com.moamen.licensekeygen"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures { compose = true }
    testOptions { unitTests { isIncludeAndroidResources = true } }
    lint {
        abortOnError = true
        warningsAsErrors = true
        baseline = file("lint-baseline.xml")
        // فحوص lint المخصصة داخل مكتبات AndroidX (مثل lifecycle-runtime) قد تشير إلى API قديم في Kotlin/AGP الحديثين
        // فيُبلَّغ عنها كخطأ، ومسارها في الـ baseline مرتبط بإصدار Gradle فلا يصلح لتجاهلها.
        // وفحوص الإصدارات الأحدث تعتمد على الإنترنت فتتغير رسائلها مع كل إصدار جديد؛ التحديثات يتولاها Dependabot.
        disable +=
            listOf(
                "ObsoleteLintCustomCheck",
                "GradleDependency",
                "NewerVersionAvailable",
                "AndroidGradlePluginVersion",
            )
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.androidx.core)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}

tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    jvmArgs("--add-opens=java.base/jdk.internal.access=ALL-UNNAMED")
    testLogging {
        events("started", "passed", "failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
    val customRoboDir =
        listOf(
            file("${project.rootDir}/keygen/.robolectric"),
            file("${project.rootDir}/.robolectric"),
        ).firstOrNull { it.isDirectory && it.resolve("android-all-instrumented-16-robolectric-13921718-2-i7.jar").isFile }
    if (customRoboDir != null) {
        systemProperty("robolectric.dependency.dir", customRoboDir.absolutePath)
        systemProperty("robolectric.offline", "true")
    }
}

tasks.named<io.gitlab.arturbosch.detekt.Detekt>("detekt") {
    jvmTarget = "11"
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(files("$rootDir/detekt.yml"))
    baseline = file("$projectDir/detekt-baseline.xml")
    source.setFrom(files("src/main/java", "src/test/java"))
}
