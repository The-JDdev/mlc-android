package com.jdx.videoplayer.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.view.KeyEvent

/**
 * Receives hardware media-button events (wired headset, Bluetooth,
 * notification media controls) and forwards them to the active player.
 *
 * Wired into the manifest as a <receiver> with MEDIA_BUTTON intent-filter.
 */
class MediaButtonReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MEDIA_BUTTON) return
        val event = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT) as? KeyEvent
        } ?: return
        if (event.action != KeyEvent.ACTION_UP) return

        Log.d(TAG, "Media button: keyCode=${event.keyCode}")
        when (event.keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> PlayerCommands.togglePause()
            KeyEvent.KEYCODE_MEDIA_NEXT,
            KeyEvent.KEYCODE_MEDIA_SKIP_FORWARD -> PlayerCommands.seekRelative(10.0)
            KeyEvent.KEYCODE_MEDIA_PREVIOUS,
            KeyEvent.KEYCODE_MEDIA_SKIP_BACKWARD -> PlayerCommands.seekRelative(-10.0)
            KeyEvent.KEYCODE_MEDIA_STOP -> PlayerCommands.stop()
        }
    }

    companion object {
        private const val TAG = "MediaButtonReceiver"
    }
}
