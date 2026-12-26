package com.sleeppulse.app.data.export

import com.sleeppulse.app.data.local.SleepEpochEntity
import com.sleeppulse.app.data.local.SleepSessionEntity
import com.sleeppulse.app.domain.SleepStage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepDataExporterTest {

    private val sampleSession = SleepSessionEntity(
        id = 7L,
        startTimeMillis = 1_700_000_000_000L,
        endTimeMillis = 1_700_028_800_000L, // 8 hours = 480 min
        targetAlarmMillis = 1_700_029_400_000L,
        wakeWindowMinutes = 30,
        triggeredAtMillis = 1_700_028_800_000L,
        wakeReason = "Smart wake in light sleep (10m early)",
        trackingMode = "HYBRID",
        sleepScore = 87,
        deepSleepMinutes = 110,
        lightSleepMinutes = 340,
        awakeMinutes = 30,
        snoreEventsCount = 4,
        moodRating = 5,
        tags = "Exercise,Reading",
        notes = "Slept great, felt \"fresh\"\nNo caffeine"
    )

    @Test
    fun `toCsv includes header, duration, and escapes special characters`() {
        val csv = SleepDataExporter.toCsv(listOf(sampleSession))
        assertTrue(csv.startsWith("id,start_time,end_time,duration_minutes,sleep_score"))
        assertTrue(csv.contains(",480,87,110,340,30,4,HYBRID,"))
        assertTrue(csv.contains("\"Exercise,Reading\""))
        assertTrue(csv.contains("\"Slept great, felt \"\"fresh\"\"\nNo caffeine\""))
    }

    @Test
    fun `toJson includes session metadata, tags array, escaped notes, and epochs`() {
        val epochs = listOf(
            SleepEpochEntity(
                id = 1L,
                sessionId = 7L,
                timestampMillis = 1_700_000_060_000L,
                movementIndex = 0.05f,
                audioEnergyDb = -52.3f,
                snoreLikelihood = 0.1f,
                stage = SleepStage.DEEP
            )
        )
        val json = SleepDataExporter.toJson(
            sessions = listOf(sampleSession),
            epochsBySession = mapOf(7L to epochs),
            exportedAtMillis = 1_700_030_000_000L
        )
        assertTrue(json.contains("\"app\": \"SleepPulse\""))
        assertTrue(json.contains("\"sessionCount\": 1"))
        assertTrue(json.contains("\"durationMinutes\": 480"))
        assertTrue(json.contains("\"tags\": [\"Exercise\", \"Reading\"]"))
        assertTrue(json.contains("\\\"fresh\\\""))
        assertTrue(json.contains("\\nNo caffeine"))
        assertTrue(json.contains("\"stage\": \"DEEP\""))
        assertFalse(json.contains("null\n    }"))
    }
}
