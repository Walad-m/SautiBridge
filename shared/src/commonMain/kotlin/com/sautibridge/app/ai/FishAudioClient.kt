package com.sautibridge.app.ai

import com.sautibridge.app.audio.WavCodec
import com.sautibridge.app.audio.WavData
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Pure-Kotlin Fish Audio client supporting zero-shot instant voice cloning via MessagePack
 * inline reference audio or pre-uploaded `reference_id` JSON requests.
 */
class FishAudioClient(
    private val httpClient: HttpClient,
) {

    /**
     * Synthesizes speech in the user's cloned voice using Fish Audio's `/v1/tts` endpoint.
     * Supports both `s3-pro-free` (free developer tier) and automatic fallback to `s3-pro`.
     */
    suspend fun synthesizeClonedVoice(
        text: String,
        apiKey: String,
        referenceAudioWav: ByteArray? = null,
        referenceTranscript: String = "",
        referenceId: String = "",
    ): Result<WavData> = runCatching {
        val cleanText = text.trim()
        require(cleanText.isNotEmpty()) { "Enter text to synthesize." }
        require(apiKey.isNotBlank()) { "Add a Fish Audio API key in My Voice to use voice cloning." }

        val inlineRefAudio = referenceAudioWav?.takeIf { referenceId.isBlank() && it.size > 44 }
        val models = listOf("s3-pro-free", "s3-pro")
        var lastError: Throwable? = null

        for (model in models) {
            val response = httpClient.post(TTS_URL) {
                header("Authorization", "Bearer ${apiKey.trim()}")
                header("model", model)
                if (inlineRefAudio != null) {
                    contentType(ContentType.parse("application/msgpack"))
                    val payload = MiniMsgPack.encodeTtsWithReference(
                        text = cleanText,
                        referenceAudio = inlineRefAudio,
                        referenceText = referenceTranscript,
                        sampleRate = TARGET_SAMPLE_RATE,
                    )
                    setBody(payload)
                } else {
                    contentType(ContentType.Application.Json)
                    val body = buildJsonObject {
                        put("text", cleanText)
                        if (referenceId.isNotBlank()) {
                            put("reference_id", referenceId.trim())
                        }
                        put("format", "wav")
                        put("sample_rate", TARGET_SAMPLE_RATE)
                    }.toString()
                    setBody(body)
                }
            }

            if (response.status.isSuccess()) {
                val bytes = response.bodyAsBytes()
                return@runCatching WavCodec.decodeWav(bytes)
            }
            val errBody = runCatching { response.bodyAsText() }.getOrDefault("")
            lastError = IllegalStateException("Fish Audio HTTP ${response.status.value}: ${errBody.take(180)}")
            if (response.status.value !in setOf(400, 403, 404)) break
        }
        throw lastError ?: IllegalStateException("Fish Audio request failed")
    }

    private companion object {
        const val TTS_URL = "https://api.fish.audio/v1/tts"
        const val TARGET_SAMPLE_RATE = 24_000
    }
}

/**
 * Minimal pure-Kotlin MessagePack binary encoder tailored for Fish Audio zero-shot TTS payloads.
 * Avoids extra serialization dependencies while staying 100% KMP-compatible.
 */
object MiniMsgPack {

    fun encodeTtsWithReference(
        text: String,
        referenceAudio: ByteArray,
        referenceText: String,
        sampleRate: Int = 24_000,
    ): ByteArray {
        val out = ByteBufferWriter()
        // Root map with 4 entries: text, references, format, sample_rate
        out.writeMapHeader(4)

        out.writeString("text")
        out.writeString(text)

        out.writeString("references")
        out.writeArrayHeader(1)
        out.writeMapHeader(2)
        out.writeString("audio")
        out.writeBinary(referenceAudio)
        out.writeString("text")
        out.writeString(referenceText)

        out.writeString("format")
        out.writeString("wav")

        out.writeString("sample_rate")
        out.writePositiveInt(sampleRate)

        return out.toByteArray()
    }

    private class ByteBufferWriter {
        private var buf = ByteArray(1024)
        private var size = 0

        fun writeMapHeader(count: Int) {
            require(count in 0..15)
            writeByte(0x80 or count)
        }

        fun writeArrayHeader(count: Int) {
            require(count in 0..15)
            writeByte(0x90 or count)
        }

        fun writeString(value: String) {
            val utf8 = value.encodeToByteArray()
            val len = utf8.size
            when {
                len <= 31 -> writeByte(0xA0 or len)
                len <= 0xFF -> {
                    writeByte(0xD9)
                    writeByte(len)
                }
                len <= 0xFFFF -> {
                    writeByte(0xDA)
                    writeUShortBe(len)
                }
                else -> {
                    writeByte(0xDB)
                    writeIntBe(len)
                }
            }
            writeBytes(utf8)
        }

        fun writeBinary(bytes: ByteArray) {
            val len = bytes.size
            when {
                len <= 0xFF -> {
                    writeByte(0xC4)
                    writeByte(len)
                }
                len <= 0xFFFF -> {
                    writeByte(0xC5)
                    writeUShortBe(len)
                }
                else -> {
                    writeByte(0xC6)
                    writeIntBe(len)
                }
            }
            writeBytes(bytes)
        }

        fun writePositiveInt(value: Int) {
            require(value >= 0)
            when {
                value <= 0x7F -> writeByte(value)
                value <= 0xFF -> {
                    writeByte(0xCC)
                    writeByte(value)
                }
                value <= 0xFFFF -> {
                    writeByte(0xCD)
                    writeUShortBe(value)
                }
                else -> {
                    writeByte(0xCE)
                    writeIntBe(value)
                }
            }
        }

        fun toByteArray(): ByteArray = buf.copyOf(size)

        private fun writeByte(v: Int) {
            ensureCapacity(1)
            buf[size++] = (v and 0xFF).toByte()
        }

        private fun writeUShortBe(v: Int) {
            writeByte(v ushr 8)
            writeByte(v)
        }

        private fun writeIntBe(v: Int) {
            writeByte(v ushr 24)
            writeByte(v ushr 16)
            writeByte(v ushr 8)
            writeByte(v)
        }

        private fun writeBytes(src: ByteArray) {
            ensureCapacity(src.size)
            src.copyInto(buf, destinationOffset = size)
            size += src.size
        }

        private fun ensureCapacity(extra: Int) {
            val needed = size + extra
            if (needed <= buf.size) return
            var next = buf.size * 2
            while (next < needed) next *= 2
            buf = buf.copyOf(next)
        }
    }
}
