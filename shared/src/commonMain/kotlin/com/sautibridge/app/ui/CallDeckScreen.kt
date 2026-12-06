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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sautibridge.app.SautiBridgeController
import com.sautibridge.app.SautiUiState
import com.sautibridge.app.model.AudioOutputDevice
import com.sautibridge.app.model.PhraseCategory
import com.sautibridge.app.model.QuickPhrase

/**
 * Live Call Deck: type or tap saved real-voice phrases to speak seamlessly during calls.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CallDeckScreen(
    state: SautiUiState,
    phrases: List<QuickPhrase>,
    selectedOutputDeviceId: String,
    hasApiKey: Boolean,
    controller: SautiBridgeController,
) {
    var showAddPhrase by remember { mutableStateOf(false) }
    var showRoutingGuide by remember { mutableStateOf(false) }
    var newLabel by remember { mutableStateOf("") }
    var newSpokenText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Output / Virtual Mic Routing Banner
        OutputRoutingBanner(
            isDesktop = controller.isDesktop,
            devices = state.outputDevices,
            selectedDeviceId = selectedOutputDeviceId,
            showGuide = showRoutingGuide,
            onToggleGuide = { showRoutingGuide = !showRoutingGuide },
            onRefresh = controller::refreshOutputDevices,
            onSelectDevice = controller::selectOutputDevice,
        )

        // Live Type-to-Call Box
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SautiColors.Surface, RoundedCornerShape(14.dp))
                .border(1.dp, SautiColors.Border, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Live Type-to-Call",
                    color = SautiColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (state.isSpeaking) {
                    TextButton(onClick = controller::stopPlayback) {
                        Text("Stop Speaking", color = SautiColors.CoralAlert, fontWeight = FontWeight.Bold)
                    }
                }
            }

            OutlinedTextField(
                value = state.callDeckInput,
                onValueChange = controller::updateCallDeckInput,
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                placeholder = {
                    Text("Type full line OR shorthand like \"confirm transfer 2pm\"...")
                },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { controller.speakCallDeckInput(expandShorthand = false) },
                    enabled = !state.isProcessingCallLine && state.callDeckInput.isNotBlank(),
                    modifier = Modifier.weight(1f).height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SautiColors.Terracotta),
                ) {
                    if (state.isProcessingCallLine) {
                        CircularProgressIndicator(
                            color = Color(0xFF1A1008),
                            strokeWidth = 2.dp,
                            modifier = Modifier.height(18.dp),
                        )
                    } else {
                        Text("Speak Exact Line", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                OutlinedButton(
                    onClick = { controller.speakCallDeckInput(expandShorthand = true) },
                    enabled = !state.isProcessingCallLine && state.callDeckInput.isNotBlank(),
                    modifier = Modifier.weight(1f).height(44.dp),
                ) {
                    Text(
                        text = if (hasApiKey) "Expand & Speak (AI)" else "Expand Shorthand",
                        color = SautiColors.WarmGold,
                        fontSize = 13.sp,
                    )
                }
            }
        }

        // Quick-Tap Phrase Tiles Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Quick Call Tiles",
                    color = SautiColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (controller.isDesktop) {
                        "Tap any tile or press Alt+1..9 • Record your real voice on any tile"
                    } else {
                        "Tap any tile to speak • Tap Rec to save it in your real voice"
                    },
                    color = SautiColors.TextMuted,
                    fontSize = 12.sp,
                )
            }
            OutlinedButton(onClick = { showAddPhrase = !showAddPhrase }) {
                Text(if (showAddPhrase) "Close" else "+ Phrase", color = SautiColors.WarmGold)
            }
        }

        if (showAddPhrase) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SautiColors.Surface, RoundedCornerShape(12.dp))
                    .border(1.dp, SautiColors.Border, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = newLabel,
                    onValueChange = { newLabel = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Tile Label (e.g., My Account Name)") },
                )
                OutlinedTextField(
                    value = newSpokenText,
                    onValueChange = { newSpokenText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Exact Phrase to Speak") },
                )
                Button(
                    onClick = {
                        controller.addCustomQuickPhrase(newLabel, newSpokenText, PhraseCategory.CUSTOM)
                        newLabel = ""
                        newSpokenText = ""
                        showAddPhrase = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SautiColors.Emerald),
                ) {
                    Text("Save Call Tile", color = Color(0xFF071A10), fontWeight = FontWeight.Bold)
                }
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for (phrase in phrases) {
                val isRecordingThis = state.isRecording && state.recordingTargetPhraseId == phrase.id
                QuickPhraseCard(
                    phrase = phrase,
                    isRecordingThis = isRecordingThis,
                    isAnyRecording = state.isRecording,
                    onSpeak = { controller.triggerQuickPhrase(phrase) },
                    onToggleRecord = { controller.togglePhraseVoiceRecording(phrase.id) },
                    modifier = Modifier.widthIn(min = 160.dp, max = 320.dp),
                )
            }
        }

        if (state.recentCallLines.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SautiColors.Surface, RoundedCornerShape(12.dp))
                    .border(1.dp, SautiColors.Border, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Recent Lines Spoken",
                    color = SautiColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                for (line in state.recentCallLines) {
                    Text(
                        text = "• $line",
                        color = SautiColors.TextMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun OutputRoutingBanner(
    isDesktop: Boolean,
    devices: List<AudioOutputDevice>,
    selectedDeviceId: String,
    showGuide: Boolean,
    onToggleGuide: () -> Unit,
    onRefresh: () -> Unit,
    onSelectDevice: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val activeDevice = devices.firstOrNull { it.id == selectedDeviceId } ?: devices.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SautiColors.Surface, RoundedCornerShape(14.dp))
            .border(
                width = 1.dp,
                color = if (activeDevice?.isVirtualMicCandidate == true) SautiColors.Emerald else SautiColors.Border,
                shape = RoundedCornerShape(14.dp),
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isDesktop) "Call Audio Output / Virtual Mic" else "Call Playback Device",
                    color = SautiColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = activeDevice?.name ?: "System Default Output",
                    color = if (activeDevice?.isVirtualMicCandidate == true) {
                        SautiColors.Emerald
                    } else {
                        SautiColors.TextSecondary
                    },
                    fontSize = 12.sp,
                )
            }

            if (devices.size > 1) {
                Box {
                    OutlinedButton(onClick = { expanded = true }) {
                        Text("Switch", color = SautiColors.WarmGold, fontSize = 12.sp)
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        for (device in devices) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (device.isVirtualMicCandidate) {
                                            "${device.name} (Virtual Mic)"
                                        } else {
                                            device.name
                                        },
                                    )
                                },
                                onClick = {
                                    expanded = false
                                    onSelectDevice(device.id)
                                },
                            )
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(onClick = onToggleGuide) {
                Text(
                    text = if (showGuide) "Hide Call Setup Guide" else if (isDesktop) {
                        "How to route into WhatsApp Desktop / Zoom?"
                    } else {
                        "Android Call Audio Note"
                    },
                    color = SautiColors.WarmGold,
                    fontSize = 12.sp,
                )
            }
            TextButton(onClick = onRefresh) {
                Text("Refresh Devices", color = SautiColors.TextSecondary, fontSize = 12.sp)
            }
        }

        if (showGuide) {
            val guideText = if (isDesktop) {
                "1. Install free VB-Cable (Windows) or PipeWire Virtual Mic (Linux).\n" +
                    "2. Click Switch above and pick 'CABLE Input (VB-Audio Virtual Cable)'.\n" +
                    "3. In WhatsApp Desktop, Zoom, or Meet, set Microphone to 'CABLE Output'.\n" +
                    "Everything you type or tap plays directly into your call cleanly."
            } else {
                "Stock Android locks cellular/WhatsApp live call microphones against third-party injection for OS security. " +
                    "On Android, use Speakerphone/headset assist for calls, or use 1-tap Share to send clean voice clips into WhatsApp chats. " +
                    "For invisible live call routing, run SautiBridge Desktop with WhatsApp Desktop, Zoom, or Meet."
            }
            Text(
                text = guideText,
                color = SautiColors.TextSecondary,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun QuickPhraseCard(
    phrase: QuickPhrase,
    isRecordingThis: Boolean,
    isAnyRecording: Boolean,
    onSpeak: () -> Unit,
    onToggleRecord: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasRealVoice = phrase.linkedClipId != null
    Column(
        modifier = modifier
            .background(SautiColors.SurfaceElevated, RoundedCornerShape(12.dp))
            .border(
                width = 1.dp,
                color = if (hasRealVoice) SautiColors.Emerald.copy(alpha = 0.6f) else SautiColors.Border,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(enabled = !isAnyRecording) { onSpeak() }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val badgeText = if (hasRealVoice) "MY REAL VOICE" else "TTS READY"
            val badgeColor = if (hasRealVoice) SautiColors.Emerald else SautiColors.WarmGold
            Text(
                text = badgeText,
                color = badgeColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
            if (phrase.hotkeyDigit != null) {
                Text(
                    text = "Alt+${phrase.hotkeyDigit}",
                    color = SautiColors.TextMuted,
                    fontSize = 10.sp,
                )
            }
        }

        Text(
            text = phrase.label,
            color = SautiColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = phrase.spokenText,
            color = SautiColors.TextSecondary,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Tap card to speak",
                color = SautiColors.Terracotta,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
            TextButton(
                onClick = onToggleRecord,
                enabled = !isAnyRecording || isRecordingThis,
            ) {
                Text(
                    text = if (isRecordingThis) "Stop & Save" else if (hasRealVoice) "Re-record" else "Rec My Voice",
                    color = if (isRecordingThis) SautiColors.CoralAlert else SautiColors.WarmGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
