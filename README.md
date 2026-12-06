# SautiBridge

**Real-Voice Studio & Call Deck for People Who Stammer**

Built with **Kotlin Multiplatform** and **Compose Multiplatform** for the **Kotlin Multiplatform Contest (KotlinConf 2027, Kraków)**.

---

## Why SautiBridge Exists

Most speech tools treat stammering like a classroom game. In real life, people who stammer run into two concrete daily roadblocks:

1. **High-stakes phone and video calls:** Calling busy clients, banks, doctors, or teammates where an unexpected silent speech block makes impatient listeners interrupt or hang up.
2. **Voice notes on WhatsApp & messaging apps:** Re-recording a 15-second voice message 10 times because of long silent blocks or restarted phrases.

**SautiBridge** tackles both problems directly without trying to "fix" who you are—grounded in an **African-to-global, offline-first** design:

* **Works offline & on low bandwidth:** Core speech-block cleanup runs 100% locally in pure Kotlin (`commonMain`)—critical where speech-language therapy is scarce and mobile data is expensive.
* **Sounds like *you* over time:** Builds a **Personal Real-Voice Bank** from your own cleaned recordings and matches Gemini TTS voice prompts to **African & global regional cadences** (West African, East African, South African, Francophone, Neutral Global).
* **Honest platform engineering:**
  * **Desktop (Windows/Linux):** Routes speech straight into a **Virtual Microphone** (e.g., VB-Cable on Windows, PipeWire/PulseAudio on Linux) so **WhatsApp Desktop, Zoom, Google Meet, and Teams** hear your typed or real-voice tiles seamlessly during live calls.
  * **Android:** Captures raw 16 kHz PCM audio with zero time pressure, cleans dead-air speech blocks locally, and shares directly via Android Share Sheet to WhatsApp, Telegram, or Files. *(Note: Stock Android prohibits third-party apps from injecting audio into cellular/VoIP call mics without root, so Desktop handles live virtual-mic calls while Android powers pocket recording, Voice Bank, and Share Sheet export.)*

---

## Key Features

1. **Voice Studio (Block-Free Real-Voice Cleaner)**
   * Record at your own pace with zero time limit, or click **Demo Take** to test immediately with a bundled stammered sample.
   * **Pure-Kotlin DSP (`SpeechBlockCleaner`):** Adaptive 15th-percentile noise-floor VAD, speech-onset padding, silent-block compression to natural pauses, zero-click raised-cosine crossfading, and peak normalization.
   * **Before vs. After Waveform Canvas:** Visualizes trimmed speech-block spans and time saved.
   * **Type -> Voice Note:** Optionally generate clean spoken `.wav` notes using Gemini Flash TTS (`gemini-3.8-flash-tts`) or local OS TTS fallback.
   * **Gemini Audio False-Start Detection (Optional):** Detects restarted phrases (*"I wanted to— I wanted to confirm..."*) and lets you trim false starts cleanly out of your real audio.

2. **Live Call Deck**
   * **Virtual Mic Mixer Picker (Desktop):** Automatically detects and highlights virtual audio cables (`VB-Audio CABLE Input`, `PipeWire`, `BlackHole`, etc.) and adapts mono/stereo sample rates cleanly.
   * **1-Tap Call Tiles + `Alt+1..9` Hotkeys:** Tap saved phrases or record your **own real voice** onto any tile so frequent call lines sound 100% like you with zero latency.
   * **Live Type-to-Call & Shorthand Expansion:** Type `"confirm transfer 2pm"` and click **Expand & Speak** to turn quick notes into natural spoken phrasing mid-call.

3. **Personal Voice Bank & Voice Profile**
   * Local persistence of cleaned `.wav` clips, quick call tiles, regional accent presets, and optional **Paid Tier-3 Gemini Voice Replication (`POST /v1beta/voices`)** integration.

---

## KMP Architecture (Shared Code First)

Over **85% of the codebase lives in `shared/src/commonMain`**, including:

* `audio/WavCodec.kt` — Pure-Kotlin RIFF/WAVE PCM16 encoder, chunk-safe decoder, and synthetic demo generator.
* `audio/SpeechBlockCleaner.kt` — Pure-Kotlin frame RMS VAD, adaptive noise floor, silence compression, false-start cutting, and crossfade splicer.
* `ai/GeminiClient.kt` — Pure-Kotlin Ktor HTTP client for `gemini-3.8-flash-tts`, multimodal audio false-start detection, shorthand expansion, and `/v1beta/voices` replication.
* `data/VoiceBankRepository.kt` & `SautiBridgeController.kt` — Reactive state and local storage orchestration.
* `ui/` — Full Compose Multiplatform Material 3 UI + `Canvas` waveform renderer shared across Desktop and Android.

Platform-specific `expect/actual` layers stay lean:

* `shared/src/desktopMain` — `javax.sound.sampled` capture & mixer-targeted virtual-mic playback + sample-rate/channel adapter + Ktor `CIO` + Windows `System.Speech` fallback + `.wav` export.
* `shared/src/androidMain` — `AudioRecord`, `AudioTrack`, `TextToSpeech`, `FileProvider` Share Sheet + Ktor `OkHttp`.
* `androidApp/` — Thin Android Activity shell + runtime `RECORD_AUDIO` permission handling.

---

## Requirements

* **JDK 17**
* **Android SDK** (only needed to build/install the Android APK; Desktop & unit tests run with JDK 17 alone)
* **Optional:** Free Gemini API key from [Google AI Studio](https://aistudio.google.com/) (the app works out-of-the-box in **Offline DSP Mode** without any API key).

---

## Build, Test & Run Instructions

### 1. Run Shared KMP Unit Tests
```bash
./gradlew :shared:desktopTest
```
Tests `WavCodec` round-trip & chunk parsing, `SpeechBlockCleaner` block compression & false-start cutting, `GeminiClient` audio/JSON response parsing, and `OfflineShorthandExpander`.

### 2. Run on Desktop (Windows / Linux / macOS)
```bash
./gradlew :shared:run
```
**How to test in 30 seconds (no microphone or API key needed):**
1. On **Voice Studio**, notice the pre-loaded **Demo Take** (or click **Demo Take**).
2. Observe the **Original Take** (amber/coral blocks removed) vs. **Cleaned Output** waveform, and click **Play Cleaned Voice** vs. **Hear Original**.
3. Switch to **Call Deck**, select your output device (or **CABLE Input** virtual mic for WhatsApp Desktop / Zoom / Meet), type `"confirm meeting"` and press **Expand Shorthand** or tap any **Quick Call Tile** (`Alt+1`..`6`).

### 3. Build & Install on Android
```bash
./gradlew :androidApp:assembleDebug
```
Install onto a connected Android device:
```bash
./gradlew :androidApp:installDebug
```
Or install the generated APK at `androidApp/build/outputs/apk/debug/androidApp-debug.apk`.

---

## Optional Virtual-Mic Setup (Desktop Live Calls)

1. Install a virtual audio driver such as **VB-Cable** (Windows) or configure a **PipeWire / PulseAudio virtual sink** (Linux).
2. In SautiBridge **Call Deck**, click **Switch** and pick **`CABLE Input (VB-Audio Virtual Cable)`**.
3. In **WhatsApp Desktop / Zoom / Google Meet**, set your Microphone input to **`CABLE Output`**.
4. Tap saved real-voice tiles or type live lines—your caller hears smooth audio directly through the call.

---

## License

Licensed under the [MIT License](LICENSE).
