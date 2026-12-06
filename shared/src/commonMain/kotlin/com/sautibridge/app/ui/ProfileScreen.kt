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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sautibridge.app.SautiBridgeController
import com.sautibridge.app.SautiUiState
import com.sautibridge.app.model.AccentPresets
import com.sautibridge.app.model.AppSettings

/**
 * Voice identity, African & global accent tuning, Gemini API setup, and optional voice replication.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    settings: AppSettings,
    state: SautiUiState,
    controller: SautiBridgeController,
) {
    var revealKey by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // API Key Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SautiColors.Surface, RoundedCornerShape(14.dp))
                .border(1.dp, SautiColors.Border, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Gemini API Key (Free Tier Supported)",
                color = SautiColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Stored only locally on your device. Enables Gemini Flash TTS voice generation, shorthand expansion, and audio false-start detection. Leave blank to run in Offline / Device-TTS Mode.",
                color = SautiColors.TextSecondary,
                fontSize = 12.sp,
            )
            OutlinedTextField(
                value = settings.geminiApiKey,
                onValueChange = { key -> controller.updateSettings { it.copy(geminiApiKey = key.trim()) } },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Google AI Studio API Key") },
                visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { revealKey = !revealKey }) {
                        Text(if (revealKey) "Hide" else "Show", color = SautiColors.WarmGold, fontSize = 12.sp)
                    }
                },
            )
        }

        // Accent & Cultural Voice Style Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SautiColors.Surface, RoundedCornerShape(14.dp))
                .border(1.dp, SautiColors.Border, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Voice Identity & Accent Presets",
                color = SautiColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Sound natural to who you are — from West, East, and South African English cadences to Francophone and global tones.",
                color = SautiColors.TextSecondary,
                fontSize = 12.sp,
            )

            OutlinedTextField(
                value = settings.voiceProfile.speakerName,
                onValueChange = { name -> controller.updateVoiceProfile { it.copy(speakerName = name) } },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Your Name (for intro templates)") },
            )

            Text("Regional Cadence Preset", color = SautiColors.TextSecondary, fontSize = 12.sp)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for ((label, promptHint) in AccentPresets.presets) {
                    val selected = settings.voiceProfile.accentStyle == promptHint
                    FilterChip(
                        selected = selected,
                        onClick = { controller.updateVoiceProfile { it.copy(accentStyle = promptHint) } },
                        label = { Text(label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SautiColors.Terracotta,
                            selectedLabelColor = Color(0xFF1A1008),
                        ),
                    )
                }
            }

            OutlinedTextField(
                value = settings.voiceProfile.accentStyle,
                onValueChange = { style -> controller.updateVoiceProfile { it.copy(accentStyle = style) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Custom Accent & Style Direction") },
            )

            Text("Base Gemini Voice", color = SautiColors.TextSecondary, fontSize = 12.sp)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for ((voiceName, desc) in AccentPresets.geminiVoices) {
                    val selected = settings.voiceProfile.geminiVoiceName == voiceName
                    FilterChip(
                        selected = selected,
                        onClick = { controller.updateVoiceProfile { it.copy(geminiVoiceName = voiceName) } },
                        label = { Text("$voiceName ($desc)", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SautiColors.WarmGold,
                            selectedLabelColor = Color(0xFF1A1407),
                        ),
                    )
                }
            }
        }

        // Optional Paid Tier 3 Voice Replication Hook
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SautiColors.Surface, RoundedCornerShape(14.dp))
                .border(1.dp, SautiColors.Border, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Voice Replication (Optional Tier-3 Upgrade)",
                color = SautiColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "On the Free Gemini Tier, SautiBridge captures your voice over time via your Real-Voice Call Bank + regional TTS styling. If you have a Paid Tier 3 Gemini key, you can also register a cloned voice ID via /v1beta/voices.",
                color = SautiColors.TextSecondary,
                fontSize = 12.sp,
            )

            OutlinedTextField(
                value = settings.voiceProfile.replicatedVoiceId,
                onValueChange = { id -> controller.updateVoiceProfile { it.copy(replicatedVoiceId = id.trim()) } },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Replicated Voice ID (e.g., voice_abc123 — optional)") },
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { controller.registerVoiceReplicationFromCurrentTake() },
                    enabled = !state.isRegisteringVoiceClone,
                    colors = ButtonDefaults.buttonColors(containerColor = SautiColors.SurfaceElevated),
                ) {
                    Text(
                        text = if (state.isRegisteringVoiceClone) "Registering..." else "Register Current Take",
                        color = SautiColors.WarmGold,
                        fontSize = 12.sp,
                    )
                }
                if (settings.voiceProfile.replicatedVoiceId.isNotBlank()) {
                    OutlinedButton(
                        onClick = { controller.updateVoiceProfile { it.copy(replicatedVoiceId = "") } },
                    ) {
                        Text("Clear ID", color = SautiColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}
