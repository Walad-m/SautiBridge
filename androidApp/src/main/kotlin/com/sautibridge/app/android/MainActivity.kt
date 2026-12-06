package com.sautibridge.app.android

import android.Manifest
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.sautibridge.app.createSautiBridgeController
import com.sautibridge.app.platform.PlatformAudioController
import com.sautibridge.app.platform.PlatformStorage
import com.sautibridge.app.ui.SautiBridgeApp

class MainActivity : ComponentActivity() {
    private var pendingPermissionCallback: ((Boolean) -> Unit)? = null
    private lateinit var audioController: PlatformAudioController

    private val recordPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            pendingPermissionCallback?.invoke(granted)
            pendingPermissionCallback = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )

        val storage = PlatformStorage(applicationContext)
        audioController = PlatformAudioController(applicationContext) { callback ->
            pendingPermissionCallback = callback
            recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
        val controller = createSautiBridgeController(storage, audioController)

        setContent {
            SautiBridgeApp(controller)
        }
    }

    override fun onDestroy() {
        if (::audioController.isInitialized) {
            audioController.release()
        }
        super.onDestroy()
    }
}
