package com.sautibridge.app.platform

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.sautibridge.app.audio.WavCodec
import com.sautibridge.app.audio.WavData
import com.sautibridge.app.model.AudioOutputDevice
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.math.sqrt

actual fun createPlatformHttpClient(): HttpClient = HttpClient(OkHttp)

actual fun currentEpochMs(): Long = System.currentTimeMillis()

actual class PlatformStorage(
    private val context: Context,
) {
    private val baseDir: File = File(context.filesDir, "sautibridge").apply { mkdirs() }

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

actual class PlatformAudioController(
    private val context: Context,
    private val permissionRequester: ((Boolean) -> Unit) -> Unit,
) {
    private val _micLevel = MutableStateFlow(0f)
    actual val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

    private val _playbackProgress = MutableStateFlow(0f)
    actual val playbackProgress: StateFlow<Float> = _playbackProgress.asStateFlow()

    private val isRecordingFlag = AtomicBoolean(false)
    private var audioRecord: AudioRecord? = null
    private var recordingThread: Thread? = null
    private var recordedStream: ByteArrayOutputStream? = null

    private val isPlayingFlag = AtomicBoolean(false)
    private var activeTrack: AudioTrack? = null

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
                ttsReady = true
            }
        }
    }

    actual fun hasRecordPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    actual fun requestRecordPermission(onResult: (Boolean) -> Unit) {
        permissionRequester(onResult)
    }

    actual fun isDesktopPlatform(): Boolean = false

    @SuppressLint("MissingPermission")
    actual fun startRecording(): Result<Unit> = runCatching {
        check(hasRecordPermission()) { "Microphone permission is required." }
        check(!isRecordingFlag.get()) { "Already recording." }

        val minBuf = AudioRecord.getMinBufferSize(
            RECORD_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            RECORD_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2,
        )
        check(recorder.state == AudioRecord.STATE_INITIALIZED) {
            "Microphone failed to initialize on this device."
        }

        val out = ByteArrayOutputStream()
        audioRecord = recorder
        recordedStream = out
        isRecordingFlag.set(true)
        recorder.startRecording()

        recordingThread = thread(isDaemon = true, name = "SautiBridge-Android-Rec") {
            val buffer = ByteArray(minBuf)
            while (isRecordingFlag.get()) {
                val read = recorder.read(buffer, 0, buffer.size)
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
        audioRecord?.let {
            runCatching { it.stop() }
            runCatching { it.release() }
        }
        recordingThread?.join(500)
        val rawBytes = recordedStream?.toByteArray() ?: ByteArray(0)
        audioRecord = null
        recordingThread = null
        recordedStream = null
        _micLevel.value = 0f

        val sampleCount = rawBytes.size / 2
        val samples = ShortArray(sampleCount) { i ->
            val lo = rawBytes[i * 2].toInt() and 0xFF
            val hi = rawBytes[i * 2 + 1].toInt()
            ((hi shl 8) or lo).toShort()
        }
        WavData(sampleRate = RECORD_SAMPLE_RATE, samples = samples)
    }

    actual fun listOutputDevices(): List<AudioOutputDevice> {
        val list = mutableListOf(
            AudioOutputDevice(id = "speaker", name = "Phone Speaker", isVirtualMicCandidate = false),
            AudioOutputDevice(id = "voice_comm", name = "Headset / Earpiece", isVirtualMicCandidate = false),
        )
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audioManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            outputs.filter { it.productName != null }.distinctBy { it.productName.toString() }.forEach { dev ->
                val label = dev.productName.toString().trim()
                if (label.isNotEmpty() && list.none { it.name == label }) {
                    list += AudioOutputDevice(id = "dev_${dev.id}", name = label, isVirtualMicCandidate = false)
                }
            }
        }
        return list
    }

    actual fun playWav(
        wavBytes: ByteArray,
        outputDeviceId: String?,
        onComplete: () -> Unit,
    ): Result<Unit> = runCatching {
        stopPlayback()
        val wav = WavCodec.decodeWav(wavBytes)
        if (wav.samples.isEmpty()) {
            onComplete()
            return@runCatching
        }

        val usage = if (outputDeviceId == "voice_comm") {
            AudioAttributes.USAGE_VOICE_COMMUNICATION
        } else {
            AudioAttributes.USAGE_MEDIA
        }

        val minBuf = AudioTrack.getMinBufferSize(
            wav.sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(wav.sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        activeTrack = track
        isPlayingFlag.set(true)
        _playbackProgress.value = 0f
        track.play()

        thread(isDaemon = true, name = "SautiBridge-Android-Play") {
            try {
                var offset = 0
                val total = wav.samples.size.coerceAtLeast(1)
                val chunkShorts = 2048
                while (isPlayingFlag.get() && offset < wav.samples.size) {
                    val count = minOf(chunkShorts, wav.samples.size - offset)
                    val written = track.write(wav.samples, offset, count)
                    if (written <= 0) break
                    offset += written
                    _playbackProgress.value = (offset.toFloat() / total).coerceIn(0f, 1f)
                }
                if (isPlayingFlag.get()) {
                    track.stop()
                    _playbackProgress.value = 1f
                }
            } catch (_: Throwable) {
                // Playback ended cleanly.
            } finally {
                runCatching { track.release() }
                activeTrack = null
                isPlayingFlag.set(false)
                _playbackProgress.value = 0f
                onComplete()
            }
        }
    }

    actual fun stopPlayback() {
        isPlayingFlag.set(false)
        activeTrack?.let { track ->
            runCatching { track.pause() }
            runCatching { track.flush() }
            runCatching { track.release() }
        }
        activeTrack = null
        _playbackProgress.value = 0f
        tts?.stop()
    }

    actual fun speakFallbackTts(
        text: String,
        outputDeviceId: String?,
        onComplete: () -> Unit,
    ): Result<Unit> = runCatching {
        val engine = tts
        check(engine != null && ttsReady) { "Device voice is warming up — try again in a second." }
        val utteranceId = "sauti_${System.currentTimeMillis()}"
        engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) {
                    if (id == utteranceId) onComplete()
                }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    if (id == utteranceId) onComplete()
                }
            },
        )
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    actual fun synthesizeLocalTtsWav(text: String): Result<WavData> = runCatching {
        val engine = tts
        check(engine != null && ttsReady) { "Device voice is still initializing." }
        val outFile = File(context.cacheDir, "sauti_tts_${System.currentTimeMillis()}.wav")
        val latch = CountDownLatch(1)
        val utteranceId = "sauti_file_${System.currentTimeMillis()}"
        var succeeded = false
        engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) {
                    if (id == utteranceId) {
                        succeeded = true
                        latch.countDown()
                    }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    if (id == utteranceId) latch.countDown()
                }
            },
        )
        try {
            engine.synthesizeToFile(text, null, outFile, utteranceId)
            latch.await(10, TimeUnit.SECONDS)
            check(succeeded && outFile.exists() && outFile.length() > 44) {
                "Could not render voice audio on device."
            }
            WavCodec.decodeWav(outFile.readBytes())
        } finally {
            outFile.delete()
        }
    }

    actual fun shareAudio(fileName: String, wavBytes: ByteArray): ShareResult {
        return runCatching {
            val sharedDir = File(context.cacheDir, "shared_audio").apply { mkdirs() }
            val file = File(sharedDir, fileName)
            file.writeBytes(wavBytes)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "audio/wav"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Share voice note").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            ShareResult(
                success = true,
                message = "Choose WhatsApp, Telegram, or any app to send.",
            )
        }.getOrElse { err ->
            ShareResult(success = false, message = err.message ?: "Unable to share audio file.")
        }
    }

    fun release() {
        stopPlayback()
        tts?.shutdown()
        tts = null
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
        return (rms * 5.5f).coerceIn(0f, 1f)
    }

    private companion object {
        const val RECORD_SAMPLE_RATE = 16_000
    }
}
