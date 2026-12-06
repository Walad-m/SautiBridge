package com.sautibridge.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight SF-Symbols-inspired vector icon set compiled directly in commonMain
 * without pulling the multi-megabyte material-icons-extended artifact.
 */
object SautiIcons {

    private val stroke = SolidColor(Color.Black)

    val Mic: ImageVector by lazy {
        icon("Mic") {
            path(
                stroke = stroke,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Capsule body
                moveTo(12f, 3f)
                arcTo(3f, 3f, 0f, false, true, 15f, 6f)
                verticalLineTo(11f)
                arcTo(3f, 3f, 0f, false, true, 9f, 11f)
                verticalLineTo(6f)
                arcTo(3f, 3f, 0f, false, true, 12f, 3f)
                close()
                // Cradle arc
                moveTo(6.5f, 11f)
                arcTo(5.5f, 5.5f, 0f, false, false, 17.5f, 11f)
                // Stand
                moveTo(12f, 16.5f)
                verticalLineTo(20.5f)
                moveTo(9f, 20.5f)
                horizontalLineTo(15f)
            }
        }
    }

    val Waveform: ImageVector by lazy {
        icon("Waveform") {
            path(
                stroke = stroke,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(4f, 10f); verticalLineTo(14f)
                moveTo(8f, 6.5f); verticalLineTo(17.5f)
                moveTo(12f, 4f); verticalLineTo(20f)
                moveTo(16f, 7.5f); verticalLineTo(16.5f)
                moveTo(20f, 10.5f); verticalLineTo(13.5f)
            }
        }
    }

    val Phone: ImageVector by lazy {
        icon("Phone") {
            path(
                stroke = stroke,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.6f, 4f)
                horizontalLineTo(9.4f)
                lineTo(10.8f, 8.2f)
                lineTo(8.8f, 9.6f)
                curveTo(9.9f, 12.1f, 11.9f, 14.1f, 14.4f, 15.2f)
                lineTo(15.8f, 13.2f)
                lineTo(20f, 14.6f)
                verticalLineTo(17.4f)
                curveTo(20f, 18.8f, 18.8f, 20f, 17.3f, 20f)
                curveTo(10f, 19.6f, 4.4f, 14f, 4f, 6.7f)
                curveTo(4f, 5.2f, 5.2f, 4f, 6.6f, 4f)
                close()
            }
        }
    }

    val Person: ImageVector by lazy {
        icon("Person") {
            path(
                stroke = stroke,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 4.2f)
                arcTo(3.6f, 3.6f, 0f, true, true, 11.99f, 4.2f)
                close()
                moveTo(5.2f, 19.8f)
                curveTo(5.8f, 16.4f, 8.4f, 14.6f, 12f, 14.6f)
                curveTo(15.6f, 14.6f, 18.2f, 16.4f, 18.8f, 19.8f)
            }
        }
    }

    val Play: ImageVector by lazy {
        icon("Play") {
            path(fill = stroke, pathFillType = PathFillType.NonZero) {
                moveTo(7.5f, 5.3f)
                curveTo(7.5f, 4.5f, 8.4f, 4.0f, 9.1f, 4.4f)
                lineTo(19.2f, 11.1f)
                curveTo(19.8f, 11.5f, 19.8f, 12.5f, 19.2f, 12.9f)
                lineTo(9.1f, 19.6f)
                curveTo(8.4f, 20.0f, 7.5f, 19.5f, 7.5f, 18.7f)
                close()
            }
        }
    }

    val Stop: ImageVector by lazy {
        icon("Stop") {
            path(fill = stroke) {
                moveTo(6.5f, 6.5f)
                horizontalLineTo(17.5f)
                verticalLineTo(17.5f)
                horizontalLineTo(6.5f)
                close()
            }
        }
    }

    val Share: ImageVector by lazy {
        icon("Share") {
            path(
                stroke = stroke,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3.8f); verticalLineTo(14.5f)
                moveTo(8.2f, 7.6f); lineTo(12f, 3.8f); lineTo(15.8f, 7.6f)
                moveTo(6f, 12.5f); verticalLineTo(18.2f)
                curveTo(6f, 19.2f, 6.8f, 20f, 7.8f, 20f)
                horizontalLineTo(16.2f)
                curveTo(17.2f, 20f, 18f, 19.2f, 18f, 18.2f)
                verticalLineTo(12.5f)
            }
        }
    }

    val Sparkles: ImageVector by lazy {
        icon("Sparkles") {
            path(
                stroke = stroke,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3.5f)
                lineTo(13.8f, 9.2f)
                lineTo(19.5f, 11f)
                lineTo(13.8f, 12.8f)
                lineTo(12f, 18.5f)
                lineTo(10.2f, 12.8f)
                lineTo(4.5f, 11f)
                lineTo(10.2f, 9.2f)
                close()
                moveTo(18.5f, 15.5f); verticalLineTo(19.5f)
                moveTo(16.5f, 17.5f); horizontalLineTo(20.5f)
            }
        }
    }

    val Speaker: ImageVector by lazy {
        icon("Speaker") {
            path(
                stroke = stroke,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.5f, 9.5f)
                horizontalLineTo(8.2f)
                lineTo(13f, 5.5f)
                verticalLineTo(18.5f)
                lineTo(8.2f, 14.5f)
                horizontalLineTo(4.5f)
                close()
                moveTo(16.2f, 8.8f)
                curveTo(17.4f, 10.2f, 17.4f, 13.8f, 16.2f, 15.2f)
                moveTo(18.8f, 6.5f)
                curveTo(20.8f, 9.3f, 20.8f, 14.7f, 18.8f, 17.5f)
            }
        }
    }

    val Keyboard: ImageVector by lazy {
        icon("Keyboard") {
            path(
                stroke = stroke,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.5f, 6.5f)
                horizontalLineTo(19.5f)
                curveTo(20.3f, 6.5f, 21f, 7.2f, 21f, 8f)
                verticalLineTo(16f)
                curveTo(21f, 16.8f, 20.3f, 17.5f, 19.5f, 17.5f)
                horizontalLineTo(4.5f)
                curveTo(3.7f, 17.5f, 3f, 16.8f, 3f, 16f)
                verticalLineTo(8f)
                curveTo(3f, 7.2f, 3.7f, 6.5f, 4.5f, 6.5f)
                close()
                moveTo(7f, 10.5f); horizontalLineTo(7.6f)
                moveTo(10.5f, 10.5f); horizontalLineTo(11.1f)
                moveTo(14f, 10.5f); horizontalLineTo(14.6f)
                moveTo(17f, 10.5f); horizontalLineTo(17.6f)
                moveTo(8.5f, 14f); horizontalLineTo(15.5f)
            }
        }
    }

    val Plus: ImageVector by lazy {
        icon("Plus") {
            path(stroke = stroke, strokeLineWidth = 2.0f, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 5.5f); verticalLineTo(18.5f)
                moveTo(5.5f, 12f); horizontalLineTo(18.5f)
            }
        }
    }

    val Check: ImageVector by lazy {
        icon("Check") {
            path(
                stroke = stroke,
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5.5f, 12.5f); lineTo(10f, 17f); lineTo(18.5f, 7.5f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        icon("Trash") {
            path(
                stroke = stroke,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.5f, 6.5f); horizontalLineTo(19.5f)
                moveTo(9.5f, 4.2f); horizontalLineTo(14.5f)
                moveTo(6.8f, 6.5f); lineTo(7.7f, 18.8f)
                curveTo(7.8f, 19.5f, 8.4f, 20f, 9.1f, 20f)
                horizontalLineTo(14.9f)
                curveTo(15.6f, 20f, 16.2f, 19.5f, 16.3f, 18.8f)
                lineTo(17.2f, 6.5f)
            }
        }
    }

    val Sliders: ImageVector by lazy {
        icon("Sliders") {
            path(stroke = stroke, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round) {
                moveTo(4.5f, 7.5f); horizontalLineTo(19.5f)
                moveTo(4.5f, 16.5f); horizontalLineTo(19.5f)
                moveTo(9f, 5.2f); verticalLineTo(9.8f)
                moveTo(15f, 14.2f); verticalLineTo(18.8f)
            }
        }
    }

    val Bookmark: ImageVector by lazy {
        icon("Bookmark") {
            path(
                stroke = stroke,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.5f, 4.5f)
                horizontalLineTo(17.5f)
                verticalLineTo(19.5f)
                lineTo(12f, 15.8f)
                lineTo(6.5f, 19.5f)
                close()
            }
        }
    }

    val Close: ImageVector by lazy {
        icon("Close") {
            path(stroke = stroke, strokeLineWidth = 2.0f, strokeLineCap = StrokeCap.Round) {
                moveTo(6.5f, 6.5f); lineTo(17.5f, 17.5f)
                moveTo(17.5f, 6.5f); lineTo(6.5f, 17.5f)
            }
        }
    }

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()
}
