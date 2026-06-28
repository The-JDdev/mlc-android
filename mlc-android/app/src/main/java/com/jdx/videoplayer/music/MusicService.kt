package com.jdx.videoplayer.music

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import com.jdx.videoplayer.R
import com.jdx.videoplayer.player.MPVLib
import com.jdx.videoplayer.player.PlayerCommands

/**
 * Foreground service for music playback. Lets audio keep playing when
 * the user backgrounds the music activity. The actual playback engine
 * is still libmpv — this service just owns the foreground notification
 * and reuses the same PlaybackService notification channel id.
 */
class MusicService : LifecycleService() {

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        PlayerCommands.register { cmd ->
            when (cmd) {
                PlayerCommands.Cmd.TOGGLE_PAUSE -> MPVLib.togglePause()
                PlayerCommands.Cmd.STOP -> { MPVLib.stop(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
                PlayerCommands.Cmd.NEXT_TRACK -> MPVLib.command("playlist-next")
                PlayerCommands.Cmd.PREV_TRACK -> MPVLib.command("playlist-prev")
                else -> {}
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        startForeground(NOTIF_ID, buildNotification("Playing music"))
        return START_STICKY
    }

    override fun onDestroy() {
        PlayerCommands.unregister { /* same instance */ }
        super.onDestroy()
    }

    private fun buildNotification(text: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("MLC Music")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_play)
            .setOngoing(true)
            .setColorized(true)
            .setColor(androidx.core.content.ContextCompat.getColor(this, R.color.brand_primary))
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(NotificationChannel(
                CHANNEL_ID, "Music", NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Music playback" })
        }
    }

    companion object {
        private const val CHANNEL_ID = "mlc_music"
        private const val NOTIF_ID = 2
    }
}
