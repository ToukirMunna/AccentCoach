# ==============================================================================
# Production ProGuard & R8 Optimization Rules
# ==============================================================================

# Fast, Low-Stress Shrinking without Obfuscation
# Strips dead code & resources for minimal APK size while keeping names intact
-dontobfuscate
-dontoptimize

# Kotlinx Serialization
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers class * {
    @kotlinx.serialization.SerialInfo <fields>;
}
-keepclassmembers class **$serializer {
    public static **$serializer INSTANCE;
}
-keepclassmembers class * {
    public static *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}

# Native Methods & JNI
-keepclasseswithmembernames class * {
 native <methods>;
}

# Android Room Database
-keep class androidx.room.** { *; }
-dontwarn androidx.room.**
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Kotlin Coroutines
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**

# Lifecycle & ViewModel
-keep class androidx.lifecycle.** { *; }
-dontwarn androidx.lifecycle.**
