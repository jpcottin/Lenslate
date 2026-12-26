plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.screenshot)
}

android {
    namespace = "com.jpcottin.lenslate"
    // AppFunctions and the Jetpack XR projected APIs need compileSdk 37; Glimmer pulls a Compose
    // release that needs its 37.2 minor.
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    // Required by the Compose Preview Screenshot Testing plugin (screenshotTest source set).
    experimentalProperties["android.experimental.enableScreenshotTest"] = true

    defaultConfig {
        applicationId = "com.jpcottin.lenslate"
        // ProjectedContext.isProjectedDeviceConnected() needs API 36: the phone that hosts the
        // glasses activity must run at least Android 16.
        minSdk = 36
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Flash-Lite answers with minimal thinking by default: the lowest latency for one-sentence
        // translations without any model-specific request parameter.
        buildConfigField("String", "GEMINI_DEFAULT_MODEL", "\"gemini-3.5-flash-lite\"")
        buildConfigField(
            "String",
            "GEMINI_API_BASE_URL",
            "\"https://generativelanguage.googleapis.com/v1beta/\""
        )
    }

    buildTypes {
        release {
            // GitHub-release builds are signed with the debug keystore so the published APK is
            // installable; replace with a real signingConfig before any store distribution.
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/LICENSE.md"
            excludes += "META-INF/LICENSE-notice.md"
        }
    }
}

kotlin {
    jvmToolchain(17)
}

ksp {
    arg("appfunctions:aggregateAppFunctions", "true")
}

screenshotTests {
    // References are recorded on macOS but validated on Linux in CI; allow up to 1% of
    // pixels to differ to absorb cross-platform text antialiasing and bitmap resampling.
    imageDifferenceThreshold = 0.01f
}

dependencies {
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)
    screenshotTestImplementation(composeBom)

    // Core Android dependencies
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    // Arch Components
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)

    // Compose (phone UI)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.compose.material3.adaptive.navigation3)
    implementation(libs.androidx.compose.material.icons.extended)

    // Navigation 3
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)

    // Jetpack XR: projected activity + Glimmer UI for Display AI Glasses
    implementation(libs.androidx.xr.runtime)
    implementation(libs.androidx.xr.projected)
    implementation(libs.androidx.xr.glimmer)
    implementation(libs.androidx.xr.glimmer.google.fonts)

    // Translation engines
    implementation(libs.mlkit.translate)
    implementation(libs.okhttp)

    // Read mode: camera snapshot (CameraX) + on-device OCR (ML Kit Text Recognition)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.compose)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.mlkit.text.recognition.japanese)

    // AppFunctions: expose translateText to on-device agents
    implementation(libs.androidx.appfunctions)
    implementation(libs.androidx.appfunctions.service)
    ksp(libs.androidx.appfunctions.compiler)

    // Tooling
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // Screenshot tests
    screenshotTestImplementation(libs.androidx.compose.ui.tooling)
    screenshotTestImplementation(libs.screenshot.validation.api)

    // Local tests
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.okhttp.mockwebserver)

    // Instrumented tests
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}

// connectedDebugAndroidTest resolves the Unified Test Platform (the Gradle work
// action that drives the device and its runtime libraries) only when the task
// starts, after the emulator has booted, so a Maven Central 429 at that point
// fails the leg with no retry. CI runs this task with the APK build instead,
// where gradle-retry.sh retries a failed download before the boot. Every
// configuration whose name says it belongs to the test platform is taken, so a
// plugin version that splits it over more configurations stays covered.
tasks.register("resolveTestPlatformDependencies") {
    description = "Downloads the Unified Test Platform dependencies of the instrumented tests."
    val testPlatform = files(
        configurations.matching { it.isCanBeResolved && it.name.contains("unified-test-platform") }
    )
    inputs.files(testPlatform)
    doLast { logger.lifecycle("Test platform: ${testPlatform.files.size} files") }
}
