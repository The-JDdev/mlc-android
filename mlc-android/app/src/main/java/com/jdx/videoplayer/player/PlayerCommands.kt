package com.jdx.videoplayer.player
import android.util.Log

/**
 * Singleton dispatcher used by [MediaButtonReceiver] and the
 * [com.jdx.videoplayer.service.PlaybackService] notification to control
 * the active player without holding a direct reference (which leaks
 * across Activity recreations).
 *
 * Activities register/unregister themselves here on resume/pause.
 */
object PlayerCommands {

    @Volatile private var holder: Holder? = null

    fun interface Holder {
        fun onPlayerCommand(cmd: Cmd)
    }

    enum class Cmd {
        TOGGLE_PAUSE, STOP, SEEK_FORWARD_10, SEEK_BACK_10,
        SEEK_FORWARD_30, SEEK_BACK_30,
        NEXT_TRACK, PREV_TRACK
    }

    fun register(h: Holder)   { holder = h }
    fun unregister(h: Holder) { if (holder === h) holder = null }

    // -- Convenience wrappers ------------------------------------------------
    fun togglePause()        { dispatch(Cmd.TOGGLE_PAUSE) }
    fun stop()               { dispatch(Cmd.STOP) }
    fun seekRelative(deltaSeconds: Double) {
        when {
            deltaSeconds > 0 -> dispatch(if (deltaSeconds >= 30) Cmd.SEEK_FORWARD_30 else Cmd.SEEK_FORWARD_10)
            else             -> dispatch(if (-deltaSeconds >= 30) Cmd.SEEK_BACK_30 else Cmd.SEEK_BACK_10)
        }
    }
    fun nextTrack()          { dispatch(Cmd.NEXT_TRACK) }
    fun prevTrack()          { dispatch(Cmd.PREV_TRACK) }

    private fun dispatch(cmd: Cmd) {
        holder?.onPlayerCommand(cmd) ?: Log.w("PlayerCommands", "no holder for $cmd")
    }

    private const val TAG = "PlayerCommands"
}
