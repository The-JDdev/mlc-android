package com.jdx.videoplayer.player

import android.util.Log
import androidx.core.content.edit
import com.jdx.videoplayer.core.App

/**
 * JNI bindings for libmpv.
 *
 * The Kotlin side owns the lifecycle:
 *   1. [create]      — spin up an mpv instance, start the event loop thread.
 *   2. [attachSurface] — bind an Android Surface (from SurfaceView/TextureView) for rendering.
 *   3. [command] / property setters — drive playback.
 *   4. [destroy]     — tear everything down.
 *
 * All native methods are declared here; their implementations live in
 * `app/src/main/cpp/mpv_jni.cpp`. The bridge singleton lives in native
 * memory, so we only need static methods.
 *
 * Events flow back through [Callbacks] — register an instance before
 * calling [create].
 */
object MPVLib {

    private const val TAG = "MPVLib"

    /** Property observation format constants — mirror mpv_format enum. */
    object Format {
        const val NONE       = 0
        const val STRING     = 1
        const val OSD_STRING = 2
        const val FLAG       = 3
        const val INT64      = 4
        const val DOUBLE     = 5
        const val NODE       = 6
    }

    /** Implement this and register via [create] to receive mpv events. */
    interface Callbacks {
        fun onLogMessage(prefix: String, level: String, text: String) {}
        fun onPropertyChange(name: String) {}
        fun onEndFile(reason: Int) {}
        fun onFileLoaded() {}
        fun onVideoReconfig() {}
        fun onShutdown() {}
    }

    // --- Native declarations (see mpv_jni.cpp) ----------------------------
    @JvmStatic external fun nativeCreate(callbacks: Callbacks): Boolean
    @JvmStatic external fun nativeDestroy()
    @JvmStatic external fun nativeSetSurface(surface: android.view.Surface?): Boolean
    @JvmStatic external fun nativeCommand(args: Array<String>)
    @JvmStatic external fun nativeSetOptionString(name: String, value: String)
    @JvmStatic external fun nativeObserveProperty(replyId: Long, name: String, format: Int)

    @JvmStatic external fun nativeGetBool(name: String): Boolean
    @JvmStatic external fun nativeGetInt(name: String): Int
    @JvmStatic external fun nativeGetDouble(name: String): Double
    @JvmStatic external fun nativeGetString(name: String): String

    @JvmStatic external fun nativeSetBool(name: String, value: Boolean)
    @JvmStatic external fun nativeSetInt(name: String, value: Int)
    @JvmStatic external fun nativeSetDouble(name: String, value: Double)
    @JvmStatic external fun nativeSetString(name: String, value: String)

    // --- High-level convenience -------------------------------------------

    private val isLoaded: Boolean
        get() = try { nativeGetBool("core-idle").not() } catch (_: Throwable) { false }

    /** Boot mpv. Idempotent — calling twice is a no-op. */
    fun create(callbacks: Callbacks): Boolean {
        return try {
            nativeCreate(callbacks)
        } catch (e: UnsatisfiedLinkError) {
            Log.e(TAG, "libmlc_mpv.so not loaded", e)
            false
        }
    }

    fun destroy() = try { nativeDestroy() } catch (_: Throwable) {}

    fun attachSurface(surface: android.view.Surface?) =
        try { nativeSetSurface(surface) } catch (_: Throwable) { false }

    /** Run a raw mpv command, e.g. `command("loadfile", path)`. */
    fun command(vararg args: String) = try {
        nativeCommand(args.toList().toTypedArray())
    } catch (_: Throwable) {}

    fun setOptionString(name: String, value: String) = try {
        nativeSetOptionString(name, value)
    } catch (_: Throwable) {}

    fun observeProperty(replyId: Long, name: String, format: Int = Format.NONE) = try {
        nativeObserveProperty(replyId, name, format)
    } catch (_: Throwable) {}

    // --- Property accessors with sane defaults ----------------------------
    fun getBool(name: String, default: Boolean = false): Boolean =
        try { nativeGetBool(name) } catch (_: Throwable) { default }

    fun getInt(name: String, default: Int = 0): Int =
        try { nativeGetInt(name) } catch (_: Throwable) { default }

    fun getDouble(name: String, default: Double = 0.0): Double =
        try { nativeGetDouble(name) } catch (_: Throwable) { default }

    fun getString(name: String, default: String = ""): String =
        try { nativeGetString(name) } catch (_: Throwable) { default }

    fun setBool(name: String, value: Boolean) = try { nativeSetBool(name, value) } catch (_: Throwable) {}
    fun setInt(name: String, value: Int) = try { nativeSetInt(name, value) } catch (_: Throwable) {}
    fun setDouble(name: String, value: Double) = try { nativeSetDouble(name, value) } catch (_: Throwable) {}
    fun setString(name: String, value: String) = try { nativeSetString(name, value) } catch (_: Throwable) {}

    // --- Playback convenience ---------------------------------------------
    fun loadFile(path: String) = command("loadfile", path)
    fun play()  = setBool("pause", false)
    fun pause() = setBool("pause", true)
    fun togglePause() = setBool("pause", !getBool("pause"))
    fun stop()  = command("stop")
    fun seek(seconds: Double, mode: SeekMode = SeekMode.ABSOLUTE) =
        command("seek", seconds.toString(), mode.flag)
    fun seekRelative(deltaSeconds: Double) = seek(deltaSeconds, SeekMode.RELATIVE)

    fun setTime(position: Double) = seek(position, SeekMode.ABSOLUTE)
    fun getTime(): Double = getDouble("time-pos", 0.0)
    fun getDuration(): Double = getDouble("duration", 0.0)
    fun isPaused(): Boolean = getBool("pause", false)

    fun setVolume(v: Int) = setInt("volume", v.coerceIn(0, 100))
    fun getVolume(): Int = getInt("volume", 100)
    fun setMute(m: Boolean) = setBool("mute", m)
    fun isMuted(): Boolean = getBool("mute", false)

    fun setSpeed(s: Float) = setDouble("speed", s.toDouble())
    fun getSpeed(): Float = getDouble("speed", 1.0).toFloat()

    fun setAspect(a: String) = setString("video-aspect-override", a)
    fun cycleAspect() = command("cycle-values", "video-aspect-override",
        "16:9", "4:3", "2.35:1", "-1")

    fun cycleAudio()    = command("cycle", "audio")
    fun cycleSubtitle() = command("cycle", "sub")
    fun setSubtitleVisibility(v: Boolean) = setBool("sub-visibility", v)

    enum class SeekMode(val flag: String) {
        RELATIVE("relative"),
        ABSOLUTE("absolute"),
        RELATIVE_EXACT("relative+exact"),
        ABSOLUTE_EXACT("absolute+exact")
    }

    /** Persist some property changes to SharedPreferences for next launch. */
    fun persistSettings() {
        App.prefs.edit {
            putInt("volume", getVolume())
            putFloat("speed", getSpeed())
            putBoolean("muted", isMuted())
        }
    }
}
