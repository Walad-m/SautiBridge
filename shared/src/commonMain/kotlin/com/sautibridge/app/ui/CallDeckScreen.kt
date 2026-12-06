package com.sautibridge.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sautibridge.app.RecordingTarget
import com.sautibridge.app.SautiBridgeController
import com.sautibridge.app.SautiUiState
import com.sautibridge.app.model.AudioOutputDevice
import com.sautibridge.app.model.PhraseCategory
import com.sautibridge.app.model.QuickPhrase

/**
 * Calm Apple Live Speech-inspired call screen: type, whisper, or tap saved real-voice phrases
 * to speak clearly during phone, WhatsApp Desktop, Zoom, or Meet calls.
 */
@Composable
fun CallDeckScreen(
    state: SautiUiState,
    phrases: List<QuickPhrase>,
    selectedOutputDeviceId: String,
    controller: SautiBridgeController,
) {
    var showAudioSheet by remember { mutableStateOf(false) }
    var showAddPhraseDialog by remember { mutableStateOf(false) }
    var newLabel by remember { mutableStateOf("") }
    var newSpokenText by remember { mutableStateOf("") }

    val activeDevice = state.outputDevices.firstOrNull { it.id == selectedOutputDeviceId }
        ?: state.outputDevices.firstOrNull()
    val isWhisperRecording = state.isRecording && state.recordingTarget == RecordingTarget.CALL_WHISPER

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Header + Compact Audio Output Pill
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
                    text = "Calls",
                    color = SautiColors.InkPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                )
                Text(
                    text = "Speak clearly in real time — type, whisper, or tap.",
                    color = SautiColors.InkSecondary,
                    fontSize = 14.sp,
                )
            }

            AudioRoutePill(
                device = activeDevice,
                onClick = {
                    controller.refreshOutputDevices()
                    showAudioSheet = true
                },
            )
        }

        // Live Speak Composer Card
        AppleCard(padding = 18.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Live Speak",
                    color = SautiColors.InkPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (state.isSpeaking) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(SautiColors.RecordRedSoft)
                            .clickable(onClick = controller::stopPlayback)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = SautiIcons.Stop,
                            contentDescription = "Stop",
                            tint = SautiColors.RecordRed,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = "Stop",
                            color = SautiColors.RecordRed,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.callDeckInput,
                onValueChange = controller::updateCallDeckInput,
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                shape = RoundedCornerShape(16.dp),
                placeholder = {
                    Text(
                        text = "Type a sentence or quick note (e.g. \"call back at 4pm\")...",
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
                // Whisper-to-speak button
                ApplePillButton(
                    label = if (isWhisperRecording) "Stop & Speak" else "Whisper",
                    icon = if (isWhisperRecording) SautiIcons.Stop else SautiIcons.Mic,
                    containerColor = if (isWhisperRecording) SautiColors.RecordRed else SautiColors.SurfaceSubtle,
                    contentColor = if (isWhisperRecording) Color.White else SautiColors.InkPrimary,
                    onClick = controller::toggleCallWhisperRecording,
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ApplePillButton(
                        label = "Polish",
                        icon = SautiIcons.Sparkles,
                        containerColor = SautiColors.AccentIndigoSoft,
                        contentColor = SautiColors.AccentIndigo,
                        enabled = !state.isProcessingCallLine && state.callDeckInput.isNotBlank(),
                        onClick = { controller.speakCallDeckInput(expandShorthand = true) },
                    )

                    if (state.isProcessingCallLine) {
                        Box(
                            modifier = Modifier.size(40.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = SautiColors.AccentBlue,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    } else {
                        ApplePillButton(
                            label = "Speak",
                            icon = SautiIcons.Play,
                            enabled = state.callDeckInput.isNotBlank(),
                            onClick = { controller.speakCallDeckInput(expandShorthand = false) },
                        )
                    }
                }
            }
        }

        // Quick Phrases Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Quick Phrases",
                    color = SautiColors.InkPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.3).sp,
                )
                Text(
                    text = "Tap any card to speak instantly, or tap the mic to save it in your own voice.",
                    color = SautiColors.InkSecondary,
                    fontSize = 12.sp,
                )
            }
            ApplePillButton(
                label = "Add",
                icon = SautiIcons.Plus,
                containerColor = SautiColors.Surface,
                contentColor = SautiColors.InkPrimary,
                borderColor = SautiColors.Hairline,
                onClick = { showAddPhraseDialog = true },
            )
        }

        // Balanced Responsive Grid: 2 equal columns on Desktop/tablet, full-width cards on phones
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columns = if (maxWidth >= 480.dp) 2 else 1
            val rows = phrases.chunked(columns)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (rowItems in rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        for (phrase in rowItems) {
                            val isRecordingThis = state.isRecording &&
                                state.recordingTarget == RecordingTarget.PHRASE_TILE &&
                                state.recordingTargetPhraseId == phrase.id
                            PhraseTileCard(
                                phrase = phrase,
                                isRecordingThis = isRecordingThis,
                                isAnyRecording = state.isRecording,
                                onSpeak = { controller.triggerQuickPhrase(phrase) },
                                onRecordRealVoice = { controller.togglePhraseVoiceRecording(phrase.id) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowItems.size < columns) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (state.recentCallLines.isNotEmpty()) {
            AppleCard(padding = 16.dp) {
                Text(
                    text = "Recently Spoken",
                    color = SautiColors.InkSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                for (line in state.recentCallLines) {
                    Text(
                        text = line,
                        color = SautiColors.InkPrimary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    // Audio Output Picker & Clean Call Setup Dialog
    if (showAudioSheet) {
        AlertDialog(
            onDismissRequest = { showAudioSheet = false },
            containerColor = SautiColors.Surface,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = "Call Audio Output",
                    color = SautiColors.InkPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (device in state.outputDevices) {
                        val selected = device.id == selectedOutputDeviceId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) SautiColors.AccentBlueSoft else SautiColors.Canvas)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) SautiColors.AccentBlue else SautiColors.HairlineSoft,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable {
                                    controller.selectOutputDevice(device.id)
                                    showAudioSheet = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = device.name,
                                    color = SautiColors.InkPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (device.isVirtualMicCandidate) {
                                    Text(
                                        text = "Virtual call mic detected",
                                        color = SautiColors.ReadyGreen,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                            if (selected) {
                                Icon(
                                    imageVector = SautiIcons.Check,
                                    contentDescription = "Selected",
                                    tint = SautiColors.AccentBlue,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    Text(
                        text = if (controller.isDesktop) {
                            "Tip for WhatsApp Desktop, Zoom & Meet: install VB-Cable, pick 'CABLE Input' above, and choose 'CABLE Output' as your call microphone."
                        } else {
                            "On Android, tap phrases over speakerphone or headset, or use Voice Notes to share clean recordings directly into WhatsApp."
                        },
                        color = SautiColors.InkSecondary,
                        fontSize = 12.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAudioSheet = false }) {
                    Text("Done", color = SautiColors.AccentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }

    // Add Custom Phrase Modal Dialog
    if (showAddPhraseDialog) {
        AlertDialog(
            onDismissRequest = { showAddPhraseDialog = false },
            containerColor = SautiColors.Surface,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = "New Call Phrase",
                    color = SautiColors.InkPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newLabel,
                        onValueChange = { newLabel = it },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        label = { Text("Short label (e.g. Introduce myself)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = newSpokenText,
                        onValueChange = { newSpokenText = it },
                        minLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        label = { Text("What should be spoken") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        controller.addCustomQuickPhrase(newLabel, newSpokenText, PhraseCategory.CUSTOM)
                        newLabel = ""
                        newSpokenText = ""
                        showAddPhraseDialog = false
                    },
                    enabled = newSpokenText.isNotBlank(),
                ) {
                    Text("Save", color = SautiColors.AccentBlue, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddPhraseDialog = false }) {
                    Text("Cancel", color = SautiColors.InkSecondary)
                }
            },
        )
    }
}

@Composable
private fun AudioRoutePill(
    device: AudioOutputDevice?,
    onClick: () -> Unit,
) {
    val isVirtual = device?.isVirtualMicCandidate == true
    val friendlyLabel = when {
        isVirtual -> "Virtual Mic"
        device == null -> "Speakers"
        device.name.contains("Primary Sound Driver", ignoreCase = true) -> "Speakers"
        device.name.contains("Default", ignoreCase = true) -> "Speakers"
        else -> device.name
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(if (isVirtual) SautiColors.ReadyGreenSoft else SautiColors.Surface)
            .border(
                width = 1.dp,
                color = if (isVirtual) SautiColors.ReadyGreen.copy(alpha = 0.45f) else SautiColors.Hairline,
                shape = RoundedCornerShape(99.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = SautiIcons.Speaker,
            contentDescription = "Output device",
            tint = if (isVirtual) SautiColors.ReadyGreen else SautiColors.InkSecondary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = friendlyLabel,
            color = if (isVirtual) SautiColors.ReadyGreen else SautiColors.InkPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 140.dp),
        )
    }
}

@Composable
private fun PhraseTileCard(
    phrase: QuickPhrase,
    isRecordingThis: Boolean,
    isAnyRecording: Boolean,
    onSpeak: () -> Unit,
    onRecordRealVoice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasRealVoice = phrase.linkedClipId != null
    Column(
        modifier = modifier
            .shadow(
                elevation = 5.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = Color.Black.copy(alpha = 0.04f),
                spotColor = Color.Black.copy(alpha = 0.05f),
            )
            .clip(RoundedCornerShape(18.dp))
            .background(SautiColors.Surface)
            .border(1.dp, SautiColors.Hairline, RoundedCornerShape(18.dp))
            .clickable(enabled = !isAnyRecording, onClick = onSpeak)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SoftBadge(
                text = if (hasRealVoice) "Your Voice" else "Instant",
                bgColor = if (hasRealVoice) SautiColors.ReadyGreenSoft else SautiColors.AccentBlueSoft,
                textColor = if (hasRealVoice) SautiColors.ReadyGreen else SautiColors.AccentBlue,
            )

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (isRecordingThis) SautiColors.RecordRed else SautiColors.SurfaceSubtle)
                    .clickable(enabled = !isAnyRecording || isRecordingThis, onClick = onRecordRealVoice),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isRecordingThis) SautiIcons.Stop else SautiIcons.Mic,
                    contentDescription = "Record in your real voice",
                    tint = if (isRecordingThis) Color.White else SautiColors.InkSecondary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        Text(
            text = phrase.label,
            color = SautiColors.InkPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Text(
            text = phrase.spokenText,
            color = SautiColors.InkSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
