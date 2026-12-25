package com.personalcontrol.center.feature.lumihome

import android.net.Uri
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import org.json.JSONObject

data class TapoCamera(val name: String, val host: String, val username: String, val password: String) {
    fun encode(): String = JSONObject().put("name", name).put("host", host)
        .put("username", username).put("password", password).toString()
    fun streamUri(): Uri = Uri.Builder().scheme("rtsp")
        .encodedAuthority("${Uri.encode(username)}:${Uri.encode(password)}@$host:554")
        .appendPath("stream1").build()

    companion object {
        fun decode(raw: String): TapoCamera? = runCatching {
            val json = JSONObject(raw)
            TapoCamera(json.getString("name"), json.getString("host"), json.getString("username"), json.getString("password"))
        }.getOrNull()
    }
}

@Composable
internal fun TapoCameras(vm: LumiHomeViewModel) {
    var revision by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var playing by remember { mutableStateOf<TapoCamera?>(null) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(2) { index ->
            val camera = remember(revision, index) { vm.tapoCamera(index) }
            Box(Modifier.weight(1f)) {
                CameraTile(camera?.name ?: "Tapo ${index + 1}", index, null, Modifier.fillMaxWidth()) {
                    if (camera == null) editing = index else playing = camera
                }
                Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(28.dp)
                    .clip(CircleShape).background(LumiSurface.copy(alpha = 0.9f))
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
        AlertDialog(onDismissRequest = { playing = null }, title = { Text(camera.name) },
            text = { TapoStream(camera) }, confirmButton = { LumiChip("Fechar", true) { playing = null } })
    }
}

@Composable
private fun TapoEditor(index: Int, current: TapoCamera?, onClose: () -> Unit, onSave: (TapoCamera?) -> Unit) {
    var name by remember { mutableStateOf(current?.name ?: "Tapo ${index + 1}") }
    var host by remember { mutableStateOf(current?.host ?: "") }
    var user by remember { mutableStateOf(current?.username ?: "") }
    var password by remember { mutableStateOf(current?.password ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onClose, title = { Text("Configurar Tapo ${index + 1}") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LumiLabel("No app Tapo, crie uma Conta da câmera em Configurações avançadas.", 12, LumiMuted)
                OutlinedTextField(name, { name = it }, label = { Text("Nome") }, singleLine = true)
                OutlinedTextField(host, { host = it.trim() }, label = { Text("IP ou nome na rede") }, singleLine = true)
                OutlinedTextField(user, { user = it }, label = { Text("Usuário da câmera") }, singleLine = true)
                OutlinedTextField(password, { password = it }, label = { Text("Senha da câmera") },
                    visualTransformation = PasswordVisualTransformation(), singleLine = true)
                error?.let { LumiLabel(it, 12, LumiMuted) }
            }
        },
        confirmButton = { LumiChip("Salvar", true) {
            if (name.isBlank() || user.isBlank() || password.isBlank() ||
                !host.matches(Regex("[A-Za-z0-9.-]+"))) error = "Preencha os campos e informe um IP ou nome de rede válido."
            else onSave(TapoCamera(name.trim(), host, user, password))
        } },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (current != null) LumiChip("Remover") { onSave(null) }
                LumiChip("Cancelar", onClick = onClose)
            }
        })
}

@Composable
private fun TapoStream(camera: TapoCamera) {
    val context = LocalContext.current
    var error by remember(camera) { mutableStateOf(false) }
    val player = remember(camera) {
        ExoPlayer.Builder(context).build().apply {
            addListener(object : Player.Listener {
                override fun onPlayerError(exception: PlaybackException) { error = true }
            })
            val source = RtspMediaSource.Factory().setForceUseRtpTcp(true)
                .createMediaSource(MediaItem.fromUri(camera.streamUri()))
            setMediaSource(source)
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    Column {
        AndroidView(factory = { TextureView(it).also(player::setVideoTextureView) },
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(LumiBg))
        if (error) LumiLabel("Não foi possível conectar. Confira a rede, o IP e a conta da câmera.", 13, LumiMuted)
    }
}
