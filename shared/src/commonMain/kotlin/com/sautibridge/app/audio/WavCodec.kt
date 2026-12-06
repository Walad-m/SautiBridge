package com.sautibridge.app.audio

import kotlin.math.PI
import kotlin.math.sin

/**
 * Raw 16-bit mono PCM audio payload.
 */
data class WavData(
    val sampleRate: Int,
    val samples: ShortArray,
) {
    val durationMs: Long
        get() = if (sampleRate <= 0) 0L else (samples.size.toLong() * 1000L) / sampleRate

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WavData) return false
        return sampleRate == other.sampleRate && samples.contentEquals(other.samples)
    }

    override fun hashCode(): Int = 31 * sampleRate + samples.contentHashCode()
}

/**
 * Pure-Kotlin RIFF/WAVE PCM16 mono codec usable across all KMP targets without native libs.
 */
object WavCodec {

    private const val RIFF_HEADER_SIZE = 44

    /**
     * Encodes 16-bit mono PCM samples into a standard WAV container byte array.
     */
    fun encodePcm16Mono(samples: ShortArray, sampleRate: Int): ByteArray {
        val dataSize = samples.size * 2
        val totalSize = RIFF_HEADER_SIZE + dataSize
        val out = ByteArray(totalSize)

        writeAscii(out, 0, "RIFF")
        writeIntLe(out, 4, totalSize - 8)
        writeAscii(out, 8, "WAVE")

        writeAscii(out, 12, "fmt ")
        writeIntLe(out, 16, 16) // PCM chunk size
        writeShortLe(out, 20, 1) // AudioFormat = 1 (PCM)
        writeShortLe(out, 22, 1) // NumChannels = 1 (Mono)
        writeIntLe(out, 24, sampleRate)
        writeIntLe(out, 28, sampleRate * 2) // ByteRate
        writeShortLe(out, 32, 2) // BlockAlign
        writeShortLe(out, 34, 16) // BitsPerSample

        writeAscii(out, 36, "data")
        writeIntLe(out, 40, dataSize)

        var byteIndex = RIFF_HEADER_SIZE
        for (sample in samples) {
            val value = sample.toInt()
            out[byteIndex] = (value and 0xFF).toByte()
            out[byteIndex + 1] = ((value ushr 8) and 0xFF).toByte()
            byteIndex += 2
        }
        return out
    }

    /**
     * Decodes a PCM16 WAV file (supports mono or stereo downmix and skips metadata chunks).
     */
    fun decodeWav(wavBytes: ByteArray): WavData {
        require(wavBytes.size >= RIFF_HEADER_SIZE) { "WAV payload too short: ${wavBytes.size} bytes" }
        require(readAscii(wavBytes, 0, 4) == "RIFF" && readAscii(wavBytes, 8, 4) == "WAVE") {
            "Invalid RIFF/WAVE header"
        }

        var channels = 1
        var sampleRate = 16_000
        var bitsPerSample = 16
        var offset = 12

        while (offset + 8 <= wavBytes.size) {
            val chunkId = readAscii(wavBytes, offset, 4)
            val chunkSize = readIntLe(wavBytes, offset + 4)
            val payloadStart = offset + 8
            val safeSize = chunkSize.coerceAtLeast(0).coerceAtMost(wavBytes.size - payloadStart)

            when (chunkId) {
                "fmt " -> {
                    if (safeSize >= 16) {
                        channels = readShortLe(wavBytes, payloadStart + 2).coerceAtLeast(1)
                        sampleRate = readIntLe(wavBytes, payloadStart + 4).coerceAtLeast(8_000)
                        bitsPerSample = readShortLe(wavBytes, payloadStart + 14)
                        require(bitsPerSample == 16) { "Only 16-bit PCM WAV is supported, got $bitsPerSample-bit" }
                    }
                }
                "data" -> {
                    return decodePcmChunk(wavBytes, payloadStart, safeSize, sampleRate, channels)
                }
            }
            // RIFF chunks are word-aligned (even byte boundary)
            val paddedSize = chunkSize + (chunkSize and 1)
            offset = payloadStart + paddedSize
        }

        error("WAV stream contained no 'data' chunk")
    }

    /**
     * Generates a realistic synthetic "stammered recording" demo clip containing clear voiced syllables
     * separated by realistic 1.4s and 1.1s silent speech blocks, so users/judges can test DSP cleanup offline.
     */
    fun generateDemoStammeredTake(sampleRate: Int = 16_000): WavData {
        val totalSamples = (sampleRate * 6.2).toInt()
        val buffer = ShortArray(totalSamples)

        // Segment 1: "Good..." (0.15s -> 0.70s)
        fillSyllable(buffer, sampleRate, startSec = 0.15, durationSec = 0.55, baseFreqHz = 148.0)
        // Silent speech block ~1.35s (0.70s -> 2.05s) with faint room noise
        addRoomFloor(buffer, (sampleRate * 0.70).toInt(), (sampleRate * 2.05).toInt())

        // Segment 2: "...morning, my..." (2.05s -> 2.85s)
        fillSyllable(buffer, sampleRate, startSec = 2.05, durationSec = 0.35, baseFreqHz = 165.0)
        fillSyllable(buffer, sampleRate, startSec = 2.48, durationSec = 0.36, baseFreqHz = 156.0)
        // Silent speech block ~1.15s (2.85s -> 4.00s)
        addRoomFloor(buffer, (sampleRate * 2.85).toInt(), (sampleRate * 4.00).toInt())

        // Segment 3: "...name is Chidi, calling about the meeting." (4.00s -> 5.95s)
        fillSyllable(buffer, sampleRate, startSec = 4.00, durationSec = 0.40, baseFreqHz = 172.0)
        fillSyllable(buffer, sampleRate, startSec = 4.48, durationSec = 0.45, baseFreqHz = 160.0)
        fillSyllable(buffer, sampleRate, startSec = 5.02, durationSec = 0.42, baseFreqHz = 152.0)
        fillSyllable(buffer, sampleRate, startSec = 5.50, durationSec = 0.45, baseFreqHz = 140.0)

        return WavData(sampleRate = sampleRate, samples = buffer)
    }

    private fun fillSyllable(
        buffer: ShortArray,
        sampleRate: Int,
        startSec: Double,
        durationSec: Double,
        baseFreqHz: Double,
    ) {
        val startIdx = (startSec * sampleRate).toInt().coerceIn(0, buffer.size)
        val count = (durationSec * sampleRate).toInt()
        val endIdx = (startIdx + count).coerceAtMost(buffer.size)
        val fadeSamples = (sampleRate * 0.03).toInt().coerceAtLeast(1)

        for (i in startIdx until endIdx) {
            val local = i - startIdx
            val t = local.toDouble() / sampleRate
            val envIn = (local.toDouble() / fadeSamples).coerceIn(0.0, 1.0)
            val envOut = ((endIdx - i).toDouble() / fadeSamples).coerceIn(0.0, 1.0)
            val envelope = envIn * envOut

            // Warm multi-harmonic vocal-like wave
            val f1 = sin(2.0 * PI * baseFreqHz * t) * 0.55
            val f2 = sin(2.0 * PI * (baseFreqHz * 2.0) * t) * 0.28
            val f3 = sin(2.0 * PI * (baseFreqHz * 3.0) * t) * 0.12
            val value = ((f1 + f2 + f3) * envelope * 14_000.0).toInt().coerceIn(-32_767, 32_767)
            buffer[i] = value.toShort()
        }
    }

    private fun addRoomFloor(buffer: ShortArray, startIdx: Int, endIdx: Int) {
        val safeStart = startIdx.coerceIn(0, buffer.size)
        val safeEnd = endIdx.coerceIn(safeStart, buffer.size)
        var seed = 1337
        for (i in safeStart until safeEnd) {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val noise = ((seed % 120) - 60).toShort()
            buffer[i] = noise
        }
    }

    private fun decodePcmChunk(
        bytes: ByteArray,
        start: Int,
        size: Int,
        sampleRate: Int,
        channels: Int,
    ): WavData {
        val bytesPerFrame = 2 * channels
        val frameCount = size / bytesPerFrame
        val samples = ShortArray(frameCount)
        var pos = start
        for (frame in 0 until frameCount) {
            var sum = 0
            for (ch in 0 until channels) {
                val lo = bytes[pos].toInt() and 0xFF
                val hi = bytes[pos + 1].toInt()
                sum += (hi shl 8) or lo
                pos += 2
            }
            samples[frame] = (sum / channels).coerceIn(-32_768, 32_767).toShort()
        }
        return WavData(sampleRate = sampleRate, samples = samples)
    }

    private fun writeAscii(out: ByteArray, offset: Int, text: String) {
        for (i in text.indices) {
            out[offset + i] = text[i].code.toByte()
        }
    }

    private fun readAscii(bytes: ByteArray, offset: Int, length: Int): String {
        val chars = CharArray(length)
        for (i in 0 until length) {
            chars[i] = (bytes[offset + i].toInt() and 0xFF).toChar()
        }
        return chars.concatToString()
    }

    private fun writeIntLe(out: ByteArray, offset: Int, value: Int) {
        out[offset] = (value and 0xFF).toByte()
        out[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        out[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        out[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }

    private fun writeShortLe(out: ByteArray, offset: Int, value: Int) {
        out[offset] = (value and 0xFF).toByte()
        out[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }

    private fun readIntLe(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)

    private fun readShortLe(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8)
}
