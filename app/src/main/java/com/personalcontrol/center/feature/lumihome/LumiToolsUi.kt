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

private val toolShape = RoundedCornerShape(16.dp)
private val toolSurface = Color(0xCC101918)
private val toolEdge = Color.White.copy(alpha = .16f)
private val toolAccent = Color(0xFFFFAB19)

@Composable
internal fun StopwatchDisplay(tools: LumiToolsController, modifier: Modifier = Modifier) {
    val state by tools.stopwatch.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(state.startedAt) {
        now = android.os.SystemClock.elapsedRealtime()
        while (state.running) {
            delay(150)
            now = android.os.SystemClock.elapsedRealtime()
        }
    }
    Text(formatStopwatch(state.elapsed(now)), modifier, color = Color.White,
        fontFamily = FontFamily.Monospace, fontSize = 26.sp, fontWeight = FontWeight.SemiBold,
        maxLines = 1)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StopwatchTile(tools: LumiToolsController, modifier: Modifier, onOpen: () -> Unit) {
    val state by tools.stopwatch.collectAsStateWithLifecycle()
    Box(modifier.clip(toolShape).background(toolSurface).border(1.dp, toolEdge, toolShape)
        .combinedClickable(onClick = onOpen, onLongClick = { if (!tools.stopwatch.value.running) tools.resetStopwatch() })
        .padding(10.dp)) {
        LumiLabel("Cronômetro", 13, Color.White, true)
        StopwatchDisplay(tools, Modifier.align(Alignment.Center))
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = .07f)).border(1.dp, toolEdge, RoundedCornerShape(20.dp))
            .combinedClickable(onClick = { tools.toggleStopwatch() },
                onLongClick = { if (!tools.stopwatch.value.running) tools.resetStopwatch() })
            .padding(7.dp), contentAlignment = Alignment.Center) {
            LumiLabel(if (state.running) "Ⅱ  Pausar" else "▷  Iniciar", 12, Color.White.copy(alpha = .72f), true)
        }
    }
}

@Composable
internal fun CalculatorTile(tools: LumiToolsController, modifier: Modifier, onOpen: () -> Unit) {
    val state by tools.calculator.collectAsStateWithLifecycle()
    Box(modifier.clip(toolShape).background(toolSurface).border(1.dp, toolEdge, toolShape).clickable(onClick = onOpen)
        .padding(10.dp)) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(Icons.Rounded.Calculate, null, Modifier.size(30.dp), tint = toolAccent)
            LumiLabel("Calculadora", 13, Color.White)
            if (state.history.isNotEmpty()) LumiLabel(formatCalculator(state.entry), 12, Color.White.copy(alpha = .7f))
        }
    }
}

@Composable
internal fun LumiToolScreen(
    module: String, vm: LumiHomeViewModel, onHome: () -> Unit, onModule: (String) -> Unit, onBack: () -> Unit,
) {
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))) {
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                BackAction(Modifier.align(Alignment.CenterStart), onBack)
                HomeTabs("", onPanel = { onModule("painel") }, onTimer = { onModule("timer") },
                    onMusic = { onModule("musica") }, onHome = onHome)
                SettingsAction(Modifier.align(Alignment.CenterEnd)) { onModule("config") }
            }
            if (module == "calculadora") CalculatorScreen(vm.tools, Modifier.fillMaxWidth().weight(1f))
            else StopwatchScreen(vm.tools, Modifier.fillMaxWidth().weight(1f))
        }
    }
}

@Composable
private fun StopwatchScreen(tools: LumiToolsController, modifier: Modifier) {
    val state by tools.stopwatch.collectAsStateWithLifecycle()
    Box(modifier.clip(toolShape).background(toolSurface).border(1.dp, toolEdge, toolShape).padding(14.dp)) {
        LumiLabel("Cronômetro", 18, Color.White, true)
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            StopwatchDisplay(tools)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LumiChip(if (state.running) "Pausar" else "Iniciar", true) { tools.toggleStopwatch() }
                LumiChip("Zerar") { tools.resetStopwatch() }
            }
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
                Column(Modifier.weight(1f).fillMaxHeight().clip(toolShape).background(toolSurface)
                    .border(1.dp, toolEdge, toolShape).padding(12.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        LumiLabel("Calculadora", 17, Color.White, true, Modifier.weight(1f))
                        Icon(Icons.Rounded.Calculate, null, Modifier.size(18.dp), tint = toolAccent)
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        LumiLabel("Histórico recente", 12, Color.White.copy(alpha = .65f), modifier = Modifier.weight(1f))
                        if (state.history.isNotEmpty()) LumiChip("Limpar") { tools.clearHistory() }
                    }
                    if (state.history.isEmpty()) LumiLabel("Os resultados aparecerão aqui.", 12, Color.White.copy(alpha = .6f))
                    state.history.take(8).forEach { item ->
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = .08f))
                            .padding(9.dp), horizontalAlignment = Alignment.End) {
                            LumiLabel(item.expression, 12, Color.White.copy(alpha = .7f))
                            LumiLabel(item.result, 16, Color.White, true)
                        }
                    }
                }
            }
            Column(Modifier.weight(2f).fillMaxHeight().clip(toolShape).background(toolSurface)
                .border(1.dp, toolEdge, toolShape).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1.7f).clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = .35f)).padding(horizontal = 10.dp, vertical = 5.dp)) {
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
                                Text(state.expression, color = Color.White.copy(alpha = .65f),
                                    style = TextStyle(fontSize = expressionSize.sp,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Box(Modifier.fillMaxWidth().weight(if (hasExpression) .70f else 1f),
                            contentAlignment = Alignment.CenterEnd) {
                            Text(result, color = Color.White,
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
                            val color = if (op) toolAccent else if (key in setOf("AC", "±", "%"))
                                Color.White.copy(alpha = .22f) else Color.White.copy(alpha = .07f)
                            Box(Modifier.weight(if (key == "0") 2f else 1f).fillMaxHeight()
                                .clip(RoundedCornerShape(10.dp)).background(color)
                                .clickable { tools.press(key) }, contentAlignment = Alignment.Center) {
                                LumiLabel(key, 19, if (op) Color.Black else Color.White, true)
                            }
                        }
                    }
                }
                if (!wide && state.history.isNotEmpty()) {
                    LumiLabel("Último resultado · ${state.history.first().result}", 12, Color.White)
                }
            }
        }
    }
}
