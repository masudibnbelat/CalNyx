# Keep Room entities
-keep class com.calnyx.app.data.** { *; }

# OPTIMIZATION (2026-12-21): no Log calls in release, flatter
# class layout for a smaller, faster-loading APK.
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
    public static *** w(...);
    public static *** e(...);
}
-repackageclasses
-allowaccessmodification
