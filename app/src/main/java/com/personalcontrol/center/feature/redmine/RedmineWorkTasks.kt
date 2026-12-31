package com.personalcontrol.center.feature.redmine

import android.app.Activity
import android.content.ContentResolver
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.personalcontrol.center.domain.model.RedmineIssueDetail
import com.personalcontrol.center.integrations.redmine.RedmineIssueQuery
import com.personalcontrol.center.integrations.redmine.RedmineRef
import com.personalcontrol.center.integrations.redmine.RedmineTaskInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
internal fun RedmineWorkChoice(
    label: String,
    selected: Int?,
    options: List<Pair<Int, String>>,
    onSelect: (Int?) -> Unit,
    empty: String? = null,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        OutlinedButton(onClick = { expanded = true }, enabled = enabled && options.isNotEmpty()) {
            Text("$label · ${options.firstOrNull { it.first == selected }?.second ?: empty ?: "Selecionar"}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 300.dp)) {
            if (empty != null) DropdownMenuItem(text = { Text(empty) }, onClick = { expanded = false; onSelect(null) })
            options.forEach { (id, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = { expanded = false; onSelect(id) })
            }
        }
    }
}

internal fun List<RedmineRef>.workOptions() = map { it.id to it.name }

@Composable
internal fun RedmineWorkTaskDialog(
    viewModel: RedmineDetailViewModel,
    issue: RedmineIssueDetail?,
    defaultProject: Int?,
    defaultVersion: Int?,
    editing: Boolean,
    initialDescription: String = "",
    initialSubject: String = "",
    onCreated: (Int) -> Unit = viewModel::openWorkIssue,
    onDismiss: () -> Unit = viewModel::closeDialog,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var subject by remember(issue?.id, editing, initialSubject) { mutableStateOf(if (editing) issue?.subject.orEmpty() else initialSubject) }
    var description by remember(issue?.id, editing, initialDescription) { mutableStateOf(if (editing) issue?.description.orEmpty() else initialDescription) }
    var project by remember { mutableStateOf(issue?.projectId ?: defaultProject) }
    var version by remember { mutableStateOf(defaultVersion) }
    var parent by remember { mutableStateOf(if (initialSubject.isBlank()) issue?.id?.toString().orEmpty() else "") }
    var tracker by remember { mutableStateOf<Int?>(null) }
    var priority by remember { mutableStateOf<Int?>(null) }
    var estimate by remember { mutableStateOf("") }
    var projects by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var versions by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var trackers by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var priorities by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var mcpAvailable by remember { mutableStateOf(false) }
    val dictation = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                ?.takeIf(String::isNotBlank)?.let { subject = it }
        }
    }
    LaunchedEffect(issue?.id, editing) {
        if (editing) return@LaunchedEffect
        val sourceId = issue?.id ?: return@LaunchedEffect
        viewModel.workIssue(sourceId).onSuccess { source ->
            if (project == source.project.id && parent == sourceId.toString()) version = source.fixedVersion?.id
        }
    }
    LaunchedEffect(editing) {
        if (editing) return@LaunchedEffect
        mcpAvailable = viewModel.mcpConfigured()
        viewModel.listProjects().onSuccess { projects = it.workOptions() }.onFailure { error = it.message }
        viewModel.listPriorities().onSuccess { priorities = it.workOptions() }.onFailure { error = it.message }
    }
    LaunchedEffect(project, editing) {
        if (editing) return@LaunchedEffect
        val id = project ?: return@LaunchedEffect
        viewModel.projectVersions(id).onSuccess { list ->
            versions = list.filter { it.status == "open" }.map { it.id to it.name }
            if (versions.none { it.first == version }) version = null
        }.onFailure { error = it.message }
        viewModel.projectTrackers(id).onSuccess { trackers = it.workOptions() }.onFailure { error = it.message }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val id = issue?.id ?: return@rememberLauncherForActivityResult
        if (busy) return@rememberLauncherForActivityResult
        busy = true
        error = null
        feedback = null
        scope.launch {
            runCatching {
                val file = withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    }?.substringAfterLast('/')?.substringAfterLast('\\')?.takeIf(String::isNotBlank) ?: "anexo"
                    Triple(name, resolver.getType(uri) ?: "application/octet-stream", resolver.readRedmineAttachment(uri))
                }
                viewModel.attachWorkFile(id, file.first, file.second, file.third).getOrThrow()
            }.onSuccess { feedback = "Arquivo anexado." }.onFailure { error = it.message }
            busy = false
        }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (editing) "Editar tarefa #${issue?.id}" else "Nova tarefa") },
        text = {
            Column(Modifier.heightIn(max = 380.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                OutlinedTextField(subject, { subject = it }, Modifier.fillMaxWidth(), enabled = !busy,
                    singleLine = true, label = { Text("Título") },
                    trailingIcon = {
                        IconButton(enabled = !busy, onClick = {
                            runCatching { dictation.launch(buildSpeechIntent("Dite o título da tarefa")) }
                                .onFailure { error = "Ditado indisponível neste aparelho." }
                        }) { Icon(Icons.Rounded.Mic, contentDescription = "Ditar título") }
                    })
                RedmineWorkField("Contextualização", description, { description = it }, enabled = !busy, singleLine = false)
                if (!editing) {
                    RedmineWorkChoice("Projeto", project, projects, { selected ->
                        if (project != selected) {
                            project = selected
                            version = null
                            parent = ""
                            tracker = null
                            versions = emptyList()
                            trackers = emptyList()
                        }
                    }, enabled = !busy)
                    RedmineWorkChoice("Sprint", version, versions, {
                        if (version != it) parent = ""
                        version = it
                    }, "Sem sprint", !busy)
                    WorkParentPicker(viewModel, project, version, parent, { parent = it }, !busy)
                    if (mcpAvailable && (project == null || project == 41)) {
                        TextButton(enabled = !busy, onClick = {
                            busy = true
                            error = null
                            scope.launch {
                                viewModel.suggestWorkSprint().onSuccess { suggestion ->
                                    project = suggestion.projectId
                                    version = suggestion.versionId
                                    parent = suggestion.parentId.toString()
                                }.onFailure { error = it.message }
                                busy = false
                            }
                        }) { Text("Sugerir sprint e agrupador pelo MCP") }
                    }
                    RedmineWorkChoice("Tipo", tracker, trackers, { tracker = it }, "Padrão", !busy)
                    RedmineWorkChoice("Prioridade", priority, priorities, { priority = it }, "Padrão", !busy)
                    RedmineWorkField("Estimativa em horas", estimate, { estimate = it }, enabled = !busy)
                } else {
                    TextButton(enabled = !busy, onClick = { launcher.launch(arrayOf("*/*")) }) { Text("Anexar arquivo") }
                }
                feedback?.let { Text(it) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && subject.isNotBlank() && (editing || project != null), onClick = {
                error = null
                val input = if (editing) null else runCatching {
                    val estimated = estimate.trim().takeIf(String::isNotEmpty)?.let {
                        it.replace(',', '.').toDoubleOrNull()?.takeIf { value -> value.isFinite() && value >= 0 }
                            ?: error("Informe uma estimativa válida.")
                    }
                    RedmineTaskInput(checkNotNull(project), subject, description, version, parseWorkIssueId(parent), tracker, priority, estimated)
                }.getOrElse { error = it.message; return@TextButton }
                busy = true
                scope.launch {
                    if (input == null) {
                        viewModel.updateWorkIssue(checkNotNull(issue).id, subject, description)
                            .onSuccess { viewModel.closeDialog() }
                            .onFailure { error = it.message }
                    } else {
                        viewModel.createWorkIssue(input)
                            .onSuccess(onCreated)
                            .onFailure { error = it.message }
                    }
                    busy = false
                }
            }) { Text(if (busy) "Salvando…" else "Salvar") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancelar") } },
    )
}

private fun ContentResolver.readRedmineAttachment(uri: android.net.Uri): ByteArray =
    checkNotNull(openInputStream(uri)) { "Não foi possível ler o arquivo." }.use { input ->
        val limit = 20 * 1024 * 1024
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            check(output.size() + count <= limit) { "O limite de envio é 20 MB." }
            output.write(buffer, 0, count)
        }
        output.toByteArray()
    }

private fun parseWorkIssueId(raw: String): Int? = raw.trim().removePrefix("#").takeIf(String::isNotEmpty)?.let {
    it.toIntOrNull()?.takeIf { id -> id > 0 } ?: error("Informe um número de tarefa válido.")
}

@Composable
private fun WorkParentPicker(
    viewModel: RedmineDetailViewModel,
    project: Int?,
    version: Int?,
    parent: String,
    onParent: (String) -> Unit,
    enabled: Boolean,
) {
    var term by remember(project, version) { mutableStateOf("") }
    var results by remember(project, version) { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var error by remember(project, version) { mutableStateOf<String?>(null) }
    var loading by remember(project, version) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    RedmineWorkField("Agrupador pai # (opcional)", parent, onParent, enabled = enabled)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RedmineWorkField("Título do agrupador", term, { term = it }, Modifier.weight(1f), enabled = enabled)
        TextButton(enabled = enabled && project != null && !loading, onClick = {
            loading = true
            error = null
            scope.launch {
                viewModel.searchIssues(RedmineIssueQuery(project, version, "open", term.trim()))
                    .onSuccess { page ->
                        results = page.issues.map { it.id to "#${it.id} ${it.subject}" }
                        if (results.isEmpty()) error = "Nenhuma tarefa encontrada."
                    }
                    .onFailure { error = it.message }
                loading = false
            }
        }) { Text(if (loading) "Buscando…" else "Buscar") }
    }
    if (results.isNotEmpty()) RedmineWorkChoice("Resultado", parent.toIntOrNull(), results, { onParent(it?.toString().orEmpty()) }, enabled = enabled)
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}

@Composable
internal fun RedmineWorkTransferDialog(viewModel: RedmineDetailViewModel, issue: RedmineIssueDetail) {
    var versions by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var target by remember { mutableStateOf<Int?>(null) }
    var parent by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var copiedId by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(issue.id) {
        runCatching {
            val source = viewModel.workIssue(issue.id).getOrThrow()
            viewModel.projectVersions(issue.projectId).getOrThrow()
                .filter { it.status == "open" && it.id != source.fixedVersion?.id }
                .sortedBy { it.dueDate ?: "9999" }
                .map { it.id to it.name }
        }.onSuccess {
            versions = it
            if (it.isEmpty()) error = "Nenhuma outra sprint aberta."
        }.onFailure { error = it.message }
    }
    val submit = submit@{ copy: Boolean ->
        val version = target ?: return@submit
        error = null
        val parentId = runCatching { parseWorkIssueId(parent) }.getOrElse { error = it.message; return@submit }
        busy = true
        scope.launch {
            viewModel.transferWorkIssue(issue.id, version, parentId, copy)
                .onSuccess { result ->
                    if (result.feedback == null) {
                        viewModel.openWorkIssue(result.issueId)
                    } else {
                        copiedId = result.issueId
                        error = result.feedback
                    }
                }
                .onFailure { error = it.message }
            busy = false
        }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) viewModel.closeDialog() },
        title = { Text("Transferir tarefa #${issue.id}") },
        text = {
            Column(Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState())) {
                RedmineWorkChoice("Sprint de destino", target, versions, { target = it; parent = "" }, enabled = !busy)
                if (target != null) WorkParentPicker(viewModel, issue.projectId, target, parent, { parent = it }, !busy)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                val copyId = copiedId
                if (copyId != null) {
                    TextButton(onClick = { viewModel.openWorkIssue(copyId) }) { Text("Abrir cópia #$copyId") }
                }
                TextButton(enabled = !busy, onClick = viewModel::closeDialog) { Text("Fechar") }
            }
        },
        confirmButton = { TextButton(enabled = !busy && target != null && copiedId == null, onClick = { submit(false) }) { Text("Mover") } },
        dismissButton = { TextButton(enabled = !busy && target != null && copiedId == null, onClick = { submit(true) }) { Text("Copiar") } },
    )
}
