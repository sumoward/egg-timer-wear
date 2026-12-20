package com.sumoward.eggtimer.wear

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class TimerStore private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("wear_egg_timer", Context.MODE_PRIVATE)
    private val bootCount = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)

    private val current = MutableStateFlow(
        prefs.getString("preset", null)?.let { presetName ->
            val doneness = runCatching { Preset.valueOf(presetName) }.getOrNull() ?: return@let null
            val phase = runCatching {
                Phase.valueOf(prefs.getString("phase", Phase.COOK.name) ?: Phase.COOK.name)
            }.getOrDefault(Phase.COOK)
            val totalSeconds = prefs.getInt(
                "totalSeconds",
                if (phase == Phase.ICE_BATH) Timer.ICE_BATH_SECONDS else doneness.seconds,
            )
            Timer(
                preset = doneness,
                phase = phase,
                endAtElapsedMillis = restoreElapsedDeadline(
                    savedElapsedMillis = prefs.getLong("elapsedEnd", -1L).takeIf { it >= 0L },
                    savedWallMillis = prefs.getLong("end", 0L).takeIf { it != 0L },
                    sameBoot = bootCount >= 0 && bootCount == prefs.getInt("bootCount", -1),
                    elapsedNow = SystemClock.elapsedRealtime(),
                    wallNow = System.currentTimeMillis(),
                    totalSeconds = totalSeconds,
                ),
                alerting = prefs.getBoolean("alerting", false),
                totalSeconds = totalSeconds,
                pausedMillis = prefs.getLong("pausedMillis", -1L).takeIf { it > 0L },
            )
        },
    )

    val timer = current.asStateFlow()

    fun save(timer: Timer?) {
        val editor = prefs.edit()
        if (timer == null) {
            editor.clear()
        } else {
            editor.putString("preset", timer.preset.name)
                .putString("phase", timer.phase.name)
                .putLong("elapsedEnd", timer.endAtElapsedMillis ?: -1L)
                .putLong("pausedMillis", timer.pausedMillis ?: -1L)
                .putLong(
                    "end",
                    timer.endAtElapsedMillis?.let {
                        System.currentTimeMillis() + it - SystemClock.elapsedRealtime()
                    } ?: 0L,
                )
                .putInt("bootCount", bootCount)
                .putBoolean("alerting", timer.alerting)
                .putInt("totalSeconds", timer.totalSeconds)
        }
        editor.apply()
        current.value = timer
    }

    companion object {
        @Volatile
        private var instance: TimerStore? = null

        fun get(context: Context): TimerStore =
            instance ?: synchronized(this) {
                instance ?: TimerStore(context.applicationContext).also { instance = it }
            }
    }
}
