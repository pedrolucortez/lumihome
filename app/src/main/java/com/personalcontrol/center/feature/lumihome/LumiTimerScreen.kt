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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.core.design.UrbanistFamily
import com.personalcontrol.center.core.design.LocalAnimationsEnabled
import com.personalcontrol.center.core.design.LocalReducedMotion
import com.personalcontrol.center.core.navigation.LumiSpringCurve
import androidx.compose.animation.animateColorAsState


import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.ui.platform.LocalContext
import android.os.Build
import android.os.VibrationEffect
import android.os.VibrationAttributes
import android.os.VibratorManager
import android.media.AudioAttributes

private val timerBg = Color.Black
private val timerAmber = Color(0xFFFFAB19)
private val timerPill = RoundedCornerShape(50)
private val timerEndFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
internal fun LumiTimerScreen(
    vm: LumiHomeViewModel,
    onHome: () -> Unit,
    onModule: (String) -> Unit,
    tabId: String = "timer",
    onSelectTab: ((String) -> Unit)? = null,
    onBack: (() -> Unit)? = null,
) {
    val state by vm.pomodoro.state.collectAsStateWithLifecycle()
    val screenMode by vm.tools.timerScreenMode.collectAsStateWithLifecycle()
    val stopwatchState by vm.tools.stopwatch.collectAsStateWithLifecycle()
    val weather by vm.weather.collectAsStateWithLifecycle()
    var showingCountdown by rememberSaveable { mutableStateOf(state.isRunning || state.justFinished) }
    var hours by rememberSaveable { mutableIntStateOf(0) }
    var minutes by rememberSaveable { mutableIntStateOf(0) }
    var seconds by rememberSaveable { mutableIntStateOf(0) }
    var wheelVersion by remember { mutableIntStateOf(0) }
    LaunchedEffect(state.isRunning) { if (state.isRunning) showingCountdown = true }
    val total = hours * 3600 + minutes * 60 + seconds
    val progress = when {
        screenMode == TimerScreenMode.STOPWATCH -> if (stopwatchState.running) 1f else 0f
        showingCountdown || state.isRunning ->
            (state.remainingSeconds.toFloat() / state.durationSeconds.coerceAtLeast(1)).coerceIn(0f, 1f)
        else -> 0f
    }
    val motion = LocalAnimationsEnabled.current && !LocalReducedMotion.current
    val background by animateColorAsState(
        targetValue = if (screenMode == TimerScreenMode.TIMER && state.justFinished) Color(0xFFFF9400) else timerBg,
        animationSpec = tween(if (motion) 420 else 150, easing = LumiSpringCurve),
        label = "Timer background",
    )
    val reset = {
        vm.pomodoro.reset()
        showingCountdown = false
        hours = 0
        minutes = 0
        seconds = 0
    }
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)).background(background)) {
        Column(Modifier.fillMaxSize().padding(10.dp)) {
            LumiMainHeader(
                selectedTab = tabId,
                vm = vm,
                onPanel = { onModule("painel") },
                onHome = onHome,
                onTimer = {},
                onMusic = { onModule("musica") },
                onWeather = { onModule("clima") },
                onSettings = { onModule("config") },
                onSelectTab = onSelectTab,
                onBack = onBack,
                onMuse = { onModule("muse") },
            )
            Row(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 6.dp)
                    .clip(timerPill)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), timerPill)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TimerModeChip("Timer", selected = screenMode == TimerScreenMode.TIMER) { vm.tools.showTimerMode() }
                TimerModeChip("Cronômetro", selected = screenMode == TimerScreenMode.STOPWATCH) { vm.tools.showStopwatchMode() }
            }
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                if (screenMode == TimerScreenMode.TIMER && state.justFinished) {
                    TimerFinishedContent(reset)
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

                if (screenMode == TimerScreenMode.STOPWATCH) {
                    StopwatchFullContent(vm.tools, motion)
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (showingCountdown || state.isRunning) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                state.endsAtMs?.let { end ->
                                    Row(verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Icon(Icons.Outlined.Notifications, contentDescription = "Horário de término",
                                            tint = Color.White.copy(alpha = .72f), modifier = Modifier.size(15.dp))
                                        Text(
                                            Instant.ofEpochMilli(end).atZone(ZoneId.systemDefault()).format(timerEndFormatter),
                                            color = Color.White.copy(alpha = .72f),
                                            fontFamily = UrbanistFamily,
                                            fontSize = 12.sp,
                                        )
                                    }
                                }
                                CountdownDigits(state.formatRemaining(), motion)
                                Text(formatTimerDuration(state.durationSeconds), color = Color.White.copy(alpha = .72f),
                                    fontFamily = UrbanistFamily, fontSize = 12.sp)
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TimerButton(if (state.isRunning) "Pausar" else "Continuar", primary = true) {
                                    vm.pomodoro.toggleStartPause()
                                }
                                TimerButton("Reiniciar", action = reset)
                            }
                        } else {
                            key(wheelVersion) {
                                DurationWheel(hours, minutes, seconds, { hours = it }, { minutes = it }, { seconds = it })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TimerButton("Iniciar", primary = true, enabled = total > 0) {
                                    vm.pomodoro.selectDuration(total)
                                    vm.pomodoro.toggleStartPause()
                                    showingCountdown = true
                                }
                                TimerButton("Reiniciar") { hours = 0; minutes = 0; seconds = 0; wheelVersion++ }
                            }
                        }
                    }
                }
                }
            }
        }
    }
}

private fun formatTimerDuration(seconds: Int): String {
    val hours = seconds / 3600
    val minutes = seconds % 3600 / 60
    val remainder = seconds % 60
    return buildList {
        if (hours > 0) add("${hours}h")
        if (minutes > 0) add("${minutes}min")
        if (remainder > 0 || isEmpty()) add("${remainder}s")
    }.joinToString(" ")
}

@Composable
internal fun CountdownDigits(
    time: String, motion: Boolean, color: Color = Color.White,
    fontFamily: FontFamily = UrbanistFamily, fontSize: androidx.compose.ui.unit.TextUnit = 76.sp,
    digitWidth: androidx.compose.ui.unit.Dp = 48.dp, digitHeight: androidx.compose.ui.unit.Dp = 94.dp,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        time.forEachIndexed { index, digit ->
            if (digit == ':') {
                Text(":", color = color, fontFamily = fontFamily,
                    fontSize = fontSize, fontWeight = FontWeight.Bold)
            } else {
                Box(Modifier.width(digitWidth).height(digitHeight), contentAlignment = Alignment.Center) {
                    if (motion) {
                        AnimatedContent(
                            targetState = digit,
                            transitionSpec = {
                                (slideInVertically(tween(220)) { -it } + fadeIn(tween(180))) togetherWith
                                    (slideOutVertically(tween(220)) { it } + fadeOut(tween(160)))
                            },
                            label = "Dígito $index",
                        ) { value ->
                            Text(value.toString(), color = color, fontFamily = fontFamily,
                                fontSize = fontSize, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text(digit.toString(), color = color, fontFamily = fontFamily,
                            fontSize = fontSize, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DurationWheel(
    hours: Int, minutes: Int, seconds: Int,
    onHours: (Int) -> Unit, onMinutes: (Int) -> Unit, onSeconds: (Int) -> Unit,
) {
    val style = LocalCardStyle.current
    Box(Modifier.width(300.dp).height(220.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(9.dp))
            .background(style.background)
            .border(1.dp, style.ink.copy(alpha = .12f), RoundedCornerShape(9.dp)))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly) {
            DurationWheelColumn(hours, 24, "horas", onHours)
            DurationWheelColumn(minutes, 60, "min", onMinutes)
            DurationWheelColumn(seconds, 60, "s", onSeconds)
        }
    }
}

@Composable
private fun DurationWheelColumn(value: Int, count: Int, unit: String, onChange: (Int) -> Unit) {
    val style = LocalCardStyle.current
    val list = rememberLazyListState(initialFirstVisibleItemIndex = value)
    val fling = rememberSnapFlingBehavior(lazyListState = list)
    val scope = rememberCoroutineScope()
    val currentOnChange by rememberUpdatedState(onChange)
    val context = LocalContext.current
    val vibrator = remember(context) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    }
    LaunchedEffect(list, vibrator) {
        var previous = value
        snapshotFlow { (list.firstVisibleItemIndex +
            if (list.firstVisibleItemScrollOffset >= (list.layoutInfo.visibleItemsInfo.firstOrNull()?.size?.div(2) ?: Int.MAX_VALUE)) 1 else 0
        ).coerceIn(0, count - 1) }.collect { selected ->
            if (selected != previous) {
                if (vibrator?.hasVibrator() == true) {
                    val effect = VibrationEffect.createOneShot(30L, 255)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        vibrator.vibrate(effect, VibrationAttributes.Builder()
                            .setUsage(VibrationAttributes.USAGE_TOUCH).build())
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator.vibrate(effect, AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    }
                }
                previous = selected
            }
            currentOnChange(selected)
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        LazyColumn(
            modifier = Modifier.width(48.dp).height(220.dp),
            state = list,
            flingBehavior = fling,
            contentPadding = PaddingValues(vertical = 88.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(count) { index ->
                val distance = kotlin.math.abs(index - value)
                Box(Modifier.fillMaxWidth().height(44.dp).clickable {
                    scope.launch { list.animateScrollToItem(index) }
                }, contentAlignment = Alignment.Center) {
                    Text(index.toString(), fontFamily = UrbanistFamily,
                        fontSize = if (distance == 0) 26.sp else 22.sp,
                        fontWeight = if (distance == 0) FontWeight.SemiBold else FontWeight.Medium,
                        color = style.ink.copy(alpha = when (distance) { 0 -> 1f; 1 -> .55f; else -> .28f }))
                }
            }
        }
        Text(unit, color = style.ink.copy(alpha = .85f), fontFamily = UrbanistFamily, fontSize = 12.sp)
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
private fun TimerModeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(timerPill)
            .background(if (selected) timerAmber else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = UrbanistFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) timerBg else Color.White.copy(alpha = 0.78f),
        )
    }
}

@Composable
private fun StopwatchFullContent(tools: LumiToolsController, motion: Boolean) {
    val state by tools.stopwatch.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(state.startedAt, state.running) {
        now = android.os.SystemClock.elapsedRealtime()
        while (state.running) {
            kotlinx.coroutines.delay(150L)
            now = android.os.SystemClock.elapsedRealtime()
        }
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = if (state.running) "CRONÔMETRO EM ANDAMENTO" else "CRONÔMETRO",
            color = if (state.running) timerAmber else Color.White.copy(alpha = 0.65f),
            fontFamily = UrbanistFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp,
        )
        CountdownDigits(formatStopwatch(state.elapsed(now)), motion, fontSize = 72.sp, digitWidth = 46.dp, digitHeight = 90.dp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TimerButton(if (state.running) "Pausar" else "Iniciar", primary = true) {
                tools.toggleStopwatch()
            }
            TimerButton("Zerar") {
                tools.resetStopwatch()
            }
        }
    }
}

@Composable
private fun TimerButton(label: String, primary: Boolean = false, enabled: Boolean = true, action: () -> Unit) {
    val style = LocalCardStyle.current
    Box(Modifier.clip(timerPill)
        .background(if (primary && enabled) timerAmber else style.background)
        .border(1.dp, if (primary && enabled) Color.Transparent else style.ink.copy(alpha = .25f), timerPill)
        .clickable(enabled = enabled, onClick = action)
        .height(36.dp).widthIn(min = 84.dp).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center) {
        Text(label, fontFamily = UrbanistFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            color = if (primary && enabled) timerBg else style.ink.copy(alpha = if (enabled) 1f else .45f))
    }
}
