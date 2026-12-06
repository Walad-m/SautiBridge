package com.sautibridge.app.model

import kotlinx.serialization.Serializable

/**
 * Origin of an audio clip stored in the user's personal voice library.
 */
@Serializable
enum class VoiceSource {
    RECORDED_CLEANED,
    CLONED_VOICE,
    GEMINI_TTS,
    DEMO_SAMPLE,
}

/**
 * Category for quick-tap call phrases.
 */
@Serializable
enum class PhraseCategory(val label: String) {
    GREETING("Greetings"),
    CALL_CONTROL("Buy Time"),
    INTRODUCTION("My Details"),
    CUSTOM("Custom"),
}

/**
 * Represents a segment in milliseconds (e.g., a trimmed speech block or false start).
 */
@Serializable
data class TimeRangeMs(
    val startMs: Long,
    val endMs: Long,
    val reason: String = "",
)

/**
 * Parameters controlling pure-Kotlin speech-block silence compression and leveling.
 */
@Serializable
data class CleaningSettings(
    val minSilenceToTrimMs: Int = 520,
    val keptPauseMs: Int = 180,
    val paddingAroundSpeechMs: Int = 65,
    val crossfadeMs: Int = 14,
    val sensitivity: Float = 0.55f,
    val normalizeAudio: Boolean = true,
)

/**
 * Summary metrics and downsampled waveforms produced when smoothing a recording.
 */
@Serializable
data class CleaningStats(
    val originalDurationMs: Long,
    val cleanedDurationMs: Long,
    val blocksTrimmedCount: Int,
    val removedRangesMs: List<TimeRangeMs>,
    val waveformBefore: List<Float>,
    val waveformAfter: List<Float>,
) {
    val savedMs: Long
        get() = (originalDurationMs - cleanedDurationMs).coerceAtLeast(0L)
}

/**
 * A saved audio clip inside the user's personal Voice Library.
 */
@Serializable
data class AudioClip(
    val id: String,
    val title: String,
    val transcript: String,
    val fileName: String,
    val durationMs: Long,
    val sampleRate: Int,
    val source: VoiceSource,
    val createdAtEpochMs: Long,
    val isPinnedToCallDeck: Boolean = false,
)

/**
 * A quick-tap phrase tile for calls (linked to either a real-voice clip or synthesized voice).
 */
@Serializable
data class QuickPhrase(
    val id: String,
    val label: String,
    val spokenText: String,
    val category: PhraseCategory,
    val hotkeyDigit: Int? = null,
    val linkedClipId: String? = null,
)

/**
 * Voice identity settings including personal 10s voice sample, regional cadence, and cloning IDs.
 */
@Serializable
data class VoiceProfile(
    val speakerName: String = "",
    val accentStyle: String = "Warm, articulate West African English cadence, natural and unhurried",
    val speakingPace: String = "Calm, steady conversational pace",
    val geminiVoiceName: String = "Orus",
    val fishReferenceId: String = "",
    val personalSampleFile: String = "",
    val personalSampleTranscript: String =
        "Hello, I'm recording my voice calmly today so every call and message sounds clear and natural.",
    val replicatedVoiceId: String = "",
)

/**
 * AI transcription and false-start analysis of a recorded or whispered take.
 */
@Serializable
data class TakeAnalysis(
    val transcript: String,
    val cleanText: String,
    val detectedLanguage: String = "English",
    val suggestedCutRangesMs: List<TimeRangeMs> = emptyList(),
    val notes: String = "",
)

/**
 * Represents an audio playback device (speakers, headset, or virtual microphone cable).
 */
@Serializable
data class AudioOutputDevice(
    val id: String,
    val name: String,
    val isVirtualMicCandidate: Boolean = false,
)

/**
 * Persistent application settings stored locally on the user's device.
 */
@Serializable
data class AppSettings(
    val geminiApiKey: String = "",
    val fishAudioApiKey: String = "",
    val preferredOutputDeviceId: String = "",
    val voiceProfile: VoiceProfile = VoiceProfile(),
    val cleaningSettings: CleaningSettings = CleaningSettings(),
    val autoPlayGeneratedCallLines: Boolean = true,
)

/**
 * Regional and global cadence presets so synthesized speech feels authentically yours.
 */
object AccentPresets {
    val presets: List<Pair<String, String>> = listOf(
        "West African" to "Warm, articulate West African English cadence, natural and unhurried",
        "East African" to "Clear, poised East African English accent, warm and steady tone",
        "South African" to "Natural South African English inflection, confident and calm",
        "Ghanaian" to "Gentle, clear Ghanaian English tone with measured rhythm",
        "Francophone" to "Clear Francophone-accented English, warm and deliberate",
        "Global Neutral" to "Natural, conversational neutral English with calm pacing",
    )

    val geminiVoices: List<Pair<String, String>> = listOf(
        "Orus" to "Warm baritone",
        "Kore" to "Clear alto",
        "Puck" to "Conversational",
        "Fenrir" to "Steady resonant",
        "Aoede" to "Smooth expressive",
        "Charon" to "Deep calm",
    )
}
