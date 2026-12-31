package com.personalcontrol.center.feature.redmine

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.ui.zIndex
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.Comment
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalcontrol.center.core.design.MesaColors
import com.personalcontrol.center.core.design.MesaFrame
import com.personalcontrol.center.core.design.MesaDestination
import com.personalcontrol.center.core.design.IndustrialColors
import com.personalcontrol.center.core.design.IndustrialDetailHeader
import com.personalcontrol.center.core.design.IndustrialPillButton
import com.personalcontrol.center.core.design.IndustrialScreenFrame
import com.personalcontrol.center.core.design.IndustrialSurfaceCard
import com.personalcontrol.center.core.design.IndustrialTypography
import com.personalcontrol.center.domain.model.RedmineIssueDetail
import com.personalcontrol.center.integrations.redmine.RedmineSprintResolver
import java.util.Locale

@Composable
fun IndustrialRedmineContent(
    state: RedmineDetailUiState,
    nowMs: Long,
    viewModel: RedmineDetailViewModel,
    onBack: () -> Unit,
    onOpenAllTasks: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDailyHours: () -> Unit,
    mesa: Boolean = false,
) {
    state.selectedIssue?.let { issue ->
        RedmineReferenceDetail(state, issue, viewModel, onBack)
        return
    }
    val colors = redmineColors(mesa)
    val context = LocalContext.current
    val shortSprint = remember(state.sprintName) { RedmineSprintResolver.shortSprintLabel(state.sprintName) }
    val daysLeft = remember(state.sprintDueDate) { RedmineSprintResolver.daysRemaining(state.sprintDueDate) }
    val totalSprint = state.allIssues.count { it.isAssignedToMe }.coerceAtLeast(1) + state.sprintClosedCount
    val sprintPct = if (totalSprint > 0) ((state.sprintClosedCount * 100f) / totalSprint).toInt().coerceIn(0, 100) else 0
    val loggedTodayText = remember(state.loggedTodayHours, state.dailyHoursGoal) {
        String.format(Locale.US, "%.1fh/%.0fh", state.loggedTodayHours, state.dailyHoursGoal)
    }
    val headerTitle = buildString {
        append("REDMINE · ${shortSprint?.uppercase() ?: "TAREFAS"}")
        if (daysLeft != null) append(" · ${if (daysLeft >= 0) "${daysLeft}D" else "VENC."}")
    }

    RedminePanelFrame(mesa) {
        IndustrialDetailHeader(
            onBack = onBack,
            leadingIcon = Icons.AutoMirrored.Rounded.Assignment,
            leadingIconTint = colors.Orange,
            title = headerTitle,
            trailing = {
                if (state.selectedIssue != null) {
                    IndustrialPillButton(
                        label = "Tarefas ${state.filteredIssues.size}",
                        icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                        active = true,
                        onClick = onOpenAllTasks,
                    )
                }
                IndustrialPillButton(
                    label = loggedTodayText,
                    icon = Icons.Rounded.Schedule,
                    active = state.loggedTodayHours >= state.dailyHoursGoal,
                    accentColor = if (state.loggedTodayHours >= state.dailyHoursGoal) colors.Green else colors.Gold,
                    onClick = onOpenDailyHours,
                )
                IndustrialPillButton(
                    label = shortSprint ?: "Sprint",
                    onClick = viewModel::openSprintPicker,
                )
                IndustrialPillButton(
                    label = "Consultar",
                    icon = Icons.Rounded.Search,
                    onClick = viewModel::openWorkBoard,
                )
                IndustrialPillButton(
                    label = "Nova",
                    icon = Icons.Rounded.Add,
                    primary = true,
                    onClick = viewModel::openCreateIssueDialog,
                )
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(colors.PillBg)
                        .border(BorderStroke(1.dp, colors.ScreenBorder), CircleShape)
                        .clickable(onClick = viewModel::refreshAll),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Atualizar",
                        tint = colors.TextMuted,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(colors.PillBg)
                        .border(BorderStroke(1.dp, colors.ScreenBorder), CircleShape)
                        .clickable(onClick = onOpenSettings),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Configurar",
                        tint = colors.TextMuted,
                        modifier = Modifier.size(13.dp),
                    )
                }
            },
        )

        LinearProgressIndicator(
            progress = { (sprintPct / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp)
                .height(2.5.dp)
                .clip(CircleShape),
            color = colors.Orange,
            trackColor = colors.Track,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )

        AnimatedVisibility(visible = state.feedbackMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.SurfaceActive)
                    .border(BorderStroke(1.dp, colors.Orange), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = state.feedbackMessage.orEmpty(),
                    style = IndustrialTypography.bodySm.copy(color = colors.TextPrimary),
                )
            }
        }

        // Full-width All Tasks (with tabs) when no task is selected; full-width Detail otherwise
        val issue: RedmineIssueDetail? = state.selectedIssue
        if (issue == null) {
            RedmineAllTasksView(
                state = state,
                nowMs = nowMs,
                isIndustrial = true,
                viewModel = viewModel,
                onSelectIssue = viewModel::selectIssue,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            // DETAIL PANEL (full width)
            IndustrialSurfaceCard(
                modifier = Modifier
                    .fillMaxSize(),
                contentPadding = 14.dp,
            ) {
                if (true) {
                    // Cabeçalho e descrição rolam juntos; só rodapé e botões (abaixo) ficam fixos.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("SITUAÇÃO", style = IndustrialTypography.monoSm.copy(color = colors.TextMuted))
                            state.availableStatuses.take(3).forEach { (statusId, statusName) ->
                                IndustrialPillButton(
                                    label = statusName,
                                    primary = statusName.equals(issue.statusName, ignoreCase = true),
                                    onClick = {
                                        if (!statusName.equals(issue.statusName, ignoreCase = true)) {
                                            viewModel.submitStatusUpdate(issue.id, statusId, statusName, "")
                                        }
                                    },
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            IndustrialPillButton(label = "Registrar horas", icon = Icons.Rounded.Schedule, large = true, onClick = viewModel::openTimeDialog)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${issue.projectName} · Tarefa #${issue.id}",
                                    style = IndustrialTypography.monoSm.copy(
                                        fontSize = 17.sp,
                                        lineHeight = 21.sp,
                                        color = colors.Orange,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = issue.subject,
                                    style = IndustrialTypography.headlineMd.copy(fontSize = 24.sp, lineHeight = 29.sp),
                                )
                                Text(
                                    text = "${issue.versionName ?: "Sem sprint"} · ${issue.statusName}",
                                    style = IndustrialTypography.bodySm.copy(fontSize = 16.sp, color = colors.TextMuted),
                                )
                            }
                            Spacer(modifier = Modifier.size(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(colors.PillBg)
                                        .border(BorderStroke(1.dp, colors.Orange), RoundedCornerShape(999.dp))
                                        .clickable(onClick = viewModel::openDoneRatioDialog)
                                        .padding(horizontal = 11.dp, vertical = 5.dp),
                                ) {
                                    Text(
                                        text = "${issue.doneRatio}%",
                                        style = IndustrialTypography.monoSm.copy(
                                            fontSize = 16.sp,
                                            lineHeight = 19.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.Orange,
                                        ),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(colors.Orange)
                                        .padding(horizontal = 13.dp, vertical = 5.dp),
                                ) {
                                    Text(
                                        text = issue.priorityName,
                                        style = IndustrialTypography.labelSm.copy(
                                            fontSize = 16.sp,
                                            lineHeight = 19.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.BgPure,
                                        ),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        Text(
                            text = "DESCRIÇÃO DA TAREFA",
                            style = IndustrialTypography.monoSm.copy(
                                fontSize = 16.sp,
                                lineHeight = 19.sp,
                                color = colors.TextMuted,
                                letterSpacing = 0.7.sp,
                            ),
                        )
                        Text(
                            text = issue.description.ifBlank { "Sem descrição registrada." },
                            style = IndustrialTypography.bodyMd.copy(
                                fontSize = 18.sp,
                                lineHeight = 25.sp,
                                color = colors.TextPrimary,
                            ),
                        )
                        if (issue.customFields.isNotEmpty()) {
                            Text(
                                text = "CAMPOS PERSONALIZADOS",
                                style = IndustrialTypography.monoSm.copy(fontSize = 16.sp, lineHeight = 19.sp, color = colors.Blue),
                            )
                            issue.customFields.forEach { cf ->
                                Text(text = "${cf.name}: ${cf.value}", style = IndustrialTypography.bodySm.copy(fontSize = 16.sp, lineHeight = 22.sp))
                            }
                        }
                        val descriptionCriteria = issue.description.lines().let { lines ->
                            val headingIndex = lines.indexOfFirst { line ->
                                line.contains("critério de aceite", ignoreCase = true) ||
                                    line.contains("criterios de aceite", ignoreCase = true) ||
                                    line.contains("acceptance criteria", ignoreCase = true)
                            }
                            if (headingIndex < 0) emptyList() else lines.drop(headingIndex + 1)
                                .takeWhile { it.isBlank() || it.trimStart().startsWith("- ") || it.trimStart().startsWith("* ") || it.trimStart().startsWith("[ ") || it.trimStart().startsWith("[x]", true) || it.trimStart().startsWith("☐") || it.trimStart().startsWith("☑") }
                                .map { it.trim() }.filter { it.isNotBlank() }
                        }
                        val criteria = issue.customFields.filter { field ->
                            field.name.contains("critério", ignoreCase = true) || field.name.contains("aceite", ignoreCase = true)
                        }
                        if (criteria.isNotEmpty() || descriptionCriteria.isNotEmpty()) {
                            Text("CRITÉRIOS DE ACEITE", style = IndustrialTypography.monoSm.copy(fontSize = 16.sp, lineHeight = 19.sp, color = colors.Green))
                            criteria.forEach { field ->
                                Text("☐  ${field.name}: ${field.value}", style = IndustrialTypography.bodySm.copy(fontSize = 16.sp, lineHeight = 22.sp))
                            }
                            descriptionCriteria.forEach { criterion ->
                                val checked = criterion.startsWith("[x]", true) || criterion.startsWith("☑")
                                Text("${if (checked) "☑" else "☐"}  ${criterion.removePrefix("- ").removePrefix("* ").removePrefix("[ ] ").removePrefix("[x] ").removePrefix("☐ ").removePrefix("☑ ")}", style = IndustrialTypography.bodySm.copy(fontSize = 16.sp, lineHeight = 22.sp, color = if (checked) colors.Green else colors.TextPrimary))
                            }
                        }
                        if (issue.subtasks.isNotEmpty()) {
                            Text(
                                text = "SUBTAREFAS (${issue.subtasks.size})",
                                style = IndustrialTypography.monoSm.copy(fontSize = 16.sp, lineHeight = 19.sp, color = colors.Gold),
                            )
                            issue.subtasks.forEach { sub ->
                                Text(
                                    text = "• #${sub.id} ${sub.subject}",
                                    style = IndustrialTypography.bodySm.copy(fontSize = 16.sp, lineHeight = 22.sp),
                                    modifier = Modifier.clickable { viewModel.openRelatedIssue(sub.id) },
                                )
                            }
                        }
                        if (issue.relations.isNotEmpty()) {
                            Text(
                                text = "RELACIONADAS (${issue.relations.size})",
                                style = IndustrialTypography.monoSm.copy(fontSize = 16.sp, lineHeight = 19.sp, color = colors.Green),
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                issue.relations.forEach { rel ->
                                    IndustrialPillButton(
                                        label = "${rel.label} #${rel.relatedIssueId}",
                                        icon = Icons.Rounded.Link,
                                        large = true,
                                        onClick = { viewModel.openRelatedIssue(rel.relatedIssueId) },
                                    )
                                }
                            }
                        }
                        if (issue.attachments.isNotEmpty()) {
                            Text(
                                text = "ANEXOS (${issue.attachments.size})",
                                style = IndustrialTypography.monoSm.copy(fontSize = 16.sp, lineHeight = 19.sp, color = colors.Gold),
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                issue.attachments.forEach { att ->
                                    IndustrialPillButton(
                                        label = att.filename.take(18),
                                        icon = Icons.Rounded.AttachFile,
                                        large = true,
                                        onClick = { viewModel.openAttachment(att) },
                                    )
                                }
                            }
                        }
                        if (issue.journals.isNotEmpty()) {
                            Text(
                                text = "HISTÓRICO (${issue.journals.size})",
                                style = IndustrialTypography.monoSm.copy(fontSize = 16.sp, lineHeight = 19.sp, color = colors.Orange),
                            )
                            issue.journals.take(8).forEach { j ->
                                Text(
                                    text = "${j.author}: ${j.notes}",
                                    style = IndustrialTypography.bodySm.copy(fontSize = 16.sp, lineHeight = 22.sp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(thickness = 1.dp, color = colors.ScreenBorder)
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${issue.estimatedHours?.let { "${it}h" } ?: "0h"} est  ·  ${issue.spentHours?.let { "${it}h" } ?: "0h"} reg",
                            style = IndustrialTypography.monoSm.copy(
                                fontSize = 17.sp,
                                lineHeight = 20.sp,
                                color = colors.Gold,
                            ),
                        )
                        Text(
                            text = "@${issue.assignedToName ?: "sem responsável"}",
                            style = IndustrialTypography.monoSm.copy(
                                fontSize = 17.sp,
                                lineHeight = 20.sp,
                                color = colors.Blue,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { viewModel.openReassignDialog(issue.projectId) },
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val timerHere = state.activeTimer?.takeIf { it.issueId == issue.id }
                        val timerNow = rememberTimerNowMs(active = timerHere != null)
                        IndustrialPillButton(
                            label = if (timerHere != null) {
                                "Parar ${RedmineTimerMath.formatElapsed(timerNow - timerHere.startedMs)}"
                            } else {
                                "Iniciar"
                            },
                            icon = if (timerHere != null) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            primary = timerHere != null,
                            large = true,
                            onClick = { viewModel.toggleTimer(issue) },
                        )
                        IndustrialPillButton(
                            label = "Alocar hora",
                            icon = Icons.Rounded.Schedule,
                            primary = timerHere == null,
                            large = true,
                            onClick = viewModel::openTimeDialog,
                        )
                        IndustrialPillButton(label = "Status", large = true, onClick = viewModel::openStatusDialog)
                        IndustrialPillButton(
                            label = "Comentar",
                            icon = Icons.AutoMirrored.Rounded.Comment,
                            large = true,
                            onClick = viewModel::openCommentDialog,
                        )
                        IndustrialPillButton(
                            label = "Atribuir",
                            icon = Icons.Rounded.Person,
                            large = true,
                            onClick = { viewModel.openReassignDialog(issue.projectId) },
                        )
                        IndustrialPillButton(
                            label = "IA",
                            icon = Icons.Rounded.AutoAwesome,
                            large = true,
                            onClick = viewModel::openAiAnalyzeDialog,
                        )
                        val validUrl = issue.issueUrl?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                        if (validUrl != null) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(colors.PillBg)
                                    .border(BorderStroke(1.dp, colors.ScreenBorder), CircleShape)
                                    .clickable {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(validUrl)))
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = "Abrir no Redmine",
                                    tint = colors.TextMuted,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

private data class RedminePanelColors(
    val BgPure: Color, val Blue: Color, val Gold: Color, val Green: Color, val Orange: Color,
    val PillBg: Color, val ScreenBorder: Color, val SurfaceActive: Color, val TextMuted: Color,
    val TextPrimary: Color, val Track: Color,
)

@Composable
private fun redmineColors(mesa: Boolean): RedminePanelColors = if (mesa) {
    RedminePanelColors(MesaColors.Screen, MesaColors.Blue, MesaColors.Amber, MesaColors.Green,
        MesaColors.Green, MesaColors.Tile, MesaColors.Border, MesaColors.Panel, MesaColors.Muted,
        MesaColors.Text, MesaColors.Track)
} else {
    RedminePanelColors(IndustrialColors.BgPure, IndustrialColors.Blue, IndustrialColors.Gold, IndustrialColors.Green,
        IndustrialColors.Orange, IndustrialColors.PillBg, IndustrialColors.ScreenBorder, IndustrialColors.SurfaceActive,
        IndustrialColors.TextMuted, IndustrialColors.TextPrimary, IndustrialColors.Track)
}

@Composable
private fun RedminePanelFrame(mesa: Boolean, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    if (mesa) MesaFrame(MesaDestination.REDMINE, content = content)
    else IndustrialScreenFrame(content = content)
}
