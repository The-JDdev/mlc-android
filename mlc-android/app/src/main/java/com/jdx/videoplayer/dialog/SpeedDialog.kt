package com.jdx.videoplayer.dialog

import android.app.Dialog
import android.os.Bundle
import android.widget.SeekBar
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import com.jdx.videoplayer.databinding.DialogSpeedBinding
import com.jdx.videoplayer.player.MPVLib

/**
 * Playback-speed dialog. Slider 0.25x–4x, plus 6 preset chips (0.5/0.75/
 * 1.0/1.25/1.5/2.0). Changes apply live via [MPVLib.setSpeed].
 */
class SpeedDialog : DialogFragment() {

    private var _binding: DialogSpeedBinding? = null
    private val binding get() = _binding!!

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        _binding = DialogSpeedBinding.inflate(layoutInflater)

        val current = (MPVLib.getSpeed() * 100).toInt()
        binding.slider.max = 375          // 0.25 .. 4.00 → 25..400
        binding.slider.progress = (current - 25).coerceIn(0, 375)
        updateLabel(current / 100f)

        binding.slider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val speed = (progress + 25) / 100f
                updateLabel(speed)
                if (fromUser) MPVLib.setSpeed(speed)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        val presets = listOf(
            binding.preset050 to 0.5f,
            binding.preset075 to 0.75f,
            binding.preset100 to 1.0f,
            binding.preset125 to 1.25f,
            binding.preset150 to 1.5f,
            binding.preset200 to 2.0f
        )
        presets.forEach { (btn, speed) ->
            btn.setOnClickListener {
                binding.slider.progress = ((speed * 100).toInt() - 25).coerceIn(0, 375)
                updateLabel(speed)
                MPVLib.setSpeed(speed)
            }
        }

        return AlertDialog.Builder(requireContext())
            .setTitle(com.jdx.videoplayer.R.string.speed_title)
            .setView(binding.root)
            .setPositiveButton(android.R.string.ok, null)
            .create()
    }

    override fun onDestroyView() {
        super.onDestroyView(); _binding = null
    }

    private fun updateLabel(speed: Float) {
        binding.speedText.text = String.format("%.2fx", speed)
    }
}
