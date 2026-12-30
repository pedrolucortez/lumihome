package com.personalcontrol.center.feature.lumihome

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

private val tapoHostRegex = Regex("[A-Za-z0-9.-]+")

data class TapoCamera(val name: String, val host: String, val username: String, val password: String) {
    fun encode(): String = JSONObject().put("name", name).put("host", host)
        .put("username", username).put("password", password).toString()
    fun streamUri(path: String = "stream1"): Uri = Uri.Builder().scheme("rtsp")
        .encodedAuthority("${Uri.encode(username)}:${Uri.encode(password)}@$host:554")
        .appendPath(path).build()

    companion object {
        fun decode(raw: String): TapoCamera? = runCatching {
            val json = JSONObject(raw)
            TapoCamera(json.getString("name"), json.getString("host"), json.getString("username"), json.getString("password"))
        }.getOrNull()
    }
}

@Composable
internal fun TapoCameras(vm: LumiHomeViewModel, modifier: Modifier = Modifier) {
    var revision by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var playing by remember { mutableStateOf<TapoCamera?>(null) }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(2) { index ->
            val camera = remember(revision, index) { vm.tapoCamera(index) }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                if (camera == null) {
                    CameraTile("Tapo ${index + 1}", index, null, Modifier.fillMaxSize(),
                        status = "Não configurada") { editing = index }
                } else {
                    // A câmera aceita poucas conexões: o cartão para enquanto a tela cheia está aberta.
                    TapoLiveTile(
                        camera = camera,
                        index = index,
                        active = playing == null && editing == null,
                        modifier = Modifier.fillMaxSize(),
                    ) { playing = camera }
                }
                Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(28.dp)
                    .clip(CircleShape).background(LumiSurface)
                    .clickable { editing = index }, contentAlignment = Alignment.Center) {
                    Icon(if (camera == null) Icons.Rounded.Videocam else Icons.Rounded.Settings,
                        if (camera == null) "Configurar câmera" else "Editar câmera",
                        Modifier.size(16.dp), tint = LumiText)
                }
            }
        }
    }
    editing?.let { index ->
        val current = remember(index, revision) { vm.tapoCamera(index) }
        TapoEditor(index, current, onClose = { editing = null }, onSave = {
            vm.saveTapo(index, it)
            revision++
            editing = null
        })
    }
    playing?.let { camera ->
        CameraDialog(camera.name, onClose = { playing = null }) { TapoStream(camera) }
    }
}

/** Cartão com vídeo ao vivo sem som, em baixa resolução. Reconecta sozinho se a câmera cair. */
@OptIn(UnstableApi::class)
@Composable
private fun TapoLiveTile(
    camera: TapoCamera,
    index: Int,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var attempt by remember(camera) { mutableIntStateOf(0) }
    var playing by remember(camera, attempt, active) { mutableStateOf(false) }
    var failed by remember(camera, attempt, active) { mutableStateOf(false) }
    LaunchedEffect(failed) {
        if (failed) {
            delay(10_000)
            attempt++
        }
    }
    CameraTile(
        camera.name, index, null, modifier,
        status = if (playing) "Ao vivo" else if (failed) "Sem conexão · tentando de novo" else "Conectando…",
        video = {
            if (active && !failed) LivePlayer(
                key = camera to attempt,
                source = { tapoSource(camera, "stream2") },
                modifier = Modifier.fillMaxSize(),
                muted = true,
                startTimeoutMs = 15_000,
                local = true,
                centerCrop = true,
                onPlaying = { playing = true },
                onError = { playing = false; failed = true },
            )
        },
        onClick = onClick,
    )
}

@OptIn(UnstableApi::class)
internal fun tapoSource(camera: TapoCamera, path: String) = RtspMediaSource.Factory().setForceUseRtpTcp(true)
    .createMediaSource(MediaItem.fromUri(camera.streamUri(path)))

@Composable
private fun TapoEditor(index: Int, current: TapoCamera?, onClose: () -> Unit, onSave: (TapoCamera?) -> Unit) {
    var name by remember { mutableStateOf(current?.name ?: "Tapo ${index + 1}") }
    var host by remember { mutableStateOf(current?.host ?: "") }
    var user by remember { mutableStateOf(current?.username ?: "") }
    var password by remember { mutableStateOf(current?.password ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var searching by remember { mutableStateOf(false) }
    var searchInfo by remember { mutableStateOf<String?>(null) }
    var found by remember { mutableStateOf<List<String>>(emptyList()) }
    LumiAlertDialog(onDismissRequest = onClose, title = { Text("Configurar Tapo ${index + 1}") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LumiLabel("No app Tapo, crie uma Conta da câmera em Configurações avançadas.", 12, LumiMuted)
                OutlinedTextField(name, { name = it }, label = { Text("Nome") }, singleLine = true)
                OutlinedTextField(host, { host = it.trim() }, label = { Text("IP ou nome na rede") }, singleLine = true)
                LumiChip(if (searching) "Procurando…" else "Buscar na rede", icon = Icons.Rounded.Search) {
                    if (!searching) {
                        searching = true
                        searchInfo = null
                        scope.launch {
                            findRtspCameras(context.applicationContext).onSuccess {
                                found = it
                                if (it.size == 1) host = it.first()
                                searchInfo = if (it.isEmpty()) "Nenhuma câmera encontrada neste Wi-Fi. Confira se ela está ligada, " +
                                    "na mesma rede e com a Conta da câmera criada."
                                else "Encontradas: ${it.size}. Toque no IP para usar."
                            }.onFailure { searchInfo = it.message }
                            searching = false
                        }
                    }
                }
                searchInfo?.let {
                    Text(it, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = LumiText)
                }
                found.forEach { ip -> LumiChip(ip, selected = ip == host) { host = ip } }
                OutlinedTextField(user, { user = it }, label = { Text("Usuário da câmera") }, singleLine = true)
                OutlinedTextField(password, { password = it }, label = { Text("Senha da câmera") },
                    visualTransformation = PasswordVisualTransformation(), singleLine = true)
                error?.let { Text(it, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = LumiMuted) }
            }
        },
        confirmButton = { LumiChip("Salvar", true) {
            if (name.isBlank() || user.isBlank() || password.isBlank() ||
                !host.matches(tapoHostRegex)) error = "Preencha os campos e informe um IP ou nome de rede válido."
            else onSave(TapoCamera(name.trim(), host, user, password))
        } },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (current != null) LumiChip("Remover") { onSave(null) }
                LumiChip("Cancelar", onClick = onClose)
            }
        })
}

@OptIn(UnstableApi::class)
@Composable
private fun TapoStream(camera: TapoCamera) {
    var error by remember(camera) { mutableStateOf(false) }
    var playing by remember(camera, error) { mutableStateOf(false) }
    if (error) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LumiLabel("Não foi possível conectar. Confira a rede, o IP e a conta da câmera.", 13, LumiMuted)
            LumiChip("Tentar novamente", true) { error = false }
        }
    } else {
        LivePlayer(
            key = camera,
            source = { tapoSource(camera, "stream1") },
            startTimeoutMs = 15_000,
            local = true,
            onPlaying = { playing = true },
            onError = { error = true },
        )
        if (!playing) CircularProgressIndicator(color = LumiPrimary)
    }
}
