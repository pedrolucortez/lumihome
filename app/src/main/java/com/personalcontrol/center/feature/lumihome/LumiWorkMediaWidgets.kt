package com.personalcontrol.center.feature.lumihome

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.core.common.AmbientSound
import com.personalcontrol.center.core.common.SimpleQrEncoder
import com.personalcontrol.center.core.design.UrbanistFamily
import com.personalcontrol.center.domain.model.DashboardSnapshot
import com.personalcontrol.center.integrations.news.NewsHeadline
import com.personalcontrol.center.integrations.news.RssNewsClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val workdayTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private const val WORK_MEDIA_PREFS = "lumi_extra_widgets"
private const val WORKDAY_PREFS = "lumi_workday_clock"
private const val WIFI_QR_PREFS = "lumi_wifi_qr"

/**
 * 10. Registro Rápido de Ponto / Expediente diário.
 */
@Composable
internal fun WorkdayClockWidget(modifier: Modifier) {
    val style = LocalCardStyle.current
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(WORKDAY_PREFS, Context.MODE_PRIVATE) }
    val todayKey = remember { "day_${LocalDate.now()}" }

    var entryMs by remember(todayKey) { mutableLongStateOf(prefs.getLong("${todayKey}_entry", 0L)) }
    var pauseStartMs by remember(todayKey) { mutableLongStateOf(prefs.getLong("${todayKey}_pause_start", 0L)) }
    var pausedTotalMs by remember(todayKey) { mutableLongStateOf(prefs.getLong("${todayKey}_paused_total", 0L)) }
    var exitMs by remember(todayKey) { mutableLongStateOf(prefs.getLong("${todayKey}_exit", 0L)) }
    var goalMinutes by remember { mutableIntStateOf(prefs.getInt("goal_minutes", 480)) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    fun persist() {
        prefs.edit()
            .putLong("${todayKey}_entry", entryMs)
            .putLong("${todayKey}_pause_start", pauseStartMs)
            .putLong("${todayKey}_paused_total", pausedTotalMs)
            .putLong("${todayKey}_exit", exitMs)
            .putInt("goal_minutes", goalMinutes)
            .apply()
    }

    LaunchedEffect(entryMs, pauseStartMs, exitMs) {
        if (entryMs > 0L && exitMs == 0L && pauseStartMs == 0L) {
            while (true) {
                nowMs = System.currentTimeMillis()
                delay(1_000L)
            }
        }
    }

    val workedMs = when {
        entryMs == 0L -> 0L
        exitMs > 0L -> (exitMs - entryMs - pausedTotalMs).coerceAtLeast(0L)
        pauseStartMs > 0L -> (pauseStartMs - entryMs - pausedTotalMs).coerceAtLeast(0L)
        else -> (nowMs - entryMs - pausedTotalMs).coerceAtLeast(0L)
    }
    val workedMinutes = (workedMs / 60_000L).toInt()
    val workedText = "%02d:%02d".format(workedMinutes / 60, workedMinutes % 60)
    val goalMs = goalMinutes * 60_000L
    val progress = (workedMs.toFloat() / goalMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val etaText = if (entryMs > 0L && exitMs == 0L) {
        val currentPause = if (pauseStartMs > 0L) (nowMs - pauseStartMs).coerceAtLeast(0L) else 0L
        val eta = Instant.ofEpochMilli(entryMs + goalMs + pausedTotalMs + currentPause)
            .atZone(ZoneId.systemDefault()).format(workdayTimeFormatter)
        "Saída est. $eta"
    } else if (exitMs > 0L) {
        val done = Instant.ofEpochMilli(exitMs).atZone(ZoneId.systemDefault()).format(workdayTimeFormatter)
        "Finalizado às $done"
    } else {
        "Meta ${goalMinutes / 60}h${if (goalMinutes % 60 > 0) "%02d".format(goalMinutes % 60) else ""}"
    }

    Column(
        modifier.panelCard(style.background).padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.WorkHistory, null, Modifier.size(16.dp), tint = style.accent)
            Text(
                "Expediente",
                color = style.ink,
                fontFamily = UrbanistFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(style.ink.copy(alpha = 0.10f))
                    .clickable {
                        goalMinutes = when (goalMinutes) {
                            360 -> 480
                            480 -> 504
                            else -> 360
                        }
                        persist()
                    }
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    when (goalMinutes) {
                        360 -> "6h"
                        504 -> "8h24"
                        else -> "8h"
                    },
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    workedText,
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    etaText,
                    color = style.ink.copy(alpha = 0.72f),
                    fontFamily = UrbanistFamily,
                    fontSize = 10.sp,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                when {
                    entryMs == 0L -> WorkPillButton("Entrar", Color(0xFF4ADE80)) {
                        entryMs = System.currentTimeMillis()
                        nowMs = entryMs
                        persist()
                    }
                    exitMs > 0L -> WorkPillButton("Reiniciar", style.ink) {
                        entryMs = 0L; pauseStartMs = 0L; pausedTotalMs = 0L; exitMs = 0L
                        persist()
                    }
                    pauseStartMs > 0L -> {
                        WorkPillButton("Retomar", Color(0xFF4ADE80)) {
                            pausedTotalMs += (System.currentTimeMillis() - pauseStartMs).coerceAtLeast(0L)
                            pauseStartMs = 0L
                            nowMs = System.currentTimeMillis()
                            persist()
                        }
                        WorkPillButton("Saída", Color(0xFFF87171)) {
                            pausedTotalMs += (System.currentTimeMillis() - pauseStartMs).coerceAtLeast(0L)
                            pauseStartMs = 0L
                            exitMs = System.currentTimeMillis()
                            persist()
                        }
                    }
                    else -> {
                        WorkPillButton("Pausa", Color(0xFFFFAB19)) {
                            pauseStartMs = System.currentTimeMillis()
                            persist()
                        }
                        WorkPillButton("Saída", Color(0xFFF87171)) {
                            exitMs = System.currentTimeMillis()
                            persist()
                        }
                    }
                }
            }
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
                    .background(if (progress >= 1f) Color(0xFF4ADE80) else style.accent),
            )
        }
    }
}

@Composable
private fun WorkPillButton(label: String, tint: Color, onClick: () -> Unit) {
    val style = LocalCardStyle.current
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(tint.copy(alpha = 0.24f))
            .border(0.75.dp, tint.copy(alpha = 0.65f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
    ) {
        Text(label, color = style.ink, fontFamily = UrbanistFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * 11. Lançamento Rápido de Horas Redmine (+30m, +1h e Foco).
 */
@Composable
internal fun RedmineQuickLogWidget(
    snapshot: DashboardSnapshot,
    vm: LumiHomeViewModel,
    modifier: Modifier,
    onOpenRedmine: () -> Unit,
) {
    val style = LocalCardStyle.current
    val issues = remember(snapshot.redmineIssues) {
        snapshot.redmineIssues.sortedWith(
            compareByDescending<com.personalcontrol.center.domain.model.RedmineIssue> { it.isAssignedToMe }
                .thenByDescending { it.priorityWeight },
        )
    }
    var index by remember { mutableIntStateOf(0) }
    val issue = issues.getOrNull(if (issues.isNotEmpty()) index % issues.size else 0)

    Column(
        modifier
            .panelCard(style.background)
            .panelSwipe(
                previous = { if (issues.size > 1) index = (index - 1 + issues.size) % issues.size },
                next = { if (issues.size > 1) index = (index + 1) % issues.size },
                canSwitch = issues.size > 1,
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(Icons.Rounded.Schedule, null, Modifier.size(16.dp), tint = style.accent)
            Text(
                "Lançar horas",
                color = style.ink,
                fontFamily = UrbanistFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).clickable(onClick = onOpenRedmine),
            )
            if (issues.size > 1) {
                Text(
                    "${(index % issues.size) + 1}/${issues.size}",
                    color = style.ink.copy(alpha = 0.65f),
                    fontFamily = UrbanistFamily,
                    fontSize = 10.sp,
                )
                Icon(
                    Icons.Rounded.ChevronLeft,
                    "Issue anterior",
                    Modifier.size(18.dp).clickable { index = (index - 1 + issues.size) % issues.size },
                    tint = style.ink,
                )
                Icon(
                    Icons.Rounded.ChevronRight,
                    "Próxima issue",
                    Modifier.size(18.dp).clickable { index = (index + 1) % issues.size },
                    tint = style.ink,
                )
            }
        }

        if (issue == null) {
            Text(
                "Nenhuma tarefa aberta no Redmine",
                color = style.ink.copy(alpha = 0.65f),
                fontFamily = UrbanistFamily,
                fontSize = 11.sp,
                modifier = Modifier.clickable(onClick = onOpenRedmine),
            )
        } else {
            Text(
                "#${issue.id} · ${issue.subject}",
                color = style.ink,
                fontFamily = UrbanistFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(onClick = onOpenRedmine),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(style.ink.copy(alpha = 0.12f))
                        .clickable { vm.logRedmineQuickTime(issue.id, 0.5) }
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("+30m", color = style.ink, fontFamily = UrbanistFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(style.ink.copy(alpha = 0.12f))
                        .clickable { vm.logRedmineQuickTime(issue.id, 1.0) }
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("+1h", color = style.ink, fontFamily = UrbanistFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Row(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(style.accent.copy(alpha = 0.24f))
                        .border(0.75.dp, style.accent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .clickable {
                            vm.pomodoro.startFocusForIssue(issue.id, issue.subject)
                            vm.notify("Foco iniciado na #${issue.id}")
                        }
                        .padding(vertical = 5.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(13.dp), tint = style.ink)
                    Text("Foco", color = style.ink, fontFamily = UrbanistFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * 12. Acesso Rápido / Prompts Favoritos da Muse.
 */
@Composable
internal fun MuseQuickPromptsWidget(
    vm: LumiHomeViewModel,
    modifier: Modifier,
    onOpenMuse: () -> Unit,
) {
    val style = LocalCardStyle.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { context.getSharedPreferences(WORK_MEDIA_PREFS, Context.MODE_PRIVATE) }
    val defaults = remember {
        listOf(
            "Resumo do meu dia",
            "Como está o clima?",
            "Status da casa",
            "Sugira uma pausa",
        )
    }
    var prompts by remember {
        val raw = prefs.getString("muse_prompts_list", null)
        val parsed = raw?.let {
            runCatching {
                val arr = JSONArray(it)
                (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf(String::isNotBlank) }
            }.getOrNull()
        }
        mutableStateOf(parsed?.take(4)?.takeIf { it.isNotEmpty() } ?: defaults)
    }
    var showEdit by remember { mutableStateOf(false) }

    Column(
        modifier.panelCard(style.background).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp), tint = museAccentColor)
            Text(
                "Prompts Muse",
                color = style.ink,
                fontFamily = UrbanistFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).clickable(onClick = onOpenMuse),
            )
            Icon(
                Icons.Rounded.Edit,
                "Editar prompts",
                Modifier.size(16.dp).clickable { showEdit = true },
                tint = style.ink.copy(alpha = 0.72f),
            )
            Icon(
                Icons.Rounded.Mic,
                "Abrir Muse",
                Modifier.size(16.dp).clickable(onClick = onOpenMuse),
                tint = style.accent,
            )
        }
        Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            prompts.chunked(2).forEach { rowPrompts ->
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    rowPrompts.forEach { prompt ->
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(10.dp))
                                .background(style.ink.copy(alpha = 0.09f))
                                .border(0.75.dp, style.ink.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                                .clickable {
                                    scope.launch { vm.museGadget.sendChat(prompt) }
                                    onOpenMuse()
                                }
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                prompt,
                                color = style.ink,
                                fontFamily = UrbanistFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (rowPrompts.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    if (showEdit) {
        val draft = remember { mutableStateListOf(*Array(4) { i -> prompts.getOrElse(i) { "" } }) }
        LumiAlertDialog(
            onDismissRequest = { showEdit = false },
            title = { Text("Editar prompts da Muse") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(4) { idx ->
                        OutlinedTextField(
                            value = draft[idx],
                            onValueChange = { draft[idx] = it },
                            label = { Text("Prompt ${idx + 1}") },
                            singleLine = true,
                            colors = lumiFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            dismissButton = { LumiChip("Cancelar") { showEdit = false } },
            confirmButton = {
                LumiChip("Salvar", selected = true) {
                    val cleaned = draft.map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { defaults }
                    prompts = cleaned
                    val arr = JSONArray()
                    cleaned.forEach { arr.put(it) }
                    prefs.edit().putString("muse_prompts_list", arr.toString()).apply()
                    showEdit = false
                }
            },
        )
    }
}

private data class SpotifyFavItem(val name: String, val uri: String)

private val defaultSpotifyFavs = listOf(
    SpotifyFavItem("Lo-Fi Foco", "https://open.spotify.com/search/lofi%20beats"),
    SpotifyFavItem("Treino", "https://open.spotify.com/search/workout"),
    SpotifyFavItem("Relaxar", "https://open.spotify.com/search/relaxar"),
    SpotifyFavItem("Favoritas", "spotify:collection:tracks"),
)

/**
 * 13. Playlists / Favoritos do Spotify.
 */
@Composable
internal fun SpotifyFavoritesWidget(
    vm: LumiHomeViewModel,
    modifier: Modifier,
) {
    val style = LocalCardStyle.current
    val context = LocalContext.current
    val prefs = remember(context) { LumiWidgetPrefs.prefs(context, WORK_MEDIA_PREFS) }
    var items by remember {
        val raw = prefs.getString("spotify_favorites_json", null)
        val parsed = raw?.let {
            runCatching {
                val arr = JSONArray(it)
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val n = o.optString("name").trim()
                    val u = o.optString("uri").trim()
                    if (n.isNotEmpty()) SpotifyFavItem(n, u) else null
                }
            }.getOrNull()
        }
        mutableStateOf(parsed?.take(4)?.takeIf { it.isNotEmpty() } ?: defaultSpotifyFavs)
    }
    var showEdit by remember { mutableStateOf(false) }
    val spotifyGreen = Color(0xFF1DB954)

    Column(
        modifier.panelCard(style.background).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.LibraryMusic, null, Modifier.size(16.dp), tint = spotifyGreen)
            Text(
                "Spotify Favoritos",
                color = style.ink,
                fontFamily = UrbanistFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.Rounded.Edit,
                "Editar favoritos",
                Modifier.size(16.dp).clickable { showEdit = true },
                tint = style.ink.copy(alpha = 0.72f),
            )
        }
        Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            items.chunked(2).forEach { rowItems ->
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    rowItems.forEach { fav ->
                        Row(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(10.dp))
                                .background(spotifyGreen.copy(alpha = 0.14f))
                                .border(0.75.dp, spotifyGreen.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .clickable { vm.openSpotifyUri(fav.uri) }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.PlayCircle, null, Modifier.size(16.dp), tint = spotifyGreen)
                            Text(
                                fav.name,
                                color = style.ink,
                                fontFamily = UrbanistFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    if (showEdit) {
        val names = remember { mutableStateListOf(*Array(4) { i -> items.getOrElse(i) { SpotifyFavItem("", "") }.name }) }
        val uris = remember { mutableStateListOf(*Array(4) { i -> items.getOrElse(i) { SpotifyFavItem("", "") }.uri }) }
        LumiAlertDialog(
            onDismissRequest = { showEdit = false },
            title = { Text("Favoritos do Spotify") },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    repeat(4) { idx ->
                        OutlinedTextField(
                            value = names[idx],
                            onValueChange = { names[idx] = it },
                            label = { Text("Nome ${idx + 1}") },
                            singleLine = true,
                            colors = lumiFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = uris[idx],
                            onValueChange = { uris[idx] = it },
                            label = { Text("Link/URI Spotify ${idx + 1}") },
                            singleLine = true,
                            colors = lumiFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            dismissButton = { LumiChip("Cancelar") { showEdit = false } },
            confirmButton = {
                LumiChip("Salvar", selected = true) {
                    val updated = (0..3).mapNotNull { i ->
                        val n = names[i].trim()
                        if (n.isNotEmpty()) SpotifyFavItem(n, uris[i].trim()) else null
                    }.ifEmpty { defaultSpotifyFavs }
                    items = updated
                    val arr = JSONArray()
                    updated.forEach { arr.put(JSONObject().put("name", it.name).put("uri", it.uri)) }
                    prefs.edit().putString("spotify_favorites_json", arr.toString()).apply()
                    showEdit = false
                }
            },
        )
    }
}

/**
 * 14. Notícias / Headlines (RSS: G1, Tecnoblog, InfoMoney).
 */
@Composable
internal fun NewsHeadlinesWidget(
    vm: LumiHomeViewModel,
    modifier: Modifier,
) {
    val style = LocalCardStyle.current
    val context = LocalContext.current
    val newsState by vm.rssNews.collectAsStateWithLifecycle()
    var index by remember(newsState.feed) { mutableIntStateOf(0) }
    var reading by remember { mutableStateOf<NewsHeadline?>(null) }

    LaunchedEffect(Unit) {
        if (newsState.items.isEmpty()) vm.refreshNews()
    }
    LaunchedEffect(newsState.items.size, reading) {
        if (newsState.items.size > 1 && reading == null) {
            while (true) {
                delay(10_000L)
                index = (index + 1) % newsState.items.size
            }
        }
    }

    val currentItem = newsState.items.getOrNull(
        if (newsState.items.isNotEmpty()) index % newsState.items.size else 0,
    )

    Column(
        modifier
            .panelCard(style.background)
            .panelSwipe(
                previous = { if (newsState.items.size > 1) index = (index - 1 + newsState.items.size) % newsState.items.size },
                next = { if (newsState.items.size > 1) index = (index + 1) % newsState.items.size },
                canSwitch = newsState.items.size > 1,
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(Icons.Rounded.Newspaper, null, Modifier.size(16.dp), tint = style.accent)
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                RssNewsClient.feeds.forEach { feedDef ->
                    val active = newsState.feed == feedDef.id
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (active) style.accent.copy(alpha = 0.28f) else style.ink.copy(alpha = 0.08f))
                            .clickable { vm.refreshNews(feedDef.id) }
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            feedDef.label,
                            color = style.ink,
                            fontFamily = UrbanistFamily,
                            fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
            Icon(
                Icons.Rounded.Refresh,
                "Atualizar notícias",
                Modifier.size(16.dp).clickable { vm.refreshNews(newsState.feed, force = true) },
                tint = style.ink.copy(alpha = 0.72f),
            )
        }

        when {
            newsState.loading && currentItem == null -> {
                Text("Carregando manchetes…", color = style.ink.copy(alpha = 0.65f), fontFamily = UrbanistFamily, fontSize = 11.sp)
            }
            currentItem == null -> {
                Text(
                    newsState.error ?: "Sem manchetes no momento",
                    color = style.ink.copy(alpha = 0.68f),
                    fontFamily = UrbanistFamily,
                    fontSize = 11.sp,
                )
            }
            else -> {
                Column(
                    Modifier.fillMaxWidth().weight(1f).clickable { reading = currentItem },
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        currentItem.title,
                        color = style.ink,
                        fontFamily = UrbanistFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "${currentItem.source} · ${(index % newsState.items.size) + 1}/${newsState.items.size}",
                        color = style.ink.copy(alpha = 0.65f),
                        fontFamily = UrbanistFamily,
                        fontSize = 10.sp,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            Icons.Rounded.ChevronLeft,
                            "Anterior",
                            Modifier.size(16.dp).clickable {
                                index = (index - 1 + newsState.items.size) % newsState.items.size
                            },
                            tint = style.ink,
                        )
                        Icon(
                            Icons.Rounded.ChevronRight,
                            "Próxima",
                            Modifier.size(16.dp).clickable {
                                index = (index + 1) % newsState.items.size
                            },
                            tint = style.ink,
                        )
                    }
                }
            }
        }
    }

    reading?.let { item ->
        LumiAlertDialog(
            onDismissRequest = { reading = null },
            title = { Text(item.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(item.source, color = Color(0xFF80CBC4), fontFamily = UrbanistFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    if (item.summary.isNotBlank()) {
                        Text(item.summary, color = Color(0xFFE6ECEB), fontFamily = UrbanistFamily, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                }
            },
            dismissButton = { LumiChip("Fechar") { reading = null } },
            confirmButton = {
                if (item.link.startsWith("http")) {
                    LumiChip("Abrir notícia", selected = true, icon = Icons.AutoMirrored.Rounded.OpenInNew) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                        reading = null
                    }
                } else {
                    LumiChip("OK", selected = true) { reading = null }
                }
            },
        )
    }
}

/**
 * 15. QR Code do Wi-Fi da Casa.
 */
@Composable
internal fun WifiQrWidget(modifier: Modifier) {
    val style = LocalCardStyle.current
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(WIFI_QR_PREFS, Context.MODE_PRIVATE) }
    var ssid by remember { mutableStateOf(prefs.getString("ssid", "") ?: "") }
    var password by remember { mutableStateOf(prefs.getString("password", "") ?: "") }
    var security by remember { mutableStateOf(prefs.getString("security", "WPA") ?: "WPA") }
    var showViewer by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }

    val qrMatrix = remember(ssid, password, security) {
        if (ssid.isBlank()) null
        else runCatching {
            SimpleQrEncoder.encode(SimpleQrEncoder.formatWifiPayload(ssid, password, security))
        }.getOrNull()
    }

    Box(
        modifier
            .panelCard(style.background)
            .clickable { if (qrMatrix != null) showViewer = true else showEditor = true }
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.Wifi, "Compartilhar Wi-Fi", Modifier.size(28.dp), tint = style.accent)
            Text(
                text = "Compartilhar Wi-Fi",
                color = style.ink,
                fontFamily = UrbanistFamily,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    if (showViewer && qrMatrix != null) {
        Dialog(
            onDismissRequest = { showViewer = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            DialogStyle {
                Column(
                    Modifier
                        .padding(24.dp)
                        .widthIn(min = 280.dp, max = 380.dp)
                        .lumiGlassModalSurface()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        "Conectar ao Wi-Fi",
                        color = Color(0xFFF4F6F7),
                        fontFamily = UrbanistFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Box(
                        Modifier
                            .size(220.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .padding(14.dp),
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            val step = size.width / qrMatrix.size
                            for (y in 0 until qrMatrix.size) {
                                for (x in 0 until qrMatrix.size) {
                                    if (qrMatrix.get(x, y)) {
                                        drawRect(
                                            color = Color.Black,
                                            topLeft = Offset(x * step, y * step),
                                            size = Size(step + 0.6f, step + 0.6f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        "Rede: $ssid",
                        color = Color(0xFFF4F6F7),
                        fontFamily = UrbanistFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LumiChip("Editar rede", icon = Icons.Rounded.Edit) {
                            showViewer = false
                            showEditor = true
                        }
                        LumiChip("Fechar", selected = true) { showViewer = false }
                    }
                }
            }
        }
    }

    if (showEditor) {
        var draftSsid by remember { mutableStateOf(ssid) }
        var draftPass by remember { mutableStateOf(password) }
        var draftSec by remember { mutableStateOf(security) }
        LumiAlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text("Configurar QR Code do Wi-Fi") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draftSsid,
                        onValueChange = { draftSsid = it },
                        label = { Text("Nome da rede (SSID)") },
                        singleLine = true,
                        colors = lumiFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (draftSec != "nopass") {
                        OutlinedTextField(
                            value = draftPass,
                            onValueChange = { draftPass = it },
                            label = { Text("Senha") },
                            singleLine = true,
                            colors = lumiFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("WPA" to "WPA/WPA2", "WEP" to "WEP", "nopass" to "Aberta").forEach { (id, label) ->
                            LumiChip(label, selected = draftSec == id) { draftSec = id }
                        }
                    }
                }
            },
            dismissButton = { LumiChip("Cancelar") { showEditor = false } },
            confirmButton = {
                LumiChip("Salvar", selected = true) {
                    ssid = draftSsid.trim()
                    password = if (draftSec == "nopass") "" else draftPass
                    security = draftSec
                    prefs.edit()
                        .putString("ssid", ssid)
                        .putString("password", password)
                        .putString("security", security)
                        .apply()
                    showEditor = false
                    if (ssid.isNotBlank()) showViewer = true
                }
            },
        )
    }
}

/**
 * 16. Ruído Branco / Som Ambiente local (sem internet).
 */
@Composable
internal fun AmbientNoiseWidget(
    vm: LumiHomeViewModel,
    modifier: Modifier,
) {
    val style = LocalCardStyle.current
    val state by vm.ambientNoise.collectAsStateWithLifecycle()

    Column(
        modifier.panelCard(style.background).padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.GraphicEq, null, Modifier.size(16.dp), tint = if (state.playing) Color(0xFF80CBC4) else style.accent)
            Column(Modifier.weight(1f)) {
                Text(
                    "Som ambiente",
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = when {
                    state.loading -> "Conectando…"
                    state.error != null -> state.error
                    state.playing && !state.stationName.isNullOrBlank() -> state.stationName
                    else -> null
                }
                if (subtitle != null) {
                    Text(
                        subtitle,
                        color = if (state.error != null) Color(0xFFFFB49E) else style.ink.copy(alpha = 0.68f),
                        fontFamily = UrbanistFamily,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (state.playing) {
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(style.ink.copy(alpha = 0.10f))
                        .clickable { vm.nextAmbientStation() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.SkipNext, "Próxima rádio", Modifier.size(15.dp), tint = style.ink)
                }
            }
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (state.playing) style.accent.copy(alpha = 0.28f) else style.ink.copy(alpha = 0.12f))
                    .border(1.dp, if (state.playing) style.accent else style.ink.copy(alpha = 0.22f), CircleShape)
                    .clickable { vm.toggleAmbientSound() },
                contentAlignment = Alignment.Center,
            ) {
                if (state.loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = style.ink,
                    )
                } else {
                    Icon(
                        if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (state.playing) "Pausar som" else "Tocar som",
                        Modifier.size(16.dp),
                        tint = style.ink,
                    )
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            AmbientSound.entries.forEach { sound ->
                val active = state.sound == sound
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (active && state.playing) Color(0xFF80CBC4).copy(alpha = 0.28f) else if (active) style.accent.copy(alpha = 0.22f) else style.ink.copy(alpha = 0.08f))
                        .border(0.75.dp, if (active) style.accent else style.ink.copy(alpha = 0.16f), RoundedCornerShape(50))
                        .clickable {
                            if (active) vm.toggleAmbientSound(sound)
                            else {
                                vm.selectAmbientSound(sound)
                                if (!state.playing) vm.toggleAmbientSound(sound)
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        sound.label,
                        color = style.ink,
                        fontFamily = UrbanistFamily,
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }

        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.VolumeDown, null, Modifier.size(14.dp), tint = style.ink.copy(alpha = 0.72f))
            Slider(
                value = state.volume,
                onValueChange = { vm.setAmbientVolume(it) },
                valueRange = 0.05f..1f,
                modifier = Modifier.weight(1f).height(20.dp),
                colors = SliderDefaults.colors(
                    thumbColor = style.accent,
                    activeTrackColor = style.accent,
                    inactiveTrackColor = style.ink.copy(alpha = 0.2f),
                ),
            )
            Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.size(14.dp), tint = style.ink.copy(alpha = 0.72f))
        }
    }
}
