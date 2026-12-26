package com.sleeppulse.app.tracking

import org.junit.Assert.assertEquals
import org.junit.Test

class WavClipWriterTest {

    @Test
    fun `buildWavBytes creates valid 44-byte RIFF WAVE header and PCM payload`() {
        val samples = shortArrayOf(0, 1000, -1000, 32767)
        val wav = WavClipWriter.buildWavBytes(samples, sampleRate = 16_000)

        assertEquals(44 + samples.size * 2, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(wav, 12, 4, Charsets.US_ASCII))
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))

        // Sample rate 16000 = 0x00003E80 little-endian at offset 24
        val sr = (wav[24].toInt() and 0xFF) or
            ((wav[25].toInt() and 0xFF) shl 8) or
            ((wav[26].toInt() and 0xFF) shl 16) or
            ((wav[27].toInt() and 0xFF) shl 24)
        assertEquals(16_000, sr)
    }
}
