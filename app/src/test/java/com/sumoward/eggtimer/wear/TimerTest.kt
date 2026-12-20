package com.sumoward.eggtimer.wear

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerTest {
    private val now = 1_000_000L

    @Test
    fun cookingPresetsMatchSharedSpecification() {
        assertEquals(360, Preset.SOFT.seconds)
        assertEquals(480, Preset.MEDIUM.seconds)
        assertEquals(660, Preset.HARD.seconds)
        assertEquals(120, Timer.ICE_BATH_SECONDS)

        assertEquals(360_000L, Timer.cook(Preset.SOFT, now).millisLeft(now))
        assertEquals(480_000L, Timer.cook(Preset.MEDIUM, now).millisLeft(now))
        assertEquals(660_000L, Timer.cook(Preset.HARD, now).millisLeft(now))
    }

    @Test
    fun countdownUsesAbsoluteDeadlineAndFinishesAtOrAfterIt() {
        val cooking = Timer.cook(Preset.SOFT, now)
        val end = now + 360_000L

        assertEquals(1L, cooking.millisLeft(end - 1))
        assertEquals(cooking, cooking.finishIfDue(end - 1))

        val finished = cooking.finishIfDue(end)
        assertEquals(finished, cooking.finishIfDue(end + 5_000L))
        assertEquals(0L, finished.millisLeft(end))
        assertNull(finished.endAtElapsedMillis)
        assertTrue(finished.alerting)
        assertTrue(finished.isComplete)
        assertFalse(finished.isActive)
    }

    @Test
    fun iceBathNeverAutoStartsAndRequiresExplicitUserActionAfterCooking() {
        val cooking = Timer.cook(Preset.MEDIUM, now)
        assertEquals(cooking, cooking.startIceBath(now + 10_000L))

        val cookDone = cooking.finishIfDue(now + 480_000L)
        assertEquals(Phase.COOK, cookDone.phase)
        assertTrue(cookDone.alerting)

        val iceStart = now + 520_000L
        val iceBath = cookDone.startIceBath(iceStart)
        assertEquals(Phase.ICE_BATH, iceBath.phase)
        assertEquals(120, iceBath.totalSeconds)
        assertEquals(120_000L, iceBath.millisLeft(iceStart))
        assertFalse(iceBath.alerting)
        assertTrue(iceBath.isActive)

        // Starting ice bath again while running or after ice bath finishes is a no-op
        assertEquals(iceBath, iceBath.startIceBath(iceStart + 10_000L))
        val iceDone = iceBath.finishIfDue(iceStart + 120_000L)
        assertTrue(iceDone.alerting)
        assertEquals(iceDone, iceDone.startIceBath(iceStart + 120_000L))
    }

    @Test
    fun pauseAndResumePreserveRemainingMillisWithoutDrift() {
        val cooking = Timer.cook(Preset.SOFT, now, seconds = 10)
        val cooling = cooking.finishIfDue(now + 10_000L).startIceBath(now + 10_000L, seconds = 10)
        val muchLater = now + 500_000L

        for (running in listOf(cooking, cooling)) {
            val start = running.endAtElapsedMillis!! - 10_000L
            val paused = running.pause(start + 2_750L)
            assertTrue(paused.isActive)
            assertTrue(paused.isPaused)
            assertNull(paused.endAtElapsedMillis)
            assertEquals(7_250L, paused.millisLeft(muchLater))
            assertEquals(paused, paused.pause(muchLater))
            assertEquals(paused, paused.finishIfDue(muchLater))
            assertEquals(paused, paused.dismissCompletion())
            assertEquals(paused, paused.startIceBath(muchLater))

            val resumed = paused.resume(muchLater)
            assertFalse(resumed.isPaused)
            assertEquals(running.phase, resumed.phase)
            assertEquals(running.totalSeconds, resumed.totalSeconds)
            assertEquals(muchLater + 7_250L, resumed.endAtElapsedMillis)
            assertFalse(resumed.finishIfDue(muchLater + 7_249L).alerting)
            assertTrue(resumed.finishIfDue(muchLater + 7_250L).alerting)
        }
    }

    @Test
    fun stopAlertAndDismissCompletionFollowExpectedLifecycle() {
        val finished = Timer.cook(Preset.HARD, now).finishIfDue(now + 660_000L)
        assertEquals(finished, finished.dismissCompletion())

        val acknowledged = finished.stopAlert()
        assertFalse(acknowledged.alerting)
        assertNull(acknowledged.endAtElapsedMillis)
        assertEquals(Phase.COOK, acknowledged.phase)
        assertEquals(acknowledged, acknowledged.finishIfDue(now + 900_000L))
        assertNull(acknowledged.dismissCompletion())
    }

    @Test
    fun sameBootRestoreIgnoresWallClockChanges() {
        assertEquals(5_000L, restoreElapsedDeadline(5_000L, 15_000L, true, 2_000L, 900_000L, 360))
        assertEquals(5_000L, restoreElapsedDeadline(5_000L, 15_000L, true, 2_000L, 100L, 360))
    }

    @Test
    fun rebootRestoreClampsRemainingTimeAndCompletesOverdueTimer() {
        assertEquals(4_000L, restoreElapsedDeadline(5_000L, 15_000L, false, 2_000L, 13_000L, 360))
        val overdue = restoreElapsedDeadline(5_000L, 15_000L, false, 2_000L, 16_000L, 360)
        assertTrue(Timer(Preset.SOFT, Phase.COOK, overdue).finishIfDue(2_000L).alerting)
        // Wall clock jumped far backwards: clamp to totalSeconds
        assertEquals(2_000L + 360_000L, restoreElapsedDeadline(5_000L, 999_000L, false, 2_000L, 10_000L, 360))
    }

    @Test
    fun countdownFormattingRoundsUpPartialSeconds() {
        assertEquals("06:00", formatCountdown(360_000L))
        assertEquals("05:59", formatCountdown(359_000L))
        assertEquals("05:59", formatCountdown(358_001L))
        assertEquals("00:01", formatCountdown(1L))
        assertEquals("00:00", formatCountdown(0L))
        assertEquals("00:00", formatCountdown(-500L))
    }

    @Test
    fun progressBoundsBetweenZeroAndOne() {
        val cooking = Timer.cook(Preset.SOFT, now)
        assertEquals(1f, cooking.progress(now), 0.0001f)
        assertEquals(0.5f, cooking.progress(now + 180_000L), 0.0001f)
        assertEquals(0f, cooking.progress(now + 360_000L), 0.0001f)
        assertEquals(0f, cooking.progress(now + 999_000L), 0.0001f)
    }

    @Test
    fun vibrationPatternsAreNonEmptyAndPhaseSpecific() {
        val cookPattern = VibrationPatterns.timingsFor(Phase.COOK)
        val icePattern = VibrationPatterns.timingsFor(Phase.ICE_BATH)
        assertTrue(cookPattern.size >= 3)
        assertTrue(icePattern.size >= 3)
        assertEquals(0L, cookPattern[0])
        assertEquals(0L, icePattern[0])
    }
}
