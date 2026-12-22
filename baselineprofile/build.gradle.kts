// Baseline Profile generator module (2026-12-22).
// Generates the real Baseline Profile on a connected phone
// (Android 13+ needs no root):
//     ./gradlew :app:generateBaselineProfile
// The generated profile lands in
// app/src/main/generated/baselineProfiles/ and is merged into
// the release APK. Until it is generated, the hand-written
// app/src/main/baseline-prof.txt keeps shipping as before.
// automaticGenerationDuringBuild stays off in :app, so
// ./release.sh never needs a connected phone.
plugins {
    id("com.android.test")
    id("androidx.baselineprofile")
    // No org.jetbrains.kotlin.android: AGP 9 has built-in Kotlin.
}

android {
    namespace = "com.calnyx.baselineprofile"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        minSdk = 26
        targetSdk = 35
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // The app this module generates the profile for.
    targetProjectPath = ":app"

    buildTypes {
        // The variant the generator runs against: release code,
        // not minified (the plugin also creates this variant in
        // :app and matches it here).
        create("nonMinifiedRelease") {
            isMinifyEnabled = false
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
}

baselineProfile {
    // Generate on the connected phone, no managed device.
    useConnectedDevices = true
}

dependencies {
    implementation("androidx.benchmark:benchmark-macro-junit4:1.5.0")
    implementation("androidx.test.ext:junit:1.3.0")
    implementation("androidx.test.uiautomator:uiautomator:2.4.1")
}
