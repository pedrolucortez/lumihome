package com.personalcontrol.center.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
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

    private const val MUSE_SQUIGGLE_PATH =
        "M24.6257 16.1214C28.2365 16.1214 30.8187 18.9408 30.8187 23.3643C30.8185 27.7868 30.1055 31.7765 28.9225 40.2466C28.0743 46.1813 26.62 55.2418 26.0132 59.0088C27.1782 56.7815 29.9074 51.5757 30.3914 50.5982C36.1081 39.061 42.0657 28.7544 43.7826 26.0254C46.0594 22.382 48.062 20.9229 51.1597 20.9229C52.7685 20.923 54.6826 21.7357 55.6315 22.819C56.9178 24.2895 57.1859 26.6602 57.1411 29.244C57.0738 33.2073 56.5599 39.5264 55.8553 46.5698C55.5416 49.7057 54.9365 56.1066 54.5288 60.4004C58.1883 53.8532 64.9609 41.8109 67.6921 37.6058C70.0727 33.9402 72.466 31.5797 75.6836 31.5796C78.4595 31.5796 81.8809 33.5416 81.6772 38.7573C81.3774 46.4556 80.2673 63.2232 79.7607 70.7479C83.1662 65.7913 87.6377 58.4543 89.3148 55.6966C91.0104 52.908 92.75 50.6542 95.3898 50.5778C98.0987 50.4995 99.913 52.341 99.9959 55.1839C100.078 58.0277 98.3835 61.2256 96.1344 64.856C93.6937 68.7957 90.9621 73.0123 87.6383 76.9491C84.3148 80.8856 81.2604 83.8782 76.5991 83.8786C72.4243 83.8786 69.4869 81.1043 69.283 76.0254C69.1768 73.364 69.6804 67.6405 70.0602 63.1673C70.5 57.9875 71.0315 52.9861 71.403 49.6786C67.7337 56.3979 60.0101 70.4676 56.5348 75.9603C53.1343 81.3339 51.4774 83.2269 47.8882 83.2275C44.2977 83.2275 42.7226 80.6416 42.6717 76.7497C42.6142 72.5285 45.7852 47.1821 46.8587 38.737C45.1183 42.4616 40.839 51.6056 38.1551 57.0435C35.5587 62.3055 31.204 71.3978 28.0436 76.6357C25.7668 80.4094 23.2092 83.2273 19.4173 83.2275C15.6252 83.2275 13.4847 80.6784 13.4847 76.5788C13.4847 72.4794 14.6716 65.6492 15.9465 57.1777C16.5839 53.0781 17.3108 48.6133 18.1315 43.8761C18.7324 40.448 19.7764 34.4169 20.4183 30.7129C17.502 35.2539 12.2536 43.4278 10.6567 45.8903C8.88113 48.6291 7.28747 50.626 4.64681 50.6266C1.7329 50.6266 0.000532901 48.3522 0 45.7113C0 43.0703 1.34323 41.0344 3.52376 37.4512C6.32403 32.8465 11.3578 26.57 14.1154 23.2747C17.3656 19.3912 20.6139 16.1219 24.6257 16.1214Z"

    /** Muse: official Meta Muse squiggle mark (https://muse.ai/images/favicon/app-squiggle.svg) */
    val Muse: ImageVector by lazy {
        ImageVector.Builder(
            name = "MuseBrand",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 100f,
            viewportHeight = 100f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString(MUSE_SQUIGGLE_PATH).toNodes(),
                fill = SolidColor(Color.White),
            )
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
