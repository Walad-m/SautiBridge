package com.sautibridge.app.audio

import com.sautibridge.app.model.CleaningSettings
import com.sautibridge.app.model.TimeRangeMs
import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpeechBlockCleanerTest {

    @Test
    fun wavCodecRoundTripPreservesSamplesAndRate() {
        val original = ShortArray(400) { idx ->
            (sin(2.0 * PI * 440.0 * idx / 16_000.0) * 12_000.0).toInt().toShort()
        }
        val encoded = WavCodec.encodePcm16Mono(original, sampleRate = 16_000)
        val decoded = WavCodec.decodeWav(encoded)

        assertEquals(16_000, decoded.sampleRate)
        assertTrue(original.contentEquals(decoded.samples))
    }

    @Test
    fun wavCodecSkipsMetadataChunksBeforeData() {
        val samples = shortArrayOf(100, -250, 500, -1000)
        val cleanWav = WavCodec.encodePcm16Mono(samples, 24_000)
        // Insert an 8-byte dummy 'LIST' chunk right before 'data' (at offset 36)
        val extraChunk = byteArrayOf(
            'L'.code.toByte(), 'I'.code.toByte(), 'S'.code.toByte(), 'T'.code.toByte(),
            4, 0, 0, 0,
            1, 2, 3, 4,
        )
        val patched = ByteArray(cleanWav.size + extraChunk.size)
        cleanWav.copyInto(patched, destinationOffset = 0, startIndex = 0, endIndex = 36)
        extraChunk.copyInto(patched, destinationOffset = 36)
        cleanWav.copyInto(patched, destinationOffset = 36 + extraChunk.size, startIndex = 36)

        val decoded = WavCodec.decodeWav(patched)
        assertEquals(24_000, decoded.sampleRate)
        assertTrue(samples.contentEquals(decoded.samples))
    }

    @Test
    fun speechBlockCleanerTrimsLongBlocksWhileKeepingNaturalPauses() {
        val demo = WavCodec.generateDemoStammeredTake(sampleRate = 16_000)
        val result = SpeechBlockCleaner.clean(
            input = demo,
            settings = CleaningSettings(
                minSilenceToTrimMs = 520,
                keptPauseMs = 180,
                sensitivity = 0.55f,
            ),
        )

        assertTrue(result.stats.blocksTrimmedCount >= 2, "Expected >=2 trimmed blocks, got ${result.stats.blocksTrimmedCount}")
        assertTrue(result.stats.cleanedDurationMs < result.stats.originalDurationMs - 1_500L)
        assertEquals(64, result.stats.waveformBefore.size)
        assertEquals(64, result.stats.waveformAfter.size)
        assertTrue(result.stats.waveformAfter.all { it in 0f..1f })
    }

    @Test
    fun manualFalseStartCutRemovesTargetedSegment() {
        val demo = WavCodec.generateDemoStammeredTake(sampleRate = 16_000)
        val baseline = SpeechBlockCleaner.clean(demo)
        val withCut = SpeechBlockCleaner.clean(
            input = demo,
            manualCutRangesMs = listOf(TimeRangeMs(startMs = 150, endMs = 750, reason = "False start")),
        )

        assertTrue(
            withCut.cleanedWav.durationMs < baseline.cleanedWav.durationMs - 300L,
            "Expected manual cut to shorten output further",
        )
    }
}
