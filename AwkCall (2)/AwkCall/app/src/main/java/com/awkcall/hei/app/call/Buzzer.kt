package com.awkcall.hei.app.call

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.awkcall.hei.app.data.VibrationPattern

class Buzzer(context: Context) {
    private val vibrator: Vibrator = context.applicationContext.let { app ->
        if (Build.VERSION.SDK_INT >= 31) app.getSystemService(VibratorManager::class.java).defaultVibrator
        else app.getSystemService(Vibrator::class.java)
    }

    private val ringAttrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    val canAdjustStrength: Boolean get() = vibrator.hasAmplitudeControl()

    /**
     * [ringing] true tags the vibration as a ringtone so the system's own vibrate settings apply.
     * [repeat] false plays the pattern once (used for previews).
     */
    @Suppress("DEPRECATION")
    fun start(pattern: VibrationPattern, strength: Int, repeat: Boolean, ringing: Boolean) {
        if (!vibrator.hasVibrator()) return
        val repeatIndex = if (repeat) 0 else -1
        val effect = if (vibrator.hasAmplitudeControl()) {
            val amp = (strength / 100f * 255).toInt().coerceIn(1, 255)
            val amps = IntArray(pattern.timings.size) { if (it % 2 == 1) amp else 0 }
            VibrationEffect.createWaveform(pattern.timings, amps, repeatIndex)
        } else {
            VibrationEffect.createWaveform(pattern.timings, repeatIndex)
        }
        if (ringing) vibrator.vibrate(effect, ringAttrs) else vibrator.vibrate(effect)
    }

    fun cancel() = vibrator.cancel()
}
