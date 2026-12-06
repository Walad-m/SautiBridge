package com.sautibridge.app

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.sautibridge.app.platform.PlatformAudioController
import com.sautibridge.app.platform.PlatformStorage
import com.sautibridge.app.ui.SautiBridgeApp

fun main() = application {
    val storage = PlatformStorage()
    val audio = PlatformAudioController()
    val controller = createSautiBridgeController(storage, audio)

    val windowState = rememberWindowState(width = 880.dp, height = 740.dp)

    Window(
        onCloseRequest = {
            audio.stopPlayback()
            exitApplication()
        },
        state = windowState,
        title = "SautiBridge — Real-Voice Studio & Call Deck",
        onPreviewKeyEvent = { event ->
            if (event.type == KeyEventType.KeyDown && event.isAltPressed) {
                val digit = when (event.key) {
                    Key.One -> 1
                    Key.Two -> 2
                    Key.Three -> 3
                    Key.Four -> 4
                    Key.Five -> 5
                    Key.Six -> 6
                    Key.Seven -> 7
                    Key.Eight -> 8
                    Key.Nine -> 9
                    else -> null
                }
                if (digit != null) {
                    controller.handleHotkeyDigit(digit)
                    true
                } else {
                    false
                }
            } else {
                false
            }
        },
    ) {
        SautiBridgeApp(controller)
    }
}
