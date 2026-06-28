package com.jdx.videoplayer.subtitle

import android.content.Context
import android.net.Uri
import android.util.Log
import com.jdx.videoplayer.core.App
import com.jdx.videoplayer.player.MPVLib
import com.jdx.videoplayer.util.L
import java.io.File
import java.io.FileOutputStream

/**
 * Subtitle management. MPV already ships best-in-class subtitle decoders
 * (SRT, ASS/SSA, VTT, MicroDVD, SubViewer, MPL2, SAMI, etc.), so we don't
 * reinvent parsers — we just orchestrate: load external files, set
 * delays, control styling, expose the current track list.
 *
 * All operations go through MPV's `sub-*` properties / `sub-add` command.
 */
object SubtitleManager {

    private const val TAG = "SubtitleManager"

    /**
     * Load an external subtitle file alongside the current video.
     *
     * @param uri    Content URI (SAF) or file:// URI
     * @param title  Optional title for the track (shown in track picker)
     * @param lang   Optional ISO 639-1 language code ("en", "hi"…)
     * @return       The track id MPV assigned, or -1 on failure
     */
    fun loadExternal(context: Context, uri: Uri, title: String? = null, lang: String? = null): Int {
        // mpv can't read Android content:// directly — copy to cache first.
        val cached = copyToCache(context, uri) ?: run {
            L.e(TAG, "Subtitle copy failed for $uri")
            return -1
        }
        val args = mutableListOf("sub-add", cached.absolutePath, "cached")
        if (title != null) args.add(title)
        if (lang  != null) args.add(lang)
        MPVLib.command(*args.toTypedArray())
        L.i(TAG, "Subtitle loaded: ${cached.name}")
        // Return the id of the just-added track.
        return MPVLib.getInt("track-list/count", 0) - 1
    }

    /**
     * Set the active subtitle track by its MPV track id.
     * Pass 0 to disable subtitles entirely.
     */
    fun setTrack(trackId: Int) {
        MPVLib.setInt("sid", trackId)
    }

    /** Currently-active subtitle track id, or 0 if none. */
    fun currentTrack(): Int = MPVLib.getInt("sid", 0)

    /**
     * Returns the full subtitle track list as exposed by mpv's
     * `track-list/count` and `track-list/N/...` properties.
     */
    fun listTracks(): List<Track> {
        val count = MPVLib.getInt("track-list/count", 0)
        if (count <= 0) return emptyList()
        val out = ArrayList<Track>(count)
        for (i in 0 until count) {
            val type = MPVLib.getString("track-list/$i/type", "")
            if (type != "sub") continue
            out += Track(
                id        = MPVLib.getInt("track-list/$i/id", -1),
                title     = MPVLib.getString("track-list/$i/title",   ""),
                lang      = MPVLib.getString("track-list/$i/lang",    ""),
                isDefault = MPVLib.getBool("track-list/$i/default",   false),
                isSelected= MPVLib.getBool("track-list/$i/selected",  false),
                external  = MPVLib.getBool("track-list/$i/external",  false),
                codec     = MPVLib.getString("track-list/$i/codec",   "")
            )
        }
        return out
    }

    /** Adjust subtitle timing (positive = later, negative = earlier). */
    fun setDelay(seconds: Double) {
        MPVLib.setDouble("sub-delay", seconds)
    }

    fun getDelay(): Double = MPVLib.getDouble("sub-delay", 0.0)

    fun setFontSize(size: Int) {
        MPVLib.setInt("sub-font-size", size.coerceIn(8, 200))
    }

    fun getFontSize(): Int = MPVLib.getInt("sub-font-size", 55)

    fun setColor(color: String) {
        // MPV expects "&HBBGGRR&" or "#RRGGBB" — accept either form.
        MPVLib.setString("sub-color", color)
    }

    fun setBorderColor(color: String) {
        MPVLib.setString("sub-border-color", color)
    }

    fun setVisibility(visible: Boolean) {
        MPVLib.setBool("sub-visibility", visible)
    }

    fun isVisible(): Boolean = MPVLib.getBool("sub-visibility", true)

    /** Move subs up/down (0 = top, 100 = bottom). Default 100. */
    fun setVerticalPosition(percent: Int) {
        MPVLib.setDouble("sub-pos", percent.coerceIn(0, 100).toDouble())
    }

    fun cycleAlignment() {
        MPVLib.command("cycle-values", "sub-ass-override", "no", "yes", "force", "auto")
    }

    data class Track(
        val id: Int,
        val title: String,
        val lang: String,
        val isDefault: Boolean,
        val isSelected: Boolean,
        val external: Boolean,
        val codec: String
    ) {
        val displayName: String
            get() = when {
                title.isNotBlank() && lang.isNotBlank() -> "$title ($lang)"
                title.isNotBlank() -> title
                lang.isNotBlank()  -> lang.uppercase()
                external -> "External #$id"
                else -> "Track #$id"
            }
    }

    // --- Internal helpers ------------------------------------------------

    private fun copyToCache(context: Context, uri: Uri): File? {
        return try {
            val name = uri.lastPathSegment?.substringAfterLast('/')
                ?: "subtitle_${System.currentTimeMillis()}"
            val out = File(context.cacheDir, "sub_$name")
            if (out.exists()) out.delete()
            context.contentResolver.openInputStream(uri).use { input ->
                FileOutputStream(out).use { output -> input?.copyTo(output) }
            }
            out
        } catch (e: Exception) {
            Log.e(TAG, "copyToCache", e); null
        }
    }
}
