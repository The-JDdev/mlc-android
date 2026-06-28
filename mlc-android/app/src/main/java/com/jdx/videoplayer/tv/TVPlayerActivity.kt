package com.jdx.videoplayer.tv

import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import com.jdx.videoplayer.player.MPVLib
import com.jdx.videoplayer.player.MPVView
import com.jdx.videoplayer.util.L

/**
 * TV-specific player activity. MPV handles all playback — we just
 * provide a full-screen surface and forward remote-control key events
 * to MPVLib (D-pad left/right = seek, OK = play/pause, back = exit).
 *
 * For richer TV controls (overlay UI, chapter skip) we'd use
 * PlaybackSupportFragment from leanback — left as a TODO for v2.
 */
class TVPlayerActivity : FragmentActivity(), MPVLib.Callbacks {

    private var mpvView: MPVView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!MPVLib.create(this)) {
            L.e(TAG, "MPVLib create failed")
            finish(); return
        }
        mpvView = MPVView(this).apply {
            layoutParams = android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        setContentView(mpvView)

        intent.data?.let { uri ->
            // For TV, content URIs need same SAF-to-cache dance as mobile.
            val path = com.jdx.videoplayer.core.Storage.resolvePlayablePath(this, uri)
            path?.let { MPVLib.loadFile(it) }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        mpvView?.release()
    }

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        when (keyCode) {
            android.view.KeyEvent.KEYCODE_DPAD_LEFT  -> { MPVLib.seekRelative(-10.0); return true }
            android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> { MPVLib.seekRelative(10.0); return true }
            android.view.KeyEvent.KEYCODE_DPAD_UP    -> { MPVLib.setVolume(MPVLib.getVolume() + 5); return true }
            android.view.KeyEvent.KEYCODE_DPAD_DOWN  -> { MPVLib.setVolume(MPVLib.getVolume() - 5); return true }
            android.view.KeyEvent.KEYCODE_DPAD_CENTER,
            android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> { MPVLib.togglePause(); return true }
            android.view.KeyEvent.KEYCODE_MEDIA_PLAY -> { MPVLib.play(); return true }
            android.view.KeyEvent.KEYCODE_MEDIA_PAUSE -> { MPVLib.pause(); return true }
            android.view.KeyEvent.KEYCODE_MEDIA_STOP -> { MPVLib.stop(); finish(); return true }
        }
        return super.onKeyDown(keyCode, event)
    }

    // MPVLib.Callbacks — no-op for now (no overlay UI on TV)
    override fun onFileLoaded() {}
    override fun onVideoReconfig() {}
    override fun onPropertyChange(name: String) {}
    override fun onEndFile(reason: Int) { if (reason == 0) finish() }
    override fun onLogMessage(prefix: String, level: String, text: String) {}
    override fun onShutdown() {}

    companion object { private const val TAG = "TVPlayerActivity" }
}
