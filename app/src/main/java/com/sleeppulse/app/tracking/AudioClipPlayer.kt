package com.sleeppulse.app.tracking

import android.media.AudioAttributes
import android.media.MediaPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class ClipPlaybackState(
    val clipId: Long? = null,
    val isPlaying: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0
)

/**
 * Plays local snore / sleep-talk WAV clips inside MorningSummaryScreen.
 */
object AudioClipPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(ClipPlaybackState())
    val state: StateFlow<ClipPlaybackState> = _state.asStateFlow()

    fun toggle(clipId: Long, filePath: String) {
        if (_state.value.clipId == clipId && _state.value.isPlaying) {
            stop()
            return
        }
        stop()

        val file = File(filePath)
        if (!file.exists()) return

        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stop()
                }
                prepare()
                start()
            }
            mediaPlayer = player
            _state.value = ClipPlaybackState(
                clipId = clipId,
                isPlaying = true,
                positionMs = 0,
                durationMs = player.duration.coerceAtLeast(1)
            )
            progressJob = scope.launch {
                while (isActive) {
                    val p = mediaPlayer ?: break
                    try {
                        _state.value = _state.value.copy(positionMs = p.currentPosition)
                    } catch (_: Throwable) {
                        break
                    }
                    delay(100L)
                }
            }
        } catch (_: Throwable) {
            stop()
        }
    }

    fun stop() {
        progressJob?.cancel()
        progressJob = null
        try {
            mediaPlayer?.stop()
        } catch (_: Throwable) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Throwable) {
        }
        mediaPlayer = null
        _state.value = ClipPlaybackState()
    }
}
