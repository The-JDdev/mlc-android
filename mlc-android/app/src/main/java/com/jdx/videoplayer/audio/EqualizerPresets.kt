package com.jdx.videoplayer.audio

/**
 * Built-in equalizer presets matching Android's [Equalizer.usePreset]
 * names where applicable, plus a couple of custom ones for music
 * genres we know people actually use.
 *
 * Each preset is a list of (freqHz, levelMillibels) pairs. The band
 * count varies per device — we apply as many as we can; extras are
 * ignored. Levels are in millibels (mB), range -1500..+1500.
 */
object EqualizerPresets {

    /** 5-band: 60Hz, 230Hz, 910Hz, 3600Hz, 14kHz */
    val NORMAL = listOf(0 to 0, 0 to 0, 0 to 0, 0 to 0, 0 to 0)
    val POP    = listOf(-1 to -300, -1 to 400, -1 to 700, -1 to 400, -1 to -200)
    val ROCK   = listOf(-1 to 500, -1 to 300, -1 to -200, -1 to 400, -1 to 700)
    val JAZZ   = listOf(-1 to 400, -1 to 200, -1 to -100, -1 to 300, -1 to 500)
    val CLASSICAL = listOf(-1 to 500, -1 to 300, -1 to -300, -1 to -200, -1 to 700)
    val BASS   = listOf(-1 to 900, -1 to 600, -1 to 100, -1 to 0, -1 to -200)
    val TREBLE = listOf(-1 to -300, -1 to -200, -1 to 0, -1 to 500, -1 to 900)
    val VOCAL  = listOf(-1 to -300, -1 to 0, -1 to 500, -1 to 500, -1 to 0)

    val ALL = mapOf(
        "Normal"   to NORMAL,
        "Pop"      to POP,
        "Rock"     to ROCK,
        "Jazz"     to JAZZ,
        "Classical" to CLASSICAL,
        "Bass Boost" to BASS,
        "Treble Boost" to TREBLE,
        "Vocal"    to VOCAL
    )

    val NAMES = ALL.keys.toList()
}
