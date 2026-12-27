package com.sleeppulse.app.tracking

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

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
 * Pure Kotlin audio event detector & classifier using:
 * 1. DC-offset removal + 65 Hz 1st-order high-pass filter (removes AC/fan hum & handling thuds)
 * 2. 32ms (512-sample) sub-frame Goertzel multi-band spectral analysis:
 *    - Snore band (100, 150, 200, 260 Hz)
 *    - Vocal formant band (450, 750, 1150, 1750 Hz)
 *    - Rustle / broadband noise band (3000, 4200, 5600 Hz)
 * 3. Envelope modulation depth (syllable variation) to distinguish modulated speech from snoring
 * 4. Strict broadband rustle/click rejection so bedsheet rustles & fan gusts are ignored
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

    // Accumulated spectral & temporal features across active sub-frames
    private var snoreEnergySum: Double = 0.0
    private var voiceEnergySum: Double = 0.0
    private var noiseEnergySum: Double = 0.0
    private var validSubFrames: Int = 0
    private var voiceSubFrames: Int = 0
    private var snoreSubFrames: Int = 0
    private val subFrameRmsList = ArrayList<Float>()

    private var clipsSavedCount: Int = 0

    // 1st-order high-pass filter state (cutoff ~65 Hz @ 16kHz)
    private var hpPrevX: Double = 0.0
    private var hpPrevY: Double = 0.0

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
        resetFeatureAccumulators()
        clipsSavedCount = 0
        hpPrevX = 0.0
        hpPrevY = 0.0
    }

    private fun resetFeatureAccumulators() {
        snoreEnergySum = 0.0
        voiceEnergySum = 0.0
        noiseEnergySum = 0.0
        validSubFrames = 0
        voiceSubFrames = 0
        snoreSubFrames = 0
        subFrameRmsList.clear()
    }

    /**
     * Processes one PCM audio frame (typically 250ms = 4000 samples).
     * Returns a finalized [RecordedAudioEvent] when a valid snore/talk clip finishes,
     * or null if no event / rejected noise.
     */
    fun processFrame(
        pcm: ShortArray,
        count: Int,
        nowMillis: Long,
        recordingEnabled: Boolean
    ): RecordedAudioEvent? {
        if (count <= 0) return null

        // High-pass filter into normalized float array (-1..1) to strip DC & <65Hz hum
        val filtered = DoubleArray(count)
        val hpAlpha = 0.975 // ~65 Hz cutoff at 16 kHz
        var sumSq = 0.0
        for (i in 0 until count) {
            val x = pcm[i] / 32768.0
            val y = hpAlpha * (hpPrevY + x - hpPrevX)
            hpPrevX = x
            hpPrevY = y
            filtered[i] = y
            sumSq += y * y
        }
        val rms = sqrt(sumSq / count)
        val rmsDb = if (rms < 1e-5) -90f else (20.0 * log10(rms)).toFloat().coerceIn(-90f, 0f)

        val deltaThresholdDb = when (sensitivity) {
            0 -> 17f
            2 -> 10f
            else -> 13f
        }
        val minAbsoluteDb = when (sensitivity) {
            0 -> -34f
            2 -> -44f
            else -> -39f
        }

        val isLoud = rmsDb >= minAbsoluteDb && (rmsDb - ambientFloorDb) >= deltaThresholdDb

        if (!isCapturing) {
            if (!isLoud) {
                ambientFloorDb = (ambientFloorDb * 0.94f + rmsDb * 0.06f).coerceIn(-75f, -25f)
            }

            if (recordingEnabled && isLoud && clipsSavedCount < maxClipsPerSession && (nowMillis - lastClipSavedMs) >= cooldownMs) {
                // Pre-check: don't even open a capture if this frame is pure high-freq rustle/hiss
                val preCheck = analyzeSubFrames(filtered, count)
                if (preCheck.noiseRatio > 0.45 && preCheck.snoreEnergy < preCheck.noiseEnergy) {
                    preRollBuffer.write(pcm, count)
                    return null
                }

                isCapturing = true
                captureStartMs = nowMillis
                lastActiveMs = nowMillis
                peakDb = rmsDb
                resetFeatureAccumulators()
                captureBuffer.clear()
                val preRoll = preRollBuffer.snapshot()
                for (s in preRoll) captureBuffer.add(s)
                appendSamples(pcm, count)
                accumulateSubFrames(filtered, count)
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
            accumulateSubFrames(filtered, count)
        }

        val maxSamples = (sampleRate * maxClipSeconds).toInt()
        val timedOut = captureBuffer.size >= maxSamples
        val silenceEnded = (nowMillis - lastActiveMs) >= silenceTailMs

        if (timedOut || silenceEnded) {
            isCapturing = false
            val samples = captureBuffer.toShortArray()
            captureBuffer.clear()
            preRollBuffer.clear()

            val eventType = classifyEvent() ?: return null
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

    private data class FrameBandSummary(
        val snoreEnergy: Double,
        val voiceEnergy: Double,
        val noiseEnergy: Double
    ) {
        val total: Double get() = snoreEnergy + voiceEnergy + noiseEnergy + 1e-12
        val noiseRatio: Double get() = noiseEnergy / total
    }

    private fun analyzeSubFrames(filtered: DoubleArray, count: Int): FrameBandSummary {
        val subLen = minOf(512, count)
        if (subLen < 64) return FrameBandSummary(0.0, 0.0, 0.0)
        var sSum = 0.0
        var vSum = 0.0
        var nSum = 0.0
        var offset = 0
        while (offset + subLen <= count) {
            val sE = goertzelBandEnergy(filtered, offset, subLen, sampleRate, SNORE_FREQS)
            val vE = goertzelBandEnergy(filtered, offset, subLen, sampleRate, VOICE_FREQS)
            val nE = goertzelBandEnergy(filtered, offset, subLen, sampleRate, NOISE_FREQS)
            sSum += sE
            vSum += vE
            nSum += nE
            offset += subLen
        }
        return FrameBandSummary(sSum, vSum, nSum)
    }

    private fun accumulateSubFrames(filtered: DoubleArray, count: Int) {
        val subLen = 512 // 32ms at 16kHz
        var offset = 0
        while (offset + subLen <= count) {
            var sq = 0.0
            for (i in offset until offset + subLen) {
                val v = filtered[i]
                sq += v * v
            }
            val subRms = sqrt(sq / subLen).toFloat()
            subFrameRmsList.add(subRms)

            if (subRms >= 0.008f) {
                val sE = goertzelBandEnergy(filtered, offset, subLen, sampleRate, SNORE_FREQS)
                val vE = goertzelBandEnergy(filtered, offset, subLen, sampleRate, VOICE_FREQS)
                val nE = goertzelBandEnergy(filtered, offset, subLen, sampleRate, NOISE_FREQS)
                val total = sE + vE + nE + 1e-12
                val nRatio = nE / total

                // Only count non-rustle sub-frames toward vocal/snore classification
                if (nRatio <= 0.42) {
                    validSubFrames++
                    snoreEnergySum += sE
                    voiceEnergySum += vE
                    noiseEnergySum += nE
                    if (sE >= vE * 0.72) {
                        snoreSubFrames++
                    } else {
                        voiceSubFrames++
                    }
                } else {
                    noiseEnergySum += nE
                }
            }
            offset += subLen
        }
    }

    /**
     * Classifies the captured clip or returns null to drop unnecessary rustle/click noise.
     */
    private fun classifyEvent(): AudioEventType? {
        // Require at least ~160ms of non-noise tonal/snore energy (5 x 32ms sub-frames)
        if (validSubFrames < 5) {
            return null
        }

        val totalAll = snoreEnergySum + voiceEnergySum + noiseEnergySum + 1e-12
        val noiseRatio = noiseEnergySum / totalAll
        if (noiseRatio > 0.38) {
            // Broadband bedsheet rustle, fan gust, or sharp click — discard
            return null
        }

        val tonalTotal = snoreEnergySum + voiceEnergySum + 1e-12
        val snoreRatio = snoreEnergySum / tonalTotal
        val modulation = computeModulationDepth(subFrameRmsList)

        return when {
            // Snoring has strong low-frequency energy (75-300 Hz) even if breath harmonics exist
            snoreRatio >= 0.42 || snoreSubFrames > voiceSubFrames * 1.15 -> AudioEventType.SNORE

            // Sleep talk has dominant formant energy (450-1750 Hz) + syllable modulation
            voiceSubFrames >= 4 && snoreRatio < 0.38 && modulation >= 0.22f -> AudioEventType.SLEEP_TALK

            // Shorter or unmodulated mid-band vocalization (e.g. single word / sigh)
            voiceSubFrames >= 5 && snoreRatio < 0.34 -> AudioEventType.SLEEP_TALK

            else -> AudioEventType.SOUND_EVENT
        }
    }

    private fun computeModulationDepth(values: List<Float>): Float {
        if (values.size < 4) return 0f
        val mean = values.average()
        if (mean <= 1e-5) return 0f
        var varSum = 0.0
        for (v in values) {
            val d = v - mean
            varSum += d * d
        }
        val std = sqrt(varSum / values.size)
        return (std / mean).toFloat()
    }

    companion object {
        private val SNORE_FREQS = doubleArrayOf(100.0, 150.0, 200.0, 260.0)
        private val VOICE_FREQS = doubleArrayOf(450.0, 750.0, 1150.0, 1750.0)
        private val NOISE_FREQS = doubleArrayOf(3000.0, 4200.0, 5600.0)

        /**
         * Computes summed normalized Goertzel spectral power across [targetFreqs] on a Hann-windowed frame.
         */
        fun goertzelBandEnergy(
            samples: DoubleArray,
            offset: Int,
            length: Int,
            sampleRate: Int,
            targetFreqs: DoubleArray
        ): Double {
            if (length <= 0) return 0.0
            var totalPower = 0.0
            for (freq in targetFreqs) {
                val omega = (2.0 * PI * freq) / sampleRate
                val coeff = 2.0 * cos(omega)
                var q1 = 0.0
                var q2 = 0.0
                for (n in 0 until length) {
                    val window = 0.5 * (1.0 - cos((2.0 * PI * n) / (length - 1).coerceAtLeast(1)))
                    val q0 = coeff * q1 - q2 + samples[offset + n] * window
                    q2 = q1
                    q1 = q0
                }
                val power = (q1 * q1 + q2 * q2 - q1 * q2 * coeff) / (length * length)
                totalPower += max(0.0, power)
            }
            return totalPower
        }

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
