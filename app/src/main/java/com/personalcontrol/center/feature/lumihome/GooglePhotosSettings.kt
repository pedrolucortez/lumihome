package com.personalcontrol.center.feature.lumihome

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
internal fun GooglePhotosSettings(repo: GooglePhotosRepository) {
    val state by repo.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var id by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var openError by remember { mutableStateOf(false) }
    fun open(url: String) {
        openError = runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.isFailure
    }
    DisposableEffect(owner, repo) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && repo.state.value.connected) repo.sync()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LumiPanel {
        LumiLabel("Google Fotos", 20, bold = true)
        LumiLabel("Escolha álbuns ou coleções disponíveis no Google Fotos para exibir na Home.", 14, LumiMuted)
        if (!state.connected && state.code == null) {
            LumiLabel("No Google Cloud, ative a Photos Ambient API e crie um cliente OAuth do tipo TVs and Limited Input devices.", 13, LumiMuted)
            LumiChip("Abrir Google Cloud") { open("https://console.cloud.google.com/apis/credentials") }
            OutlinedTextField(colors = lumiFieldColors(), value = id, onValueChange = { id = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("ID do cliente OAuth") }, singleLine = true)
            OutlinedTextField(colors = lumiFieldColors(), value = secret, onValueChange = { secret = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Chave do cliente OAuth") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation())
            LumiChip("Conectar Google Fotos", true) {
                repo.connect(id, secret)
                secret = ""
            }
        }
        if (state.code != null) {
            LumiLabel("Em outro dispositivo, abra o link e informe o código.", 14)
            SelectionContainer { LumiLabel(state.code.orEmpty(), 28, bold = true) }
            state.verificationUrl?.let { url -> LumiChip("Abrir autorização", true) { open(url) } }
            LumiLabel("Aguardando autorização do Google…", 13, LumiMuted)
            LumiChip("Cancelar") { repo.cancelAuthorization() }
        }
        if (state.connected) {
            LumiLabel(if (state.sourcesSet) "Fontes selecionadas" else "Selecione as fontes no Google Fotos", 15, bold = true)
            state.sources.forEach { LumiLabel(it, 13, LumiMuted) }
            state.settingsUrl?.let { url ->
                LumiChip("Escolher álbuns ou coleções", true) { open(url) }
            }
            LumiChip("Atualizar seleção") { repo.sync() }
            LumiChip("Desconectar") { repo.disconnect() }
        }
        if (state.busy) LumiLabel("Conectando…", 13, LumiMuted)
        state.error?.let { LumiLabel(it, 13, LumiError) }
        if (openError) LumiLabel("Não foi possível abrir o navegador.", 13, LumiError)
    }
}
