package com.veyo.nav.domain.model

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Decoded 16-bit signed linear PCM audio buffer.
 */
data class PcmBuffer(
    val sampleRateHz: Int,
    val channels: Int,
    val samples: ShortArray,
)

/**
 * Pure-Kotlin 16-bit PCM WAV decoder, silence trimmer, resampler, and seamless stitcher.
 *
 * Used by Android TTS multi-locale speech synthesis (`synthesizeToFile`) to join alternating
 * English and local-language road/city chunks into one continuous audio buffer with ~0 ms
 * dead-air seam pause and an 8 ms linear cross-fade to prevent pops/clicks.
 */
object PcmAudioStitcher {

    private const val DEFAULT_SILENCE_THRESHOLD = 380
    private const val DEFAULT_KEEP_EDGE_MS = 25
    private const val DEFAULT_CROSSFADE_MS = 8

    /**
     * Parses a standard 16-bit signed PCM WAV byte array (handles extra sub-chunks like `LIST`/`JUNK`).
     * Returns `null` if invalid or non-16-bit PCM.
     */
    fun decodeWav(bytes: ByteArray): PcmBuffer? {
        if (bytes.size < 44) return null
        if (readAscii(bytes, 0, 4) != "RIFF" || readAscii(bytes, 8, 4) != "WAVE") return null

        var audioFormat = -1
        var channels = 0
        var sampleRate = 0
        var bitsPerSample = 0
        var dataOffset = -1
        var dataLength = 0

        var offset = 12
        while (offset + 8 <= bytes.size) {
            val chunkId = readAscii(bytes, offset, 4)
            val chunkSize = readIntLE(bytes, offset + 4)
            val payloadStart = offset + 8
            if (chunkSize < 0 || payloadStart + chunkSize > bytes.size) break

            when (chunkId) {
                "fmt " -> {
                    if (chunkSize >= 16) {
                        audioFormat = readShortLE(bytes, payloadStart)
                        channels = readShortLE(bytes, payloadStart + 2)
                        sampleRate = readIntLE(bytes, payloadStart + 4)
                        bitsPerSample = readShortLE(bytes, payloadStart + 14)
                    }
                }
                "data" -> {
                    dataOffset = payloadStart
                    dataLength = chunkSize
                    break
                }
            }
            // Sub-chunks are word-aligned (padded to even byte count)
            offset = payloadStart + chunkSize + (chunkSize and 1)
        }

        if (audioFormat != 1 || bitsPerSample != 16 || channels !in 1..2 || sampleRate <= 0 || dataOffset < 0) {
            return null
        }

        val sampleCount = dataLength / 2
        val samples = ShortArray(sampleCount)
        var bytePos = dataOffset
        for (i in 0 until sampleCount) {
            val lo = bytes[bytePos].toInt() and 0xFF
            val hi = bytes[bytePos + 1].toInt()
            samples[i] = ((hi shl 8) or lo).toShort()
            bytePos += 2
        }
        return PcmBuffer(sampleRateHz = sampleRate, channels = channels, samples = samples)
    }

    /**
     * Trims dead-air silence from the start and end of [buffer], preserving [keepEdgeMs] of
     * natural breath cushion so clipped consonants never occur.
     */
    fun trimSilence(
        buffer: PcmBuffer,
        thresholdAbs: Int = DEFAULT_SILENCE_THRESHOLD,
        keepEdgeMs: Int = DEFAULT_KEEP_EDGE_MS,
    ): PcmBuffer {
        val ch = buffer.channels.coerceAtLeast(1)
        val frameCount = buffer.samples.size / ch
        if (frameCount == 0) return buffer

        var firstActiveFrame = -1
        var lastActiveFrame = -1
        for (f in 0 until frameCount) {
            var peak = 0
            val base = f * ch
            for (c in 0 until ch) {
                val v = abs(buffer.samples[base + c].toInt())
                if (v > peak) peak = v
            }
            if (peak >= thresholdAbs) {
                if (firstActiveFrame < 0) firstActiveFrame = f
                lastActiveFrame = f
            }
        }
        if (firstActiveFrame < 0) return buffer

        val edgeFrames = ((buffer.sampleRateHz.toLong() * keepEdgeMs) / 1_000L).toInt()
        val startFrame = (firstActiveFrame - edgeFrames).coerceAtLeast(0)
        val endFrame = (lastActiveFrame + edgeFrames + 1).coerceAtMost(frameCount)
        val trimmed = buffer.samples.copyOfRange(startFrame * ch, endFrame * ch)
        return buffer.copy(samples = trimmed)
    }

    /**
     * Converts [buffer] to mono (if needed) and resamples to [targetSampleRateHz] via linear interpolation.
     */
    fun normalizeToMono(buffer: PcmBuffer, targetSampleRateHz: Int): PcmBuffer {
        val mono = if (buffer.channels == 1) {
            buffer.samples
        } else {
            val frames = buffer.samples.size / buffer.channels
            ShortArray(frames) { f ->
                var sum = 0
                val base = f * buffer.channels
                for (c in 0 until buffer.channels) sum += buffer.samples[base + c].toInt()
                (sum / buffer.channels).toShort()
            }
        }
        if (buffer.sampleRateHz == targetSampleRateHz || mono.size < 2) {
            return PcmBuffer(targetSampleRateHz, 1, mono)
        }
        val ratio = buffer.sampleRateHz.toDouble() / targetSampleRateHz.toDouble()
        val outLen = ((mono.size.toDouble() / ratio).roundToInt()).coerceAtLeast(1)
        val out = ShortArray(outLen) { i ->
            val srcPos = i * ratio
            val idx0 = srcPos.toInt().coerceIn(0, mono.lastIndex)
            val idx1 = (idx0 + 1).coerceAtMost(mono.lastIndex)
            val frac = srcPos - idx0
            val v = mono[idx0] * (1.0 - frac) + mono[idx1] * frac
            v.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return PcmBuffer(targetSampleRateHz, 1, out)
    }

    /**
     * Decodes, silence-trims, normalizes, and seamlessly cross-fades [wavChunks] into one
     * continuous mono 16-bit PCM buffer ready for direct `AudioTrack` playback.
     */
    fun stitchWavs(
        wavChunks: List<ByteArray>,
        keepEdgeMs: Int = DEFAULT_KEEP_EDGE_MS,
        crossfadeMs: Int = DEFAULT_CROSSFADE_MS,
    ): PcmBuffer? {
        if (wavChunks.isEmpty()) return null
        val decoded = wavChunks.mapNotNull { decodeWav(it) }
        if (decoded.size != wavChunks.size) return null

        val targetRate = decoded.first().sampleRateHz
        val prepared = decoded.map { buf ->
            val mono = normalizeToMono(buf, targetRate)
            trimSilence(mono, keepEdgeMs = keepEdgeMs)
        }

        val fadeSamples = ((targetRate.toLong() * crossfadeMs) / 1_000L).toInt().coerceAtLeast(0)
        var acc = prepared.first().samples
        for (i in 1 until prepared.size) {
            val next = prepared[i].samples
            if (next.isEmpty()) continue
            if (acc.isEmpty()) {
                acc = next
                continue
            }
            val overlap = minOf(fadeSamples, acc.size / 4, next.size / 4)
            val merged = ShortArray(acc.size + next.size - overlap)
            acc.copyInto(merged, destinationOffset = 0, startIndex = 0, endIndex = acc.size - overlap)
            for (k in 0 until overlap) {
                val t = k.toDouble() / overlap.coerceAtLeast(1).toDouble()
                val a = acc[acc.size - overlap + k].toDouble()
                val b = next[k].toDouble()
                val mixed = (a * (1.0 - t) + b * t).roundToInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                merged[acc.size - overlap + k] = mixed.toShort()
            }
            next.copyInto(merged, destinationOffset = acc.size, startIndex = overlap, endIndex = next.size)
            acc = merged
        }
        return PcmBuffer(sampleRateHz = targetRate, channels = 1, samples = acc)
    }

    private fun readAscii(bytes: ByteArray, offset: Int, len: Int): String =
        String(bytes, offset, len, Charsets.US_ASCII)

    private fun readShortLE(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)

    private fun readIntLE(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
}
