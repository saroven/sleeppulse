package com.sleeppulse.app.tracking

import com.sleeppulse.app.domain.SleepStage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartAlarmEvaluatorTest {

    private val evaluator = SmartAlarmEvaluator()
    private val target = 1_000_000_000L

    @Test
    fun `never wakes before smart window opens`() {
        val beforeWindow = target - 31 * 60_000L
        val decision = evaluator.shouldTriggerWake(
            nowMillis = beforeWindow,
            targetAlarmMillis = target,
            wakeWindowMinutes = 30,
            recentStages = listOf(SleepStage.AWAKE, SleepStage.AWAKE, SleepStage.AWAKE)
        )
        assertFalse(decision.shouldWake)
    }

    @Test
    fun `does not wake early during deep sleep inside window`() {
        val insideWindow = target - 15 * 60_000L
        val decision = evaluator.shouldTriggerWake(
            nowMillis = insideWindow,
            targetAlarmMillis = target,
            wakeWindowMinutes = 30,
            recentStages = listOf(SleepStage.DEEP, SleepStage.DEEP, SleepStage.DEEP)
        )
        assertFalse(decision.shouldWake)
    }

    @Test
    fun `requires 3 consecutive light epochs early in window and sets isLightAlarm`() {
        val earlyInWindow = target - 22 * 60_000L
        val twoOnly = evaluator.shouldTriggerWake(
            nowMillis = earlyInWindow,
            targetAlarmMillis = target,
            wakeWindowMinutes = 30,
            recentStages = listOf(SleepStage.DEEP, SleepStage.LIGHT, SleepStage.LIGHT)
        )
        assertFalse("2 epochs >10m early should not trigger yet", twoOnly.shouldWake)

        val threeLight = evaluator.shouldTriggerWake(
            nowMillis = earlyInWindow,
            targetAlarmMillis = target,
            wakeWindowMinutes = 30,
            recentStages = listOf(SleepStage.LIGHT, SleepStage.LIGHT, SleepStage.LIGHT)
        )
        assertTrue(threeLight.shouldWake)
        assertTrue(threeLight.isLightAlarm)
        assertTrue(threeLight.reason.contains("22m early"))
    }

    @Test
    fun `wakes on 2 consecutive light epochs in final 10 minutes as Light Alarm`() {
        val finalTen = target - 8 * 60_000L
        val decision = evaluator.shouldTriggerWake(
            nowMillis = finalTen,
            targetAlarmMillis = target,
            wakeWindowMinutes = 30,
            recentStages = listOf(SleepStage.DEEP, SleepStage.LIGHT, SleepStage.LIGHT)
        )
        assertTrue(decision.shouldWake)
        assertTrue(decision.isLightAlarm)
        assertTrue(decision.reason.contains("8m early"))
    }

    @Test
    fun `always wakes at hard deadline as full alarm even in deep sleep`() {
        val decision = evaluator.shouldTriggerWake(
            nowMillis = target,
            targetAlarmMillis = target,
            wakeWindowMinutes = 30,
            recentStages = listOf(SleepStage.DEEP, SleepStage.DEEP, SleepStage.DEEP)
        )
        assertTrue(decision.shouldWake)
        assertFalse(decision.isLightAlarm)
        assertTrue(decision.reason.contains("Scheduled"))
    }

    @Test
    fun `disabled wake window ignores light sleep until deadline`() {
        val decision = evaluator.shouldTriggerWake(
            nowMillis = target - 5 * 60_000L,
            targetAlarmMillis = target,
            wakeWindowMinutes = 0,
            recentStages = listOf(SleepStage.AWAKE, SleepStage.AWAKE, SleepStage.AWAKE)
        )
        assertFalse(decision.shouldWake)
    }
}
