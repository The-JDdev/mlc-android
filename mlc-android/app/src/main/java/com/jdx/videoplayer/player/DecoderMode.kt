package com.jdx.videoplayer.player

import androidx.core.content.edit
import com.jdx.videoplayer.core.App

/**
 * Decoder selection — mirrors the decompiled `DecoderPreferences`.
 *
 * MPV supports several hardware decoder backends on Android via the
 * `hwdec` property. We expose three user-facing options:
 *
 *   AUTO   — let mpv pick the safest available HW decoder
 *   HW     — same as auto, but force mediacodec (may crash on some codecs)
 *   SW     — pure software decode via FFmpeg (slow, but always works)
 *
 * The selection is persisted in SharedPreferences and read by
 * [MPVLib.create] when initialising mpv.
 */
enum class DecoderMode(val mpvValue: String, val label: String) {
    AUTO("auto-safe", "Hardware (auto)"),
    HW("mediacodec", "Hardware (MediaCodec)"),
    HW_PLUS("mediacodec-copy", "Hardware+ (MediaCodec copy)"),
    SW("no", "Software (FFmpeg)");

    companion object {
        private const val KEY = "decoder_mode"

        fun current(): DecoderMode =
            entries.firstOrNull { it.name == App.prefs.getString(KEY, AUTO.name) } ?: AUTO

        fun set(mode: DecoderMode) {
            App.prefs.edit { putString(KEY, mode.name) }
        }
    }
}
