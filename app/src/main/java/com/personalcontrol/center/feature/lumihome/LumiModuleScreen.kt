package com.personalcontrol.center.feature.lumihome

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.personalcontrol.center.integrations.spotify.SpotifyControlAction
import kotlinx.coroutines.delay
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val houseDomains = setOf("light", "switch", "climate", "fan", "cover", "media_player", "lock", "humidifier", "vacuum")

@Composable
fun LumiModuleScreen(module: String, viewModel: LumiHomeViewModel, onHome: () -> Unit,
                    onModule: (String) -> Unit, onAppSettings: () -> Unit, onBack: () -> Unit) {
    if (module == "calculadora") {
        LumiToolScreen(viewModel, onHome, onModule, onBack)
        return
    }
    if (module == "timer") {
        LumiTimerScreen(viewModel, onHome, onModule, onBack = onBack)
        return
    }
    if (module == "clima") {
        LumiWeatherScreen(viewModel, onHome, onModule, onBack)
        return
    }
    if (module == "musica") {
        LumiMusicScreen(viewModel, onHome, onModule, onBack = onBack)
        return
    }
    if (module == "muse") {
        LumiMuseScreen(
            vm = viewModel,
            onBack = onBack,
            onOpenSettings = { onModule("config:muse") },
        )
        return
    }
    val section = module.substringBefore(':')
    val liveSections = setOf("casa", "automacoes", "cameras", "voz")
    if (section in liveSections) LiveHome(viewModel)
    val connection by if (section in liveSections) viewModel.connection.collectAsStateWithLifecycle()
        else remember { mutableStateOf(HomeConnection()) }
    val homeConfig by if (section == "casa") viewModel.config.collectAsStateWithLifecycle()
        else remember { mutableStateOf(HomeConfig()) }
    val message by viewModel.message.collectAsStateWithLifecycle()
    val title = when (section) {
        "casa" -> module.substringAfter(':', "Casa Inteligente")
        "automacoes" -> "Automações"
        "cameras" -> "Câmeras da Casa"
        "agenda" -> "Agenda"
        "trabalho" -> "Trabalho"
        "redmine" -> "Trabalho & Redmine"
        "musica" -> "Música e Ambiente"
        "clima" -> "Clima"
        "fotos" -> "Fotos"
        "timer" -> "Timer"
        "rotinas" -> "Rotinas & Hábitos"
        "voz" -> "Assistente Lumi"
        else -> "Lumi Home"
    }
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))) {
        Column(Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (section == "cameras" || section == "casa") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BackAction(onBack = onBack)
                        LumiLabel(title, 21, Color.White, true)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (section == "cameras") {
                            val weather by viewModel.weather.collectAsStateWithLifecycle()
                            WeatherPill(weather, { onModule("clima") }, showRange = false)
                        } else {
                            HomeClockPill()
                        }
                        SettingsAction { onModule("config") }
                    }
                }
            } else {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val selected = when (section) {
                        "timer", "musica" -> section
                        "casa", "automacoes", "cameras", "rotinas" -> ""
                        else -> ""
                    }
                    val navConfig by viewModel.config.collectAsStateWithLifecycle()
                    BackAction(Modifier.align(Alignment.CenterStart), onBack)
                    HomeTabs(
                        selected = selected,
                        onPanel = { onModule("painel") },
                        onTimer = { onModule("timer") },
                        onMusic = { onModule("musica") },
                        onHome = onHome,
                        tabs = navConfig.resolvedTabs(),
                        onSelectTab = { id -> onModule("tab:$id") },
                    )
                    if (section != "config") SettingsAction(Modifier.align(Alignment.CenterEnd)) { onModule("config") }
                }
                if (section == "config") {
                    LumiSettings(
                        initial = module.substringAfter(':', ""),
                        vm = viewModel,
                        onAppSettings = onAppSettings,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        onOpenModule = onModule,
                    )
                    return@Column
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LumiLabel(title, 21, Color.White, true)
                    if (section in setOf("casa", "automacoes", "cameras", "rotinas")) {
                        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("casa" to "Dispositivos", "automacoes" to "Automações", "cameras" to "Câmeras",
                                "rotinas" to "Rotinas").forEach { (id, label) ->
                                LumiChip(label, section == id) { onModule(id) }
                            }
                        }
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).then(
                    if (section == "agenda" || section == "casa" || section == "cameras") Modifier else Modifier.verticalScroll(rememberScrollState())
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
            when (section) {
                "casa" -> {
                    val room = module.substringAfter(':', "")
                    val entities = remember(connection.entities) {
                        connection.entities.filter { it.domain in houseDomains }.sortedBy { it.name }
                    }
                    if (entities.isEmpty()) ConnectionHint(connection) { onModule("config:conexoes") }
                    LumiDeviceGrid(
                        entities = entities,
                        vm = viewModel,
                        config = homeConfig,
                        initialRoom = room.takeIf { it.isNotBlank() },
                    )
                }
                "automacoes" -> {
                    val automations = connection.entities.filter { it.domain == "automation" }.sortedBy { it.name }
                    if (automations.isEmpty()) ConnectionHint(connection) { onModule("config:conexoes") }
                    automations.forEach { entity ->
                        LumiPanel {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    LumiLabel(entity.name, 16, bold = true)
                                    LumiLabel(if (entity.on) "Ativa" else "Desativada", 12, LumiMuted)
                                }
                                LumiChip("Testar") { viewModel.command("automation", "trigger", entity.id) }
                                Spacer(Modifier.width(6.dp))
                                LumiChip(if (entity.on) "Desativar" else "Ativar", entity.on) { viewModel.toggle(entity) }
                            }
                        }
                    }
                    connection.entities.filter { it.domain == "scene" || it.domain == "script" }.forEach { entity ->
                        SceneScriptCard(entity, viewModel)
                    }
                }
                "cameras" -> {
                    val cameras = connection.entities.filter { it.domain == "camera" }.sortedBy { it.name }
                    val haRows = cameras.chunked(2)
                    val totalRows = 1 + haRows.size
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        when {
                            cameras.isEmpty() -> {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    TapoCameras(viewModel, Modifier.fillMaxWidth().weight(1f))
                                    LumiLabel(
                                        "Para exibir câmeras adicionais do Home Assistant, configure a conexão em Configurações → Conexões.",
                                        12,
                                        Color.White.copy(alpha = 0.78f),
                                    )
                                }
                            }
                            totalRows <= 2 -> {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    TapoCameras(viewModel, Modifier.fillMaxWidth().weight(1f))
                                    haRows.forEachIndexed { row, pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            pair.forEachIndexed { col, camera ->
                                                key(camera.id) {
                                                    CameraCard(camera, row * 2 + col, viewModel, Modifier.weight(1f).fillMaxHeight())
                                                }
                                            }
                                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                            else -> {
                                val rowHeight = ((maxHeight - 8.dp) / 2f).coerceAtLeast(220.dp)
                                Column(
                                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    TapoCameras(viewModel, Modifier.fillMaxWidth().height(rowHeight))
                                    haRows.forEachIndexed { row, pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().height(rowHeight),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            pair.forEachIndexed { col, camera ->
                                                key(camera.id) {
                                                    CameraCard(camera, row * 2 + col, viewModel, Modifier.weight(1f).fillMaxHeight())
                                                }
                                            }
                                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                "agenda" -> {
                    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
                    LumiCalendar(snapshot.calendarEvents, snapshot.reminders, lumiAgendaPalette())
                }
                "fotos" -> {
                    GooglePhotosSettings(viewModel.googlePhotos)
                }
                "rotinas" -> HabitPanel(viewModel)
                "voz" -> VoicePanel(viewModel, onModule, onHome)
            }
            }
        }
        message?.let {
            LumiToast(it, Modifier.align(Alignment.BottomCenter)) { viewModel.clearMessage() }
        }
    }
}

@Composable
internal fun LumiPanel(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(LumiSurface)
        .border(1.dp, LumiBorder, RoundedCornerShape(20.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) { InsideCard { content() } }
}

@Composable
private fun ConnectionHint(connection: HomeConnection, onConfig: () -> Unit) {
    LumiPanel {
        LumiLabel(if (connection.connected) "Nenhum dispositivo encontrado." else "Home Assistant desconectado", 15, bold = true)
        LumiLabel(connection.error ?: "Configure a conexão para carregar os dispositivos da casa.", 13, LumiMuted)
        LumiChip("Configurar conexão", true, Icons.Rounded.Settings, onConfig)
    }
}

@Composable
private fun SceneScriptCard(entity: HomeEntity, vm: LumiHomeViewModel) {
    LumiPanel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                LumiLabel(entity.name, 16, bold = true)
                LumiLabel(entity.id + " · " + entity.state, 12, LumiMuted)
            }
            if (entity.available) {
                LumiChip("Executar", false, Icons.Rounded.PlayArrow) { vm.toggle(entity) }
            }
        }
    }
}

/** Cartão com vídeo ao vivo sem som. A última foto fica na tela até o vídeo começar. */
@OptIn(UnstableApi::class)
@Composable
private fun CameraCard(entity: HomeEntity, index: Int, vm: LumiHomeViewModel, modifier: Modifier) {
    var bitmap by remember(entity.id) { mutableStateOf(vm.cameraShots[entity.id]) }
    var expanded by remember { mutableStateOf(false) }
    var attempt by remember(entity.id) { mutableIntStateOf(0) }
    var url by remember(entity.id) { mutableStateOf<String?>(null) }
    var playing by remember(entity.id) { mutableStateOf(false) }
    var failed by remember(entity.id) { mutableStateOf(false) }
    // Só um vídeo por câmera: o cartão para enquanto a tela cheia está aberta.
    val active = entity.available && !expanded
    LaunchedEffect(entity.id, entity.available) {
        // Uma câmera offline segura o pedido por 10 segundos no servidor, então nem é consultada.
        if (entity.available) vm.cameraShot(entity.id)?.let { bitmap = it }
    }
    LaunchedEffect(entity.id, active, attempt) {
        url = null; playing = false; failed = false
        if (active) vm.cameraStream(entity.id).onSuccess { url = it }.onFailure { failed = true }
    }
    LaunchedEffect(failed) {
        if (failed) { delay(15_000); attempt++ }
    }
    CameraTile(entity.name, index, bitmap, modifier,
        status = when {
            !entity.available -> "Offline"
            playing -> "Ao vivo"
            failed -> "Sem vídeo · tentando de novo"
            else -> "Conectando…"
        },
        video = {
            url?.takeIf { active && !failed }?.let { stream ->
                LivePlayer(
                    key = stream,
                    source = { hlsSource(stream) },
                    modifier = Modifier.fillMaxSize(),
                    muted = true,
                    centerCrop = true,
                    onPlaying = { playing = true },
                    onError = { playing = false; failed = true },
                )
            }
        },
    ) {
        if (entity.available) expanded = true else vm.notify("Câmera offline no Home Assistant")
    }
    if (expanded) CameraDialog(entity.name, onClose = { expanded = false }) { HomeCameraStream(entity, bitmap, vm) }
}

@Composable
internal fun CameraTile(name: String, index: Int, bitmap: androidx.compose.ui.graphics.ImageBitmap?,
                       modifier: Modifier, status: String? = null, video: (@Composable () -> Unit)? = null,
                       onClick: (() -> Unit)?) {
    Box(modifier.heightIn(min = 160.dp).clip(RoundedCornerShape(20.dp)).background(LumiCard)
        .border(1.dp, LumiBorder, RoundedCornerShape(20.dp))
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)) {
        if (bitmap != null) Image(bitmap, name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Image(painterResource(cameraImages[index % cameraImages.size]), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        video?.invoke()
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.2f), Color.Black.copy(alpha = 0.85f)))))
        LumiLabel(status ?: if (bitmap == null) "Prévia · indisponível" else "Câmera · " + (index + 1),
            11, Color.White, modifier = Modifier.align(Alignment.TopStart).padding(9.dp)
                .clip(RoundedCornerShape(30.dp)).background(LumiBg.copy(alpha = 0.6f)).padding(horizontal = 8.dp, vertical = 3.dp))
        LumiLabel(name, 16, Color.White, true, Modifier.align(Alignment.BottomStart).padding(10.dp))
    }
}

@Composable
private fun HabitPanel(vm: LumiHomeViewModel) {
    LumiRoutines(vm)
}

@Composable
private fun VoicePanel(vm: LumiHomeViewModel, onModule: (String) -> Unit, onHome: () -> Unit) {
    val context = LocalContext.current
    var transcript by remember { mutableStateOf("") }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            transcript = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            val text = normalized(transcript)
            when (text) {
                "abrir painel", "painel" -> vm.notify("Abra o painel pelo widget Trabalho na Home.")
                "abrir casa", "casa" -> onModule("casa")
                "inicio", "abrir inicio" -> onHome()
                else -> vm.voiceCommand(transcript)?.let(vm::notify)
            }
        }
    }
    LumiPanel {
        LumiLabel("Assistente Lumi", 17, bold = true)
        LumiLabel("Diga “ligar Luz da Sala”, “desligar Luz da Sala”, “abrir casa” ou “início”.", 13, LumiMuted)
        LumiChip("Falar", true, Icons.Rounded.Mic) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            runCatching { launcher.launch(intent) }.onFailure { vm.notify("Reconhecimento de voz indisponível.") }
        }
        if (transcript.isNotBlank()) LumiLabel(transcript)
    }
}
