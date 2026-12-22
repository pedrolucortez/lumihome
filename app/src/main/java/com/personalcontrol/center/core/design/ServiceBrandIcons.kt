package com.personalcontrol.center.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Custom 24x24 geometric brand icons for each service so widgets and menus
 * display recognizable app marks instead of generic Material icons.
 */
object ServiceBrandIcons {

    /** Spotify: iconic 3 curved sound waves inside a badge/circle */
    val Spotify: ImageVector by lazy {
        ImageVector.Builder(
            name = "SpotifyBrand",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Top wave
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(5.2f, 8.6f)
                curveTo(9.8f, 7.1f, 15.1f, 7.3f, 19.2f, 9.6f)
            }
            // Middle wave
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(6.3f, 12.6f)
                curveTo(10.2f, 11.4f, 14.6f, 11.6f, 17.9f, 13.6f)
            }
            // Bottom wave
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(7.5f, 16.5f)
                curveTo(10.6f, 15.6f, 14.1f, 15.8f, 16.6f, 17.4f)
            }
        }.build()
    }

    /** Codex: crisp terminal chevron + underscore mark */
    val Codex: ImageVector by lazy {
        ImageVector.Builder(
            name = "CodexBrand",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Rounded terminal frame
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5.5f, 4.5f)
                lineTo(18.5f, 4.5f)
                curveTo(19.9f, 4.5f, 21f, 5.6f, 21f, 7f)
                lineTo(21f, 17f)
                curveTo(21f, 18.4f, 19.9f, 19.5f, 18.5f, 19.5f)
                lineTo(5.5f, 19.5f)
                curveTo(4.1f, 19.5f, 3f, 18.4f, 3f, 17f)
                lineTo(3f, 7f)
                curveTo(3f, 5.6f, 4.1f, 4.5f, 5.5f, 4.5f)
                close()
            }
            // > prompt
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(7.3f, 9.2f)
                lineTo(10.5f, 12f)
                lineTo(7.3f, 14.8f)
            }
            // _ cursor
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12.6f, 15.2f)
                lineTo(16.7f, 15.2f)
            }
        }.build()
    }

    /** Dot — ChatGPT: geometric OpenAI-inspired 6-petal rosette knot */
    val DotChatGpt: ImageVector by lazy {
        ImageVector.Builder(
            name = "DotChatGptBrand",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Inner hexagon
                moveTo(12f, 8.6f)
                lineTo(14.9f, 10.3f)
                lineTo(14.9f, 13.7f)
                lineTo(12f, 15.4f)
                lineTo(9.1f, 13.7f)
                lineTo(9.1f, 10.3f)
                close()
            }
            // 6 radiating rounded petal loops
            val angles = listOf(0.0, 60.0, 120.0, 180.0, 240.0, 300.0)
            for (deg in angles) {
                val rad = Math.toRadians(deg)
                val radNext = Math.toRadians(deg + 60.0)
                val cx = 12f
                val cy = 12f
                val rOuter = 8.4f
                val rInner = 3.4f
                val x1 = (cx + rInner * kotlin.math.sin(rad)).toFloat()
                val y1 = (cy - rInner * kotlin.math.cos(rad)).toFloat()
                val x2 = (cx + rOuter * kotlin.math.sin(rad)).toFloat()
                val y2 = (cy - rOuter * kotlin.math.cos(rad)).toFloat()
                val x3 = (cx + rOuter * kotlin.math.sin(radNext)).toFloat()
                val y3 = (cy - rOuter * kotlin.math.cos(radNext)).toFloat()
                val mx = (cx + (rOuter + 1.1f) * kotlin.math.sin((rad + radNext) / 2.0)).toFloat()
                val my = (cy - (rOuter + 1.1f) * kotlin.math.cos((rad + radNext) / 2.0)).toFloat()
                path(
                    stroke = SolidColor(Color.White),
                    strokeLineWidth = 1.6f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    moveTo(x1, y1)
                    lineTo(x2, y2)
                    quadTo(mx, my, x3, y3)
                }
            }
        }.build()
    }

    /** Muse: stylized geometric M wave mark with top spark dot */
    val Muse: ImageVector by lazy {
        ImageVector.Builder(
            name = "MuseBrand",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.2f, 17.6f)
                lineTo(4.2f, 8.2f)
                lineTo(12f, 14.2f)
                lineTo(19.8f, 8.2f)
                lineTo(19.8f, 17.6f)
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 3.8f)
                lineTo(13.1f, 6.2f)
                lineTo(15.5f, 7.2f)
                lineTo(13.1f, 8.2f)
                lineTo(12f, 10.6f)
                lineTo(10.9f, 8.2f)
                lineTo(8.5f, 7.2f)
                lineTo(10.9f, 6.2f)
                close()
            }
        }.build()
    }

    /** Agenda (Google Calendar-inspired): square card with tabs, header bar, and folded corner */
    val Agenda: ImageVector by lazy {
        ImageVector.Builder(
            name = "AgendaBrand",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineJoin = StrokeJoin.Round,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(5f, 6.2f)
                lineTo(19f, 6.2f)
                curveTo(20f, 6.2f, 20.6f, 6.8f, 20.6f, 7.8f)
                lineTo(20.6f, 16.5f)
                lineTo(16.5f, 20.6f)
                lineTo(5f, 20.6f)
                curveTo(4f, 20.6f, 3.4f, 20f, 3.4f, 19f)
                lineTo(3.4f, 7.8f)
                curveTo(3.4f, 6.8f, 4f, 6.2f, 5f, 6.2f)
                close()
            }
            // Top divider bar
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.7f,
            ) {
                moveTo(3.5f, 10.4f)
                lineTo(20.5f, 10.4f)
            }
            // Binder pins
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(8f, 3.5f)
                lineTo(8f, 7.2f)
                moveTo(16f, 3.5f)
                lineTo(16f, 7.2f)
            }
            // Folded corner triangle
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.6f,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(16.2f, 20.5f)
                lineTo(16.2f, 16.2f)
                lineTo(20.5f, 16.2f)
            }
            // Inner date mark
            path(fill = SolidColor(Color.White)) {
                moveTo(7.4f, 13.0f)
                lineTo(10.0f, 13.0f)
                lineTo(10.0f, 15.6f)
                lineTo(7.4f, 15.6f)
                close()
                moveTo(11.6f, 13.0f)
                lineTo(14.2f, 13.0f)
                lineTo(14.2f, 15.6f)
                lineTo(11.6f, 15.6f)
                close()
            }
        }.build()
    }

    /** Redmine: iconic 3-segment perspective arch/track blocks */
    val Redmine: ImageVector by lazy {
        ImageVector.Builder(
            name = "RedmineBrand",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Left bottom block
            path(fill = SolidColor(Color.White)) {
                moveTo(3.2f, 19.2f)
                lineTo(7.4f, 19.2f)
                lineTo(8.1f, 14.5f)
                lineTo(4.0f, 14.5f)
                close()
            }
            // Right bottom block
            path(fill = SolidColor(Color.White)) {
                moveTo(16.6f, 19.2f)
                lineTo(20.8f, 19.2f)
                lineTo(20.0f, 14.5f)
                lineTo(15.9f, 14.5f)
                close()
            }
            // Left mid block
            path(fill = SolidColor(Color.White)) {
                moveTo(4.6f, 13.0f)
                lineTo(8.6f, 13.0f)
                lineTo(10.6f, 8.8f)
                lineTo(6.9f, 7.6f)
                close()
            }
            // Right mid block
            path(fill = SolidColor(Color.White)) {
                moveTo(19.4f, 13.0f)
                lineTo(15.4f, 13.0f)
                lineTo(13.4f, 8.8f)
                lineTo(17.1f, 7.6f)
                close()
            }
            // Top keystone block
            path(fill = SolidColor(Color.White)) {
                moveTo(8.2f, 6.8f)
                lineTo(12f, 4.6f)
                lineTo(15.8f, 6.8f)
                lineTo(13.2f, 9.8f)
                lineTo(10.8f, 9.8f)
                close()
            }
        }.build()
    }

    /** Apple Reminders: 3 rounded bullets paired with 3 clean list lines */
    val Reminders: ImageVector by lazy {
        ImageVector.Builder(
            name = "RemindersBrand",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            val ys = listOf(7f, 12f, 17f)
            for (y in ys) {
                // Bullet dot
                path(fill = SolidColor(Color.White)) {
                    moveTo(5.2f, y - 1.55f)
                    curveTo(6.05f, y - 1.55f, 6.75f, y - 0.85f, 6.75f, y)
                    curveTo(6.75f, y + 0.85f, 6.05f, y + 1.55f, 5.2f, y + 1.55f)
                    curveTo(4.35f, y + 1.55f, 3.65f, y + 0.85f, 3.65f, y)
                    curveTo(3.65f, y - 0.85f, 4.35f, y - 1.55f, 5.2f, y - 1.55f)
                    close()
                }
                // List line
                path(
                    stroke = SolidColor(Color.White),
                    strokeLineWidth = 2.0f,
                    strokeLineCap = StrokeCap.Round,
                ) {
                    moveTo(9.8f, y)
                    lineTo(19.6f, y)
                }
            }
        }.build()
    }
}
