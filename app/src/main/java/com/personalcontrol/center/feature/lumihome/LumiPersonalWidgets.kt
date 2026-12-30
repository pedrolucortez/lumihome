package com.personalcontrol.center.feature.lumihome

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.personalcontrol.center.core.design.UrbanistFamily
import com.personalcontrol.center.domain.model.DashboardSnapshot
import com.personalcontrol.center.domain.model.withoutPasswordList
import com.personalcontrol.center.integrations.weather.OpenMeteoWeatherClient
import com.personalcontrol.center.integrations.weather.WeatherConditionKind
import kotlinx.coroutines.delay
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

private const val PERSONAL_PREFS = "lumi_extra_widgets"
private val ptBrLocale = Locale.forLanguageTag("pt-BR")

private fun wmoIcon(code: Int, isDay: Boolean = true): ImageVector {
    val kind = OpenMeteoWeatherClient.mapWmoCode(code, isDay).second
    return when (kind) {
        WeatherConditionKind.CLEAR_DAY -> Icons.Rounded.WbSunny
        WeatherConditionKind.CLEAR_NIGHT -> Icons.Rounded.NightsStay
        WeatherConditionKind.RAIN, WeatherConditionKind.STORM -> Icons.Rounded.WaterDrop
        WeatherConditionKind.SNOW -> Icons.Rounded.AcUnit
        WeatherConditionKind.CLOUDY, WeatherConditionKind.FOG -> Icons.Rounded.Cloud
        else -> Icons.Rounded.WbCloudy
    }
}

/**
 * 5. Moldura de Fotos Local (seleção de múltiplas fotos baixadas no dispositivo).
 */
@Composable
internal fun PhotoFrameWidget(
    vm: LumiHomeViewModel,
    modifier: Modifier,
) {
    val style = LocalCardStyle.current
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(PERSONAL_PREFS, Context.MODE_PRIVATE) }
    val photos by vm.localFramePhotos.collectAsStateWithLifecycle()
    var intervalSec by remember { mutableIntStateOf(prefs.getInt("photo_frame_interval", 12).coerceIn(5, 60)) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(false) }
    var showManager by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            vm.addFramePhotos(uris)
        }
    }

    LaunchedEffect(photos.size) {
        if (photos.isNotEmpty() && currentIndex >= photos.size) {
            currentIndex = 0
        }
    }

    LaunchedEffect(photos.size, paused, intervalSec) {
        if (photos.size > 1 && !paused) {
            while (true) {
                delay(intervalSec * 1_000L)
                currentIndex = (currentIndex + 1) % photos.size
            }
        }
    }

    if (photos.isEmpty()) {
        Box(
            modifier
                .panelCard(style.background)
                .clickable { picker.launch("image/*") }
                .padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(style.accent.copy(alpha = 0.16f))
                        .border(1.dp, style.accent.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(22.dp), tint = style.accent)
                }
                Text(
                    "Moldura de Fotos",
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Escolha fotos salvas no dispositivo",
                    color = style.ink.copy(alpha = 0.72f),
                    fontFamily = UrbanistFamily,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                )
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(style.accent.copy(alpha = 0.24f))
                        .border(1.dp, style.accent.copy(alpha = 0.6f), RoundedCornerShape(50))
                        .clickable { picker.launch("image/*") }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, null, Modifier.size(15.dp), tint = style.ink)
                    Text(
                        "Escolher fotos",
                        color = style.ink,
                        fontFamily = UrbanistFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    } else {
        val currentPath = photos[currentIndex.coerceIn(0, photos.lastIndex)]
        Box(
            modifier
                .panelCard(style.background)
                .clickable { showControls = !showControls },
        ) {
            AnimatedContent(
                targetState = currentPath,
                transitionSpec = { fadeIn(tween(600)) togetherWith fadeOut(tween(600)) },
                label = "photo_frame_fade",
            ) { path ->
                AsyncImage(
                    model = File(path),
                    contentDescription = "Foto da moldura",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (showControls) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent, Color.Black.copy(alpha = 0.68f)),
                            ),
                        ),
                )
                Row(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(50))
                        .clickable { showManager = true }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.Collections, null, Modifier.size(14.dp), tint = Color.White)
                    Text("Gerenciar", color = Color.White, fontFamily = UrbanistFamily, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "${currentIndex + 1}/${photos.size}",
                        color = Color.White,
                        fontFamily = UrbanistFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FrameControlButton(Icons.Rounded.ChevronLeft, "Anterior") {
                            currentIndex = (currentIndex - 1 + photos.size) % photos.size
                        }
                        FrameControlButton(
                            if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            if (paused) "Retomar" else "Pausar",
                        ) { paused = !paused }
                        FrameControlButton(Icons.Rounded.ChevronRight, "Próxima") {
                            currentIndex = (currentIndex + 1) % photos.size
                        }
                    }
                }
            }
        }
    }

    if (showManager) {
        PhotoFrameManagerDialog(
            photos = photos,
            intervalSec = intervalSec,
            onDismiss = { showManager = false },
            onAddPhotos = { picker.launch("image/*") },
            onRemovePhoto = { path -> vm.removeFramePhoto(path) },
            onClearAll = { vm.clearFramePhotos() },
            onChangeInterval = { next ->
                intervalSec = next
                prefs.edit().putInt("photo_frame_interval", next).apply()
            },
        )
    }
}

@Composable
private fun FrameControlButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.55f))
            .border(0.75.dp, Color.White.copy(alpha = 0.3f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, Modifier.size(18.dp), tint = Color.White)
    }
}

@Composable
private fun PhotoFrameManagerDialog(
    photos: List<String>,
    intervalSec: Int,
    onDismiss: () -> Unit,
    onAddPhotos: () -> Unit,
    onRemovePhoto: (String) -> Unit,
    onClearAll: () -> Unit,
    onChangeInterval: (Int) -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        DialogStyle {
            Column(
                Modifier
                    .padding(20.dp)
                    .widthIn(min = 360.dp, max = 680.dp)
                    .fillMaxWidth(0.92f)
                    .heightIn(max = 640.dp)
                    .lumiGlassModalSurface()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(22.dp), tint = Color(0xFF80CBC4))
                    Text(
                        "Gerenciar fotos (${photos.size})",
                        color = Color(0xFFF4F6F7),
                        fontFamily = UrbanistFamily,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    LumiChip("Adicionar", selected = true, icon = Icons.Rounded.AddPhotoAlternate, onClick = onAddPhotos)
                }

                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Intervalo:", color = Color.White.copy(alpha = 0.72f), fontFamily = UrbanistFamily, fontSize = 12.sp)
                    listOf(5, 12, 30).forEach { sec ->
                        LumiChip("${sec}s", selected = intervalSec == sec) { onChangeInterval(sec) }
                    }
                }

                if (photos.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                        Text("Nenhuma foto selecionada ainda.", color = Color.White.copy(alpha = 0.65f), fontFamily = UrbanistFamily)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 110.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    ) {
                        items(photos, key = { it }) { path ->
                            Box(
                                Modifier
                                    .aspectRatio(1.2f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(0.75.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(12.dp)),
                            ) {
                                AsyncImage(
                                    model = File(path),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.72f))
                                        .clickable { onRemovePhoto(path) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Close, "Remover foto", Modifier.size(14.dp), tint = Color.White)
                                }
                            }
                        }
                    }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (photos.isNotEmpty()) {
                        LumiChip("Limpar tudo", icon = Icons.Rounded.DeleteOutline, onClick = onClearAll)
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    LumiChip("Fechar", selected = true, onClick = onDismiss)
                }
            }
        }
    }
}

/**
 * 6. Previsão por Hora / Próximos 5 Dias.
 */
@Composable
internal fun WeatherForecastWidget(
    vm: LumiHomeViewModel,
    modifier: Modifier,
    onOpenWeather: () -> Unit,
) {
    val style = LocalCardStyle.current
    val weather by vm.weather.collectAsStateWithLifecycle()
    var showDaily by remember { mutableStateOf(false) }

    LaunchedEffect(weather == null) {
        if (weather == null) vm.refreshWeather()
    }

    BoxWithConstraints(modifier.panelCard(style.background).padding(10.dp)) {
        val wide = maxWidth >= 220.dp
        val maxItems = if (wide) 6 else 4
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    Modifier.weight(1f).clickable(onClick = onOpenWeather),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.WbSunny, null, Modifier.size(16.dp), tint = style.accent)
                    Text(
                        weather?.city ?: "Previsão",
                        color = style.ink,
                        fontFamily = UrbanistFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MiniModePill("Horas", !showDaily) { showDaily = false }
                    MiniModePill("5 dias", showDaily) { showDaily = true }
                }
            }

            val snap = weather
            if (snap == null) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("Carregando previsão…", color = style.ink.copy(alpha = 0.65f), fontFamily = UrbanistFamily, fontSize = 11.sp)
                }
            } else if (!showDaily) {
                val hours = snap.hourly.take(maxItems)
                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    hours.forEach { h ->
                        val label = h.time.substringAfter('T', h.time).take(2) + "h"
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(10.dp))
                                .background(style.ink.copy(alpha = 0.08f))
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            Text(label, color = style.ink.copy(alpha = 0.72f), fontFamily = UrbanistFamily, fontSize = 10.sp)
                            Icon(wmoIcon(h.code, h.isDay), null, Modifier.size(16.dp), tint = style.accent)
                            Text(h.tempC?.let { "$it°" } ?: "—", color = style.ink, fontFamily = UrbanistFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                val days = snap.daily.take(5)
                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    days.forEach { d ->
                        val dayLabel = runCatching {
                            LocalDate.parse(d.date).dayOfWeek.getDisplayName(TextStyle.SHORT, ptBrLocale).replace(".", "")
                                .replaceFirstChar { it.uppercase() }
                        }.getOrDefault(d.date.takeLast(2))
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(10.dp))
                                .background(style.ink.copy(alpha = 0.08f))
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            Text(dayLabel, color = style.ink.copy(alpha = 0.78f), fontFamily = UrbanistFamily, fontSize = 10.sp, maxLines = 1)
                            Icon(wmoIcon(d.code, true), null, Modifier.size(15.dp), tint = style.accent)
                            d.rainChance?.let {
                                Text("$it%", color = Color(0xFF38BDF8), fontFamily = UrbanistFamily, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Text(
                                "${d.maxC ?: "—"}°/${d.minC ?: "—"}°",
                                color = style.ink,
                                fontFamily = UrbanistFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniModePill(label: String, selected: Boolean, onClick: () -> Unit) {
    val style = LocalCardStyle.current
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) style.accent.copy(alpha = 0.28f) else style.ink.copy(alpha = 0.08f))
            .border(0.75.dp, if (selected) style.accent else style.ink.copy(alpha = 0.16f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            label,
            color = style.ink,
            fontFamily = UrbanistFamily,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

/**
 * 7. Rastreador de Hábitos do Dia (integrado a rotinas Pedro / Paulo + streak).
 */
@Composable
internal fun HabitTrackerWidget(
    vm: LumiHomeViewModel,
    modifier: Modifier,
    onOpenRoutines: () -> Unit,
) {
    val style = LocalCardStyle.current
    val context = LocalContext.current
    val streakPrefs = remember(context) { context.getSharedPreferences("lumi_habit_streak", Context.MODE_PRIVATE) }
    val profile by vm.profile.collectAsStateWithLifecycle()
    val routinesMap by vm.routines.collectAsStateWithLifecycle()
    val doneSet by vm.routineDone.collectAsStateWithLifecycle()

    val routines = routinesMap[profile].orEmpty()
    val completedCount = routines.count { "$profile:${it.id}" in doneSet }
    val totalCount = routines.size
    val progress = if (totalCount > 0) completedCount.toFloat() / totalCount.toFloat() else 0f

    val streakKey = "streak_$profile"
    val lastCompleteKey = "last_complete_$profile"
    var streak by remember(profile) { mutableIntStateOf(streakPrefs.getInt(streakKey, 0)) }
    val todayStr = remember { LocalDate.now().toString() }

    LaunchedEffect(profile, completedCount, totalCount) {
        if (totalCount > 0 && completedCount == totalCount) {
            val last = streakPrefs.getString(lastCompleteKey, null)
            if (last != todayStr) {
                val yesterday = LocalDate.now().minusDays(1).toString()
                val next = if (last == yesterday) streakPrefs.getInt(streakKey, 0) + 1 else 1
                streak = next
                streakPrefs.edit().putInt(streakKey, next).putString(lastCompleteKey, todayStr).apply()
            }
        }
    }

    Box(modifier.panelCard(style.background).padding(10.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.Rounded.TaskAlt,
                    null,
                    Modifier.size(16.dp).clickable(onClick = onOpenRoutines),
                    tint = style.accent,
                )
                Text(
                    "Hábitos",
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).clickable(onClick = onOpenRoutines),
                )
                if (streak > 0) {
                    Text(
                        "$streak d",
                        color = style.accent,
                        fontFamily = UrbanistFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                MiniModePill(profile, true) {
                    vm.selectProfile(if (profile == "Pedro") "Paulo" else "Pedro")
                }
                Text(
                    "$completedCount/$totalCount",
                    color = style.ink.copy(alpha = 0.8f),
                    fontFamily = UrbanistFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(style.ink.copy(alpha = 0.14f)),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress)
                        .clip(RoundedCornerShape(50))
                        .background(if (totalCount > 0 && completedCount == totalCount) Color(0xFF4ADE80) else style.accent),
                )
            }

            Row(
                Modifier.fillMaxWidth().weight(1f).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                routines.forEach { routine ->
                    val isDone = "$profile:${routine.id}" in doneSet
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isDone) Color(0xFF4ADE80).copy(alpha = 0.22f) else style.ink.copy(alpha = 0.08f))
                            .border(
                                0.75.dp,
                                if (isDone) Color(0xFF4ADE80).copy(alpha = 0.6f) else style.ink.copy(alpha = 0.16f),
                                RoundedCornerShape(10.dp),
                            )
                            .clickable { vm.toggleRoutine(profile, routine.id) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            null,
                            Modifier.size(14.dp),
                            tint = if (isDone) Color(0xFF4ADE80) else style.ink.copy(alpha = 0.6f),
                        )
                        Text(
                            routine.name,
                            color = style.ink,
                            fontFamily = UrbanistFamily,
                            fontSize = 11.sp,
                            fontWeight = if (isDone) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 8. Contagem Regressiva ("Faltam X dias para...").
 */
@Composable
internal fun CountdownWidget(modifier: Modifier) {
    val style = LocalCardStyle.current
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(PERSONAL_PREFS, Context.MODE_PRIVATE) }
    var title by remember { mutableStateOf(prefs.getString("countdown_title", "Férias") ?: "Férias") }
    var targetIso by remember {
        mutableStateOf(
            prefs.getString("countdown_date", null) ?: LocalDate.now().plusDays(30).toString(),
        )
    }
    var showEdit by remember { mutableStateOf(false) }

    val targetDate = remember(targetIso) { runCatching { LocalDate.parse(targetIso) }.getOrDefault(LocalDate.now().plusDays(30)) }
    val days = remember(targetDate) { ChronoUnit.DAYS.between(LocalDate.now(), targetDate) }
    val formattedDate = remember(targetDate) { targetDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) }

    Box(
        modifier
            .panelCard(style.background)
            .clickable { showEdit = true }
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(Icons.Rounded.EventAvailable, null, Modifier.size(18.dp), tint = style.accent)
            Text(
                when {
                    days > 0 -> "$days d"
                    days == 0L -> "Hoje!"
                    else -> "${-days}d atrás"
                },
                color = if (days == 0L) style.accent else style.ink,
                fontFamily = UrbanistFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                title,
                color = style.ink,
                fontFamily = UrbanistFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                formattedDate,
                color = style.ink.copy(alpha = 0.65f),
                fontFamily = UrbanistFamily,
                fontSize = 9.sp,
            )
        }
    }

    if (showEdit) {
        var draftTitle by remember { mutableStateOf(title) }
        var draftDate by remember { mutableStateOf(targetDate) }
        LumiAlertDialog(
            onDismissRequest = { showEdit = false },
            title = { Text("Editar contagem regressiva") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it },
                        label = { Text("Evento") },
                        singleLine = true,
                        colors = lumiFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "Data: ${draftDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}",
                        color = Color.White,
                        fontFamily = UrbanistFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LumiChip("-1d") { draftDate = draftDate.minusDays(1) }
                        LumiChip("+1d") { draftDate = draftDate.plusDays(1) }
                        LumiChip("-1m") { draftDate = draftDate.minusMonths(1) }
                        LumiChip("+1m") { draftDate = draftDate.plusMonths(1) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LumiChip("+7 dias") { draftDate = LocalDate.now().plusDays(7) }
                        LumiChip("+30 dias") { draftDate = LocalDate.now().plusDays(30) }
                        LumiChip("+90 dias") { draftDate = LocalDate.now().plusDays(90) }
                    }
                }
            },
            dismissButton = { LumiChip("Cancelar") { showEdit = false } },
            confirmButton = {
                LumiChip("Salvar", selected = true) {
                    val clean = draftTitle.trim().ifEmpty { "Evento" }
                    title = clean
                    targetIso = draftDate.toString()
                    prefs.edit().putString("countdown_title", clean).putString("countdown_date", targetIso).apply()
                    showEdit = false
                }
            },
        )
    }
}

/**
 * 9. Calendário Mensal Compacto com marcadores de eventos e lembretes.
 */
@Composable
internal fun MiniCalendarWidget(
    snapshot: DashboardSnapshot,
    modifier: Modifier,
    onOpenAgenda: () -> Unit,
) {
    val style = LocalCardStyle.current
    val today = remember { LocalDate.now() }
    var month by remember { mutableStateOf(YearMonth.from(today)) }

    val markedDays = remember(snapshot.calendarEvents, snapshot.reminders, month) {
        val zone = ZoneId.systemDefault()
        val set = mutableSetOf<LocalDate>()
        snapshot.calendarEvents.forEach { ev ->
            val d = Instant.ofEpochMilli(ev.startTimeMs).atZone(zone).toLocalDate()
            if (YearMonth.from(d) == month) set += d
        }
        snapshot.reminders.withoutPasswordList().filter { !it.isCompleted }.forEach { rem ->
            rem.dueDateMs?.let { ms ->
                val d = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
                if (YearMonth.from(d) == month) set += d
            }
        }
        set
    }

    val monthTitle = remember(month) {
        val m = month.month.getDisplayName(TextStyle.FULL, ptBrLocale).replaceFirstChar { it.uppercase() }
        "$m ${month.year}"
    }
    val firstDayOffset = remember(month) { month.atDay(1).dayOfWeek.value % 7 } // 0 = Dom
    val daysInMonth = month.lengthOfMonth()
    val totalCells = ((firstDayOffset + daysInMonth + 6) / 7) * 7

    Column(
        modifier
            .panelCard(style.background)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(
                Icons.Rounded.ChevronLeft,
                "Mês anterior",
                Modifier.size(20.dp).clickable { month = month.minusMonths(1) },
                tint = style.ink,
            )
            Text(
                monthTitle,
                color = style.ink,
                fontFamily = UrbanistFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(onClick = onOpenAgenda),
            )
            Icon(
                Icons.Rounded.ChevronRight,
                "Próximo mês",
                Modifier.size(20.dp).clickable { month = month.plusMonths(1) },
                tint = style.ink,
            )
        }

        Row(Modifier.fillMaxWidth()) {
            listOf("D", "S", "T", "Q", "Q", "S", "S").forEach { wd ->
                Text(
                    wd,
                    color = style.ink.copy(alpha = 0.55f),
                    fontFamily = UrbanistFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Column(
            Modifier.fillMaxWidth().weight(1f).clickable(onClick = onOpenAgenda),
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            for (rowStart in 0 until totalCells step 7) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    for (c in 0..6) {
                        val dayNum = rowStart + c - firstDayOffset + 1
                        if (dayNum in 1..daysInMonth) {
                            val date = month.atDay(dayNum)
                            val isToday = date == today
                            val hasEvent = date in markedDays
                            Box(
                                Modifier.weight(1f).padding(vertical = 1.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(if (isToday) style.accent else Color.Transparent),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        "$dayNum",
                                        color = if (isToday) Color(0xFF101918) else style.ink,
                                        fontFamily = UrbanistFamily,
                                        fontSize = 10.sp,
                                        fontWeight = if (isToday || hasEvent) FontWeight.Bold else FontWeight.Normal,
                                    )
                                    if (hasEvent && !isToday) {
                                        Box(Modifier.size(3.dp).clip(CircleShape).background(style.accent))
                                    }
                                }
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
