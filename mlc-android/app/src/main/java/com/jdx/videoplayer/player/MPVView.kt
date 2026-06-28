package com.jdx.videoplayer.player

import android.content.Context
import android.graphics.PixelFormat
import android.util.AttributeSet
import android.util.Log
import android.view.SurfaceHolder
import android.view.SurfaceView

/**
 * SurfaceView that hands its Surface to libmpv for GPU rendering.
 *
 * Lifecycle:
 *   - surfaceCreated  → [MPVLib.attachSurface]
 *   - surfaceDestroyed → [MPVLib.attachSurface](null)
 *
 * The view itself is intentionally dumb — all playback control lives in
 * [PlayerActivity]. This separation keeps the surface lifecycle visible
 * and prevents accidental leaks across configuration changes.
 */
class MPVView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0
) : SurfaceView(context, attrs, defStyle), SurfaceHolder.Callback {

    private var surfaceAttached = false

    init {
        holder.addCallback(this)
        holder.setFormat(PixelFormat.RGBA_8888)
        // Keep the buffer in sync with the display refresh; avoids tearing
        // when mpv's render thread pushes frames.
        holder.setKeepScreenOn(true)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        Log.d(TAG, "surfaceCreated")
        if (!surfaceAttached) {
            MPVLib.attachSurface(holder.surface)
            surfaceAttached = true
        }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        Log.d(TAG, "surfaceChanged: ${width}x${height}")
        // mpv handles video reconfig on its own via the wid binding.
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        Log.d(TAG, "surfaceDestroyed")
        if (surfaceAttached) {
            MPVLib.attachSurface(null)
            surfaceAttached = false
        }
    }

    fun release() {
        holder.removeCallback(this)
        if (surfaceAttached) {
            MPVLib.attachSurface(null)
            surfaceAttached = false
        }
    }

    companion object {
        private const val TAG = "MPVView"
    }
}
