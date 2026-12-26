package com.sleeppulse.app.tracking

import com.sleeppulse.app.domain.SleepStage

/**
 * Determines when the smart alarm should wake the user inside their wake-up window.
 */
class SmartAlarmEvaluator {
    fun shouldTriggerWake(
        nowMillis: Long,
        targetAlarmMillis: Long,
        wakeWindowMinutes: Int,
        recentStages: List<SleepStage>
    ): WakeDecision {
        if (nowMillis >= targetAlarmMillis) {
            return WakeDecision(
                shouldWake = true,
                reason = "Scheduled alarm time"
            )
        }
        if (wakeWindowMinutes <= 0) {
            return WakeDecision(shouldWake = false, reason = "")
        }

        val windowStart = targetAlarmMillis - wakeWindowMinutes * 60_000L
        if (nowMillis < windowStart) {
            return WakeDecision(shouldWake = false, reason = "")
        }

        val minutesEarly = ((targetAlarmMillis - nowMillis) / 60_000L).coerceAtLeast(0L)
        val lastTwo = recentStages.takeLast(2)

        // Require at least two consecutive non-deep epochs to avoid single-noise false triggers
        if (lastTwo.size >= 2 && lastTwo.all { it == SleepStage.LIGHT || it == SleepStage.AWAKE }) {
            val phaseLabel = if (lastTwo.last() == SleepStage.AWAKE) "awake" else "light sleep"
            val earlyText = if (minutesEarly > 0) " (${minutesEarly}m early)" else ""
            return WakeDecision(
                shouldWake = true,
                reason = "Smart wake in $phaseLabel$earlyText"
            )
        }

        // Near the end of the window (final 2 min), wake on even a single light/awake epoch
        if (minutesEarly <= 2L && lastTwo.lastOrNull() in listOf(SleepStage.LIGHT, SleepStage.AWAKE)) {
            val earlyText = if (minutesEarly > 0) " (${minutesEarly}m early)" else ""
            return WakeDecision(
                shouldWake = true,
                reason = "Smart wake in light sleep$earlyText"
            )
        }

        return WakeDecision(shouldWake = false, reason = "")
    }
}

data class WakeDecision(
    val shouldWake: Boolean,
    val reason: String
)
