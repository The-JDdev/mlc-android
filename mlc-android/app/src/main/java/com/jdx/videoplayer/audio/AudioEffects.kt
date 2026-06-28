package com.jdx.videoplayer.audio

import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.util.Log
import androidx.core.content.edit
import com.jdx.videoplayer.core.App
import com.jdx.videoplayer.util.L

/**
 * Wraps Android's [AudioEffect] family for the current audio session.
 *
 * MPV plays audio via Android `audiotrack` output, which means we can
 * attach standard [Equalizer] / [BassBoost] / [Virtualizer] /
 * [PresetReverb] effects to the same audio session id. The session id is
 * discovered via the `audio-params` property (mpv exposes it as part of
 * its audio device parameters) — or, if unavailable, we fall back to
 * `AudioManager.generateAudioSessionId()`.
 *
 * Lifecycle: create an instance per playback session, [release] when done.
 */
class AudioEffects(
    private val audioSessionId: Int
) {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var presetReverb: PresetReverb? = null

    val isEnabled: Boolean
        get() = (equalizer?.enabled == true) ||
                (bassBoost?.enabled  == true) ||
                (virtualizer?.enabled == true) ||
                (presetReverb?.enabled == true)

    /** Initialise all four effects. Idempotent. */
    fun init() {
        if (equalizer != null) return
        try {
            equalizer   = Equalizer(0, audioSessionId).apply { enabled = true }
            bassBoost   = BassBoost(0, audioSessionId).apply { enabled = true }
            virtualizer = Virtualizer(0, audioSessionId).apply { enabled = true }
            presetReverb = PresetReverb(0, audioSessionId).apply { enabled = true }

            // Restore saved settings
            App.prefs.apply {
                equalizer?.setBandLevelsFromPrefs()
                bassBoost?.setStrengthFromPrefs()
                virtualizer?.setStrengthFromPrefs()
                presetReverb?.preset = getInt(KEY_REVERB_PRESET, PresetReverb.PRESET_NONE.toInt()).toShort()
            }
            L.i(TAG, "Audio effects initialised (session=$audioSessionId)")
        } catch (e: RuntimeException) {
            // Some devices ship broken AudioEffect implementations.
            L.e(TAG, "AudioEffect init failed", e)
            release()
        }
    }

    // --- Equalizer --------------------------------------------------------

    data class Band(val index: Int, val freqHz: Int, val levelMillibels: Short)

    fun equalizerBands(): List<Band> {
        val eq = equalizer ?: return emptyList()
        return if (eq.enabled) {
            (0 until eq.numberOfBands).map { i ->
                Band(i, eq.getCenterFreq(i.toShort()).toInt(), eq.getBandLevel(i.toShort()))
            }
        } else emptyList()
    }

    fun setBandLevel(band: Int, level: Short) {
        equalizer?.runCatching { setBandLevel(band.toShort(), level.toShort()) }
        App.prefs.edit { putInt("$KEY_EQ_BAND$band", level.toInt()) }
    }

    fun equalizerPresets(): List<String> = equalizer?.runCatching {
        (0 until numberOfPresets.toInt()).map { getPresetName(it.toShort()) }
    }?.getOrNull() ?: emptyList()

    fun applyPreset(name: String) {
        val eq = equalizer ?: return
        val list = equalizerPresets()
        val idx = list.indexOf(name)
        if (idx >= 0) {
            eq.usePreset(idx.toShort())
            App.prefs.edit { putString(KEY_EQ_PRESET, name) }
        }
    }

    // --- Bass / Virtualizer / Reverb ------------------------------------

    fun setBassBoost(strength: Short) {  // 0..1000
        bassBoost?.runCatching {
            setStrength(strength.coerceIn(0, 1000))
        }
        App.prefs.edit { putInt(KEY_BASS, strength.toInt()) }
    }

    fun getBassBoost(): Int =
        App.prefs.getInt(KEY_BASS, 0)

    fun setVirtualizer(strength: Short) {  // 0..1000
        virtualizer?.runCatching {
            setStrength(strength.coerceIn(0, 1000))
        }
        App.prefs.edit { putInt(KEY_VIRT, strength.toInt()) }
    }

    fun getVirtualizer(): Int =
        App.prefs.getInt(KEY_VIRT, 0)

    fun setReverbPreset(preset: Short) {
        presetReverb?.runCatching { this.preset = preset }
        App.prefs.edit { putInt(KEY_REVERB_PRESET, preset.toInt()) }
    }

    fun getReverbPreset(): Int =
        App.prefs.getInt(KEY_REVERB_PRESET, PresetReverb.PRESET_NONE.toInt())

    /** Toggle all effects on/off at once. */
    fun setEnabled(enabled: Boolean) {
        equalizer?.enabled   = enabled
        bassBoost?.enabled   = enabled
        virtualizer?.enabled = enabled
        presetReverb?.enabled = enabled
    }

    /** Tear everything down — must be called when playback stops. */
    fun release() {
        listOf(equalizer, bassBoost, virtualizer, presetReverb).forEach { effect ->
            effect?.runCatching {
                enabled = false
                release()
            }
        }
        equalizer   = null
        bassBoost   = null
        virtualizer = null
        presetReverb = null
        L.i(TAG, "Audio effects released")
    }

    // --- Extensions to keep init() tidy ---------------------------------

    private fun Equalizer.setBandLevelsFromPrefs() {
        for (i in 0 until numberOfBands) {
            val lvl = App.prefs.getInt("$KEY_EQ_BAND$i", 0)
            runCatching { setBandLevel(i.toShort(), lvl.toShort()) }
        }
    }

    private fun BassBoost.setStrengthFromPrefs() {
        runCatching { setStrength(App.prefs.getInt(KEY_BASS, 0).toShort()) }
    }

    private fun Virtualizer.setStrengthFromPrefs() {
        runCatching { setStrength(App.prefs.getInt(KEY_VIRT, 0).toShort()) }
    }

    companion object {
        private const val TAG = "AudioEffects"
        private const val KEY_BASS          = "audio_bass_strength"
        private const val KEY_VIRT          = "audio_virt_strength"
        private const val KEY_REVERB_PRESET = "audio_reverb_preset"
        private const val KEY_EQ_PRESET     = "audio_eq_preset_name"
        private const val KEY_EQ_BAND       = "audio_eq_band_"
    }
}
