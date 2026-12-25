package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Configuração do Home Assistant, usada em Config (Lumi Home) e em Ajustes (painel). */
@Composable
internal fun HomeAssistantSettings(vm: LumiHomeViewModel) {
    val connection by vm.connection.collectAsStateWithLifecycle()
    val config by vm.config.collectAsStateWithLifecycle()
    var editingRoom by rememberSaveable { mutableStateOf<String?>(null) }
    var editingScene by rememberSaveable { mutableStateOf<String?>(null) }

    ConnectionPanel(vm, connection)
    if (!connection.configured) return

    LumiPanel {
        LumiLabel("Intervalo de atualização", 16, bold = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            refreshOptions.forEach { (seconds, label) ->
                LumiChip(label, config.refreshSeconds == seconds) {
                    vm.updateConfig { it.copy(refreshSeconds = seconds) }
                }
            }
        }
    }
    LumiPanel {
        LumiLabel("Dispositivos por ambiente", 16, bold = true)
        LumiLabel("No automático, o ambiente reúne os dispositivos que têm o nome dele.", 12, LumiMuted)
        rooms.forEach { room ->
            val chosen = config.rooms[room]
            val count = chosen?.size ?: roomEntities(connection.entities, room, config).size
            MappingRow(room, (if (chosen == null) "Automático" else "Personalizado") + " · $count disp.",
                connection.connected) { editingRoom = room }
        }
    }
    LumiPanel {
        LumiLabel("Cenas rápidas", 16, bold = true)
        LumiLabel("Escolha a cena ou o script que cada botão do Início executa.", 12, LumiMuted)
        quickScenes.forEach { scene ->
            val chosen = config.scenes[scene]
            val entity = sceneEntity(connection.entities, scene, config)
            MappingRow(scene, entity?.name ?: chosen ?: "Sem cena correspondente", connection.connected) {
                editingScene = scene
            }
        }
    }

    editingRoom?.let { room ->
        EntityPicker(
            title = "Dispositivos: $room",
            entities = connection.entities.filter { it.domain in roomDomains },
            initial = config.rooms[room]?.toSet()
                ?: roomEntities(connection.entities, room, config).map { it.id }.toSet(),
            multiple = true,
            onClose = { editingRoom = null },
            onAutomatic = { vm.updateConfig { it.copy(rooms = it.rooms - room) } },
            onSave = { ids -> vm.updateConfig { it.copy(rooms = it.rooms + (room to ids.toList())) } },
        )
    }
    editingScene?.let { scene ->
        EntityPicker(
            title = "Cena: $scene",
            entities = connection.entities.filter { it.domain in sceneDomains },
            initial = setOfNotNull(config.scenes[scene] ?: sceneEntity(connection.entities, scene, config)?.id),
            multiple = false,
            onClose = { editingScene = null },
            onAutomatic = { vm.updateConfig { it.copy(scenes = it.scenes - scene) } },
            onSave = { ids ->
                vm.updateConfig { current ->
                    val id = ids.firstOrNull()
                    current.copy(scenes = if (id == null) current.scenes - scene else current.scenes + (scene to id))
                }
            },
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
                connection.connected -> "Conectado · ${connection.entities.size} entidades"
                connection.loading -> "Conectando…"
                else -> connection.error ?: "Desconectado"
            }, 13, LumiMuted)
        OutlinedTextField(url, { url = it }, label = { Text("URL do servidor") },
            placeholder = { Text("https://home.example.com") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(token, { token = it }, label = { Text("Token de acesso") },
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
    if (confirmDisconnect) AlertDialog(
        onDismissRequest = { confirmDisconnect = false },
        title = { Text("Remover conexão?") },
        text = { Text("O endereço e o token serão apagados. Os ambientes e as cenas escolhidos continuam salvos.") },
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
    multiple: Boolean,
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
        selected = if (!multiple) setOf(id) else if (id in selected) selected - id else selected + id
    }
    AlertDialog(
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
                            if (multiple) Checkbox(entity.id in selected, { pick(entity.id) })
                            else RadioButton(entity.id in selected, { pick(entity.id) })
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
