package com.sleeppulse.app.tracking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepScoreCalculatorTest {

    @Test
    fun `returns zero when total minutes is zero`() {
        assertEquals(0, SleepScoreCalculator.calculateScore(0, 0, 0))
    }

    @Test
    fun `ideal 8 hour balanced night scores very high`() {
        val score = SleepScoreCalculator.calculateScore(
            deepMinutes = 115,
            lightMinutes = 345,
            awakeMinutes = 20,
            goalHours = 8.0f
        )
        assertTrue("Expected high score >= 90, got $score", score >= 90)
    }

    @Test
    fun `short fragmented night scores significantly lower`() {
        val good = SleepScoreCalculator.calculateScore(115, 345, 20, 8.0f)
        val poor = SleepScoreCalculator.calculateScore(30, 170, 90, 8.0f)
        assertTrue("Expected poor ($poor) << good ($good)", poor < 55 && poor < good)
    }

    @Test
    fun `score stays clamped within 0 to 100`() {
        val over = SleepScoreCalculator.calculateScore(300, 600, 0, 8.0f)
        assertTrue(over in 0..100)
    }
}
