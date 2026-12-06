# SautiBridge

**Calm Real-Voice Studio & Live Call Companion for People Who Stammer**

Built with **Kotlin Multiplatform** and **Compose Multiplatform** for the **Kotlin Multiplatform Contest (KotlinConf 2027, Kraków)**.

---

## Screenshots

### Desktop (Windows / Linux / macOS — Adaptive Sidebar)

| Voice Notes & Auto-Smoothed Audio Bubble | Live Calls & Quick Real-Voice Phrases |
| :---: | :---: |
| ![Desktop Voice Notes](docs/screenshots/desktop-voice-notes.png) | ![Desktop Calls](docs/screenshots/desktop-calls.png) |

| Personal 10s Voice Sample & Regional Cadence |
| :---: |
| ![Desktop My Voice](docs/screenshots/desktop-my-voice.png) |

### Android (Responsive Mobile Tab Bar)

| Voice Notes | Calls |
| :---: | :---: |
| <img src="docs/screenshots/mobile-voice-notes.png" width="280" alt="Mobile Voice Notes" /> | <img src="docs/screenshots/mobile-calls.png" width="280" alt="Mobile Calls" /> |

---

## Why SautiBridge Exists

Built directly from lived experience with stammering—and informed by assistive speech breakthroughs like **Whispp** and **Apple Live Speech**—SautiBridge solves two everyday communication barriers without trying to "fix" who you are:

1. **Voice notes on WhatsApp & messaging apps:** Re-recording a 15-second voice message ten times because of unexpected silent blocks or restarted phrases.
2. **Important phone & video calls:** Calling busy clients, banks, doctors, or teammates where a 4-second silent block causes impatient listeners to talk over you or hang up.

Designed with an **African-to-global, offline-first** approach:

* **Works offline & on low bandwidth:** Pure-Kotlin PCM audio cleanup runs locally in `commonMain`, and native Windows/Android TTS synthesis produces real shareable `.wav` voice notes even with zero API keys configured.
* **Sounds like *you* over time:** Record a calm 10-second personal voice sample for **zero-shot voice cloning** via **Fish Audio** (using a custom pure-Kotlin MessagePack encoder in `commonMain`), save real-voice tiles onto **Calls**, and tune **African & global regional cadences** (*West African, East African, South African, Ghanaian, Francophone, Global Neutral*) with **Gemini Flash TTS**.
* **Whisper-to-Smooth Speech:** Because many people who stammer speak far more fluently when whispering, you can whisper softly into the mic and rebuild it into smooth, clear speech via **Gemini Audio + Fish Audio / Gemini TTS**.

---

## Key Features

1. **Voice Notes (Speak, Whisper, or Type)**
   * **Zero-pressure recording orb** pulsing live to real-time microphone RMS levels.
   * **Pure-Kotlin Speech-Block Cleaner (`SpeechBlockCleaner`):** Adaptive 15th-percentile noise-floor VAD, speech-onset padding, silent-block compression to natural pauses, raised-cosine crossfades (zero clicks), and peak normalization.
   * **WhatsApp-style Audio Bubble Player:** Compare **Smoothed** vs. **Original** with live playback sweep, optional **Rebuild Smooth Voice** (AI whisper/stammer cleanup), and 1-tap **Share to WhatsApp** (Android Share Sheet) or `.wav` export (Desktop).

2. **Calls (Live Speak + Real-Voice Quick Phrases)**
   * **Live Speak Bar:** Type full sentences, polish 2-word shorthand (`"call back 4pm"`) with AI, or tap **Whisper** to speak softly and output clear speech.
   * **Quick Phrases Grid:** Tap any card (or `Alt+1..9` on Desktop) for instant playback, or tap the mic button on any tile to record it in **your own real voice**.
   * **Seamless Desktop Call Routing:** Automatically detects virtual audio cables (`VB-Audio CABLE Input`, `PipeWire`, `BlackHole`) and adapts mono/stereo sample rates for WhatsApp Desktop, Zoom, Google Meet, and Teams.

3. **My Voice (Voice Identity & Library)**
   * Record a 10-second personal reference clip for Fish Audio zero-shot voice cloning.
   * Pick regional accent presets, audition your voice with 1 click, manage saved recordings, and store private API keys locally on-device.

---

## KMP Architecture (Shared Code First)

Over **85% of the codebase lives in `shared/src/commonMain`**, including:

* `audio/WavCodec.kt` — Pure-Kotlin RIFF/WAVE PCM16 encoder and chunk-safe decoder.
* `audio/SpeechBlockCleaner.kt` — Pure-Kotlin frame RMS VAD, adaptive noise floor, silence compression, false-start cutting, and crossfade splicer.
* `ai/FishAudioClient.kt` — Pure-Kotlin Fish Audio REST client + custom `MiniMsgPack` binary encoder for zero-shot inline voice cloning (`s3-pro-free` / `s3-pro`).
* `ai/GeminiClient.kt` — Pure-Kotlin Ktor client for `gemini-3.8-flash-tts`, multimodal whisper/stammer transcription, and live shorthand polishing.
* `ui/` — Adaptive Apple-inspired Compose Multiplatform UI (`SautiBridgeApp`, `VoiceStudioScreen`, `CallDeckScreen`, `ProfileScreen`, `SautiComponents`, `SautiIcons` custom SF-style vector icon set).

Thin platform `expect/actual` layers:

* `shared/src/desktopMain` — `javax.sound.sampled` capture with live mic telemetry, mixer-targeted virtual-mic playback with channel/rate adaptation, Windows `System.Speech` offline WAV synthesis, Ktor `CIO`, and `.wav` export.
* `shared/src/androidMain` — `AudioRecord` with live mic telemetry, `AudioTrack`, `TextToSpeech` WAV synthesis, `FileProvider` Share Sheet for WhatsApp/Telegram, and Ktor `OkHttp`.
* `androidApp/` — Thin edge-to-edge light-status-bar Android Activity shell with runtime `RECORD_AUDIO` permission handling.

---

## Build, Test & Run

### Requirements
* **JDK 17**
* **Android SDK** (only required for building/installing the Android APK)
* **Optional API keys:** Free **Fish Audio** key (for zero-shot personal voice cloning) and/or free **Gemini** key from [Google AI Studio](https://aistudio.google.com/). Works offline with zero keys via local speech cleanup and device voice synthesis.

### 1. Run Shared Unit Tests & UI Render Verification
```bash
./gradlew :shared:desktopTest
```
Executes `WavCodec`, `SpeechBlockCleaner`, `GeminiClient`, `MiniMsgPack` (`FishAudioClient`), and offscreen Compose UI render verification (`UiRenderVerificationTest`).

### 2. Run on Desktop (Windows / Linux / macOS)
```bash
./gradlew :shared:run
```
Or build a standalone runnable Desktop Uber-JAR:
```bash
./gradlew :shared:packageUberJarForCurrentOS
java -jar shared/build/compose/jars/SautiBridge-*.jar
```

### 3. Build & Install on Android
```bash
./gradlew :androidApp:assembleDebug
```
Install on a connected Android device:
```bash
./gradlew :androidApp:installDebug
```
Generated APK path: `androidApp/build/outputs/apk/debug/androidApp-debug.apk`.

---

## Virtual-Mic Setup for Seamless Desktop Calls

1. Install **VB-Cable** (Windows) or configure a **PipeWire / PulseAudio virtual sink** (Linux).
2. In SautiBridge **Calls**, click the **Speakers** pill in the top-right and select **`CABLE Input (VB-Audio Virtual Cable)`**.
3. In **WhatsApp Desktop, Zoom, or Google Meet**, set your Microphone input to **`CABLE Output`**.
4. Tap saved real-voice phrases, whisper, or type—your caller hears smooth audio directly in the call.

---

## License

Licensed under the [MIT License](LICENSE).
