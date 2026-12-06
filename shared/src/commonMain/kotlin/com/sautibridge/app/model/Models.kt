package com.sautibridge.app.model

import kotlinx.serialization.Serializable

/**
 * Origin of an audio clip stored in the user's personal voice bank.
 */
@Serializable
enum class VoiceSource {
    RECORDED_CLEANED,
    GEMINI_TTS,
    DEMO_SAMPLE,
}

/**
 * Category for quick-tap call deck phrases.
 */
@Serializable
enum class PhraseCategory(val label: String) {
    GREETING("Greetings"),
    CALL_CONTROL("Buy Time"),
    INTRODUCTION("My Details"),
    CUSTOM("Custom"),
}

/**
 * Represents a segment in milliseconds, e.g., a detected speech block or false start.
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
 * Summary metrics and downsampled waveforms produced when cleaning a recording.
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
 * A saved audio clip inside the user's personal Voice Bank.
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
 * A quick-tap phrase tile for live calls (linked to either a real-voice clip or TTS playback).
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
 * Regional accent, pace, and Gemini voice preferences to match the speaker's identity over time.
 */
@Serializable
data class VoiceProfile(
    val speakerName: String = "My Voice",
    val accentStyle: String = "Warm West African English, clear and natural cadence",
    val speakingPace: String = "Calm, steady conversational pace",
    val geminiVoiceName: String = "Orus",
    val replicatedVoiceId: String = "",
)

/**
 * Optional Gemini analysis of a recorded take for false starts and clean phrasing.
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
 * Represents an audio playback device (e.g., speakers or a Virtual Mic cable on Desktop).
 */
@Serializable
data class AudioOutputDevice(
    val id: String,
    val name: String,
    val isVirtualMicCandidate: Boolean = false,
)

/**
 * Persistent application settings saved locally on each platform.
 */
@Serializable
data class AppSettings(
    val geminiApiKey: String = "",
    val preferredOutputDeviceId: String = "",
    val voiceProfile: VoiceProfile = VoiceProfile(),
    val cleaningSettings: CleaningSettings = CleaningSettings(),
    val autoPlayGeneratedCallLines: Boolean = true,
)

/**
 * Preset cultural and regional accent profiles for Gemini TTS styling.
 */
object AccentPresets {
    val presets: List<Pair<String, String>> = listOf(
        "Nigerian / West African" to "Warm, articulate West African English cadence, natural and unhurried",
        "Kenyan / East African" to "Clear, poised East African English accent, warm and steady tone",
        "South African" to "Natural South African English inflection, confident and calm",
        "Ghanaian English" to "Gentle, clear Ghanaian English tone with measured rhythm",
        "French-Accented English" to "Clear Francophone-accented English, warm and deliberate",
        "Neutral Global" to "Natural, conversational neutral English with calm pacing",
    )

    val geminiVoices: List<Pair<String, String>> = listOf(
        "Orus" to "Warm, grounded baritone",
        "Kore" to "Clear, composed alto",
        "Puck" to "Bright, conversational",
        "Fenrir" to "Steady, resonant",
        "Aoede" to "Smooth, expressive",
        "Charon" to "Deep, calm",
    )
}
