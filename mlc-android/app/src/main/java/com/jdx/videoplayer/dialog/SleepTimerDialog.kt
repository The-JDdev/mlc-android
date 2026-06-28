package com.jdx.videoplayer.dialog

import android.app.Dialog
import android.os.Bundle
import android.os.CountDownTimer
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import com.jdx.videoplayer.R
import com.jdx.videoplayer.databinding.DialogSleepTimerBinding

/**
 * Sleep timer dialog. Pick one of the preset durations (5/10/15/30/60
 * minutes) or "Stop now". When the timer elapses, the supplied
 * [onFinish] callback fires (PlayerActivity will pause playback).
 */
class SleepTimerDialog(
    private val onFinish: () -> Unit
) : DialogFragment() {

    private var _binding: DialogSleepTimerBinding? = null
    private val binding get() = _binding!!

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        _binding = DialogSleepTimerBinding.inflate(layoutInflater)
        val presetIds = listOf(
            binding.option5min,  binding.option10min,
            binding.option15min, binding.option30min,
            binding.option60min
        )
        val durationsMs = longArrayOf(5, 10, 15, 30, 60).map { it * 60_000L }

        presetIds.forEachIndexed { i, btn ->
            btn.setOnClickListener {
                startTimer(durationsMs[i]); dismiss()
            }
        }
        binding.optionStopNow.setOnClickListener {
            onFinish(); dismiss()
        }
        return AlertDialog.Builder(requireContext())
            .setTitle(R.string.sleep_timer_title)
            .setView(binding.root)
            .setNegativeButton(android.R.string.cancel, null)
            .create()
    }

    override fun onDestroyView() {
        super.onDestroyView(); _binding = null
    }

    private fun startTimer(durationMs: Long) {
        // Cancel any prior timer
        currentTimer?.cancel()
        currentTimer = object : CountDownTimer(durationMs, 60_000) {
            override fun onTick(millisUntilFinished: Long) {
                // Could show remaining time in a notification; skipped for simplicity.
            }
            override fun onFinish() { onFinish() }
        }.start()
    }

    companion object {
        @Volatile private var currentTimer: CountDownTimer? = null
        fun cancel() { currentTimer?.cancel(); currentTimer = null }
    }
}
