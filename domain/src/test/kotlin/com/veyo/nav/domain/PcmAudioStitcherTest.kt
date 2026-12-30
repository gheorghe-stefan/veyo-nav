package com.veyo.nav.domain

import com.veyo.nav.domain.model.PcmAudioStitcher
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream

class PcmAudioStitcherTest {

    private fun encodeMonoWav(sampleRate: Int, samples: ShortArray): ByteArray {
        val dataBytes = samples.size * 2
        val out = ByteArrayOutputStream(44 + dataBytes)
        fun writeAscii(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
        fun writeIntLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF)
            out.write((v shr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }
        writeAscii("RIFF")
        writeIntLE(36 + dataBytes)
        writeAscii("WAVE")
        writeAscii("fmt ")
        writeIntLE(16)
        writeShortLE(1) // PCM
        writeShortLE(1) // mono
        writeIntLE(sampleRate)
        writeIntLE(sampleRate * 2)
        writeShortLE(2)
        writeShortLE(16)
        writeAscii("data")
        writeIntLE(dataBytes)
        for (s in samples) {
            writeShortLE(s.toInt())
        }
        return out.toByteArray()
    }

    @Test
    fun `trims dead-air silence between two WAV chunks and resamples cleanly`() {
        val rate1 = 22_050
        val rate2 = 24_000
        // Chunk 1: 100ms tone + 400ms trailing silence
        val c1 = ShortArray(rate1 / 2) { i -> if (i < rate1 / 10) 5_000.toShort() else 0.toShort() }
        // Chunk 2: 300ms leading silence + 100ms tone
        val c2 = ShortArray((rate2 * 0.4).toInt()) { i -> if (i >= (rate2 * 0.3).toInt()) 6_000.toShort() else 0.toShort() }

        val stitched = PcmAudioStitcher.stitchWavs(
            listOf(encodeMonoWav(rate1, c1), encodeMonoWav(rate2, c2)),
            keepEdgeMs = 20,
            crossfadeMs = 8,
        )
        assertNotNull(stitched)
        assertEquals(rate1, stitched!!.sampleRateHz)
        assertEquals(1, stitched.channels)
        // Original combined duration was 900ms; after trimming ~700ms silence it should be ~260-300ms!
        val stitchedMs = (stitched.samples.size * 1_000.0) / stitched.sampleRateHz
        assertTrue(stitchedMs in 200.0..340.0, "Expected ~270ms stitched speech without dead air, got ${stitchedMs}ms")
    }
}
