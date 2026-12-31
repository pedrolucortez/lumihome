package com.personalcontrol.center.feature.redmine

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personalcontrol.center.integrations.redmine.RedmineIssueDto
import com.personalcontrol.center.integrations.redmine.RedmineIssueQuery
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private data class RedmineBoardCounts(val open: Int, val closed: Int)

@Composable
internal fun RedmineWorkBoard(
    viewModel: RedmineDetailViewModel,
    defaultProject: Int?,
    defaultVersion: Int?,
) {
    var query by remember { mutableStateOf(RedmineIssueQuery(defaultProject, defaultVersion, "*")) }
    var project by remember { mutableStateOf(defaultProject) }
    var version by remember { mutableStateOf(defaultVersion) }
    var status by remember { mutableStateOf("*") }
    var subject by remember { mutableStateOf("") }
    var mine by remember { mutableStateOf(false) }
    var assignee by remember { mutableStateOf<Int?>(null) }
    var members by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var kanban by remember { mutableStateOf(false) }
    var parents by remember { mutableStateOf<List<RedmineIssueDto>>(emptyList()) }
    var projects by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var versions by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var statuses by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var issues by remember { mutableStateOf<List<RedmineIssueDto>>(emptyList()) }
    var counts by remember { mutableStateOf<RedmineBoardCounts?>(null) }
    var total by remember { mutableStateOf(0) }
    var offset by remember { mutableStateOf(0) }
    var nextOffset by remember { mutableStateOf(0) }
    var revision by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var moveIssue by remember { mutableStateOf<RedmineIssueDto?>(null) }
    var moveChoices by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.listProjects().onSuccess { projects = it.workOptions() }.onFailure { error = it.message }
        viewModel.listWorkStatuses().onSuccess { statuses = it }
    }
    LaunchedEffect(project) {
        versions = emptyList()
        members = emptyList()
        val id = project ?: return@LaunchedEffect
        viewModel.projectVersions(id).onSuccess { list ->
            versions = list.map { it.id to it.name }
        }.onFailure { error = it.message }
        viewModel.workProjectMembers(id).onSuccess { members = it }
    }
    LaunchedEffect(query, revision) {
        counts = null
        if (query.versionId == null) return@LaunchedEffect
        val sprint = RedmineIssueQuery(query.projectId, query.versionId, "*")
        coroutineScope {
            val open = async { viewModel.countWorkIssues(sprint.copy(status = "open")) }
            val closed = async { viewModel.countWorkIssues(sprint.copy(status = "closed")) }
            val openCount = open.await().getOrNull()
            val closedCount = closed.await().getOrNull()
            if (openCount != null && closedCount != null) counts = RedmineBoardCounts(openCount, closedCount)
        }
    }
    LaunchedEffect(query, offset, revision) {
        loading = true
        if (offset == 0) {
            issues = emptyList()
            total = 0
            nextOffset = 0
        }
        viewModel.searchIssues(query, offset)
            .onSuccess { page ->
                issues = if (offset == 0) page.issues else (issues + page.issues).distinctBy { it.id }
                total = page.totalCount
                nextOffset = if (page.issues.isEmpty()) total else offset + page.issues.size
            }
            .onFailure { error = it.message }
        loading = false
    }
    LaunchedEffect(moveIssue?.id) {
        moveChoices = emptyList()
        val id = moveIssue?.id ?: return@LaunchedEffect
        viewModel.workIssue(id).onSuccess { issue ->
            moveChoices = (issue.allowedStatuses?.workOptions() ?: statuses).filter { it.first != issue.status.id }
            if (moveChoices.isEmpty()) error = "Nenhum outro status disponível para essa tarefa."
        }.onFailure { error = it.message }
    }
    val apply: () -> Unit = {
        parents = emptyList()
        offset = 0
        error = null
        val id = subject.trim().removePrefix("#").toIntOrNull()?.takeIf { it > 0 }
        if (id != null) viewModel.openWorkIssue(id)
        else {
            query = RedmineIssueQuery(project, version, status, subject.trim(), mine = mine, assigneeId = assignee)
            revision++
        }
    }
    val openChildren: (RedmineIssueDto) -> Unit = { issue ->
        parents = parents + issue
        query = query.copy(projectId = issue.project.id, versionId = null, subject = "", parentId = issue.id, mine = false, status = "*", assigneeId = null)
        offset = 0
        error = null
    }
    val dismiss = { if (!saving) viewModel.closeDialog() }
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = dismiss, enabled = !saving) { Text("Voltar") }
                    RedmineWorkChoice("Projeto", project, projects, { project = it; version = null; assignee = null }, "Todos")
                    RedmineWorkChoice("Sprint", version, versions, { version = it }, "Todas")
                    RedmineWorkChoice("Status", when (status) { "*" -> null; "open" -> -1; "closed" -> -2; else -> status.toIntOrNull() },
                        listOf(-1 to "Abertas", -2 to "Fechadas") + statuses, {
                            status = when (it) { null -> "*"; -1 -> "open"; -2 -> "closed"; else -> it.toString() }
                        }, "Todos")
                    FilterChip(mine, { mine = !mine; assignee = null }, { Text("Minhas") })
                    if (members.isNotEmpty()) {
                        RedmineWorkChoice("Responsável", assignee, members, { assignee = it; mine = false }, "Todos")
                    }
                    FilterChip(kanban, { kanban = !kanban }, { Text("Kanban") })
                    TextButton(onClick = viewModel::openMovidesk, enabled = !saving) { Text("Movidesk") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RedmineWorkField("Título ou número da tarefa", subject, { subject = it }, Modifier.weight(1f))
                    TextButton(onClick = apply, enabled = !saving) { Text("Consultar") }
                }
                if (parents.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        TextButton(onClick = apply) { Text("Resultados") }
                        parents.forEachIndexed { index, parent ->
                            TextButton(onClick = {
                                parents = parents.take(index + 1)
                                offset = 0
                                query = query.copy(projectId = parent.project.id, parentId = parent.id)
                            }) { Text("#${parent.id} · ${parent.subject}") }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (loading) "Consultando…" else "${issues.size} de $total tarefas")
                    counts?.let { Text("Sprint · ${it.open} abertas · ${it.closed} fechadas") }
                    if (nextOffset < total) TextButton(enabled = !loading, onClick = {
                        error = null
                        offset = nextOffset
                        revision++
                    }) { Text("Carregar mais") }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (moveIssue != null) {
                    Row {
                        RedmineWorkChoice("Mover #${moveIssue?.id}", null, moveChoices, { selected ->
                            val issue = moveIssue
                            val destination = moveChoices.firstOrNull { it.first == selected }
                            if (issue != null && destination != null && !saving) {
                                saving = true
                                error = null
                                scope.launch {
                                    viewModel.moveWorkStatus(issue.id, destination.first, destination.second)
                                        .onSuccess {
                                            issues = issues.map { item ->
                                                if (item.id == issue.id) item.copy(status = item.status.copy(id = destination.first, name = destination.second)) else item
                                            }
                                            moveIssue = null
                                            offset = 0
                                            revision++
                                        }.onFailure { error = it.message }
                                    saving = false
                                }
                            }
                        }, enabled = !saving)
                        TextButton(enabled = !saving, onClick = { moveIssue = null }) { Text("Cancelar") }
                    }
                }
                if (!loading && issues.isEmpty() && error == null) Text("Nenhuma tarefa encontrada.")
                if (kanban) {
                    val grouped = issues.groupBy { it.status.id }
                    val columns = (statuses + issues.map { it.status.id to it.status.name }).distinctBy { it.first }
                    LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        items(columns, key = { it.first }) { (id, name) ->
                            LazyColumn(Modifier.width(280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                item { Text("$name · ${grouped[id].orEmpty().size}", style = MaterialTheme.typography.titleSmall) }
                                items(grouped[id].orEmpty(), key = { it.id }) { issue ->
                                    RedmineWorkBoardCard(issue, viewModel::openWorkIssue, openChildren, { error = null; moveIssue = it }, !saving)
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(issues, key = { it.id }) { issue ->
                            RedmineWorkBoardCard(issue, viewModel::openWorkIssue, openChildren, { error = null; moveIssue = it }, !saving)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RedmineWorkBoardCard(
    issue: RedmineIssueDto,
    onOpen: (Int) -> Unit,
    onChildren: (RedmineIssueDto) -> Unit,
    onMove: (RedmineIssueDto) -> Unit,
    enabled: Boolean,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 8.dp)) {
            TextButton(enabled = enabled, onClick = { onOpen(issue.id) }) { Text("#${issue.id} · ${issue.subject}") }
            Text(listOfNotNull(issue.status.name, issue.priority.name, issue.assignedTo?.name).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall)
            Row {
                issue.parent?.let { parent ->
                    TextButton(enabled = enabled, onClick = { onOpen(parent.id) }) { Text("Pai #${parent.id}") }
                }
                TextButton(enabled = enabled, onClick = { onChildren(issue) }) { Text("Subtarefas") }
                TextButton(enabled = enabled, onClick = { onMove(issue) }) { Text("Mover") }
            }
        }
    }
}
