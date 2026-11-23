import java.time.Duration

val ciRunNumber =
    providers.environmentVariable("GITHUB_RUN_NUMBER").orNull?.let { value ->
        value.toIntOrNull()?.takeIf { it > 0 }
            ?: throw GradleException("GITHUB_RUN_NUMBER must be a positive integer.")
    } ?: 1
val releaseVersionName =
    if (providers.environmentVariable("GITHUB_REF_TYPE").orNull == "tag") {
        val tag =
            providers.environmentVariable("GITHUB_REF_NAME").orNull
                ?: throw GradleException("GITHUB_REF_NAME is required for tagged builds.")
        val version = tag.removePrefix("v")
        if (!Regex("(0|[1-9]\\d*)\\.(0|[1-9]\\d*)\\.(0|[1-9]\\d*)(?:-[0-9A-Za-z.-]+)?(?:\\+[0-9A-Za-z.-]+)?").matches(version)) {
            throw GradleException("Release tag '$tag' must use SemVer (for example v1.2.3).")
        }
        version
    } else {
        "0.0.0-dev.$ciRunNumber"
    }

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.androidx.baselineprofile)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.google.devtools.ksp)
    alias(libs.plugins.detekt)
    alias(libs.plugins.kover)
    alias(libs.plugins.spotless)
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

android {
    namespace = "com.moamen.pos"
    compileSdk { version = release(37) { minorApiLevel = 0 } }

    defaultConfig {
        applicationId = "com.moamen.pos"
        minSdk = 24
        targetSdk = 36
        versionCode = ciRunNumber
        versionName = releaseVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val releaseKeyStorePath = System.getenv("KEYSTORE_PATH")
    val releaseStorePassword = System.getenv("STORE_PASSWORD")
    val releaseKeyPassword = System.getenv("KEY_PASSWORD")
    val releaseSigningRequested =
        listOf(releaseKeyStorePath, releaseStorePassword, releaseKeyPassword)
            .any { !it.isNullOrBlank() }
    val releaseSigningConfigured =
        !releaseKeyStorePath.isNullOrBlank() &&
            !releaseStorePassword.isNullOrBlank() &&
            !releaseKeyPassword.isNullOrBlank() &&
            file(releaseKeyStorePath).isFile

    if (releaseSigningRequested && !releaseSigningConfigured) {
        throw GradleException("Release signing requires an existing KEYSTORE_PATH and both STORE_PASSWORD and KEY_PASSWORD.")
    }

    // منع بناء نسخة Release بمفتاح debug: أي مهمة إصدار بلا إعداد توقيع حقيقي تفشل صراحةً.
    val releaseBuildRequested =
        gradle.startParameter.taskNames.any { requested ->
            val name = requested.substringAfterLast(':').lowercase()
            val isAppTask = requested.startsWith(":app:") || requested.startsWith("app:")
            val appAggregateBuild = isAppTask && name in setOf("assemble", "build", "bundle")
            val appReleaseVariant = isAppTask && "release" in name && "benchmark" !in name
            val unqualifiedReleaseVariant = ':' !in requested && "release" in name && "benchmark" !in name
            appAggregateBuild || appReleaseVariant || unqualifiedReleaseVariant ||
                requested in setOf("assemble", "build", "bundle")
        }
    if (releaseBuildRequested && !releaseSigningConfigured) {
        throw GradleException(
            "Release build requires real signing: set KEYSTORE_PATH, STORE_PASSWORD and KEY_PASSWORD (key alias: upload). " +
                "Release is never signed with the debug key.",
        )
    }

    // مفتاح debug الثابت اختياري: إن لم يوجد الملف يستخدم Android مفتاح debug الافتراضي تلقائياً.
    val stableDebugKeystore = file("$rootDir/debug.keystore")

    signingConfigs {
        if (releaseSigningConfigured) {
            create("release") {
                storeFile = file(releaseKeyStorePath!!)
                storePassword = releaseStorePassword
                keyAlias = "upload"
                keyPassword = releaseKeyPassword
            }
        }
        if (stableDebugKeystore.isFile) {
            create("debugConfig") {
                storeFile = stableDebugKeystore
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        release {
            isCrunchPngs = false
            isMinifyEnabled = true
            isShrinkResources = true
            isProfileable = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (releaseSigningConfigured) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            if (stableDebugKeystore.isFile) {
                signingConfig = signingConfigs.getByName("debugConfig")
            }
        }
        create("benchmark") {
            initWith(getByName("release"))
            applicationIdSuffix = ".benchmark"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            isDebuggable = false
            isProfileable = true
        }
    }
    compileOptions {
        // java.time على minSdk 24 (يحتاج API 26 دون التفكيك): انظر AppDateFormatter (المرحلة 4.2).
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxHeapSize = "2048m"
                val customRoboDir =
                    listOf(
                        file("${project.rootDir}/app/.robolectric"),
                        file("${project.rootDir}/.robolectric"),
                    ).firstOrNull { it.isDirectory && it.resolve("android-all-instrumented-16-robolectric-13921718-i7.jar").isFile }
                if (customRoboDir != null) {
                    it.systemProperty("robolectric.dependency.dir", customRoboDir.absolutePath)
                    it.systemProperty("robolectric.offline", "true")
                }
            }
        }
    }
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
    dependenciesInfo {
        includeInApk = false
        includeInBundle = true
    }
}

baselineProfile {
    automaticGenerationDuringBuild = false
}

tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    timeout.set(Duration.ofMinutes(25))
    jvmArgs("--add-opens=java.base/jdk.internal.access=ALL-UNNAMED")
    testLogging {
        events("started", "passed", "failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

tasks.named<io.gitlab.arturbosch.detekt.Detekt>("detekt") {
    jvmTarget = "11"
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(files("$rootDir/detekt.yml"))
    baseline = file("$projectDir/detekt-baseline.xml")
    source.setFrom(files("src/main/java", "src/debug/java", "src/test/java", "src/androidTest/java"))
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.barcode.scanning)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.play.services.auth)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.coil.compose)
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.core)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.room.testing)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.runner)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    baselineProfile(project(":baselineprofile"))
    "ksp"(libs.androidx.room.compiler)
}
