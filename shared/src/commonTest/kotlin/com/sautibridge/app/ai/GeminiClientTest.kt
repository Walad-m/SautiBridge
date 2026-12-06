package com.sautibridge.app.ai

import com.sautibridge.app.audio.WavCodec
import io.ktor.client.HttpClient
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GeminiClientTest {

    @OptIn(ExperimentalEncodingApi::class)
    @Test
    fun parseAudioResponseDecodesInlinePcm16Payload() {
        val pcmSamples = shortArrayOf(1200, -1200, 3400, -3400)
        val pcmBytes = ByteArray(pcmSamples.size * 2)
        for (i in pcmSamples.indices) {
            pcmBytes[i * 2] = (pcmSamples[i].toInt() and 0xFF).toByte()
            pcmBytes[i * 2 + 1] = ((pcmSamples[i].toInt() ushr 8) and 0xFF).toByte()
        }
        val b64 = Base64.encode(pcmBytes)
        val responseJson = """
            {
              "candidates": [{
                "content": {
                  "parts": [{
                    "inlineData": {
                      "mimeType": "audio/L16;rate=24000",
                      "data": "$b64"
                    }
                  }]
                }
              }]
            }
        """.trimIndent()

        val client = GeminiClient(HttpClient())
        val wav = client.parseAudioResponse(responseJson)

        assertEquals(24_000, wav.sampleRate)
        assertTrue(pcmSamples.contentEquals(wav.samples))
    }

    @OptIn(ExperimentalEncodingApi::class)
    @Test
    fun parseAudioResponseDecodesInlineWavPayload() {
        val original = shortArrayOf(500, -500, 900, -900)
        val wavBytes = WavCodec.encodePcm16Mono(original, 16_000)
        val b64 = Base64.encode(wavBytes)
        val responseJson = """
            {
              "candidates": [{
                "content": {
                  "parts": [{
                    "inline_data": {
                      "mime_type": "audio/wav",
                      "data": "$b64"
                    }
                  }]
                }
              }]
            }
        """.trimIndent()

        val client = GeminiClient(HttpClient())
        val wav = client.parseAudioResponse(responseJson)

        assertEquals(16_000, wav.sampleRate)
        assertTrue(original.contentEquals(wav.samples))
    }

    @Test
    fun parseTakeAnalysisHandlesFencedJson() {
        val raw = """
            ```json
            {
              "transcript": "Good morning, my name is Chidi.",
              "cleanText": "Good morning, my name is Chidi.",
              "detectedLanguage": "English",
              "suggestedCutRangesMs": [
                {"startMs": 120, "endMs": 680, "reason": "Restarted greeting"}
              ],
              "notes": "Clear speech after restart"
            }
            ```
        """.trimIndent()

        val client = GeminiClient(HttpClient())
        val parsed = client.parseTakeAnalysisJson(raw)

        assertEquals("English", parsed.detectedLanguage)
        assertEquals(1, parsed.suggestedCutRangesMs.size)
        assertEquals(120L, parsed.suggestedCutRangesMs[0].startMs)
        assertEquals(680L, parsed.suggestedCutRangesMs[0].endMs)
    }

    @Test
    fun offlineShorthandExpanderConvertsKeywordsAndCapitalizes() {
        assertTrue(OfflineShorthandExpander.expand("hold on").contains("moment", ignoreCase = true))
        assertEquals("Calling about invoice 42.", OfflineShorthandExpander.expand("calling about invoice 42"))
    }
}
