package com.jdx.videoplayer.util

import androidx.appcompat.app.AppCompatDelegate
import com.jdx.videoplayer.core.App

/**
 * Applies the user's chosen theme to the app.
 *
 * "System default" follows Android Q+ dark-mode toggle.
 * "Light" / "Dark" / "AMOLED" / "Midnight" force a specific mode at the
 * AppCompatDelegate level; the actual color palette is selected in
 * [SettingsActivity] before setContentView by inflating the matching
 * theme override.
 *
 * Persisted in SharedPreferences under key "theme".
 */
object ThemeManager {

    enum class Mode(val value: String) {
        SYSTEM("system"),
        LIGHT("light"),
        DARK("dark"),
        AMOLED("amoled"),
        MIDNIGHT("midnight");

        companion object {
            fun fromValue(v: String?): Mode = entries.firstOrNull { it.value == v } ?: SYSTEM
        }
    }

    fun current(): Mode = Mode.fromValue(App.prefs.getString(KEY, Mode.SYSTEM.value))

    fun apply() {
        val mode = current()
        // AppCompatDelegate handles the system/light/dark flip natively.
        AppCompatDelegate.setDefaultNightMode(
            when (mode) {
                Mode.SYSTEM  -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                Mode.LIGHT   -> AppCompatDelegate.MODE_NIGHT_NO
                Mode.DARK,
                Mode.AMOLED,
                Mode.MIDNIGHT -> AppCompatDelegate.MODE_NIGHT_YES
            }
        )
    }

    /** Resource id of the theme to apply on the Activity. */
    fun themeResId(): Int {
        // All custom themes use AppCompatDelegate night-mode for the system flip.
        // The Activity-level theme pick handles AMOLED vs. Dark vs. Midnight.
        return when (current()) {
            Mode.SYSTEM  -> com.jdx.videoplayer.R.style.Theme_MLCAndroid
            Mode.LIGHT   -> com.jdx.videoplayer.R.style.Theme_MLCAndroid
            Mode.DARK    -> com.jdx.videoplayer.R.style.Theme_MLCAndroid_Dark
            Mode.AMOLED  -> com.jdx.videoplayer.R.style.Theme_MLCAndroid_Amoled
            Mode.MIDNIGHT -> com.jdx.videoplayer.R.style.Theme_MLCAndroid_Midnight
        }
    }

    private const val KEY = "theme"
}
