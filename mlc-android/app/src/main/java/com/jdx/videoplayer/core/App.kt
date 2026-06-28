package com.jdx.videoplayer.core

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.jdx.videoplayer.BuildConfig
import java.io.File

/**
 * Application entry point. Owns the singleton [prefs] and bootstraps the
 * libmlc_mpv.so native bridge as soon as the process starts, so any
 * Activity can talk to mpv immediately.
 *
 * MPV's config / scripts / cache directory is created on first launch
 * under `filesDir/mpv/`.
 */
class App : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // Apply the user's chosen theme as early as possible.
        com.jdx.videoplayer.util.ThemeManager.apply()

        // Prepare mpv config dir up-front.
        File(filesDir, "mpv/scripts").mkdirs()
        File(filesDir, "mpv/shaders").mkdirs()
        File(filesDir, "mpv/fonts").mkdirs()

        if (BuildConfig.DEBUG) {
            Log.i(TAG, "App created — version ${BuildConfig.VERSION_NAME}")
        }
    }

    companion object {
        const val PREFS_NAME = "mlc_prefs"
        const val TAG = "MLCApp"

        lateinit var instance: App
            private set

        lateinit var prefs: SharedPreferences
            private set

        /** Where mpv stores config, scripts, fonts. */
        val mpvConfigDir: File
            get() = File(instance.filesDir, "mpv")
    }
}
