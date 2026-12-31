package com.personalcontrol.center.feature.redmine

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalcontrol.center.core.design.*
import com.personalcontrol.center.core.datastore.AppThemeStyle
import com.personalcontrol.center.domain.model.RedmineIssueDetail
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal val RedmineBg = Color(0xFF11171B)
internal val RedminePanel = Color(0xFF1A2024)
internal val RedmineInset = Color(0xFF1D2327)
internal val RedmineMuted = Color(0xFFC1CEBD)
internal val RedmineBlue = Color(0xFF80D4FF)
internal val RedmineGreen = Color(0xFF45DF77)
internal val RedmineGold = Color(0xFFFFBC58)

@Composable
internal fun RedmineReferencePanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().background(RedminePanel, RoundedCornerShape(16.dp))
        .padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
internal fun RedmineReferenceHeader(onBack: () -> Unit, backLabel: String = "Redmine", showClock: Boolean = true, middle: @Composable RowScope.() -> Unit = {}) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IndustrialPillButton(backLabel, onBack, icon = Icons.AutoMirrored.Rounded.ArrowBack)
        if (showClock) {
            Text(SimpleDateFormat("HH:mm", Locale("pt", "BR")).format(Date(now)), color = Color(0xFFE0E6ED), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(SimpleDateFormat("EEE, d MMM", Locale.forLanguageTag("pt-BR")).format(Date(now)).replace("..", "."), color = RedmineMuted, fontSize = 13.sp)
        }
        Spacer(Modifier.weight(1f))
        middle()
    }
}

@Composable
internal fun RedmineReferenceDetail(state: RedmineDetailUiState, issue: RedmineIssueDetail, viewModel: RedmineDetailViewModel, onBack: () -> Unit) {
    LaunchedEffect(issue.id) { viewModel.loadStatuses() }
    val mesa = LocalAppThemeStyle.current == AppThemeStyle.MESA
    val timer = state.activeTimer?.takeIf { it.issueId == issue.id }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(timer) {
        while (timer != null) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    MesaOptionalFrame(MesaDestination.REDMINE) {
    Column(Modifier.fillMaxSize().background(if (mesa) Color.Black else RedmineBg).padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RedmineReferenceHeader(onBack, showClock = !mesa) {
            Text("#${issue.id}  ${issue.projectName}", color = RedmineBlue, fontSize = 15.sp, modifier = Modifier.background(RedminePanel, RoundedCornerShape(24.dp)).padding(10.dp))
            IndustrialPillButton("Registrar horas", viewModel::openTimeDialog, icon = Icons.Rounded.Schedule, active = true, accentColor = RedmineGold)
        }
        Row(Modifier.fillMaxWidth().background(RedminePanel, RoundedCornerShape(16.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("SITUAÇÃO", color = RedmineMuted, fontSize = 13.sp)
            val statuses = state.availableStatuses.take(3).ifEmpty { listOf(issue.statusId to issue.statusName) }
            statuses.forEach { (id, name) ->
                IndustrialPillButton(name, { if (id != issue.statusId) viewModel.submitStatusUpdate(issue.id, id, name, "") },
                    active = id == issue.statusId, accentColor = RedmineGreen)
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(if (timer != null) "Cronômetro ativo" else "Cronômetro", color = RedmineGreen, fontSize = 13.sp)
                val seconds = if (timer == null) 0L else ((now - timer.startedMs) / 1000).coerceAtLeast(0)
                Text("%02d:%02d:%02d".format(Locale.US, seconds / 3600, seconds / 60 % 60, seconds % 60), color = Color.White, fontWeight = FontWeight.Bold)
            }
            IndustrialPillButton(if (timer != null) "Pausar" else "Iniciar", { viewModel.toggleTimer(issue) },
                icon = if (timer != null) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, primary = true, accentColor = RedmineGreen)
        }
        Column(Modifier.fillMaxWidth().weight(1f).background(RedminePanel, RoundedCornerShape(16.dp))
            .verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(issue.priorityName, color = Color(0xFFFFB1A9), modifier = Modifier.background(Color(0xFF581C22), RoundedCornerShape(8.dp)).padding(7.dp))
                Text(issue.versionName ?: "Sem sprint", color = RedmineMuted, modifier = Modifier.weight(1f))
                Text("${issue.spentHours ?: 0.0}h / ${issue.estimatedHours ?: 0.0}h", color = RedmineGold)
            }
            Text(issue.subject, color = Color(0xFFE0E6ED), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            val lines = issue.description.lines()
            val heading = lines.indexOfFirst { it.contains("critério de aceite", true) || it.contains("criterios de aceite", true) || it.contains("acceptance criteria", true) }
            val description = (if (heading >= 0) lines.take(heading) else lines).joinToString("\n").trim()
            Column(Modifier.fillMaxWidth().background(RedmineInset, RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("DESCRIÇÃO", color = RedmineMuted, fontSize = 13.sp)
                Text(description.ifBlank { "Sem descrição registrada." }, color = Color(0xFFE0E6ED), fontSize = 15.sp)
            }
            if (heading >= 0) {
                Text("CRITÉRIOS DE ACEITE", color = RedmineMuted, fontSize = 13.sp)
                val afterHeading = lines.drop(heading + 1)
                val criteriaLines = afterHeading.takeWhile {
                    it.isBlank() || it.trimStart().startsWith("- ") || it.trimStart().startsWith("* ") ||
                        it.trimStart().startsWith("[") || it.trimStart().startsWith("☐") || it.trimStart().startsWith("☑")
                }
                criteriaLines.filter { it.isNotBlank() }.forEach { line ->
                    val checked = line.contains("[x]", true) || line.contains("☑")
                    Text("${if (checked) "☑" else "☐"}   ${line.trim().removePrefix("- ").removePrefix("* ").replace(Regex("^[\\[][^\\]]*[\\]]\\s*"), "")}",
                        color = if (checked) RedmineGreen else Color(0xFFE0E6ED),
                        modifier = Modifier.fillMaxWidth().background(RedmineInset, RoundedCornerShape(8.dp)).padding(9.dp))
                }
                val remaining = afterHeading.drop(criteriaLines.size).joinToString("\n").trim()
                if (remaining.isNotEmpty()) Text(remaining, color = Color(0xFFE0E6ED), fontSize = 15.sp)
            }
            if (issue.subtasks.isNotEmpty()) {
                Text("SUBTAREFAS", color = RedmineMuted)
                issue.subtasks.forEach { sub ->
                    androidx.compose.material3.TextButton(onClick = { viewModel.openRelatedIssue(sub.id) }) { Text("#${sub.id} · ${sub.subject}", color = RedmineBlue) }
                }
            }
            if (issue.customFields.isNotEmpty()) {
                Text("CAMPOS PERSONALIZADOS", color = RedmineMuted)
                issue.customFields.forEach { Text("${it.name}: ${it.value}", color = Color.White) }
            }
            if (issue.relations.isNotEmpty()) {
                Text("RELACIONADAS", color = RedmineMuted)
                issue.relations.forEach { relation ->
                    androidx.compose.material3.TextButton(onClick = { viewModel.openRelatedIssue(relation.relatedIssueId) }) {
                        Text("${relation.label} #${relation.relatedIssueId}", color = RedmineBlue)
                    }
                }
            }
            if (issue.attachments.isNotEmpty()) {
                Text("ANEXOS", color = RedmineMuted)
                issue.attachments.forEach { attachment ->
                    androidx.compose.material3.TextButton(onClick = { viewModel.openAttachment(attachment) }) {
                        Text(attachment.filename, color = RedmineBlue)
                    }
                }
            }
            if (issue.journals.isNotEmpty()) {
                Text("HISTÓRICO", color = RedmineMuted)
                issue.journals.forEach { Text("${it.author}: ${it.notes}", color = Color.White) }
            }
            if (!mesa) RedmineReferenceActions(issue, viewModel, false)
        }
        if (mesa) RedmineReferenceActions(issue, viewModel, true)
    }
    }
}

@Composable
private fun RedmineReferenceActions(issue: RedmineIssueDetail, viewModel: RedmineDetailViewModel, mesa: Boolean) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IndustrialPillButton("Status", viewModel::openStatusDialog, large = true)
        IndustrialPillButton("Editar e anexar", viewModel::openEditIssue, large = true)
        IndustrialPillButton("Mover ou copiar", viewModel::openTransferIssue, large = true)
        IndustrialPillButton("Movidesk", viewModel::openMovidesk, large = true)
        IndustrialPillButton("Histórico de horas", viewModel::openTimeHistory, large = true)
        IndustrialPillButton("Comentar", viewModel::openCommentDialog, large = true)
        IndustrialPillButton("Atribuir", { viewModel.openReassignDialog(issue.projectId) }, large = true)
        if (mesa) {
            IndustrialPillButton("Progresso ${issue.doneRatio}%", viewModel::openDoneRatioDialog, large = true)
            IndustrialPillButton("Subtarefa", viewModel::openCreateIssueDialog, large = true)
        }
        IndustrialPillButton("IA", viewModel::openAiAnalyzeDialog, large = true)
        issue.issueUrl?.takeIf { it.startsWith("https://") || it.startsWith("http://") }?.let { url ->
            IndustrialPillButton("Abrir no Redmine", {
                runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
            }, large = true)
        }
    }
}
