package com.personalcontrol.center.feature.redmine

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.core.common.ChatGptAppLauncher
import com.personalcontrol.center.core.common.MetaAiAppLauncher
import com.personalcontrol.center.core.common.TimeFormatters
import com.personalcontrol.center.core.datastore.AppThemeStyle
import com.personalcontrol.center.core.design.EmptyWidgetHint
import com.personalcontrol.center.core.design.IndustrialColors
import com.personalcontrol.center.core.design.IndustrialPillButton
import com.personalcontrol.center.core.design.LocalAppThemeStyle
import com.personalcontrol.center.core.design.ServiceBrandIcons
import com.personalcontrol.center.core.design.ScreenCompactHeader
import com.personalcontrol.center.core.design.StandByColors
import com.personalcontrol.center.core.design.StandByFilterPill
import com.personalcontrol.center.core.design.StandByTypography
import com.personalcontrol.center.core.design.StandByWidgetCard
import com.personalcontrol.center.core.design.StatusPill
import com.personalcontrol.center.core.design.UnscaledFonts
import com.personalcontrol.center.domain.model.RedmineIssueDetail
import com.personalcontrol.center.domain.model.RedmineDailyTimeEntry
import com.personalcontrol.center.domain.model.RedmineTimeActivity
import com.personalcontrol.center.integrations.redmine.RedmineSprintResolver
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun RedmineDetailScreen(
    initialIssueId: Int? = null,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    viewModel: RedmineDetailViewModel = hiltViewModel(),
) {
    // Esta tela tem tamanhos de fonte próprios, então não recebe a escala global do app.
    UnscaledFonts {
        RedmineDetailScreenContent(initialIssueId, onOpenSettings, onBack, viewModel)
    }
}

@Composable
private fun RedmineDetailScreenContent(
    initialIssueId: Int?,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    viewModel: RedmineDetailViewModel,
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDailyHours by remember { mutableStateOf(false) }
    val dailyHours by viewModel.dailyHours.collectAsStateWithLifecycle()
    if (showDailyHours) {
        RedmineDailyHoursScreen(state, viewModel, onDismiss = { showDailyHours = false })
    }
    if (state.activeDialog == RedmineDetailDialog.Time && state.selectedIssue != null) {
        LaunchedEffect(state.selectedIssue?.id) { viewModel.loadDailyHours() }
        val selectedIssue = state.selectedIssue ?: return
        LogTimeScreen(
            issue = selectedIssue,
            activities = state.timeActivities,
            entries = dailyHours.entries,
            goal = state.dailyHoursGoal,
            onDismiss = viewModel::closeDialog,
            onConfirm = { hours, comments, activityId -> viewModel.submitTimeEntry(selectedIssue.id, hours, comments, activityId) },
        )
        return
    }
    val accent = StandByColors.RedmineAccent
    val nowMs = remember { System.currentTimeMillis() }
    val overdueCount = state.allIssues.count { it.isOverdue(nowMs) }
    val shortSprint = remember(state.sprintName) { RedmineSprintResolver.shortSprintLabel(state.sprintName) }
    val daysLeft = remember(state.sprintDueDate) { RedmineSprintResolver.daysRemaining(state.sprintDueDate) }
    val totalSprint = state.allIssues.count { it.isAssignedToMe }.coerceAtLeast(1) + state.sprintClosedCount
    val sprintPct = if (totalSprint > 0) ((state.sprintClosedCount * 100f) / totalSprint).toInt().coerceIn(0, 100) else 0
    val loggedTodayText = remember(state.loggedTodayHours, state.dailyHoursGoal) {
        String.format(Locale.US, "%.1fh / %.0fh hoje", state.loggedTodayHours, state.dailyHoursGoal)
    }
    val subtitleText = buildString {
        if (shortSprint != null) {
            append(shortSprint)
            if (daysLeft != null) append(" · ${if (daysLeft >= 0) "${daysLeft}d" else "venc."}")
            append(" · ")
        }
        append("${state.allIssues.size} abertas")
        if (state.sprintClosedCount > 0) {
            append(" · ${state.sprintClosedCount} concl. ($sprintPct%)")
        }
        if (overdueCount > 0) {
            append(" · $overdueCount atras.")
        }
    }

    LaunchedEffect(initialIssueId) {
        viewModel.applyInitialIssue(initialIssueId)
    }

    LaunchedEffect(Unit) { viewModel.loadTimeActivities() }

    LaunchedEffect(state.feedbackMessage) {
        if (state.feedbackMessage != null) {
            delay(3_000L)
            viewModel.clearFeedback()
        }
    }

    val handleBack: () -> Unit = {
        if (state.selectedIssue != null && initialIssueId == null) {
            viewModel.clearSelectedIssue()
        } else {
            onBack()
        }
    }
    BackHandler(enabled = state.selectedIssue != null && initialIssueId == null) {
        viewModel.clearSelectedIssue()
    }

    state.selectedIssue?.let { issue ->
        RedmineReferenceDetail(state, issue, viewModel, handleBack)
        RenderActiveRedmineDialog(state = state, viewModel = viewModel)
        return
    }

    val isIndustrial = LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED
    val isMesa = LocalAppThemeStyle.current == AppThemeStyle.MESA
    if (isIndustrial || isMesa) {
        IndustrialRedmineContent(
            state = state,
            nowMs = nowMs,
            viewModel = viewModel,
            onBack = handleBack,
            onOpenAllTasks = viewModel::clearSelectedIssue,
            onOpenSettings = onOpenSettings,
            onOpenDailyHours = { showDailyHours = true },
            mesa = isMesa,
        )
        RenderActiveRedmineDialog(state = state, viewModel = viewModel)
        return
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        ScreenCompactHeader(
            title = "Redmine",
            accentColor = accent,
            subtitle = subtitleText,
            onBack = handleBack,
            trailing = {
                if (state.selectedIssue != null) {
                    SmallPillAction(
                        label = "Tarefas ${state.filteredIssues.size}",
                        icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                        accent = accent,
                        onClick = viewModel::clearSelectedIssue,
                    )
                }
                SmallPillAction(
                    label = loggedTodayText,
                    icon = Icons.Rounded.Schedule,
                    accent = if (state.loggedTodayHours >= state.dailyHoursGoal) StandByColors.RemindersAccent else StandByColors.MuseAccent,
                    onClick = { showDailyHours = true },
                )
                SmallPillAction(
                    label = shortSprint ?: "Sprint",
                    icon = Icons.Rounded.SwapHoriz,
                    accent = StandByColors.DotAccent,
                    onClick = viewModel::openSprintPicker,
                )
                SmallPillAction(
                    label = "Consultar",
                    icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                    accent = accent,
                    onClick = viewModel::openWorkBoard,
                )
                SmallPillAction(
                    label = "Nova",
                    icon = Icons.Rounded.Add,
                    accent = accent,
                    onClick = viewModel::openCreateIssueDialog,
                )
                SmallPillAction(
                    label = if (state.isRefreshing) "…" else "Atualizar",
                    icon = Icons.Rounded.Refresh,
                    accent = StandByColors.TextSecondary,
                    onClick = viewModel::refreshAll,
                )
                SmallPillAction(
                    label = "Ajustes",
                    icon = Icons.Rounded.Settings,
                    accent = StandByColors.TextSecondary,
                    onClick = onOpenSettings,
                )
            },
        )

        LinearProgressIndicator(
            progress = { (sprintPct / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(2.5.dp).clip(CircleShape),
            color = accent,
            trackColor = StandByColors.SurfaceElevated,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )

        AnimatedVisibility(visible = state.feedbackMessage != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accent.copy(alpha = 0.14f),
                border = BorderStroke(0.6.dp, accent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = state.feedbackMessage.orEmpty(),
                    style = StandByTypography.labelMedium,
                    color = StandByColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val selected = state.selectedIssue
            if (selected == null) {
                RedmineAllTasksView(
                    state = state,
                    nowMs = nowMs,
                    isIndustrial = false,
                    viewModel = viewModel,
                    onSelectIssue = viewModel::selectIssue,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                RedmineDetailColumn(
                    issue = selected,
                    nowMs = nowMs,
                    accent = accent,
                    viewModel = viewModel,
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    RenderActiveRedmineDialog(state = state, viewModel = viewModel)
}

@Composable
private fun RenderActiveRedmineDialog(
    state: RedmineDetailUiState,
    viewModel: RedmineDetailViewModel,
) {
    val context = LocalContext.current
    val activeIssue = state.selectedIssue
    state.pendingTimerStop?.let { pending ->
        RedmineTimerStopDialog(
            pending = pending,
            activities = state.timeActivities,
            onLog = viewModel::confirmTimerStop,
            onDiscard = viewModel::discardTimerStop,
            onContinue = viewModel::cancelTimerStop,
        )
    }
    when (val dialog = state.activeDialog) {
        RedmineDetailDialog.Status -> activeIssue?.let { issue ->
            UpdateStatusDialog(
                issue = issue,
                statuses = state.availableStatuses,
                onDismiss = viewModel::closeDialog,
                onConfirm = { statusId, statusName, notes ->
                    viewModel.submitStatusUpdate(issue.id, statusId, statusName, notes)
                },
            )
        }
        RedmineDetailDialog.TimeHistory -> RedmineWorkHoursDialog(viewModel, activeIssue?.id, viewModel::closeDialog)
        RedmineDetailDialog.Time -> activeIssue?.let { issue ->
            LogTimeDialog(
                issue = issue,
                activities = state.timeActivities,
                onDismiss = viewModel::closeDialog,
                onConfirm = { hours, comments, activityId ->
                    viewModel.submitTimeEntry(issue.id, hours, comments, activityId)
                },
            )
        }
        RedmineDetailDialog.Comment -> activeIssue?.let { issue ->
            RedmineCommentDialog(
                issueId = issue.id,
                onDismiss = viewModel::closeDialog,
                onConfirm = { notes, isPrivate ->
                    viewModel.submitComment(issue.id, notes, isPrivate)
                },
            )
        }
        RedmineDetailDialog.DoneRatio -> activeIssue?.let { issue ->
            RedmineDoneRatioDialog(
                issue = issue,
                onDismiss = viewModel::closeDialog,
                onConfirm = { ratio -> viewModel.submitDoneRatio(issue.id, ratio) },
            )
        }
        RedmineDetailDialog.Reassign -> activeIssue?.let { issue ->
            RedmineReassignDialog(
                issue = issue,
                members = state.projectMembers,
                isLoading = state.isLoadingMembers,
                onDismiss = viewModel::closeDialog,
                onConfirm = { userId, userName ->
                    viewModel.submitReassign(issue.id, userId, userName)
                },
            )
        }
        RedmineDetailDialog.CreateIssue -> RedmineWorkTaskDialog(
            viewModel, activeIssue, viewModel.currentWorkProject(), viewModel.currentWorkVersion(), editing = false,
        )
        RedmineDetailDialog.EditIssue -> activeIssue?.let {
            RedmineWorkTaskDialog(viewModel, it, it.projectId, state.selectedVersionId, editing = true)
        }
        RedmineDetailDialog.WorkBoard -> RedmineWorkBoard(
            viewModel, viewModel.currentWorkProject(), viewModel.currentWorkVersion(),
        )
        RedmineDetailDialog.TransferIssue -> activeIssue?.let { RedmineWorkTransferDialog(viewModel, it) }
        RedmineDetailDialog.Movidesk -> RedmineWorkMovideskDialog(
            viewModel, activeIssue, viewModel.currentWorkProject(), viewModel.currentWorkVersion(),
        )
        RedmineDetailDialog.SprintPicker -> {
            RedmineSprintPickerDialog(
                sprints = state.openSprints,
                selectedVersionId = state.selectedVersionId,
                onSelectVersion = viewModel::selectSprint,
                onDismiss = viewModel::closeDialog,
            )
        }
        RedmineDetailDialog.AiAnalyze -> activeIssue?.let { issue ->
            RedmineAiAnalyzeDialog(
                issue = issue,
                viewModel = viewModel,
                onDismiss = viewModel::closeDialog,
                onSendToChatGpt = { prompt ->
                    viewModel.closeDialog()
                    ChatGptAppLauncher.sendPrompt(context, prompt)
                },
                onSendToMuse = { prompt ->
                    viewModel.closeDialog()
                    MetaAiAppLauncher.sendPrompt(context, prompt)
                },
            )
        }
        is RedmineDetailDialog.Attachment -> {
            RedmineAttachmentViewerDialog(
                attachment = dialog.attachment,
                apiKey = state.apiKeyHeader,
                onDismiss = viewModel::closeDialog,
                onOpenInBrowser = {
                    val url = dialog.attachment.contentUrl
                    if (url.startsWith("https://") || url.startsWith("http://")) {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                    }
                },
            )
        }
        null -> Unit
    }
}

@Composable
private fun RedmineListColumn(
    state: RedmineDetailUiState,
    nowMs: Long,
    accent: Color,
    viewModel: RedmineDetailViewModel,
    modifier: Modifier = Modifier,
    onIssueSelected: () -> Unit = {},
) {
    val filters = state.filters
    StandByWidgetCard(modifier = modifier) {
        OutlinedTextField(
            value = filters.searchQuery,
            onValueChange = viewModel::setSearchQuery,
            placeholder = { Text("Buscar #ID ou título…", fontSize = 14.sp) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(15.dp)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent,
                unfocusedBorderColor = StandByColors.BorderSubtle,
                focusedTextColor = StandByColors.TextPrimary,
                unfocusedTextColor = StandByColors.TextPrimary,
            ),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            RedmineScope.entries.forEach { scope ->
                StandByFilterPill(
                    label = scope.label,
                    selected = filters.scope == scope,
                    accentColor = StandByColors.DotAccent,
                    onClick = { viewModel.selectScope(scope) },
                )
            }
            StandByFilterPill(
                label = filters.status?.let { "Status: $it" } ?: "Status",
                selected = filters.status != null,
                accentColor = accent,
                onClick = viewModel::cycleStatusFilter,
            )
            StandByFilterPill(
                label = filters.priority?.let { "Prior.: $it" } ?: "Prioridade",
                selected = filters.priority != null,
                accentColor = StandByColors.MuseAccent,
                onClick = viewModel::cyclePriorityFilter,
            )
            StandByFilterPill(
                label = filters.project?.let { "Proj.: $it" } ?: "Projeto",
                selected = filters.project != null,
                accentColor = StandByColors.DotAccent,
                onClick = viewModel::cycleProjectFilter,
            )
            StandByFilterPill(
                label = filters.due.label,
                selected = filters.due != RedmineDueFilter.ALL,
                accentColor = accent,
                onClick = viewModel::cycleDueFilter,
            )
            if (filters.status != null || filters.priority != null || filters.project != null || filters.due != RedmineDueFilter.ALL || filters.searchQuery.isNotBlank()) {
                StandByFilterPill(
                    label = "Limpar",
                    selected = false,
                    accentColor = StandByColors.TextSecondary,
                    onClick = viewModel::clearFilters,
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (state.filteredIssues.isEmpty()) {
            Spacer(modifier = Modifier.weight(1f))
            EmptyWidgetHint(
                text = "Nenhuma tarefa encontrada. Configure URL e API Key do Redmine em Ajustes ou ajuste os filtros.",
                accent = accent,
            )
            Spacer(modifier = Modifier.weight(1f))
        } else {
            val activeId = state.selectedIssue?.id
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(state.filteredIssues, key = { it.id }) { issue ->
                    val selected = issue.id == activeId
                    val overdue = issue.isOverdue(nowMs)
                    val dotColor = when {
                        overdue -> accent
                        issue.isUrgent -> StandByColors.MuseAccent
                        else -> StandByColors.TextTertiary
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (selected) accent.copy(alpha = 0.14f) else StandByColors.SurfaceSecondary)
                            .border(
                                0.7.dp,
                                if (selected) accent.copy(alpha = 0.45f) else StandByColors.BorderSubtle,
                                RoundedCornerShape(11.dp),
                            )
                            .clickable {
                                viewModel.selectIssue(issue.id)
                                onIssueSelected()
                            }
                            .padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(dotColor))
                            if (issue.hasUnreadActivity) {
                                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(StandByColors.DotAccent))
                            }
                            Text(
                                text = "#${issue.id}",
                                style = StandByTypography.labelSmall,
                                color = accent,
                            )
                            Text(
                                text = issue.subject,
                                style = StandByTypography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (overdue) {
                                StatusPill(text = "ATRAS.", color = accent)
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(issue.projectName, style = StandByTypography.labelSmall, color = StandByColors.TextSecondary, maxLines = 1)
                            Text("· ${issue.statusName}", style = StandByTypography.labelSmall, color = StandByColors.TextTertiary, maxLines = 1)
                            Spacer(modifier = Modifier.weight(1f))
                            issue.dueDateMs?.let { due ->
                                Text(
                                    text = TimeFormatters.formatShortDate(due),
                                    style = StandByTypography.labelSmall,
                                    color = if (overdue) accent else StandByColors.TextSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RedmineDetailColumn(
    issue: RedmineIssueDetail?,
    nowMs: Long,
    accent: Color,
    viewModel: RedmineDetailViewModel,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val detailState by viewModel.uiState.collectAsStateWithLifecycle()
    StandByWidgetCard(modifier = modifier, accentColor = accent) {
        if (issue == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(18.dp),
                ) {
                    Icon(ServiceBrandIcons.Redmine, contentDescription = null, tint = accent.copy(alpha = 0.6f), modifier = Modifier.size(28.dp))
                    Text("Conecte sua instância Redmine", style = StandByTypography.titleMedium)
                    Text(
                        "Informe a URL HTTPS e sua API Key pessoal em Ajustes para sincronizar tarefas, subtarefas, comentários e registro de horas.",
                        style = StandByTypography.bodySmall.copy(fontSize = 17.sp, lineHeight = 24.sp),
                        color = StandByColors.TextSecondary,
                    )
                    Button(
                        onClick = onOpenSettings,
                        modifier = Modifier.height(34.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent.copy(alpha = 0.18f), contentColor = accent),
                    ) {
                        Text("Configurar Redmine", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            val overdue = issue.isOverdue(nowMs)
            // Cabeçalho e descrição rolam juntos; só a barra de ações (abaixo) fica fixa.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("SITUAÇÃO", style = StandByTypography.labelMedium, color = StandByColors.TextSecondary)
                    detailState.availableStatuses.take(3).forEach { (statusId, statusName) ->
                        val selected = statusName.equals(issue.statusName, ignoreCase = true)
                        StandByFilterPill(label = statusName, selected = selected, accentColor = if (selected) StandByColors.Success else accent, onClick = {
                            if (!selected) viewModel.submitStatusUpdate(issue.id, statusId, statusName, "")
                        })
                    }
                    Spacer(Modifier.weight(1f))
                    SmallPillAction("Registrar horas", Icons.Rounded.Schedule, StandByColors.RemindersAccent, large = true, onClick = viewModel::openTimeDialog)
                }
                    Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusPill(text = "#${issue.id} · ${issue.projectName}", color = accent, fontSize = 13.sp)
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "${issue.doneRatio}%",
                        style = StandByTypography.labelMedium.copy(fontSize = 16.sp),
                        color = accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(accent.copy(alpha = 0.14f))
                            .clickable { viewModel.openDoneRatioDialog() }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(issue.subject, style = StandByTypography.titleMedium.copy(fontSize = 22.sp, lineHeight = 27.sp))
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (issue.doneRatio / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                    color = accent,
                    trackColor = StandByColors.SurfaceElevated,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    if (!issue.versionName.isNullOrBlank()) {
                        val vLabel = RedmineSprintResolver.shortSprintLabel(issue.versionName) ?: issue.versionName
                        val displayLabel = if (vLabel.startsWith("Sprint", ignoreCase = true)) vLabel else "Sprint: $vLabel"
                        Text(displayLabel, style = StandByTypography.labelSmall.copy(fontSize = 15.5.sp, lineHeight = 20.sp), color = accent)
                    }
                    Text("Proj.: ${issue.projectName}", style = StandByTypography.labelSmall.copy(fontSize = 15.5.sp, lineHeight = 20.sp), color = StandByColors.TextSecondary)
                    Text(
                        text = "Resp.: ${issue.assignedToName ?: "—"}",
                        style = StandByTypography.labelSmall.copy(fontSize = 15.5.sp, lineHeight = 20.sp),
                        color = StandByColors.DotAccent,
                        modifier = Modifier.clickable { viewModel.openReassignDialog(issue.projectId) },
                    )
                    Text("Autor: ${issue.authorName ?: "—"}", style = StandByTypography.labelSmall.copy(fontSize = 15.5.sp, lineHeight = 20.sp), color = StandByColors.TextTertiary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 2.dp, bottom = 6.dp)) {
                    Text(
                        "Prazo: ${issue.dueDateMs?.let(TimeFormatters::formatShortDate) ?: "—"}",
                        style = StandByTypography.labelSmall.copy(fontSize = 15.5.sp, lineHeight = 20.sp),
                        color = if (overdue) accent else StandByColors.TextSecondary,
                    )
                    Text("Est.: ${issue.estimatedHours?.let { "${it}h" } ?: "—"}", style = StandByTypography.labelSmall.copy(fontSize = 15.5.sp, lineHeight = 20.sp), color = StandByColors.TextSecondary)
                    Text("Reg.: ${issue.spentHours?.let { "${it}h" } ?: "—"}", style = StandByTypography.labelSmall.copy(fontSize = 15.5.sp, lineHeight = 20.sp), color = StandByColors.TextSecondary)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(StandByColors.SurfaceSecondary)
                        .padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Descrição", style = StandByTypography.labelSmall.copy(fontSize = 15.5.sp, lineHeight = 20.sp), color = accent)
                    Text(
                        text = issue.description.ifBlank { "Sem descrição registrada." },
                        style = StandByTypography.bodySmall.copy(fontSize = 17.sp, lineHeight = 24.sp),
                        color = StandByColors.TextPrimary,
                    )
                    if (issue.customFields.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("Campos personalizados", style = StandByTypography.labelSmall.copy(fontSize = 15.5.sp, lineHeight = 20.sp), color = StandByColors.CodexAccent)
                        issue.customFields.forEach { field ->
                            Text(
                                text = "${field.name}: ${field.value}",
                                style = StandByTypography.bodySmall.copy(fontSize = 17.sp, lineHeight = 24.sp),
                                color = StandByColors.TextSecondary,
                            )
                        }
                    }
                    if (issue.subtasks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("Subtarefas / Etapas (${issue.subtasks.size})", style = StandByTypography.labelSmall.copy(fontSize = 15.5.sp, lineHeight = 20.sp), color = StandByColors.DotAccent)
                        issue.subtasks.forEach { sub ->
                            Text(
                                text = "• #${sub.id} ${sub.subject}",
                                style = StandByTypography.bodySmall.copy(fontSize = 17.sp, lineHeight = 24.sp),
                                color = StandByColors.TextSecondary,
                                modifier = Modifier.clickable { viewModel.openRelatedIssue(sub.id) },
                            )
                        }
                    }
                    val acceptanceCriteria = issue.customFields.filter { field ->
                        field.name.contains("critério", ignoreCase = true) || field.name.contains("aceite", ignoreCase = true)
                    }
                    val descriptionCriteria = extractAcceptanceCriteria(issue.description)
                    if (acceptanceCriteria.isNotEmpty() || descriptionCriteria.isNotEmpty()) {
                        Text("Critérios de aceite", style = StandByTypography.labelSmall.copy(fontSize = 15.5.sp, lineHeight = 20.sp), color = accent)
                        acceptanceCriteria.forEach { field ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Icon(if (field.value.startsWith("[x]", true)) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, contentDescription = null, tint = if (field.value.startsWith("[x]", true)) StandByColors.Success else StandByColors.TextSecondary)
                                Text("${field.name}: ${field.value}", style = StandByTypography.bodySmall.copy(fontSize = 17.sp, lineHeight = 24.sp), color = StandByColors.TextSecondary)
                            }
                        }
                        descriptionCriteria.forEach { criterion ->
                            val checked = criterion.startsWith("[x]", ignoreCase = true) || criterion.startsWith("☑")
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Icon(if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, contentDescription = null, tint = if (checked) StandByColors.Success else StandByColors.TextSecondary)
                                Text(criterion.removePrefix("- ").removePrefix("* ").removePrefix("[ ] ").removePrefix("[x] ").removePrefix("☐ ").removePrefix("☑ "), style = StandByTypography.bodySmall.copy(fontSize = 17.sp, lineHeight = 24.sp), color = StandByColors.TextSecondary)
                            }
                        }
                    }
                    if (issue.relations.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("Relacionadas (${issue.relations.size})", style = StandByTypography.labelSmall.copy(fontSize = 15.5.sp, lineHeight = 20.sp), color = StandByColors.RemindersAccent)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            issue.relations.forEach { rel ->
                                SmallPillAction("${rel.label} #${rel.relatedIssueId}", Icons.Rounded.Link, StandByColors.RemindersAccent, large = true) {
                                    viewModel.openRelatedIssue(rel.relatedIssueId)
                                }
                            }
                        }
                    }
                    if (issue.attachments.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("Anexos (${issue.attachments.size})", style = StandByTypography.labelSmall.copy(fontSize = 15.5.sp, lineHeight = 20.sp), color = StandByColors.MuseAccent)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            issue.attachments.forEach { att ->
                                SmallPillAction(att.filename.take(18), Icons.Rounded.AttachFile, StandByColors.MuseAccent, large = true) {
                                    viewModel.openAttachment(att)
                                }
                            }
                        }
                    }
                    if (issue.journals.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("Histórico / Comentários (${issue.journals.size})", style = StandByTypography.labelSmall.copy(fontSize = 15.5.sp, lineHeight = 20.sp), color = StandByColors.MuseAccent)
                        issue.journals.take(8).forEach { j ->
                            Text(
                                text = "${j.author}: ${j.notes}",
                                style = StandByTypography.bodySmall.copy(fontSize = 17.sp, lineHeight = 24.sp),
                                color = StandByColors.TextSecondary,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(7.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val timerHere = detailState.activeTimer?.takeIf { it.issueId == issue.id }
                val timerNow = rememberTimerNowMs(active = timerHere != null)
                if (timerHere != null) {
                    SmallPillAction(
                        label = "Parar ${RedmineTimerMath.formatElapsed(timerNow - timerHere.startedMs)}",
                        icon = Icons.Rounded.Stop,
                        accent = StandByColors.Danger,
                        large = true,
                        onClick = { viewModel.toggleTimer(issue) },
                    )
                } else {
                    SmallPillAction("Iniciar", Icons.Rounded.PlayArrow, StandByColors.Success, large = true) {
                        viewModel.toggleTimer(issue)
                    }
                }
                SmallPillAction("Status", Icons.Rounded.SwapHoriz, StandByColors.DotAccent, large = true, onClick = viewModel::openStatusDialog)
                SmallPillAction("Horas", Icons.Rounded.Schedule, StandByColors.RemindersAccent, large = true, onClick = viewModel::openTimeDialog)
                SmallPillAction("Comentar", Icons.AutoMirrored.Rounded.Comment, StandByColors.MuseAccent, large = true, onClick = viewModel::openCommentDialog)
                SmallPillAction("Atribuir", Icons.Rounded.Person, StandByColors.CodexAccent, large = true) { viewModel.openReassignDialog(issue.projectId) }
                SmallPillAction("IA", Icons.Rounded.AutoAwesome, Color(0xFF10A37F), large = true, onClick = viewModel::openAiAnalyzeDialog)
                SmallPillAction("Subtarefa", Icons.Rounded.Add, StandByColors.TextSecondary, large = true, onClick = viewModel::openCreateIssueDialog)
                val validUrl = issue.issueUrl?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                if (validUrl != null) {
                    SmallPillAction("Abrir", Icons.AutoMirrored.Rounded.OpenInNew, accent, large = true) {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(validUrl))) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallPillAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    large: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.7.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .height(if (large) 42.dp else 26.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (large) 16.dp else 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (large) 6.dp else 4.dp),
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(if (large) 20.dp else 12.dp))
            Text(label, fontSize = if (large) 17.sp else 12.5.sp, fontWeight = FontWeight.SemiBold, color = accent, maxLines = 1)
        }
    }
}

@Composable
private fun UpdateStatusDialog(
    issue: RedmineIssueDetail,
    statuses: List<Pair<Int, String>>,
    onDismiss: () -> Unit,
    onConfirm: (Int, String, String) -> Unit,
) {
    var selected by remember(statuses) { mutableStateOf(statuses.firstOrNull { it.first == issue.statusId } ?: statuses.firstOrNull()) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StandByColors.SurfacePrimary,
        title = { Text("Atualizar status #${issue.id}", style = StandByTypography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (statuses.isEmpty()) {
                    Text("Carregando status do servidor Redmine…", style = StandByTypography.bodySmall)
                } else {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        statuses.forEach { st ->
                            StandByFilterPill(
                                label = st.second,
                                selected = selected?.first == st.first,
                                accentColor = StandByColors.RedmineAccent,
                                onClick = { selected = st },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Nota (opcional)") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StandByColors.RedmineAccent,
                        unfocusedBorderColor = StandByColors.BorderSubtle,
                        focusedTextColor = StandByColors.TextPrimary,
                        unfocusedTextColor = StandByColors.TextPrimary,
                    ),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = selected != null,
                onClick = { selected?.let { onConfirm(it.first, it.second, notes) } },
                colors = ButtonDefaults.buttonColors(containerColor = StandByColors.RedmineAccent, contentColor = StandByColors.BgPrimary),
            ) { Text("Atualizar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = StandByColors.TextSecondary) }
        },
    )
}

@Composable
private fun LogTimeDialog(
    issue: RedmineIssueDetail,
    activities: List<RedmineTimeActivity>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Int?) -> Unit,
) {
    val isIndustrial = LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED
    val dialogAccent = if (isIndustrial) IndustrialColors.Orange else StandByColors.RemindersAccent
    var hours by remember { mutableStateOf("1.0") }
    var comments by remember { mutableStateOf("") }
    var selectedActivityId by remember(activities) {
        mutableStateOf(activities.firstOrNull { it.isDefault }?.id ?: activities.firstOrNull()?.id)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (isIndustrial) IndustrialColors.Surface else StandByColors.SurfacePrimary,
        title = { Text("Alocar hora #${issue.id}", style = StandByTypography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("15m" to "0.25", "30m" to "0.5", "1h" to "1.0", "2h" to "2.0").forEach { (label, value) ->
                        IndustrialPillButton(
                            label = label,
                            primary = hours == value,
                            accentColor = dialogAccent,
                            onClick = { hours = value },
                        )
                    }
                }
                if (activities.isNotEmpty()) {
                    RedmineActivityChipsRow(
                        activities = activities,
                        selectedActivityId = selectedActivityId,
                        accent = dialogAccent,
                        onSelect = { selectedActivityId = it },
                    )
                }
                OutlinedTextField(
                    value = hours,
                    onValueChange = { hours = it },
                    label = { Text("Horas (ex: 1.5)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = dialogAccent,
                        unfocusedBorderColor = StandByColors.BorderSubtle,
                        focusedTextColor = StandByColors.TextPrimary,
                        unfocusedTextColor = StandByColors.TextPrimary,
                    ),
                )
                OutlinedTextField(
                    value = comments,
                    onValueChange = { comments = it },
                    label = { Text("Observação") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = dialogAccent,
                        unfocusedBorderColor = StandByColors.BorderSubtle,
                        focusedTextColor = StandByColors.TextPrimary,
                        unfocusedTextColor = StandByColors.TextPrimary,
                    ),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(hours, comments, selectedActivityId) },
                colors = ButtonDefaults.buttonColors(containerColor = dialogAccent, contentColor = StandByColors.BgPrimary),
            ) { Text("Salvar alocação") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = StandByColors.TextSecondary) }
        },
    )
}

@Composable
private fun LogTimeScreen(
    issue: RedmineIssueDetail,
    activities: List<RedmineTimeActivity>,
    entries: List<RedmineDailyTimeEntry>,
    goal: Double,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Int?) -> Unit,
) {
    var hours by remember { mutableStateOf("0.5") }
    var comments by remember { mutableStateOf("") }
    var selectedActivityId by remember(activities) {
        mutableStateOf(activities.firstOrNull { it.isDefault }?.id ?: activities.firstOrNull()?.id)
    }
    val todayTotal = entries.sumOf { it.hours }
    val afterSave = todayTotal + (hours.replace(',', '.').toDoubleOrNull() ?: 0.0)
    val form: @Composable () -> Unit = {
        RedmineReferencePanel {
            Column(Modifier.fillMaxWidth().background(RedmineInset, RoundedCornerShape(12.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("#${issue.id} · ${issue.projectName}", color = RedmineBlue, fontSize = 15.sp)
                Text(issue.subject, color = Color.White, fontSize = 16.sp)
            }
            Text("DURAÇÃO", color = RedmineMuted, fontSize = 13.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("0.25h (15m)" to "0.25", "0.5h (30m)" to "0.5", "1.0h" to "1.0", "2.0h" to "2.0").forEach { (label, value) ->
                    com.personalcontrol.center.core.design.IndustrialPillButton(label, { hours = value },
                        primary = hours == value, accentColor = RedmineGreen, large = true)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (activities.isNotEmpty()) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("ATIVIDADE", color = RedmineMuted, fontSize = 13.sp)
                        var expanded by remember { mutableStateOf(false) }
                        Box {
                            Text(activities.firstOrNull { it.id == selectedActivityId }?.name ?: "Selecionar",
                                color = Color.White, modifier = Modifier.fillMaxWidth()
                                    .background(RedmineInset, RoundedCornerShape(14.dp))
                                    .clickable { expanded = true }.padding(12.dp))
                            androidx.compose.material3.DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                activities.forEach { activity ->
                                    androidx.compose.material3.DropdownMenuItem(text = { Text(activity.name) },
                                        onClick = { selectedActivityId = activity.id; expanded = false })
                                }
                            }
                        }
                    }
                }
                Column(Modifier.weight(1.4f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("COMENTÁRIO", color = RedmineMuted, fontSize = 13.sp)
                    OutlinedTextField(value = comments, onValueChange = { comments = it },
                        placeholder = { Text("Descreva o trabalho realizado") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
            androidx.compose.material3.HorizontalDivider(color = RedmineInset)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) { Text("Cancelar", color = RedmineMuted) }
                com.personalcontrol.center.core.design.IndustrialPillButton("Salvar apontamento",
                    { onConfirm(hours, comments, selectedActivityId) }, icon = Icons.Rounded.Check,
                    primary = true, accentColor = RedmineGreen, large = true)
            }
        }
    }
    val balance: @Composable () -> Unit = {
        RedmineReferencePanel {
            Text("Saldo do dia", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Column(Modifier.fillMaxWidth().background(RedmineInset, RoundedCornerShape(12.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Atual → Após salvar", color = RedmineMuted, modifier = Modifier.weight(1f))
                    Text("Meta ${String.format(Locale.US, "%.1f", goal)}h", color = RedmineGold)
                }
                Text("${String.format(Locale.US, "%.1f", todayTotal)}h → ${String.format(Locale.US, "%.1f", afterSave)}h",
                    color = RedmineGreen, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            Text("APONTAMENTOS DE HOJE", color = RedmineMuted, fontSize = 13.sp)
            entries.forEach { entry ->
                Row(Modifier.fillMaxWidth().background(RedmineInset, RoundedCornerShape(8.dp)).padding(9.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("#${entry.issueId ?: "—"} · ${entry.issueName ?: "Tarefa"}", color = RedmineBlue,
                        modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${String.format(Locale.US, "%.1f", entry.hours)}h", color = RedmineGold)
                }
            }
        }
    }
    Column(Modifier.fillMaxSize().background(RedmineBg).padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RedmineReferenceHeader(onDismiss, middle = { Text("Registrar horas", color = Color.White) })
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            if (maxWidth >= 700.dp) {
                Row(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1.4f)) { form() }
                    Column(Modifier.weight(1f)) { balance() }
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    form()
                    balance()
                }
            }
        }
    }
}

private fun formatDailyHours(hours: Double): String {
    val totalMinutes = (hours * 60).toInt().coerceAtLeast(0)
    return "${totalMinutes / 60}h${(totalMinutes % 60).toString().padStart(2, '0')}"
}

private fun extractAcceptanceCriteria(description: String): List<String> {
    val lines = description.lines()
    val headingIndex = lines.indexOfFirst { line ->
        line.contains("critério de aceite", ignoreCase = true) ||
            line.contains("criterios de aceite", ignoreCase = true) ||
            line.contains("acceptance criteria", ignoreCase = true)
    }
    if (headingIndex < 0) return emptyList()
    return lines.drop(headingIndex + 1)
        .takeWhile { it.isBlank() || it.trimStart().startsWith("- ") || it.trimStart().startsWith("* ") || it.trimStart().startsWith("[ ") || it.trimStart().startsWith("[x]", true) || it.trimStart().startsWith("☐") || it.trimStart().startsWith("☑") }
        .map { it.trim() }
        .filter { it.isNotBlank() }
}
