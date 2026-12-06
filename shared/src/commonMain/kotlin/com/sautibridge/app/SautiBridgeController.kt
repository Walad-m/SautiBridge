package com.sautibridge.app

import com.sautibridge.app.ai.FishAudioClient
import com.sautibridge.app.ai.GeminiClient
import com.sautibridge.app.audio.CleanResult
import com.sautibridge.app.audio.SpeechBlockCleaner
import com.sautibridge.app.audio.WavCodec
import com.sautibridge.app.audio.WavData
import com.sautibridge.app.data.VoiceBankRepository
import com.sautibridge.app.model.AppSettings
import com.sautibridge.app.model.AudioClip
import com.sautibridge.app.model.AudioOutputDevice
import com.sautibridge.app.model.CleaningSettings
import com.sautibridge.app.model.PhraseCategory
import com.sautibridge.app.model.QuickPhrase
import com.sautibridge.app.model.TakeAnalysis
import com.sautibridge.app.model.VoiceProfile
import com.sautibridge.app.model.VoiceSource
import com.sautibridge.app.platform.PlatformAudioController
import com.sautibridge.app.platform.PlatformStorage
import com.sautibridge.app.platform.createPlatformHttpClient
import com.sautibridge.app.platform.currentEpochMs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppTab(val title: String) {
    VOICE_NOTES("Voice Notes"),
    CALLS("Calls"),
    MY_VOICE("My Voice"),
}

enum class RecordingTarget {
    NONE,
    VOICE_NOTE,
    PERSONAL_SAMPLE,
    CALL_WHISPER,
    PHRASE_TILE,
}

data class SautiUiState(
    val activeTab: AppTab = AppTab.VOICE_NOTES,
    val isRecording: Boolean = false,
    val recordingTarget: RecordingTarget = RecordingTarget.NONE,
    val recordingTargetPhraseId: String? = null,
    val recordingElapsedMs: Long = 0L,
    val rawTake: WavData? = null,
    val cleanResult: CleanResult? = null,
    val cleanedWavBytes: ByteArray? = null,
    val playingOriginalPreview: Boolean = false,
    val activeSource: VoiceSource = VoiceSource.RECORDED_CLEANED,
    val draftTitle: String = "",
    val draftTranscript: String = "",
    val takeAnalysis: TakeAnalysis? = null,
    val isRebuildingVoice: Boolean = false,
    val ttsDraftText: String = "",
    val isGeneratingSpeech: Boolean = false,
    val callDeckInput: String = "",
    val isProcessingCallLine: Boolean = false,
    val isSpeaking: Boolean = false,
    val speakingLabel: String = "",
    val outputDevices: List<AudioOutputDevice> = emptyList(),
    val recentCallLines: List<String> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

/**
 * Shared application controller orchestrating live audio capture, block cleanup,
 * zero-shot voice cloning (Fish Audio), Gemini TTS/transcription, and platform playback.
 */
class SautiBridgeController(
    val repository: VoiceBankRepository,
    private val audio: PlatformAudioController,
    private val gemini: GeminiClient,
    private val fishAudio: FishAudioClient,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null

    private val _ui = MutableStateFlow(SautiUiState())
    val ui: StateFlow<SautiUiState> = _ui.asStateFlow()

    val micLevel: StateFlow<Float> = audio.micLevel
    val playbackProgress: StateFlow<Float> = audio.playbackProgress

    private val ttsPhraseCache = mutableMapOf<String, ByteArray>()

    val isDesktop: Boolean
        get() = audio.isDesktopPlatform()

    init {
        refreshOutputDevices()
    }

    fun selectTab(tab: AppTab) {
        _ui.update { it.copy(activeTab = tab, errorMessage = null) }
        if (tab == AppTab.CALLS) {
            refreshOutputDevices()
        }
    }

    fun dismissBanner() {
        _ui.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun refreshOutputDevices() {
        val devices = audio.listOutputDevices()
        val currentPreferred = repository.settings.value.preferredOutputDeviceId
        val selected = when {
            devices.any { it.id == currentPreferred } -> currentPreferred
            devices.any { it.isVirtualMicCandidate } -> devices.first { it.isVirtualMicCandidate }.id
            else -> devices.firstOrNull()?.id.orEmpty()
        }
        if (selected != currentPreferred && selected.isNotEmpty()) {
            repository.updateSettings { it.copy(preferredOutputDeviceId = selected) }
        }
        _ui.update { it.copy(outputDevices = devices) }
    }

    fun selectOutputDevice(deviceId: String) {
        repository.updateSettings { it.copy(preferredOutputDeviceId = deviceId) }
        val name = _ui.value.outputDevices.firstOrNull { it.id == deviceId }?.name ?: "Selected output"
        _ui.update { it.copy(statusMessage = "Audio output set to $name", errorMessage = null) }
    }

    fun activeVoiceEngineLabel(settings: AppSettings): String = when {
        settings.fishAudioApiKey.isNotBlank() &&
            (settings.voiceProfile.fishReferenceId.isNotBlank() || settings.voiceProfile.personalSampleFile.isNotBlank()) ->
            "Your Cloned Voice"
        settings.fishAudioApiKey.isNotBlank() -> "Fish Audio Voice"
        settings.geminiApiKey.isNotBlank() -> "Natural AI Voice"
        else -> "Device Voice"
    }

    // --- Recording Controls ---

    fun toggleStudioRecording() {
        if (_ui.value.isRecording && _ui.value.recordingTarget == RecordingTarget.VOICE_NOTE) {
            finishStudioRecording()
        } else if (!_ui.value.isRecording) {
            beginRecording(RecordingTarget.VOICE_NOTE, null)
        }
    }

    fun toggleCallWhisperRecording() {
        if (_ui.value.isRecording && _ui.value.recordingTarget == RecordingTarget.CALL_WHISPER) {
            finishCallWhisperRecording()
        } else if (!_ui.value.isRecording) {
            beginRecording(RecordingTarget.CALL_WHISPER, null)
        }
    }

    fun togglePersonalSampleRecording() {
        if (_ui.value.isRecording && _ui.value.recordingTarget == RecordingTarget.PERSONAL_SAMPLE) {
            finishPersonalSampleRecording()
        } else if (!_ui.value.isRecording) {
            beginRecording(RecordingTarget.PERSONAL_SAMPLE, null)
        }
    }

    fun togglePhraseVoiceRecording(phraseId: String) {
        if (_ui.value.isRecording &&
            _ui.value.recordingTarget == RecordingTarget.PHRASE_TILE &&
            _ui.value.recordingTargetPhraseId == phraseId
        ) {
            finishPhraseRecording(phraseId)
        } else if (!_ui.value.isRecording) {
            beginRecording(RecordingTarget.PHRASE_TILE, phraseId)
        }
    }

    private fun beginRecording(target: RecordingTarget, phraseId: String?) {
        if (!audio.hasRecordPermission()) {
            audio.requestRecordPermission { granted ->
                if (granted) {
                    startCaptureNow(target, phraseId)
                } else {
                    _ui.update { it.copy(errorMessage = "Please allow microphone access to record your voice.") }
                }
            }
        } else {
            startCaptureNow(target, phraseId)
        }
    }

    private fun startCaptureNow(target: RecordingTarget, phraseId: String?) {
        audio.stopPlayback()
        audio.startRecording()
            .onSuccess {
                val startedAt = currentEpochMs()
                _ui.update {
                    it.copy(
                        isRecording = true,
                        recordingTarget = target,
                        recordingTargetPhraseId = phraseId,
                        recordingElapsedMs = 0L,
                        isSpeaking = false,
                        errorMessage = null,
                        statusMessage = null,
                    )
                }
                timerJob?.cancel()
                timerJob = scope.launch {
                    while (isActive) {
                        delay(100)
                        _ui.update { it.copy(recordingElapsedMs = currentEpochMs() - startedAt) }
                    }
                }
            }
            .onFailure { err ->
                _ui.update {
                    it.copy(
                        isRecording = false,
                        recordingTarget = RecordingTarget.NONE,
                        recordingTargetPhraseId = null,
                        errorMessage = err.message ?: "Could not access microphone.",
                    )
                }
            }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun finishStudioRecording() {
        stopTimer()
        audio.stopRecording()
            .onSuccess { wav ->
                if (wav.durationMs < 250L) {
                    _ui.update {
                        it.copy(
                            isRecording = false,
                            recordingTarget = RecordingTarget.NONE,
                            errorMessage = "Recording was too short. Tap record and speak at your own pace.",
                        )
                    }
                    return
                }
                val settings = repository.settings.value.cleaningSettings
                val result = SpeechBlockCleaner.clean(wav, settings)
                val bytes = WavCodec.encodePcm16Mono(result.cleanedWav.samples, result.cleanedWav.sampleRate)
                _ui.update {
                    it.copy(
                        isRecording = false,
                        recordingTarget = RecordingTarget.NONE,
                        rawTake = wav,
                        cleanResult = result,
                        cleanedWavBytes = bytes,
                        playingOriginalPreview = false,
                        activeSource = VoiceSource.RECORDED_CLEANED,
                        draftTitle = "Voice Note",
                        takeAnalysis = null,
                        statusMessage = buildCleanSummary(result),
                        errorMessage = null,
                    )
                }
            }
            .onFailure { err ->
                _ui.update {
                    it.copy(
                        isRecording = false,
                        recordingTarget = RecordingTarget.NONE,
                        errorMessage = err.message ?: "Recording failed.",
                    )
                }
            }
    }

    private fun finishCallWhisperRecording() {
        stopTimer()
        audio.stopRecording()
            .onSuccess { wav ->
                val settings = repository.settings.value
                val cleaned = SpeechBlockCleaner.clean(wav, settings.cleaningSettings)
                val cleanedBytes = WavCodec.encodePcm16Mono(cleaned.cleanedWav.samples, cleaned.cleanedWav.sampleRate)
                _ui.update {
                    it.copy(
                        isRecording = false,
                        recordingTarget = RecordingTarget.NONE,
                    )
                }
                // If Gemini is available, transcribe whisper/speech and speak fluently; otherwise play cleaned real voice!
                if (settings.geminiApiKey.isNotBlank()) {
                    _ui.update { it.copy(isProcessingCallLine = true) }
                    scope.launch {
                        gemini.analyzeTakeForFalseStarts(cleanedBytes, settings.geminiApiKey)
                            .onSuccess { analysis ->
                                val spoken = analysis.cleanText.ifBlank { analysis.transcript }.trim()
                                _ui.update { it.copy(isProcessingCallLine = false) }
                                if (spoken.isNotEmpty()) {
                                    speakTextToCallDevice(spoken, cacheKey = null, label = spoken)
                                } else {
                                    playBytes(cleanedBytes, "Cleaned voice")
                                }
                            }
                            .onFailure {
                                _ui.update { it.copy(isProcessingCallLine = false) }
                                playBytes(cleanedBytes, "Cleaned voice")
                            }
                    }
                } else {
                    playBytes(cleanedBytes, "Cleaned voice")
                }
            }
            .onFailure { err ->
                _ui.update {
                    it.copy(
                        isRecording = false,
                        recordingTarget = RecordingTarget.NONE,
                        errorMessage = err.message ?: "Recording failed.",
                    )
                }
            }
    }

    private fun finishPersonalSampleRecording() {
        stopTimer()
        audio.stopRecording()
            .onSuccess { wav ->
                val cleaned = SpeechBlockCleaner.clean(wav, repository.settings.value.cleaningSettings)
                val bytes = WavCodec.encodePcm16Mono(cleaned.cleanedWav.samples, cleaned.cleanedWav.sampleRate)
                val transcript = repository.settings.value.voiceProfile.personalSampleTranscript
                repository.savePersonalVoiceSample(bytes, transcript)
                _ui.update {
                    it.copy(
                        isRecording = false,
                        recordingTarget = RecordingTarget.NONE,
                        statusMessage = "Personal voice sample saved (${cleaned.cleanedWav.durationMs / 1000.0}s).",
                        errorMessage = null,
                    )
                }
            }
            .onFailure { err ->
                _ui.update {
                    it.copy(
                        isRecording = false,
                        recordingTarget = RecordingTarget.NONE,
                        errorMessage = err.message ?: "Could not save voice sample.",
                    )
                }
            }
    }

    private fun finishPhraseRecording(phraseId: String) {
        stopTimer()
        audio.stopRecording()
            .onSuccess { wav ->
                val result = SpeechBlockCleaner.clean(wav, repository.settings.value.cleaningSettings)
                val bytes = WavCodec.encodePcm16Mono(result.cleanedWav.samples, result.cleanedWav.sampleRate)
                val phrase = repository.phrases.value.firstOrNull { it.id == phraseId }
                val saved = repository.saveClip(
                    title = phrase?.label ?: "Call Phrase",
                    transcript = phrase?.spokenText.orEmpty(),
                    wavBytes = bytes,
                    durationMs = result.cleanedWav.durationMs,
                    sampleRate = result.cleanedWav.sampleRate,
                    source = VoiceSource.RECORDED_CLEANED,
                    pinToCallDeck = false,
                )
                repository.linkClipToPhrase(phraseId, saved.id)
                _ui.update {
                    it.copy(
                        isRecording = false,
                        recordingTarget = RecordingTarget.NONE,
                        recordingTargetPhraseId = null,
                        statusMessage = "Saved your real voice for \"${saved.title}\".",
                        errorMessage = null,
                    )
                }
            }
            .onFailure { err ->
                _ui.update {
                    it.copy(
                        isRecording = false,
                        recordingTarget = RecordingTarget.NONE,
                        recordingTargetPhraseId = null,
                        errorMessage = err.message ?: "Phrase recording failed.",
                    )
                }
            }
    }

    // --- Voice Notes & Smooth Re-voicing ---

    fun loadAudioTake(
        wav: WavData,
        title: String = "Voice Note",
        transcript: String = "",
    ) {
        val result = SpeechBlockCleaner.clean(wav, repository.settings.value.cleaningSettings)
        val bytes = WavCodec.encodePcm16Mono(result.cleanedWav.samples, result.cleanedWav.sampleRate)
        _ui.update {
            it.copy(
                rawTake = wav,
                cleanResult = result,
                cleanedWavBytes = bytes,
                playingOriginalPreview = false,
                activeSource = VoiceSource.RECORDED_CLEANED,
                draftTitle = title,
                draftTranscript = transcript,
                takeAnalysis = null,
            )
        }
    }

    fun updateCleaningSettings(transform: (CleaningSettings) -> CleaningSettings) {
        repository.updateSettings { it.copy(cleaningSettings = transform(it.cleaningSettings)) }
        recleanCurrentTake()
    }

    private fun recleanCurrentTake() {
        val raw = _ui.value.rawTake ?: return
        val result = SpeechBlockCleaner.clean(raw, repository.settings.value.cleaningSettings)
        val bytes = WavCodec.encodePcm16Mono(result.cleanedWav.samples, result.cleanedWav.sampleRate)
        _ui.update { it.copy(cleanResult = result, cleanedWavBytes = bytes) }
    }

    /**
     * Converts a whispered or stammered recording into fluent natural speech by transcribing
     * intent with Gemini and re-voicing with Fish Audio (cloned voice) or Gemini TTS.
     */
    fun rebuildTakeInSmoothVoice() {
        val raw = _ui.value.rawTake ?: return
        val settings = repository.settings.value
        if (settings.geminiApiKey.isBlank()) {
            _ui.update {
                it.copy(errorMessage = "Add your free Gemini API key in My Voice to turn whispers or blocks into smooth speech.")
            }
            return
        }
        val rawBytes = WavCodec.encodePcm16Mono(raw.samples, raw.sampleRate)
        _ui.update { it.copy(isRebuildingVoice = true, errorMessage = null) }
        scope.launch {
            gemini.analyzeTakeForFalseStarts(rawBytes, settings.geminiApiKey)
                .onSuccess { analysis ->
                    val cleanPhrase = analysis.cleanText.ifBlank { analysis.transcript }.trim()
                    if (cleanPhrase.isEmpty()) {
                        _ui.update {
                            it.copy(
                                isRebuildingVoice = false,
                                errorMessage = "Could not hear clear words — try speaking or whispering slightly closer to the mic.",
                            )
                        }
                        return@onSuccess
                    }
                    synthesizeBestVoice(cleanPhrase)
                        .onSuccess { (wav, source) ->
                            val cleaned = SpeechBlockCleaner.clean(
                                wav,
                                settings.cleaningSettings.copy(minSilenceToTrimMs = 800),
                            )
                            val bytes = WavCodec.encodePcm16Mono(cleaned.cleanedWav.samples, cleaned.cleanedWav.sampleRate)
                            _ui.update {
                                it.copy(
                                    isRebuildingVoice = false,
                                    takeAnalysis = analysis,
                                    cleanResult = cleaned,
                                    cleanedWavBytes = bytes,
                                    activeSource = source,
                                    draftTitle = cleanPhrase.take(28),
                                    draftTranscript = cleanPhrase,
                                    playingOriginalPreview = false,
                                    statusMessage = "Smooth voice note ready to play or share.",
                                )
                            }
                        }
                        .onFailure { err ->
                            _ui.update {
                                it.copy(
                                    isRebuildingVoice = false,
                                    takeAnalysis = analysis,
                                    draftTranscript = cleanPhrase,
                                    errorMessage = err.message ?: "Could not synthesize smooth voice.",
                                )
                            }
                        }
                }
                .onFailure { err ->
                    _ui.update {
                        it.copy(
                            isRebuildingVoice = false,
                            errorMessage = err.message ?: "Could not analyze recording.",
                        )
                    }
                }
        }
    }

    fun updateTtsDraftText(text: String) {
        _ui.update { it.copy(ttsDraftText = text) }
    }

    fun updateDraftTitle(title: String) {
        _ui.update { it.copy(draftTitle = title) }
    }

    fun generateVoiceNoteFromText() {
        val text = _ui.value.ttsDraftText.trim()
        if (text.isEmpty()) {
            _ui.update { it.copy(errorMessage = "Type what you want to say first.") }
            return
        }
        _ui.update { it.copy(isGeneratingSpeech = true, errorMessage = null) }
        scope.launch {
            synthesizeBestVoice(text)
                .onSuccess { (wav, source) ->
                    val cleaned = SpeechBlockCleaner.clean(
                        wav,
                        repository.settings.value.cleaningSettings.copy(minSilenceToTrimMs = 800),
                    )
                    val bytes = WavCodec.encodePcm16Mono(cleaned.cleanedWav.samples, cleaned.cleanedWav.sampleRate)
                    _ui.update {
                        it.copy(
                            isGeneratingSpeech = false,
                            rawTake = wav,
                            cleanResult = cleaned,
                            cleanedWavBytes = bytes,
                            activeSource = source,
                            draftTitle = text.take(28),
                            draftTranscript = text,
                            takeAnalysis = null,
                            playingOriginalPreview = false,
                            statusMessage = "Voice note ready — preview or share to WhatsApp.",
                        )
                    }
                }
                .onFailure { err ->
                    _ui.update {
                        it.copy(
                            isGeneratingSpeech = false,
                            errorMessage = err.message ?: "Could not generate voice note.",
                        )
                    }
                }
        }
    }

    fun togglePreviewMode(playOriginal: Boolean) {
        _ui.update { it.copy(playingOriginalPreview = playOriginal) }
    }

    fun togglePlayCurrentNote() {
        if (_ui.value.isSpeaking) {
            stopPlayback()
            return
        }
        if (_ui.value.playingOriginalPreview) {
            val raw = _ui.value.rawTake ?: return
            playBytes(WavCodec.encodePcm16Mono(raw.samples, raw.sampleRate), "Original")
        } else {
            val bytes = _ui.value.cleanedWavBytes ?: return
            playBytes(bytes, _ui.value.draftTitle.ifBlank { "Voice Note" })
        }
    }

    fun stopPlayback() {
        audio.stopPlayback()
        _ui.update { it.copy(isSpeaking = false, speakingLabel = "") }
    }

    fun saveCurrentTakeToLibrary(pinToCallDeck: Boolean) {
        val bytes = _ui.value.cleanedWavBytes ?: return
        val wav = _ui.value.cleanResult?.cleanedWav ?: return
        val saved = repository.saveClip(
            title = _ui.value.draftTitle.ifBlank { "Voice Note" },
            transcript = _ui.value.draftTranscript,
            wavBytes = bytes,
            durationMs = wav.durationMs,
            sampleRate = wav.sampleRate,
            source = _ui.value.activeSource,
            pinToCallDeck = pinToCallDeck,
        )
        _ui.update {
            it.copy(
                statusMessage = if (pinToCallDeck) {
                    "Saved \"${saved.title}\" and pinned to Calls."
                } else {
                    "Saved \"${saved.title}\" to My Voice."
                },
                errorMessage = null,
            )
        }
    }

    fun shareCurrentTake() {
        val bytes = _ui.value.cleanedWavBytes ?: return
        val safeTitle = _ui.value.draftTitle
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifEmpty { "voice_note" }
        val outcome = audio.shareAudio("$safeTitle.wav", bytes)
        _ui.update {
            if (outcome.success) it.copy(statusMessage = outcome.message, errorMessage = null)
            else it.copy(errorMessage = outcome.message)
        }
    }

    // --- Calls ---

    fun updateCallDeckInput(text: String) {
        _ui.update { it.copy(callDeckInput = text) }
    }

    fun triggerQuickPhrase(phrase: QuickPhrase) {
        val linkedId = phrase.linkedClipId
        if (linkedId != null) {
            val clip = repository.clips.value.firstOrNull { it.id == linkedId }
            val clipBytes = clip?.let { repository.loadClipBytes(it) }
            if (clipBytes != null) {
                playBytes(clipBytes, phrase.label)
                recordRecentCallLine(phrase.spokenText)
                return
            }
        }
        val cachedBytes = ttsPhraseCache[phrase.spokenText]
        if (cachedBytes != null) {
            playBytes(cachedBytes, phrase.label)
            recordRecentCallLine(phrase.spokenText)
            return
        }
        speakTextToCallDevice(phrase.spokenText, cacheKey = phrase.spokenText, label = phrase.label)
    }

    fun handleHotkeyDigit(digit: Int) {
        if (_ui.value.activeTab != AppTab.CALLS) return
        val phrase = repository.phrases.value.firstOrNull { it.hotkeyDigit == digit } ?: return
        triggerQuickPhrase(phrase)
    }

    fun speakCallDeckInput(expandShorthand: Boolean) {
        val rawText = _ui.value.callDeckInput.trim()
        if (rawText.isEmpty()) return
        if (!expandShorthand) {
            _ui.update { it.copy(callDeckInput = "") }
            speakTextToCallDevice(rawText, cacheKey = null, label = rawText)
            return
        }

        val settings = repository.settings.value
        _ui.update { it.copy(isProcessingCallLine = true, errorMessage = null) }
        scope.launch {
            gemini.expandShorthandForCall(rawText, settings.voiceProfile, settings.geminiApiKey)
                .onSuccess { expanded ->
                    _ui.update { it.copy(isProcessingCallLine = false, callDeckInput = "") }
                    speakTextToCallDevice(expanded, cacheKey = null, label = expanded)
                }
                .onFailure { err ->
                    _ui.update {
                        it.copy(
                            isProcessingCallLine = false,
                            errorMessage = err.message ?: "Could not polish phrase.",
                        )
                    }
                }
        }
    }

    fun addCustomQuickPhrase(label: String, spokenText: String, category: PhraseCategory) {
        if (spokenText.isBlank()) return
        repository.addPhrase(label = label, spokenText = spokenText, category = category)
        _ui.update { it.copy(statusMessage = "Added phrase to Calls.", errorMessage = null) }
    }

    // --- My Voice & Library ---

    fun playPersonalVoiceSample() {
        val bytes = repository.loadPersonalVoiceSample()
        if (bytes == null) {
            _ui.update { it.copy(errorMessage = "Record a short 10-second voice sample first.") }
            return
        }
        playBytes(bytes, "My Voice Sample")
    }

    fun auditionMyVoice() {
        val name = repository.settings.value.voiceProfile.speakerName.trim()
        val line = if (name.isNotEmpty()) {
            "Hello, this is $name speaking calmly and clearly."
        } else {
            "Hello, thank you for taking my call. I'm speaking calmly and clearly."
        }
        speakTextToCallDevice(line, cacheKey = null, label = "Voice Preview")
    }

    fun playClip(clip: AudioClip) {
        val bytes = repository.loadClipBytes(clip) ?: return
        playBytes(bytes, clip.title)
    }

    fun shareClip(clip: AudioClip) {
        val bytes = repository.loadClipBytes(clip) ?: return
        val outcome = audio.shareAudio(clip.fileName, bytes)
        _ui.update {
            if (outcome.success) it.copy(statusMessage = outcome.message, errorMessage = null)
            else it.copy(errorMessage = outcome.message)
        }
    }

    fun pinClipToCallDeck(clip: AudioClip) {
        val existing = repository.phrases.value.firstOrNull { it.linkedClipId == clip.id }
        if (existing != null) {
            _ui.update { it.copy(statusMessage = "Already on Calls as \"${existing.label}\".") }
            return
        }
        repository.toggleClipPinned(clip.id)
        repository.addPhrase(
            label = clip.title,
            spokenText = clip.transcript.ifBlank { clip.title },
            category = PhraseCategory.CUSTOM,
            linkedClipId = clip.id,
        )
        _ui.update { it.copy(statusMessage = "Pinned \"${clip.title}\" to Calls.") }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        ttsPhraseCache.clear()
        repository.updateSettings(transform)
    }

    fun updateVoiceProfile(transform: (VoiceProfile) -> VoiceProfile) {
        ttsPhraseCache.clear()
        repository.updateSettings { it.copy(voiceProfile = transform(it.voiceProfile)) }
    }

    // --- Synthesis Priority Router ---

    private suspend fun synthesizeBestVoice(text: String): Result<Pair<WavData, VoiceSource>> {
        val settings = repository.settings.value
        val profile = settings.voiceProfile

        // 1. Fish Audio Zero-Shot Cloned Voice (if API key configured)
        if (settings.fishAudioApiKey.isNotBlank()) {
            val sampleBytes = repository.loadPersonalVoiceSample()
            val fishRes = fishAudio.synthesizeClonedVoice(
                text = text,
                apiKey = settings.fishAudioApiKey,
                referenceAudioWav = sampleBytes,
                referenceTranscript = profile.personalSampleTranscript,
                referenceId = profile.fishReferenceId,
            )
            if (fishRes.isSuccess) {
                return Result.success(fishRes.getOrThrow() to VoiceSource.CLONED_VOICE)
            }
            if (settings.geminiApiKey.isBlank()) {
                return Result.failure(fishRes.exceptionOrNull() ?: IllegalStateException("Fish Audio error"))
            }
        }

        // 2. Gemini Flash TTS with regional cadence styling (if API key configured)
        if (settings.geminiApiKey.isNotBlank()) {
            val geminiRes = gemini.generateSpeech(text, profile, settings.geminiApiKey)
            if (geminiRes.isSuccess) {
                return Result.success(geminiRes.getOrThrow() to VoiceSource.GEMINI_TTS)
            }
            return Result.failure(geminiRes.exceptionOrNull() ?: IllegalStateException("Gemini TTS error"))
        }

        // 3. Offline local OS speech synthesis -> real WAV (works zero-key on Windows & Android!)
        return withContext(Dispatchers.Default) {
            audio.synthesizeLocalTtsWav(text).map { it to VoiceSource.GEMINI_TTS }
        }
    }

    private fun speakTextToCallDevice(text: String, cacheKey: String?, label: String) {
        recordRecentCallLine(text)
        _ui.update { it.copy(isProcessingCallLine = true, errorMessage = null) }
        scope.launch {
            synthesizeBestVoice(text)
                .onSuccess { (wav, _) ->
                    val bytes = WavCodec.encodePcm16Mono(wav.samples, wav.sampleRate)
                    if (cacheKey != null) {
                        ttsPhraseCache[cacheKey] = bytes
                    }
                    _ui.update { it.copy(isProcessingCallLine = false) }
                    playBytes(bytes, label)
                }
                .onFailure {
                    _ui.update { it.copy(isProcessingCallLine = false) }
                    // Final fallback direct TTS playback
                    audio.speakFallbackTts(text, repository.settings.value.preferredOutputDeviceId) {
                        _ui.update { st -> st.copy(isSpeaking = false, speakingLabel = "") }
                    }.onSuccess {
                        _ui.update { st -> st.copy(isSpeaking = true, speakingLabel = label) }
                    }.onFailure { err ->
                        _ui.update { st -> st.copy(errorMessage = err.message ?: "Unable to speak phrase.") }
                    }
                }
        }
    }

    private fun playBytes(wavBytes: ByteArray, label: String) {
        val deviceId = repository.settings.value.preferredOutputDeviceId
        _ui.update { it.copy(isSpeaking = true, speakingLabel = label, errorMessage = null) }
        audio.playWav(wavBytes, deviceId) {
            _ui.update { it.copy(isSpeaking = false, speakingLabel = "") }
        }.onFailure { err ->
            _ui.update {
                it.copy(
                    isSpeaking = false,
                    speakingLabel = "",
                    errorMessage = err.message ?: "Playback failed.",
                )
            }
        }
    }

    private fun recordRecentCallLine(text: String) {
        _ui.update { state ->
            val next = (listOf(text) + state.recentCallLines.filterNot { it == text }).take(5)
            state.copy(recentCallLines = next)
        }
    }

    private fun buildCleanSummary(result: CleanResult): String {
        val stats = result.stats
        val savedSec = (stats.savedMs / 100) / 10.0
        return if (stats.blocksTrimmedCount > 0) {
            "Smoothed ${stats.blocksTrimmedCount} pause(s) — saved ${savedSec}s."
        } else {
            "Recording ready (${(stats.cleanedDurationMs / 100) / 10.0}s)."
        }
    }
}

/**
 * Factory creating a fully wired [SautiBridgeController] without leaking HTTP client internals.
 */
fun createSautiBridgeController(
    storage: PlatformStorage,
    audio: PlatformAudioController,
): SautiBridgeController {
    val httpClient = createPlatformHttpClient()
    val gemini = GeminiClient(httpClient)
    val fishAudio = FishAudioClient(httpClient)
    val repository = VoiceBankRepository(storage)
    return SautiBridgeController(repository, audio, gemini, fishAudio)
}
