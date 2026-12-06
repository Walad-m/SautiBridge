package com.sautibridge.app.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sautibridge.app.model.TimeRangeMs

/**
 * Pure white floating surface with Apple-style hairline stroke and gentle ambient elevation.
 */
@Composable
fun AppleCard(
    modifier: Modifier = Modifier,
    padding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = Color.Black.copy(alpha = 0.04f),
                spotColor = Color.Black.copy(alpha = 0.05f),
            )
            .border(1.dp, SautiColors.Hairline, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = SautiColors.Surface,
    ) {
        Column(
            modifier = Modifier.padding(padding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/**
 * Apple iOS-style pill segmented switcher.
 */
@Composable
fun AppleSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .background(SautiColors.SurfaceSubtle, RoundedCornerShape(14.dp))
            .border(1.dp, SautiColors.HairlineSoft, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .then(
                        if (selected) {
                            Modifier
                                .shadow(
                                    elevation = 3.dp,
                                    shape = RoundedCornerShape(10.dp),
                                    ambientColor = Color.Black.copy(alpha = 0.06f),
                                    spotColor = Color.Black.copy(alpha = 0.08f),
                                )
                                .background(SautiColors.Surface, RoundedCornerShape(10.dp))
                        } else {
                            Modifier
                        },
                    )
                    .clickable { onSelect(index) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) SautiColors.InkPrimary else SautiColors.InkSecondary,
                )
            }
        }
    }
}

/**
 * Tactile Apple Voice Memos-inspired pulsing record orb responding smoothly to live mic level.
 */
@Composable
fun PulsingVoiceOrb(
    isRecording: Boolean,
    micLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val smoothLevel by animateFloatAsState(
        targetValue = if (isRecording) micLevel.coerceIn(0.08f, 1f) else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "micLevel",
    )
    val innerCorner by animateDpAsState(
        targetValue = if (isRecording) 10.dp else 30.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "orbCorner",
    )
    val innerSize by animateDpAsState(
        targetValue = if (isRecording) 26.dp else 56.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "orbSize",
    )

    Box(
        modifier = modifier.size(148.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Live concentric acoustic halos
        Canvas(modifier = Modifier.size(148.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            if (isRecording) {
                val outerR = 46.dp.toPx() + (smoothLevel * 26.dp.toPx())
                val midR = 40.dp.toPx() + (smoothLevel * 14.dp.toPx())
                drawCircle(
                    color = SautiColors.RecordRed.copy(alpha = 0.11f),
                    radius = outerR,
                    center = center,
                )
                drawCircle(
                    color = SautiColors.RecordRed.copy(alpha = 0.20f),
                    radius = midR,
                    center = center,
                )
            } else {
                drawCircle(
                    color = SautiColors.AccentBlue.copy(alpha = 0.08f),
                    radius = 54.dp.toPx(),
                    center = center,
                )
            }
        }

        // Outer tactile ring
        Box(
            modifier = Modifier
                .size(82.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = CircleShape,
                    ambientColor = (if (isRecording) SautiColors.RecordRed else SautiColors.AccentBlue)
                        .copy(alpha = 0.18f),
                    spotColor = (if (isRecording) SautiColors.RecordRed else SautiColors.AccentBlue)
                        .copy(alpha = 0.22f),
                )
                .clip(CircleShape)
                .background(SautiColors.Surface)
                .border(
                    width = 2.5.dp,
                    color = if (isRecording) SautiColors.RecordRed else SautiColors.Hairline,
                    shape = CircleShape,
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(innerSize)
                    .clip(RoundedCornerShape(innerCorner))
                    .background(if (isRecording) SautiColors.RecordRed else SautiColors.AccentBlue),
                contentAlignment = Alignment.Center,
            ) {
                if (!isRecording) {
                    Icon(
                        imageVector = SautiIcons.Mic,
                        contentDescription = "Record",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
    }
}

/**
 * Clean WhatsApp / Apple Voice Memos style audio playback bubble with smooth progress waveform.
 */
@Composable
fun AudioBubblePlayer(
    peaks: List<Float>,
    durationMs: Long,
    isPlaying: Boolean,
    progress: Float,
    removedRanges: List<TimeRangeMs> = emptyList(),
    totalDurationForRangesMs: Long = durationMs,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(SautiColors.SurfaceSubtle, RoundedCornerShape(18.dp))
            .border(1.dp, SautiColors.HairlineSoft, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Circular Apple Blue Play/Stop button
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(SautiColors.AccentBlue)
                .clickable(onClick = onTogglePlay),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPlaying) SautiIcons.Stop else SautiIcons.Play,
                contentDescription = if (isPlaying) "Stop" else "Play",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }

        // Reactive Waveform Canvas
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(42.dp),
        ) {
            if (totalDurationForRangesMs > 0L && removedRanges.isNotEmpty()) {
                for (range in removedRanges) {
                    val leftFrac = (range.startMs.toFloat() / totalDurationForRangesMs).coerceIn(0f, 1f)
                    val rightFrac = (range.endMs.toFloat() / totalDurationForRangesMs).coerceIn(leftFrac, 1f)
                    val x = leftFrac * size.width
                    val w = ((rightFrac - leftFrac) * size.width).coerceAtLeast(3f)
                    drawRoundRect(
                        color = SautiColors.RecordRed.copy(alpha = 0.16f),
                        topLeft = Offset(x, 0f),
                        size = Size(w, size.height),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                }
            }

            if (peaks.isEmpty()) return@Canvas
            val barCount = peaks.size
            val slotW = size.width / barCount
            val barW = (slotW * 0.56f).coerceIn(2.2f, 5f)
            val centerY = size.height / 2f

            for (i in 0 until barCount) {
                val frac = i.toFloat() / barCount.coerceAtLeast(1)
                val active = isPlaying && frac <= progress
                val h = (peaks[i].coerceIn(0.08f, 1f) * size.height * 0.86f)
                val x = i * slotW + (slotW - barW) / 2f
                drawRoundRect(
                    color = if (active) SautiColors.AccentBlue else SautiColors.InkTertiary.copy(alpha = 0.55f),
                    topLeft = Offset(x, centerY - h / 2f),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                )
            }
        }

        Text(
            text = formatClockDuration(durationMs),
            color = SautiColors.InkSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * Clean pill action button with icon + label.
 */
@Composable
fun ApplePillButton(
    label: String,
    icon: ImageVector? = null,
    containerColor: Color = SautiColors.AccentBlue,
    contentColor: Color = Color.White,
    borderColor: Color? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (enabled) containerColor else SautiColors.SurfaceSubtle
    val fg = if (enabled) contentColor else SautiColors.InkTertiary
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .then(
                if (borderColor != null) Modifier.border(1.dp, borderColor, RoundedCornerShape(14.dp))
                else Modifier,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(7.dp))
        }
        Text(
            text = label,
            color = fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * Compact tinted badge pill.
 */
@Composable
fun SoftBadge(
    text: String,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        color = textColor,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .background(bgColor, RoundedCornerShape(99.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

fun formatClockDuration(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val secStr = if (secs < 10L) "0$secs" else "$secs"
    return "$mins:$secStr"
}

fun formatSeconds(ms: Long): String {
    val tenths = (ms.coerceAtLeast(0L) / 100L)
    val whole = tenths / 10L
    val dec = tenths % 10L
    return "${whole}.${dec}s"
}
