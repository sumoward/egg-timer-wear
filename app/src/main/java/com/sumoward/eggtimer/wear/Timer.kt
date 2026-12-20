package com.sumoward.eggtimer.wear

import java.util.Locale

enum class Preset(val seconds: Int, val label: String, val description: String) {
    SOFT(360, "Soft", "Runny & golden"),
    MEDIUM(480, "Medium", "Jammy centre"),
    HARD(660, "Hard", "Firm all the way"),
}

enum class Phase { COOK, ICE_BATH }

data class Timer(
    val preset: Preset,
    val phase: Phase,
    val endAtElapsedMillis: Long?,
    val alerting: Boolean = false,
    val totalSeconds: Int = if (phase == Phase.ICE_BATH) ICE_BATH_SECONDS else preset.seconds,
    val pausedMillis: Long? = null,
) {
    val isActive: Boolean
        get() = endAtElapsedMillis != null || pausedMillis != null

    val isPaused: Boolean
        get() = pausedMillis != null

    val isComplete: Boolean
        get() = !isActive

    fun millisLeft(now: Long): Long =
        pausedMillis ?: endAtElapsedMillis?.minus(now)?.coerceAtLeast(0L) ?: 0L

    fun displaySeconds(now: Long): Int =
        ((millisLeft(now) + 999L) / 1000L).toInt().coerceAtLeast(0)

    fun progress(now: Long): Float {
        if (totalSeconds <= 0) return 0f
        return (millisLeft(now).toFloat() / (totalSeconds * 1000f)).coerceIn(0f, 1f)
    }

    fun finishIfDue(now: Long): Timer =
        if (endAtElapsedMillis != null && millisLeft(now) == 0L) {
            copy(endAtElapsedMillis = null, alerting = true)
        } else {
            this
        }

    fun stopAlert(): Timer = copy(alerting = false)

    fun pause(now: Long): Timer {
        val current = finishIfDue(now)
        if (current.endAtElapsedMillis == null) return current
        return current.copy(endAtElapsedMillis = null, pausedMillis = current.millisLeft(now))
    }

    fun resume(now: Long): Timer =
        pausedMillis?.let { copy(endAtElapsedMillis = now + it, pausedMillis = null) } ?: this

    fun dismissCompletion(): Timer? =
        if (!isActive && !alerting) null else this

    fun startIceBath(now: Long, seconds: Int = ICE_BATH_SECONDS): Timer =
        if (phase == Phase.COOK && !isActive) {
            Timer(
                preset = preset,
                phase = Phase.ICE_BATH,
                endAtElapsedMillis = now + seconds * 1000L,
                alerting = false,
                totalSeconds = seconds,
            )
        } else {
            this
        }

    companion object {
        const val ICE_BATH_SECONDS = 120

        fun cook(preset: Preset, now: Long, seconds: Int = preset.seconds): Timer =
            Timer(
                preset = preset,
                phase = Phase.COOK,
                endAtElapsedMillis = now + seconds * 1000L,
                totalSeconds = seconds,
            )
    }
}

fun formatCountdown(millisLeft: Long): String {
    val totalSeconds = ((millisLeft.coerceAtLeast(0L) + 999L) / 1000L).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

internal fun restoreElapsedDeadline(
    savedElapsedMillis: Long?,
    savedWallMillis: Long?,
    sameBoot: Boolean,
    elapsedNow: Long,
    wallNow: Long,
    totalSeconds: Int,
): Long? {
    if (sameBoot && savedElapsedMillis != null) return savedElapsedMillis
    return savedWallMillis?.let { elapsedNow + (it - wallNow).coerceIn(0L, totalSeconds * 1000L) }
}

internal object VibrationPatterns {
    // [delay, vibrate, pause, vibrate, pause, vibrate, rest]
    val COOK_DONE_TIMINGS = longArrayOf(0L, 280L, 140L, 280L, 140L, 420L, 900L)
    val ICE_BATH_DONE_TIMINGS = longArrayOf(0L, 200L, 120L, 200L, 120L, 200L, 900L)

    fun timingsFor(phase: Phase): LongArray =
        if (phase == Phase.ICE_BATH) ICE_BATH_DONE_TIMINGS else COOK_DONE_TIMINGS
}
