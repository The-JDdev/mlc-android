package com.jdx.videoplayer.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import androidx.media.app.NotificationCompat.MediaStyle
import com.jdx.videoplayer.R
import com.jdx.videoplayer.player.MPVLib
import com.jdx.videoplayer.player.PlayerCommands
import com.jdx.videoplayer.ui.PlayerActivity
import com.jdx.videoplayer.util.L
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Foreground playback service with a proper [MediaSessionCompat].
 *
 * The mpv handle is owned by [com.jdx.videoplayer.player.MPVLib] (process-
 * wide singleton); this service exposes it to the system as a media
 * session so the lock-screen / notification shade / Android Auto /
 * Bluetooth media buttons all work.
 *
 * Lifecycle:
 *   - onCreate  → register PlayerCommands + create media session
 *   - onStartCommand → enter foreground + start notification refresh loop
 *   - onDestroy → release session
 */
class PlaybackService : LifecycleService() {

    private var mediaSession: MediaSessionCompat? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        createMediaSession()
        PlayerCommands.register { cmd -> handleCommand(cmd) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        startForeground(NOTIF_ID, buildNotification())
        lifecycleScope.launch {
            while (true) {
                delay(1000)
                refreshNotification()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        PlayerCommands.unregister { /* same instance */ }
        mediaSession?.run {
            isActive = false
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    // --- Media session ----------------------------------------------------

    private fun createMediaSession() {
        mediaSession = MediaSessionCompat(this, "MLCPlayer").apply {
            setFlags(
                MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS or
                MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS
            )
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay()         { MPVLib.play() }
                override fun onPause()        { MPVLib.pause() }
                override fun onSkipToNext()   { MPVLib.seekRelative(30.0) }
                override fun onSkipToPrevious() { MPVLib.seekRelative(-30.0) }
                override fun onStop() {
                    MPVLib.stop()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                override fun onSeekTo(pos: Long) { MPVLib.setTime(pos / 1000.0) }
                override fun onFastForward()     { MPVLib.seekRelative(10.0) }
                override fun onRewind()          { MPVLib.seekRelative(-10.0) }
            })
            isActive = true
        }
    }

    private fun updatePlaybackState() {
        val paused = try { MPVLib.getBool("pause", true) } catch (_: Throwable) { true }
        val pos    = try { MPVLib.getDouble("time-pos", 0.0) } catch (_: Throwable) { 0.0 } * 1000
        val state  = if (paused) PlaybackStateCompat.STATE_PAUSED else PlaybackStateCompat.STATE_PLAYING
        val pb = PlaybackStateCompat.Builder()
            .setActions(
                PlaybackStateCompat.ACTION_PLAY or
                PlaybackStateCompat.ACTION_PAUSE or
                PlaybackStateCompat.ACTION_PLAY_PAUSE or
                PlaybackStateCompat.ACTION_STOP or
                PlaybackStateCompat.ACTION_SEEK_TO or
                PlaybackStateCompat.ACTION_FAST_FORWARD or
                PlaybackStateCompat.ACTION_REWIND or
                PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS
            )
            .setState(state, pos.toLong(), 1.0f)
            .build()
        mediaSession?.setPlaybackState(pb)
    }

    private fun updateMetadata() {
        val title = try { MPVLib.getString("media-title") } catch (_: Throwable) { "" }
            .ifBlank { getString(R.string.app_name) }
        val dur   = try { MPVLib.getDouble("duration", 0.0) } catch (_: Throwable) { 0.0 } * 1000
        val md = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE,    title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST,   getString(R.string.app_name))
            .putLong (MediaMetadataCompat.METADATA_KEY_DURATION,  dur.toLong())
            .build()
        mediaSession?.setMetadata(md)
    }

    // --- Commands ---------------------------------------------------------

    private fun handleCommand(cmd: PlayerCommands.Cmd) {
        when (cmd) {
            PlayerCommands.Cmd.TOGGLE_PAUSE -> MPVLib.togglePause()
            PlayerCommands.Cmd.STOP -> {
                MPVLib.stop()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            PlayerCommands.Cmd.SEEK_FORWARD_10  -> MPVLib.seekRelative(10.0)
            PlayerCommands.Cmd.SEEK_BACK_10     -> MPVLib.seekRelative(-10.0)
            PlayerCommands.Cmd.SEEK_FORWARD_30  -> MPVLib.seekRelative(30.0)
            PlayerCommands.Cmd.SEEK_BACK_30     -> MPVLib.seekRelative(-30.0)
            else -> {}
        }
        refreshNotification()
    }

    private fun refreshNotification() {
        updateMetadata()
        updatePlaybackState()
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.notify(NOTIF_ID, buildNotification())
    }

    // --- Notification -----------------------------------------------------

    private fun buildNotification(): Notification {
        val title  = try { MPVLib.getString("media-title") } catch (_: Throwable) { "" }
            .ifBlank { getString(R.string.app_name) }
        val pos    = try { MPVLib.getDouble("time-pos", 0.0).toLong() } catch (_: Throwable) { 0L }
        val dur    = try { MPVLib.getDouble("duration", 0.0).toLong() } catch (_: Throwable) { 0L }
        val paused = try { MPVLib.getBool("pause", true) } catch (_: Throwable) { true }

        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, PlayerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseAction = NotificationCompat.Action.Builder(
            if (paused) R.drawable.ic_play else R.drawable.ic_pause,
            if (paused) getString(R.string.play) else getString(R.string.pause),
            pendingCommand(PlayerCommands.Cmd.TOGGLE_PAUSE)
        ).build()

        val stopAction = NotificationCompat.Action.Builder(
            R.drawable.ic_stop, getString(R.string.stop),
            pendingCommand(PlayerCommands.Cmd.STOP)
        ).build()

        val fwdAction = NotificationCompat.Action.Builder(
            R.drawable.ic_pause, getString(R.string.seek_fwd_30),
            pendingCommand(PlayerCommands.Cmd.SEEK_FORWARD_30)
        ).build()

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(
                com.jdx.videoplayer.util.Ui.formatTime(pos) +
                " / " + com.jdx.videoplayer.util.Ui.formatTime(dur)
            )
            .setSmallIcon(R.drawable.ic_play)
            .setContentIntent(openIntent)
            .addAction(playPauseAction)
            .addAction(fwdAction)
            .addAction(stopAction)
            .setOngoing(!paused)
            .setColorized(true)
            .setColor(ContextCompat.getColor(this, R.color.brand_primary))
            .setStyle(MediaStyle()
                .setMediaSession(mediaSession?.sessionToken)
                .setShowActionsInCompactView(0, 1, 2))
            .build()
    }

    private fun pendingCommand(cmd: PlayerCommands.Cmd): PendingIntent {
        val intent = Intent(this, PlaybackService::class.java)
            .setAction("ACTION_CMD")
            .putExtra("cmd", cmd.name)
        return PendingIntent.getService(
            this, cmd.ordinal, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val ch = NotificationChannel(CHANNEL_ID, "Playback", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Media playback controls"
                setShowBadge(false)
            }
            nm?.createNotificationChannel(ch)
        }
    }

    companion object {
        private const val CHANNEL_ID = "mlc_playback"
        private const val NOTIF_ID = 1
    }
}
