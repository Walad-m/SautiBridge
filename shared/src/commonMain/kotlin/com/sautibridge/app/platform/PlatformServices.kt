package com.sautibridge.app.platform

import com.sautibridge.app.audio.WavData
import com.sautibridge.app.model.AudioOutputDevice
import io.ktor.client.HttpClient
import kotlinx.coroutines.flow.StateFlow

/**
 * Outcome returned after sharing or exporting a cleaned audio file on the host platform.
 */
data class ShareResult(
    val success: Boolean,
    val message: String,
)

/**
 * Creates a platform-appropriate lightweight Ktor HTTP client engine (`CIO` on Desktop, `OkHttp` on Android).
 */
expect fun createPlatformHttpClient(): HttpClient

/**
 * Current wall-clock epoch time in milliseconds.
 */
expect fun currentEpochMs(): Long

/**
 * Platform-specific audio capture, live amplitude telemetry, playback, and sharing bridge.
 */
expect class PlatformAudioController {
    val micLevel: StateFlow<Float>
    val playbackProgress: StateFlow<Float>

    fun hasRecordPermission(): Boolean
    fun requestRecordPermission(onResult: (Boolean) -> Unit)
    fun startRecording(): Result<Unit>
    fun stopRecording(): Result<WavData>
    fun listOutputDevices(): List<AudioOutputDevice>
    fun playWav(wavBytes: ByteArray, outputDeviceId: String?, onComplete: () -> Unit = {}): Result<Unit>
    fun stopPlayback()
    fun speakFallbackTts(text: String, outputDeviceId: String?, onComplete: () -> Unit = {}): Result<Unit>
    fun synthesizeLocalTtsWav(text: String): Result<WavData>
    fun shareAudio(fileName: String, wavBytes: ByteArray): ShareResult
    fun isDesktopPlatform(): Boolean
}

/**
 * Lightweight local file persistence for Voice Library clips, phrases, and user preferences.
 */
expect class PlatformStorage {
    fun readText(fileName: String): String?
    fun writeText(fileName: String, content: String)
    fun readBytes(fileName: String): ByteArray?
    fun writeBytes(fileName: String, bytes: ByteArray)
    fun deleteFile(fileName: String)
}
