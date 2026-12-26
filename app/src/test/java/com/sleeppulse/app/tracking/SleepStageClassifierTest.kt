package com.sleeppulse.app.tracking

import com.sleeppulse.app.domain.SleepStage
import com.sleeppulse.app.domain.TrackingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class SleepStageClassifierTest {

    @Test
    fun `quiet and still samples classify as deep sleep after calibration`() {
        val classifier = SleepStageClassifier()
        // Calibrate baseline with 3 quiet still samples
        repeat(3) {
            classifier.classifyEpoch(SignalSample(0.03f, -55f, 0.0f), TrackingMode.HYBRID)
        }
        val stage = classifier.classifyEpoch(SignalSample(0.03f, -54f, 0.05f), TrackingMode.HYBRID)
        assertEquals(SleepStage.DEEP, stage)
    }

    @Test
    fun `high movement classifies as awake after smoothing`() {
        val classifier = SleepStageClassifier()
        repeat(3) {
            classifier.classifyEpoch(SignalSample(0.03f, -55f, 0.0f), TrackingMode.ACCELEROMETER)
        }
        classifier.classifyEpoch(SignalSample(0.75f, -55f, 0.0f), TrackingMode.ACCELEROMETER)
        val stage = classifier.classifyEpoch(SignalSample(0.80f, -55f, 0.0f), TrackingMode.ACCELEROMETER)
        assertEquals(SleepStage.AWAKE, stage)
    }

    @Test
    fun `isolated single spike is smoothed out during deep sleep`() {
        val classifier = SleepStageClassifier()
        repeat(4) {
            classifier.classifyEpoch(SignalSample(0.03f, -55f, 0.0f), TrackingMode.HYBRID)
        }
        // Single loud spike surrounded by calm epochs should stay DEEP
        val duringSpike = classifier.classifyEpoch(SignalSample(0.65f, -15f, 0.0f), TrackingMode.HYBRID)
        assertEquals(SleepStage.DEEP, duringSpike)
    }

    @Test
    fun `microphone mode detects loud sound as awake`() {
        val classifier = SleepStageClassifier()
        repeat(3) {
            classifier.classifyEpoch(SignalSample(0.0f, -58f, 0.0f), TrackingMode.MICROPHONE)
        }
        classifier.classifyEpoch(SignalSample(0.0f, -18f, 0.1f), TrackingMode.MICROPHONE)
        val stage = classifier.classifyEpoch(SignalSample(0.0f, -16f, 0.1f), TrackingMode.MICROPHONE)
        assertEquals(SleepStage.AWAKE, stage)
    }

    @Test
    fun `computeRmsDb handles silence and full-scale sine wave`() {
        val silence = ShortArray(400) { 0 }
        assertEquals(-90f, SleepStageClassifier.computeRmsDb(silence, silence.size), 0.1f)

        val sine = ShortArray(400) { i ->
            (sin(2.0 * PI * 200.0 * i / 16000.0) * 16000.0).toInt().toShort()
        }
        val db = SleepStageClassifier.computeRmsDb(sine, sine.size)
        // Expected around -9 dBFS for half-amplitude sine wave
        assertTrue("Expected db between -12 and -6, got $db", db in -12f..-6f)
    }

    @Test
    fun `normalizeMotionDelta returns near zero at rest`() {
        val atRest = SleepStageClassifier.normalizeMotionDelta(0f, 9.80665f, 0f)
        assertTrue(atRest < 0.02f)

        val moving = SleepStageClassifier.normalizeMotionDelta(0f, 12.5f, 0f)
        assertTrue(moving > 0.9f)
    }
}
