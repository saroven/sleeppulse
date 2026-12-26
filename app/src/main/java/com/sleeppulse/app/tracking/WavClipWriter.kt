package com.sleeppulse.app.tracking

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import kotlin.math.min

/**
 * Fixed-size circular buffer holding recent mono 16-bit PCM samples for pre-roll audio capture.
 */
class PcmRingBuffer(val capacity: Int) {
    private val buffer = ShortArray(capacity)
    private var writePos = 0
    private var filled = 0

    fun write(samples: ShortArray, count: Int) {
        val len = min(count, samples.size)
        for (i in 0 until len) {
            buffer[writePos] = samples[i]
            writePos = (writePos + 1) % capacity
            if (filled < capacity) filled++
        }
    }

    fun snapshot(): ShortArray {
        val out = ShortArray(filled)
        val start = if (filled < capacity) 0 else writePos
        for (i in 0 until filled) {
            out[i] = buffer[(start + i) % capacity]
        }
        return out
    }

    fun clear() {
        writePos = 0
        filled = 0
    }
}

/**
 * Pure Kotlin helper writing standard RIFF/WAVE 16-bit mono PCM audio files.
 * Zero Android codec dependencies, universally playable, and unit-testable on the JVM.
 */
object WavClipWriter {

    fun buildWavBytes(samples: ShortArray, sampleRate: Int = 16_000): ByteArray {
        val out = ByteArrayOutputStream(44 + samples.size * 2)
        writeWav(out, samples, sampleRate)
        return out.toByteArray()
    }

    fun writeWavFile(file: File, samples: ShortArray, sampleRate: Int = 16_000) {
        file.parentFile?.mkdirs()
        file.outputStream().buffered().use { out ->
            writeWav(out, samples, sampleRate)
        }
    }

    private fun writeWav(out: OutputStream, samples: ShortArray, sampleRate: Int) {
        val channels = 1
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * (bitsPerSample / 8)
        val blockAlign = channels * (bitsPerSample / 8)
        val dataSize = samples.size * 2
        val totalSize = 36 + dataSize

        // RIFF header
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        out.write(intLE(totalSize))
        out.write("WAVE".toByteArray(Charsets.US_ASCII))

        // fmt chunk
        out.write("fmt ".toByteArray(Charsets.US_ASCII))
        out.write(intLE(16)) // PCM chunk size
        out.write(shortLE(1)) // audio format = PCM
        out.write(shortLE(channels))
        out.write(intLE(sampleRate))
        out.write(intLE(byteRate))
        out.write(shortLE(blockAlign))
        out.write(shortLE(bitsPerSample))

        // data chunk
        out.write("data".toByteArray(Charsets.US_ASCII))
        out.write(intLE(dataSize))
        val pcmBytes = ByteArray(dataSize)
        for (i in samples.indices) {
            val s = samples[i].toInt()
            pcmBytes[i * 2] = (s and 0xFF).toByte()
            pcmBytes[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
        }
        out.write(pcmBytes)
    }

    private fun intLE(v: Int): ByteArray = byteArrayOf(
        (v and 0xFF).toByte(),
        ((v shr 8) and 0xFF).toByte(),
        ((v shr 16) and 0xFF).toByte(),
        ((v shr 24) and 0xFF).toByte()
    )

    private fun shortLE(v: Int): ByteArray = byteArrayOf(
        (v and 0xFF).toByte(),
        ((v shr 8) and 0xFF).toByte()
    )
}
