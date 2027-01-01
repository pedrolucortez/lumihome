package com.personalcontrol.center.feature.lumihome

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal data class SmartDeviceIconOption(
    val key: String,
    val label: String,
    val previewIcon: ImageVector,
)

internal val smartDeviceIconOptions: List<SmartDeviceIconOption> = listOf(
    SmartDeviceIconOption("luz", "Lâmpada", Icons.Rounded.Lightbulb),
    SmartDeviceIconOption("ventilador", "Ventilador", Icons.Rounded.Air),
    SmartDeviceIconOption("ar", "Ar-condicionado", Icons.Rounded.AcUnit),
    SmartDeviceIconOption("tomada", "Tomada", Icons.Rounded.Power),
    SmartDeviceIconOption("cadeado", "Fechadura", Icons.Rounded.Lock),
    SmartDeviceIconOption("porta", "Porta", Icons.Rounded.DoorFront),
    SmartDeviceIconOption("persiana", "Persiana", Icons.Rounded.Blinds),
    SmartDeviceIconOption("tv", "TV / Mídia", Icons.Rounded.Tv),
    SmartDeviceIconOption("luminaria", "Luminária", Icons.Rounded.Tungsten),
    SmartDeviceIconOption("led", "Fita LED", Icons.Rounded.Flare),
    SmartDeviceIconOption("aquecedor", "Aquecedor", Icons.Rounded.LocalFireDepartment),
    SmartDeviceIconOption("sensor", "Sensor", Icons.Rounded.Sensors),
    SmartDeviceIconOption("rotina", "Cena", Icons.Rounded.AutoAwesome),
    SmartDeviceIconOption("agua", "Água", Icons.Rounded.WaterDrop),
    SmartDeviceIconOption("casa", "Casa", Icons.Rounded.Home),
)

internal val staticWidgetIconOptions: List<SmartDeviceIconOption> =
    listOf(SmartDeviceIconOption("nenhum", "Sem ícone", Icons.Rounded.Block)) +
        smartDeviceIconOptions +
        listOf(
            SmartDeviceIconOption("musica", "Música", Icons.Rounded.MusicNote),
            SmartDeviceIconOption("estrela", "Estrela", Icons.Rounded.Star),
            SmartDeviceIconOption("coracao", "Coração", Icons.Rounded.Favorite),
            SmartDeviceIconOption("relogio", "Relógio", Icons.Rounded.Schedule),
            SmartDeviceIconOption("cafe", "Café", Icons.Rounded.LocalCafe),
            SmartDeviceIconOption("sol", "Sol", Icons.Rounded.WbSunny),
            SmartDeviceIconOption("lua", "Lua", Icons.Rounded.NightsStay),
        )

internal fun resolveSmartDeviceIconKey(icon: String?, domain: String?): String {
    val clean = icon?.trim()?.lowercase().orEmpty()
    if (clean.isNotEmpty() && clean != "automatico") {
        return when (clean) {
            "energia" -> "tomada"
            "temperatura" -> "ar"
            "música" -> "tv"
            "automação", "cena" -> "rotina"
            "sol" -> "led"
            else -> clean
        }
    }
    return when (domain?.lowercase()) {
        "light" -> "luz"
        "fan" -> "ventilador"
        "climate" -> "ar"
        "cover" -> "persiana"
        "lock" -> "cadeado"
        "media_player" -> "tv"
        "scene", "script", "automation" -> "rotina"
        else -> "tomada"
    }
}

private fun staticFallbackVector(iconKey: String): ImageVector? = when (iconKey) {
    "musica", "música" -> Icons.Rounded.MusicNote
    "estrela" -> Icons.Rounded.Star
    "coracao" -> Icons.Rounded.Favorite
    "relogio" -> Icons.Rounded.Schedule
    "cafe" -> Icons.Rounded.LocalCafe
    "sol" -> Icons.Rounded.WbSunny
    "lua" -> Icons.Rounded.NightsStay
    else -> null
}

/**
 * Animated vector icon for smart home devices and simulated widgets,
 * matching the stroke weight and visual language of [AnimatedDoorIcon].
 *
 * When [animateMotion] is `true`, plays nature-appropriate motion (fan spin, airflow,
 * equalizer, radar, rays); when `false`, settles smoothly into its static ON or OFF pose.
 */
@Composable
internal fun SmartDeviceAnimatedIcon(
    iconKey: String,
    active: Boolean,
    color: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    animateMotion: Boolean = active,
) {
    val resolvedKey = resolveSmartDeviceIconKey(iconKey, domain = null)
    val fallback = staticFallbackVector(iconKey.trim().lowercase())
    if (fallback != null) {
        Icon(fallback, contentDescription = null, modifier = modifier, tint = color)
        return
    }
    if (resolvedKey == "porta") {
        val openProgress by animateFloatAsState(
            targetValue = if (active) 1f else 0f,
            animationSpec = tween(durationMillis = 520),
            label = "smartDoorProgress",
        )
        AnimatedDoorIcon(
            openProgress = openProgress,
            color = color,
            knobColor = backgroundColor,
            modifier = modifier,
        )
        return
    }

    val stateProgressState = animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(durationMillis = 380),
        label = "smartIconProgress",
    )

    // Smooth continuous spin for fan & AC while ON; finite decelerating spin for LED pulse.
    val rotationTurns = remember(resolvedKey) { Animatable(0f) }
    LaunchedEffect(animateMotion, resolvedKey) {
        if (animateMotion && resolvedKey == "led") {
            rotationTurns.animateTo(
                targetValue = rotationTurns.value + 0.5f,
                animationSpec = tween(durationMillis = 2_800, easing = FastOutSlowInEasing),
            )
        }
    }

    val continuousFanTurnsState: androidx.compose.runtime.State<Float>? = if (active && resolvedKey == "ventilador") {
        val transition = rememberInfiniteTransition(label = "fanSpinLoop")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "fanSpinTurns",
        )
    } else null

    val continuousAcTurnsState: androidx.compose.runtime.State<Float>? = if (active && resolvedKey == "ar") {
        val transition = rememberInfiniteTransition(label = "acSpinLoop")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4_500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "acSpinTurns",
        )
    } else null

    val phaseState: androidx.compose.runtime.State<Float>? = if (
        (active && resolvedKey == "ar") ||
        (animateMotion && resolvedKey !in setOf("ventilador", "ar", "led"))
    ) {
        val transition = rememberInfiniteTransition(label = "smartIconLoop")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1_400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "smartIconPhase",
        )
    } else null

    Canvas(modifier = modifier) {
        val stateProgress = stateProgressState.value
        val continuousFanTurns = continuousFanTurnsState?.value ?: 0f
        val continuousAcTurns = continuousAcTurnsState?.value ?: 0f
        val phase = phaseState?.value ?: 0f
        val stroke = 2.4.dp.toPx()
        when (resolvedKey) {
            "luz" -> drawBulbIcon(stateProgress, phase, animateMotion, color, stroke)
            "ventilador" -> drawFanIcon(continuousFanTurns, active, color, stroke)
            "ar" -> drawAcIcon(stateProgress, continuousAcTurns, phase, active, color, stroke)
            "tomada" -> drawOutletIcon(stateProgress, phase, animateMotion, color, backgroundColor, stroke)
            "cadeado" -> drawLockIcon(stateProgress, color, backgroundColor, stroke)
            "persiana" -> drawBlindsIcon(stateProgress, color, stroke)
            "tv" -> drawTvIcon(stateProgress, phase, animateMotion, color, stroke)
            "luminaria" -> drawPendantLampIcon(stateProgress, phase, animateMotion, color, stroke)
            "led" -> drawLedIcon(stateProgress, rotationTurns.value, color, stroke)
            "aquecedor" -> drawHeaterIcon(stateProgress, phase, animateMotion, color, stroke)
            "sensor" -> drawSensorIcon(stateProgress, phase, animateMotion, color, stroke)
            "rotina" -> drawSparkleIcon(stateProgress, phase, animateMotion, color, stroke)
            "agua" -> drawWaterIcon(stateProgress, phase, animateMotion, color, stroke)
            "casa" -> drawHouseIcon(stateProgress, color, backgroundColor, stroke)
            else -> drawOutletIcon(stateProgress, phase, animateMotion, color, backgroundColor, stroke)
        }
    }
}

private fun DrawScope.drawBulbIcon(
    progress: Float,
    phase: Float,
    animateMotion: Boolean,
    color: Color,
    stroke: Float,
) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.43f
    val r = size.minDimension * 0.24f

    if (progress > 0.01f) {
        val pulse = if (animateMotion) 1f + 0.14f * sin(phase * 2f * PI).toFloat() else 1f
        drawCircle(color = color.copy(alpha = 0.20f * progress), radius = r * 1.38f * pulse, center = Offset(cx, cy))
        val rayInner = r * 1.28f
        val rayOuter = r * (1.28f + 0.48f * progress * pulse)
        for (i in 0 until 6) {
            val angle = (-150f + i * 30f) * (PI / 180.0)
            drawLine(
                color = color.copy(alpha = 0.9f * progress),
                start = Offset(cx + cos(angle).toFloat() * rayInner, cy + sin(angle).toFloat() * rayInner),
                end = Offset(cx + cos(angle).toFloat() * rayOuter, cy + sin(angle).toFloat() * rayOuter),
                strokeWidth = stroke * 0.85f,
                cap = StrokeCap.Round,
            )
        }
        drawCircle(color = color, radius = r, center = Offset(cx, cy))
    } else {
        drawCircle(color = color, radius = r, center = Offset(cx, cy), style = Stroke(stroke))
    }
    // Base screw lines
    val baseTop = cy + r + size.height * 0.06f
    drawLine(
        color = color,
        start = Offset(cx - r * 0.52f, baseTop),
        end = Offset(cx + r * 0.52f, baseTop),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = Offset(cx - r * 0.34f, baseTop + size.height * 0.11f),
        end = Offset(cx + r * 0.34f, baseTop + size.height * 0.11f),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawFanIcon(rotationTurns: Float, active: Boolean, color: Color, stroke: Float) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val r = size.minDimension * 0.40f
    val angleDeg = rotationTurns * 360f

    rotate(degrees = angleDeg, pivot = Offset(cx, cy)) {
        for (i in 0 until 3) {
            rotate(degrees = i * 120f, pivot = Offset(cx, cy)) {
                val blade = Path().apply {
                    moveTo(cx, cy)
                    cubicTo(
                        cx - r * 0.38f, cy - r * 0.42f,
                        cx - r * 0.28f, cy - r * 0.96f,
                        cx + r * 0.10f, cy - r * 0.92f,
                    )
                    cubicTo(
                        cx + r * 0.36f, cy - r * 0.88f,
                        cx + r * 0.28f, cy - r * 0.35f,
                        cx, cy,
                    )
                    close()
                }
                drawPath(blade, color = if (active) color else color.copy(alpha = 0.82f))
            }
        }
    }
    drawCircle(color = color, radius = size.minDimension * 0.085f, center = Offset(cx, cy))
    drawCircle(color = color, radius = r, center = Offset(cx, cy), style = Stroke(stroke * 0.65f, cap = StrokeCap.Round), alpha = if (active) 0.35f else 0.20f)
}

private fun DrawScope.drawAcIcon(
    progress: Float,
    rotationTurns: Float,
    phase: Float,
    animateMotion: Boolean,
    color: Color,
    stroke: Float,
) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.44f
    val r = size.minDimension * 0.30f
    val spinDeg = rotationTurns * 360f

    rotate(degrees = spinDeg, pivot = Offset(cx, cy)) {
        for (i in 0 until 6) {
            val a = i * 60.0 * (PI / 180.0)
            val ex = cx + cos(a).toFloat() * r
            val ey = cy + sin(a).toFloat() * r
            drawLine(color = color, start = Offset(cx, cy), end = Offset(ex, ey), strokeWidth = stroke * 0.85f, cap = StrokeCap.Round)
            val branch = r * 0.32f
            val bx = cx + cos(a).toFloat() * r * 0.62f
            val by = cy + sin(a).toFloat() * r * 0.62f
            for (side in listOf(-1f, 1f)) {
                val ba = a + side * (PI / 4.0)
                drawLine(
                    color = color,
                    start = Offset(bx, by),
                    end = Offset(bx + cos(ba).toFloat() * branch, by + sin(ba).toFloat() * branch),
                    strokeWidth = stroke * 0.72f,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
    if (progress > 0.01f) {
        val waveShift = if (animateMotion) sin(phase * 2f * PI).toFloat() * size.width * 0.05f else 0f
        val y = size.height * 0.86f
        val wave = Path().apply {
            moveTo(size.width * 0.20f + waveShift, y)
            quadraticTo(size.width * 0.35f + waveShift, y - 3.dp.toPx(), size.width * 0.50f + waveShift, y)
            quadraticTo(size.width * 0.65f + waveShift, y + 3.dp.toPx(), size.width * 0.80f + waveShift, y)
        }
        drawPath(wave, color = color.copy(alpha = 0.85f * progress), style = Stroke(stroke * 0.75f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawOutletIcon(
    progress: Float,
    phase: Float,
    animateMotion: Boolean,
    color: Color,
    bg: Color,
    stroke: Float,
) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val r = size.minDimension * 0.34f
    if (progress > 0.01f) {
        val pulse = if (animateMotion) 1f + 0.16f * sin(phase * 2f * PI).toFloat() else 1f
        drawCircle(color = color.copy(alpha = 0.24f * progress), radius = r * 1.24f * pulse, center = Offset(cx, cy))
        drawCircle(color = color, radius = r, center = Offset(cx, cy))
    } else {
        drawCircle(color = color, radius = r, center = Offset(cx, cy), style = Stroke(stroke))
    }
    val boltColor = if (progress > 0.5f) bg else color
    val bolt = Path().apply {
        moveTo(cx + r * 0.08f, cy - r * 0.58f)
        lineTo(cx - r * 0.34f, cy + r * 0.06f)
        lineTo(cx - r * 0.02f, cy + r * 0.06f)
        lineTo(cx - r * 0.12f, cy + r * 0.58f)
        lineTo(cx + r * 0.34f, cy - r * 0.08f)
        lineTo(cx + r * 0.02f, cy - r * 0.08f)
        close()
    }
    drawPath(bolt, color = boltColor)
}

private fun DrawScope.drawLockIcon(progress: Float, color: Color, bg: Color, stroke: Float) {
    val w = size.width
    val h = size.height
    val bodyW = w * 0.58f
    val bodyH = h * 0.44f
    val bodyLeft = (w - bodyW) * 0.5f
    val bodyTop = h * 0.46f

    // Shackle lifts when unlocked (progress = 1f)
    val lift = h * 0.15f * progress
    val shackleW = w * 0.36f
    val shackleLeft = (w - shackleW) * 0.5f
    val shackleTop = h * 0.17f - lift
    val shackleBottom = bodyTop + h * 0.04f
    val rightLegEnd = shackleBottom - h * 0.18f * progress

    val shackle = Path().apply {
        moveTo(shackleLeft, shackleBottom)
        lineTo(shackleLeft, shackleTop + shackleW * 0.5f)
        cubicTo(
            shackleLeft, shackleTop,
            shackleLeft + shackleW, shackleTop,
            shackleLeft + shackleW, shackleTop + shackleW * 0.5f,
        )
        lineTo(shackleLeft + shackleW, rightLegEnd)
    }
    drawPath(shackle, color = color, style = Stroke(stroke * 1.15f, cap = StrokeCap.Round))

    drawRoundRect(
        color = color,
        topLeft = Offset(bodyLeft, bodyTop),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
    )
    drawCircle(
        color = bg,
        radius = size.minDimension * 0.068f,
        center = Offset(w * 0.5f, bodyTop + bodyH * 0.45f),
    )
    drawLine(
        color = bg,
        start = Offset(w * 0.5f, bodyTop + bodyH * 0.48f),
        end = Offset(w * 0.5f, bodyTop + bodyH * 0.72f),
        strokeWidth = stroke * 0.85f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawBlindsIcon(progress: Float, color: Color, stroke: Float) {
    val left = size.width * 0.16f
    val right = size.width * 0.84f
    val top = size.height * 0.16f
    val bottom = size.height * 0.86f
    val winW = right - left
    val winH = bottom - top

    drawRoundRect(
        color = color,
        topLeft = Offset(left, top),
        size = Size(winW, winH),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        style = Stroke(stroke),
    )
    // Slats retract upward when open (progress = 1f)
    val slatCoverage = (1f - progress * 0.68f).coerceIn(0.28f, 1f)
    val slatAreaH = winH * slatCoverage
    val count = 4
    for (i in 1..count) {
        val y = top + slatAreaH * (i.toFloat() / (count + 0.35f))
        drawLine(
            color = color,
            start = Offset(left + stroke * 0.8f, y),
            end = Offset(right - stroke * 0.8f, y),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
    // Pull cord
    val cordX = right - winW * 0.2f
    drawLine(
        color = color,
        start = Offset(cordX, top + slatAreaH * 0.85f),
        end = Offset(cordX, bottom - stroke),
        strokeWidth = stroke * 0.6f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawTvIcon(
    progress: Float,
    phase: Float,
    animateMotion: Boolean,
    color: Color,
    stroke: Float,
) {
    val left = size.width * 0.12f
    val top = size.height * 0.20f
    val w = size.width * 0.76f
    val h = size.height * 0.50f

    drawRoundRect(
        color = color,
        topLeft = Offset(left, top),
        size = Size(w, h),
        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
        style = Stroke(stroke),
    )
    // Stand
    val cx = size.width * 0.5f
    drawLine(color = color, start = Offset(cx, top + h), end = Offset(cx, size.height * 0.83f), strokeWidth = stroke, cap = StrokeCap.Round)
    drawLine(color = color, start = Offset(cx - w * 0.28f, size.height * 0.83f), end = Offset(cx + w * 0.28f, size.height * 0.83f), strokeWidth = stroke, cap = StrokeCap.Round)

    if (progress > 0.01f) {
        val barOffsets = listOf(0f, 1.9f, 3.6f)
        val staticAmps = listOf(0.46f, 0.76f, 0.56f)
        barOffsets.forEachIndexed { idx, offset ->
            val amp = if (animateMotion) {
                0.28f + 0.48f * ((sin(phase * 4f * PI + offset).toFloat() + 1f) * 0.5f)
            } else {
                staticAmps[idx]
            }
            val bx = cx + (idx - 1) * (w * 0.20f)
            val bh = h * 0.56f * amp * progress
            val baseY = top + h * 0.78f
            drawLine(
                color = color,
                start = Offset(bx, baseY),
                end = Offset(bx, baseY - bh),
                strokeWidth = stroke * 1.15f,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.drawPendantLampIcon(
    progress: Float,
    phase: Float,
    animateMotion: Boolean,
    color: Color,
    stroke: Float,
) {
    val cx = size.width * 0.5f
    drawLine(color = color, start = Offset(cx, size.height * 0.08f), end = Offset(cx, size.height * 0.30f), strokeWidth = stroke, cap = StrokeCap.Round)

    if (progress > 0.01f) {
        val glow = if (animateMotion) 0.22f + 0.08f * sin(phase * 2f * PI).toFloat() else 0.24f
        val cone = Path().apply {
            moveTo(cx - size.width * 0.22f, size.height * 0.54f)
            lineTo(cx + size.width * 0.22f, size.height * 0.54f)
            lineTo(cx + size.width * 0.40f, size.height * 0.90f)
            lineTo(cx - size.width * 0.40f, size.height * 0.90f)
            close()
        }
        drawPath(cone, color = color.copy(alpha = glow * progress))
    }

    val shade = Path().apply {
        moveTo(cx - size.width * 0.14f, size.height * 0.30f)
        lineTo(cx + size.width * 0.14f, size.height * 0.30f)
        lineTo(cx + size.width * 0.32f, size.height * 0.55f)
        lineTo(cx - size.width * 0.32f, size.height * 0.55f)
        close()
    }
    drawPath(shade, color = color)
    drawCircle(color = color.copy(alpha = 0.6f + 0.4f * progress), radius = size.minDimension * 0.08f, center = Offset(cx, size.height * 0.57f))
}

private fun DrawScope.drawLedIcon(progress: Float, rotationTurns: Float, color: Color, stroke: Float) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val r = size.minDimension * 0.16f
    rotate(degrees = rotationTurns * 360f, pivot = Offset(cx, cy)) {
        for (i in 0 until 8) {
            val a = i * 45.0 * (PI / 180.0)
            val outer = size.minDimension * (if (i % 2 == 0) 0.40f else 0.30f) * (0.85f + 0.22f * progress)
            drawLine(
                color = color.copy(alpha = if (i % 2 == 0) 1f else 0.55f + 0.45f * progress),
                start = Offset(cx + cos(a).toFloat() * r * 1.45f, cy + sin(a).toFloat() * r * 1.45f),
                end = Offset(cx + cos(a).toFloat() * outer, cy + sin(a).toFloat() * outer),
                strokeWidth = stroke * 0.9f,
                cap = StrokeCap.Round,
            )
        }
    }
    drawCircle(color = color, radius = r, center = Offset(cx, cy), style = if (progress > 0.5f) androidx.compose.ui.graphics.drawscope.Fill else Stroke(stroke))
}

private fun DrawScope.drawHeaterIcon(
    progress: Float,
    phase: Float,
    animateMotion: Boolean,
    color: Color,
    stroke: Float,
) {
    val xs = listOf(0.30f, 0.50f, 0.70f)
    val shift = if (animateMotion) sin(phase * 2f * PI).toFloat() * size.width * 0.045f * progress else 0f
    xs.forEachIndexed { idx, xFrac ->
        val x = size.width * xFrac
        val dy = if (animateMotion && progress > 0.01f) ((phase + idx * 0.33f) % 1f) * size.height * 0.08f else 0f
        val p = Path().apply {
            moveTo(x, size.height * 0.78f - dy)
            cubicTo(
                x - size.width * 0.10f + shift, size.height * 0.58f - dy,
                x + size.width * 0.10f - shift, size.height * 0.42f - dy,
                x, size.height * 0.22f - dy,
            )
        }
        drawPath(p, color = color.copy(alpha = if (progress > 0.01f) 1f else 0.78f), style = Stroke(stroke, cap = StrokeCap.Round))
    }
    drawLine(
        color = color,
        start = Offset(size.width * 0.18f, size.height * 0.86f),
        end = Offset(size.width * 0.82f, size.height * 0.86f),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawSensorIcon(
    progress: Float,
    phase: Float,
    animateMotion: Boolean,
    color: Color,
    stroke: Float,
) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    drawCircle(color = color, radius = size.minDimension * 0.11f, center = Offset(cx, cy))
    for (ring in 1..2) {
        val baseR = size.minDimension * (0.14f + ring * 0.13f)
        val r = if (animateMotion && progress > 0.01f) baseR * (0.90f + 0.18f * ((phase + ring * 0.4f) % 1f)) else baseR
        val alpha = if (progress > 0.01f) (1f - 0.30f * ring).coerceAtLeast(0.45f) else 0.55f
        drawArc(
            color = color.copy(alpha = alpha),
            startAngle = -55f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(stroke * 0.9f, cap = StrokeCap.Round),
        )
        drawArc(
            color = color.copy(alpha = alpha),
            startAngle = 125f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(stroke * 0.9f, cap = StrokeCap.Round),
        )
    }
}

private fun DrawScope.drawSparkleIcon(
    progress: Float,
    phase: Float,
    animateMotion: Boolean,
    color: Color,
    stroke: Float,
) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val scale = if (animateMotion) 1f + 0.14f * sin(phase * 2f * PI).toFloat() * progress else 1f
    val r = size.minDimension * 0.34f * scale
    val inner = r * 0.30f

    val star = Path().apply {
        moveTo(cx, cy - r)
        quadraticTo(cx + inner * 0.35f, cy - inner * 0.35f, cx + r, cy)
        quadraticTo(cx + inner * 0.35f, cy + inner * 0.35f, cx, cy + r)
        quadraticTo(cx - inner * 0.35f, cy + inner * 0.35f, cx - r, cy)
        quadraticTo(cx - inner * 0.35f, cy - inner * 0.35f, cx, cy - r)
        close()
    }
    if (progress > 0.5f) {
        drawPath(star, color = color)
    } else {
        drawPath(star, color = color, style = Stroke(stroke, join = StrokeJoin.Round))
    }
}

private fun DrawScope.drawWaterIcon(
    progress: Float,
    phase: Float,
    animateMotion: Boolean,
    color: Color,
    stroke: Float,
) {
    val cx = size.width * 0.5f
    val drop = Path().apply {
        moveTo(cx, size.height * 0.15f)
        cubicTo(
            size.width * 0.80f, size.height * 0.45f,
            size.width * 0.80f, size.height * 0.78f,
            cx, size.height * 0.78f,
        )
        cubicTo(
            size.width * 0.20f, size.height * 0.78f,
            size.width * 0.20f, size.height * 0.45f,
            cx, size.height * 0.15f,
        )
        close()
    }
    if (progress > 0.5f) {
        drawPath(drop, color = color)
    } else {
        drawPath(drop, color = color, style = Stroke(stroke, join = StrokeJoin.Round))
    }
    if (animateMotion && progress > 0.01f) {
        val rippleW = size.width * (0.28f + 0.34f * phase)
        drawOval(
            color = color.copy(alpha = (1f - phase) * 0.85f * progress),
            topLeft = Offset(cx - rippleW * 0.5f, size.height * 0.84f),
            size = Size(rippleW, size.height * 0.10f),
            style = Stroke(stroke * 0.7f),
        )
    }
}

private fun DrawScope.drawHouseIcon(progress: Float, color: Color, bg: Color, stroke: Float) {
    val w = size.width
    val h = size.height
    val roof = Path().apply {
        moveTo(w * 0.12f, h * 0.48f)
        lineTo(w * 0.50f, h * 0.16f)
        lineTo(w * 0.88f, h * 0.48f)
    }
    drawPath(roof, color = color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    val body = Path().apply {
        moveTo(w * 0.22f, h * 0.42f)
        lineTo(w * 0.22f, h * 0.86f)
        lineTo(w * 0.78f, h * 0.86f)
        lineTo(w * 0.78f, h * 0.42f)
    }
    drawPath(body, color = color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    if (progress > 0.01f) {
        drawRoundRect(
            color = color.copy(alpha = progress),
            topLeft = Offset(w * 0.39f, h * 0.54f),
            size = Size(w * 0.22f, h * 0.20f),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
    } else {
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.39f, h * 0.54f),
            size = Size(w * 0.22f, h * 0.20f),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            style = Stroke(stroke * 0.8f),
        )
    }
    drawLine(color = bg.copy(alpha = 0f), start = Offset.Zero, end = Offset.Zero)
}
