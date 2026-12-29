package com.personalcontrol.center.feature.lumihome

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val coldBlue = Color(0xFF6BA6FF)
private val mildTeal = Color(0xFF4CC9B0)
private val warmAmber = Color(0xFFFFB04A)
private val knobInk = Color(0xFF14264A)

/** Grau inteiro sob o dedo; [offset] parte do centro do arco. Abaixo dele, vale a ponta mais próxima. */
internal fun dialTarget(offset: Offset, limits: ClosedFloatingPointRange<Float>): Float {
    val fraction = if (offset.y >= 0f) (if (offset.x < 0f) 0f else 1f)
        else 1f - (atan2(-offset.y, offset.x) / PI).toFloat()
    val value = limits.start + fraction * (limits.endInclusive - limits.start)
    return value.roundToInt().toFloat().coerceIn(limits.start, limits.endInclusive)
}

/** Temperatura ajustada no ar, no centro de um arco em meia-lua que vai do mínimo ao máximo do aparelho. */
@Composable
internal fun ClimateDial(
    device: HomeEntity,
    ambient: Float?,
    vm: LumiHomeViewModel,
    modifier: Modifier,
    estimated: Boolean = false,
    allowTapOnArc: Boolean = false,
) {
    val targets by vm.climateTargets.collectAsStateWithLifecycle()
    val target = targets[device.id] ?: device.temperature
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        DialFace(device, target.takeIf { device.climateOn }, ambient, estimated, (maxHeight - 28.dp).coerceIn(48.dp, 84.dp), allowTapOnArc) {
            if (it != target) vm.setTemperature(device, it)
        }
    }
}

@Composable
private fun DialFace(
    device: HomeEntity,
    target: Float?,
    ambient: Float?,
    estimated: Boolean,
    radius: Dp,
    allowTapOnArc: Boolean,
    onTarget: (Float) -> Unit,
) {
    val ink = LocalCardStyle.current.ink
    val limits = device.targetLimits
    val span = limits.endInclusive - limits.start
    val fraction by animateFloatAsState(
        if (target == null || span <= 0f) 0f else ((target - limits.start) / span).coerceIn(0f, 1f), label = "arco do ar")
    val currentLimits by rememberUpdatedState(limits)
    val knobPart by rememberUpdatedState(fraction)
    val report by rememberUpdatedState(onTarget)
    val edge = 10.dp
    Box(Modifier.size(radius * 2 + edge * 2, radius + 28.dp)) {
        // Com leitor de tela, o arco se comporta como um controle deslizante.
        val slider = if (target == null) Modifier else Modifier.semantics {
            contentDescription = "Temperatura do ar"
            progressBarRangeInfo = ProgressBarRangeInfo(target, limits, (span.roundToInt() - 1).coerceAtLeast(0))
            setProgress { value ->
                report(value.roundToInt().toFloat().coerceIn(limits.start, limits.endInclusive))
                true
            }
        }
        Canvas(Modifier.fillMaxSize().then(slider).pointerInput(radius, target != null, allowTapOnArc) {
            if (target == null) return@pointerInput
            val rPx = radius.toPx()
            val center = Offset(size.width / 2f, (edge + radius).toPx())
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val angle = PI * (1 + knobPart)
                val knob = center + Offset((cos(angle) * rPx).toFloat(), (sin(angle) * rPx).toFloat())
                val nearKnob = (down.position - knob).getDistance() <= 24.dp.toPx()
                if (allowTapOnArc) {
                    val dist = (down.position - center).getDistance()
                    val onArc = dist in (rPx - 32.dp.toPx())..(rPx + 32.dp.toPx()) &&
                        down.position.y <= center.y + 24.dp.toPx()
                    if (!nearKnob && !onArc) return@awaitEachGesture
                    down.consume()
                    report(dialTarget(down.position - center, currentLimits))
                    drag(down.id) { change ->
                        change.consume()
                        report(dialTarget(change.position - center, currentLimits))
                    }
                } else {
                    // Só o marcador ajusta a temperatura; no resto do card o gesto continua trocando de ambiente.
                    if (!nearKnob) return@awaitEachGesture
                    val start = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        ?: return@awaitEachGesture
                    report(dialTarget(start.position - center, currentLimits))
                    drag(start.id) { change ->
                        change.consume()
                        report(dialTarget(change.position - center, currentLimits))
                    }
                }
            }
        }) {
            val r = radius.toPx()
            val center = Offset(size.width / 2, edge.toPx() + r)
            val corner = Offset(center.x - r, center.y - r)
            val stroke = Stroke(8.dp.toPx(), cap = StrokeCap.Round)
            fun at(part: Float, distance: Float): Offset {
                val angle = PI * (1 + part)
                return center + Offset((cos(angle) * distance).toFloat(), (sin(angle) * distance).toFloat())
            }
            drawArc(ink.copy(alpha = .2f), 180f, 180f, false, corner, Size(r * 2, r * 2), style = stroke)
            // Um traço por grau, sem as pontas.
            val ticks = span.roundToInt()
            for (i in 1 until ticks) {
                val part = i / ticks.toFloat()
                drawLine(ink.copy(alpha = .4f), at(part, r - 10.dp.toPx()), at(part, r - 14.dp.toPx()), 1.dp.toPx(), StrokeCap.Round)
            }
            if (target != null) {
                drawArc(Brush.horizontalGradient(listOf(coldBlue, mildTeal, warmAmber), corner.x, corner.x + r * 2),
                    180f, 180f * fraction, false, corner, Size(r * 2, r * 2), style = stroke)
                val knob = at(fraction, r)
                drawCircle(coldBlue, 9.5.dp.toPx(), knob)
                drawCircle(Color.White, 8.dp.toPx(), knob)
                drawCircle(knobInk, 3.dp.toPx(), knob)
            }
        }
        Box(Modifier.align(Alignment.TopCenter).padding(top = edge + radius - 50.dp).height(50.dp),
            contentAlignment = Alignment.Center) {
            if (device.climateOn) LumiLabel(degrees(target), 40, ink, true)
            else LumiLabel(if (device.available) "Desligado" else "Indisponível", 18, ink, true)
        }
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            LumiLabel(degrees(limits.start), 11, ink.copy(alpha = .75f))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LumiLabel("Ambiente: ${degrees(ambient)}", 12, ink.copy(alpha = .9f), true)
                if (estimated) LumiLabel("Estimado", 10, ink.copy(alpha = .75f))
            }
            LumiLabel(degrees(limits.endInclusive), 11, ink.copy(alpha = .75f))
        }
    }
}
