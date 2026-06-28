package com.jdx.videoplayer.util

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.TypedValue
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import com.jdx.videoplayer.R

/**
 * Misc UI helpers — colors, dimensions, version info.
 */
object Ui {

    @ColorInt
    fun themeColor(context: Context, @AttrRes attr: Int): Int {
        val tv = TypedValue()
        context.theme.resolveAttribute(attr, tv, true)
        return tv.data
    }

    fun dp(context: Context, value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.resources.displayMetrics)

    fun appVersion(context: Context): String = try {
        val pkg = context.packageManager.getPackageInfo(context.packageName, 0)
        "${pkg.versionName} (${if (Build.VERSION.SDK_INT >= 28) pkg.longVersionCode else pkg.versionCode})"
    } catch (e: PackageManager.NameNotFoundException) {
        "?"
    }

    /** Human-readable "1h 23m 45s" for media scrubbers. */
    fun formatTime(seconds: Long): String {
        if (seconds <= 0) return "00:00"
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
        else String.format("%02d:%02d", m, s)
    }

    /** Color shortcut for the brand primary. */
    @ColorInt
    fun primary(context: Context): Int = ContextCompat.getColor(context, R.color.brand_primary)
}
