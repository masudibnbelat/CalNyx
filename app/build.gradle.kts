import java.io.File
import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
    // No org.jetbrains.kotlin.android: AGP 9 has built-in Kotlin.
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("androidx.baselineprofile")
}

// Baseline Profile (2026-12-22): generated on a connected
// phone with ./gradlew :app:generateBaselineProfile and saved
// into src/main/generated/baselineProfiles. Automatic
// generation during assembleRelease stays OFF, so release.sh
// never needs a phone; the hand-written
// src/main/baseline-prof.txt ships until a generated profile
// exists, then both merge.
baselineProfile {
    automaticGenerationDuringBuild = false
    saveInSrc = true
    mergeIntoMain = true
}

// Automatic versioning (same scheme as Tk Koi Gelo): versionName is
// the latest git tag ("v1.1.0" -> "1.1.0"), versionCode is the git
// commit count — both read from git at build time, never hand-edited.
// Release flow: commit -> git tag vX.Y.Z -> build (the APK stamps
// itself with that tag) -> push -> GitHub release with the same tag.
// Before a release build, `git describe --tags --abbrev=0` must
// print the intended tag. If git or a tag is missing, the build
// falls back to 1.0.0 so local builds never break.
fun gitText(vararg args: String): String =
    try {
        val process =
            ProcessBuilder("git", *args)
                .directory(rootDir)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
        val text =
            process.inputStream
                .bufferedReader()
                .readText()
                .trim()
        if (process.waitFor() == 0) text else ""
    } catch (e: Exception) {
        ""
    }

val appVersionName: String =
    gitText("describe", "--tags", "--abbrev=0")
        .removePrefix("v")
        .ifEmpty { "1.0.0" }
val appVersionCode: Int = gitText("rev-list", "--count", "HEAD").toIntOrNull() ?: 1

// SIGNING FIX (2026-12-27): release used the DEBUG signing config.
// The debug keystore is per-machine (~/.android/debug.keystore,
// auto-generated), so after the Arch reinstall a NEW debug key
// signed v3.7.0 and the phone rejected the update over the old
// install: INSTALL_FAILED_UPDATE_INCOMPATIBLE. Now a real
// signing config is read from ~/.config/calnyx/signing.properties
// (outside the project, survives re-extracts; release.sh
// bootstraps it from the current debug keystore once, so the
// key stays the same). Debug signing is only a last-resort
// fallback when no signing.properties exists anywhere.
val signingPropsFile: File? = listOf(
    File(System.getProperty("user.home"), ".config/calnyx/signing.properties"),
    rootProject.file("signing.properties"),
    rootProject.file("keystore.properties"),
).firstOrNull { it.exists() }
val signingProps = Properties().apply {
    signingPropsFile?.let { load(FileInputStream(it)) }
}

// Permanent guard: a release build must never silently fall
// back to a machine-local debug key again. release.sh creates
// ~/.config/calnyx/signing.properties on first run.
if (signingPropsFile == null &&
    gradle.startParameter.taskNames.any {
        it.contains("assembleRelease") || it.contains("bundleRelease")
    }
) {
    throw GradleException(
        "No signing.properties found (~/.config/calnyx/). " +
            "Run ./release.sh once - it preserves the signing " +
            "key there - or restore that folder from backup."
    )
}

android {
    namespace = "com.calnyx.app"
    // Compose UI 1.13.1 requires compileSdk 37.1 or later
    // (AAR metadata check failed on 37.0, 2026-12-21), so
    // compile against 37.2, the latest stable minor platform.
    // targetSdk stays 35 so runtime behaviour does not change.
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.calnyx.app"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            if (signingPropsFile != null) {
                val storePath = signingProps.getProperty("storeFile") ?: ""
                val store = File(storePath)
                storeFile = if (store.isAbsolute) store
                    else File(signingPropsFile.parentFile, storePath)
                storePassword = signingProps.getProperty("storePassword")
                keyAlias = signingProps.getProperty("keyAlias")
                keyPassword = signingProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = if (signingPropsFile != null) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            isMinifyEnabled = true
            isShrinkResources = true

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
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

    buildFeatures {
        compose = true
    }

    androidResources {
        // English only (2026-12-21): drop the hundreds of
        // library translations from the APK. Replaces the
        // deprecated resConfigs("en") (removed in AGP 10).
        localeFilters += listOf("en")
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // All versions pinned explicitly - no Compose BOM
    // (2026-12-21). Latest stable of each, checked against
    // Google Maven / Maven Central on 2026-12-21.
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    baselineProfile(project(":baselineprofile"))
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.1")
    implementation("androidx.activity:activity-compose:1.13.1")

    // Compose (explicit versions instead of the BOM)
    implementation("androidx.compose.ui:ui:1.13.1")
    implementation("androidx.compose.ui:ui-graphics:1.13.1")
    implementation("androidx.compose.material3:material3:1.5.0")
    // Core icons only: the 55 extended icons the app uses are
    // vendored in com.calnyx.app.icons.
    implementation("androidx.compose.material:material-icons-core:1.7.8")

    // Navigation
    implementation("androidx.navigation:navigation-compose:2.10.2")

    // ViewModel
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")

    // Room
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    // Math expression evaluator (0.4.8 is still the latest)
    implementation("net.objecthunter:exp4j:0.4.8")
}
