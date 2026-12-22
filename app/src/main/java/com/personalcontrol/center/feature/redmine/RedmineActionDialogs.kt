package com.personalcontrol.center.feature.redmine

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import com.personalcontrol.center.core.datastore.AppThemeStyle
import com.personalcontrol.center.core.design.AiAuraTheme
import com.personalcontrol.center.core.design.IndustrialColors
import com.personalcontrol.center.core.design.LocalAppThemeStyle
import com.personalcontrol.center.core.design.StandByColors
import com.personalcontrol.center.core.design.StandByFilterPill
import com.personalcontrol.center.core.design.StandByTypography
import com.personalcontrol.center.domain.model.RedmineAttachment
import com.personalcontrol.center.domain.model.RedmineIssueDetail
import com.personalcontrol.center.domain.model.RedmineTimeActivity
import com.personalcontrol.center.integrations.redmine.RedmineSprintResolver
import com.personalcontrol.center.integrations.redmine.RedmineVersionDto
import kotlin.math.roundToInt

enum class RedmineAiAnalysisMode(val label: String, val subtitle: String) {
    SUMMARY("Resumir histórico", "Entenda rapidamente contexto e comentários"),
    CHECKLIST("Checklist técnico / testes", "Passos de implementação e cenários de QA"),
    UPDATE_DRAFT("Redigir atualização", "Texto pronto para comentar no Redmine"),
}

object RedmineAiPromptBuilder {
    fun build(issue: RedmineIssueDetail, mode: RedmineAiAnalysisMode): String {
        val header = buildString {
            appendLine("Tarefa Redmine #${issue.id} (${issue.projectName})")
            appendLine("Título: ${issue.subject}")
            appendLine("Status: ${issue.statusName} | Prioridade: ${issue.priorityName} | Progresso: ${issue.doneRatio}%")
            if (!issue.assignedToName.isNullOrBlank()) appendLine("Responsável: ${issue.assignedToName}")
            if (issue.description.isNotBlank()) {
                appendLine()
                appendLine("Descrição:")
                appendLine(issue.description.take(1_200))
            }
            if (issue.subtasks.isNotEmpty()) {
                appendLine()
                appendLine("Subtarefas:")
                issue.subtasks.take(8).forEach { appendLine("- #${it.id} ${it.subject}") }
            }
            if (issue.journals.isNotEmpty()) {
                appendLine()
                appendLine("Últimos comentários:")
                issue.journals.takeLast(6).forEach { j ->
                    appendLine("- ${j.author}: ${j.notes.take(400)}")
                }
            }
        }
        val instruction = when (mode) {
            RedmineAiAnalysisMode.SUMMARY ->
                "Resuma de forma direta o estado atual desta tarefa, o que já foi discutido e o próximo passo mais importante:"
            RedmineAiAnalysisMode.CHECKLIST ->
                "Gere um checklist técnico objetivo de desenvolvimento e cenários essenciais de teste/QA para concluir esta tarefa:"
            RedmineAiAnalysisMode.UPDATE_DRAFT ->
                "Escreva um comentário curto, claro e profissional pronto para colar no Redmine atualizando o progresso desta tarefa:"
        }
        return "$instruction\n\n$header".trim()
    }
}

private fun buildSpeechIntent(prompt: String): Intent =
    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
        putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
    }

@Composable
private fun dialogSurfaceColor(): Color =
    if (LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED) IndustrialColors.Surface else StandByColors.SurfacePrimary

@Composable
private fun dialogAccentColor(): Color =
    if (LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED) IndustrialColors.Orange else StandByColors.RedmineAccent

@Composable
fun RedmineActivityChipsRow(
    activities: List<RedmineTimeActivity>,
    selectedActivityId: Int?,
    accent: Color,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (activities.isEmpty()) return
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        activities.forEach { activity ->
            StandByFilterPill(
                label = activity.name,
                selected = selectedActivityId == activity.id,
                accentColor = accent,
                onClick = { onSelect(activity.id) },
            )
        }
    }
}

@Composable
fun RedmineSprintPickerDialog(
    sprints: List<RedmineVersionDto>,
    selectedVersionId: Int?,
    onSelectVersion: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = dialogAccentColor()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogSurfaceColor(),
        title = { Text("Selecionar sprint", style = StandByTypography.titleMedium) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SprintOptionRow(
                    title = "Automática (sprint atual)",
                    subtitle = "Detectada pela data ativa",
                    selected = selectedVersionId == null,
                    accent = accent,
                    onClick = { onSelectVersion(null) },
                )
                sprints.forEach { sprint ->
                    val short = RedmineSprintResolver.shortSprintLabel(sprint.name) ?: sprint.name
                    val days = RedmineSprintResolver.daysRemaining(sprint.dueDate)
                    val subtitle = buildString {
                        append(sprint.name)
                        if (days != null) append(" · ${if (days >= 0) "${days}d" else "${-days}d atrás"}")
                    }
                    SprintOptionRow(
                        title = short,
                        subtitle = subtitle,
                        selected = selectedVersionId == sprint.id,
                        accent = accent,
                        onClick = { onSelectVersion(sprint.id) },
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fechar", color = StandByColors.TextSecondary) }
        },
    )
}

@Composable
private fun SprintOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.copy(alpha = 0.16f) else StandByColors.SurfaceSecondary)
            .border(
                BorderStroke(0.8.dp, if (selected) accent else StandByColors.BorderSubtle),
                RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) accent else StandByColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            fontSize = 10.sp,
            color = StandByColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun RedmineCommentDialog(
    issueId: Int,
    onConfirm: (notes: String, isPrivate: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = dialogAccentColor()
    var notes by remember { mutableStateOf("") }
    var isPrivate by remember { mutableStateOf(false) }
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                notes = if (notes.isBlank()) spoken else "$notes $spoken"
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogSurfaceColor(),
        title = { Text("Comentar na #$issueId", style = StandByTypography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Comentário") },
                    minLines = 3,
                    maxLines = 5,
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                runCatching { voiceLauncher.launch(buildSpeechIntent("Dite o comentário...")) }
                            },
                        ) {
                            Icon(Icons.Rounded.Mic, contentDescription = "Ditar", tint = accent)
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = StandByColors.BorderSubtle,
                        focusedTextColor = StandByColors.TextPrimary,
                        unfocusedTextColor = StandByColors.TextPrimary,
                    ),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { isPrivate = !isPrivate },
                ) {
                    Checkbox(
                        checked = isPrivate,
                        onCheckedChange = { isPrivate = it },
                        colors = CheckboxDefaults.colors(checkedColor = accent),
                    )
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = StandByColors.TextSecondary, modifier = Modifier.size(14.dp))
                    Text(
                        text = " Nota privada",
                        fontSize = 12.sp,
                        color = StandByColors.TextPrimary,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = notes.isNotBlank(),
                onClick = { onConfirm(notes, isPrivate) },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
            ) { Text("Enviar", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = StandByColors.TextSecondary) }
        },
    )
}

@Composable
fun RedmineDoneRatioDialog(
    issue: RedmineIssueDetail,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = dialogAccentColor()
    var sliderValue by remember(issue.id) { mutableFloatStateOf(issue.doneRatio.toFloat().coerceIn(0f, 100f)) }
    val snapped = ((sliderValue / 10f).roundToInt() * 10).coerceIn(0, 100)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogSurfaceColor(),
        title = { Text("Progresso #${issue.id}", style = StandByTypography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "$snapped% concluído",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
                Slider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    valueRange = 0f..100f,
                    steps = 9,
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = StandByColors.SurfaceElevated,
                    ),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(20, 50, 80, 100).forEach { pct ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (snapped == pct) accent.copy(alpha = 0.2f) else StandByColors.SurfaceSecondary)
                                .border(BorderStroke(0.8.dp, if (snapped == pct) accent else StandByColors.BorderSubtle), RoundedCornerShape(8.dp))
                                .clickable { sliderValue = pct.toFloat() }
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("$pct%", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (snapped == pct) accent else StandByColors.TextPrimary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(snapped) },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
            ) { Text("Salvar", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = StandByColors.TextSecondary) }
        },
    )
}

@Composable
fun RedmineReassignDialog(
    issue: RedmineIssueDetail,
    members: List<Pair<Int, String>>,
    isLoading: Boolean,
    onConfirm: (userId: Int?, userName: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = dialogAccentColor()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogSurfaceColor(),
        title = { Text("Atribuir tarefa #${issue.id}", style = StandByTypography.titleMedium) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (isLoading && members.isEmpty()) {
                    Text("Carregando membros do projeto…", style = StandByTypography.bodySmall)
                } else if (members.isEmpty()) {
                    Text("Não foi possível listar membros deste projeto.", style = StandByTypography.bodySmall)
                } else {
                    members.forEach { (id, name) ->
                        val selected = issue.assignedToName == name
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (selected) accent.copy(alpha = 0.16f) else StandByColors.SurfaceSecondary)
                                .border(BorderStroke(0.7.dp, if (selected) accent else StandByColors.BorderSubtle), RoundedCornerShape(9.dp))
                                .clickable { onConfirm(id, name) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = name,
                                fontSize = 12.sp,
                                color = if (selected) accent else StandByColors.TextPrimary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fechar", color = StandByColors.TextSecondary) }
        },
    )
}

@Composable
fun RedmineCreateIssueDialog(
    projectName: String,
    parentIssue: RedmineIssueDetail?,
    onConfirm: (subject: String, description: String, asSubtask: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = dialogAccentColor()
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var asSubtask by remember(parentIssue?.id) { mutableStateOf(parentIssue != null) }
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) subject = spoken
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogSurfaceColor(),
        title = {
            Text(
                text = if (asSubtask && parentIssue != null) "Nova subtarefa (#${parentIssue.id})" else "Nova tarefa ($projectName)",
                style = StandByTypography.titleMedium,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Título") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                runCatching { voiceLauncher.launch(buildSpeechIntent("Título da tarefa...")) }
                            },
                        ) {
                            Icon(Icons.Rounded.Mic, contentDescription = "Ditar", tint = accent)
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = StandByColors.BorderSubtle,
                        focusedTextColor = StandByColors.TextPrimary,
                        unfocusedTextColor = StandByColors.TextPrimary,
                    ),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descrição (opcional)") },
                    minLines = 2,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = StandByColors.BorderSubtle,
                        focusedTextColor = StandByColors.TextPrimary,
                        unfocusedTextColor = StandByColors.TextPrimary,
                    ),
                )
                if (parentIssue != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { asSubtask = !asSubtask },
                    ) {
                        Checkbox(
                            checked = asSubtask,
                            onCheckedChange = { asSubtask = it },
                            colors = CheckboxDefaults.colors(checkedColor = accent),
                        )
                        Text(
                            text = "Vincular como subtarefa de #${parentIssue.id}",
                            fontSize = 11.5.sp,
                            color = StandByColors.TextPrimary,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = subject.isNotBlank(),
                onClick = { onConfirm(subject, description, asSubtask) },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
            ) { Text("Criar", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = StandByColors.TextSecondary) }
        },
    )
}

@Composable
fun RedmineAiAnalyzeDialog(
    issue: RedmineIssueDetail,
    onSendToChatGpt: (String) -> Unit,
    onSendToMuse: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var useMuse by remember { mutableStateOf(false) }
    val targetColor = if (useMuse) AiAuraTheme.META_AI.accent else AiAuraTheme.CHATGPT.accent

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogSurfaceColor(),
        title = { Text("Analisar #${issue.id} com IA", style = StandByTypography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(false to "ChatGPT", true to "Muse").forEach { (isMuse, label) ->
                        val selected = useMuse == isMuse
                        val color = if (isMuse) AiAuraTheme.META_AI.accent else AiAuraTheme.CHATGPT.accent
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (selected) color.copy(alpha = 0.2f) else StandByColors.SurfaceSecondary)
                                .border(BorderStroke(1.dp, if (selected) color else StandByColors.BorderSubtle), RoundedCornerShape(9.dp))
                                .clickable { useMuse = isMuse }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) color else StandByColors.TextSecondary,
                            )
                        }
                    }
                }
                RedmineAiAnalysisMode.entries.forEach { mode ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(StandByColors.SurfaceSecondary)
                            .border(BorderStroke(0.8.dp, targetColor.copy(alpha = 0.4f)), RoundedCornerShape(10.dp))
                            .clickable {
                                val prompt = RedmineAiPromptBuilder.build(issue, mode)
                                if (useMuse) onSendToMuse(prompt) else onSendToChatGpt(prompt)
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(mode.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StandByColors.TextPrimary)
                        Text(mode.subtitle, fontSize = 10.sp, color = StandByColors.TextSecondary)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fechar", color = StandByColors.TextSecondary) }
        },
    )
}

@Composable
fun RedmineAttachmentViewerDialog(
    attachment: RedmineAttachment,
    apiKey: String?,
    onOpenInBrowser: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val isImage = attachment.contentType?.startsWith("image/", ignoreCase = true) == true ||
        attachment.filename.lowercase().let {
            it.endsWith(".png") || it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".webp")
        }
    val model = remember(attachment.contentUrl, apiKey) {
        ImageRequest.Builder(context)
            .data(attachment.contentUrl)
            .apply {
                if (!apiKey.isNullOrBlank()) {
                    httpHeaders(NetworkHeaders.Builder().set("X-Redmine-API-Key", apiKey).build())
                }
            }
            .build()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogSurfaceColor(),
        title = {
            Text(
                text = attachment.filename,
                style = StandByTypography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            if (isImage) {
                AsyncImage(
                    model = model,
                    contentDescription = attachment.filename,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black),
                )
            } else {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Arquivo (${attachment.contentType ?: "desconhecido"}). Toque em Abrir para baixar no navegador.",
                    style = StandByTypography.bodySmall,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenInBrowser,
                colors = ButtonDefaults.buttonColors(containerColor = dialogAccentColor(), contentColor = Color.Black),
            ) { Text("Abrir", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fechar", color = StandByColors.TextSecondary) }
        },
    )
}
