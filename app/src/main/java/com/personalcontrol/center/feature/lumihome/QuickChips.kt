package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.serialization.Serializable
import java.util.UUID

/**
 * Botão rápido do Início. [actions] associa cada entidade a "on", "off" ou "run".
 * [routine] aponta para um item da tela Rotinas no formato "Perfil:id".
 */
@Serializable
data class QuickChip(
    val id: String,
    val name: String,
    val icon: String = "home",
    val actions: Map<String, String> = emptyMap(),
    val routine: String? = null,
) {
    val configured get() = actions.isNotEmpty() || routine != null
}

internal val defaultChips = listOf(
    QuickChip("chegar", "Cheguei em casa", "home"),
    QuickChip("foco", "Modo foco", "focus"),
    QuickChip("academia", "Academia", "gym"),
    QuickChip("dormir", "Hora de dormir", "sleep"),
    QuickChip("sair", "Sair de casa", "door"),
)

private val chipIcons = linkedMapOf(
    "home" to Icons.Rounded.Home, "focus" to Icons.Rounded.CenterFocusStrong, "gym" to Icons.Rounded.FitnessCenter,
    "sleep" to Icons.Rounded.Bedtime, "door" to Icons.Rounded.DoorFront, "light" to Icons.Rounded.Lightbulb,
    "movie" to Icons.Rounded.Movie, "music" to Icons.Rounded.MusicNote, "coffee" to Icons.Rounded.Coffee,
    "sun" to Icons.Rounded.WbSunny, "party" to Icons.Rounded.Celebration, "bolt" to Icons.Rounded.Bolt,
)

internal data class HomeCommand(val domain: String, val service: String, val ids: List<String>)

internal val runnable = setOf("scene", "script", "automation")
internal val chipDomains = runnable + setOf("light", "switch", "fan", "climate", "cover", "media_player")

/** Junta as ações em poucos comandos: um por serviço, com todas as entidades. */
internal fun chipCommands(actions: Map<String, String>): List<HomeCommand> = actions.entries.mapNotNull { (id, action) ->
    val domain = id.substringBefore('.')
    when {
        domain == "automation" -> "automation" to "trigger"
        domain in runnable -> domain to "turn_on"
        domain == "cover" -> "cover" to if (action == "off") "close_cover" else "open_cover"
        domain in chipDomains -> "homeassistant" to if (action == "off") "turn_off" else "turn_on"
        else -> null
    }?.let { it to id }
}.groupBy({ it.first }, { it.second }).map { (service, ids) -> HomeCommand(service.first, service.second, ids) }

@Composable
internal fun QuickChips(vm: LumiHomeViewModel, connection: HomeConnection) {
    val config by vm.config.collectAsStateWithLifecycle()
    var editMode by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<QuickChip?>(null) }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        config.chips.forEach { chip ->
            LumiChip(chip.name, icon = if (editMode) Icons.Rounded.Edit else chipIcons[chip.icon] ?: Icons.Rounded.Home) {
                if (editMode || !chip.configured) editing = chip else vm.runChip(chip)
            }
        }
        if (editMode) LumiChip("Novo", icon = Icons.Rounded.Add) {
            editing = QuickChip(UUID.randomUUID().toString(), "", "bolt")
        }
        LumiChip(if (editMode) "Concluir" else "Editar", selected = editMode,
            icon = if (editMode) Icons.Rounded.Check else Icons.Rounded.Tune) { editMode = !editMode }
    }
    editing?.let { chip ->
        ChipEditor(
            chip = chip,
            exists = config.chips.any { it.id == chip.id },
            connection = connection,
            vm = vm,
            onClose = { editing = null },
            onSave = { saved ->
                vm.updateConfig { current ->
                    current.copy(chips = if (current.chips.any { it.id == saved.id })
                        current.chips.map { if (it.id == saved.id) saved else it } else current.chips + saved)
                }
                editing = null
            },
            onDelete = {
                vm.updateConfig { current -> current.copy(chips = current.chips.filterNot { it.id == chip.id }) }
                editing = null
            },
        )
    }
}

@Composable
private fun ChipEditor(chip: QuickChip, exists: Boolean, connection: HomeConnection, vm: LumiHomeViewModel,
                       onClose: () -> Unit, onSave: (QuickChip) -> Unit, onDelete: () -> Unit) {
    var draft by remember(chip.id) { mutableStateOf(chip) }
    var query by remember(chip.id) { mutableStateOf("") }
    var error by remember(chip.id) { mutableStateOf<String?>(null) }
    var confirmDelete by remember(chip.id) { mutableStateOf(false) }
    val routines by vm.routines.collectAsStateWithLifecycle()
    // A ordem fica fixa durante a edição: o que já estava escolhido vem primeiro.
    val entities = remember(connection.entities.size, query) {
        entitiesForChip(connection.entities, query, chip.actions.keys)
    }
    DialogStyle { Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LazyColumn(Modifier.fillMaxSize().padding(18.dp).lumiGlassModalSurface().imePadding().padding(horizontal = 18.dp),
            contentPadding = PaddingValues(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    LumiLabel(if (exists) "Editar botão" else "Novo botão", 19, bold = true, modifier = Modifier.weight(1f))
                    if (exists) LumiChip(if (confirmDelete) "Confirmar exclusão" else "Excluir") {
                        if (confirmDelete) onDelete() else confirmDelete = true
                    }
                    LumiChip("Cancelar", onClick = onClose)
                    LumiChip("Salvar", true) {
                        if (draft.name.isBlank()) error = "Dê um nome ao botão." else onSave(draft.copy(name = draft.name.trim()))
                    }
                }
                error?.let { LumiLabel(it, 12, LumiPrimary) }
            }
            item {
                OutlinedTextField(draft.name, { draft = draft.copy(name = it) }, label = { Text("Nome") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    chipIcons.forEach { (key, icon) ->
                        val selected = draft.icon == key
                        Box(Modifier.size(40.dp).clip(CircleShape).background(if (selected) LumiPrimary else LumiCard)
                            .clickable { draft = draft.copy(icon = key) }, contentAlignment = Alignment.Center) {
                            Icon(icon, "Ícone $key", Modifier.size(20.dp), tint = if (selected) LumiInk else LumiPrimary)
                        }
                    }
                }
            }
            item {
                LumiLabel("Rotina", 16, bold = true)
                LumiLabel("Ao tocar no botão, a rotina escolhida é marcada como feita hoje.", 12, LumiMuted)
                Row(Modifier.padding(top = 6.dp).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    LumiChip("Nenhuma", draft.routine == null) { draft = draft.copy(routine = null) }
                    routines.forEach { (profile, list) ->
                        list.forEach { routine ->
                            val key = "$profile:${routine.id}"
                            LumiChip("${routine.name} · $profile", draft.routine == key) { draft = draft.copy(routine = key) }
                        }
                    }
                }
            }
            item {
                LumiLabel("Ações da casa · ${draft.actions.size}", 16, bold = true)
                LumiLabel("Escolha o que cada dispositivo, cena ou automação faz. Toque de novo para tirar.", 12, LumiMuted)
                OutlinedTextField(query, { query = it }, label = { Text("Buscar") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                if (!connection.connected) LumiLabel("Conecte o Home Assistant em Config para ver os dispositivos.", 12, LumiMuted)
            }
            items(entities, key = { it.id }) { entity ->
                val action = draft.actions[entity.id]
                fun set(value: String) {
                    draft = draft.copy(actions = if (action == value) draft.actions - entity.id
                        else draft.actions + (entity.id to value))
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Column(Modifier.weight(1f)) {
                        LumiLabel(entity.name, 14, bold = true)
                        LumiLabel(if (entity.available) entity.id else entity.id + " · indisponível", 11, LumiMuted)
                    }
                    if (entity.domain in runnable) LumiChip("Executar", action == "run") { set("run") }
                    else {
                        val cover = entity.domain == "cover"
                        LumiChip(if (cover) "Abrir" else "Ligar", action == "on") { set("on") }
                        LumiChip(if (cover) "Fechar" else "Desligar", action == "off") { set("off") }
                    }
                }
            }
        }
    } }
}

internal fun entitiesForChip(all: List<HomeEntity>, query: String, chosen: Set<String>): List<HomeEntity> {
    val search = normalized(query.trim())
    return all.filter { it.domain in chipDomains && normalized(it.name + " " + it.id).contains(search) }
        .sortedWith(compareBy({ it.id !in chosen }, { it.domain !in runnable }, { !it.available }, { it.name }))
}
