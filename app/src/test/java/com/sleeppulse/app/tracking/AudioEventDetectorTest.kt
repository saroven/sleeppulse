package com.sleeppulse.app.tracking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class AudioEventDetectorTest {

    private val sampleRate = 16_000
    private val frameSize = 4_000 // 250ms

    private fun sineFrame(freqHz: Double, amplitude: Double): ShortArray =
        ShortArray(frameSize) { i ->
            (sin(2.0 * PI * freqHz * i / sampleRate) * amplitude).toInt().toShort()
        }

    private fun snoreWithBreathHarmonicsFrame(): ShortArray =
        ShortArray(frameSize) { i ->
            val fundamental = sin(2.0 * PI * 150.0 * i / sampleRate) * 9_500.0
            val harmonic = sin(2.0 * PI * 250.0 * i / sampleRate) * 4_500.0
            val breath = sin(2.0 * PI * 1200.0 * i / sampleRate) * 2_800.0
            (fundamental + harmonic + breath).toInt().coerceIn(-32767, 32767).toShort()
        }

    private fun modulatedSpeechFrame(frameIdx: Int): ShortArray =
        ShortArray(frameSize) { i ->
            // Simulate syllable envelope modulation across 32ms sub-frames (loud -> pause -> loud)
            val sub = i / 512
            val env = if ((sub + frameIdx) % 3 == 0) 0.12 else 1.0
            val f1 = sin(2.0 * PI * 750.0 * i / sampleRate) * 8_000.0
            val f2 = sin(2.0 * PI * 1150.0 * i / sampleRate) * 5_500.0
            ((f1 + f2) * env).toInt().coerceIn(-32767, 32767).toShort()
        }

    private fun broadbandRustleFrame(seed: Int): ShortArray {
        val rng = Random(seed)
        return ShortArray(frameSize) {
            // High-frequency broadband rustle / friction
            val n = (rng.nextDouble() * 2.0 - 1.0) * 8_500.0
            val hf = sin(2.0 * PI * 4200.0 * it / sampleRate) * 6_500.0
            (n + hf).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun quietFrame(): ShortArray = sineFrame(100.0, 20.0)

    @Test
    fun `snore with breathy high-frequency harmonics classifies as SNORE not SLEEP_TALK`() {
        val detector = AudioEventDetector(sampleRate = sampleRate, preRollSeconds = 0.5f, cooldownMs = 5_000L)
        var t = 10_000L
        repeat(4) {
            assertNull(detector.processFrame(quietFrame(), frameSize, t, true))
            t += 250L
        }
        repeat(3) {
            assertNull(detector.processFrame(snoreWithBreathHarmonicsFrame(), frameSize, t, true))
            t += 250L
        }
        var event: RecordedAudioEvent? = null
        for (i in 0..10) {
            event = detector.processFrame(quietFrame(), frameSize, t, true)
            if (event != null) break
            t += 250L
        }
        assertNotNull("Expected snore event to be emitted", event)
        assertEquals(AudioEventType.SNORE, event!!.eventType)
        assertTrue(event.samples.size > frameSize * 5)
    }

    @Test
    fun `modulated mid-frequency vocal speech classifies as SLEEP_TALK`() {
        val detector = AudioEventDetector(sampleRate = sampleRate, preRollSeconds = 0.25f, cooldownMs = 5_000L)
        var t = 10_000L
        repeat(3) {
            detector.processFrame(quietFrame(), frameSize, t, true)
            t += 250L
        }
        repeat(4) { idx ->
            detector.processFrame(modulatedSpeechFrame(idx), frameSize, t, true)
            t += 250L
        }
        var event: RecordedAudioEvent? = null
        for (i in 0..10) {
            event = detector.processFrame(quietFrame(), frameSize, t, true)
            if (event != null) break
            t += 250L
        }
        assertNotNull("Expected sleep talk event", event)
        assertEquals(AudioEventType.SLEEP_TALK, event!!.eventType)
    }

    @Test
    fun `broadband bedsheet rustle is rejected and not saved as SLEEP_TALK`() {
        val detector = AudioEventDetector(sampleRate = sampleRate, preRollSeconds = 0.25f, cooldownMs = 5_000L)
        var t = 10_000L
        repeat(3) {
            detector.processFrame(quietFrame(), frameSize, t, true)
            t += 250L
        }
        repeat(4) { idx ->
            val res = detector.processFrame(broadbandRustleFrame(idx + 1), frameSize, t, true)
            assertNull("Rustle should not emit a clip", res)
            t += 250L
        }
        for (i in 0..10) {
            val res = detector.processFrame(quietFrame(), frameSize, t, true)
            assertNull("Rustle should be discarded, not saved as Sleep Talk", res)
            t += 250L
        }
    }

    @Test
    fun `respects recordingEnabled false and cooldown`() {
        val detector = AudioEventDetector(sampleRate = sampleRate, preRollSeconds = 0.25f, cooldownMs = 20_000L)
        var t = 10_000L
        repeat(3) {
            detector.processFrame(quietFrame(), frameSize, t, false)
            t += 250L
        }
        val snore = sineFrame(150.0, 12_000.0)
        repeat(4) {
            assertNull(detector.processFrame(snore, frameSize, t, false))
            t += 250L
        }
        repeat(10) {
            assertNull(detector.processFrame(quietFrame(), frameSize, t, false))
            t += 250L
        }
        repeat(3) {
            detector.processFrame(snore, frameSize, t, true)
            t += 250L
        }
        var first: RecordedAudioEvent? = null
        for (i in 0..10) {
            first = detector.processFrame(quietFrame(), frameSize, t, true)
            if (first != null) break
            t += 250L
        }
        assertNotNull(first)
        t += 1_000L
        repeat(3) {
            detector.processFrame(snore, frameSize, t, true)
            t += 250L
        }
        var second: RecordedAudioEvent? = null
        for (i in 0..10) {
            second = detector.processFrame(quietFrame(), frameSize, t, true)
            if (second != null) break
            t += 250L
        }
        assertNull("Expected second event inside cooldown to be suppressed", second)
    }

    @Test
    fun `ring buffer wraps around preserving newest pre-roll samples`() {
        val ring = PcmRingBuffer(4)
        ring.write(shortArrayOf(1, 2, 3), 3)
        ring.write(shortArrayOf(4, 5, 6), 3)
        assertEquals(listOf<Short>(3, 4, 5, 6), ring.snapshot().toList())
    }

    @Test
    fun `quieter nightstand snore around -40 dBFS with light breath noise still records as SNORE`() {
        val detector = AudioEventDetector(sampleRate = sampleRate, preRollSeconds = 0.25f, cooldownMs = 5_000L)
        var t = 10_000L
        repeat(4) {
            detector.processFrame(quietFrame(), frameSize, t, true)
            t += 250L
        }
        val rng = Random(42)
        val softSnore = ShortArray(frameSize) { i ->
            val f1 = sin(2.0 * PI * 145.0 * i / sampleRate) * 320.0
            val f2 = sin(2.0 * PI * 220.0 * i / sampleRate) * 180.0
            val hiss = (rng.nextDouble() * 2.0 - 1.0) * 120.0
            (f1 + f2 + hiss).toInt().coerceIn(-32767, 32767).toShort()
        }
        repeat(3) {
            detector.processFrame(softSnore, frameSize, t, true)
            t += 250L
        }
        var event: RecordedAudioEvent? = null
        for (i in 0..10) {
            event = detector.processFrame(quietFrame(), frameSize, t, true)
            if (event != null) break
            t += 250L
        }
        assertNotNull("Expected softer nightstand snore to be recorded", event)
        assertEquals(AudioEventType.SNORE, event!!.eventType)
    }
}
