# ============================================================================
# ProGuard / R8 rules for mlc-android
# ============================================================================

# --- General --------------------------------------------------------------
-optimizationpasses 5
-dontusemixedcaseclassnames
-dontskipnonpubliclibraryclasses
-dontpreverify
-verbose
-allowaccessmodification

# Keep source file names + line numbers for crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# --- JNI bridge -----------------------------------------------------------
# Native methods are called from C++ via JNI — keep their names.
-keepclasseswithmembernames class * {
    native <methods>;
}

# MPVLib itself is the JNI entry-point; keep all its public API.
-keep class com.jdx.videoplayer.player.MPVLib { *; }
-keep class com.jdx.videoplayer.player.MPVLib$* { *; }
-keep class com.jdx.videoplayer.player.MPVLib$Callbacks { *; }
-keep class com.jdx.videoplayer.player.MPVView { *; }
-keep class com.jdx.videoplayer.player.PlayerCommands { *; }
-keep class com.jdx.videoplayer.player.PlayerCommands$* { *; }
-keep class com.jdx.videoplayer.player.PlayerCommands$Cmd { *; }
-keep class com.jdx.videoplayer.player.MediaButtonReceiver { *; }

# --- App entry points -----------------------------------------------------
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.app.Application
-keep public class * extends androidx.fragment.app.Fragment
-keep public class * extends androidx.preference.PreferenceFragmentCompat
-keep public class * extends androidx.lifecycle.LifecycleService

# --- ViewBinding ----------------------------------------------------------
-keep class com.jdx.videoplayer.databinding.** { *; }

# --- R / resources --------------------------------------------------------
-keepclassmembers class com.jdx.videoplayer.R$* { *; }
-keep class com.jdx.videoplayer.R { *; }

# --- AndroidX (already covered by their own consumer rules, but be safe) --
-keep class androidx.media.** { *; }
-keep class androidx.media3.** { *; }
-keep class androidx.documentfile.** { *; }
-keep class androidx.preference.** { *; }
-keep class androidx.appcompat.** { *; }
-keep class com.google.android.material.** { *; }

# --- Kotlin metadata ------------------------------------------------------
-keep class kotlin.Metadata { *; }
-keepclassmembers class **$WhenMappings { <fields>; }
-keepclassmembers class * {
    @kotlin.Metadata *;
}

# --- Coroutines -----------------------------------------------------------
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}

# --- Reflection-based libraries -------------------------------------------
# DocumentFile uses reflection on Cursor wrappers.
-keep class android.database.sqlite.** { *; }

# --- MPV native lib -------------------------------------------------------
# mpv-android's libplayer.so expects specific class names if loaded.
# (We don't use libplayer.so, but keep the names safe in case a build pulls
# it in for the AssRenderer / Screenshot hooks.)
-keep class is.xyz.mpv.** { *; }

# --- Custom serialization (RecentItems) -----------------------------------
# RecentItems uses a custom CSV string format, so no @Keep needed — but
# the Item data class fields must keep their names for future schema
# migrations.
-keepclassmembers class com.jdx.videoplayer.core.RecentItems$Item {
    <fields>;
}

# --- Subtitle / audio managers (used via JNI property name strings) -------
-keepclassmembers class com.jdx.videoplayer.subtitle.SubtitleManager$Track {
    <fields>;
}
-keepclassmembers class com.jdx.videoplayer.audio.AudioEffects$Band {
    <fields>;
}

# --- Remove logging in release -------------------------------------------
-assumenosideeffects class android.util.Log {
    public static *** v(...);
    public static *** d(...);
    public static *** i(...);
}
# Keep warnings/errors — useful for crash reports.
