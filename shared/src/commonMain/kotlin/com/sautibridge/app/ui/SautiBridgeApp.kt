package com.sautibridge.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sautibridge.app.AppTab
import com.sautibridge.app.SautiBridgeController

/**
 * Root multiplatform Compose application shared identically across Desktop and Android.
 */
@Composable
fun SautiBridgeApp(
    controller: SautiBridgeController,
) {
    val state by controller.ui.collectAsState()
    val clips by controller.repository.clips.collectAsState()
    val phrases by controller.repository.phrases.collectAsState()
    val settings by controller.repository.settings.collectAsState()

    SautiTheme {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(SautiColors.Background)
                .safeDrawingPadding(),
            containerColor = SautiColors.Background,
            topBar = {
                SautiTopBar(
                    hasApiKey = settings.geminiApiKey.isNotBlank(),
                    isSpeaking = state.isSpeaking,
                    speakingLabel = state.speakingLabel,
                    onStopSpeaking = controller::stopPlayback,
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = SautiColors.Surface,
                    contentColor = SautiColors.TextPrimary,
                ) {
                    for (tab in AppTab.entries) {
                        val selected = state.activeTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { controller.selectTab(tab) },
                            icon = {
                                val badge = when (tab) {
                                    AppTab.VOICE_STUDIO -> "MIC"
                                    AppTab.CALL_DECK -> "CALL"
                                    AppTab.VOICE_BANK -> "BANK"
                                    AppTab.PROFILE -> "YOU"
                                }
                                Text(
                                    text = badge,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (selected) SautiColors.Terracotta else SautiColors.TextMuted,
                                )
                            },
                            label = {
                                Text(
                                    text = tab.title,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = SautiColors.Terracotta,
                                selectedTextColor = SautiColors.Terracotta,
                                unselectedIconColor = SautiColors.TextMuted,
                                unselectedTextColor = SautiColors.TextMuted,
                                indicatorColor = SautiColors.SurfaceElevated,
                            ),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                val bannerError = state.errorMessage
                val bannerStatus = state.statusMessage
                if (bannerError != null || bannerStatus != null) {
                    StatusBanner(
                        text = bannerError ?: bannerStatus.orEmpty(),
                        isError = bannerError != null,
                        onDismiss = controller::dismissBanner,
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (state.activeTab) {
                        AppTab.VOICE_STUDIO -> VoiceStudioScreen(
                            state = state,
                            cleaningSettings = settings.cleaningSettings,
                            hasApiKey = settings.geminiApiKey.isNotBlank(),
                            controller = controller,
                        )
                        AppTab.CALL_DECK -> CallDeckScreen(
                            state = state,
                            phrases = phrases,
                            selectedOutputDeviceId = settings.preferredOutputDeviceId,
                            hasApiKey = settings.geminiApiKey.isNotBlank(),
                            controller = controller,
                        )
                        AppTab.VOICE_BANK -> VoiceBankScreen(
                            clips = clips,
                            controller = controller,
                        )
                        AppTab.PROFILE -> ProfileScreen(
                            settings = settings,
                            state = state,
                            controller = controller,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SautiTopBar(
    hasApiKey: Boolean,
    isSpeaking: Boolean,
    speakingLabel: String,
    onStopSpeaking: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SautiColors.Surface)
            .border(1.dp, SautiColors.Border)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = "SautiBridge",
                color = SautiColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "Speak at your pace • Sound like yourself",
                color = SautiColors.TextSecondary,
                fontSize = 11.sp,
            )
        }

        if (isSpeaking) {
            Row(
                modifier = Modifier
                    .background(SautiColors.Emerald.copy(alpha = 0.16f), RoundedCornerShape(20.dp))
                    .border(1.dp, SautiColors.Emerald, RoundedCornerShape(20.dp))
                    .clickable { onStopSpeaking() }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Speaking: ${speakingLabel.take(18)} (Tap to stop)",
                    color = SautiColors.Emerald,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Text(
                text = if (hasApiKey) "GEMINI + OFFLINE DSP" else "OFFLINE DSP MODE",
                color = if (hasApiKey) SautiColors.WarmGold else SautiColors.Emerald,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(SautiColors.SurfaceElevated, RoundedCornerShape(16.dp))
                    .border(1.dp, SautiColors.Border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
private fun StatusBanner(
    text: String,
    isError: Boolean,
    onDismiss: () -> Unit,
) {
    val accent = if (isError) SautiColors.CoralAlert else SautiColors.Emerald
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .background(accent.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
            .border(1.dp, accent, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = SautiColors.TextPrimary,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onDismiss) {
            Text("OK", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}
