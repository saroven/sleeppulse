package com.sleeppulse.app.tracking

import kotlin.math.max

enum class AudioEventType(val label: String) {
    SNORE("Snore"),
    SLEEP_TALK("Sleep Talk"),
    SOUND_EVENT("Sound");

    companion object {
        fun fromName(name: String): AudioEventType =
            entries.firstOrNull { it.name == name } ?: SOUND_EVENT
    }
}

data class RecordedAudioEvent(
    val timestampMillis: Long,
    val durationMillis: Long,
    val eventType: AudioEventType,
    val peakDb: Float,
    val samples: ShortArray
)

/**
 * Pure Kotlin state machine detecting snore and sleep-talk events from 250ms PCM frames.
 * Maintains an adaptive ambient noise floor, pre-roll circular buffer, cooldown, and per-session cap.
 */
class AudioEventDetector(
    private val sampleRate: Int = 16_000,
    private val preRollSeconds: Float = 1.5f,
    private val maxClipSeconds: Float = 8.0f,
    private val silenceTailMs: Long = 1_750L,
    private val cooldownMs: Long = 15_000L,
    private val maxClipsPerSession: Int = 30
) {
    private val preRollBuffer = PcmRingBuffer((sampleRate * preRollSeconds).toInt())
    private val captureBuffer = ArrayList<Short>()

    private var ambientFloorDb: Float = -55f
    private var isCapturing: Boolean = false
    private var captureStartMs: Long = 0L
    private var lastActiveMs: Long = 0L
    private var lastClipSavedMs: Long = Long.MIN_VALUE / 2
    private var peakDb: Float = -90f
    private var snoreScoreSum: Float = 0f
    private var talkScoreSum: Float = 0f
    private var activeFrameCount: Int = 0
    private var clipsSavedCount: Int = 0

    // Sensitivity: 0 = Low, 1 = Medium, 2 = High
    var sensitivity: Int = 1

    fun reset() {
        preRollBuffer.clear()
        captureBuffer.clear()
        ambientFloorDb = -55f
        isCapturing = false
        captureStartMs = 0L
        lastActiveMs = 0L
        lastClipSavedMs = Long.MIN_VALUE / 2
        peakDb = -90f
        snoreScoreSum = 0f
        talkScoreSum = 0f
        activeFrameCount = 0
        clipsSavedCount = 0
    }

    /**
     * Processes one PCM audio frame. Returns a finalized [RecordedAudioEvent] when a clip finishes.
     */
    fun processFrame(
        pcm: ShortArray,
        count: Int,
        nowMillis: Long,
        recordingEnabled: Boolean
    ): RecordedAudioEvent? {
        if (count <= 0) return null
        val rmsDb = SleepStageClassifier.computeRmsDb(pcm, count)
        val zcrHz = computeZeroCrossingHz(pcm, count, sampleRate)

        val deltaThresholdDb = when (sensitivity) {
            0 -> 17f // Low sensitivity (only loud events)
            2 -> 9f  // High sensitivity
            else -> 13f // Medium default
        }
        val minAbsoluteDb = when (sensitivity) {
            0 -> -34f
            2 -> -45f
            else -> -40f
        }

        val isLoud = rmsDb >= minAbsoluteDb && (rmsDb - ambientFloorDb) >= deltaThresholdDb

        if (!isCapturing) {
            // Update adaptive noise floor only during quiet frames
            if (!isLoud) {
                ambientFloorDb = (ambientFloorDb * 0.94f + rmsDb * 0.06f).coerceIn(-75f, -25f)
            }

            if (recordingEnabled && isLoud && clipsSavedCount < maxClipsPerSession && (nowMillis - lastClipSavedMs) >= cooldownMs) {
                // Start capturing with pre-roll so the beginning of the snore/word is preserved
                isCapturing = true
                captureStartMs = nowMillis
                lastActiveMs = nowMillis
                peakDb = rmsDb
                snoreScoreSum = 0f
                talkScoreSum = 0f
                activeFrameCount = 0
                captureBuffer.clear()
                val preRoll = preRollBuffer.snapshot()
                for (s in preRoll) captureBuffer.add(s)
                appendSamples(pcm, count)
                scoreFrame(zcrHz, rmsDb)
            } else {
                preRollBuffer.write(pcm, count)
            }
            return null
        }

        // Currently capturing a clip
        appendSamples(pcm, count)
        if (isLoud) {
            lastActiveMs = nowMillis
            peakDb = max(peakDb, rmsDb)
            scoreFrame(zcrHz, rmsDb)
        }

        val maxSamples = (sampleRate * maxClipSeconds).toInt()
        val timedOut = captureBuffer.size >= maxSamples
        val silenceEnded = (nowMillis - lastActiveMs) >= silenceTailMs

        if (timedOut || silenceEnded) {
            isCapturing = false
            val samples = captureBuffer.toShortArray()
            captureBuffer.clear()
            preRollBuffer.clear()

            // Require at least 2 active loud frames so brief single clicks/bumps aren't saved
            if (activeFrameCount < 2) {
                return null
            }

            val eventType = classifyEvent()
            val durationMs = ((samples.size.toLong() * 1_000L) / sampleRate).coerceAtLeast(250L)
            lastClipSavedMs = nowMillis
            clipsSavedCount++

            return RecordedAudioEvent(
                timestampMillis = captureStartMs,
                durationMillis = durationMs,
                eventType = eventType,
                peakDb = peakDb,
                samples = samples
            )
        }

        return null
    }

    private fun appendSamples(pcm: ShortArray, count: Int) {
        for (i in 0 until count) {
            captureBuffer.add(pcm[i])
        }
    }

    private fun scoreFrame(zcrHz: Float, rmsDb: Float) {
        activeFrameCount++
        val strength = ((rmsDb + 45f) / 25f).coerceIn(0.2f, 1.5f)
        when {
            // Snoring tends to be lower frequency rumble (40..360 Hz ZCR)
            zcrHz in 40f..360f -> snoreScoreSum += strength
            // Speech / sleep-talk spans mid-range vocal frequencies (360..1650 Hz ZCR)
            zcrHz in 360f..1650f -> talkScoreSum += strength
            else -> {
                // High-frequency noise / rustle slightly contributes to neither
            }
        }
    }

    private fun classifyEvent(): AudioEventType = when {
        snoreScoreSum >= talkScoreSum * 1.1f && snoreScoreSum >= 0.8f -> AudioEventType.SNORE
        talkScoreSum >= 0.8f -> AudioEventType.SLEEP_TALK
        else -> AudioEventType.SOUND_EVENT
    }

    companion object {
        fun computeZeroCrossingHz(pcm: ShortArray, count: Int, sampleRate: Int): Float {
            if (count <= 1) return 0f
            var zeroCrossings = 0
            for (i in 1 until count) {
                val prev = pcm[i - 1]
                val curr = pcm[i]
                if ((prev >= 0 && curr < 0) || (prev < 0 && curr >= 0)) {
                    zeroCrossings++
                }
            }
            return (zeroCrossings * sampleRate.toFloat()) / (2f * count)
        }
    }
}
