package com.personalcontrol.center.feature.redmine

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.Schedule
import com.personalcontrol.center.domain.model.RedmineIssueDetail
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
fun RedmineDailyActions(
    hours: Double,
    goal: Double,
    selectedIssueId: Int?,
    issues: List<RedmineIssueDetail>,
    viewModel: RedmineDetailViewModel,
    accent: Color,
    textColor: Color,
    surface: Color,
) {
    var showLink by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            .background(surface, RoundedCornerShape(16.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()) {
            Text("Horas de hoje", color = textColor, fontWeight = FontWeight.SemiBold)
            Text(String.format(Locale.forLanguageTag("pt-BR"), "%.1f h / %.0f h", hours, goal),
                color = accent, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { if (goal > 0) (hours / goal).toFloat().coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth(), color = accent,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { showTimePicker = true }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = accent)
                Text("Apontar", color = textColor)
            }
            TextButton(onClick = viewModel::openCreateIssueDialog, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = accent)
                Text("Adicionar tarefa", color = textColor)
            }
            TextButton(onClick = { showLink = true }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Link, contentDescription = null, tint = accent)
                Text("Vincular tarefas", color = textColor)
            }
        }
    }
    if (showTimePicker) {
        IssuePickerDialog(
            title = "Apontar horas",
            issues = issues,
            onDismiss = { showTimePicker = false },
            onSelect = { id ->
                showTimePicker = false
                viewModel.selectIssue(id)
                viewModel.openTimeDialog()
            },
        )
    }
    if (showLink) {
        var origin by remember(selectedIssueId) { mutableStateOf(selectedIssueId?.toString().orEmpty()) }
        var target by remember { mutableStateOf("") }
        var pickingOrigin by remember { mutableStateOf(false) }
        var pickingTarget by remember { mutableStateOf(false) }
        val originId = origin.toIntOrNull()
        val targetId = target.toIntOrNull()
        AlertDialog(
            onDismissRequest = { showLink = false },
            title = { Text("Vincular tarefas") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Informe os IDs das tarefas que deseja relacionar.")
                    OutlinedTextField(origin, { origin = it.filter(Char::isDigit) },
                        label = { Text("Tarefa de origem") }, singleLine = true)
                    TextButton(onClick = { pickingOrigin = true }) { Text("Escolher origem") }
                    OutlinedTextField(target, { target = it.filter(Char::isDigit) },
                        label = { Text("Tarefa relacionada") }, singleLine = true)
                    TextButton(onClick = { pickingTarget = true }) { Text("Escolher tarefa relacionada") }
                }
            },
            confirmButton = {
                TextButton(enabled = originId != null && targetId != null && originId > 0 && targetId > 0 && originId != targetId,
                    onClick = {
                        if (originId != null && targetId != null) {
                            viewModel.linkIssues(originId, targetId) { showLink = false }
                        }
                    }) { Text("Vincular") }
            },
            dismissButton = { TextButton(onClick = { showLink = false }) { Text("Cancelar") } },
        )
        if (pickingOrigin) {
            IssuePickerDialog(
                title = "Escolher origem", issues = issues,
                onDismiss = { pickingOrigin = false },
                onSelect = { origin = it.toString(); pickingOrigin = false },
            )
        }
        if (pickingTarget) {
            IssuePickerDialog(
                title = "Escolher tarefa relacionada", issues = issues.filter { it.id != originId },
                onDismiss = { pickingTarget = false },
                onSelect = { target = it.toString(); pickingTarget = false },
            )
        }
    }
}

@Composable
private fun IssuePickerDialog(
    title: String,
    issues: List<RedmineIssueDetail>,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val matches = remember(issues, query) {
        issues.filter {
            query.isBlank() || it.id.toString().contains(query.trim().removePrefix("#")) ||
                it.subject.contains(query.trim(), ignoreCase = true)
        }.take(50)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    label = { Text("Buscar por ID ou título") }, singleLine = true,
                )
                if (matches.isEmpty()) Text("Nenhuma tarefa encontrada.")
                Column(
                    modifier = Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    matches.forEach { issue ->
                        Text(
                            "#${issue.id} · ${issue.subject}",
                            modifier = Modifier.fillMaxWidth().clickable { onSelect(issue.id) }.padding(10.dp),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}
