package com.sautibridge.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sautibridge.app.SautiBridgeController
import com.sautibridge.app.model.AudioClip
import com.sautibridge.app.model.VoiceSource

/**
 * Displays the user's saved real-voice and generated clips for quick playback, sharing, or pinning.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceBankScreen(
    clips: List<AudioClip>,
    controller: SautiBridgeController,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "My Voice Bank (${clips.size})",
            color = SautiColors.TextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Every cleaned clip you save builds a reusable library in your own voice — ready to share to WhatsApp or pin onto your Call Deck.",
            color = SautiColors.TextSecondary,
            fontSize = 13.sp,
        )

        if (clips.isEmpty()) {
            Text(
                text = "No saved clips yet. Record or generate a take in Voice Studio to build your voice bank.",
                color = SautiColors.TextMuted,
                fontSize = 13.sp,
            )
        } else {
            for (clip in clips) {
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
                        Text(
                            text = clip.title,
                            color = SautiColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        val sourceLabel = when (clip.source) {
                            VoiceSource.RECORDED_CLEANED -> "REAL VOICE"
                            VoiceSource.GEMINI_TTS -> "GEMINI TTS"
                            VoiceSource.DEMO_SAMPLE -> "DEMO"
                        }
                        Text(
                            text = "$sourceLabel • ${formatSeconds(clip.durationMs)}",
                            color = if (clip.source == VoiceSource.RECORDED_CLEANED) {
                                SautiColors.Emerald
                            } else {
                                SautiColors.WarmGold
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    if (clip.transcript.isNotBlank()) {
                        Text(
                            text = "\"${clip.transcript}\"",
                            color = SautiColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Button(
                            onClick = { controller.playClip(clip) },
                            colors = ButtonDefaults.buttonColors(containerColor = SautiColors.Emerald),
                        ) {
                            Text("Play", color = Color(0xFF071A10), fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = { controller.shareClip(clip) }) {
                            Text(
                                text = if (controller.isDesktop) "Export .WAV" else "Share",
                                color = SautiColors.TextPrimary,
                            )
                        }
                        OutlinedButton(onClick = { controller.pinClipToCallDeck(clip) }) {
                            Text(
                                text = if (clip.isPinnedToCallDeck) "Pinned" else "Pin to Call Deck",
                                color = SautiColors.WarmGold,
                            )
                        }
                        TextButton(onClick = { controller.repository.deleteClip(clip.id) }) {
                            Text("Delete", color = SautiColors.CoralAlert)
                        }
                    }
                }
            }
        }
    }
}
