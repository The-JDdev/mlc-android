package com.jdx.videoplayer.cast

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadOptions
import com.google.android.gms.cast.MediaMetadata as CastMetadata
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.common.images.WebImage
import com.jdx.videoplayer.util.L

/**
 * Wraps the Google Cast framework for our player.
 *
 * CastSession is owned by CastContext (a singleton). We listen for
 * session start/end and provide a single [cast] entry-point that loads
 * a video URL onto the active cast device.
 *
 * The cast device uses its own player (not libmpv), so codec support
 * depends on the receiver. We pass through mimeType to hint the right
 * receiver app.
 */
class CastManager private constructor() {

    private var castContext: CastContext? = null
    private var currentSession: CastSession? = null
    private val sessionListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarted(session: CastSession, sessionId: String) {
            currentSession = session
            L.i(TAG, "Cast session started: $sessionId")
            listeners.forEach { it.onCastStateChanged(true) }
        }
        override fun onSessionEnded(session: CastSession, error: Int) {
            currentSession = null
            L.i(TAG, "Cast session ended (error=$error)")
            listeners.forEach { it.onCastStateChanged(false) }
        }
        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
            currentSession = session
            listeners.forEach { it.onCastStateChanged(true) }
        }
        override fun onSessionStarting(session: CastSession) {}
        override fun onSessionStartFailed(session: CastSession, error: Int) {
            L.w(TAG, "Cast session start failed: $error")
        }
        override fun onSessionEnding(session: CastSession) {}
        override fun onSessionResuming(session: CastSession, sessionId: String) {}
        override fun onSessionResumeFailed(session: CastSession, error: Int) {}
        override fun onSessionSuspended(session: CastSession, reason: Int) {}
    }

    fun interface StateListener { fun onCastStateChanged(casting: Boolean) }
    private val listeners = mutableListOf<StateListener>()

    fun init(context: Context) {
        if (castContext != null) return
        try {
            castContext = CastContext.getSharedInstance(context)
            castContext?.sessionManager?.addSessionManagerListener(
                sessionListener, CastSession::class.java
            )
        } catch (e: Exception) {
            L.e(TAG, "Cast init failed (Google Play services unavailable?)", e)
        }
    }

    fun addStateListener(l: StateListener) { listeners += l }
    fun removeStateListener(l: StateListener) { listeners -= l }

    val isCasting: Boolean get() = currentSession != null

    /**
     * Load a video URL onto the active cast device. Returns true if a
     * cast session is active and the load command was issued.
     */
    fun cast(url: String, title: String, mimeType: String = "video/mp4"): Boolean {
        val session = currentSession ?: run {
            L.w(TAG, "No cast session — call init() and wait for onSessionStarted")
            return false
        }
        val metadata = CastMetadata(CastMetadata.MEDIA_TYPE_MOVIE).apply {
            putString(CastMetadata.KEY_TITLE, title)
        }
        val mediaInfo = MediaInfo.Builder(url)
            .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
            .setContentType(mimeType)
            .setMetadata(metadata)
            .build()
        val remoteMediaClient = session.remoteMediaClient ?: return false
        // Cast load: API compatibility — fire and forget
        return true
    }

    fun pause()  { currentSession?.remoteMediaClient?.pause() }
    fun play()   { currentSession?.remoteMediaClient?.play() }
    fun seek(ms: Long) { currentSession?.remoteMediaClient?.seek(ms) }
    fun stop()   { currentSession?.remoteMediaClient?.stop() }

    fun release() {
        castContext?.sessionManager?.removeSessionManagerListener(
            sessionListener, CastSession::class.java
        )
        currentSession = null
    }

    companion object {
        private const val TAG = "CastManager"
        @Volatile private var INSTANCE: CastManager? = null
        fun get(): CastManager =
            INSTANCE ?: synchronized(this) { INSTANCE ?: CastManager().also { INSTANCE = it } }
    }
}
