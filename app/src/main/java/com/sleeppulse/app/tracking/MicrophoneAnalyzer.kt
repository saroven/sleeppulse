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
 * Computes real-time audio energy (RMS dBFS), snore heuristic, and optional short
 * snore/sleep-talk clips in memory. Raw audio is only written to a short local WAV clip
 * when an audio event is detected and recording is enabled.
 */
class MicrophoneAnalyzer(
    private val onSample: (db: Float, snoreLikelihood: Float) -> Unit,
    private val eventDetector: AudioEventDetector? = null,
    private val shouldRecordClips: () -> Boolean = { false },
    private val onClipRecorded: (RecordedAudioEvent) -> Unit = {}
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

        val sources = listOf(
            MediaRecorder.AudioSource.UNPROCESSED,
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC
        )

        var record: AudioRecord? = null
        for (src in sources) {
            val candidate = try {
                AudioRecord(
                    src,
                    sampleRate,
                    channelConfig,
                    encoding,
                    maxOf(minBuf * 2, sampleRate)
                )
            } catch (_: Throwable) {
                null
            }
            if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                record = candidate
                break
            } else {
                candidate?.release()
            }
        }

        if (record == null) {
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

                        val clip = eventDetector?.processFrame(
                            pcm = buffer,
                            count = read,
                            nowMillis = System.currentTimeMillis(),
                            recordingEnabled = shouldRecordClips()
                        )
                        if (clip != null) {
                            onClipRecorded(clip)
                        }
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
