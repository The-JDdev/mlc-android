package com.jdx.videoplayer.subtitle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-Kotlin unit tests for [SubtitleManager.Track.displayName].
 *
 * We can't unit-test the parts that call into MPVLib (needs native lib),
 * but the displayName formatting is pure logic and worth locking down.
 */
class SubtitleTrackDisplayTest {

    private fun track(
        id: Int = 1,
        title: String = "",
        lang: String = "",
        external: Boolean = false
    ) = SubtitleManager.Track(
        id = id, title = title, lang = lang,
        isDefault = false, isSelected = false,
        external = external, codec = ""
    )

    @Test fun title_and_lang_combine() {
        assertEquals("Forced (en)",
            track(title = "Forced", lang = "en").displayName)
    }

    @Test fun title_only() {
        assertEquals("Director's Commentary",
            track(title = "Director's Commentary", lang = "").displayName)
    }

    @Test fun lang_only_uppercased() {
        assertEquals("HI",
            track(title = "", lang = "hi").displayName)
    }

    @Test fun external_fallback() {
        assertEquals("External #3",
            track(id = 3, external = true).displayName)
    }

    @Test fun numeric_fallback() {
        assertEquals("Track #2",
            track(id = 2).displayName)
    }
}
