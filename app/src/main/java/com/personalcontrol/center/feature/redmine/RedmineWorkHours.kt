package com.personalcontrol.center.feature.redmine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personalcontrol.center.integrations.redmine.RedmineTimeEntryItemDto
import com.personalcontrol.center.integrations.redmine.RedmineTimeInput
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

internal fun parseRedmineTimeInput(
    issueId: Int?,
    day: String,
    duration: String,
    comments: String,
    activityId: Int?,
    start: String,
    end: String,
): RedmineTimeInput {
    require(issueId != null && issueId > 0) { "Informe o número da tarefa." }
    val date = parseWorkDate(day)
    val hasInterval = start.isNotBlank() || end.isNotBlank()
    val startTime = if (hasInterval) parseWorkTime(start) else null
    val endTime = if (hasInterval) parseWorkTime(end) else null
    val elapsed = if (startTime != null && endTime != null) {
        require(endTime.isAfter(startTime)) { "O horário final deve ser posterior ao início." }
        Duration.between(startTime, endTime).toMinutes() / 60.0
    } else null
    val hours = if (duration.isBlank()) elapsed else duration.trim().replace(',', '.').toDoubleOrNull()
    require(hours != null && hours.isFinite() && hours > 0.0 && hours <= 24.0) { "Informe uma duração válida, de até 24 horas." }
    require(comments.trim().length <= 255) { "O comentário pode ter até 255 caracteres." }
    return RedmineTimeInput(issueId, date, hours, comments.trim(), activityId, startTime?.toString(), endTime?.toString())
}

private fun parseWorkDate(raw: String): LocalDate =
    runCatching { LocalDate.parse(raw.trim()) }.getOrElse { error("Informe uma data no formato AAAA-MM-DD.") }

private fun parseWorkTime(raw: String): LocalTime {
    require(Regex("[0-9]{2}:[0-9]{2}").matches(raw.trim())) { "Preencha início e fim no formato HH:MM." }
    return runCatching { LocalTime.parse(raw.trim()) }.getOrElse { error("Informe um horário válido.") }
}

@Composable
internal fun RedmineWorkHoursDialog(
    viewModel: RedmineDetailViewModel,
    issueId: Int?,
    onDismiss: () -> Unit,
) {
    val today = remember { LocalDate.now() }
    var from by remember { mutableStateOf(today.minusDays(6).toString()) }
    var to by remember { mutableStateOf(today.toString()) }
    var taskFilter by remember(issueId) { mutableStateOf(issueId?.toString().orEmpty()) }
    var query by remember(issueId) { mutableStateOf(Triple(today.minusDays(6), today, issueId)) }
    var revision by remember { mutableStateOf(0) }
    var entries by remember { mutableStateOf<List<RedmineTimeEntryItemDto>>(emptyList()) }
    var editor by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<RedmineTimeEntryItemDto?>(null) }
    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.loadTimeActivities() }
    LaunchedEffect(query, revision) {
        loading = true
        viewModel.fetchTimeHistory(query.first, query.second, query.third)
            .onSuccess { entries = it }
            .onFailure {
                entries = emptyList()
                error = it.message
            }
        loading = false
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (editor) if (selected == null) "Lançar horas" else "Corrigir apontamento" else "Histórico de horas") },
        text = {
            Column(Modifier.heightIn(max = 370.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                if (editor) {
                    val entry = selected
                    var task by remember(entry) { mutableStateOf((entry?.issue?.id ?: query.third)?.toString().orEmpty()) }
                    var date by remember(entry) { mutableStateOf(entry?.spentOn ?: today.toString()) }
                    var hours by remember(entry) { mutableStateOf(entry?.hours?.toString().orEmpty()) }
                    var start by remember(entry) { mutableStateOf(entry?.timeField(1).orEmpty()) }
                    var end by remember(entry) { mutableStateOf(entry?.timeField(2).orEmpty()) }
                    var comments by remember(entry) { mutableStateOf(entry?.comments.orEmpty()) }
                    var activityId by remember(entry) { mutableStateOf(entry?.activity?.id) }
                    RedmineWorkField("Tarefa #", task, { task = it }, enabled = !busy && entry == null)
                    RedmineWorkField("Data (AAAA-MM-DD)", date, { date = it }, enabled = !busy)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RedmineWorkField("Início (HH:MM)", start, { start = it; hours = "" }, Modifier.weight(1f), enabled = !busy)
                        RedmineWorkField("Fim (HH:MM)", end, { end = it; hours = "" }, Modifier.weight(1f), enabled = !busy)
                    }
                    RedmineWorkField("Horas (ou calcular pelo intervalo)", hours, { hours = it }, enabled = !busy)
                    RedmineWorkChoice("Atividade", activityId, uiState.timeActivities.map { it.id to it.name },
                        { activityId = it }, if (entry == null) "Padrão" else "Manter atual", !busy)
                    RedmineWorkField("Comentário", comments, { comments = it }, enabled = !busy)
                    TextButton(enabled = !busy, onClick = {
                        error = null
                        val input = runCatching { parseRedmineTimeInput(task.toIntOrNull(), date, hours, comments, activityId ?: entry?.activity?.id, start, end) }
                            .getOrElse { error = it.message; return@TextButton }
                        val clearInterval = input.start == null && (entry?.timeField(1) != null || entry?.timeField(2) != null)
                        val changes = if (clearInterval) input.copy(start = "", end = "") else input
                        busy = true
                        scope.launch {
                            viewModel.saveTimeHistory(entry?.id, changes)
                                .onSuccess { editor = false; revision++ }
                                .onFailure { error = it.message }
                            busy = false
                        }
                    }) { Text(if (busy) "Salvando…" else "Salvar") }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RedmineWorkField("De (AAAA-MM-DD)", from, { from = it }, Modifier.weight(1f))
                        RedmineWorkField("Até (AAAA-MM-DD)", to, { to = it }, Modifier.weight(1f))
                    }
                    RedmineWorkField("Tarefa # (opcional)", taskFilter, { taskFilter = it })
                    Row {
                        TextButton(onClick = {
                            error = null
                            runCatching {
                                val first = parseWorkDate(from)
                                val last = parseWorkDate(to)
                                require(!last.isBefore(first)) { "A data final deve ser igual ou posterior à inicial." }
                                val task = taskFilter.trim().takeIf(String::isNotEmpty)?.let {
                                    it.toIntOrNull()?.takeIf { id -> id > 0 } ?: error("Informe um número de tarefa válido.")
                                }
                                query = Triple(first, last, task)
                                revision++
                            }.onFailure { error = it.message }
                        }) { Text("Consultar") }
                        TextButton(onClick = { selected = null; error = null; editor = true }) { Text("Lançar horas") }
                    }
                    if (loading) Text("Consultando…")
                    if (!loading && entries.isEmpty() && error == null) Text("Nenhum apontamento no período.")
                    entries.forEach { entry ->
                        val interval = entry.timeField(1)?.let { start -> entry.timeField(2)?.let { end -> "$start–$end" } }
                        val caption = listOfNotNull(entry.spentOn, "${entry.hours} h", interval,
                            entry.issue?.let { "#${it.id} ${it.name}" }).joinToString(" · ")
                        TextButton(enabled = entry.id != null && entry.issue != null, onClick = { selected = entry; error = null; editor = true }) {
                            Text(listOfNotNull(caption, entry.comments?.takeIf(String::isNotBlank)).joinToString("\n"))
                        }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = { if (editor) { editor = false; error = null } else onDismiss() }) {
                Text(if (editor) "Voltar" else "Fechar")
            }
        },
    )
}

private fun RedmineTimeEntryItemDto.timeField(id: Int): String? =
    (customFields.firstOrNull { it.id == id }?.value as? JsonPrimitive)?.content?.takeIf(String::isNotBlank)

@Composable
internal fun RedmineWorkField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    enabled: Boolean = true,
    singleLine: Boolean = true,
) {
    OutlinedTextField(value, onValueChange, modifier, label = { Text(label) }, enabled = enabled, singleLine = singleLine)
}
