package com.personalcontrol.center.feature.lumihome

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.integrations.spotify.SpotifyControlAction
import kotlinx.coroutines.delay
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LumiModuleScreen(module: String, viewModel: LumiHomeViewModel, onMenu: () -> Unit, onHome: () -> Unit,
                    onModule: (String) -> Unit, onPanel: () -> Unit, onRedmine: () -> Unit, onAppSettings: () -> Unit) {
    LiveHome(viewModel)
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val key = module.substringBefore(':')
    val title = when (key) {
        "casa" -> module.substringAfter(':', "Casa Inteligente")
        "automacoes" -> "Automações"
        "cameras" -> "Câmeras da Casa"
        "agenda" -> "Agenda"
        "trabalho" -> "Trabalho"
        "redmine" -> "Trabalho & Redmine"
        "musica" -> "Música e Ambiente"
        "saude" -> "Saúde & Atividades"
        "rotinas" -> "Rotinas & Hábitos"
        "config" -> "Configurações"
        "voz" -> "Assistente Lumi"
        else -> "Lumi Home"
    }
    Box(Modifier.fillMaxSize().background(LumiBg)) {
        Column(Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                LumiMenuButton(onMenu)
                Column(Modifier.weight(1f)) {
                    LumiLabel(title, 23, bold = true)
                    LumiLabel("Lumi Home", 12, LumiMuted)
                }
                LumiChip("Início", icon = Icons.Rounded.Home, onClick = onHome)
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).then(
                    if (key == "agenda") Modifier else Modifier.verticalScroll(rememberScrollState())
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
            when (key) {
                "casa" -> {
                    val room = module.substringAfter(':', "")
                    val entities = if (room.isNotBlank()) roomEntities(connection.entities, room)
                        else connection.entities.filter { it.domain in setOf("light", "switch", "climate", "fan", "cover") }
                    if (entities.isEmpty()) ConnectionHint(connection) { onModule("config") }
                    entities.sortedBy { it.name }.forEach { entity ->
                        EntityCard(entity, viewModel)
                    }
                }
                "automacoes" -> {
                    val automations = connection.entities.filter { it.domain == "automation" }.sortedBy { it.name }
                    if (automations.isEmpty()) ConnectionHint(connection) { onModule("config") }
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
                        EntityCard(entity, viewModel)
                    }
                }
                "cameras" -> {
                    TapoCameras(viewModel)
                    val cameras = connection.entities.filter { it.domain == "camera" }.sortedBy { it.name }
                    if (cameras.isEmpty()) {
                        LumiLabel("Para exibir câmeras adicionais do Home Assistant, configure a conexão em Config.", 12, LumiMuted)
                    } else {
                        cameras.chunked(2).forEachIndexed { row, pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEachIndexed { col, camera ->
                                    CameraCard(camera, row * 2 + col, viewModel, Modifier.weight(1f))
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                "agenda" -> {
                    LumiCalendar(snapshot.calendarEvents, snapshot.reminders)
                }
                "trabalho", "redmine" -> {
                    LumiPanel {
                        LumiLabel("Trabalho", 17, bold = true)
                        LumiChip("Painel", true, Icons.Rounded.Dashboard, onPanel)
                        LumiChip("Abrir Redmine", icon = Icons.Rounded.Assignment, onClick = onRedmine)
                    }
                    LumiPanel {
                        LumiLabel("Minhas tarefas Redmine", 16, bold = true)
                        snapshot.redmineIssues.take(12).forEach { LumiLabel("#" + it.id + " " + it.subject, 14) }
                        if (snapshot.redmineIssues.isEmpty()) LumiLabel("Nenhuma tarefa sincronizada.", 13, LumiMuted)
                    }
                }
                "musica" -> LumiMusicPlayer(snapshot.spotify, connection.entities.filter { it.domain == "media_player" }, viewModel)
                "rotinas" -> HabitPanel(viewModel)
                "saude" -> {
                    LumiHealth()
                }
                "config" -> {
                    val settings: com.personalcontrol.center.feature.settings.SettingsViewModel =
                        androidx.hilt.navigation.compose.hiltViewModel()
                    val settingsState by settings.uiState.collectAsStateWithLifecycle()
                    LumiPanel {
                        LumiLabel("Tela e modo descanso", 17, bold = true)
                        com.personalcontrol.center.feature.settings.DisplaySettingsContent(settingsState.preferences, settings)
                    }
                    ConfigPanel(viewModel, connection)
                    LumiChip("Configurações do painel", icon = Icons.Rounded.Settings, onClick = onAppSettings)
                }
                "voz" -> VoicePanel(viewModel, onModule, onHome)
            }
            }
        }
        message?.let {
            Box(Modifier.align(Alignment.BottomCenter).padding(12.dp).clip(RoundedCornerShape(14.dp))
                .background(LumiCard).clickable { viewModel.clearMessage() }.padding(12.dp)) { LumiLabel(it) }
        }
    }
}

@Composable
internal fun LumiPanel(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(LumiSurface)
        .border(1.dp, LumiBorder, RoundedCornerShape(20.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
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
private fun EntityCard(entity: HomeEntity, vm: LumiHomeViewModel) {
    LumiPanel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                LumiLabel(entity.name, 16, bold = true)
                LumiLabel(entity.id + " · " + entity.state, 12, LumiMuted)
            }
            if (entity.available && entity.domain in setOf("light", "switch", "fan", "climate", "automation", "scene", "script")) {
                LumiChip(if (entity.domain in setOf("scene", "script")) "Executar" else if (entity.on || (entity.domain == "climate" && entity.state != "off")) "Desligar" else "Ligar",
                    entity.on, Icons.Rounded.PowerSettingsNew) { vm.toggle(entity) }
            }
        }
        if (entity.available && entity.domain == "cover") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LumiChip("Abrir") { vm.command("cover", "open_cover", entity.id) }
                LumiChip("Fechar") { vm.command("cover", "close_cover", entity.id) }
                LumiChip("Parar") { vm.command("cover", "stop_cover", entity.id) }
            }
        }
        if (entity.available && entity.domain == "media_player") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LumiChip("Anterior") { vm.command("media_player", "media_previous_track", entity.id) }
                LumiChip(if (entity.state == "playing") "Pausar" else "Tocar", true) {
                    vm.command("media_player", "media_play_pause", entity.id)
                }
                LumiChip("Próxima") { vm.command("media_player", "media_next_track", entity.id) }
            }
        }
        if (entity.available && entity.domain == "climate") {
            var temp by remember(entity.id, entity.temperature) { mutableFloatStateOf(entity.temperature ?: 24f) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LumiChip("−") { temp = (temp - 1).coerceAtLeast(10f) }
                LumiLabel(temp.toInt().toString() + "°C", 15)
                LumiChip("+") { temp = (temp + 1).coerceAtMost(35f) }
                LumiChip("Aplicar", true) {
                    vm.command("climate", "set_temperature", entity.id, buildJsonObject { put("temperature", temp) })
                }
            }
        }
        if (entity.available && entity.domain == "light") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Branco" to listOf(255, 255, 255), "Azul" to listOf(50, 100, 255),
                    "Verde" to listOf(30, 220, 90), "Âmbar" to listOf(255, 160, 35)).forEach { (name, rgb) ->
                    LumiChip(name) {
                        vm.command("light", "turn_on", entity.id, buildJsonObject {
                            put("rgb_color", kotlinx.serialization.json.buildJsonArray { rgb.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraPreviews() {
    val names = listOf("Entrada Principal", "Garagem & Portão", "Jardim & Varanda", "Sala de Estar")
    names.chunked(2).forEachIndexed { row, pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEachIndexed { col, name ->
                CameraTile(name, row * 2 + col, null, Modifier.weight(1f), null)
            }
        }
    }
}

@Composable
private fun CameraCard(entity: HomeEntity, index: Int, vm: LumiHomeViewModel, modifier: Modifier) {
    var bytes by remember(entity.id) { mutableStateOf<ByteArray?>(null) }
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(entity.id) {
        while (true) { bytes = vm.camera(entity.id); delay(10_000) }
    }
    val bitmap = remember(bytes) { bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() } }
    CameraTile(entity.name, index, bitmap, modifier) { if (bitmap != null) expanded = true }
    if (expanded && bitmap != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { expanded = false },
            title = { LumiLabel(entity.name, 17, bold = true) },
            text = { Image(bitmap, entity.name, Modifier.fillMaxWidth(), contentScale = ContentScale.Fit) },
            confirmButton = { LumiChip("Fechar", true) { expanded = false } },
        )
    }
}

@Composable
internal fun CameraTile(name: String, index: Int, bitmap: androidx.compose.ui.graphics.ImageBitmap?,
                       modifier: Modifier, onClick: (() -> Unit)?) {
    Box(modifier.height(160.dp).clip(RoundedCornerShape(20.dp)).background(LumiCard)
        .border(1.dp, LumiBorder, RoundedCornerShape(20.dp))
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)) {
        if (bitmap != null) Image(bitmap, name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Image(painterResource(cameraImages[index % cameraImages.size]), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.2f), Color.Black.copy(alpha = 0.85f)))))
        LumiLabel(if (bitmap == null) "Prévia · indisponível" else "Câmera · " + (index + 1),
            11, LumiText, modifier = Modifier.align(Alignment.TopStart).padding(9.dp))
        LumiLabel(name, 16, LumiText, true, Modifier.align(Alignment.BottomStart).padding(10.dp))
    }
}

@Composable
private fun HabitPanel(vm: LumiHomeViewModel) {
    val done by vm.habits.collectAsStateWithLifecycle()
    LumiPanel {
        LumiLabel("Rotinas de hoje", 17, bold = true)
        listOf("Meditação 10 min", "500 ml de Água", "Pausa sem telas", "Leitura 20 págs", "Organizar mesa", "Modo Dormir").forEach { habit ->
            LumiChip(habit, habit in done, if (habit in done) Icons.Rounded.Check else Icons.Rounded.Circle) { vm.toggleHabit(habit) }
        }
    }
}

@Composable
private fun ConfigPanel(vm: LumiHomeViewModel, connection: HomeConnection) {
    var url by rememberSaveable { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var confirmDisconnect by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { url = vm.savedUrl() }
    LumiPanel {
        LumiLabel("Conexão Home Assistant", 17, bold = true)
        LumiLabel(if (connection.connected) "Conectado" else connection.error ?: "Desconectado", 13, LumiMuted)
        OutlinedTextField(url, { url = it }, label = { androidx.compose.material3.Text("URL do servidor") },
            placeholder = { androidx.compose.material3.Text("https://home.example.com") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(token, { token = it }, label = { androidx.compose.material3.Text("Token de acesso") },
            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), singleLine = true)
        LumiLabel("Use um token de longa duração do Home Assistant. HTTP é aceito apenas na rede local e transmite o token sem criptografia. Prefira HTTPS.", 12, LumiMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LumiChip("Salvar e conectar", true) { vm.configure(url, token); token = "" }
            if (connection.configured) {
                LumiChip("Atualizar") { vm.refresh() }
                LumiChip("Desconectar") { confirmDisconnect = true }
            }
        }
    }
    if (confirmDisconnect) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirmDisconnect = false },
        title = { androidx.compose.material3.Text("Remover conexão?") },
        confirmButton = { LumiChip("Remover", true) { vm.disconnect(); confirmDisconnect = false } },
        dismissButton = { LumiChip("Cancelar") { confirmDisconnect = false } },
    )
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
                "abrir painel", "painel" -> onModule("trabalho")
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
