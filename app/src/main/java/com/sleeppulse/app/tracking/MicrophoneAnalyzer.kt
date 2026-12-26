package com.sleeppulse.app.tracking

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Computes real-time audio energy (RMS dBFS) and snore heuristic entirely in memory.
 * Raw audio is never saved to disk.
 */
class MicrophoneAnalyzer(
    private val onSample: (db: Float, snoreLikelihood: Float) -> Unit
) {
    private var job: Job? = null
    private var audioRecord: AudioRecord? = null

    @SuppressLint("MissingPermission")
    fun start(scope: CoroutineScope): Boolean {
        if (job?.isActive == true) return true
        val sampleRate = 16_000
        val channelConfig = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, encoding)
        if (minBuf <= 0) return false

        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelConfig,
                encoding,
                maxOf(minBuf * 2, sampleRate)
            )
        } catch (_: Throwable) {
            return false
        }

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return false
        }

        audioRecord = record
        return try {
            record.startRecording()
            job = scope.launch(Dispatchers.Default) {
                val buffer = ShortArray(sampleRate / 4) // 250ms frames
                while (isActive) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        val db = SleepStageClassifier.computeRmsDb(buffer, read)
                        val snore = SleepStageClassifier.estimateSnoreLikelihood(buffer, read, sampleRate, db)
                        onSample(db, snore)
                    }
                }
            }
            true
        } catch (_: Throwable) {
            stop()
            false
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        try {
            audioRecord?.stop()
        } catch (_: Throwable) {
        }
        try {
            audioRecord?.release()
        } catch (_: Throwable) {
        }
        audioRecord = null
    }
}
