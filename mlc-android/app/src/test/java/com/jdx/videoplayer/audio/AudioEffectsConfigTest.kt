package com.jdx.videoplayer.audio

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Sanity tests for [AudioEffects] constants / config keys.
 *
 * The actual AudioEffect operations can't run on JVM (need a real Android
 * audio session) so we test what we can: the SharedPreferences key
 * namespace is stable across versions.
 */
class AudioEffectsConfigTest {

    @Test fun config_keys_are_namespaced() {
        // Read via reflection so we don't depend on App.prefs at runtime.
        val fields = AudioEffects::class.java.declaredFields
        val keys = fields.filter { it.name.startsWith("KEY_") }
            .map { it.apply { isAccessible = true }.get(AudioEffects::class.java) as String }

        assertTrue("Should have at least 4 config keys", keys.size >= 4)
        keys.forEach { k ->
            assertTrue("Key '$k' should be namespaced with audio_ prefix",
                k.startsWith("audio_") || k == "audio_bass_strength" ||
                k == "audio_virt_strength" || k == "audio_reverb_preset" ||
                k == "audio_eq_preset_name" || k.startsWith("audio_eq_band_"))
        }
    }
}
