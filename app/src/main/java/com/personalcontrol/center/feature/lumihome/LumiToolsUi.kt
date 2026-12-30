package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.Text
import kotlinx.coroutines.delay
import com.personalcontrol.center.core.design.LocalAnimationsEnabled
import com.personalcontrol.center.core.design.LocalReducedMotion

private val toolShape = RoundedCornerShape(16.dp)
private val toolEdge = Color.White.copy(alpha = .16f)

@Composable
internal fun StopwatchDisplay(tools: LumiToolsController, modifier: Modifier = Modifier, color: Color = LumiText) {
    val state by tools.stopwatch.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(state.startedAt) {
        now = android.os.SystemClock.elapsedRealtime()
        while (state.running) {
            delay(150)
            now = android.os.SystemClock.elapsedRealtime()
        }
    }
    val motion = LocalAnimationsEnabled.current && !LocalReducedMotion.current
    Box(modifier) {
        CountdownDigits(formatStopwatch(state.elapsed(now)), motion, color, FontFamily.Monospace,
            fontSize = 26.sp, digitWidth = 16.dp, digitHeight = 34.dp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StopwatchTile(tools: LumiToolsController, modifier: Modifier) {
    val state by tools.stopwatch.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val runningOrange = Color(0xFFFFAB19)
    val runningInk = Color(0xFF231600)
    val ink = if (state.running) runningInk else LumiText
    Box(modifier.clip(toolShape).background(if (state.running) runningOrange else LumiSurface).border(1.dp, toolEdge, toolShape)
        .combinedClickable(
            onClickLabel = if (state.running) "Pausar cronômetro" else "Iniciar cronômetro",
            onLongClickLabel = "Zerar cronômetro",
            onClick = { tools.toggleStopwatch() },
            onLongClick = {
                if (!tools.stopwatch.value.running) {
                    tools.resetStopwatch()
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            },
        ).padding(10.dp)) {
        LumiLabel("Cronômetro", 13, ink, true)
        StopwatchDisplay(tools, Modifier.align(Alignment.Center), ink)
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(if (state.running) ink.copy(alpha = .10f) else Color(0xFF3B82F6).copy(alpha = 0.10f))
                .border(
                    1.dp,
                    if (state.running) ink.copy(alpha = .20f) else Color(0xFF93C5FD).copy(alpha = 0.32f),
                    RoundedCornerShape(20.dp),
                )
                .padding(7.dp),
            contentAlignment = Alignment.Center,
        ) {
            LumiLabel(
                if (state.running) "Ⅱ  Pausar" else "▷  Iniciar",
                12,
                if (state.running) ink.copy(alpha = .90f) else Color.White,
                true,
            )
        }
    }
}

@Composable
internal fun CalculatorTile(modifier: Modifier, onOpen: () -> Unit) {
    Box(
        modifier
            .clip(toolShape)
            .background(LumiSurface)
            .border(1.dp, toolEdge, toolShape)
            .clickable(onClick = onOpen)
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.Calculate, null, Modifier.size(26.dp), tint = LocalCardStyle.current.accent)
            LumiLabel("Calculadora", 15, LumiText, true)
        }
    }
}

@Composable
internal fun LumiToolScreen(
    vm: LumiHomeViewModel, onHome: () -> Unit, onModule: (String) -> Unit, onBack: () -> Unit,
) {
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))) {
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val navConfig by vm.config.collectAsStateWithLifecycle()
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                BackAction(Modifier.align(Alignment.CenterStart), onBack)
                HomeTabs(
                    selected = "",
                    onPanel = { onModule("painel") },
                    onTimer = { onModule("timer") },
                    onMusic = { onModule("musica") },
                    onHome = onHome,
                    tabs = navConfig.resolvedTabs(),
                    onSelectTab = { id -> onModule("tab:$id") },
                )
                SettingsAction(Modifier.align(Alignment.CenterEnd)) { onModule("config") }
            }
            CalculatorScreen(vm.tools, Modifier.fillMaxWidth().weight(1f))
        }
    }
}

@Composable
private fun CalculatorScreen(tools: LumiToolsController, modifier: Modifier) {
    val state by tools.calculator.collectAsStateWithLifecycle()
    BoxWithConstraints(modifier) {
        val wide = maxWidth >= 600.dp
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (wide) {
                Column(Modifier.weight(1f).fillMaxHeight().clip(toolShape).background(LumiSurface)
                    .border(1.dp, toolEdge, toolShape).padding(12.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        LumiLabel("Calculadora", 17, LumiText, true, Modifier.weight(1f))
                        Icon(Icons.Rounded.Calculate, null, Modifier.size(18.dp), tint = LocalCardStyle.current.accent)
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        LumiLabel("Histórico recente", 12, LumiText.copy(alpha = .65f), modifier = Modifier.weight(1f))
                        if (state.history.isNotEmpty()) InsideCard { LumiChip("Limpar") { tools.clearHistory() } }
                    }
                    if (state.history.isEmpty()) LumiLabel("Os resultados aparecerão aqui.", 12, LumiText.copy(alpha = .6f))
                    state.history.take(8).forEach { item ->
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(LumiText.copy(alpha = .08f))
                            .padding(9.dp), horizontalAlignment = Alignment.End) {
                            LumiLabel(item.expression, 12, LumiText.copy(alpha = .7f))
                            LumiLabel(item.result, 16, LumiText, true)
                        }
                    }
                }
            }
            Column(Modifier.weight(2f).fillMaxHeight().clip(toolShape).background(LumiSurface)
                .border(1.dp, toolEdge, toolShape).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1.7f).clip(RoundedCornerShape(12.dp))
                    .background(LocalCardStyle.current.insetBackground).padding(horizontal = 10.dp, vertical = 5.dp)) {
                    val density = LocalDensity.current
                    val result = formatCalculator(state.entry)
                    val hasExpression = state.expression.isNotEmpty()
                    val resultHeight = maxHeight * if (hasExpression) .70f else 1f
                    val resultSize = with(density) {
                        minOf(32f, (resultHeight * .72f).toSp().value,
                            (maxWidth / (result.length.coerceAtLeast(1) * .8f)).toSp().value).coerceAtLeast(1f)
                    }
                    val expressionSize = with(density) {
                        minOf(12f, (maxHeight * .19f).toSp().value).coerceAtLeast(1f)
                    }
                    Column(Modifier.fillMaxSize()) {
                        if (hasExpression) {
                            Box(Modifier.fillMaxWidth().weight(.30f), contentAlignment = Alignment.CenterEnd) {
                                Text(state.expression, color = LumiText.copy(alpha = .65f),
                                    style = TextStyle(fontSize = expressionSize.sp,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Box(Modifier.fillMaxWidth().weight(if (hasExpression) .70f else 1f),
                            contentAlignment = Alignment.CenterEnd) {
                            Text(result, color = LumiText,
                                style = TextStyle(fontSize = resultSize.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)),
                                maxLines = 1, softWrap = false)
                        }
                    }
                }
                val rows = listOf(listOf("AC", "±", "%", "÷"), listOf("7", "8", "9", "×"),
                    listOf("4", "5", "6", "−"), listOf("1", "2", "3", "+"), listOf("0", ",", "="))
                rows.forEach { keys ->
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        keys.forEach { key ->
                            val op = key in setOf("÷", "×", "−", "+", "=")
                            val color = if (op) LocalCardStyle.current.accent else if (key in setOf("AC", "±", "%"))
                                LumiText.copy(alpha = .22f) else LumiText.copy(alpha = .07f)
                            Box(Modifier.weight(if (key == "0") 2f else 1f).fillMaxHeight()
                                .clip(RoundedCornerShape(10.dp)).background(color)
                                .clickable { tools.press(key) }, contentAlignment = Alignment.Center) {
                                LumiLabel(key, 19, if (op) (if (LocalCardStyle.current.light) Color.White else Color.Black) else LumiText, true)
                            }
                        }
                    }
                }
                if (!wide && state.history.isNotEmpty()) {
                    LumiLabel("Último resultado · ${state.history.first().result}", 12, LumiText)
                }
            }
        }
    }
}
