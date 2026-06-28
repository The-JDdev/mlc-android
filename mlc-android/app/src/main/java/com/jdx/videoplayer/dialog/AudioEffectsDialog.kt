package com.jdx.videoplayer.dialog

import android.app.Dialog
import android.os.Bundle
import android.widget.SeekBar
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import com.jdx.videoplayer.audio.AudioEffects
import com.jdx.videoplayer.databinding.DialogAudioEffectsBinding

/**
 * Audio effects dialog. Sliders for BassBoost / Virtualizer strengths,
 * Equalizer band sliders, and a Reverb preset spinner. Wraps
 * [AudioEffects] which itself wraps the Android AudioEffect family.
 */
class AudioEffectsDialog(
    private val effects: AudioEffects
) : DialogFragment() {

    private var _binding: DialogAudioEffectsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        _binding = DialogAudioEffectsBinding.inflate(layoutInflater)

        // Bass
        binding.bassSlider.max = 1000
        binding.bassSlider.progress = effects.getBassBoost()
        binding.bassValue.text = "${effects.getBassBoost() / 10}%"
        binding.bassSlider.setOnSeekBarChangeListener(simple { p, fromUser ->
            binding.bassValue.text = "${p / 10}%"
            if (fromUser) effects.setBassBoost(p.toShort())
        })

        // Virtualizer
        binding.virtSlider.max = 1000
        binding.virtSlider.progress = effects.getVirtualizer()
        binding.virtValue.text = "${effects.getVirtualizer() / 10}%"
        binding.virtSlider.setOnSeekBarChangeListener(simple { p, fromUser ->
            binding.virtValue.text = "${p / 10}%"
            if (fromUser) effects.setVirtualizer(p.toShort())
        })

        // EQ bands
        val bands = effects.equalizerBands()
        if (bands.isEmpty()) {
            binding.eqContainer.visibility = android.view.View.GONE
        } else {
            bands.forEach { band ->
                val sb = SeekBar(requireContext()).apply {
                    val range = (band.levelMillibels.toInt())
                    max = 1500 + 1500
                    progress = 1500 + range
                    setOnSeekBarChangeListener(simple { p, fromUser ->
                        if (fromUser) effects.setBandLevel(band.index, (p - 1500).toShort())
                    })
                }
                val label = android.widget.TextView(requireContext()).apply {
                    text = "${band.freqHz / 1000} kHz"
                    setTextColor(android.graphics.Color.WHITE)
                    textSize = 11f
                }
                val row = android.widget.LinearLayout(requireContext()).apply {
                    orientation = android.widget.LinearLayout.VERTICAL
                    addView(label)
                    addView(sb)
                }
                binding.eqContainer.addView(row)
            }
        }

        // EQ preset chips
        binding.eqPresetsContainer.removeAllViews()
        com.jdx.videoplayer.audio.EqualizerPresets.NAMES.forEach { name ->
            val chip = com.google.android.material.chip.Chip(requireContext()).apply {
                text = name
                isCheckable = true
                setOnClickListener {
                    com.jdx.videoplayer.audio.EqualizerPresets.ALL[name]?.forEachIndexed { i, (_, level) ->
                        effects.setBandLevel(i, level.toShort())
                    }
                }
            }
            binding.eqPresetsContainer.addView(chip)
        }

        // Reverb presets
        val reverbNames = resources.getStringArray(com.jdx.videoplayer.R.array.reverb_preset_names)
        val reverbValues = intArrayOf(
            0,  // PRESET_NONE
            1,  // PRESET_SMALLROOM
            2,  // PRESET_MEDIUMROOM
            3,  // PRESET_LARGEROOM
            4,  // PRESET_MEDIUMHALL
            5,  // PRESET_LARGEHALL
            6   // PRESET_PLATE
        )
        val currentReverb = effects.getReverbPreset()
        val currentIdx = reverbValues.indexOf(currentReverb).coerceAtLeast(0)
        binding.reverbSpinner.adapter = android.widget.ArrayAdapter(
            requireContext(), android.R.layout.simple_spinner_dropdown_item, reverbNames
        )
        binding.reverbSpinner.setSelection(currentIdx)
        binding.reverbSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: android.widget.AdapterView<*>?, v: android.view.View?, pos: Int, id: Long) {
                effects.setReverbPreset(reverbValues[pos].toShort())
            }
            override fun onNothingSelected(p: android.widget.AdapterView<*>?) {}
        }

        return AlertDialog.Builder(requireContext())
            .setTitle(com.jdx.videoplayer.R.string.audio_effects_title)
            .setView(binding.root)
            .setPositiveButton(android.R.string.ok, null)
            .setNeutralButton(com.jdx.videoplayer.R.string.reset) { _, _ ->
                effects.setBassBoost(0)
                effects.setVirtualizer(0)
                effects.setReverbPreset(0)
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
