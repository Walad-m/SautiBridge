package com.sautibridge.app.audio

import com.sautibridge.app.model.CleaningSettings
import com.sautibridge.app.model.CleaningStats
import com.sautibridge.app.model.TimeRangeMs
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Result of cleaning a raw speech recording: new WAV data plus visual/metric stats.
 */
data class CleanResult(
    val cleanedWav: WavData,
    val stats: CleaningStats,
)

/**
 * Pure-Kotlin digital signal processing engine that removes long silent speech-block gaps
 * and optional false-start segments while preserving natural cadence and avoiding audio clicks.
 */
object SpeechBlockCleaner {

    private const val FRAME_DURATION_MS = 20
    private const val WAVEFORM_BARS = 64

    /**
     * Cleans [input] according to [settings] and optional [manualCutRangesMs] (e.g., from Gemini
     * false-start detection).
     */
    fun clean(
        input: WavData,
        settings: CleaningSettings = CleaningSettings(),
        manualCutRangesMs: List<TimeRangeMs> = emptyList(),
    ): CleanResult {
        val sampleRate = input.sampleRate.coerceAtLeast(8_000)
        val originalSamples = input.samples
        val waveformBefore = extractWaveformPeaks(originalSamples, WAVEFORM_BARS)

        if (originalSamples.isEmpty()) {
            return CleanResult(
                cleanedWav = input,
                stats = CleaningStats(
                    originalDurationMs = 0L,
                    cleanedDurationMs = 0L,
                    blocksTrimmedCount = 0,
                    removedRangesMs = emptyList(),
                    waveformBefore = waveformBefore,
                    waveformAfter = waveformBefore,
                ),
            )
        }

        val frameSize = ((sampleRate * FRAME_DURATION_MS) / 1000).coerceAtLeast(64)
        val frameCount = (originalSamples.size + frameSize - 1) / frameSize
        val frameRms = FloatArray(frameCount) { frameIdx ->
            computeFrameRms(originalSamples, frameIdx * frameSize, frameSize)
        }

        val threshold = computeAdaptiveThreshold(frameRms, settings.sensitivity.coerceIn(0f, 1f))
        val keepFrame = BooleanArray(frameCount) { idx -> frameRms[idx] >= threshold }

        // Apply padding around active speech so soft consonants and breath onsets stay intact.
        val padFrames = (settings.paddingAroundSpeechMs / FRAME_DURATION_MS).coerceAtLeast(1)
        val paddedSpeech = BooleanArray(frameCount)
        for (i in 0 until frameCount) {
            if (keepFrame[i]) {
                val start = max(0, i - padFrames)
                val end = min(frameCount - 1, i + padFrames)
                for (j in start..end) {
                    paddedSpeech[j] = true
                }
            }
        }

        // Convert manual/Gemini cut ranges to frame masks so false starts are removed cleanly.
        val forcedCutFrames = BooleanArray(frameCount)
        for (range in manualCutRangesMs) {
            val startFrame = ((range.startMs * sampleRate) / 1000L / frameSize).toInt().coerceIn(0, frameCount)
            val endFrame = ((range.endMs * sampleRate) / 1000L / frameSize).toInt().coerceIn(startFrame, frameCount)
            for (f in startFrame until endFrame) {
                forcedCutFrames[f] = true
                paddedSpeech[f] = false
            }
        }

        val minTrimFrames = (settings.minSilenceToTrimMs / FRAME_DURATION_MS).coerceAtLeast(2)
        val keptPauseFrames = (settings.keptPauseMs / FRAME_DURATION_MS).coerceAtLeast(1)
        val finalKeepFrame = BooleanArray(frameCount) { true }
        val removedRanges = mutableListOf<TimeRangeMs>()
        var blocksTrimmed = 0

        var idx = 0
        while (idx < frameCount) {
            if (paddedSpeech[idx]) {
                idx++
                continue
            }

            val runStart = idx
            while (idx < frameCount && !paddedSpeech[idx]) {
                idx++
            }
            val runEnd = idx // exclusive
            val runLength = runEnd - runStart
            val hasForcedCut = (runStart until runEnd).any { forcedCutFrames[it] }

            when {
                hasForcedCut -> {
                    for (f in runStart until runEnd) finalKeepFrame[f] = false
                    removedRanges += frameRangeToMs(runStart, runEnd, frameSize, sampleRate, "False start")
                }
                runStart == 0 -> {
                    // Trim excessive leading silence down to <= 80 ms.
                    val leadKeep = min(runLength, 4)
                    for (f in leadKeep until runEnd) finalKeepFrame[f] = false
                    if (runLength > leadKeep) {
                        removedRanges += frameRangeToMs(leadKeep, runEnd, frameSize, sampleRate, "Lead silence")
                    }
                }
                runEnd == frameCount -> {
                    // Trim excessive trailing silence down to <= 120 ms.
                    val trailKeep = min(runLength, 6)
                    for (f in (runStart + trailKeep) until runEnd) finalKeepFrame[f] = false
                    if (runLength > trailKeep) {
                        removedRanges += frameRangeToMs(runStart + trailKeep, runEnd, frameSize, sampleRate, "Tail silence")
                    }
                }
                runLength >= minTrimFrames -> {
                    blocksTrimmed++
                    val halfLeft = min(runLength, keptPauseFrames / 2)
                    val halfRight = min(runLength - halfLeft, keptPauseFrames - halfLeft)
                    val dropStart = runStart + halfLeft
                    val dropEnd = runEnd - halfRight
                    for (f in dropStart until dropEnd) {
                        finalKeepFrame[f] = false
                    }
                    if (dropEnd > dropStart) {
                        removedRanges += frameRangeToMs(dropStart, dropEnd, frameSize, sampleRate, "Speech block")
                    }
                }
            }
        }

        // Group contiguous kept frames into sample slices.
        val slices = buildKeptSlices(finalKeepFrame, frameSize, originalSamples.size)
        val crossfadeSamples = ((sampleRate * settings.crossfadeMs) / 1000).coerceIn(0, frameSize)
        val spliced = spliceWithCrossfade(originalSamples, slices, crossfadeSamples)
        val normalized = if (settings.normalizeAudio) normalizeSamples(spliced) else spliced

        val cleanedWav = WavData(sampleRate = sampleRate, samples = normalized)
        val waveformAfter = extractWaveformPeaks(normalized, WAVEFORM_BARS)

        return CleanResult(
            cleanedWav = cleanedWav,
            stats = CleaningStats(
                originalDurationMs = input.durationMs,
                cleanedDurationMs = cleanedWav.durationMs,
                blocksTrimmedCount = blocksTrimmed,
                removedRangesMs = removedRanges,
                waveformBefore = waveformBefore,
                waveformAfter = waveformAfter,
            ),
        )
    }

    /**
     * Produces normalized peak bars in [0f, 1f] for rendering waveforms in Compose Canvas.
     */
    fun extractWaveformPeaks(samples: ShortArray, barCount: Int = WAVEFORM_BARS): List<Float> {
        if (samples.isEmpty() || barCount <= 0) {
            return List(barCount.coerceAtLeast(1)) { 0f }
        }
        val step = max(1, samples.size / barCount)
        return List(barCount) { bar ->
            val start = (bar * samples.size) / barCount
            val end = min(samples.size, max(start + 1, start + step))
            var peak = 0
            for (i in start until end) {
                val amp = abs(samples[i].toInt())
                if (amp > peak) peak = amp
            }
            (peak / 32_767f).coerceIn(0f, 1f)
        }
    }

    private fun computeFrameRms(samples: ShortArray, start: Int, frameSize: Int): Float {
        val end = min(samples.size, start + frameSize)
        val count = end - start
        if (count <= 0) return 0f
        var sumSq = 0.0
        for (i in start until end) {
            val normalized = samples[i].toDouble() / 32_768.0
            sumSq += normalized * normalized
        }
        return sqrt(sumSq / count).toFloat()
    }

    private fun computeAdaptiveThreshold(frameRms: FloatArray, sensitivity: Float): Float {
        if (frameRms.isEmpty()) return 0.02f
        val sorted = frameRms.sortedArray()
        val p15Index = ((sorted.size - 1) * 0.15f).toInt().coerceIn(0, sorted.lastIndex)
        val noiseFloor = sorted[p15Index]
        val multiplier = 1.8f + (1f - sensitivity) * 2.6f
        val minFloor = 0.008f + (1f - sensitivity) * 0.030f
        return max(noiseFloor * multiplier, minFloor)
    }

    private fun buildKeptSlices(
        keepFrames: BooleanArray,
        frameSize: Int,
        totalSamples: Int,
    ): List<IntRange> {
        val slices = mutableListOf<IntRange>()
        var i = 0
        while (i < keepFrames.size) {
            if (!keepFrames[i]) {
                i++
                continue
            }
            val startFrame = i
            while (i < keepFrames.size && keepFrames[i]) {
                i++
            }
            val startSample = (startFrame * frameSize).coerceAtMost(totalSamples)
            val endSample = (i * frameSize).coerceAtMost(totalSamples)
            if (endSample > startSample) {
                slices += startSample until endSample
            }
        }
        if (slices.isEmpty() && totalSamples > 0) {
            // Never return completely empty audio if user whispered very quietly.
            slices += 0 until min(totalSamples, frameSize * 5)
        }
        return slices
    }

    private fun spliceWithCrossfade(
        source: ShortArray,
        slices: List<IntRange>,
        crossfadeSamples: Int,
    ): ShortArray {
        if (slices.isEmpty()) return ShortArray(0)
        if (slices.size == 1) {
            val s = slices[0]
            return source.copyOfRange(s.first, s.last + 1)
        }

        val totalApprox = slices.sumOf { (it.last - it.first + 1) }
        val out = ShortArray(totalApprox)
        var writePos = 0

        for ((index, slice) in slices.withIndex()) {
            val sliceLen = slice.last - slice.first + 1
            if (index == 0 || crossfadeSamples <= 0 || writePos < crossfadeSamples || sliceLen <= crossfadeSamples) {
                for (srcIdx in slice) {
                    out[writePos++] = source[srcIdx]
                }
            } else {
                val overlap = min(crossfadeSamples, min(writePos, sliceLen / 2))
                val tailStart = writePos - overlap
                for (k in 0 until overlap) {
                    val alpha = 0.5f * (1f - cos((PI * k) / overlap).toFloat())
                    val prevSample = out[tailStart + k].toFloat()
                    val nextSample = source[slice.first + k].toFloat()
                    out[tailStart + k] = (prevSample * (1f - alpha) + nextSample * alpha)
                        .toInt()
                        .coerceIn(-32_768, 32_767)
                        .toShort()
                }
                for (srcIdx in (slice.first + overlap)..slice.last) {
                    out[writePos++] = source[srcIdx]
                }
            }
        }
        return out.copyOf(writePos)
    }

    private fun normalizeSamples(samples: ShortArray): ShortArray {
        if (samples.isEmpty()) return samples
        var maxAmp = 0
        for (s in samples) {
            val a = abs(s.toInt())
            if (a > maxAmp) maxAmp = a
        }
        if (maxAmp < 250) return samples
        val targetPeak = 27_800f // ~85% full scale, leaving headroom
        val gain = (targetPeak / maxAmp).coerceIn(0.8f, 4.0f)
        if (abs(gain - 1.0f) < 0.05f) return samples
        return ShortArray(samples.size) { i ->
            (samples[i] * gain).toInt().coerceIn(-32_767, 32_767).toShort()
        }
    }

    private fun frameRangeToMs(
        startFrame: Int,
        endFrame: Int,
        frameSize: Int,
        sampleRate: Int,
        reason: String,
    ): TimeRangeMs {
        val startMs = (startFrame.toLong() * frameSize * 1000L) / sampleRate
        val endMs = (endFrame.toLong() * frameSize * 1000L) / sampleRate
        return TimeRangeMs(startMs = startMs, endMs = endMs, reason = reason)
    }
}
