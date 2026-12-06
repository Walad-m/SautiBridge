package com.sautibridge.app.data

import com.sautibridge.app.model.AppSettings
import com.sautibridge.app.model.AudioClip
import com.sautibridge.app.model.PhraseCategory
import com.sautibridge.app.model.QuickPhrase
import com.sautibridge.app.model.VoiceSource
import com.sautibridge.app.platform.PlatformStorage
import com.sautibridge.app.platform.currentEpochMs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Persists and manages the user's personal voice sample, saved voice clips,
 * call phrases, and preferences locally on-device.
 */
class VoiceBankRepository(
    private val storage: PlatformStorage,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    private val _clips = MutableStateFlow<List<AudioClip>>(emptyList())
    val clips: StateFlow<List<AudioClip>> = _clips.asStateFlow()

    private val _phrases = MutableStateFlow<List<QuickPhrase>>(emptyList())
    val phrases: StateFlow<List<QuickPhrase>> = _phrases.asStateFlow()

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    init {
        loadAll()
    }

    fun loadAll() {
        val savedSettings = storage.readText(SETTINGS_FILE)?.let { raw ->
            runCatching { json.decodeFromString<AppSettings>(raw) }.getOrNull()
        }
        _settings.value = savedSettings ?: AppSettings()

        val savedClips = storage.readText(CLIPS_FILE)?.let { raw ->
            runCatching { json.decodeFromString<List<AudioClip>>(raw) }.getOrNull()
        }
        _clips.value = (savedClips ?: emptyList()).filterNot { it.source == VoiceSource.DEMO_SAMPLE }

        val savedPhrases = storage.readText(PHRASES_FILE)?.let { raw ->
            runCatching { json.decodeFromString<List<QuickPhrase>>(raw) }.getOrNull()
        }
        if (savedPhrases == null) {
            _phrases.value = defaultPhrases()
            persistPhrases()
        } else {
            _phrases.value = savedPhrases
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        _settings.value = transform(_settings.value)
        storage.writeText(SETTINGS_FILE, json.encodeToString(_settings.value))
    }

    fun savePersonalVoiceSample(wavBytes: ByteArray, transcript: String) {
        storage.writeBytes(PERSONAL_SAMPLE_FILE, wavBytes)
        updateSettings { current ->
            current.copy(
                voiceProfile = current.voiceProfile.copy(
                    personalSampleFile = PERSONAL_SAMPLE_FILE,
                    personalSampleTranscript = transcript.ifBlank { current.voiceProfile.personalSampleTranscript },
                ),
            )
        }
    }

    fun loadPersonalVoiceSample(): ByteArray? {
        val fileName = _settings.value.voiceProfile.personalSampleFile.ifBlank { return null }
        return storage.readBytes(fileName)
    }

    fun saveClip(
        title: String,
        transcript: String,
        wavBytes: ByteArray,
        durationMs: Long,
        sampleRate: Int,
        source: VoiceSource,
        pinToCallDeck: Boolean = false,
    ): AudioClip {
        val now = currentEpochMs()
        val id = "clip_$now"
        val fileName = "$id.wav"
        storage.writeBytes(fileName, wavBytes)

        val clip = AudioClip(
            id = id,
            title = title.trim().ifEmpty { "Voice Note" },
            transcript = transcript.trim(),
            fileName = fileName,
            durationMs = durationMs,
            sampleRate = sampleRate,
            source = source,
            createdAtEpochMs = now,
            isPinnedToCallDeck = pinToCallDeck,
        )
        _clips.value = listOf(clip) + _clips.value
        persistClips()

        if (pinToCallDeck) {
            addPhrase(
                label = clip.title,
                spokenText = clip.transcript.ifEmpty { clip.title },
                category = PhraseCategory.CUSTOM,
                linkedClipId = clip.id,
            )
        }
        return clip
    }

    fun loadClipBytes(clip: AudioClip): ByteArray? = storage.readBytes(clip.fileName)

    fun deleteClip(clipId: String) {
        val target = _clips.value.firstOrNull { it.id == clipId } ?: return
        storage.deleteFile(target.fileName)
        _clips.value = _clips.value.filterNot { it.id == clipId }
        persistClips()

        _phrases.value = _phrases.value.map { phrase ->
            if (phrase.linkedClipId == clipId) phrase.copy(linkedClipId = null) else phrase
        }
        persistPhrases()
    }

    fun toggleClipPinned(clipId: String) {
        _clips.value = _clips.value.map { clip ->
            if (clip.id == clipId) clip.copy(isPinnedToCallDeck = !clip.isPinnedToCallDeck) else clip
        }
        persistClips()
    }

    fun addPhrase(
        label: String,
        spokenText: String,
        category: PhraseCategory,
        linkedClipId: String? = null,
    ): QuickPhrase {
        val nextDigit = (1..9).firstOrNull { d -> _phrases.value.none { it.hotkeyDigit == d } }
        val phrase = QuickPhrase(
            id = "phrase_${currentEpochMs()}",
            label = label.trim().ifEmpty { spokenText.take(24) },
            spokenText = spokenText.trim(),
            category = category,
            hotkeyDigit = nextDigit,
            linkedClipId = linkedClipId,
        )
        _phrases.value = _phrases.value + phrase
        persistPhrases()
        return phrase
    }

    fun linkClipToPhrase(phraseId: String, clipId: String?) {
        _phrases.value = _phrases.value.map { phrase ->
            if (phrase.id == phraseId) phrase.copy(linkedClipId = clipId) else phrase
        }
        persistPhrases()
    }

    fun deletePhrase(phraseId: String) {
        _phrases.value = _phrases.value.filterNot { it.id == phraseId }
        persistPhrases()
    }

    private fun persistClips() {
        storage.writeText(CLIPS_FILE, json.encodeToString(_clips.value))
    }

    private fun persistPhrases() {
        storage.writeText(PHRASES_FILE, json.encodeToString(_phrases.value))
    }

    private fun defaultPhrases(): List<QuickPhrase> = listOf(
        QuickPhrase(
            id = "p_greeting",
            label = "Hello, good day",
            spokenText = "Hello, good afternoon. Thank you for taking my call.",
            category = PhraseCategory.GREETING,
            hotkeyDigit = 1,
        ),
        QuickPhrase(
            id = "p_hear_you",
            label = "Yes, I hear you",
            spokenText = "Yes, I can hear you clearly.",
            category = PhraseCategory.CALL_CONTROL,
            hotkeyDigit = 2,
        ),
        QuickPhrase(
            id = "p_one_moment",
            label = "One moment please",
            spokenText = "One moment please, let me check that detail right now.",
            category = PhraseCategory.CALL_CONTROL,
            hotkeyDigit = 3,
        ),
        QuickPhrase(
            id = "p_name_intro",
            label = "Introduce myself",
            spokenText = "Hello, I'm calling to follow up on my earlier request.",
            category = PhraseCategory.INTRODUCTION,
            hotkeyDigit = 4,
        ),
        QuickPhrase(
            id = "p_confirm_time",
            label = "Confirm appointment",
            spokenText = "I'm calling to confirm our appointment time and next steps.",
            category = PhraseCategory.CUSTOM,
            hotkeyDigit = 5,
        ),
        QuickPhrase(
            id = "p_send_text",
            label = "Sending details on chat",
            spokenText = "I'll send the reference number over in text so you have it accurately.",
            category = PhraseCategory.CALL_CONTROL,
            hotkeyDigit = 6,
        ),
    )

    private companion object {
        const val SETTINGS_FILE = "settings.json"
        const val CLIPS_FILE = "clips.json"
        const val PHRASES_FILE = "phrases.json"
        const val PERSONAL_SAMPLE_FILE = "my_voice_reference.wav"
    }
}
