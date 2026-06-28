package com.jdx.videoplayer.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import com.jdx.videoplayer.databinding.WidgetBatteryClockBinding
import java.util.Calendar

/**
 * Tiny status overlay shown during fullscreen playback — battery
 * percentage and current time. Mirrors the decompiled
 * `BatteryClockActionView` widget.
 *
 * Updates every 30s; also listens for ACTION_BATTERY_CHANGED to refresh
 * battery percentage immediately when the system reports it.
 */
class BatteryClockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private val binding: WidgetBatteryClockBinding =
        WidgetBatteryClockBinding.inflate(LayoutInflater.from(context), this, true)

    private val handler = Handler(Looper.getMainLooper())
    private val tickRunnable = object : Runnable {
        override fun run() { refreshClock(); handler.postDelayed(this, 30_000) }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            if (i?.action == Intent.ACTION_BATTERY_CHANGED) refreshBattery(i)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        handler.post(tickRunnable)
        context.registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        // Initial battery read
        val intent = context.registerReceiver(null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        intent?.let { refreshBattery(it) }
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(tickRunnable)
        runCatching { context.unregisterReceiver(batteryReceiver) }
        super.onDetachedFromWindow()
    }

    private fun refreshClock() {
        val now = Calendar.getInstance()
        binding.clockText.text = DateFormat.getTimeFormat(context).format(now.time)
    }

    private fun refreshBattery(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percent = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        binding.batteryText.text = if (percent >= 0) "$percent%" else ""
    }
}
