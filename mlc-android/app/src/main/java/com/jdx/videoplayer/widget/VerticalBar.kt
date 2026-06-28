package com.jdx.videoplayer.widget

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.RelativeLayout
import android.widget.SeekBar
import android.widget.TextView
import com.jdx.videoplayer.R
import com.jdx.videoplayer.databinding.WidgetVerticalBarBinding
import com.jdx.videoplayer.util.L

/**
 * Floating vertical bar shown briefly while the user adjusts brightness
 * or volume via vertical swipe inside [com.jdx.videoplayer.ui.PlayerActivity].
 *
 * Mirrors the decompiled `BrightnessBar` / `SoundBar` classes that extend
 * `ScreenVerticalBar`. We use a single unified widget here — the
 * [kind] parameter controls which icon/label is shown.
 */
class VerticalBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {

    enum class Kind { BRIGHTNESS, VOLUME }

    private val binding: WidgetVerticalBarBinding =
        WidgetVerticalBarBinding.inflate(LayoutInflater.from(context), this, true)

    var kind: Kind = Kind.BRIGHTNESS
        set(value) { field = value; updateLabel() }

    var value: Int = 0
        set(v) { field = v.coerceIn(0, 100); updateDisplay() }

    init {
        updateLabel()
        updateDisplay()
    }

    private fun updateLabel() {
        binding.iconText.text = when (kind) {
            Kind.BRIGHTNESS -> context.getString(R.string.brightness_label)
            Kind.VOLUME     -> context.getString(R.string.volume_label)
        }
    }

    private fun updateDisplay() {
        binding.bar.max = 100
        binding.bar.progress = value
        binding.percentText.text = "$value%"
    }
}
