package com.sleeppulse.app.tracking

import com.sleeppulse.app.data.local.SleepEpochEntity
import com.sleeppulse.app.domain.SleepStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepStatsHelperTest {

    @Test
    fun `sleepVerdict maps scores to clear labels`() {
        assertEquals("Restorative", SleepStatsHelper.sleepVerdict(90))
        assertEquals("Good", SleepStatsHelper.sleepVerdict(78))
        assertEquals("Fair", SleepStatsHelper.sleepVerdict(62))
        assertEquals("Needs rest", SleepStatsHelper.sleepVerdict(40))
    }

    @Test
    fun `calculateStagePercentages sums cleanly to 100`() {
        val pct = SleepStatsHelper.calculateStagePercentages(100, 300, 50)
        assertEquals(100, pct.deepPercent + pct.lightPercent + pct.awakePercent)

        val odd = SleepStatsHelper.calculateStagePercentages(1, 1, 1)
        assertEquals(100, odd.deepPercent + odd.lightPercent + odd.awakePercent)

        val zero = SleepStatsHelper.calculateStagePercentages(0, 0, 0)
        assertEquals(0, zero.deepPercent + zero.lightPercent + zero.awakePercent)
    }

    @Test
    fun `circular consistency handles midnight wraparound correctly`() {
        // 23:50 (1430) and 00:10 (10) are only 20 min apart -> std dev = 10 min
        val std = SleepStatsHelper.calculateCircularStdMinutes(listOf(1430, 10))
        assertEquals(10, std)

        // Identical bedtimes -> 0 min
        assertEquals(0, SleepStatsHelper.calculateCircularStdMinutes(listOf(1380, 1380, 1380)))

        // Single night -> null
        assertNull(SleepStatsHelper.calculateCircularStdMinutes(listOf(1380)))
    }

    @Test
    fun `smoothEpochs downsamples long nights and preserves endpoints`() {
        val epochs = (0 until 200).map { i ->
            SleepEpochEntity(
                id = i.toLong(),
                sessionId = 1L,
                timestampMillis = 1_000_000L + i * 60_000L,
                movementIndex = 0.1f,
                audioEnergyDb = -50f,
                snoreLikelihood = 0.0f,
                stage = if (i == 0) SleepStage.AWAKE else if (i == 199) SleepStage.LIGHT else SleepStage.DEEP
            )
        }
        val smoothed = SleepStatsHelper.smoothEpochs(epochs, maxPoints = 40)
        assertEquals(40, smoothed.size)
        assertEquals(SleepStage.AWAKE, smoothed.first().stage)
        assertEquals(SleepStage.LIGHT, smoothed.last().stage)
        assertTrue(smoothed.last().timestampMillis > smoothed.first().timestampMillis)
    }
}
