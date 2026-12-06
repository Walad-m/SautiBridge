package com.sautibridge.app

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.sautibridge.app.audio.SpeechBlockCleaner
import com.sautibridge.app.audio.WavCodec
import com.sautibridge.app.model.CleaningSettings
import com.sautibridge.app.platform.PlatformAudioController
import com.sautibridge.app.platform.PlatformStorage
import com.sautibridge.app.ui.SautiBridgeApp
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Renders every SautiBridge screen offscreen at Desktop and Mobile dimensions
 * to catch layout/runtime exceptions and output visual inspection snapshots.
 */
class UiRenderVerificationTest {

    @Test
    fun rendersAllDesktopAndMobileScreensCleanly() {
        val storage = PlatformStorage()
        val audio = PlatformAudioController()
        val controller = createSautiBridgeController(storage, audio)

        val outDir = File("build/screenshots").apply { mkdirs() }

        // 1. Desktop — Voice Notes (Clean hero state)
        controller.selectTab(AppTab.VOICE_NOTES)
        val desktopVoice = renderPng(width = 1040, height = 740, scale = 1.5f) {
            SautiBridgeApp(controller)
        }
        File(outDir, "desktop-voice-notes.png").writeBytes(desktopVoice)
        assertTrue(desktopVoice.size > 10_000)

        // 2. Desktop — Calls
        controller.selectTab(AppTab.CALLS)
        val desktopCalls = renderPng(width = 1040, height = 740, scale = 1.5f) {
            SautiBridgeApp(controller)
        }
        File(outDir, "desktop-calls.png").writeBytes(desktopCalls)
        assertTrue(desktopCalls.size > 10_000)

        // 3. Desktop — My Voice
        controller.selectTab(AppTab.MY_VOICE)
        val desktopProfile = renderPng(width = 1040, height = 740, scale = 1.5f) {
            SautiBridgeApp(controller)
        }
        File(outDir, "desktop-my-voice.png").writeBytes(desktopProfile)
        assertTrue(desktopProfile.size > 10_000)

        // 4. Mobile — Voice Notes (Responsive phone tab bar)
        controller.selectTab(AppTab.VOICE_NOTES)
        val mobileVoice = renderPng(width = 412, height = 840, scale = 2.0f) {
            SautiBridgeApp(controller)
        }
        File(outDir, "mobile-voice-notes.png").writeBytes(mobileVoice)
        assertTrue(mobileVoice.size > 10_000)

        // 5. Mobile — Calls
        controller.selectTab(AppTab.CALLS)
        val mobileCalls = renderPng(width = 412, height = 840, scale = 2.0f) {
            SautiBridgeApp(controller)
        }
        File(outDir, "mobile-calls.png").writeBytes(mobileCalls)
        assertTrue(mobileCalls.size > 10_000)

        // 6. Desktop — Voice Notes with smoothed audio playback bubble
        val demo = WavCodec.generateDemoStammeredTake()
        controller.selectTab(AppTab.VOICE_NOTES)
        controller.loadAudioTake(
            wav = demo,
            title = "Morning Update",
            transcript = "Good morning, I'm calling to confirm our 2pm meeting.",
        )
        val desktopBubble = renderPng(width = 1040, height = 740, scale = 1.5f) {
            SautiBridgeApp(controller)
        }
        File(outDir, "desktop-voice-notes-ready.png").writeBytes(desktopBubble)
        assertTrue(desktopBubble.size > 10_000)

        val cleaned = SpeechBlockCleaner.clean(demo, CleaningSettings())
        assertTrue(cleaned.stats.blocksTrimmedCount >= 2)
    }

    private fun renderPng(
        width: Int,
        height: Int,
        scale: Float,
        content: @androidx.compose.runtime.Composable () -> Unit,
    ): ByteArray {
        val scene = ImageComposeScene(
            width = (width * scale).toInt(),
            height = (height * scale).toInt(),
            density = Density(scale),
            content = content,
        )
        return try {
            val image = scene.render(nanoTime = 1_000_000L)
            image.encodeToData(EncodedImageFormat.PNG)?.bytes
                ?: error("Failed to encode Compose scene to PNG")
        } finally {
            scene.close()
        }
    }
}
