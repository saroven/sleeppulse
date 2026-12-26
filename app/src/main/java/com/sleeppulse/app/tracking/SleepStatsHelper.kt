package com.sleeppulse.app.tracking

import com.sleeppulse.app.data.local.SleepEpochEntity
import com.sleeppulse.app.data.local.SleepSessionEntity
import com.sleeppulse.app.domain.SleepStage
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class StagePercentages(
    val deepPercent: Int,
    val lightPercent: Int,
    val awakePercent: Int
)

/**
 * Pure Kotlin helpers for chart smoothing, bedtime consistency across midnight,
 * stage breakdown percentages, and human-friendly sleep quality verdicts.
 */
object SleepStatsHelper {

    fun sleepVerdict(score: Int): String = when {
        score >= 85 -> "Restorative"
        score >= 72 -> "Good"
        score >= 55 -> "Fair"
        else -> "Needs rest"
    }

    /**
     * Downsamples dense overnight epoch lists into at most [maxPoints] smoothed points
     * so hypnogram curves remain silky and legible even for 8+ hour nights.
     */
    fun smoothEpochs(
        epochs: List<SleepEpochEntity>,
        maxPoints: Int = 48
    ): List<SleepEpochEntity> {
        if (epochs.size <= maxPoints || maxPoints < 2) return epochs
        val result = ArrayList<SleepEpochEntity>(maxPoints)
        val bucketSize = epochs.size.toDouble() / maxPoints.toDouble()

        for (i in 0 until maxPoints) {
            val start = (i * bucketSize).toInt().coerceIn(0, epochs.lastIndex)
            val end = (((i + 1) * bucketSize).toInt()).coerceIn(start + 1, epochs.size)
            val slice = epochs.subList(start, end)
            val avgTs = slice.map { it.timestampMillis }.average().toLong()
            val avgMove = slice.map { it.movementIndex }.average().toFloat()
            val avgDb = slice.map { it.audioEnergyDb }.average().toFloat()
            val maxSnore = slice.maxOf { it.snoreLikelihood }
            val dominantStage = when {
                i == 0 -> epochs.first().stage
                i == maxPoints - 1 -> epochs.last().stage
                else -> {
                    val stageAvg = slice.map {
                        when (it.stage) {
                            SleepStage.DEEP -> 0.0
                            SleepStage.LIGHT -> 1.0
                            SleepStage.AWAKE -> 2.0
                        }
                    }.average()
                    when {
                        stageAvg < 0.55 -> SleepStage.DEEP
                        stageAvg < 1.45 -> SleepStage.LIGHT
                        else -> SleepStage.AWAKE
                    }
                }
            }
            result.add(
                SleepEpochEntity(
                    id = slice.first().id,
                    sessionId = slice.first().sessionId,
                    timestampMillis = avgTs,
                    movementIndex = avgMove,
                    audioEnergyDb = avgDb,
                    snoreLikelihood = maxSnore,
                    stage = dominantStage
                )
            )
        }
        return result
    }

    /**
     * Computes integer percentages for Deep / Light / Awake guaranteed to sum to 100
     * when total > 0 (returns 0/0/0 when total == 0).
     */
    fun calculateStagePercentages(deep: Int, light: Int, awake: Int): StagePercentages {
        val d = deep.coerceAtLeast(0)
        val l = light.coerceAtLeast(0)
        val a = awake.coerceAtLeast(0)
        val total = d + l + a
        if (total <= 0) return StagePercentages(0, 0, 0)

        val dExact = d * 100.0 / total
        val lExact = l * 100.0 / total
        val aExact = a * 100.0 / total

        var dp = dExact.toInt()
        var lp = lExact.toInt()
        var ap = aExact.toInt()

        var remainder = 100 - (dp + lp + ap)
        val fracs = listOf(
            0 to (dExact - dp),
            1 to (lExact - lp),
            2 to (aExact - ap)
        ).sortedByDescending { it.second }

        var idx = 0
        while (remainder > 0) {
            when (fracs[idx % 3].first) {
                0 -> dp++
                1 -> lp++
                2 -> ap++
            }
            remainder--
            idx++
        }
        return StagePercentages(dp, lp, ap)
    }

    /**
     * Computes circular standard deviation of bedtime-of-day in minutes so midnight
     * wrap-around (e.g. 23:50 vs 00:10) reports ~10 min rather than ~12 hours.
     */
    fun calculateConsistencyMinutes(sessions: List<SleepSessionEntity>): Int? {
        if (sessions.size < 2) return null
        val minsOfDay = sessions.map { session ->
            val cal = Calendar.getInstance().apply { timeInMillis = session.startTimeMillis }
            cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        }
        return calculateCircularStdMinutes(minsOfDay)
    }

    internal fun calculateCircularStdMinutes(minutesOfDay: List<Int>): Int? {
        if (minutesOfDay.size < 2) return null
        val twoPiOverDay = (2.0 * PI) / 1440.0
        var sumSin = 0.0
        var sumCos = 0.0
        for (m in minutesOfDay) {
            val angle = (m % 1440) * twoPiOverDay
            sumSin += sin(angle)
            sumCos += cos(angle)
        }
        val meanAngle = atan2(sumSin / minutesOfDay.size, sumCos / minutesOfDay.size)
        val meanMin = ((meanAngle / twoPiOverDay) + 1440.0) % 1440.0

        var sumSqDiff = 0.0
        for (m in minutesOfDay) {
            var diff = (m % 1440) - meanMin
            if (diff > 720.0) diff -= 1440.0
            if (diff < -720.0) diff += 1440.0
            sumSqDiff += diff * diff
        }
        return sqrt(sumSqDiff / minutesOfDay.size).roundToInt()
    }
}
