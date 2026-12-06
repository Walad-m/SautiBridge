package com.sautibridge.app.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sautibridge.app.RecordingTarget
import com.sautibridge.app.SautiBridgeController
import com.sautibridge.app.SautiUiState
import com.sautibridge.app.model.CleaningSettings
import com.sautibridge.app.model.VoiceSource
import kotlin.math.roundToInt

/**
 * Primary Voice Notes experience: speak or whisper at your own pace, or type a message,
 * preview in a clean audio bubble, and share directly to WhatsApp or Telegram.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceStudioScreen(
    state: SautiUiState,
    micLevel: Float,
    playbackProgress: Float,
    cleaningSettings: CleaningSettings,
    voiceEngineLabel: String,
    controller: SautiBridgeController,
) {
    var selectedMode by remember { mutableStateOf(0) } // 0 = Speak, 1 = Type
    var showAdjustments by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Header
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
                    text = "Voice Notes",
                    color = SautiColors.InkPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                )
                Text(
                    text = "Speak, whisper, or type — share clearly anywhere.",
                    color = SautiColors.InkSecondary,
                    fontSize = 14.sp,
                )
            }
            SoftBadge(
                text = voiceEngineLabel,
                bgColor = SautiColors.AccentBlueSoft,
                textColor = SautiColors.AccentBlue,
            )
        }

        // Apple Segmented Switch
        AppleSegmentedControl(
            options = listOf("Speak or Whisper", "Type to Voice"),
            selectedIndex = selectedMode,
            onSelect = { selectedMode = it },
            modifier = Modifier.fillMaxWidth(),
        )

        // Hero Card
        if (selectedMode == 0) {
            SpeakHeroCard(
                isRecording = state.isRecording && state.recordingTarget == RecordingTarget.VOICE_NOTE,
                elapsedMs = state.recordingElapsedMs,
                micLevel = micLevel,
                onToggleRecord = controller::toggleStudioRecording,
            )
        } else {
            TypeHeroCard(
                text = state.ttsDraftText,
                isGenerating = state.isGeneratingSpeech,
                voiceEngineLabel = voiceEngineLabel,
                onTextChange = controller::updateTtsDraftText,
                onGenerate = controller::generateVoiceNoteFromText,
            )
        }

        // Playable Audio Bubble Result
        val stats = state.cleanResult?.stats
        if (stats != null) {
            AppleCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = when (state.activeSource) {
                                VoiceSource.CLONED_VOICE -> "Your Cloned Voice"
                                VoiceSource.RECORDED_CLEANED -> "Your Recording"
                                else -> "Ready to Share"
                            },
                            color = SautiColors.InkPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val summary = if (state.activeSource == VoiceSource.RECORDED_CLEANED && stats.blocksTrimmedCount > 0) {
                            "${stats.blocksTrimmedCount} long pause(s) smoothed • saved ${formatSeconds(stats.savedMs)}"
                        } else {
                            "Clear audio • ${formatSeconds(stats.cleanedDurationMs)}"
                        }
                        Text(
                            text = summary,
                            color = if (stats.blocksTrimmedCount > 0) SautiColors.ReadyGreen else SautiColors.InkSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    if (state.activeSource == VoiceSource.RECORDED_CLEANED) {
                        Row(
                            modifier = Modifier
                                .background(SautiColors.SurfaceSubtle, RoundedCornerShape(10.dp))
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            MiniTogglePill(
                                label = "Smoothed",
                                active = !state.playingOriginalPreview,
                                onClick = { controller.togglePreviewMode(playOriginal = false) },
                            )
                            MiniTogglePill(
                                label = "Original",
                                active = state.playingOriginalPreview,
                                onClick = { controller.togglePreviewMode(playOriginal = true) },
                            )
                        }
                    }
                }

                // Audio Bubble
                val showOriginal = state.playingOriginalPreview && state.activeSource == VoiceSource.RECORDED_CLEANED
                AudioBubblePlayer(
                    peaks = if (showOriginal) stats.waveformBefore else stats.waveformAfter,
                    durationMs = if (showOriginal) stats.originalDurationMs else stats.cleanedDurationMs,
                    isPlaying = state.isSpeaking,
                    progress = playbackProgress,
                    removedRanges = if (showOriginal) stats.removedRangesMs else emptyList(),
                    totalDurationForRangesMs = stats.originalDurationMs,
                    onTogglePlay = controller::togglePlayCurrentNote,
                )

                if (state.draftTranscript.isNotBlank()) {
                    Text(
                        text = "\"${state.draftTranscript}\"",
                        color = SautiColors.InkSecondary,
                        fontSize = 13.sp,
                    )
                }

                // Clean Action Strip
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ApplePillButton(
                        label = if (controller.isDesktop) "Export for WhatsApp" else "Share to WhatsApp",
                        icon = SautiIcons.Share,
                        containerColor = SautiColors.AccentBlue,
                        contentColor = Color.White,
                        onClick = controller::shareCurrentTake,
                    )

                    if (state.activeSource == VoiceSource.RECORDED_CLEANED) {
                        ApplePillButton(
                            label = if (state.isRebuildingVoice) "Smoothing..." else "Rebuild Smooth Voice",
                            icon = SautiIcons.Sparkles,
                            containerColor = SautiColors.AccentIndigoSoft,
                            contentColor = SautiColors.AccentIndigo,
                            enabled = !state.isRebuildingVoice,
                            onClick = controller::rebuildTakeInSmoothVoice,
                        )
                    }

                    ApplePillButton(
                        label = "Save",
                        icon = SautiIcons.Bookmark,
                        containerColor = SautiColors.SurfaceSubtle,
                        contentColor = SautiColors.InkPrimary,
                        onClick = { controller.saveCurrentTakeToLibrary(pinToCallDeck = false) },
                    )

                    if (state.activeSource == VoiceSource.RECORDED_CLEANED) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (showAdjustments) SautiColors.AccentBlueSoft else SautiColors.SurfaceSubtle,
                                )
                                .clickable { showAdjustments = !showAdjustments },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = SautiIcons.Sliders,
                                contentDescription = "Adjust pause smoothing",
                                tint = if (showAdjustments) SautiColors.AccentBlue else SautiColors.InkSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // Optional Subtle Pause-Tuning Drawer (Hidden by default to keep UI calm)
                AnimatedVisibility(visible = showAdjustments && state.activeSource == VoiceSource.RECORDED_CLEANED) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .background(SautiColors.Canvas, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Pause smoothing threshold (${cleaningSettings.minSilenceToTrimMs} ms)",
                            color = SautiColors.InkSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Slider(
                            value = cleaningSettings.minSilenceToTrimMs.toFloat(),
                            onValueChange = { v ->
                                controller.updateCleaningSettings {
                                    it.copy(minSilenceToTrimMs = (v / 20f).roundToInt() * 20)
                                }
                            },
                            valueRange = 280f..1400f,
                            colors = SliderDefaults.colors(
                                thumbColor = SautiColors.AccentBlue,
                                activeTrackColor = SautiColors.AccentBlue,
                            ),
                        )
                        Text(
                            text = "Room noise sensitivity (${(cleaningSettings.sensitivity * 100).roundToInt()}%)",
                            color = SautiColors.InkSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Slider(
                            value = cleaningSettings.sensitivity,
                            onValueChange = { v ->
                                controller.updateCleaningSettings { it.copy(sensitivity = v) }
                            },
                            valueRange = 0.2f..0.9f,
                            colors = SliderDefaults.colors(
                                thumbColor = SautiColors.AccentBlue,
                                activeTrackColor = SautiColors.AccentBlue,
                            ),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun SpeakHeroCard(
    isRecording: Boolean,
    elapsedMs: Long,
    micLevel: Float,
    onToggleRecord: () -> Unit,
) {
    AppleCard(padding = 26.dp) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (isRecording) {
                SoftBadge(
                    text = "Listening  •  ${formatClockDuration(elapsedMs)}",
                    bgColor = SautiColors.RecordRedSoft,
                    textColor = SautiColors.RecordRed,
                )
            } else {
                Text(
                    text = "Take your time.",
                    color = SautiColors.InkPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.4).sp,
                )
            }

            PulsingVoiceOrb(
                isRecording = isRecording,
                micLevel = micLevel,
                onClick = onToggleRecord,
            )

            Text(
                text = if (isRecording) {
                    "Pause or block as long as you need — tap the square when finished."
                } else {
                    "Tap the mic to speak normally or whisper quietly.\nSilent blocks are trimmed smoothly in your own voice."
                },
                color = SautiColors.InkSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun TypeHeroCard(
    text: String,
    isGenerating: Boolean,
    voiceEngineLabel: String,
    onTextChange: (String) -> Unit,
    onGenerate: () -> Unit,
) {
    AppleCard(padding = 20.dp) {
        Text(
            text = "Write your message",
            color = SautiColors.InkPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            shape = RoundedCornerShape(16.dp),
            placeholder = {
                Text(
                    text = "Type what you'd like to send as a voice note...",
                    color = SautiColors.InkTertiary,
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SautiColors.Canvas,
                unfocusedContainerColor = SautiColors.Canvas,
                focusedBorderColor = SautiColors.AccentBlue,
                unfocusedBorderColor = SautiColors.HairlineSoft,
            ),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Speaking with $voiceEngineLabel",
                color = SautiColors.InkTertiary,
                fontSize = 12.sp,
            )
            if (isGenerating) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(
                        color = SautiColors.AccentBlue,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    Text("Creating...", color = SautiColors.AccentBlue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            } else {
                ApplePillButton(
                    label = "Create Voice Note",
                    icon = SautiIcons.Waveform,
                    enabled = text.isNotBlank(),
                    onClick = onGenerate,
                )
            }
        }
    }
}

@Composable
private fun MiniTogglePill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) SautiColors.Surface else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            color = if (active) SautiColors.InkPrimary else SautiColors.InkSecondary,
        )
    }
}
