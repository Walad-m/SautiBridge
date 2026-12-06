package com.sautibridge.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sautibridge.app.RecordingTarget
import com.sautibridge.app.SautiBridgeController
import com.sautibridge.app.SautiUiState
import com.sautibridge.app.model.AccentPresets
import com.sautibridge.app.model.AppSettings
import com.sautibridge.app.model.AudioClip
import com.sautibridge.app.model.VoiceSource

/**
 * Apple Settings-inspired My Voice screen: 10-second personal voice cloning sample,
 * African & global cadence tuning, saved clips library, and private API keys.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    settings: AppSettings,
    clips: List<AudioClip>,
    state: SautiUiState,
    controller: SautiBridgeController,
) {
    val isRecordingSample = state.isRecording && state.recordingTarget == RecordingTarget.PERSONAL_SAMPLE
    val hasPersonalSample = settings.voiceProfile.personalSampleFile.isNotBlank()
    var showKeysSection by remember { mutableStateOf(settings.geminiApiKey.isBlank() && settings.fishAudioApiKey.isBlank()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Header + Audition Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "My Voice",
                    color = SautiColors.InkPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                )
                Text(
                    text = "Make every call and voice note sound like you.",
                    color = SautiColors.InkSecondary,
                    fontSize = 14.sp,
                )
            }
            ApplePillButton(
                label = "Preview",
                icon = SautiIcons.Play,
                containerColor = SautiColors.Surface,
                contentColor = SautiColors.AccentBlue,
                borderColor = SautiColors.Hairline,
                onClick = controller::auditionMyVoice,
            )
        }

        // Personal 10-Second Voice Sample Card (Zero-Shot Cloning)
        AppleCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (hasPersonalSample) SautiColors.ReadyGreenSoft else SautiColors.AccentBlueSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (hasPersonalSample) SautiIcons.Check else SautiIcons.Waveform,
                        contentDescription = null,
                        tint = if (hasPersonalSample) SautiColors.ReadyGreen else SautiColors.AccentBlue,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hasPersonalSample) "Personal Voice Sample Saved" else "Teach Sauti Your Voice",
                        color = SautiColors.InkPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Record ~10 calm seconds in a quiet room. With Fish Audio connected, typed & smoothed messages speak in your voice.",
                        color = SautiColors.InkSecondary,
                        fontSize = 12.sp,
                    )
                }
            }

            // Sample script box
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SautiColors.Canvas, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "READ CALMLY AT YOUR OWN PACE",
                    color = SautiColors.InkTertiary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                )
                Text(
                    text = "\"${settings.voiceProfile.personalSampleTranscript}\"",
                    color = SautiColors.InkPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ApplePillButton(
                    label = if (isRecordingSample) {
                        "Stop  •  ${formatClockDuration(state.recordingElapsedMs)}"
                    } else if (hasPersonalSample) {
                        "Re-record Sample"
                    } else {
                        "Record 10s Sample"
                    },
                    icon = if (isRecordingSample) SautiIcons.Stop else SautiIcons.Mic,
                    containerColor = if (isRecordingSample) SautiColors.RecordRed else SautiColors.AccentBlue,
                    contentColor = Color.White,
                    onClick = controller::togglePersonalSampleRecording,
                )

                if (hasPersonalSample) {
                    ApplePillButton(
                        label = "Hear Sample",
                        icon = SautiIcons.Play,
                        containerColor = SautiColors.SurfaceSubtle,
                        contentColor = SautiColors.InkPrimary,
                        onClick = controller::playPersonalVoiceSample,
                    )
                }
            }
        }

        // Identity & Regional Cadence Card
        AppleCard {
            Text(
                text = "Accent & Natural Cadence",
                color = SautiColors.InkPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
            OutlinedTextField(
                value = settings.voiceProfile.speakerName,
                onValueChange = { name -> controller.updateVoiceProfile { it.copy(speakerName = name) } },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                label = { Text("Your Name") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SautiColors.Canvas,
                    unfocusedContainerColor = SautiColors.Canvas,
                    focusedBorderColor = SautiColors.AccentBlue,
                    unfocusedBorderColor = SautiColors.HairlineSoft,
                ),
            )

            Text(
                text = "Regional Style",
                color = SautiColors.InkSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for ((label, hint) in AccentPresets.presets) {
                    val selected = settings.voiceProfile.accentStyle == hint
                    SelectableChipPill(
                        label = label,
                        selected = selected,
                        onClick = { controller.updateVoiceProfile { it.copy(accentStyle = hint) } },
                    )
                }
            }

            Text(
                text = "Voice Tone",
                color = SautiColors.InkSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for ((voiceName, desc) in AccentPresets.geminiVoices) {
                    val selected = settings.voiceProfile.geminiVoiceName == voiceName
                    SelectableChipPill(
                        label = "$voiceName · $desc",
                        selected = selected,
                        onClick = { controller.updateVoiceProfile { it.copy(geminiVoiceName = voiceName) } },
                    )
                }
            }
        }

        // Saved Voice Library
        AppleCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Saved Recordings (${clips.size})",
                    color = SautiColors.InkPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (clips.isEmpty()) {
                Text(
                    text = "Saved voice notes and personal call recordings will appear here.",
                    color = SautiColors.InkTertiary,
                    fontSize = 13.sp,
                )
            } else {
                clips.forEachIndexed { index, clip ->
                    if (index > 0) {
                        HorizontalDivider(color = SautiColors.HairlineSoft)
                    }
                    SavedClipRow(
                        clip = clip,
                        onPlay = { controller.playClip(clip) },
                        onShare = { controller.shareClip(clip) },
                        onPin = { controller.pinClipToCallDeck(clip) },
                        onDelete = { controller.repository.deleteClip(clip.id) },
                    )
                }
            }
        }

        // Voice Engines / API Connections (Clean Collapsible Card)
        AppleCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showKeysSection = !showKeysSection },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "AI Voice Connections",
                        color = SautiColors.InkPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Private keys stay on your device only.",
                        color = SautiColors.InkSecondary,
                        fontSize = 12.sp,
                    )
                }
                SoftBadge(
                    text = if (showKeysSection) "Hide" else "Configure",
                    bgColor = SautiColors.SurfaceSubtle,
                    textColor = SautiColors.InkPrimary,
                )
            }

            if (showKeysSection) {
                HorizontalDivider(color = SautiColors.HairlineSoft)

                OutlinedTextField(
                    value = settings.fishAudioApiKey,
                    onValueChange = { key -> controller.updateSettings { it.copy(fishAudioApiKey = key.trim()) } },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    label = { Text("Fish Audio Key (Free Zero-Shot Voice Cloning)") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SautiColors.Canvas,
                        unfocusedContainerColor = SautiColors.Canvas,
                        focusedBorderColor = SautiColors.AccentBlue,
                        unfocusedBorderColor = SautiColors.HairlineSoft,
                    ),
                )

                OutlinedTextField(
                    value = settings.voiceProfile.fishReferenceId,
                    onValueChange = { id -> controller.updateVoiceProfile { it.copy(fishReferenceId = id.trim()) } },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    label = { Text("Fish Audio Voice ID (optional — uses 10s sample if blank)") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SautiColors.Canvas,
                        unfocusedContainerColor = SautiColors.Canvas,
                        focusedBorderColor = SautiColors.AccentBlue,
                        unfocusedBorderColor = SautiColors.HairlineSoft,
                    ),
                )

                OutlinedTextField(
                    value = settings.geminiApiKey,
                    onValueChange = { key -> controller.updateSettings { it.copy(geminiApiKey = key.trim()) } },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    label = { Text("Gemini API Key (Whisper-to-Smooth & Natural Voice)") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SautiColors.Canvas,
                        unfocusedContainerColor = SautiColors.Canvas,
                        focusedBorderColor = SautiColors.AccentBlue,
                        unfocusedBorderColor = SautiColors.HairlineSoft,
                    ),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun SelectableChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(if (selected) SautiColors.AccentBlue else SautiColors.SurfaceSubtle)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else SautiColors.InkPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun SavedClipRow(
    clip: AudioClip,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onPin: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(SautiColors.AccentBlueSoft)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SautiIcons.Play,
                    contentDescription = "Play",
                    tint = SautiColors.AccentBlue,
                    modifier = Modifier.size(16.dp),
                )
            }
            Column {
                Text(
                    text = clip.title,
                    color = SautiColors.InkPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                val tag = when (clip.source) {
                    VoiceSource.CLONED_VOICE -> "Cloned Voice"
                    VoiceSource.RECORDED_CLEANED -> "Your Voice"
                    else -> "Generated"
                }
                Text(
                    text = "$tag  •  ${formatSeconds(clip.durationMs)}",
                    color = SautiColors.InkSecondary,
                    fontSize = 12.sp,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SmallRoundAction(icon = SautiIcons.Share, tint = SautiColors.AccentBlue, onClick = onShare)
            SmallRoundAction(
                icon = SautiIcons.Phone,
                tint = if (clip.isPinnedToCallDeck) SautiColors.ReadyGreen else SautiColors.InkSecondary,
                onClick = onPin,
            )
            SmallRoundAction(icon = SautiIcons.Trash, tint = SautiColors.RecordRed, onClick = onDelete)
        }
    }
}

@Composable
private fun SmallRoundAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(SautiColors.SurfaceSubtle)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp),
        )
    }
}
