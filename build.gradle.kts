// Top-level build file
// Updated 2026-12-21: AGP 9.5.3 (built-in Kotlin, so no
// org.jetbrains.kotlin.android plugin), Kotlin Compose
// plugin 2.5.0, KSP 2.3.16. No Compose BOM - every library
// version is pinned explicitly in app/build.gradle.kts.
plugins {
    id("com.android.application") version "9.5.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
    id("com.google.devtools.ksp") version "2.3.16" apply false
    id("com.android.test") version "9.5.3" apply false
    id("androidx.baselineprofile") version "1.5.0" apply false
}
