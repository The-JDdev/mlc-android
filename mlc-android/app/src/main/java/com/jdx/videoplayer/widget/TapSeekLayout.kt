package com.jdx.videoplayer.widget

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import com.jdx.videoplayer.R
import com.jdx.videoplayer.databinding.WidgetTapSeekBinding
import kotlin.math.abs

/**
 * Two-zone double-tap-to-seek overlay, modelled after the decompiled
 * `TapSeekLayout`. The left third of the screen triggers -10s seeks on
 * double tap; the right third triggers +10s. A ripple + counter text
 * confirms each seek.
 *
 * Usage: drop this as a child of the player root layout (between
 * MPVView and the controls panel) and set [onSeek].
 */
class TapSeekLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    private val binding: WidgetTapSeekBinding =
        WidgetTapSeekBinding.inflate(LayoutInflater.from(context), this, true)

    var onSeek: ((deltaSeconds: Double) -> Unit)? = null

    private val handler = Handler(Looper.getMainLooper())
    private var lastTapTime = 0L
    private var lastTapX = 0f
    private var consecutiveTaps = 0
    private var cumulativeDelta = 0
    private val hideRunnable = Runnable { hide() }

    fun hide() {
        binding.leftRipple.visibility = View.INVISIBLE
        binding.rightRipple.visibility = View.INVISIBLE
        binding.counterText.visibility = View.INVISIBLE
        consecutiveTaps = 0
        cumulativeDelta = 0
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            val now = SystemClock.uptimeMillis()
            if (now - lastTapTime < DOUBLE_TAP_WINDOW_MS &&
                abs(event.x - lastTapX) < SAME_TAP_SLOP) {
                // Double-tap confirmed
                handler.removeCallbacks(hideRunnable)
                val onLeft = event.x < width / 3f
                val delta = if (onLeft) -10 else 10
                cumulativeDelta += delta
                consecutiveTaps++
                showRipple(onLeft, cumulativeDelta)
                onSeek?.invoke(delta.toDouble())
                handler.postDelayed(hideRunnable, HIDE_DELAY_MS)
                lastTapTime = 0
                return true
            } else {
                // First tap — wait for potential double
                lastTapTime = now
                lastTapX = event.x
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun showRipple(onLeft: Boolean, delta: Int) {
        val target = if (onLeft) binding.leftRipple else binding.rightRipple
        val other  = if (onLeft) binding.rightRipple else binding.leftRipple
        other.visibility = View.INVISIBLE
        target.visibility = View.VISIBLE
        target.animate().scaleX(1.4f).scaleY(1.4f).alpha(0.5f).setDuration(200)
            .withEndAction {
                target.scaleX = 1f; target.scaleY = 1f; target.alpha = 1f
            }.start()

        binding.counterText.text = (if (delta >= 0) "+" else "") + "$delta s"
        binding.counterText.visibility = View.VISIBLE
    }

    companion object {
        private const val DOUBLE_TAP_WINDOW_MS = 280L
        private const val SAME_TAP_SLOP = 80f
        private const val HIDE_DELAY_MS = 1200L
    }
}
