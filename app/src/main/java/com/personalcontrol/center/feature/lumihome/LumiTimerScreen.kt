package com.personalcontrol.center.feature.lumihome

import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.core.design.UrbanistFamily
import com.personalcontrol.center.core.design.LocalAnimationsEnabled
import com.personalcontrol.center.core.design.LocalReducedMotion
import com.personalcontrol.center.core.navigation.LumiSpringCurve
import androidx.compose.animation.animateColorAsState

private val timerBg = Color(0xFF000000)
private val timerAmber = Color(0xFFFFAB19)
private val timerMuted = Color(0xFF303635)
private val timerPill = RoundedCornerShape(50)

@Composable
internal fun LumiTimerScreen(vm: LumiHomeViewModel, onHome: () -> Unit, onModule: (String) -> Unit) {
    val state by vm.pomodoro.state.collectAsStateWithLifecycle()
    val weather by vm.weather.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }
    val progress = (state.remainingSeconds.toFloat() / state.durationSeconds.coerceAtLeast(1)).coerceIn(0f, 1f)
    val motion = LocalAnimationsEnabled.current && !LocalReducedMotion.current
    val background by animateColorAsState(
        targetValue = if (state.justFinished) Color(0xFFFF9400) else timerBg,
        animationSpec = tween(if (motion) 420 else 150, easing = LumiSpringCurve),
        label = "Timer background",
    )
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)).background(background)) {
        Column(Modifier.fillMaxSize().padding(10.dp)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                WeatherPill(weather, { onModule("clima") }, Modifier.align(Alignment.CenterStart))
                HomeTabs("timer", onPanel = { onModule("painel") }, onTimer = {},
                    onMusic = { onModule("musica") }, onHome = onHome)
                SettingsAction(Modifier.align(Alignment.CenterEnd)) { onModule("config") }
            }
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                if (state.justFinished) {
                    TimerFinishedContent { vm.pomodoro.reset() }
                } else {
                Canvas(Modifier.fillMaxSize().padding(5.dp)) {
                    val inset = 5.dp.toPx()
                    val radius = 20.dp.toPx()
                    val path = Path().apply {
                        addRoundRect(RectF(inset, inset, size.width - inset, size.height - inset),
                            radius, radius, Path.Direction.CW)
                    }
                    val measure = PathMeasure(path, true)
                    val length = measure.length
                    if (length > 0f) {
                        val count = (length / 13.dp.toPx()).toInt().coerceAtLeast(1)
                        val pos = FloatArray(2)
                        val tangent = FloatArray(2)
                        val tick = 8.dp.toPx()
                        for (index in 0 until count) {
                            val fraction = index.toFloat() / count
                            if (measure.getPosTan(length * fraction, pos, tangent)) {
                                val start = Offset(pos[0], pos[1])
                                val end = Offset(pos[0] - tangent[1] * tick, pos[1] + tangent[0] * tick)
                                drawLine(
                                    if (fraction <= progress) timerAmber else timerAmber.copy(alpha = .25f),
                                    start, end, strokeWidth = 1.7.dp.toPx(), cap = StrokeCap.Round,
                                )
                            }
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(state.formatRemaining(), color = Color.White, fontFamily = UrbanistFamily,
                        fontSize = 46.sp, fontWeight = FontWeight.Medium)
                    Text(if (state.durationSeconds % 60 == 0) "${state.durationSeconds / 60} MIN"
                        else "%02d:%02d".format(state.durationSeconds / 60, state.durationSeconds % 60),
                        color = timerAmber, fontFamily = UrbanistFamily,
                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TimerButton("5m", selected = state.durationSeconds == 300) { vm.pomodoro.selectMinutes(5) }
                        TimerButton("10m", selected = state.durationSeconds == 600) { vm.pomodoro.selectMinutes(10) }
                        TimerButton(if (state.isRunning) "Pausar" else "Iniciar", primary = true) { vm.pomodoro.toggleStartPause() }
                        TimerButton("Reiniciar") { vm.pomodoro.reset() }
                        TimerButton("15m", selected = state.durationSeconds == 900) { vm.pomodoro.selectMinutes(15) }
                        TimerButton("30m", selected = state.durationSeconds == 1800) { vm.pomodoro.selectMinutes(30) }
                    }
                    TimerButton("Definir tempo") { editing = true }
                }
                }
            }
        }
    }
    if (editing) {
        var minutes by remember { mutableStateOf((state.durationSeconds / 60).toString()) }
        var seconds by remember { mutableStateOf((state.durationSeconds % 60).toString().padStart(2, '0')) }
        val m = minutes.toIntOrNull()
        val s = seconds.toIntOrNull()
        val total = if (m != null && s != null && m in 0..180 && s in 0..59) m * 60 + s else 0
        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = timerAmber,
            unfocusedBorderColor = Color.White.copy(alpha = .5f),
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedLabelColor = timerAmber,
            unfocusedLabelColor = Color.White.copy(alpha = .8f),
        )
        LumiAlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Definir tempo") },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(minutes, { if (it.length <= 3 && it.all(Char::isDigit)) minutes = it },
                        label = { Text("Minutos") }, singleLine = true, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = fieldColors)
                    OutlinedTextField(seconds, { if (it.length <= 2 && it.all(Char::isDigit)) seconds = it },
                        label = { Text("Segundos") }, singleLine = true, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = fieldColors)
                }
            },
            confirmButton = {
                Box(Modifier.clip(timerPill).background(if (total in 1..10_800) timerAmber else timerMuted)
                    .clickable(enabled = total in 1..10_800) {
                        vm.pomodoro.selectDuration(total)
                        editing = false
                    }.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text("Aplicar", color = if (total in 1..10_800) timerBg else Color.White)
                }
            },
            dismissButton = { TimerButton("Cancelar") { editing = false } },
        )
    }

}

@Composable
private fun TimerFinishedContent(reset: () -> Unit) {
    val pulse by rememberInfiniteTransition(label = "Conclusão do timer").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "Pulso",
    )
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val radius = size.minDimension * (.24f + pulse * .24f)
                        drawCircle(Color.Black.copy(alpha = .10f * (1f - pulse)), radius = radius)
                        drawCircle(Color.Black.copy(alpha = .14f * (1f - pulse)), radius = radius,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("O timer acabou", color = Color.Black, fontFamily = UrbanistFamily,
                            fontSize = 36.sp, fontWeight = FontWeight.SemiBold)
                        Box(Modifier.clip(timerPill).background(Color.Black).clickable(onClick = reset)
                            .padding(horizontal = 24.dp, vertical = 12.dp)) {
                            Text("Reiniciar", color = Color.White, fontFamily = UrbanistFamily, fontSize = 16.sp)
                        }
                    }
    }
}

@Composable
private fun TimerButton(label: String, primary: Boolean = false, selected: Boolean = false, action: () -> Unit) {
    val style = LocalCardStyle.current
    Box(Modifier.clip(timerPill).background(if (primary) timerAmber else style.background)
        .border(if (selected) 2.dp else 1.dp, if (selected) timerAmber else if (primary) Color.Transparent else Color.White.copy(alpha = .25f), timerPill)
        .clickable(onClick = action).height(36.dp).padding(horizontal = if (primary) 16.dp else 10.dp),
        contentAlignment = Alignment.Center) {
        Text(label, fontFamily = UrbanistFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            color = if (primary) timerBg else style.ink)
    }
}
