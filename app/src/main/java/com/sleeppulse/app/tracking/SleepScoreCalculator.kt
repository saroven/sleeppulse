package com.sleeppulse.app.tracking

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Computes a 0..100 sleep quality score from duration, sleep efficiency (continuity),
 * and deep sleep balance.
 */
object SleepScoreCalculator {
    fun calculateScore(
        deepMinutes: Int,
        lightMinutes: Int,
        awakeMinutes: Int,
        goalHours: Float = 8.0f
    ): Int {
        val totalMinutes = deepMinutes + lightMinutes + awakeMinutes
        if (totalMinutes <= 0) return 0

        val asleepMinutes = (deepMinutes + lightMinutes).coerceAtLeast(0)
        val goalMinutes = (goalHours * 60f).coerceAtLeast(240f)

        // 1. Duration score (up to 45 points)
        val durationRatio = (asleepMinutes / goalMinutes).coerceIn(0f, 1.15f)
        val durationPoints = when {
            durationRatio <= 1.0f -> durationRatio * 45f
            else -> (45f - (durationRatio - 1.0f) * 20f).coerceAtLeast(38f)
        }

        // 2. Sleep efficiency / low awake ratio (up to 30 points)
        val efficiency = asleepMinutes.toFloat() / totalMinutes.toFloat()
        val efficiencyPoints = ((efficiency - 0.55f) / 0.40f).coerceIn(0f, 1f) * 30f

        // 3. Deep sleep balance (ideal ~20-35% of asleep time, up to 25 points)
        val deepRatio = if (asleepMinutes > 0) deepMinutes.toFloat() / asleepMinutes.toFloat() else 0f
        val idealCenter = 0.25f
        val deepDeviation = abs(deepRatio - idealCenter)
        val deepPoints = (1f - (deepDeviation / 0.25f)).coerceIn(0f, 1f) * 25f

        return (durationPoints + efficiencyPoints + deepPoints).roundToInt().coerceIn(0, 100)
    }
}
