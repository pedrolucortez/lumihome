package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
internal fun LumiRoutines(vm: LumiHomeViewModel) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val routines by vm.routines.collectAsStateWithLifecycle()
    val done by vm.routineDone.collectAsStateWithLifecycle()
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LumiRoutine?>(null) }
    LumiPanel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Pedro", "Paulo").forEach {
                LumiChip(it, selected = profile == it) { vm.selectProfile(it) }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LumiLabel("Rotinas de hoje", 17, bold = true, modifier = Modifier.weight(1f))
            LumiChip("Criar rotina", icon = Icons.Rounded.Add) { editing = null; editorOpen = true }
        }
        val list = routines[profile].orEmpty()
        if (list.isEmpty()) LumiLabel("Nenhuma rotina criada.", 13, LumiMuted)
        list.forEach { routine ->
            val completed = "$profile:${routine.id}" in done
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(LumiCard).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Box(Modifier.size(30.dp).clip(CircleShape).background(if (completed) LumiPrimary else LumiSurface)
                    .clickable { vm.toggleRoutine(profile, routine.id) }, contentAlignment = Alignment.Center) {
                    if (completed) Icon(Icons.Rounded.Check, "Concluída", Modifier.size(18.dp), tint = LumiInk)
                }
                Column(Modifier.weight(1f).clickable { vm.toggleRoutine(profile, routine.id) }) {
                    LumiLabel(routine.name, 15, bold = true)
                    if (routine.time.isNotBlank()) LumiLabel(routine.time, 12, LumiMuted)
                }
                Box(Modifier.size(30.dp).clip(CircleShape).background(LumiSurface)
                    .clickable { editing = routine; editorOpen = true }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Edit, "Editar rotina", Modifier.size(16.dp), tint = LumiMuted)
                }
            }
        }
    }
    if (editorOpen) {
        val current = editing
        var name by remember(current) { mutableStateOf(current?.name.orEmpty()) }
        var time by remember(current) { mutableStateOf(current?.time.orEmpty()) }
        var error by remember(current) { mutableStateOf<String?>(null) }
        var confirmDelete by remember(current) { mutableStateOf(false) }
        AlertDialog(onDismissRequest = { editorOpen = false },
            title = { Text(if (current == null) "Criar rotina · $profile" else "Editar rotina · $profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Nome da rotina") }, singleLine = true)
                    OutlinedTextField(time, { time = it }, label = { Text("Horário opcional · HH:mm") }, singleLine = true)
                    error?.let { LumiLabel(it, 12, LumiMuted) }
                }
            },
            confirmButton = { LumiChip("Salvar", true) {
                val validTime = time.isBlank() || runCatching { java.time.LocalTime.parse(time.trim()) }.isSuccess
                if (name.isBlank() || !validTime) error = "Informe um nome e um horário válido."
                else { vm.saveRoutine(profile, current?.id, name, time.trim()); editorOpen = false }
            } },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (current != null) LumiChip("Excluir") { confirmDelete = true }
                    LumiChip("Cancelar") { editorOpen = false }
                }
            })
        if (confirmDelete && current != null) AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Excluir rotina?") },
            text = { Text(current.name) },
            confirmButton = { LumiChip("Excluir", true) {
                vm.deleteRoutine(profile, current.id); confirmDelete = false; editorOpen = false
            } },
            dismissButton = { LumiChip("Cancelar") { confirmDelete = false } })
    }
}
