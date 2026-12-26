package com.sleeppulse.app.tracking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class AudioEventDetectorTest {

    private val sampleRate = 16_000
    private val frameSize = 4_000 // 250ms

    private fun sineFrame(freqHz: Double, amplitude: Double): ShortArray =
        ShortArray(frameSize) { i ->
            (sin(2.0 * PI * freqHz * i / sampleRate) * amplitude).toInt().toShort()
        }

    private fun quietFrame(): ShortArray = sineFrame(100.0, 20.0) // ~-67 dBFS

    @Test
    fun `detects low frequency loud burst as snore with pre-roll`() {
        val detector = AudioEventDetector(sampleRate = sampleRate, preRollSeconds = 0.5f, cooldownMs = 5_000L)
        var t = 10_000L
        // Seed quiet pre-roll
        repeat(4) {
            assertNull(detector.processFrame(quietFrame(), frameSize, t, true))
            t += 250L
        }
        // Trigger loud 150 Hz snore-like frames (3 frames = 750ms)
        val snore = sineFrame(150.0, 12_000.0)
        repeat(3) {
            assertNull(detector.processFrame(snore, frameSize, t, true))
            t += 250L
        }
        // Trailing silence until clip finalizes
        var event: RecordedAudioEvent? = null
        for (i in 0..10) {
            event = detector.processFrame(quietFrame(), frameSize, t, true)
            if (event != null) break
            t += 250L
        }
        assertNotNull("Expected snore event to be emitted", event)
        assertEquals(AudioEventType.SNORE, event!!.eventType)
        // Pre-roll + active frames + silence tail should be longer than just the 3 active frames
        assertTrue(event.samples.size > frameSize * 5)
    }

    @Test
    fun `detects mid frequency loud burst as sleep talk`() {
        val detector = AudioEventDetector(sampleRate = sampleRate, preRollSeconds = 0.25f, cooldownMs = 5_000L)
        var t = 10_000L
        repeat(3) {
            detector.processFrame(quietFrame(), frameSize, t, true)
            t += 250L
        }
        val voice = sineFrame(600.0, 10_000.0)
        repeat(3) {
            detector.processFrame(voice, frameSize, t, true)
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
    fun `respects recordingEnabled false and cooldown`() {
        val detector = AudioEventDetector(sampleRate = sampleRate, preRollSeconds = 0.25f, cooldownMs = 20_000L)
        var t = 10_000L
        repeat(3) {
            detector.processFrame(quietFrame(), frameSize, t, false)
            t += 250L
        }
        // Loud event while disabled produces nothing
        val snore = sineFrame(150.0, 12_000.0)
        repeat(4) {
            assertNull(detector.processFrame(snore, frameSize, t, false))
            t += 250L
        }
        repeat(10) {
            assertNull(detector.processFrame(quietFrame(), frameSize, t, false))
            t += 250L
        }
        // Record one event when enabled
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
        // Immediate second event inside cooldown should be ignored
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
}
