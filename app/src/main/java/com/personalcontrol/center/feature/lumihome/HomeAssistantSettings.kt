package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Configuração completa do Home Assistant, usada em Ajustes (painel). No Lumi Home ela é dividida em seções. */
@Composable
internal fun HomeAssistantSettings(vm: LumiHomeViewModel) {
    val connection by vm.connection.collectAsStateWithLifecycle()
    HomeConnectionSettings(vm)
    if (connection.hasDevices) RoomDeviceSettings(vm)
}

private val HomeConnection.hasDevices
    get() = configured || entities.any { it.attributes.containsKey("smartthings_id") }

@Composable
internal fun HomeConnectionSettings(vm: LumiHomeViewModel) {
    val connection by vm.connection.collectAsStateWithLifecycle()
    ConnectionPanel(vm, connection)
}

@Composable
internal fun RoomDeviceSettings(vm: LumiHomeViewModel) {
    val connection by vm.connection.collectAsStateWithLifecycle()
    val config by vm.config.collectAsStateWithLifecycle()
    var editingRoom by rememberSaveable { mutableStateOf<String?>(null) }

    if (!connection.hasDevices) {
        LumiPanel { LumiLabel("Conecte o Home Assistant ou o SmartThings em Conexões para escolher os dispositivos.", 13, LumiMuted) }
        return
    }

    LumiPanel {
        LumiLabel("Dispositivos por ambiente", 16, bold = true)
        LumiLabel("No automático, o ambiente reúne os dispositivos que têm o nome dele.", 12, LumiMuted)
        rooms.forEach { room ->
            val chosen = config.rooms[room]
            val count = chosen?.size ?: roomEntities(connection.entities, room, config).size
            MappingRow(room, (if (chosen == null) "Automático" else "Personalizado") + " · $count disp.",
                connection.connected || connection.entities.any { it.attributes.containsKey("smartthings_id") }) { editingRoom = room }
        }
    }

    editingRoom?.let { room ->
        EntityPicker(
            title = "Dispositivos: $room",
            entities = connection.entities.filter { it.domain in roomDomains },
            initial = config.rooms[room]?.toSet()
                ?: roomEntities(connection.entities, room, config).map { it.id }.toSet(),
            onClose = { editingRoom = null },
            onAutomatic = { vm.updateConfig { it.copy(rooms = it.rooms - room) } },
            onSave = { ids -> vm.updateConfig { it.copy(rooms = it.rooms + (room to ids.toList())) } },
        )
    }
}

@Composable
private fun ConnectionPanel(vm: LumiHomeViewModel, connection: HomeConnection) {
    var url by rememberSaveable { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var confirmDisconnect by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (url.isBlank()) url = vm.savedUrl() }
    LumiPanel {
        LumiLabel("Conexão Home Assistant", 17, bold = true)
        LumiLabel(
            when {
                connection.connected -> "Conectado em tempo real · ${connection.entities.size} entidades".takeIf { connection.live }
                    ?: "Conectado · ${connection.entities.size} entidades"
                connection.loading -> "Conectando…"
                else -> connection.error ?: "Desconectado"
            }, 13, LumiMuted)
        OutlinedTextField(colors = lumiFieldColors(), value = url, onValueChange = { url = it }, label = { Text("URL do servidor") },
            placeholder = { Text("https://home.example.com") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(colors = lumiFieldColors(), value = token, onValueChange = { token = it }, label = { Text("Token de acesso") },
            placeholder = { if (connection.configured) Text("Em branco mantém o token salvo") },
            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text("Crie um token de longa duração no seu perfil do Home Assistant, em Segurança. " +
            "HTTP é aceito apenas na rede local e transmite o token sem criptografia. Prefira HTTPS.",
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = LumiMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LumiChip(if (saving) "Testando…" else "Salvar e conectar", true) {
                if (!saving) {
                    saving = true
                    vm.configure(url, token) { connected ->
                        saving = false
                        if (connected) {
                            token = ""
                            url = homeBaseUrl(url)
                        }
                    }
                }
            }
            if (connection.configured) {
                LumiChip("Atualizar") { vm.refresh() }
                LumiChip("Desconectar") { confirmDisconnect = true }
            }
        }
    }
    if (confirmDisconnect) LumiAlertDialog(
        onDismissRequest = { confirmDisconnect = false },
        title = { Text("Remover conexão?") },
        text = { Text("O endereço e o token serão apagados. Os dispositivos escolhidos por ambiente continuam salvos.") },
        confirmButton = {
            LumiChip("Remover", true) { vm.disconnect(); url = ""; token = ""; confirmDisconnect = false }
        },
        dismissButton = { LumiChip("Cancelar") { confirmDisconnect = false } },
    )
}

@Composable
private fun MappingRow(title: String, detail: String, enabled: Boolean, onEdit: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            LumiLabel(title, 14, bold = true)
            LumiLabel(detail, 12, LumiMuted)
        }
        if (enabled) LumiChip("Escolher", onClick = onEdit)
    }
}

@Composable
private fun EntityPicker(
    title: String,
    entities: List<HomeEntity>,
    initial: Set<String>,
    onClose: () -> Unit,
    onAutomatic: () -> Unit,
    onSave: (Set<String>) -> Unit,
) {
    var selected by remember(title) { mutableStateOf(initial) }
    var query by remember(title) { mutableStateOf("") }
    val visible = remember(entities, query) {
        entities.filter { normalized(it.name + " " + it.id).contains(normalized(query.trim())) }.sortedBy { it.name }
    }
    fun pick(id: String) {
        selected = if (id in selected) selected - id else selected + id
    }
    LumiAlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(query, { query = it }, label = { Text("Buscar") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                if (visible.isEmpty()) LumiLabel("Nenhuma entidade encontrada.", 13, LumiMuted)
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                    items(visible, key = { it.id }) { entity ->
                        Row(Modifier.fillMaxWidth().clickable { pick(entity.id) },
                            verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(entity.id in selected, { pick(entity.id) })
                            Column(Modifier.weight(1f)) {
                                LumiLabel(entity.name, 14)
                                LumiLabel(entity.id, 11, LumiMuted)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { LumiChip("Salvar", true) { onSave(selected); onClose() } },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LumiChip("Automático") { onAutomatic(); onClose() }
                LumiChip("Cancelar", onClick = onClose)
            }
        },
    )
}
