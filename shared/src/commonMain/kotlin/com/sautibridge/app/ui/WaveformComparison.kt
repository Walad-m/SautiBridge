package com.sautibridge.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sautibridge.app.model.CleaningStats
import com.sautibridge.app.model.TimeRangeMs

/**
 * Renders before-and-after waveforms with trimmed speech-block regions highlighted.
 */
@Composable
fun WaveformComparisonCard(
    stats: CleaningStats,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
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
                text = "Original Take (${formatSeconds(stats.originalDurationMs)})",
                color = SautiColors.TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            if (stats.blocksTrimmedCount > 0) {
                Text(
                    text = "${stats.blocksTrimmedCount} block(s) trimmed • saved ${formatSeconds(stats.savedMs)}",
                    color = SautiColors.WarmGold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        WaveformBars(
            peaks = stats.waveformBefore,
            barColor = SautiColors.TextSecondary,
            highlightRanges = stats.removedRangesMs,
            totalDurationMs = stats.originalDurationMs,
            highlightColor = SautiColors.CoralAlert.copy(alpha = 0.28f),
        )

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Cleaned Output (${formatSeconds(stats.cleanedDurationMs)})",
                color = SautiColors.Emerald,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Crossfaded • Click-free",
                color = SautiColors.TextMuted,
                fontSize = 11.sp,
            )
        }

        WaveformBars(
            peaks = stats.waveformAfter,
            barColor = SautiColors.Emerald,
            highlightRanges = emptyList(),
            totalDurationMs = stats.cleanedDurationMs,
            highlightColor = Color.Transparent,
        )
    }
}

@Composable
private fun WaveformBars(
    peaks: List<Float>,
    barColor: Color,
    highlightRanges: List<TimeRangeMs>,
    totalDurationMs: Long,
    highlightColor: Color,
) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(SautiColors.Background, RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        if (totalDurationMs > 0L && highlightRanges.isNotEmpty()) {
            for (range in highlightRanges) {
                val leftFrac = (range.startMs.toFloat() / totalDurationMs).coerceIn(0f, 1f)
                val rightFrac = (range.endMs.toFloat() / totalDurationMs).coerceIn(leftFrac, 1f)
                val x = leftFrac * size.width
                val w = ((rightFrac - leftFrac) * size.width).coerceAtLeast(3f)
                drawRoundRect(
                    color = highlightColor,
                    topLeft = Offset(x, 0f),
                    size = Size(w, size.height),
                    cornerRadius = CornerRadius(4f, 4f),
                )
            }
        }

        if (peaks.isEmpty()) return@Canvas
        val slotWidth = size.width / peaks.size
        val barWidth = (slotWidth * 0.62f).coerceAtLeast(2f)
        val centerY = size.height / 2f

        for ((index, peak) in peaks.withIndex()) {
            val amplitude = (peak.coerceIn(0.05f, 1f) * (size.height * 0.9f))
            val x = index * slotWidth + (slotWidth - barWidth) / 2f
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, centerY - amplitude / 2f),
                size = Size(barWidth, amplitude),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

fun formatSeconds(ms: Long): String {
    val tenths = (ms.coerceAtLeast(0L) / 100L)
    val whole = tenths / 10L
    val dec = tenths % 10L
    return "${whole}.${dec}s"
}
