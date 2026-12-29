# YouVideo Release Hardening Rules

# Preserve @Keep-annotated Firestore models and serialization fields
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class com.example.data.** { *; }

# Remove debug/verbose/info logging calls in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Repackage obfuscated classes to make static inspection harder
-repackageclasses ''
-allowaccessmodification
