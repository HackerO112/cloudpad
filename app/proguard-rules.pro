# CloudPad R8 Full-Mode Rules (3GB RAM / Unisoc T603 / Android 16)
-repackageclasses 'c.p'
-allowaccessmodification

# Strip verbose debug logs in release
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Keep Manifest entrypoints & ProfileInstaller
-keep public class com.cloudpad.controller.MainActivity
-keep public class com.cloudpad.controller.hid.HidForegroundService
-keep class androidx.profileinstaller.** { *; }

# Preserve enum values referenced via Enum.valueOf / values() in DataStore settings
-keepclassmembers enum com.cloudpad.controller.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# DataStore & Protobuf Lite
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Coroutines & Kotlin
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**
-dontwarn androidx.compose.**
-dontwarn java.lang.invoke.StringConcatFactory
