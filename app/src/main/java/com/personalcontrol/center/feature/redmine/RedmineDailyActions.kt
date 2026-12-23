package com.personalcontrol.center.feature.redmine

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.core.design.StandByColors
import com.personalcontrol.center.domain.model.RedmineDailyTask
import java.util.Locale

private data class DailyTask(val id: Int, val title: String, val project: String)

private enum class DailyHoursPage { SUMMARY, TASKS, ENTRY }

@Composable
fun RedmineDailyHoursScreen(
    state: RedmineDetailUiState,
    viewModel: RedmineDetailViewModel,
    onDismiss: () -> Unit,
) {
    val daily by viewModel.dailyHours.collectAsStateWithLifecycle()
    var page by remember { mutableStateOf(DailyHoursPage.SUMMARY) }
    var task by remember { mutableStateOf<DailyTask?>(null) }
    var submitting by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    val accent = StandByColors.RedmineAccent
    val navigateBack = {
        if (!submitting) {
            when (page) {
                DailyHoursPage.SUMMARY -> onDismiss()
                DailyHoursPage.TASKS -> page = DailyHoursPage.SUMMARY
                DailyHoursPage.ENTRY -> page = DailyHoursPage.TASKS
            }
        }
    }
    LaunchedEffect(Unit) { viewModel.loadDailyHours() }

    Dialog(
        onDismissRequest = navigateBack,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = StandByColors.SurfacePrimary) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = navigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = StandByColors.TextPrimary)
                    }
                    Text(
                        when (page) {
                            DailyHoursPage.SUMMARY -> "Horas de hoje"
                            DailyHoursPage.TASKS -> "Escolher tarefa"
                            DailyHoursPage.ENTRY -> "Alocar horas"
                        },
                        color = StandByColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                when (page) {
                    DailyHoursPage.SUMMARY -> {
                        val total = daily.entries.sumOf { it.hours }
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                                .background(StandByColors.SurfaceElevated, RoundedCornerShape(16.dp)).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "${formatDailyHours(total)} / ${formatDailyHours(state.dailyHoursGoal)}",
                                color = accent, fontWeight = FontWeight.Bold,
                            )
                            LinearProgressIndicator(
                                progress = {
                                    if (state.dailyHoursGoal > 0) (total / state.dailyHoursGoal).toFloat().coerceIn(0f, 1f) else 0f
                                },
                                modifier = Modifier.fillMaxWidth(),
                                color = accent,
                            )
                        }
                        Button(onClick = {
                            saveError = null
                            viewModel.loadTimeActivities()
                            page = DailyHoursPage.TASKS
                        }) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Text("Adicionar horas")
                        }
                        Spacer(Modifier.height(12.dp))
                        if (daily.isLoading) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        if (daily.error != null) {
                            Text(daily.error ?: "Falha ao carregar horas", color = StandByColors.TextSecondary)
                            TextButton(onClick = viewModel::loadDailyHours) { Text("Tentar novamente") }
                        }
                        if (!daily.isLoading && daily.entries.isEmpty() && daily.error == null) {
                            Text("Nenhuma hora registrada hoje.", color = StandByColors.TextSecondary)
                        }
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            daily.entries.forEach { entry ->
                                Column(
                                    modifier = Modifier.fillMaxWidth()
                                        .background(StandByColors.SurfaceElevated, RoundedCornerShape(12.dp)).padding(12.dp),
                                ) {
                                    val title = state.allIssues.firstOrNull { it.id == entry.issueId }?.subject ?: entry.issueName
                                    Text(
                                        listOfNotNull(entry.issueId?.let { "#$it" }, title?.takeIf { it.isNotBlank() }).joinToString(" · ").ifBlank { "Apontamento" },
                                        color = StandByColors.TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(formatDailyHours(entry.hours), color = accent)
                                    if (entry.comments.isNotBlank()) Text(entry.comments, color = StandByColors.TextSecondary)
                                }
                            }
                        }
                    }
                    DailyHoursPage.TASKS -> DailyTaskPicker(
                        issues = daily.openTasks,
                        closedToday = daily.closedToday.map { DailyTask(it.id, it.subject, it.projectName) },
                        isLoading = daily.isLoading,
                        error = daily.error,
                        onRetry = viewModel::loadDailyHours,
                        onSelect = {
                            task = it
                            saveError = null
                            page = DailyHoursPage.ENTRY
                        },
                    )
                    DailyHoursPage.ENTRY -> {
                        val selected = task
                        if (selected != null) {
                            DailyHoursEntryForm(
                                task = selected,
                                activities = state.timeActivities,
                                submitting = submitting,
                                error = saveError,
                                onChangeTask = { page = DailyHoursPage.TASKS },
                                onSave = { hours, comments, activity ->
                                    submitting = true
                                    saveError = null
                                    viewModel.submitTimeEntry(
                                        selected.id, hours, comments, activity,
                                        onSuccess = {
                                            submitting = false
                                            page = DailyHoursPage.SUMMARY
                                        },
                                        onFailure = {
                                            submitting = false
                                            saveError = "Não foi possível registrar as horas. Tente novamente."
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyTaskPicker(
    issues: List<RedmineDailyTask>,
    closedToday: List<DailyTask>,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onSelect: (DailyTask) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    fun matches(task: DailyTask): Boolean {
        val search = query.trim().removePrefix("#")
        if (search.isBlank()) return true
        if (task.id.toString().contains(search)) return true
        if (task.title.contains(search, ignoreCase = true)) return true
        return task.project.contains(search, ignoreCase = true)
    }
    val inProgress = issues.filter {
        it.statusName.contains("andamento", ignoreCase = true) || it.statusName.contains("progress", ignoreCase = true)
    }
    val progressIds = inProgress.map { it.id }.toSet()
    val open = issues.filterNot { it.id in progressIds }
    val groups = listOf(
        "Em andamento" to inProgress.map { DailyTask(it.id, it.subject, it.projectName) },
        "Abertas" to open.map { DailyTask(it.id, it.subject, it.projectName) },
        "Fechadas hoje" to closedToday,
    )
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text("Buscar tarefa por ID ou título") }, singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (isLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        if (error != null) {
            Text("Não foi possível carregar todos os dados de hoje.", color = StandByColors.TextSecondary)
            TextButton(onClick = onRetry) { Text("Tentar novamente") }
        }
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            groups.forEach { (label, tasks) ->
                val filtered = tasks.filter(::matches)
                if (filtered.isNotEmpty()) {
                    Text(label, color = StandByColors.RedmineAccent, fontWeight = FontWeight.Bold)
                    filtered.forEach { item ->
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .background(StandByColors.SurfaceElevated, RoundedCornerShape(12.dp))
                                .clickable { onSelect(item) }.padding(12.dp),
                        ) {
                            Text("#${item.id} · ${item.title}", color = StandByColors.TextPrimary, fontWeight = FontWeight.Medium)
                            Text(item.project, color = StandByColors.TextSecondary)
                        }
                    }
                }
            }
            if (groups.none { (_, tasks) -> tasks.any(::matches) }) {
                Text("Nenhuma tarefa encontrada.", color = StandByColors.TextSecondary)
            }
        }
    }
}

@Composable
private fun DailyHoursEntryForm(
    task: DailyTask,
    activities: List<com.personalcontrol.center.domain.model.RedmineTimeActivity>,
    submitting: Boolean,
    error: String?,
    onChangeTask: () -> Unit,
    onSave: (String, String, Int?) -> Unit,
) {
    var hours by remember(task.id) { mutableStateOf("1.0") }
    var comments by remember(task.id) { mutableStateOf("") }
    var activityId by remember(activities) {
        mutableStateOf(activities.firstOrNull { it.isDefault }?.id ?: activities.firstOrNull()?.id)
    }
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("#${task.id} · ${task.title}", color = StandByColors.TextPrimary, fontWeight = FontWeight.SemiBold)
        TextButton(onClick = onChangeTask) { Text("Trocar tarefa") }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("15 min" to "0.25", "30 min" to "0.5", "1 h" to "1.0", "2 h" to "2.0").forEach { (label, value) ->
                TextButton(onClick = { hours = value }) { Text(label) }
            }
        }
        OutlinedTextField(
            value = hours, onValueChange = { hours = it },
            label = { Text("Horas") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        if (activities.isNotEmpty()) {
            RedmineActivityChipsRow(
                activities = activities,
                selectedActivityId = activityId,
                accent = StandByColors.RedmineAccent,
                onSelect = { activityId = it },
            )
        }
        OutlinedTextField(
            value = comments, onValueChange = { comments = it },
            label = { Text("Observação") }, modifier = Modifier.fillMaxWidth(),
        )
        if (error != null) Text(error, color = StandByColors.TextSecondary)
        val validHours = hours.replace(",", ".").toDoubleOrNull()
        Button(
            enabled = !submitting && validHours != null && validHours > 0,
            onClick = { onSave(hours, comments, activityId) },
        ) { Text(if (submitting) "Salvando…" else "Alocar horas") }
    }
}

private fun formatDailyHours(hours: Double): String =
    String.format(Locale.forLanguageTag("pt-BR"), "%.2f h", hours)
