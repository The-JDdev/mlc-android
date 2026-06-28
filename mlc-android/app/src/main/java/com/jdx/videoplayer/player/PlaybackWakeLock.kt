package com.jdx.videoplayer.player

import android.content.Context
import android.os.PowerManager
import com.jdx.videoplayer.util.L

/**
 * Acquires a partial wake lock while playback is active so the device
 * doesn't sleep mid-video. Released automatically when [release] is
 * called (typically from PlayerActivity.onDestroy / onPause).
 *
 * The lock is held at PARTIAL_WAKE_LOCK level — we don't keep the
 * screen bright (the Activity's FLAG_KEEP_SCREEN_ON does that).
 */
class PlaybackWakeLock(context: Context) {

    private val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "mlc:playback")

    fun acquire() {
        if (lock.isHeld) return
        try {
            // No timeout — Activity lifecycle releases it.
            lock.acquire()
            L.d(TAG, "Wake lock acquired")
        } catch (e: Exception) {
            L.w(TAG, "Wake lock acquire failed", e)
        }
    }

    fun release() {
        if (lock.isHeld) {
            try { lock.release(); L.d(TAG, "Wake lock released") } catch (_: Throwable) {}
        }
    }

    companion object { private const val TAG = "WakeLock" }
}
