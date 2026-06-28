package com.jdx.videoplayer.dialog

import android.app.Dialog
import android.os.Bundle
import android.widget.SeekBar
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import com.jdx.videoplayer.databinding.DialogSubtitleSettingsBinding
import com.jdx.videoplayer.subtitle.SubtitleManager

/**
 * Subtitle settings dialog. Sliders for font size, vertical position,
 * and delay (in tenths of a second). Plus a "reset" button.
 *
 * All changes apply live via [SubtitleManager] which forwards to mpv's
 * `sub-font-size` / `sub-pos` / `sub-delay` properties.
 */
class SubtitleSettingsDialog : DialogFragment() {

    private var _binding: DialogSubtitleSettingsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        _binding = DialogSubtitleSettingsBinding.inflate(layoutInflater)

        // Font size: 8 .. 200
        binding.fontSizeSlider.max = 200 - 8
        binding.fontSizeSlider.progress = SubtitleManager.getFontSize() - 8
        binding.fontSizeValue.text = "${SubtitleManager.getFontSize()} sp"
        binding.fontSizeSlider.setOnSeekBarChangeListener(simple { p, fromUser ->
            val v = p + 8
            binding.fontSizeValue.text = "$v sp"
            if (fromUser) SubtitleManager.setFontSize(v)
        })

        // Position: 0 (top) .. 100 (bottom)
        binding.positionSlider.max = 100
        val curPos = try { com.jdx.videoplayer.player.MPVLib
            .getDouble("sub-pos", 100.0).toInt() } catch (_: Throwable) { 100 }
        binding.positionSlider.progress = curPos
        binding.positionValue.text = "$curPos%"
        binding.positionSlider.setOnSeekBarChangeListener(simple { p, fromUser ->
            binding.positionValue.text = "$p%"
            if (fromUser) SubtitleManager.setVerticalPosition(p)
        })

        // Delay: -30.0 .. +30.0 seconds, in tenths
        binding.delaySlider.max = 600  // -300 .. +300
        val curDelay = (SubtitleManager.getDelay() * 10).toInt().coerceIn(-300, 300)
        binding.delaySlider.progress = curDelay + 300
        binding.delayValue.text = String.format("%+.1fs", curDelay / 10.0)
        binding.delaySlider.setOnSeekBarChangeListener(simple { p, fromUser ->
            val delay = (p - 300) / 10.0
            binding.delayValue.text = String.format("%+.1fs", delay)
            if (fromUser) SubtitleManager.setDelay(delay)
        })

        return AlertDialog.Builder(requireContext())
            .setTitle(com.jdx.videoplayer.R.string.subtitle_settings_title)
            .setView(binding.root)
            .setPositiveButton(android.R.string.ok, null)
            .setNeutralButton(com.jdx.videoplayer.R.string.reset) { _, _ ->
                SubtitleManager.setFontSize(55)
                SubtitleManager.setVerticalPosition(100)
                SubtitleManager.setDelay(0.0)
            }
            .create()
    }

    override fun onDestroyView() {
        super.onDestroyView(); _binding = null
    }

    private fun simple(onChange: (progress: Int, fromUser: Boolean) -> Unit) =
        object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) = onChange(p, fromUser)
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        }
}
