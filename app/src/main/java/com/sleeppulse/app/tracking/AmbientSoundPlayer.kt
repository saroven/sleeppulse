package com.sleeppulse.app.tracking

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.sleeppulse.app.domain.AmbientSound
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

data class AmbientPlaybackState(
    val sound: AmbientSound = AmbientSound.OFF,
    val isPlaying: Boolean = false,
    val volume: Float = 0.55f,
    val fadeTimerMinutes: Int = 30,
    val remainingSeconds: Int? = null
)

/**
 * Synthesizes calming sleep sounds (white noise, brown noise, rain, ocean waves) locally
 * via AudioTrack streaming PCM—zero large bundled audio files needed.
 * Includes a smooth fade-out timer.
 */
object AmbientSoundPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playJob: Job? = null
    private var audioTrack: AudioTrack? = null

    private val _state = MutableStateFlow(AmbientPlaybackState())
    val state: StateFlow<AmbientPlaybackState> = _state.asStateFlow()

    @Volatile
    private var targetVolume: Float = 0.55f

    @Volatile
    private var currentSound: AmbientSound = AmbientSound.OFF

    fun play(sound: AmbientSound, volume: Float = targetVolume, fadeTimerMinutes: Int = 30) {
        if (sound == AmbientSound.OFF) {
            stop()
            return
        }
        targetVolume = volume.coerceIn(0.05f, 1.0f)
        currentSound = sound

        stopInternal()

        val sampleRate = 22_050
        val bufferSize = maxOf(
            AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ),
            4096
        )

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(bufferSize)
            .build()

        audioTrack = track
        val totalSeconds = if (fadeTimerMinutes > 0) fadeTimerMinutes * 60 else null
        _state.value = AmbientPlaybackState(
            sound = sound,
            isPlaying = true,
            volume = targetVolume,
            fadeTimerMinutes = fadeTimerMinutes,
            remainingSeconds = totalSeconds
        )

        playJob = scope.launch {
            try {
                track.play()
                val chunk = ShortArray(2048)
                val rng = Random(System.nanoTime())
                var brown = 0.0
                var lpState = 0.0
                var phase = 0.0
                var dropletEnv = 0.0
                val startMs = System.currentTimeMillis()
                var lastSecUpdate = -1

                while (isActive) {
                    val elapsedSec = ((System.currentTimeMillis() - startMs) / 1000L).toInt()
                    val fadeFactor = if (totalSeconds != null) {
                        val remaining = (totalSeconds - elapsedSec).coerceAtLeast(0)
                        if (remaining != lastSecUpdate) {
                            lastSecUpdate = remaining
                            _state.value = _state.value.copy(remainingSeconds = remaining)
                        }
                        if (remaining <= 0) break
                        // Fade smoothly over the last 60 seconds (or whole duration if shorter)
                        val fadeWindow = minOf(60, totalSeconds)
                        if (remaining < fadeWindow) remaining.toFloat() / fadeWindow.toFloat() else 1f
                    } else {
                        1f
                    }

                    val gain = targetVolume * fadeFactor
                    val mode = currentSound
                    for (i in chunk.indices) {
                        val white = rng.nextDouble() * 2.0 - 1.0
                        val sample = when (mode) {
                            AmbientSound.WHITE_NOISE -> {
                                lpState = lpState * 0.78 + white * 0.22
                                lpState * 0.65
                            }
                            AmbientSound.BROWN_NOISE -> {
                                brown = (brown + 0.03 * white).coerceIn(-1.0, 1.0)
                                brown *= 0.996
                                brown * 1.4
                            }
                            AmbientSound.RAIN -> {
                                brown = (brown + 0.025 * white).coerceIn(-1.0, 1.0)
                                brown *= 0.992
                                lpState = lpState * 0.65 + white * 0.35
                                if (rng.nextInt(1400) == 0) {
                                    dropletEnv = 0.45 + rng.nextDouble() * 0.4
                                } else {
                                    dropletEnv *= 0.985
                                }
                                (brown * 0.45 + lpState * 0.35 + white * dropletEnv * 0.28)
                            }
                            AmbientSound.OCEAN -> {
                                phase += (2.0 * PI) / (sampleRate * 8.5) // ~8.5s wave cycle
                                val swell = 0.35 + 0.65 * ((sin(phase) + 1.0) * 0.5)
                                brown = (brown + 0.035 * white).coerceIn(-1.0, 1.0)
                                brown *= 0.995
                                lpState = lpState * 0.85 + white * 0.15
                                (brown * 0.65 + lpState * 0.35) * swell
                            }
                            AmbientSound.OFF -> 0.0
                        }
                        val out = (sample * gain * 18_000.0).toInt().coerceIn(-32767, 32767)
                        chunk[i] = out.toShort()
                    }
                    track.write(chunk, 0, chunk.size)
                }
            } catch (_: Throwable) {
            } finally {
                stopInternal()
                _state.value = _state.value.copy(isPlaying = false, remainingSeconds = null)
            }
        }
    }

    fun setVolume(volume: Float) {
        targetVolume = volume.coerceIn(0.05f, 1.0f)
        _state.value = _state.value.copy(volume = targetVolume)
    }

    fun stop() {
        stopInternal()
        _state.value = AmbientPlaybackState(
            sound = AmbientSound.OFF,
            isPlaying = false,
            volume = targetVolume,
            fadeTimerMinutes = _state.value.fadeTimerMinutes,
            remainingSeconds = null
        )
    }

    private fun stopInternal() {
        val job = playJob
        playJob = null
        job?.cancel()
        val track = audioTrack
        audioTrack = null
        try {
            track?.pause()
            track?.flush()
            track?.stop()
        } catch (_: Throwable) {
        }
        try {
            track?.release()
        } catch (_: Throwable) {
        }
    }
}
