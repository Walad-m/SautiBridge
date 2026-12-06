package com.sautibridge.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sautibridge.app.SautiBridgeController
import com.sautibridge.app.SautiUiState
import com.sautibridge.app.model.CleaningSettings
import kotlin.math.roundToInt

/**
 * Voice Note Studio: record at your own pace without rushing, auto-trim silent blocks,
 * or generate a natural voice note from text and share directly to WhatsApp/Telegram.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceStudioScreen(
    state: SautiUiState,
    cleaningSettings: CleaningSettings,
    hasApiKey: Boolean,
    controller: SautiBridgeController,
) {
    var modeTypeToVoice by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Mode switch pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SautiColors.Surface, RoundedCornerShape(12.dp))
                .border(1.dp, SautiColors.Border, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ModePillButton(
                label = "Clean My Real Voice",
                selected = !modeTypeToVoice,
                onClick = { modeTypeToVoice = false },
                modifier = Modifier.weight(1f),
            )
            ModePillButton(
                label = "Type -> Voice Note",
                selected = modeTypeToVoice,
                onClick = { modeTypeToVoice = true },
                modifier = Modifier.weight(1f),
            )
        }

        if (!modeTypeToVoice) {
            RecordRealVoiceCard(state = state, controller = controller)
        } else {
            TypeToVoiceCard(state = state, hasApiKey = hasApiKey, controller = controller)
        }

        // Before/After Waveform & Actions
        val stats = state.cleanResult?.stats
        if (stats != null) {
            WaveformComparisonCard(stats = stats)

            // Playback & Export Controls
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        if (state.isSpeaking) controller.stopPlayback() else controller.playCleanedTake()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SautiColors.Emerald),
                ) {
                    Text(
                        text = if (state.isSpeaking) "Stop Audio" else "Play Cleaned Voice",
                        color = Color(0xFF071A10),
                        fontWeight = FontWeight.Bold,
                    )
                }

                OutlinedButton(onClick = { controller.playRawTake() }) {
                    Text("Hear Original", color = SautiColors.TextPrimary)
                }

                Button(
                    onClick = { controller.shareCurrentTake() },
                    colors = ButtonDefaults.buttonColors(containerColor = SautiColors.Terracotta),
                ) {
                    Text(
                        text = if (controller.isDesktop) "Export .WAV" else "Share to WhatsApp",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Optional AI False-Start Detection
            GeminiFalseStartCard(
                state = state,
                hasApiKey = hasApiKey,
                controller = controller,
            )

            // DSP Tuning Controls
            DspTuningCard(
                settings = cleaningSettings,
                onUpdate = controller::updateCleaningSettings,
            )

            // Save to Personal Voice Bank
            SaveToBankCard(state = state, controller = controller)
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun ModePillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(9.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) SautiColors.Terracotta else Color.Transparent,
            contentColor = if (selected) Color(0xFF1A1008) else SautiColors.TextSecondary,
        ),
        elevation = null,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun RecordRealVoiceCard(
    state: SautiUiState,
    controller: SautiBridgeController,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SautiColors.Surface, RoundedCornerShape(14.dp))
            .border(1.dp, SautiColors.Border, RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "Speak at your own pace — zero pressure",
            color = SautiColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Pause or block as long as you need while recording. Pure-Kotlin DSP automatically compresses dead-air blocks into smooth natural pauses in 100% your real voice.",
            color = SautiColors.TextSecondary,
            fontSize = 13.sp,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = { controller.toggleStudioRecording() },
                modifier = Modifier.weight(1f).height(48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.isRecording) SautiColors.CoralAlert else SautiColors.Terracotta,
                ),
            ) {
                Text(
                    text = if (state.isRecording && state.recordingTargetPhraseId == null) {
                        "Stop & Auto-Clean"
                    } else {
                        "Record Real Take"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }

            OutlinedButton(
                onClick = { controller.loadDemoStammeredTake(silentStatus = false) },
                enabled = !state.isRecording,
                modifier = Modifier.height(48.dp),
            ) {
                Text("Demo Take", color = SautiColors.WarmGold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun TypeToVoiceCard(
    state: SautiUiState,
    hasApiKey: Boolean,
    controller: SautiBridgeController,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SautiColors.Surface, RoundedCornerShape(14.dp))
            .border(1.dp, SautiColors.Border, RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "Generate a clean voice note without speaking",
            color = SautiColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = if (hasApiKey) {
                "Uses Gemini Flash TTS styled to your accent and cadence profile."
            } else {
                "Offline mode: uses device TTS preview. Add a free Gemini API key in Voice Profile to export natural .wav clips."
            },
            color = SautiColors.TextSecondary,
            fontSize = 13.sp,
        )
        OutlinedTextField(
            value = state.ttsDraftText,
            onValueChange = controller::updateTtsDraftText,
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            placeholder = { Text("Type what you want to say on WhatsApp or Telegram...") },
        )
        Button(
            onClick = { controller.generateVoiceNoteFromText() },
            enabled = !state.isGeneratingSpeech,
            modifier = Modifier.fillMaxWidth().height(46.dp),
            colors = ButtonDefaults.buttonColors(containerColor = SautiColors.Terracotta),
        ) {
            if (state.isGeneratingSpeech) {
                CircularProgressIndicator(
                    color = Color(0xFF1A1008),
                    strokeWidth = 2.dp,
                    modifier = Modifier.height(20.dp),
                )
            } else {
                Text(
                    text = if (hasApiKey) "Generate Voice Note" else "Preview with Device TTS",
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun GeminiFalseStartCard(
    state: SautiUiState,
    hasApiKey: Boolean,
    controller: SautiBridgeController,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SautiColors.Surface, RoundedCornerShape(14.dp))
            .border(1.dp, SautiColors.Border, RoundedCornerShape(14.dp))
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
                    text = "Smart False-Start Trim (Gemini Audio)",
                    color = SautiColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (hasApiKey) {
                        "Finds restarted sentences so you can drop false starts from your real audio."
                    } else {
                        "Optional: add a Gemini key in Voice Profile for restart detection."
                    },
                    color = SautiColors.TextMuted,
                    fontSize = 12.sp,
                )
            }
            OutlinedButton(
                onClick = { controller.analyzeTakeWithGemini() },
                enabled = !state.isAnalyzingTake,
            ) {
                Text(if (state.isAnalyzingTake) "Scanning..." else "Analyze", color = SautiColors.WarmGold)
            }
        }

        val analysis = state.takeAnalysis
        if (analysis != null) {
            Text(
                text = "Transcript (${analysis.detectedLanguage}): \"${analysis.transcript}\"",
                color = SautiColors.TextSecondary,
                fontSize = 12.sp,
            )
            if (analysis.suggestedCutRangesMs.isNotEmpty()) {
                TextButton(onClick = { controller.toggleApplyFalseStartCuts() }) {
                    Text(
                        text = if (state.appliedFalseStartCuts) {
                            "Revert ${analysis.suggestedCutRangesMs.size} false-start cut(s)"
                        } else {
                            "Apply ${analysis.suggestedCutRangesMs.size} false-start cut(s)"
                        },
                        color = SautiColors.Emerald,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun DspTuningCard(
    settings: CleaningSettings,
    onUpdate: ((CleaningSettings) -> CleaningSettings) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SautiColors.Surface, RoundedCornerShape(14.dp))
            .border(1.dp, SautiColors.Border, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "Block-Cleanup Tuning",
            color = SautiColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )

        Text(
            text = "Trim pauses longer than ${settings.minSilenceToTrimMs} ms -> keep ${settings.keptPauseMs} ms",
            color = SautiColors.TextSecondary,
            fontSize = 12.sp,
        )
        Slider(
            value = settings.minSilenceToTrimMs.toFloat(),
            onValueChange = { v ->
                onUpdate { it.copy(minSilenceToTrimMs = (v / 20f).roundToInt() * 20) }
            },
            valueRange = 280f..1400f,
            colors = SliderDefaults.colors(
                thumbColor = SautiColors.Terracotta,
                activeTrackColor = SautiColors.Terracotta,
            ),
        )

        Text(
            text = "Voice vs. Background Noise Sensitivity (${(settings.sensitivity * 100).roundToInt()}%)",
            color = SautiColors.TextSecondary,
            fontSize = 12.sp,
        )
        Slider(
            value = settings.sensitivity,
            onValueChange = { v -> onUpdate { it.copy(sensitivity = v) } },
            valueRange = 0.2f..0.9f,
            colors = SliderDefaults.colors(
                thumbColor = SautiColors.WarmGold,
                activeTrackColor = SautiColors.WarmGold,
            ),
        )
    }
}

@Composable
private fun SaveToBankCard(
    state: SautiUiState,
    controller: SautiBridgeController,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SautiColors.Surface, RoundedCornerShape(14.dp))
            .border(1.dp, SautiColors.Border, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Save to Personal Voice Bank",
            color = SautiColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
        OutlinedTextField(
            value = state.draftTitle,
            onValueChange = { controller.updateDraftMetadata(it, state.draftTranscript) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Clip Title (e.g., Bank Intro, Greeting)") },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { controller.saveCurrentTakeToVoiceBank(pinToCallDeck = false) },
                modifier = Modifier.weight(1f),
            ) {
                Text("Save Clip", color = SautiColors.TextPrimary)
            }
            Button(
                onClick = { controller.saveCurrentTakeToVoiceBank(pinToCallDeck = true) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = SautiColors.WarmGold),
            ) {
                Text("Save + Pin to Call Deck", color = Color(0xFF1A1407), fontWeight = FontWeight.Bold)
            }
        }
    }
}
