# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile
# ---- KineZen release rules -------------------------------------------------
# kotlinx.serialization ships rules for its own runtime. These keep the
# serializers generated for the app's own @Serializable models (Supabase rows,
# saved drafts), so R8 can't strip or rename them.
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keepclassmembers @kotlinx.serialization.Serializable class com.asur.gymapp.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.asur.gymapp.**$$serializer { *; }

# Optional dependencies Ktor references but the app doesn't ship.
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**

# WorkManager (pulled in by Firebase / Health Connect) opens its Room database by
# looking up WorkDatabase_Impl by name and calling its no-arg constructor. R8 full
# mode in AGP 9 stripped that constructor, so release builds crashed at startup in
# InitializationProvider ("Failed to create an instance of ... WorkDatabase").
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
