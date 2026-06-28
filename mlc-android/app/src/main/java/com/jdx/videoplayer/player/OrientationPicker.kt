package com.jdx.videoplayer.player

import android.content.pm.ActivityInfo
import android.util.Rational
import com.jdx.videoplayer.util.L

/**
 * Picks the best screen orientation for the currently playing video
 * based on its aspect ratio.
 *
 *   - ratio > 1.2  → landscape  (16:9 / 21:9 / 4:3 videos)
 *   - ratio < 0.85 → portrait   (phone-shot vertical videos)
 *   - otherwise    → sensor (let the user rotate freely)
 *
 * Used by [com.jdx.videoplayer.ui.PlayerActivity] on first
 * onVideoReconfig.
 */
object OrientationPicker {

    fun bestOrientationFor(width: Int, height: Int): Int {
        if (width <= 0 || height <= 0) return ActivityInfo.SCREEN_ORIENTATION_SENSOR
        val ratio = width.toFloat() / height.toFloat()
        L.d(TAG, "video $width x $height → ratio $ratio")
        return when {
            ratio > 1.2f  -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            ratio < 0.85f -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else          -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
        }
    }

    fun aspectRational(width: Int, height: Int): Rational {
        if (width <= 0 || height <= 0) return Rational(16, 9)
        return if (width > height) Rational(width, height) else Rational(height, width)
    }

    private const val TAG = "OrientationPicker"
}
