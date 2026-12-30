package com.personalcontrol.center.feature.lumihome

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import com.personalcontrol.center.core.common.DevicePowerController
import com.personalcontrol.center.core.common.findActivity
import com.personalcontrol.center.core.common.rememberMediaVolumeController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.personalcontrol.center.R
import com.personalcontrol.center.core.design.UrbanistFamily
import com.personalcontrol.center.domain.model.withoutPasswordList
import com.personalcontrol.center.integrations.quotes.MarketQuotesParser
import com.personalcontrol.center.integrations.recipes.RecipesParser
import kotlinx.coroutines.delay
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import com.personalcontrol.center.core.common.PomodoroPreset

private val extraQuoteGreen = Color(0xFF4ADE80)
private val extraQuoteRed = Color(0xFFF87171)

/**
 * 1. Post-it / Recados da casa (uses persisted scratchpadText).
 */
@Composable
internal fun PostItWidget(vm: LumiHomeViewModel, modifier: Modifier) {
    val style = LocalCardStyle.current
    val prefs by vm.userPrefs.collectAsStateWithLifecycle()
    val text = prefs.scratchpadText.trim()
    var editing by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier.panelCard(style.background).clickable { editing = true }.padding(12.dp),
    ) {
        val compact = maxHeight < 95.dp
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.StickyNote2, null, Modifier.size(17.dp), tint = style.accent)
                Text(
                    text = "Recados",
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(Icons.Rounded.Edit, "Editar recado", Modifier.size(15.dp), tint = style.ink.copy(alpha = 0.65f))
            }
            Text(
                text = text.ifEmpty { "Toque para escrever um recado…" },
                color = if (text.isEmpty()) style.ink.copy(alpha = 0.55f) else style.ink.copy(alpha = 0.92f),
                fontFamily = UrbanistFamily,
                fontSize = if (compact) 12.sp else 13.sp,
                lineHeight = if (compact) 16.sp else 18.sp,
                maxLines = if (compact) 2 else 6,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (editing) {
        var draft by remember(text) { mutableStateOf(prefs.scratchpadText) }
        LumiAlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Recados da casa") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(4_000) },
                    label = { Text("Escreva um aviso ou lista rápida") },
                    minLines = 3,
                    maxLines = 7,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (draft.isNotEmpty()) {
                        LumiChip("Limpar") {
                            draft = ""
                        }
                    }
                    LumiChip("Salvar", selected = true) {
                        vm.savePostIt(draft)
                        editing = false
                    }
                }
            },
            dismissButton = { LumiChip("Cancelar") { editing = false } },
        )
    }
}

/**
 * 2. Resumo do Redmine (horas do dia + tarefas abertas + atalho).
 */
@Composable
internal fun RedmineSummaryWidget(
    vm: LumiHomeViewModel,
    modifier: Modifier,
    onOpenRedmine: () -> Unit,
) {
    val style = LocalCardStyle.current
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val openIssues = remember(snapshot.redmineIssues) {
        snapshot.redmineIssues.filter { !it.statusName.contains("fech", ignoreCase = true) }
    }
    val logged = snapshot.redmineLoggedTodayHours
    val goal = snapshot.redmineDailyHoursGoal.coerceAtLeast(0.5)
    val progress = (logged / goal).toFloat().coerceIn(0f, 1f)
    val hoursLabel = remember(logged, goal) {
        String.format(Locale.forLanguageTag("pt-BR"), "%.1fh / %.0fh", logged, goal)
    }

    BoxWithConstraints(
        modifier.panelCard(style.background).clickable(onClick = onOpenRedmine).padding(12.dp),
    ) {
        val compact = maxHeight < 95.dp
        val tall = maxHeight >= 115.dp
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_redmine_logo),
                    contentDescription = "Redmine",
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Redmine",
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(style.ink.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = hoursLabel,
                        color = if (logged >= goal) extraQuoteGreen else style.accent,
                        fontFamily = UrbanistFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)) {
                Text(
                    text = when (openIssues.size) {
                        0 -> "Nenhuma tarefa aberta"
                        1 -> "1 tarefa aberta"
                        else -> "${openIssues.size} tarefas abertas"
                    },
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = if (compact) 13.sp else 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(style.ink.copy(alpha = 0.18f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress)
                            .clip(RoundedCornerShape(50))
                            .background(if (logged >= goal) extraQuoteGreen else style.accent),
                    )
                }
                if (tall && openIssues.isNotEmpty()) {
                    Text(
                        text = "#${openIssues.first().id} · ${openIssues.first().subject}",
                        color = style.ink.copy(alpha = 0.72f),
                        fontFamily = UrbanistFamily,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * 3. Próximo evento com contagem regressiva ao vivo.
 */
@Composable
internal fun NextEventWidget(
    vm: LumiHomeViewModel,
    modifier: Modifier,
    onOpenAgenda: () -> Unit,
) {
    val style = LocalCardStyle.current
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val next = remember(snapshot.calendarEvents, nowMs) {
        snapshot.calendarEvents.filter { it.endTimeMs > nowMs }.minByOrNull { it.startTimeMs }
    }
    val localeBr = remember { Locale.forLanguageTag("pt-BR") }
    val timeFmt = remember(localeBr) { SimpleDateFormat("HH:mm", localeBr) }
    val dayFmt = remember(localeBr) { SimpleDateFormat("EEE, d/MM", localeBr) }

    val countdown = remember(next, nowMs) {
        if (next == null) "Livre"
        else {
            val diffMin = ((next.startTimeMs - nowMs) / 60_000L)
            when {
                next.isAllDay -> "Dia todo"
                diffMin <= 0 -> "Agora"
                diffMin < 60 -> "Em ${diffMin} min"
                diffMin < 24 * 60 -> {
                    val h = diffMin / 60
                    val m = diffMin % 60
                    if (m > 0) "Em ${h}h ${m}m" else "Em ${h}h"
                }
                else -> dayFmt.format(Date(next.startTimeMs)).replaceFirstChar { it.uppercase() }
            }
        }
    }

    BoxWithConstraints(
        modifier.panelCard(style.background).clickable(onClick = onOpenAgenda).padding(12.dp),
    ) {
        val compact = maxHeight < 95.dp
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Event, null, Modifier.size(17.dp), tint = style.accent)
                Text(
                    text = "Próximo evento",
                    color = style.ink.copy(alpha = 0.78f),
                    fontFamily = UrbanistFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (countdown == "Agora") style.accent.copy(alpha = 0.28f) else style.ink.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = countdown,
                        color = if (countdown == "Agora") style.accent else style.ink,
                        fontFamily = UrbanistFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = next?.title ?: "Sem próximos eventos",
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = if (compact) 14.sp else 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = if (compact) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (next != null) {
                    val subtitle = if (next.isAllDay) {
                        dayFmt.format(Date(next.startTimeMs)).replaceFirstChar { it.uppercase() }
                    } else {
                        "${timeFmt.format(Date(next.startTimeMs))} – ${timeFmt.format(Date(next.endTimeMs))}"
                    }
                    Text(
                        text = subtitle,
                        color = style.ink.copy(alpha = 0.72f),
                        fontFamily = UrbanistFamily,
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * 4. Lista de compras / Lembretes com checkbox e botão + rápido.
 */
@Composable
internal fun RemindersListWidget(
    vm: LumiHomeViewModel,
    modifier: Modifier,
    onOpenAgenda: () -> Unit,
) {
    val style = LocalCardStyle.current
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val pending = remember(snapshot.reminders) {
        snapshot.reminders.withoutPasswordList().filterNot { it.isCompleted }
    }
    var showAdd by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier.panelCard(style.background).padding(12.dp),
    ) {
        val maxItems = if (maxHeight >= 150.dp) 6 else 3
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    Modifier.weight(1f).clickable(onClick = onOpenAgenda),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.Checklist, null, Modifier.size(17.dp), tint = style.accent)
                    Text(
                        text = "Lembretes",
                        color = style.ink,
                        fontFamily = UrbanistFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    if (pending.isNotEmpty()) {
                        Text(
                            text = "${pending.size}",
                            color = style.ink.copy(alpha = 0.65f),
                            fontFamily = UrbanistFamily,
                            fontSize = 12.sp,
                        )
                    }
                }
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(style.ink.copy(alpha = 0.14f))
                        .border(0.75.dp, style.ink.copy(alpha = 0.25f), CircleShape)
                        .clickable { showAdd = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Add, "Novo lembrete", Modifier.size(16.dp), tint = style.ink)
                }
            }

            if (pending.isEmpty()) {
                Box(
                    Modifier.fillMaxWidth().weight(1f).clickable(onClick = onOpenAgenda),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Tudo concluído",
                        color = style.ink.copy(alpha = 0.65f),
                        fontFamily = UrbanistFamily,
                        fontSize = 13.sp,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(pending.take(maxItems), key = { it.id }) { item ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(style.ink.copy(alpha = 0.08f))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    vm.toggleReminder(item)
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = "Concluir",
                                modifier = Modifier.size(16.dp),
                                tint = style.ink.copy(alpha = 0.72f),
                            )
                            Text(
                                text = item.title,
                                color = style.ink,
                                fontFamily = UrbanistFamily,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var newTitle by remember { mutableStateOf("") }
        LumiAlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Novo lembrete / item") },
            text = {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = { Text("Ex.: Comprar café") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                LumiChip("Adicionar", selected = true) {
                    if (newTitle.isNotBlank()) {
                        vm.createReminder(newTitle, LocalDate.now(), null)
                        showAdd = false
                    }
                }
            },
            dismissButton = { LumiChip("Cancelar") { showAdd = false } },
        )
    }
}

/**
 * 5. Dimmer de luz dedicado (liga/desliga + slider de brilho direto no widget).
 */
@Composable
internal fun LightDimmerWidget(
    entity: HomeEntity?,
    fallbackLabel: String,
    vm: LumiHomeViewModel,
    modifier: Modifier,
) {
    val style = LocalCardStyle.current
    if (entity == null) {
        Box(modifier.panelCard(style.background).padding(12.dp), contentAlignment = Alignment.Center) {
            Text(
                text = "$fallbackLabel\n(indisponível)",
                color = style.ink.copy(alpha = 0.7f),
                fontFamily = UrbanistFamily,
                fontSize = 12.sp,
            )
        }
        return
    }

    val caps = remember(entity.attributes) { entity.lightCapabilities() }
    val remotePct = (caps.brightnessPct ?: if (entity.on) 100 else 0).coerceIn(0, 100)
    var dragging by remember(entity.id) { mutableStateOf(false) }
    var localPct by remember(entity.id) { mutableFloatStateOf(remotePct.toFloat()) }
    LaunchedEffect(remotePct, dragging) {
        if (!dragging) localPct = remotePct.toFloat()
    }

    val statusText = when {
        !entity.available -> "Offline"
        !entity.on -> "Off"
        else -> "${localPct.roundToInt().coerceIn(1, 100)}%"
    }

    Box(modifier.panelCard(style.background).padding(12.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (entity.on) style.accent.copy(alpha = 0.25f) else style.ink.copy(alpha = 0.12f))
                        .border(
                            1.dp,
                            if (entity.on) style.accent.copy(alpha = 0.7f) else style.ink.copy(alpha = 0.22f),
                            CircleShape,
                        )
                        .clickable(enabled = entity.available) { vm.toggle(entity) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Lightbulb,
                        contentDescription = if (entity.on) "Desligar" else "Ligar",
                        modifier = Modifier.size(18.dp),
                        tint = if (entity.on) style.accent else style.ink.copy(alpha = 0.7f),
                    )
                }
                Text(
                    text = entity.name,
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = statusText,
                    color = if (entity.on) style.accent else style.ink.copy(alpha = 0.65f),
                    fontFamily = UrbanistFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Slider(
                value = if (entity.on || dragging) localPct.coerceIn(1f, 100f) else 1f,
                onValueChange = { value ->
                    dragging = true
                    localPct = value
                    vm.commandDebounced(
                        key = "dimmer:${entity.id}",
                        domain = "light",
                        service = "turn_on",
                        id = entity.id,
                        extra = buildJsonObject { put("brightness_pct", value.roundToInt().coerceIn(1, 100)) },
                    )
                },
                onValueChangeFinished = { dragging = false },
                enabled = entity.available,
                valueRange = 1f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = if (entity.on || dragging) style.accent else style.ink.copy(alpha = 0.6f),
                    activeTrackColor = if (entity.on || dragging) style.accent else style.ink.copy(alpha = 0.35f),
                    inactiveTrackColor = style.ink.copy(alpha = 0.18f),
                ),
                modifier = Modifier.fillMaxWidth().height(26.dp),
            )
        }
    }
}

/**
 * 6. Controle rápido do tablet (Brilho + Volume + atalho Descanso).
 */
@Composable
internal fun DeviceControlsWidget(vm: LumiHomeViewModel, modifier: Modifier) {
    val style = LocalCardStyle.current
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val prefs by vm.userPrefs.collectAsStateWithLifecycle()
    var localBrightness by remember {
        mutableFloatStateOf(prefs.manualBrightness.coerceIn(0.05f, 1f))
    }
    var draggingBrightness by remember { mutableStateOf(false) }
    LaunchedEffect(prefs.manualBrightness, draggingBrightness) {
        if (!draggingBrightness) {
            localBrightness = prefs.manualBrightness.coerceIn(0.05f, 1f)
        }
    }
    val volumeController = rememberMediaVolumeController()

    Box(modifier.panelCard(style.background).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Brightness6, "Brilho", Modifier.size(18.dp), tint = style.accent)
                Slider(
                    value = localBrightness,
                    onValueChange = {
                        draggingBrightness = true
                        localBrightness = it
                        activity?.let { act -> DevicePowerController.applyWindowBrightness(act, it) }
                    },
                    onValueChangeFinished = {
                        draggingBrightness = false
                        vm.setManualBrightness(localBrightness)
                    },
                    valueRange = 0.05f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = style.ink,
                        activeTrackColor = style.accent,
                        inactiveTrackColor = style.ink.copy(alpha = 0.2f),
                    ),
                    modifier = Modifier.weight(1f).height(24.dp),
                )
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(style.ink.copy(alpha = 0.14f))
                        .border(0.75.dp, style.ink.copy(alpha = 0.24f), CircleShape)
                        .clickable { vm.enterRestMode() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Bedtime, "Modo descanso", Modifier.size(15.dp), tint = style.ink)
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val muted = volumeController.isMuted
                val volIcon = when {
                    muted -> Icons.AutoMirrored.Rounded.VolumeOff
                    volumeController.volume / volumeController.maxVolume < 0.5f -> Icons.AutoMirrored.Rounded.VolumeDown
                    else -> Icons.AutoMirrored.Rounded.VolumeUp
                }
                Icon(
                    volIcon,
                    if (muted) "Ativar som" else "Silenciar",
                    Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable { volumeController.toggleMute() },
                    tint = if (muted) style.ink.copy(alpha = 0.55f) else style.ink,
                )
                Slider(
                    value = volumeController.volume,
                    onValueChange = volumeController::onVolumeDrag,
                    onValueChangeFinished = volumeController::onVolumeDragFinished,
                    valueRange = 0f..volumeController.maxVolume.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = style.ink,
                        activeTrackColor = style.ink.copy(alpha = 0.85f),
                        inactiveTrackColor = style.ink.copy(alpha = 0.2f),
                    ),
                    modifier = Modifier.weight(1f).height(24.dp),
                )
                Text(
                    text = "${volumeController.percent}%",
                    color = style.ink.copy(alpha = 0.72f),
                    fontFamily = UrbanistFamily,
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(min = 42.dp),
                )
            }
        }
    }
}

/**
 * 7. Atalho direto para o Modo Descanso (1×1).
 */
@Composable
internal fun RestShortcutWidget(vm: LumiHomeViewModel, modifier: Modifier) {
    val style = LocalCardStyle.current
    Box(
        modifier.panelCard(style.background).clickable { vm.enterRestMode() }.padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(style.ink.copy(alpha = 0.14f))
                    .border(1.dp, style.ink.copy(alpha = 0.28f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Bedtime, "Modo descanso", Modifier.size(20.dp), tint = style.accent)
            }
            Text(
                text = "Descanso",
                color = style.ink,
                fontFamily = UrbanistFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

/**
 * 8. Cotações rápidas (Dólar, Euro, Bitcoin via AwesomeAPI gratuita).
 */
@Composable
internal fun MarketQuotesWidget(vm: LumiHomeViewModel, modifier: Modifier) {
    val style = LocalCardStyle.current
    val state by vm.quotes.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.refreshQuotes(force = false) }

    BoxWithConstraints(
        modifier.panelCard(style.background).clickable { vm.refreshQuotes(force = true) }.padding(12.dp),
    ) {
        val compact = maxHeight < 95.dp
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.CurrencyExchange, null, Modifier.size(16.dp), tint = style.accent)
                Text(
                    text = "Cotações",
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    Icons.Rounded.Refresh,
                    "Atualizar",
                    Modifier.size(15.dp),
                    tint = style.ink.copy(alpha = if (state.loading) 0.4f else 0.72f),
                )
            }

            when {
                state.quotes.isNotEmpty() && compact -> {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        state.quotes.forEach { q ->
                            Column(horizontalAlignment = Alignment.Start) {
                                Text(
                                    q.code,
                                    color = style.ink.copy(alpha = 0.65f),
                                    fontFamily = UrbanistFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    MarketQuotesParser.formatBrl(q.code, q.bid),
                                    color = style.ink,
                                    fontFamily = UrbanistFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                                val deltaColor = if (q.pctChange >= 0.0) extraQuoteGreen else extraQuoteRed
                                Text(
                                    MarketQuotesParser.formatPct(q.pctChange),
                                    color = deltaColor,
                                    fontFamily = UrbanistFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
                state.quotes.isNotEmpty() -> {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        state.quotes.forEach { q ->
                            val deltaColor = if (q.pctChange >= 0.0) extraQuoteGreen else extraQuoteRed
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    q.label,
                                    color = style.ink.copy(alpha = 0.8f),
                                    fontFamily = UrbanistFamily,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    MarketQuotesParser.formatBrl(q.code, q.bid),
                                    color = style.ink,
                                    fontFamily = UrbanistFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    MarketQuotesParser.formatPct(q.pctChange),
                                    color = deltaColor,
                                    fontFamily = UrbanistFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
                state.loading -> Text(
                    "Atualizando…",
                    color = style.ink.copy(alpha = 0.65f),
                    fontFamily = UrbanistFamily,
                    fontSize = 12.sp,
                )
                else -> Text(
                    "Toque para atualizar",
                    color = style.ink.copy(alpha = 0.65f),
                    fontFamily = UrbanistFamily,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

/**
 * 9. Bateria e rede do tablet (1×1).
 */
@Composable
internal fun BatteryNetworkWidget(modifier: Modifier) {
    val style = LocalCardStyle.current
    val context = LocalContext.current
    var batteryPct by remember { mutableIntStateOf(-1) }
    var charging by remember { mutableStateOf(false) }
    var networkLabel by remember { mutableStateOf(readExtraNetworkLabel(context)) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent == null) return
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (level >= 0 && scale > 0) batteryPct = ((level * 100f) / scale).roundToInt()
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
                networkLabel = readExtraNetworkLabel(context)
            }
        }
        val sticky = ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        sticky?.let { receiver.onReceive(context, it) }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    val batteryTint = when {
        charging -> extraQuoteGreen
        batteryPct in 0..20 -> extraQuoteRed
        else -> style.ink
    }
    val batteryIcon = if (charging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd
    val netIcon = if (networkLabel == "Offline") Icons.Rounded.WifiOff else Icons.Rounded.Wifi

    Box(modifier.panelCard(style.background).padding(10.dp), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(batteryIcon, "Bateria", Modifier.size(20.dp), tint = batteryTint)
                Text(
                    text = if (batteryPct >= 0) "$batteryPct%" else "—",
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(style.ink.copy(alpha = 0.12f))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(netIcon, networkLabel, Modifier.size(12.dp), tint = if (networkLabel == "Offline") extraQuoteRed else style.accent)
                Text(
                    text = networkLabel,
                    color = style.ink.copy(alpha = 0.85f),
                    fontFamily = UrbanistFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun readExtraNetworkLabel(context: Context): String {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return "Offline"
    val caps = cm.activeNetwork?.let(cm::getNetworkCapabilities) ?: return "Offline"
    return when {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Cabo"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Dados"
        else -> "Online"
    }
}

private val tudoGostosoCategories = listOf(
    "Airfryer",
    "Almoço rápido",
    "Bolos",
    "Massas",
    "Sobremesas",
    "Frango",
)

private fun openTudoGostoso(context: Context, query: String, vm: LumiHomeViewModel) {
    val url = RecipesParser.tudoGostosoSearchUrl(query)
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }.onFailure {
        vm.notify("Não foi possível abrir o TudoGostoso")
    }
}

/**
 * 10. Receitas híbrido: receita do dia + ingredientes + preparo (TheMealDB gratuita)
 * com busca direta e categorias do TudoGostoso.
 */
@Composable
internal fun RecipesWidget(
    vm: LumiHomeViewModel,
    modifier: Modifier,
    onOpenTimer: () -> Unit,
) {
    val style = LocalCardStyle.current
    val context = LocalContext.current
    val state by vm.recipes.collectAsStateWithLifecycle()
    var showModal by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.loadDailyRecipe(force = false) }

    val recipe = state.featured
    val imageUrl = recipe?.imageUrl

    Box(
        modifier
            .panelCard(style.background)
            .clickable { showModal = true },
    ) {
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = recipe.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.25f),
                        0.55f to Color.Black.copy(alpha = 0.45f),
                        1.0f to Color.Black.copy(alpha = 0.85f),
                    ),
                ),
            )
        }
        val fg = if (!imageUrl.isNullOrBlank()) Color(0xFFF4F6F7) else style.ink
        val fgMuted = fg.copy(alpha = 0.78f)
        val chipBg = if (!imageUrl.isNullOrBlank()) Color.Black.copy(alpha = 0.42f) else style.ink.copy(alpha = 0.12f)

        Column(
            Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(chipBg)
                        .border(0.75.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.RestaurantMenu, null, Modifier.size(14.dp), tint = style.accent)
                    Text(
                        text = "Receitas",
                        color = fg,
                        fontFamily = UrbanistFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(chipBg)
                        .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .clickable { vm.loadDailyRecipe(force = true) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        "Sortear receita",
                        Modifier.size(15.dp),
                        tint = if (state.loading) fgMuted else fg,
                    )
                }
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(chipBg)
                        .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .clickable { openTudoGostoso(context, recipe?.title.orEmpty(), vm) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, "Abrir TudoGostoso", Modifier.size(14.dp), tint = fg)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = when {
                        recipe != null -> recipe.title
                        state.loading -> "Carregando receita…"
                        else -> "Buscar receitas"
                    },
                    color = fg,
                    fontFamily = UrbanistFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        recipe != null -> listOfNotNull(
                            recipe.category.takeIf { it.isNotBlank() },
                            "${recipe.ingredients.size} ingredientes",
                        ).joinToString(" · ")
                        else -> "Toque para explorar ou buscar no TudoGostoso"
                    },
                    color = fgMuted,
                    fontFamily = UrbanistFamily,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    if (showModal) {
        RecipesModalDialog(
            vm = vm,
            onOpenTimer = {
                showModal = false
                onOpenTimer()
            },
            onDismiss = { showModal = false },
        )
    }
}

@Composable
private fun RecipesModalDialog(
    vm: LumiHomeViewModel,
    onOpenTimer: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val state by vm.recipes.collectAsStateWithLifecycle()
    val recipe = state.featured
    var query by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        DialogStyle {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp)
                    .lumiGlassModalSurface()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Cabeçalho
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.RestaurantMenu, null, Modifier.size(22.dp), tint = Color(0xFFFFAB19))
                    Text(
                        text = "Receitas & TudoGostoso",
                        color = Color(0xFFF4F6F7),
                        fontFamily = UrbanistFamily,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    LumiChip(if (state.loading) "Sorteando…" else "Sortear", icon = Icons.Rounded.Casino) {
                        vm.loadDailyRecipe(force = true)
                    }
                    LumiChip("Timer", icon = Icons.Rounded.Timer, onClick = onOpenTimer)
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Close, "Fechar", Modifier.size(18.dp), tint = Color(0xFFF4F6F7))
                    }
                }

                // Busca + TudoGostoso
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Buscar receita ou ingrediente…") },
                        singleLine = true,
                        colors = lumiFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                    LumiChip(if (state.searching) "Buscando…" else "Buscar aqui", icon = Icons.Rounded.Search) {
                        vm.searchRecipes(query)
                    }
                    LumiChip("TudoGostoso", selected = true, icon = Icons.AutoMirrored.Rounded.OpenInNew) {
                        openTudoGostoso(context, query.ifBlank { recipe?.title.orEmpty() }, vm)
                    }
                }

                // Categorias rápidas que abrem direto no TudoGostoso
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "TudoGostoso:",
                        color = Color.White.copy(alpha = 0.65f),
                        fontFamily = UrbanistFamily,
                        fontSize = 11.sp,
                    )
                    tudoGostosoCategories.forEach { cat ->
                        LumiChip(cat) { openTudoGostoso(context, cat, vm) }
                    }
                }

                if (state.results.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        state.results.take(10).forEach { item ->
                            LumiChip(item.title, selected = item.id == recipe?.id) {
                                vm.selectRecipe(item)
                            }
                        }
                    }
                }

                state.error?.let { err ->
                    Text(err, color = Color(0xFFFFB49E), fontFamily = UrbanistFamily, fontSize = 12.sp)
                }

                // Corpo da receita selecionada
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (recipe == null) {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (state.loading) "Carregando receita…" else "Toque em Sortear ou busque acima.",
                                color = Color.White.copy(alpha = 0.72f),
                                fontFamily = UrbanistFamily,
                                fontSize = 14.sp,
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            recipe.imageUrl?.let { url ->
                                AsyncImage(
                                    model = url,
                                    contentDescription = recipe.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(150.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(16.dp)),
                                )
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = recipe.title,
                                    color = Color(0xFFF4F6F7),
                                    fontFamily = UrbanistFamily,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                val meta = listOfNotNull(
                                    recipe.category.takeIf { it.isNotBlank() },
                                    recipe.area.takeIf { it.isNotBlank() },
                                ).joinToString(" · ")
                                if (meta.isNotEmpty()) {
                                    Text(meta, color = Color.White.copy(alpha = 0.75f), fontFamily = UrbanistFamily, fontSize = 13.sp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LumiChip("Adicionar todos à lista", icon = Icons.Rounded.AddShoppingCart) {
                                        recipe.ingredients.forEach { ing ->
                                            val label = listOf(ing.measure, ing.name).filter { it.isNotBlank() }.joinToString(" ")
                                            vm.createReminder(label, LocalDate.now(), null)
                                        }
                                        vm.notify("${recipe.ingredients.size} ingredientes adicionados à lista")
                                    }
                                    LumiChip("Ver no TudoGostoso", icon = Icons.AutoMirrored.Rounded.OpenInNew) {
                                        openTudoGostoso(context, recipe.title, vm)
                                    }
                                }
                            }
                        }

                        // Ingredientes
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                "Ingredientes (${recipe.ingredients.size})",
                                color = Color(0xFFF4F6F7),
                                fontFamily = UrbanistFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            recipe.ingredients.forEach { ing ->
                                val full = listOf(ing.measure, ing.name).filter { it.isNotBlank() }.joinToString(" ")
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "• $full",
                                        color = Color.White.copy(alpha = 0.88f),
                                        fontFamily = UrbanistFamily,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.12f))
                                            .clickable { vm.createReminder(full, LocalDate.now(), null) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Add, "Adicionar à lista", Modifier.size(15.dp), tint = Color(0xFFF4F6F7))
                                    }
                                }
                            }
                        }

                        // Modo de preparo
                        if (recipe.steps.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    "Modo de preparo",
                                    color = Color(0xFFF4F6F7),
                                    fontFamily = UrbanistFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                recipe.steps.forEachIndexed { idx, step ->
                                    Text(
                                        text = "${idx + 1}. $step",
                                        color = Color.White.copy(alpha = 0.88f),
                                        fontFamily = UrbanistFamily,
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Widget atalho para a tela de Timer (abre mesmo se a aba Timer for excluída).
 */
@Composable
internal fun TimerShortcutWidget(
    vm: LumiHomeViewModel,
    modifier: Modifier,
    onOpenTimer: () -> Unit,
) {
    val style = LocalCardStyle.current
    val state by vm.pomodoro.state.collectAsStateWithLifecycle()
    val hasActive = state.isRunning || state.justFinished || state.remainingSeconds in 1 until state.durationSeconds
    val progress = if (state.durationSeconds > 0 && hasActive) {
        (state.remainingSeconds.toFloat() / state.durationSeconds.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val accent = if (state.justFinished) Color(0xFFFF9400) else style.accent

    BoxWithConstraints(
        modifier
            .panelCard(if (state.justFinished) Color(0xFFFF9400).copy(alpha = 0.28f) else style.background)
            .clickable(onClick = onOpenTimer)
            .padding(10.dp),
    ) {
        val wide = maxWidth >= 190.dp
        val tall = maxHeight >= 86.dp
        if (wide) {
            Row(
                Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Timer, null, Modifier.size(22.dp), tint = accent)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (state.justFinished) "Tempo esgotado!" else "Timer",
                        color = style.ink,
                        fontFamily = UrbanistFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            state.isRunning -> "Rodando · toque para abrir"
                            state.justFinished -> "Toque para silenciar"
                            hasActive -> "Pausado · toque para abrir"
                            else -> "Toque para abrir o timer"
                        },
                        color = style.ink.copy(alpha = 0.72f),
                        fontFamily = UrbanistFamily,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = if (hasActive) state.formatRemaining() else "00:00",
                    color = if (hasActive) accent else style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        } else {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Rounded.Timer, null, Modifier.size(24.dp), tint = accent)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (hasActive) state.formatRemaining() else "Timer",
                    color = if (hasActive) accent else style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = if (hasActive) 15.sp else 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                if (tall) {
                    Text(
                        text = when {
                            state.isRunning -> "Rodando"
                            state.justFinished -> "Concluído"
                            hasActive -> "Pausado"
                            else -> "Abrir"
                        },
                        color = style.ink.copy(alpha = 0.72f),
                        fontFamily = UrbanistFamily,
                        fontSize = 10.sp,
                        maxLines = 1,
                    )
                }
            }
        }
        if (hasActive) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(style.ink.copy(alpha = 0.14f)),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress)
                        .clip(RoundedCornerShape(50))
                        .background(accent),
                )
            }
        }
    }
}

/**
 * Widget interativo de Foco / Pomodoro conectado ao PomodoroController compartilhado.
 */
@Composable
internal fun PomodoroFocusWidget(
    vm: LumiHomeViewModel,
    modifier: Modifier,
    onOpenTimer: () -> Unit,
) {
    val style = LocalCardStyle.current
    val state by vm.pomodoro.state.collectAsStateWithLifecycle()
    val progress = if (state.durationSeconds > 0) {
        (1f - state.remainingSeconds.toFloat() / state.durationSeconds.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val accent = if (state.justFinished) Color(0xFFFF9400) else style.accent

    BoxWithConstraints(
        modifier
            .panelCard(style.background)
            .padding(10.dp),
    ) {
        val compact = maxHeight < 110.dp
        val wide = maxWidth >= 190.dp
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.HourglassTop, null, Modifier.size(16.dp), tint = accent)
                Text(
                    text = if (state.preset == PomodoroPreset.BREAK_5) "Pausa" else "Foco",
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                if (state.completedCount > 0) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(accent.copy(alpha = 0.2f))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = "${state.completedCount}×",
                            color = accent,
                            fontFamily = UrbanistFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (state.justFinished) "Fim!" else state.formatRemaining(),
                    color = if (state.justFinished) accent else style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = if (wide) 24.sp else 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onOpenTimer),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(style.ink.copy(alpha = 0.12f))
                            .border(0.75.dp, style.ink.copy(alpha = 0.22f), CircleShape)
                            .clickable { vm.pomodoro.reset() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Refresh, "Reiniciar", Modifier.size(15.dp), tint = style.ink)
                    }
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.25f))
                            .border(1.dp, accent.copy(alpha = 0.65f), CircleShape)
                            .clickable {
                                if (state.justFinished) vm.pomodoro.dismissFinished()
                                else vm.pomodoro.toggleStartPause()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (state.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            if (state.isRunning) "Pausar" else "Iniciar",
                            Modifier.size(17.dp),
                            tint = style.ink,
                        )
                    }
                }
            }

            if (!compact || wide) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (wide) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            PomodoroPreset.entries.forEach { preset ->
                                val selected = state.preset == preset
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) accent.copy(alpha = 0.26f) else style.ink.copy(alpha = 0.08f))
                                        .border(
                                            0.75.dp,
                                            if (selected) accent.copy(alpha = 0.7f) else style.ink.copy(alpha = 0.18f),
                                            RoundedCornerShape(50),
                                        )
                                        .clickable { vm.pomodoro.selectPreset(preset) }
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        preset.label,
                                        color = style.ink,
                                        fontFamily = UrbanistFamily,
                                        fontSize = 10.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(style.ink.copy(alpha = 0.14f)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progress)
                                .clip(RoundedCornerShape(50))
                                .background(accent),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Widget Relógio Mundial com fusos selecionados atualizados a cada minuto.
 */
@Composable
internal fun WorldClockWidget(modifier: Modifier) {
    val style = LocalCardStyle.current
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            tick = System.currentTimeMillis()
            delay(60_000L - System.currentTimeMillis() % 60_000L)
        }
    }
    val formatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val zones = remember {
        listOf(
            "Brasília" to "America/Sao_Paulo",
            "Lisboa" to "Europe/Lisbon",
            "Nova York" to "America/New_York",
            "Tóquio" to "Asia/Tokyo",
        )
    }

    BoxWithConstraints(modifier.panelCard(style.background).padding(10.dp)) {
        val showCount = when {
            maxWidth >= 300.dp || maxHeight >= 160.dp -> 4
            maxWidth >= 180.dp -> 3
            else -> 2
        }
        val horizontalZones = maxWidth >= 220.dp && maxHeight < 130.dp
        val visibleZones = zones.take(showCount)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(Icons.Rounded.Public, null, Modifier.size(16.dp), tint = style.accent)
                Text(
                    "Relógio Mundial",
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (horizontalZones) {
                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    visibleZones.forEach { (city, zoneId) ->
                        val timeText = remember(tick, zoneId) {
                            runCatching { ZonedDateTime.now(ZoneId.of(zoneId)).format(formatter) }.getOrDefault("--:--")
                        }
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(style.ink.copy(alpha = 0.08f))
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                city,
                                color = style.ink.copy(alpha = 0.72f),
                                fontFamily = UrbanistFamily,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                timeText,
                                color = style.ink,
                                fontFamily = UrbanistFamily,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                ) {
                    visibleZones.forEach { (city, zoneId) ->
                        val timeText = remember(tick, zoneId) {
                            runCatching { ZonedDateTime.now(ZoneId.of(zoneId)).format(formatter) }.getOrDefault("--:--")
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(style.ink.copy(alpha = 0.08f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                city,
                                color = style.ink.copy(alpha = 0.80f),
                                fontFamily = UrbanistFamily,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                timeText,
                                color = style.ink,
                                fontFamily = UrbanistFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Widget Resumo da Casa: luzes ligadas, ar-condicionado, fechaduras e ação rápida "Apagar luzes".
 */
@Composable
internal fun HomeSummaryWidget(
    entities: List<HomeEntity>,
    vm: LumiHomeViewModel,
    modifier: Modifier,
    onOpenCasa: () -> Unit,
) {
    val style = LocalCardStyle.current
    val lightsOn = remember(entities) { entities.filter { it.domain == "light" && it.on } }
    val climateOn = remember(entities) { entities.count { it.domain == "climate" && it.climateOn } }
    val switchesOn = remember(entities) { entities.count { it.domain == "switch" && it.on } }
    val unlockedLocks = remember(entities) { entities.count { it.domain == "lock" && it.state == "unlocked" } }

    BoxWithConstraints(
        modifier
            .panelCard(style.background)
            .clickable(onClick = onOpenCasa)
            .padding(10.dp),
    ) {
        val wide = maxWidth >= 190.dp
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Home, null, Modifier.size(16.dp), tint = style.accent)
                Text(
                    "Resumo da Casa",
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (lightsOn.isNotEmpty() && wide) {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(style.accent.copy(alpha = 0.22f))
                            .border(0.75.dp, style.accent.copy(alpha = 0.55f), RoundedCornerShape(50))
                            .clickable {
                                lightsOn.forEach { vm.command("light", "turn_off", it.id) }
                                vm.notify("Apagando ${lightsOn.size} luz(es)…")
                            }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.PowerSettingsNew, null, Modifier.size(12.dp), tint = style.ink)
                        Text(
                            "Apagar",
                            color = style.ink,
                            fontFamily = UrbanistFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SummaryStatBadge(
                    icon = Icons.Rounded.Lightbulb,
                    value = "${lightsOn.size}",
                    label = if (wide) "Luzes" else null,
                    active = lightsOn.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                )
                SummaryStatBadge(
                    icon = Icons.Rounded.Thermostat,
                    value = "$climateOn",
                    label = if (wide) "Clima" else null,
                    active = climateOn > 0,
                    modifier = Modifier.weight(1f),
                )
                if (wide) {
                    SummaryStatBadge(
                        icon = Icons.Rounded.Power,
                        value = "$switchesOn",
                        label = "Tomadas",
                        active = switchesOn > 0,
                        modifier = Modifier.weight(1f),
                    )
                }
                SummaryStatBadge(
                    icon = if (unlockedLocks > 0) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                    value = if (unlockedLocks > 0) "$unlockedLocks" else "OK",
                    label = if (wide) "Portas" else null,
                    active = unlockedLocks > 0,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SummaryStatBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String?,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val style = LocalCardStyle.current
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) style.accent.copy(alpha = 0.22f) else style.ink.copy(alpha = 0.08f))
            .border(
                0.75.dp,
                if (active) style.accent.copy(alpha = 0.50f) else style.ink.copy(alpha = 0.14f),
                RoundedCornerShape(10.dp),
            )
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(icon, null, Modifier.size(15.dp), tint = if (active) style.accent else style.ink.copy(alpha = 0.72f))
        Text(
            value,
            color = style.ink,
            fontFamily = UrbanistFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        if (label != null) {
            Text(
                label,
                color = style.ink.copy(alpha = 0.72f),
                fontFamily = UrbanistFamily,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Widget Hidratação / Água com meta diária de 2000 ml (8 copos de 250 ml), salvo por data.
 */
@Composable
internal fun WaterTrackerWidget(modifier: Modifier) {
    val style = LocalCardStyle.current
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("lumi_water_tracker", Context.MODE_PRIVATE) }
    val todayKey = remember { "cups_${LocalDate.now()}" }
    val goalCups = 8
    var cups by remember(todayKey) { mutableIntStateOf(prefs.getInt(todayKey, 0).coerceIn(0, 20)) }
    val waterColor = Color(0xFF38BDF8)
    val goalReached = cups >= goalCups
    val progress = (cups.toFloat() / goalCups.toFloat()).coerceIn(0f, 1f)

    fun updateCups(next: Int) {
        val clamped = next.coerceIn(0, 20)
        cups = clamped
        prefs.edit().putInt(todayKey, clamped).apply()
    }

    BoxWithConstraints(modifier.panelCard(style.background).padding(10.dp)) {
        val wide = maxWidth >= 190.dp
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(Icons.Rounded.WaterDrop, null, Modifier.size(16.dp), tint = if (goalReached) extraQuoteGreen else waterColor)
                Text(
                    "Água",
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                Text(
                    "${cups * 250} ml",
                    color = if (goalReached) extraQuoteGreen else waterColor,
                    fontFamily = UrbanistFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(style.ink.copy(alpha = 0.12f))
                        .clickable { updateCups(cups - 1) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Remove, "Remover copo", Modifier.size(15.dp), tint = style.ink)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "$cups/$goalCups",
                        color = style.ink,
                        fontFamily = UrbanistFamily,
                        fontSize = if (wide) 18.sp else 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (wide) {
                        Text(
                            if (goalReached) "Meta batida!" else "copos de 250 ml",
                            color = style.ink.copy(alpha = 0.72f),
                            fontFamily = UrbanistFamily,
                            fontSize = 10.sp,
                        )
                    }
                }
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(waterColor.copy(alpha = 0.28f))
                        .border(1.dp, waterColor.copy(alpha = 0.65f), CircleShape)
                        .clickable { updateCups(cups + 1) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Add, "Adicionar copo", Modifier.size(16.dp), tint = style.ink)
                }
            }

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(style.ink.copy(alpha = 0.14f)),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress)
                        .clip(RoundedCornerShape(50))
                        .background(if (goalReached) extraQuoteGreen else waterColor),
                )
            }
        }
    }
}

private val curatedDailyQuotes = listOf(
    "A consistência transforma pequenos passos em grandes resultados." to "Provérbio",
    "Feito é melhor que perfeito quando se busca evoluir todos os dias." to "Prática",
    "Foque no que está sob o seu controle e deixe o resto fluir." to "Epicteto",
    "A simplicidade é o último grau da sofisticação." to "Leonardo da Vinci",
    "Respire fundo: cada recomeço carrega uma nova oportunidade." to "Reflexão",
    "Disciplina é escolher o que você mais quer ao invés do que quer agora." to "Abraham Lincoln",
    "Grandes ideias nascem quando a mente está calma e presente." to "Sabedoria",
    "Aprender algo novo todos os dias mantém a mente jovem." to "Educação",
    "Menos ruído, mais intenção no que realmente importa." to "Minimalismo",
    "A gratidão transforma o suficiente em abundância." to "Reflexão",
)

/**
 * Widget Frase do Dia com citações curadas e troca rápida por toque.
 */
@Composable
internal fun DailyQuoteWidget(modifier: Modifier) {
    val style = LocalCardStyle.current
    val initialIndex = remember { LocalDate.now().dayOfYear % curatedDailyQuotes.size }
    var index by remember { mutableIntStateOf(initialIndex) }
    val (quote, author) = curatedDailyQuotes[index % curatedDailyQuotes.size]

    Box(
        modifier
            .panelCard(style.background)
            .clickable { index = (index + 1) % curatedDailyQuotes.size }
            .padding(12.dp),
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.FormatQuote, null, Modifier.size(16.dp), tint = style.accent)
                    Text(
                        "Frase do dia",
                        color = style.ink.copy(alpha = 0.78f),
                        fontFamily = UrbanistFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Icon(Icons.Rounded.Refresh, "Próxima frase", Modifier.size(14.dp), tint = style.ink.copy(alpha = 0.6f))
            }
            Text(
                text = "“$quote”",
                color = style.ink,
                fontFamily = UrbanistFamily,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "— $author",
                color = style.accent,
                fontFamily = UrbanistFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
