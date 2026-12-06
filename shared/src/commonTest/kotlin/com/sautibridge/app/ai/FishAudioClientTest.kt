package com.sautibridge.app.ai

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FishAudioClientTest {

    @Test
    fun miniMsgPackEncodesRootMapWithReferenceBinaryAudio() {
        val sampleAudio = byteArrayOf(0x52, 0x49, 0x46, 0x46, 0x10, 0x00, 0x00, 0x00)
        val encoded = MiniMsgPack.encodeTtsWithReference(
            text = "Hello world",
            referenceAudio = sampleAudio,
            referenceText = "Sample reference",
            sampleRate = 24_000,
        )

        // Root must be fixmap with 4 entries (0x84)
        assertEquals(0x84.toByte(), encoded[0])
        // Must contain the raw reference WAV bytes verbatim inside the binary payload
        val hex = encoded.joinToString("") { b -> (b.toInt() and 0xFF).toString(16).padStart(2, '0') }
        assertTrue(hex.contains("5249464610000000"), "Expected raw audio bytes in msgpack payload")
        assertTrue(encoded.decodeToString().contains("Hello world"))
        assertTrue(encoded.decodeToString().contains("wav"))
    }
}
