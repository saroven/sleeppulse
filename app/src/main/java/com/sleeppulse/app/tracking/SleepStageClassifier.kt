package com.sleeppulse.app.tracking

import com.sleeppulse.app.domain.SleepStage
import com.sleeppulse.app.domain.TrackingMode
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

data class SignalSample(
    val movementIndex: Float,      // normalized 0..1
    val audioEnergyDb: Float,      // dBFS (-90..0)
    val snoreLikelihood: Float     // 0..1 heuristic score
)

/**
 * Pure Kotlin sleep stage classifier using adaptive noise floor calibration
 * and temporal smoothing across recent 1-minute epochs.
 */
class SleepStageClassifier(
    private val smoothingWindow: Int = 3
) {
    private val calibrationMovements = mutableListOf<Float>()
    private val calibrationAudioDb = mutableListOf<Float>()
    private val rawStageHistory = ArrayDeque<SleepStage>()

    private var motionBaseline: Float = 0.04f
    private var audioBaselineDb: Float = -50f
    private var isCalibrated: Boolean = false

    fun reset() {
        calibrationMovements.clear()
        calibrationAudioDb.clear()
        rawStageHistory.clear()
        motionBaseline = 0.04f
        audioBaselineDb = -50f
        isCalibrated = false
    }

    fun classifyEpoch(
        sample: SignalSample,
        mode: TrackingMode
    ): SleepStage {
        if (!isCalibrated) {
            calibrationMovements.add(sample.movementIndex)
            calibrationAudioDb.add(sample.audioEnergyDb)
            if (calibrationMovements.size >= 3) {
                motionBaseline = calibrationMovements.sorted()[1].coerceIn(0.02f, 0.25f)
                audioBaselineDb = calibrationAudioDb.sorted()[1].coerceIn(-75f, -30f)
                isCalibrated = true
            }
        } else {
            // Very slow adaptive drift for fans/AC turning on or off
            if (sample.audioEnergyDb < audioBaselineDb + 8f) {
                audioBaselineDb = audioBaselineDb * 0.96f + sample.audioEnergyDb * 0.04f
            }
            if (sample.movementIndex < motionBaseline + 0.12f) {
                motionBaseline = motionBaseline * 0.96f + sample.movementIndex * 0.04f
            }
        }

        val motionDelta = (sample.movementIndex - motionBaseline).coerceAtLeast(0f)
        val audioDelta = (sample.audioEnergyDb - audioBaselineDb).coerceAtLeast(0f)

        val motionStage = when {
            motionDelta >= 0.32f || sample.movementIndex >= 0.55f -> SleepStage.AWAKE
            motionDelta >= 0.08f || sample.movementIndex >= 0.16f -> SleepStage.LIGHT
            else -> SleepStage.DEEP
        }

        val audioStage = when {
            audioDelta >= 18f || sample.audioEnergyDb >= -20f -> SleepStage.AWAKE
            audioDelta >= 7f || sample.snoreLikelihood >= 0.65f -> SleepStage.LIGHT
            else -> SleepStage.DEEP
        }

        val rawStage = when (mode) {
            TrackingMode.ACCELEROMETER -> motionStage
            TrackingMode.MICROPHONE -> audioStage
            TrackingMode.HYBRID -> {
                val combined = stageWeight(motionStage) * 0.65f + stageWeight(audioStage) * 0.35f
                when {
                    motionStage == SleepStage.AWAKE || audioStage == SleepStage.AWAKE && motionStage == SleepStage.LIGHT -> SleepStage.AWAKE
                    combined >= 1.55f -> SleepStage.AWAKE
                    combined >= 0.55f -> SleepStage.LIGHT
                    else -> SleepStage.DEEP
                }
            }
        }

        rawStageHistory.addLast(rawStage)
        while (rawStageHistory.size > smoothingWindow) {
            rawStageHistory.removeFirst()
        }

        return smoothStages(rawStageHistory.toList())
    }

    private fun stageWeight(stage: SleepStage): Float = when (stage) {
        SleepStage.DEEP -> 0f
        SleepStage.LIGHT -> 1f
        SleepStage.AWAKE -> 2f
    }

    private fun smoothStages(window: List<SleepStage>): SleepStage {
        if (window.size < 3) return window.lastOrNull() ?: SleepStage.LIGHT
        val counts = window.groupingBy { it }.eachCount()
        val maxEntry = counts.maxByOrNull { it.value }
        return if (maxEntry != null && maxEntry.value >= 2) {
            maxEntry.key
        } else {
            window.last()
        }
    }

    companion object {
        /** Computes RMS amplitude in dBFS (-90..0) from signed 16-bit PCM samples. */
        fun computeRmsDb(pcm: ShortArray, count: Int): Float {
            if (count <= 0) return -90f
            var sumSq = 0.0
            for (i in 0 until count) {
                val norm = pcm[i] / 32768.0
                sumSq += norm * norm
            }
            val rms = sqrt(sumSq / count)
            if (rms < 1e-5) return -90f
            return (20.0 * log10(rms)).toFloat().coerceIn(-90f, 0f)
        }

        /**
         * Simple zero-crossing based snore heuristic: snoring tends to be relatively loud
         * low-frequency rhythmic sound (low zero-crossing rate compared to speech/claps).
         */
        fun estimateSnoreLikelihood(pcm: ShortArray, count: Int, sampleRate: Int, rmsDb: Float): Float {
            if (count <= 1 || rmsDb < -44f) return 0f
            var zeroCrossings = 0
            for (i in 1 until count) {
                val prev = pcm[i - 1]
                val curr = pcm[i]
                if ((prev >= 0 && curr < 0) || (prev < 0 && curr >= 0)) {
                    zeroCrossings++
                }
            }
            val zcrHz = (zeroCrossings * sampleRate.toFloat()) / (2f * count)
            // Typical snoring fundamental energy sits roughly below ~350-450 Hz zero crossing rate
            val lowFreqFactor = when {
                zcrHz in 40f..350f -> 1.0f
                zcrHz in 350f..650f -> 0.5f
                else -> 0.1f
            }
            val energyFactor = ((rmsDb + 44f) / 22f).coerceIn(0f, 1f)
            return (lowFreqFactor * energyFactor).coerceIn(0f, 1f)
        }

        /** Normalizes linear acceleration delta (m/s^2) into a 0..1 movement index. */
        fun normalizeMotionDelta(x: Float, y: Float, z: Float, gravity: Float = 9.80665f): Float {
            val mag = sqrt(x * x + y * y + z * z)
            val delta = abs(mag - gravity)
            return (delta / 2.5f).coerceIn(0f, 1f)
        }
    }
}
