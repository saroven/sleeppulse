package com.sleeppulse.app.tracking

import com.sleeppulse.app.domain.SleepStage

/**
 * Determines when the smart alarm should wake the user inside their customizable
 * wake-up window (default 30 min before targetAlarmMillis) and whether it should
 * start gently as a gradual Light Alarm.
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
                isLightAlarm = false,
                reason = "Scheduled alarm time"
            )
        }

        val clampedWindow = wakeWindowMinutes.coerceIn(0, 60)
        if (clampedWindow <= 0) {
            return WakeDecision(shouldWake = false, isLightAlarm = false, reason = "")
        }

        val windowStart = targetAlarmMillis - clampedWindow * 60_000L
        if (nowMillis < windowStart) {
            return WakeDecision(shouldWake = false, isLightAlarm = false, reason = "")
        }

        val minutesEarly = ((targetAlarmMillis - nowMillis) / 60_000L).coerceAtLeast(0L)
        val lastThree = recentStages.takeLast(3)
        val lastTwo = recentStages.takeLast(2)

        // Earlier in the window (>10m before target), require 3 consecutive non-deep epochs
        // so brief micro-movements don't wake the user prematurely.
        if (minutesEarly > 10L) {
            if (lastThree.size >= 3 && lastThree.all { it == SleepStage.LIGHT || it == SleepStage.AWAKE }) {
                val phaseLabel = if (lastThree.last() == SleepStage.AWAKE) "awake" else "light sleep"
                return WakeDecision(
                    shouldWake = true,
                    isLightAlarm = true,
                    reason = "Light alarm in $phaseLabel (${minutesEarly}m early)"
                )
            }
            return WakeDecision(shouldWake = false, isLightAlarm = false, reason = "")
        }

        // In the final 10 minutes, 2 consecutive LIGHT/AWAKE epochs trigger Light Alarm
        if (lastTwo.size >= 2 && lastTwo.all { it == SleepStage.LIGHT || it == SleepStage.AWAKE }) {
            val phaseLabel = if (lastTwo.last() == SleepStage.AWAKE) "awake" else "light sleep"
            val earlyText = if (minutesEarly > 0) " (${minutesEarly}m early)" else ""
            return WakeDecision(
                shouldWake = true,
                isLightAlarm = true,
                reason = "Light alarm in $phaseLabel$earlyText"
            )
        }

        // Final 2 minutes fallback on any single non-deep epoch
        if (minutesEarly <= 2L && lastTwo.lastOrNull() in listOf(SleepStage.LIGHT, SleepStage.AWAKE)) {
            val earlyText = if (minutesEarly > 0) " (${minutesEarly}m early)" else ""
            return WakeDecision(
                shouldWake = true,
                isLightAlarm = true,
                reason = "Light alarm in light sleep$earlyText"
            )
        }

        return WakeDecision(shouldWake = false, isLightAlarm = false, reason = "")
    }
}

data class WakeDecision(
    val shouldWake: Boolean,
    val isLightAlarm: Boolean,
    val reason: String
)
