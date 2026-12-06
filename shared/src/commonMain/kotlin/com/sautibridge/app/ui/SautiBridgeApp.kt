package com.sautibridge.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sautibridge.app.AppTab
import com.sautibridge.app.SautiBridgeController
import com.sautibridge.app.SautiUiState
import com.sautibridge.app.model.AppSettings
import com.sautibridge.app.model.AudioClip
import com.sautibridge.app.model.QuickPhrase

/**
 * Root Compose Multiplatform application with adaptive Apple-style layout:
 * frosted macOS sidebar on Desktop / tablets and sleek iOS tab bar on phones.
 */
@Composable
fun SautiBridgeApp(
    controller: SautiBridgeController,
) {
    val state by controller.ui.collectAsState()
    val clips by controller.repository.clips.collectAsState()
    val phrases by controller.repository.phrases.collectAsState()
    val settings by controller.repository.settings.collectAsState()
    val micLevel by controller.micLevel.collectAsState()
    val playbackProgress by controller.playbackProgress.collectAsState()

    val voiceEngineLabel = controller.activeVoiceEngineLabel(settings)

    SautiTheme {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(SautiColors.Canvas)
                .safeDrawingPadding(),
        ) {
            val useSidebar = maxWidth >= 740.dp

            if (useSidebar) {
                Row(modifier = Modifier.fillMaxSize()) {
                    AppleSidebar(
                        activeTab = state.activeTab,
                        voiceEngineLabel = voiceEngineLabel,
                        isSpeaking = state.isSpeaking,
                        speakingLabel = state.speakingLabel,
                        onSelectTab = controller::selectTab,
                        onStopSpeaking = controller::stopPlayback,
                    )
                    VerticalDivider(color = SautiColors.Hairline, thickness = 1.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(SautiColors.Canvas),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxSize()) {
                            MainTabContent(
                                state = state,
                                clips = clips,
                                phrases = phrases,
                                settings = settings,
                                micLevel = micLevel,
                                playbackProgress = playbackProgress,
                                voiceEngineLabel = voiceEngineLabel,
                                controller = controller,
                            )
                        }
                        FloatingStatusPill(
                            state = state,
                            onDismiss = controller::dismissBanner,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 18.dp, start = 20.dp, end = 20.dp),
                        )
                    }
                }
            } else {
                Scaffold(
                    containerColor = SautiColors.Canvas,
                    bottomBar = {
                        AppleMobileTabBar(
                            activeTab = state.activeTab,
                            onSelectTab = controller::selectTab,
                        )
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        MainTabContent(
                            state = state,
                            clips = clips,
                            phrases = phrases,
                            settings = settings,
                            micLevel = micLevel,
                            playbackProgress = playbackProgress,
                            voiceEngineLabel = voiceEngineLabel,
                            controller = controller,
                        )
                        FloatingStatusPill(
                            state = state,
                            onDismiss = controller::dismissBanner,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp, start = 16.dp, end = 16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MainTabContent(
    state: SautiUiState,
    clips: List<AudioClip>,
    phrases: List<QuickPhrase>,
    settings: AppSettings,
    micLevel: Float,
    playbackProgress: Float,
    voiceEngineLabel: String,
    controller: SautiBridgeController,
) {
    when (state.activeTab) {
        AppTab.VOICE_NOTES -> VoiceStudioScreen(
            state = state,
            micLevel = micLevel,
            playbackProgress = playbackProgress,
            cleaningSettings = settings.cleaningSettings,
            voiceEngineLabel = voiceEngineLabel,
            controller = controller,
        )
        AppTab.CALLS -> CallDeckScreen(
            state = state,
            phrases = phrases,
            selectedOutputDeviceId = settings.preferredOutputDeviceId,
            controller = controller,
        )
        AppTab.MY_VOICE -> ProfileScreen(
            settings = settings,
            clips = clips,
            state = state,
            controller = controller,
        )
    }
}

@Composable
private fun AppleSidebar(
    activeTab: AppTab,
    voiceEngineLabel: String,
    isSpeaking: Boolean,
    speakingLabel: String,
    onSelectTab: (AppTab) -> Unit,
    onStopSpeaking: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(232.dp)
            .fillMaxHeight()
            .background(Color(0xFFFAFAFC))
            .padding(horizontal = 16.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
            // Brand Lockup
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp),
                modifier = Modifier.padding(horizontal = 6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(SautiColors.AccentBlue),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SautiIcons.Waveform,
                        contentDescription = "SautiBridge",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Column {
                    Text(
                        text = "SautiBridge",
                        color = SautiColors.InkPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                    )
                    Text(
                        text = "Speak at your pace",
                        color = SautiColors.InkTertiary,
                        fontSize = 11.sp,
                    )
                }
            }

            // Nav Items
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (tab in AppTab.entries) {
                    val selected = tab == activeTab
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .then(
                                if (selected) {
                                    Modifier
                                        .shadow(
                                            elevation = 4.dp,
                                            shape = RoundedCornerShape(12.dp),
                                            ambientColor = Color.Black.copy(alpha = 0.04f),
                                            spotColor = Color.Black.copy(alpha = 0.06f),
                                        )
                                        .background(SautiColors.Surface, RoundedCornerShape(12.dp))
                                        .border(1.dp, SautiColors.HairlineSoft, RoundedCornerShape(12.dp))
                                } else {
                                    Modifier
                                },
                            )
                            .clickable { onSelectTab(tab) }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp),
                    ) {
                        Icon(
                            imageVector = tabIcon(tab),
                            contentDescription = tab.title,
                            tint = if (selected) SautiColors.AccentBlue else SautiColors.InkSecondary,
                            modifier = Modifier.size(19.dp),
                        )
                        Text(
                            text = tab.title,
                            color = if (selected) SautiColors.InkPrimary else SautiColors.InkSecondary,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }
            }
        }

        // Bottom live status card
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isSpeaking) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SautiColors.AccentBlueSoft)
                        .clickable(onClick = onStopSpeaking)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Speaking now",
                            color = SautiColors.AccentBlue,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = speakingLabel,
                            color = SautiColors.InkPrimary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(SautiColors.AccentBlue),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = SautiIcons.Stop,
                            contentDescription = "Stop",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SautiColors.SurfaceSubtle, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(SautiColors.ReadyGreen),
                )
                Text(
                    text = voiceEngineLabel,
                    color = SautiColors.InkSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun AppleMobileTabBar(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SautiColors.Surface),
    ) {
        HorizontalDivider(color = SautiColors.Hairline, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            for (tab in AppTab.entries) {
                val selected = tab == activeTab
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = tabIcon(tab),
                        contentDescription = tab.title,
                        tint = if (selected) SautiColors.AccentBlue else SautiColors.InkTertiary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = tab.title,
                        color = if (selected) SautiColors.AccentBlue else SautiColors.InkTertiary,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingStatusPill(
    state: SautiUiState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isError = state.errorMessage != null
    val text = state.errorMessage ?: state.statusMessage
    AnimatedVisibility(
        visible = text != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .shadow(
                    elevation = 12.dp,
                    shape = RoundedCornerShape(99.dp),
                    ambientColor = Color.Black.copy(alpha = 0.08f),
                    spotColor = Color.Black.copy(alpha = 0.10f),
                )
                .clip(RoundedCornerShape(99.dp))
                .background(SautiColors.Surface)
                .border(
                    width = 1.dp,
                    color = if (isError) SautiColors.RecordRed.copy(alpha = 0.4f) else SautiColors.Hairline,
                    shape = RoundedCornerShape(99.dp),
                )
                .clickable(onClick = onDismiss)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isError) SautiColors.RecordRed else SautiColors.ReadyGreen),
            )
            Text(
                text = text.orEmpty(),
                color = SautiColors.InkPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                imageVector = SautiIcons.Close,
                contentDescription = "Dismiss",
                tint = SautiColors.InkTertiary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

private fun tabIcon(tab: AppTab): ImageVector = when (tab) {
    AppTab.VOICE_NOTES -> SautiIcons.Waveform
    AppTab.CALLS -> SautiIcons.Phone
    AppTab.MY_VOICE -> SautiIcons.Person
}
