package com.sautibridge.app.ai

import com.sautibridge.app.audio.WavCodec
import com.sautibridge.app.audio.WavData
import com.sautibridge.app.model.TakeAnalysis
import com.sautibridge.app.model.TimeRangeMs
import com.sautibridge.app.model.VoiceProfile
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Pure-Kotlin Gemini REST API client shared across Desktop and Android.
 * Handles TTS synthesis, false-start audio analysis, live call shorthand expansion,
 * and optional Paid-Tier voice replication registration.
 */
class GeminiClient(
    private val httpClient: HttpClient,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * Synthesizes natural spoken audio matching the speaker's [voiceProfile].
     * Automatically falls back from `gemini-3.8-flash-tts` to `gemini-2.5-flash-preview-tts`
     * if the newer preview/GA route returns 404.
     */
    @OptIn(ExperimentalEncodingApi::class)
    suspend fun generateSpeech(
        text: String,
        voiceProfile: VoiceProfile,
        apiKey: String,
    ): Result<WavData> = runCatching {
        val cleanText = text.trim()
        require(cleanText.isNotEmpty()) { "Enter some text to speak." }
        require(apiKey.isNotBlank()) { "Add a Gemini API key in Voice Profile, or use offline mode." }

        val styledPrompt = buildSpeechPrompt(cleanText, voiceProfile)
        val activeVoiceName = voiceProfile.replicatedVoiceId.trim().ifEmpty { voiceProfile.geminiVoiceName }

        val body = buildJsonObject {
            put(
                "contents",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put(
                                "parts",
                                buildJsonArray {
                                    add(buildJsonObject { put("text", styledPrompt) })
                                },
                            )
                        },
                    )
                },
            )
            put(
                "generationConfig",
                buildJsonObject {
                    put("responseModalities", buildJsonArray { add(JsonPrimitive("AUDIO")) })
                    put(
                        "speechConfig",
                        buildJsonObject {
                            put(
                                "voiceConfig",
                                buildJsonObject {
                                    put(
                                        "prebuiltVoiceConfig",
                                        buildJsonObject { put("voiceName", activeVoiceName) },
                                    )
                                },
                            )
                        },
                    )
                },
            )
        }.toString()

        val models = listOf("gemini-3.8-flash-tts", "gemini-2.5-flash-preview-tts")
        var lastError: Throwable? = null
        for (model in models) {
            val response = httpClient.post("$BASE_URL/models/$model:generateContent") {
                header("x-goog-api-key", apiKey.trim())
                contentType(ContentType.Application.Json)
                setBody(body)
            }
            val raw = response.bodyAsText()
            if (response.status.isSuccess()) {
                return@runCatching parseAudioResponse(raw)
            }
            lastError = IllegalStateException(extractErrorMessage(raw, response.status.value))
            if (response.status.value !in setOf(404, 400)) break
        }
        throw lastError ?: IllegalStateException("Gemini TTS request failed")
    }

    /**
     * Analyzes a recorded WAV take for restarts or repetitions so the user can drop false starts
     * while preserving their authentic voice.
     */
    @OptIn(ExperimentalEncodingApi::class)
    suspend fun analyzeTakeForFalseStarts(
        wavBytes: ByteArray,
        apiKey: String,
    ): Result<TakeAnalysis> = runCatching {
        require(apiKey.isNotBlank()) { "Add a Gemini API key to run smart false-start detection." }
        val encodedAudio = Base64.encode(wavBytes)
        val prompt = """
            Listen carefully to this voice recording by a person who may stammer or pause.
            Identify:
            1. Accurate transcript of what they intended to say (preserve natural wording, including African/multilingual names).
            2. Any restarted false-start segments (e.g. "I wanted to— I wanted to call") with approximate millisecond timestamps [startMs, endMs].
            3. Do NOT invent cuts for brief pauses; only flag obvious repeated false starts.
            Respond strictly as JSON:
            {"transcript":"...","cleanText":"...","detectedLanguage":"...","suggestedCutRangesMs":[{"startMs":0,"endMs":0,"reason":"..."}],"notes":"..."}
        """.trimIndent()

        val body = buildJsonObject {
            put(
                "contents",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put(
                                "parts",
                                buildJsonArray {
                                    add(buildJsonObject { put("text", prompt) })
                                    add(
                                        buildJsonObject {
                                            put(
                                                "inline_data",
                                                buildJsonObject {
                                                    put("mime_type", "audio/wav")
                                                    put("data", encodedAudio)
                                                },
                                            )
                                        },
                                    )
                                },
                            )
                        },
                    )
                },
            )
            put(
                "generationConfig",
                buildJsonObject {
                    put("responseMimeType", "application/json")
                },
            )
        }.toString()

        val models = listOf("gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-2.5-flash")
        var lastError: Throwable? = null
        for (model in models) {
            val response = httpClient.post("$BASE_URL/models/$model:generateContent") {
                header("x-goog-api-key", apiKey.trim())
                contentType(ContentType.Application.Json)
                setBody(body)
            }
            val raw = response.bodyAsText()
            if (response.status.isSuccess()) {
                val textPayload = extractTextFromGenerateContent(raw)
                return@runCatching parseTakeAnalysisJson(textPayload)
            }
            lastError = IllegalStateException(extractErrorMessage(raw, response.status.value))
            if (response.status.value != 404) break
        }
        throw lastError ?: IllegalStateException("Audio analysis failed")
    }

    /**
     * Expands rapid call shorthand (e.g. "confirm transfer 2pm") into natural spoken phrasing.
     */
    suspend fun expandShorthandForCall(
        shorthand: String,
        voiceProfile: VoiceProfile,
        apiKey: String,
    ): Result<String> = runCatching {
        val clean = shorthand.trim()
        require(clean.isNotEmpty()) { "Type a few words first." }
        if (apiKey.isBlank()) {
            return@runCatching OfflineShorthandExpander.expand(clean)
        }

        val prompt = """
            Expand these quick call notes into ONE short, natural, polite spoken sentence I can play
            on a live phone or WhatsApp call right now. Keep it concise, conversational, and natural
            for ${voiceProfile.accentStyle}. Return ONLY the spoken sentence, no quotes.
            Notes: $clean
        """.trimIndent()

        val body = buildJsonObject {
            put(
                "contents",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put(
                                "parts",
                                buildJsonArray { add(buildJsonObject { put("text", prompt) }) },
                            )
                        },
                    )
                },
            )
        }.toString()

        val models = listOf("gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-2.5-flash")
        for (model in models) {
            val response = httpClient.post("$BASE_URL/models/$model:generateContent") {
                header("x-goog-api-key", apiKey.trim())
                contentType(ContentType.Application.Json)
                setBody(body)
            }
            val raw = response.bodyAsText()
            if (response.status.isSuccess()) {
                return@runCatching extractTextFromGenerateContent(raw).trim().removeSurrounding("\"")
            }
            if (response.status.value != 404) {
                throw IllegalStateException(extractErrorMessage(raw, response.status.value))
            }
        }
        OfflineShorthandExpander.expand(clean)
    }

    /**
     * Registers a custom replicated voice via Gemini's Voices API (`POST /v1beta/voices`).
     * Requires a Gemini Paid Tier 3 project; on lower tiers, returns a clear explanation.
     */
    @OptIn(ExperimentalEncodingApi::class)
    suspend fun registerReplicatedVoice(
        referenceWavBytes: ByteArray,
        consentWavBytes: ByteArray,
        apiKey: String,
    ): Result<String> = runCatching {
        require(apiKey.isNotBlank()) { "Gemini API key required." }
        val body = buildJsonObject {
            put("type", "replicated")
            put("store", true)
            put(
                "replicated_config",
                buildJsonObject {
                    put(
                        "reference_audio",
                        buildJsonObject {
                            put(
                                "inline_data",
                                buildJsonObject {
                                    put("mime_type", "audio/wav")
                                    put("data", Base64.encode(referenceWavBytes))
                                },
                            )
                        },
                    )
                    put(
                        "consent_audio",
                        buildJsonObject {
                            put(
                                "inline_data",
                                buildJsonObject {
                                    put("mime_type", "audio/wav")
                                    put("data", Base64.encode(consentWavBytes))
                                },
                            )
                        },
                    )
                },
            )
        }.toString()

        val response = httpClient.post("$BASE_URL/voices") {
            header("x-goog-api-key", apiKey.trim())
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        val raw = response.bodyAsText()
        if (!response.status.isSuccess()) {
            val baseError = extractErrorMessage(raw, response.status.value)
            throw IllegalStateException(
                "$baseError (Note: Gemini Voice Replication requires a Paid Tier 3 project; " +
                    "Free Tier projects can still use Personal Real-Voice Bank + Gemini Flash TTS.)",
            )
        }
        val obj = json.parseToJsonElement(raw).jsonObject
        obj["id"]?.jsonPrimitive?.contentOrNull
            ?: obj["name"]?.jsonPrimitive?.contentOrNull?.substringAfterLast('/')
            ?: error("No voice id returned from /v1beta/voices")
    }

    /**
     * Parses a Gemini TTS JSON response into a PCM16 WAV [WavData].
     */
    @OptIn(ExperimentalEncodingApi::class)
    internal fun parseAudioResponse(rawJson: String): WavData {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val parts = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray
            ?: error("Gemini returned no audio candidate")

        for (partElement in parts) {
            val inlineData = partElement.jsonObject["inlineData"]?.jsonObject
                ?: partElement.jsonObject["inline_data"]?.jsonObject
                ?: continue
            val mimeType = inlineData["mimeType"]?.jsonPrimitive?.contentOrNull
                ?: inlineData["mime_type"]?.jsonPrimitive?.contentOrNull
                ?: "audio/L16;rate=24000"
            val base64Data = inlineData["data"]?.jsonPrimitive?.contentOrNull ?: continue
            val decoded = Base64.decode(base64Data.filterNot { it.isWhitespace() })

            if (mimeType.contains("wav", ignoreCase = true)) {
                return WavCodec.decodeWav(decoded)
            }
            val sampleRate = parseRateFromMime(mimeType) ?: DEFAULT_TTS_SAMPLE_RATE
            val samples = pcm16LeBytesToShorts(decoded)
            return WavData(sampleRate = sampleRate, samples = samples)
        }
        error("No inline audio payload found in Gemini response")
    }

    internal fun parseTakeAnalysisJson(rawText: String): TakeAnalysis {
        val cleaned = rawText
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val obj = json.parseToJsonElement(cleaned).jsonObject
        val cuts = (obj["suggestedCutRangesMs"] as? JsonArray).orEmpty().mapNotNull { el ->
            val cutObj = el as? JsonObject ?: return@mapNotNull null
            val start = cutObj["startMs"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            val end = cutObj["endMs"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            if (end <= start) return@mapNotNull null
            TimeRangeMs(
                startMs = start,
                endMs = end,
                reason = cutObj["reason"]?.jsonPrimitive?.contentOrNull ?: "False start",
            )
        }
        return TakeAnalysis(
            transcript = obj["transcript"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            cleanText = obj["cleanText"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            detectedLanguage = obj["detectedLanguage"]?.jsonPrimitive?.contentOrNull ?: "English",
            suggestedCutRangesMs = cuts,
            notes = obj["notes"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        )
    }

    private fun buildSpeechPrompt(text: String, profile: VoiceProfile): String =
        if (profile.replicatedVoiceId.isNotBlank()) {
            text
        } else {
            "Speak naturally in ${profile.accentStyle}, using ${profile.speakingPace}: $text"
        }

    private fun extractTextFromGenerateContent(rawJson: String): String {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val parts = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray
            ?: error("Gemini returned no candidates")
        return parts.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }.joinToString("")
    }

    private fun extractErrorMessage(rawJson: String, statusCode: Int): String =
        runCatching {
            json.parseToJsonElement(rawJson).jsonObject["error"]?.jsonObject
                ?.get("message")?.jsonPrimitive?.contentOrNull
        }.getOrNull() ?: "HTTP $statusCode from Gemini API"

    private fun parseRateFromMime(mimeType: String): Int? {
        val ratePart = mimeType.split(";").firstOrNull { it.trim().startsWith("rate=", ignoreCase = true) }
            ?: return null
        return ratePart.substringAfter("=").trim().toIntOrNull()
    }

    private fun pcm16LeBytesToShorts(bytes: ByteArray): ShortArray {
        val count = bytes.size / 2
        return ShortArray(count) { i ->
            val lo = bytes[i * 2].toInt() and 0xFF
            val hi = bytes[i * 2 + 1].toInt()
            ((hi shl 8) or lo).toShort()
        }
    }

    private companion object {
        const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        const val DEFAULT_TTS_SAMPLE_RATE = 24_000
    }
}

/**
 * Deterministic offline shorthand expander used when no Gemini API key is configured.
 */
object OfflineShorthandExpander {
    private val quickReplacements = listOf(
        "hold on" to "Please give me one quick moment while I pull that up.",
        "wait" to "One moment please, I'm checking that right now.",
        "confirm" to "Hello, I'm calling to confirm our arrangement.",
        "callback" to "Could I call you back in a few minutes with the details?",
        "busy" to "I know you're busy, so I'll keep this very brief.",
        "transfer" to "I'm calling to follow up on a recent bank transfer.",
        "meeting" to "Hi, I'm calling to confirm our meeting time.",
    )

    fun expand(shorthand: String): String {
        val trimmed = shorthand.trim()
        val lower = trimmed.lowercase()
        val matched = quickReplacements.firstOrNull { (key, _) -> lower == key }
        if (matched != null) return matched.second

        val capitalized = trimmed.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        return if (capitalized.endsWith(".") || capitalized.endsWith("?")) {
            capitalized
        } else {
            "$capitalized."
        }
    }
}
