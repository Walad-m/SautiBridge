package com.sautibridge.app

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
import com.sautibridge.app.model.TimeRangeMs
import com.sautibridge.app.model.VoiceProfile
import com.sautibridge.app.model.VoiceSource
import com.sautibridge.app.platform.PlatformAudioController
import com.sautibridge.app.platform.PlatformStorage
import com.sautibridge.app.platform.createPlatformHttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab(val title: String) {
    VOICE_STUDIO("Voice Studio"),
    CALL_DECK("Call Deck"),
    VOICE_BANK("Voice Bank"),
    PROFILE("Voice Profile"),
}

data class SautiUiState(
    val activeTab: AppTab = AppTab.VOICE_STUDIO,
    val isRecording: Boolean = false,
    val recordingTargetPhraseId: String? = null,
    val rawTake: WavData? = null,
    val cleanResult: CleanResult? = null,
    val cleanedWavBytes: ByteArray? = null,
    val activeSource: VoiceSource = VoiceSource.RECORDED_CLEANED,
    val draftTitle: String = "",
    val draftTranscript: String = "",
    val takeAnalysis: TakeAnalysis? = null,
    val appliedFalseStartCuts: Boolean = false,
    val isAnalyzingTake: Boolean = false,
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
    val isRegisteringVoiceClone: Boolean = false,
)

/**
 * Shared presentation controller driving all UI screens across Desktop and Android.
 */
class SautiBridgeController(
    val repository: VoiceBankRepository,
    private val audio: PlatformAudioController,
    private val gemini: GeminiClient,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _ui = MutableStateFlow(SautiUiState())
    val ui: StateFlow<SautiUiState> = _ui.asStateFlow()

    // In-memory cache of TTS phrases synthesized during the current session for zero-lag replay.
    private val ttsPhraseCache = mutableMapOf<String, ByteArray>()

    val isDesktop: Boolean
        get() = audio.isDesktopPlatform()

    init {
        refreshOutputDevices()
        // Auto-load the offline demo take once if no recording is loaded yet so Studio isn't blank.
        loadDemoStammeredTake(silentStatus = true)
    }

    fun selectTab(tab: AppTab) {
        _ui.update { it.copy(activeTab = tab, errorMessage = null) }
        if (tab == AppTab.CALL_DECK) {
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
        _ui.update { it.copy(statusMessage = "Call & playback audio routed to: $name", errorMessage = null) }
    }

    fun toggleStudioRecording() {
        if (_ui.value.isRecording) {
            finishStudioRecording()
        } else {
            beginRecording(targetPhraseId = null)
        }
    }

    fun togglePhraseVoiceRecording(phraseId: String) {
        if (_ui.value.isRecording && _ui.value.recordingTargetPhraseId == phraseId) {
            finishPhraseRecording(phraseId)
        } else if (!_ui.value.isRecording) {
            beginRecording(targetPhraseId = phraseId)
        }
    }

    private fun beginRecording(targetPhraseId: String?) {
        if (!audio.hasRecordPermission()) {
            audio.requestRecordPermission { granted ->
                if (granted) {
                    startCaptureNow(targetPhraseId)
                } else {
                    _ui.update { it.copy(errorMessage = "Microphone permission is needed to record your voice.") }
                }
            }
        } else {
            startCaptureNow(targetPhraseId)
        }
    }

    private fun startCaptureNow(targetPhraseId: String?) {
        audio.stopPlayback()
        audio.startRecording()
            .onSuccess {
                _ui.update {
                    it.copy(
                        isRecording = true,
                        recordingTargetPhraseId = targetPhraseId,
                        isSpeaking = false,
                        errorMessage = null,
                        statusMessage = if (targetPhraseId == null) {
                            "Recording... Take all the time you need. Blocks & pauses will be cleaned automatically."
                        } else {
                            "Recording phrase in your real voice... Tap Stop when done."
                        },
                    )
                }
            }
            .onFailure { err ->
                _ui.update {
                    it.copy(
                        isRecording = false,
                        recordingTargetPhraseId = null,
                        errorMessage = err.message ?: "Unable to open microphone.",
                    )
                }
            }
    }

    private fun finishStudioRecording() {
        audio.stopRecording()
            .onSuccess { wav ->
                val settings = repository.settings.value.cleaningSettings
                val result = SpeechBlockCleaner.clean(wav, settings)
                val bytes = WavCodec.encodePcm16Mono(result.cleanedWav.samples, result.cleanedWav.sampleRate)
                _ui.update {
                    it.copy(
                        isRecording = false,
                        recordingTargetPhraseId = null,
                        rawTake = wav,
                        cleanResult = result,
                        cleanedWavBytes = bytes,
                        activeSource = VoiceSource.RECORDED_CLEANED,
                        takeAnalysis = null,
                        appliedFalseStartCuts = false,
                        statusMessage = buildCleanSummary(result),
                        errorMessage = null,
                    )
                }
            }
            .onFailure { err ->
                _ui.update {
                    it.copy(
                        isRecording = false,
                        recordingTargetPhraseId = null,
                        errorMessage = err.message ?: "Recording failed.",
                    )
                }
            }
    }

    private fun finishPhraseRecording(phraseId: String) {
        audio.stopRecording()
            .onSuccess { wav ->
                val settings = repository.settings.value.cleaningSettings
                val result = SpeechBlockCleaner.clean(wav, settings)
                val bytes = WavCodec.encodePcm16Mono(result.cleanedWav.samples, result.cleanedWav.sampleRate)
                val phrase = repository.phrases.value.firstOrNull { it.id == phraseId }
                val saved = repository.saveClip(
                    title = phrase?.label ?: "Quick Call Clip",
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
                        recordingTargetPhraseId = null,
                        statusMessage = "Saved your real voice for \"${saved.title}\" (${saved.durationMs} ms).",
                        errorMessage = null,
                    )
                }
            }
            .onFailure { err ->
                _ui.update {
                    it.copy(
                        isRecording = false,
                        recordingTargetPhraseId = null,
                        errorMessage = err.message ?: "Phrase recording failed.",
                    )
                }
            }
    }

    fun loadDemoStammeredTake(silentStatus: Boolean = false) {
        val wav = WavCodec.generateDemoStammeredTake()
        val settings = repository.settings.value.cleaningSettings
        val result = SpeechBlockCleaner.clean(wav, settings)
        val bytes = WavCodec.encodePcm16Mono(result.cleanedWav.samples, result.cleanedWav.sampleRate)
        _ui.update {
            it.copy(
                rawTake = wav,
                cleanResult = result,
                cleanedWavBytes = bytes,
                activeSource = VoiceSource.DEMO_SAMPLE,
                draftTitle = "Demo Greeting Take",
                draftTranscript = "Good morning, my name is Chidi, calling about the meeting.",
                takeAnalysis = null,
                appliedFalseStartCuts = false,
                statusMessage = if (silentStatus) null else buildCleanSummary(result),
                errorMessage = null,
            )
        }
    }

    fun updateCleaningSettings(transform: (CleaningSettings) -> CleaningSettings) {
        repository.updateSettings { it.copy(cleaningSettings = transform(it.cleaningSettings)) }
        recleanCurrentTake()
    }

    fun recleanCurrentTake(customCuts: List<TimeRangeMs>? = null) {
        val raw = _ui.value.rawTake ?: return
        val settings = repository.settings.value.cleaningSettings
        val cuts = customCuts ?: if (_ui.value.appliedFalseStartCuts) {
            _ui.value.takeAnalysis?.suggestedCutRangesMs.orEmpty()
        } else {
            emptyList()
        }
        val result = SpeechBlockCleaner.clean(raw, settings, cuts)
        val bytes = WavCodec.encodePcm16Mono(result.cleanedWav.samples, result.cleanedWav.sampleRate)
        _ui.update {
            it.copy(
                cleanResult = result,
                cleanedWavBytes = bytes,
            )
        }
    }

    fun analyzeTakeWithGemini() {
        val raw = _ui.value.rawTake ?: return
        val apiKey = repository.settings.value.geminiApiKey
        if (apiKey.isBlank()) {
            _ui.update {
                it.copy(
                    errorMessage = "Enter a Gemini API key in Voice Profile to run AI false-start detection. " +
                        "Offline block-silence cleanup is already active.",
                )
            }
            return
        }
        val rawBytes = WavCodec.encodePcm16Mono(raw.samples, raw.sampleRate)
        _ui.update { it.copy(isAnalyzingTake = true, errorMessage = null) }
        scope.launch {
            gemini.analyzeTakeForFalseStarts(rawBytes, apiKey)
                .onSuccess { analysis ->
                    _ui.update {
                        it.copy(
                            isAnalyzingTake = false,
                            takeAnalysis = analysis,
                            draftTranscript = analysis.cleanText.ifBlank { analysis.transcript },
                            statusMessage = if (analysis.suggestedCutRangesMs.isNotEmpty()) {
                                "Gemini found ${analysis.suggestedCutRangesMs.size} false-start segment(s) you can trim."
                            } else {
                                "Transcript ready (${analysis.detectedLanguage})."
                            },
                        )
                    }
                }
                .onFailure { err ->
                    _ui.update {
                        it.copy(
                            isAnalyzingTake = false,
                            errorMessage = err.message ?: "Gemini analysis failed.",
                        )
                    }
                }
        }
    }

    fun toggleApplyFalseStartCuts() {
        val next = !_ui.value.appliedFalseStartCuts
        _ui.update { it.copy(appliedFalseStartCuts = next) }
        recleanCurrentTake()
    }

    fun updateTtsDraftText(text: String) {
        _ui.update { it.copy(ttsDraftText = text) }
    }

    fun updateDraftMetadata(title: String, transcript: String) {
        _ui.update { it.copy(draftTitle = title, draftTranscript = transcript) }
    }

    fun generateVoiceNoteFromText() {
        val text = _ui.value.ttsDraftText.trim()
        if (text.isEmpty()) {
            _ui.update { it.copy(errorMessage = "Type what you want the voice note to say first.") }
            return
        }
        val settings = repository.settings.value
        if (settings.geminiApiKey.isBlank()) {
            // Zero-key fallback: speak via OS TTS so user still gets immediate feedback.
            audio.speakFallbackTts(text, settings.preferredOutputDeviceId)
                .onSuccess {
                    _ui.update {
                        it.copy(
                            statusMessage = "Offline preview via device TTS. Add a Gemini API key in Voice Profile to generate shareable natural .wav voice notes.",
                            errorMessage = null,
                        )
                    }
                }
                .onFailure { err ->
                    _ui.update { it.copy(errorMessage = err.message) }
                }
            return
        }

        _ui.update { it.copy(isGeneratingSpeech = true, errorMessage = null) }
        scope.launch {
            gemini.generateSpeech(text, settings.voiceProfile, settings.geminiApiKey)
                .onSuccess { wav ->
                    val cleaned = SpeechBlockCleaner.clean(
                        wav,
                        settings.cleaningSettings.copy(minSilenceToTrimMs = 700, normalizeAudio = true),
                    )
                    val bytes = WavCodec.encodePcm16Mono(cleaned.cleanedWav.samples, cleaned.cleanedWav.sampleRate)
                    _ui.update {
                        it.copy(
                            isGeneratingSpeech = false,
                            rawTake = wav,
                            cleanResult = cleaned,
                            cleanedWavBytes = bytes,
                            activeSource = VoiceSource.GEMINI_TTS,
                            draftTitle = text.take(28),
                            draftTranscript = text,
                            takeAnalysis = null,
                            appliedFalseStartCuts = false,
                            statusMessage = "Generated voice note (${cleaned.cleanedWav.durationMs} ms). Ready to play or share to WhatsApp!",
                        )
                    }
                }
                .onFailure { err ->
                    _ui.update {
                        it.copy(
                            isGeneratingSpeech = false,
                            errorMessage = err.message ?: "Voice generation failed.",
                        )
                    }
                }
        }
    }

    fun playRawTake() {
        val raw = _ui.value.rawTake ?: return
        playBytes(WavCodec.encodePcm16Mono(raw.samples, raw.sampleRate), "Original take")
    }

    fun playCleanedTake() {
        val bytes = _ui.value.cleanedWavBytes ?: return
        playBytes(bytes, "Cleaned take")
    }

    fun stopPlayback() {
        audio.stopPlayback()
        _ui.update { it.copy(isSpeaking = false, speakingLabel = "") }
    }

    fun saveCurrentTakeToVoiceBank(pinToCallDeck: Boolean) {
        val bytes = _ui.value.cleanedWavBytes ?: return
        val wav = _ui.value.cleanResult?.cleanedWav ?: return
        val saved = repository.saveClip(
            title = _ui.value.draftTitle.ifBlank { "Voice Note ${wav.durationMs / 1000}s" },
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
                    "Saved \"${saved.title}\" to Voice Bank & pinned to Call Deck!"
                } else {
                    "Saved \"${saved.title}\" to Voice Bank."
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
            .ifEmpty { "sautibridge_voice_note" }
        val outcome = audio.shareAudio("$safeTitle.wav", bytes)
        _ui.update {
            if (outcome.success) {
                it.copy(statusMessage = outcome.message, errorMessage = null)
            } else {
                it.copy(errorMessage = outcome.message)
            }
        }
    }

    fun updateCallDeckInput(text: String) {
        _ui.update { it.copy(callDeckInput = text) }
    }

    fun triggerQuickPhrase(phrase: QuickPhrase) {
        val linkedId = phrase.linkedClipId
        if (linkedId != null) {
            val clip = repository.clips.value.firstOrNull { it.id == linkedId }
            val clipBytes = clip?.let { repository.loadClipBytes(it) }
            if (clipBytes != null) {
                playBytes(clipBytes, "Real voice: ${phrase.label}")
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
        if (_ui.value.activeTab != AppTab.CALL_DECK) return
        val phrase = repository.phrases.value.firstOrNull { it.hotkeyDigit == digit } ?: return
        triggerQuickPhrase(phrase)
    }

    fun speakCallDeckInput(expandShorthand: Boolean) {
        val rawText = _ui.value.callDeckInput.trim()
        if (rawText.isEmpty()) return

        val settings = repository.settings.value
        if (!expandShorthand) {
            _ui.update { it.copy(callDeckInput = "") }
            speakTextToCallDevice(rawText, cacheKey = null, label = rawText)
            return
        }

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
                            errorMessage = err.message ?: "Could not expand call note.",
                        )
                    }
                }
        }
    }

    private fun speakTextToCallDevice(text: String, cacheKey: String?, label: String) {
        val settings = repository.settings.value
        recordRecentCallLine(text)

        if (settings.geminiApiKey.isBlank()) {
            _ui.update { it.copy(isSpeaking = true, speakingLabel = label, errorMessage = null) }
            audio.speakFallbackTts(text, settings.preferredOutputDeviceId) {
                _ui.update { it.copy(isSpeaking = false, speakingLabel = "") }
            }.onFailure { err ->
                _ui.update {
                    it.copy(
                        isSpeaking = false,
                        speakingLabel = "",
                        errorMessage = err.message ?: "Device TTS unavailable.",
                    )
                }
            }
            return
        }

        _ui.update { it.copy(isProcessingCallLine = true, errorMessage = null) }
        scope.launch {
            gemini.generateSpeech(text, settings.voiceProfile, settings.geminiApiKey)
                .onSuccess { wav ->
                    val bytes = WavCodec.encodePcm16Mono(wav.samples, wav.sampleRate)
                    if (cacheKey != null) {
                        ttsPhraseCache[cacheKey] = bytes
                    }
                    _ui.update { it.copy(isProcessingCallLine = false) }
                    playBytes(bytes, label)
                }
                .onFailure { err ->
                    _ui.update {
                        it.copy(
                            isProcessingCallLine = false,
                            errorMessage = err.message ?: "Call TTS failed.",
                        )
                    }
                }
        }
    }

    fun addCustomQuickPhrase(label: String, spokenText: String, category: PhraseCategory) {
        if (spokenText.isBlank()) return
        repository.addPhrase(label = label, spokenText = spokenText, category = category)
        _ui.update { it.copy(statusMessage = "Added phrase to Call Deck.", errorMessage = null) }
    }

    fun playClip(clip: AudioClip) {
        val bytes = repository.loadClipBytes(clip)
        if (bytes == null) {
            _ui.update { it.copy(errorMessage = "Audio file missing for ${clip.title}") }
            return
        }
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
            _ui.update { it.copy(statusMessage = "Already linked to Call Deck tile \"${existing.label}\".") }
            return
        }
        repository.toggleClipPinned(clip.id)
        repository.addPhrase(
            label = clip.title,
            spokenText = clip.transcript.ifBlank { clip.title },
            category = PhraseCategory.CUSTOM,
            linkedClipId = clip.id,
        )
        _ui.update { it.copy(statusMessage = "Pinned \"${clip.title}\" (real voice) to Call Deck!") }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        ttsPhraseCache.clear()
        repository.updateSettings(transform)
    }

    fun updateVoiceProfile(transform: (VoiceProfile) -> VoiceProfile) {
        ttsPhraseCache.clear()
        repository.updateSettings { it.copy(voiceProfile = transform(it.voiceProfile)) }
    }

    fun registerVoiceReplicationFromCurrentTake() {
        val raw = _ui.value.rawTake
        val apiKey = repository.settings.value.geminiApiKey
        if (raw == null || apiKey.isBlank()) {
            _ui.update {
                it.copy(errorMessage = "Record a clear voice sample in Voice Studio and enter your Gemini API key first.")
            }
            return
        }
        val bytes = _ui.value.cleanedWavBytes ?: WavCodec.encodePcm16Mono(raw.samples, raw.sampleRate)
        _ui.update { it.copy(isRegisteringVoiceClone = true, errorMessage = null) }
        scope.launch {
            gemini.registerReplicatedVoice(bytes, bytes, apiKey)
                .onSuccess { voiceId ->
                    updateVoiceProfile { it.copy(replicatedVoiceId = voiceId) }
                    _ui.update {
                        it.copy(
                            isRegisteringVoiceClone = false,
                            statusMessage = "Registered replicated voice ID: $voiceId",
                        )
                    }
                }
                .onFailure { err ->
                    _ui.update {
                        it.copy(
                            isRegisteringVoiceClone = false,
                            errorMessage = err.message ?: "Voice replication registration failed.",
                        )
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
                    errorMessage = err.message ?: "Audio playback failed.",
                )
            }
        }
    }

    private fun recordRecentCallLine(text: String) {
        _ui.update { state ->
            val next = (listOf(text) + state.recentCallLines.filterNot { it == text }).take(6)
            state.copy(recentCallLines = next)
        }
    }

    private fun buildCleanSummary(result: CleanResult): String {
        val stats = result.stats
        val savedSec = (stats.savedMs / 100) / 10.0
        return if (stats.blocksTrimmedCount > 0) {
            "Cleaned ${stats.blocksTrimmedCount} speech block(s) — trimmed ${savedSec}s of dead air while keeping natural pauses."
        } else {
            "Audio normalized and ready (${stats.cleanedDurationMs / 1000.0}s)."
        }
    }
}

/**
 * Factory creating a fully wired [SautiBridgeController] without leaking Ktor client types to app shells.
 */
fun createSautiBridgeController(
    storage: PlatformStorage,
    audio: PlatformAudioController,
): SautiBridgeController {
    val gemini = GeminiClient(createPlatformHttpClient())
    val repository = VoiceBankRepository(storage)
    return SautiBridgeController(repository, audio, gemini)
}
