package com.personalcontrol.center.feature.redmine

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.personalcontrol.center.domain.model.RedmineIssueDetail
import com.personalcontrol.center.integrations.redmine.WorkMovideskTicket
import kotlinx.coroutines.launch

private val movideskLink = Regex(
    """https://atendimento\.demander\.com\.br/Ticket/Edit/(\d+)(?![\w/])""",
    RegexOption.IGNORE_CASE,
)

internal fun parseMovideskTicketId(input: String): Int? {
    val value = input.trim()
    val id = value.removePrefix("#").toIntOrNull()
    if (id != null) return id.takeIf { it > 0 }
    return movideskLink.find(value)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it > 0 }
}

@Composable
internal fun RedmineMcpKeyEditor(viewModel: RedmineDetailViewModel, onSaved: () -> Unit) {
    var key by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(), label = { Text("Chave individual do MCP técnico") },
        enabled = !busy, singleLine = true, visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
    TextButton(enabled = key.isNotBlank() && !busy, onClick = {
        busy = true
        error = null
        scope.launch {
            runCatching { viewModel.saveMcpKey(key.trim()) }
                .onSuccess { key = ""; onSaved() }
                .onFailure { error = "Não foi possível guardar a chave." }
            busy = false
        }
    }) { Text("Salvar chave") }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}

@Composable
internal fun RedmineWorkMovideskDialog(
    viewModel: RedmineDetailViewModel,
    issue: RedmineIssueDetail?,
    defaultProject: Int?,
    defaultVersion: Int?,
) {
    var query by remember(issue?.id) { mutableStateOf(parseMovideskTicketId(issue?.description.orEmpty())?.toString().orEmpty()) }
    var task by remember(issue?.id) { mutableStateOf(issue?.id?.toString().orEmpty()) }
    var ticket by remember { mutableStateOf<WorkMovideskTicket?>(null) }
    var configured by remember { mutableStateOf(false) }
    var loadingKey by remember { mutableStateOf(true) }
    var showSettings by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        configured = viewModel.mcpConfigured()
        loadingKey = false
    }
    if (creating) {
        val source = ticket ?: return
        RedmineWorkTaskDialog(viewModel, null, defaultProject ?: issue?.projectId, defaultVersion, editing = false,
            initialDescription = source.draftDescription(), initialSubject = source.title,
            onCreated = { id ->
                task = id.toString()
                feedback = "Tarefa #$id criada. Confirme o vínculo com o ticket."
                creating = false
            },
            onDismiss = { creating = false })
        return
    }
    val selected = ticket
    val target = task.trim().removePrefix("#").toIntOrNull()?.takeIf { it > 0 }
    AlertDialog(
        onDismissRequest = { if (!busy) viewModel.closeDialog() },
        title = { Text(if (confirming) "Vincular ticket e tarefa" else "Movidesk") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 375.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (confirming && selected != null && target != null) {
                    val current = selected.redmineId?.let { " O vínculo atual com #$it será substituído." }.orEmpty()
                    Text("Vincular o ticket #${selected.id} à tarefa Redmine #$target?$current")
                } else {
                    if (loadingKey) Text("Carregando configuração…")
                    if (!loadingKey && (!configured || showSettings)) {
                        RedmineMcpKeyEditor(viewModel) { configured = true; showSettings = false }
                    }
                    if (configured) {
                        RedmineWorkField("Ticket # ou link do Movidesk", query, {
                            query = it
                            ticket = null
                            feedback = null
                            error = null
                        }, enabled = !busy)
                        Row {
                            TextButton(enabled = !busy, onClick = {
                                val id = parseMovideskTicketId(query)
                                if (id == null) {
                                    error = "Informe o número ou o link de um ticket."
                                    return@TextButton
                                }
                                busy = true
                                error = null
                                feedback = null
                                scope.launch {
                                    viewModel.movideskTicket(id)
                                        .onSuccess { ticket = it }
                                        .onFailure { ticket = null; error = it.message }
                                    busy = false
                                }
                            }) { Text(if (busy) "Consultando…" else "Consultar ticket") }
                            TextButton(enabled = !busy, onClick = { showSettings = !showSettings }) { Text("Alterar chave") }
                        }
                    }
                    if (selected != null) {
                        Text("#${selected.id} · ${selected.title}", style = MaterialTheme.typography.titleMedium)
                        Text(listOfNotNull(selected.status.takeIf(String::isNotBlank), selected.redmineId?.let { "Redmine #$it" }).joinToString(" · "))
                        if (selected.context.isNotBlank()) Text(selected.context)
                        Row {
                            TextButton(onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(selected.url))) }
                            }) { Text("Abrir no Movidesk") }
                            TextButton(enabled = !busy, onClick = { creating = true }) { Text("Criar tarefa com contexto") }
                        }
                        RedmineWorkField("Tarefa Redmine #", task, { task = it }, enabled = !busy)
                        TextButton(enabled = !busy && target != null && selected.redmineId != target, onClick = {
                            error = null
                            confirming = true
                        }) { Text("Vincular à tarefa") }
                    }
                }
                feedback?.let { Text(it) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            if (confirming && selected != null && target != null) {
                TextButton(enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        viewModel.linkMovideskTicket(selected, target)
                            .onSuccess { ticket = it; feedback = "Ticket #${it.id} vinculado à tarefa #$target." }
                            .onFailure { error = it.message }
                        confirming = false
                        busy = false
                    }
                }) { Text(if (busy) "Vinculando…" else "Confirmar vínculo") }
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = { if (confirming) confirming = false else viewModel.closeDialog() }) {
                Text(if (confirming) "Cancelar" else "Fechar")
            }
        },
    )
}
