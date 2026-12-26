package com.sleeppulse.app.tracking

import com.sleeppulse.app.domain.SleepStage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartAlarmEvaluatorTest {

    private val evaluator = SmartAlarmEvaluator()
    private val target = 1_000_000_000L

    @Test
    fun `does not wake before smart window opens`() {
        val beforeWindow = target - 35 * 60_000L
        val decision = evaluator.shouldTriggerWake(
            nowMillis = beforeWindow,
            targetAlarmMillis = target,
            wakeWindowMinutes = 30,
            recentStages = listOf(SleepStage.AWAKE, SleepStage.AWAKE)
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
            recentStages = listOf(SleepStage.DEEP, SleepStage.DEEP)
        )
        assertFalse(decision.shouldWake)
    }

    @Test
    fun `wakes early on two consecutive light epochs inside window`() {
        val insideWindow = target - 12 * 60_000L
        val decision = evaluator.shouldTriggerWake(
            nowMillis = insideWindow,
            targetAlarmMillis = target,
            wakeWindowMinutes = 30,
            recentStages = listOf(SleepStage.DEEP, SleepStage.LIGHT, SleepStage.LIGHT)
        )
        assertTrue(decision.shouldWake)
        assertTrue(decision.reason.contains("light sleep"))
        assertTrue(decision.reason.contains("12m early"))
    }

    @Test
    fun `always wakes at hard deadline even in deep sleep`() {
        val decision = evaluator.shouldTriggerWake(
            nowMillis = target,
            targetAlarmMillis = target,
            wakeWindowMinutes = 30,
            recentStages = listOf(SleepStage.DEEP, SleepStage.DEEP)
        )
        assertTrue(decision.shouldWake)
        assertTrue(decision.reason.contains("Scheduled"))
    }

    @Test
    fun `disabled wake window ignores light sleep until deadline`() {
        val decision = evaluator.shouldTriggerWake(
            nowMillis = target - 5 * 60_000L,
            targetAlarmMillis = target,
            wakeWindowMinutes = 0,
            recentStages = listOf(SleepStage.AWAKE, SleepStage.AWAKE)
        )
        assertFalse(decision.shouldWake)
    }
}
