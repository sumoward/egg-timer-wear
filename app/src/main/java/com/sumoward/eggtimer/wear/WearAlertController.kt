package com.sumoward.eggtimer.wear

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

internal class WearAlertController(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Vibrator::class.java)
    }

    private var activePhase: Phase? = null

    fun start(phase: Phase) {
        if (activePhase == phase) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val effect = VibrationEffect.createWaveform(VibrationPatterns.timingsFor(phase), 0)
        v.vibrate(effect)
        activePhase = phase
    }

    fun stop() {
        if (activePhase == null) return
        vibrator?.cancel()
        activePhase = null
    }
}
