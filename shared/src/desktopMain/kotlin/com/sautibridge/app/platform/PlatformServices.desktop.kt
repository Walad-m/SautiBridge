package com.sautibridge.app.platform

import com.sautibridge.app.audio.WavCodec
import com.sautibridge.app.audio.WavData
import com.sautibridge.app.model.AudioOutputDevice
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.Mixer
import javax.sound.sampled.SourceDataLine
import javax.sound.sampled.TargetDataLine
import kotlin.concurrent.thread
import kotlin.math.sqrt

actual fun createPlatformHttpClient(): HttpClient = HttpClient(CIO)

actual fun currentEpochMs(): Long = System.currentTimeMillis()

actual class PlatformStorage {
    private val baseDir: File = File(System.getProperty("user.home"), ".sautibridge").apply { mkdirs() }

    actual fun readText(fileName: String): String? {
        val file = File(baseDir, fileName)
        return if (file.exists()) file.readText(Charsets.UTF_8) else null
    }

    actual fun writeText(fileName: String, content: String) {
        File(baseDir, fileName).writeText(content, Charsets.UTF_8)
    }

    actual fun readBytes(fileName: String): ByteArray? {
        val file = File(baseDir, fileName)
        return if (file.exists()) file.readBytes() else null
    }

    actual fun writeBytes(fileName: String, bytes: ByteArray) {
        File(baseDir, fileName).writeBytes(bytes)
    }

    actual fun deleteFile(fileName: String) {
        File(baseDir, fileName).delete()
    }
}

actual class PlatformAudioController {
    private val _micLevel = MutableStateFlow(0f)
    actual val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

    private val _playbackProgress = MutableStateFlow(0f)
    actual val playbackProgress: StateFlow<Float> = _playbackProgress.asStateFlow()

    private val isRecordingFlag = AtomicBoolean(false)
    private var recordingLine: TargetDataLine? = null
    private var recordingThread: Thread? = null
    private var recordedStream: ByteArrayOutputStream? = null

    private val isPlayingFlag = AtomicBoolean(false)
    private var activePlaybackLine: SourceDataLine? = null

    actual fun hasRecordPermission(): Boolean = true

    actual fun requestRecordPermission(onResult: (Boolean) -> Unit) {
        onResult(true)
    }

    actual fun isDesktopPlatform(): Boolean = true

    actual fun startRecording(): Result<Unit> = runCatching {
        check(!isRecordingFlag.get()) { "Already recording." }
        val format = AudioFormat(16_000f, 16, 1, true, false)
        val info = DataLine.Info(TargetDataLine::class.java, format)
        val line = AudioSystem.getLine(info) as TargetDataLine
        line.open(format)
        line.start()

        val out = ByteArrayOutputStream()
        recordingLine = line
        recordedStream = out
        isRecordingFlag.set(true)

        recordingThread = thread(isDaemon = true, name = "SautiBridge-Desktop-Rec") {
            val buffer = ByteArray(1280) // ~40ms at 16kHz PCM16
            while (isRecordingFlag.get()) {
                val read = line.read(buffer, 0, buffer.size)
                if (read > 0) {
                    out.write(buffer, 0, read)
                    _micLevel.value = computeChunkLevel(buffer, read)
                }
            }
            _micLevel.value = 0f
        }
    }

    actual fun stopRecording(): Result<WavData> = runCatching {
        isRecordingFlag.set(false)
        recordingLine?.let {
            runCatching { it.stop() }
            runCatching { it.close() }
        }
        recordingThread?.join(500)
        val rawBytes = recordedStream?.toByteArray() ?: ByteArray(0)
        recordingLine = null
        recordingThread = null
        recordedStream = null
        _micLevel.value = 0f

        val sampleCount = rawBytes.size / 2
        val samples = ShortArray(sampleCount) { i ->
            val lo = rawBytes[i * 2].toInt() and 0xFF
            val hi = rawBytes[i * 2 + 1].toInt()
            ((hi shl 8) or lo).toShort()
        }
        WavData(sampleRate = 16_000, samples = samples)
    }

    actual fun listOutputDevices(): List<AudioOutputDevice> {
        val probeFormat = AudioFormat(44_100f, 16, 2, true, false)
        val lineInfo = DataLine.Info(SourceDataLine::class.java, probeFormat)
        val devices = mutableListOf<AudioOutputDevice>()

        for (mixerInfo in AudioSystem.getMixerInfo()) {
            val mixer = AudioSystem.getMixer(mixerInfo)
            val supportsAudioOut = mixer.isLineSupported(lineInfo) ||
                mixer.sourceLineInfo.any { it is DataLine.Info && SourceDataLine::class.java.isAssignableFrom(it.lineClass) }
            if (!supportsAudioOut) continue

            val lower = "${mixerInfo.name} ${mixerInfo.description}".lowercase()
            if (lower.startsWith("port ")) continue

            val isVirtual = VIRTUAL_KEYWORDS.any { lower.contains(it) }
            devices += AudioOutputDevice(
                id = mixerInfo.name,
                name = mixerInfo.name,
                isVirtualMicCandidate = isVirtual,
            )
        }

        val sorted = devices.distinctBy { it.id }
            .sortedWith(compareByDescending<AudioOutputDevice> { it.isVirtualMicCandidate }.thenBy { it.name })
        return if (sorted.isEmpty()) {
            listOf(AudioOutputDevice(id = DEFAULT_DEVICE_ID, name = "System Speakers", isVirtualMicCandidate = false))
        } else {
            sorted
        }
    }

    actual fun playWav(
        wavBytes: ByteArray,
        outputDeviceId: String?,
        onComplete: () -> Unit,
    ): Result<Unit> = runCatching {
        stopPlayback()
        val wav = WavCodec.decodeWav(wavBytes)
        isPlayingFlag.set(true)
        _playbackProgress.value = 0f

        thread(isDaemon = true, name = "SautiBridge-Desktop-Play") {
            try {
                val mixer = findMixerByName(outputDeviceId)
                val (line, playSamples, _, channels) = openCompatibleLine(mixer, wav)
                activePlaybackLine = line
                line.start()

                val pcmBytes = toLittleEndianBytes(playSamples, channels)
                val totalBytes = pcmBytes.size.coerceAtLeast(1)
                val chunkSize = 4096
                var offset = 0
                while (isPlayingFlag.get() && offset < pcmBytes.size) {
                    val len = minOf(chunkSize, pcmBytes.size - offset)
                    line.write(pcmBytes, offset, len)
                    offset += len
                    _playbackProgress.value = (offset.toFloat() / totalBytes).coerceIn(0f, 1f)
                }
                if (isPlayingFlag.get()) {
                    line.drain()
                    _playbackProgress.value = 1f
                }
                line.stop()
                line.close()
            } catch (_: Throwable) {
                // Playback terminated cleanly.
            } finally {
                activePlaybackLine = null
                isPlayingFlag.set(false)
                _playbackProgress.value = 0f
                onComplete()
            }
        }
    }

    actual fun stopPlayback() {
        isPlayingFlag.set(false)
        activePlaybackLine?.let { line ->
            runCatching { line.stop() }
            runCatching { line.flush() }
            runCatching { line.close() }
        }
        activePlaybackLine = null
        _playbackProgress.value = 0f
    }

    actual fun speakFallbackTts(
        text: String,
        outputDeviceId: String?,
        onComplete: () -> Unit,
    ): Result<Unit> = runCatching {
        thread(isDaemon = true, name = "SautiBridge-Win-TTS") {
            val wavResult = synthesizeLocalTtsWav(text)
            wavResult.onSuccess { wav ->
                val bytes = WavCodec.encodePcm16Mono(wav.samples, wav.sampleRate)
                playWav(bytes, outputDeviceId, onComplete)
            }.onFailure {
                onComplete()
            }
        }
    }

    actual fun synthesizeLocalTtsWav(text: String): Result<WavData> = runCatching {
        val osName = System.getProperty("os.name").orEmpty().lowercase()
        check(osName.contains("win")) {
            "Connect Gemini or Fish Audio in My Voice for cross-platform voice synthesis."
        }
        val tempWav = File.createTempFile("sautibridge_tts_", ".wav")
        try {
            val sanitized = text.replace("'", "''").replace("\n", " ")
            val escapedPath = tempWav.absolutePath.replace("'", "''")
            val psScript =
                "Add-Type -AssemblyName System.Speech; " +
                    "\$s = New-Object System.Speech.Synthesis.SpeechSynthesizer; " +
                    "\$s.Rate = -1; " +
                    "\$s.SetOutputToWaveFile('$escapedPath'); " +
                    "\$s.Speak('$sanitized'); " +
                    "\$s.Dispose()"
            val process = ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", psScript)
                .redirectErrorStream(true)
                .start()
            process.waitFor()
            check(tempWav.exists() && tempWav.length() > 44) { "System voice synthesis unavailable." }
            WavCodec.decodeWav(tempWav.readBytes())
        } finally {
            tempWav.delete()
        }
    }

    actual fun shareAudio(fileName: String, wavBytes: ByteArray): ShareResult {
        return runCatching {
            val docsDir = File(System.getProperty("user.home"), "Documents/SautiBridge")
            docsDir.mkdirs()
            val outFile = File(docsDir, fileName)
            outFile.writeBytes(wavBytes)

            val osName = System.getProperty("os.name").orEmpty().lowercase()
            if (osName.contains("win")) {
                runCatching {
                    ProcessBuilder("explorer.exe", "/select,${outFile.absolutePath}").start()
                }
            }
            ShareResult(
                success = true,
                message = "Saved to Documents/SautiBridge/$fileName — ready to drop into WhatsApp.",
            )
        }.getOrElse { err ->
            ShareResult(success = false, message = err.message ?: "Could not save audio file.")
        }
    }

    private fun computeChunkLevel(buffer: ByteArray, length: Int): Float {
        val sampleCount = length / 2
        if (sampleCount <= 0) return 0f
        var sumSq = 0.0
        for (i in 0 until sampleCount) {
            val lo = buffer[i * 2].toInt() and 0xFF
            val hi = buffer[i * 2 + 1].toInt()
            val sample = ((hi shl 8) or lo).toDouble() / 32_768.0
            sumSq += sample * sample
        }
        val rms = sqrt(sumSq / sampleCount).toFloat()
        // Boost gentle whisper sensitivity so live orb visibly responds even to soft speech.
        return (rms * 5.5f).coerceIn(0f, 1f)
    }

    private fun findMixerByName(deviceId: String?): Mixer? {
        if (deviceId.isNullOrBlank() || deviceId == DEFAULT_DEVICE_ID) return null
        val info = AudioSystem.getMixerInfo().firstOrNull { it.name == deviceId } ?: return null
        return AudioSystem.getMixer(info)
    }

    private data class OpenedLine(
        val line: SourceDataLine,
        val samples: ShortArray,
        val sampleRate: Int,
        val channels: Int,
    )

    private fun openCompatibleLine(mixer: Mixer?, wav: WavData): OpenedLine {
        val candidates = listOf(
            Triple(wav.sampleRate, 1, wav.samples),
            Triple(wav.sampleRate, 2, wav.samples),
            Triple(48_000, 2, resampleLinear(wav.samples, wav.sampleRate, 48_000)),
            Triple(44_100, 2, resampleLinear(wav.samples, wav.sampleRate, 44_100)),
        )

        var lastErr: Throwable? = null
        for ((rate, channels, samples) in candidates) {
            val format = AudioFormat(rate.toFloat(), 16, channels, true, false)
            val info = DataLine.Info(SourceDataLine::class.java, format)
            try {
                val line = if (mixer != null && mixer.isLineSupported(info)) {
                    mixer.getLine(info) as SourceDataLine
                } else if (mixer == null && AudioSystem.isLineSupported(info)) {
                    AudioSystem.getLine(info) as SourceDataLine
                } else {
                    continue
                }
                line.open(format)
                return OpenedLine(line, samples, rate, channels)
            } catch (err: Throwable) {
                lastErr = err
            }
        }
        val fallbackFormat = AudioFormat(48_000f, 16, 2, true, false)
        val fallbackLine = AudioSystem.getSourceDataLine(fallbackFormat)
        fallbackLine.open(fallbackFormat)
        return OpenedLine(
            line = fallbackLine,
            samples = resampleLinear(wav.samples, wav.sampleRate, 48_000),
            sampleRate = 48_000,
            channels = 2,
        ).also { if (lastErr != null && it.samples.isEmpty()) throw lastErr }
    }

    private fun resampleLinear(input: ShortArray, fromRate: Int, toRate: Int): ShortArray {
        if (fromRate == toRate || input.isEmpty()) return input
        val ratio = fromRate.toDouble() / toRate.toDouble()
        val outSize = ((input.size.toDouble() * toRate) / fromRate).toInt().coerceAtLeast(1)
        return ShortArray(outSize) { outIdx ->
            val srcPos = outIdx * ratio
            val idx0 = srcPos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = (idx0 + 1).coerceIn(0, input.lastIndex)
            val frac = srcPos - idx0
            val interp = input[idx0] * (1.0 - frac) + input[idx1] * frac
            interp.toInt().coerceIn(-32_768, 32_767).toShort()
        }
    }

    private fun toLittleEndianBytes(samples: ShortArray, channels: Int): ByteArray {
        val out = ByteArray(samples.size * 2 * channels)
        var pos = 0
        for (s in samples) {
            val lo = (s.toInt() and 0xFF).toByte()
            val hi = ((s.toInt() ushr 8) and 0xFF).toByte()
            repeat(channels) {
                out[pos++] = lo
                out[pos++] = hi
            }
        }
        return out
    }

    private companion object {
        const val DEFAULT_DEVICE_ID = "default"
        val VIRTUAL_KEYWORDS = listOf("cable", "vb-audio", "virtual", "blackhole", "voicemeeter", "pipewire", "pulse")
    }
}
