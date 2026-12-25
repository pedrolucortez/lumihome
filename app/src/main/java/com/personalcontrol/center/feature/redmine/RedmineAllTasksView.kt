package com.personalcontrol.center.feature.redmine

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalcontrol.center.core.common.TimeFormatters
import com.personalcontrol.center.core.design.IndustrialColors
import com.personalcontrol.center.core.design.MesaColors
import com.personalcontrol.center.core.design.MesaText
import com.personalcontrol.center.core.design.LocalAppThemeStyle
import com.personalcontrol.center.core.datastore.AppThemeStyle
import com.personalcontrol.center.core.design.SpaceMonoFamily
import com.personalcontrol.center.core.design.StandByColors
import com.personalcontrol.center.core.design.StandByTypography
import com.personalcontrol.center.domain.model.RedmineIssueDetail

/**
 * Full-width Redmine All Tasks view with status/scope tabs and a 2-column task grid.
 * Tapping any task navigates to the full-width task detail screen.
 */
@Composable
fun RedmineAllTasksView(
    state: RedmineDetailUiState,
    nowMs: Long,
    isIndustrial: Boolean,
    viewModel: RedmineDetailViewModel,
    onSelectIssue: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mesa = LocalAppThemeStyle.current == AppThemeStyle.MESA
    val accent = if (mesa) MesaColors.Green else if (isIndustrial) IndustrialColors.Orange else StandByColors.RedmineAccent
    val surface = if (mesa) MesaColors.Panel else if (isIndustrial) IndustrialColors.Surface else StandByColors.SurfacePrimary
    val tile = if (mesa) MesaColors.Tile else if (isIndustrial) IndustrialColors.PillBg else StandByColors.SurfaceSecondary
    val border = if (mesa) MesaColors.Border else if (isIndustrial) IndustrialColors.SurfaceBorder else StandByColors.BorderSubtle
    val textPrimary = if (isIndustrial) IndustrialColors.TextPrimary else StandByColors.TextPrimary
    val textMuted = if (isIndustrial) IndustrialColors.TextMuted else StandByColors.TextSecondary
    val blue = if (mesa) MesaColors.Blue else if (isIndustrial) IndustrialColors.Blue else StandByColors.DotAccent
    val green = if (mesa) MesaColors.Green else if (isIndustrial) IndustrialColors.Green else StandByColors.RemindersAccent
    val amber = if (mesa) MesaColors.Amber else if (isIndustrial) IndustrialColors.Gold else StandByColors.MuseAccent
    val filters = state.filters

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        // Horizontal Tabs row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RedmineTaskTab.entries.forEach { tab ->
                val selected = filters.activeTab == tab
                val countLabel = if (tab == RedmineTaskTab.SPRINT && state.onlyMyIssues) {
                    tab.label
                } else {
                    val count = state.countForTab(tab, nowMs)
                    "${tab.label} ($count)"
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) accent.copy(alpha = 0.2f) else tile)
                        .border(
                            BorderStroke(if (selected) 1.1.dp else 0.8.dp, if (selected) accent else border),
                            RoundedCornerShape(999.dp),
                        )
                        .clickable { viewModel.selectTab(tab) }
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = countLabel,
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) accent else textMuted,
                        maxLines = 1,
                    )
                }
            }
        }

        // Compact search + optional filter chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tile)
                    .border(BorderStroke(0.8.dp, border), RoundedCornerShape(10.dp))
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = textMuted,
                    modifier = Modifier.size(15.dp),
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (filters.searchQuery.isEmpty()) {
                        Text(
                            text = "Buscar #ID, título ou projeto…",
                            fontSize = 14.5.sp,
                            color = textMuted,
                        )
                    }
                    BasicTextField(
                        value = filters.searchQuery,
                        onValueChange = viewModel::setSearchQuery,
                        singleLine = true,
                        textStyle = StandByTypography.bodySmall.copy(color = textPrimary, fontSize = 14.5.sp),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (filters.searchQuery.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Limpar busca",
                        tint = textMuted,
                        modifier = Modifier
                            .size(14.dp)
                            .clickable { viewModel.setSearchQuery("") },
                    )
                }
            }
            CompactFilterChip(
                label = filters.priority ?: "Prioridade",
                active = filters.priority != null,
                accent = amber,
                tile = tile,
                border = border,
                textMuted = textMuted,
                onClick = viewModel::cyclePriorityFilter,
            )
            CompactFilterChip(
                label = filters.project ?: "Projeto",
                active = filters.project != null,
                accent = blue,
                tile = tile,
                border = border,
                textMuted = textMuted,
                onClick = viewModel::cycleProjectFilter,
            )
            if (filters.status != null || filters.priority != null || filters.project != null || filters.searchQuery.isNotBlank()) {
                CompactFilterChip(
                    label = "Limpar",
                    active = false,
                    accent = textMuted,
                    tile = tile,
                    border = border,
                    textMuted = textMuted,
                    onClick = viewModel::clearFilters,
                )
            }
        }

        // 2-column grid of tasks
        if (mesa) MesaText("Minhas tarefas · ${state.filteredIssues.size}", 17, bold = true)
        if (state.filteredIssues.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(surface)
                    .border(BorderStroke(0.8.dp, border), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (state.isRefreshing) "Carregando tarefas…" else "Nenhuma tarefa nesta aba.",
                    fontSize = 15.5.sp,
                    color = textMuted,
                )
            }
        } else {
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val columns = if (!mesa && maxWidth >= 520.dp) 2 else 1
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 4.dp),
                ) {
                    items(state.filteredIssues, key = { it.id }) { issue ->
                        RedmineGridTaskCard(
                            issue = issue,
                            nowMs = nowMs,
                            surface = surface,
                            border = border,
                            accent = accent,
                            blue = blue,
                            green = green,
                            amber = amber,
                            textPrimary = textPrimary,
                            textMuted = textMuted,
                            onClick = { onSelectIssue(issue.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RedmineGridTaskCard(
    issue: RedmineIssueDetail,
    nowMs: Long,
    surface: Color,
    border: Color,
    accent: Color,
    blue: Color,
    green: Color,
    amber: Color,
    textPrimary: Color,
    textMuted: Color,
    onClick: () -> Unit,
) {
    val overdue = issue.isOverdue(nowMs)
    val inProgress = issue.statusName.contains("andamento", ignoreCase = true) ||
        issue.statusName.contains("progress", ignoreCase = true)
    val statusColor = when {
        inProgress -> blue
        overdue -> accent
        else -> textMuted
    }
    val priorityColor = when {
        issue.isUrgent -> amber
        else -> textMuted
    }
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(surface)
            .border(
                BorderStroke(if (overdue) 1.dp else 0.8.dp, if (overdue) accent.copy(alpha = 0.65f) else border),
                shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (issue.hasUnreadActivity) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(blue),
                )
            }
            Text(
                text = "#${issue.id}",
                fontFamily = SpaceMonoFamily,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(statusColor.copy(alpha = 0.16f))
                    .padding(horizontal = 6.dp, vertical = 1.5.dp),
            ) {
                Text(
                    text = issue.statusName,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColor,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            if (issue.isUrgent || overdue) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(priorityColor.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 1.5.dp),
                ) {
                    Text(
                        text = if (overdue) "Atrasada" else issue.priorityName,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (overdue) accent else priorityColor,
                        maxLines = 1,
                    )
                }
            }
        }

        Text(
            text = issue.subject,
            fontSize = 15.5.sp,
            lineHeight = 15.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = issue.projectName,
                fontSize = 13.sp,
                color = textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (issue.dueDateMs != null) {
                Text(
                    text = TimeFormatters.formatShortDate(issue.dueDateMs),
                    fontFamily = SpaceMonoFamily,
                    fontSize = 12.sp,
                    color = if (overdue) accent else textMuted,
                )
            }
            Text(
                text = "${issue.doneRatio}%",
                fontFamily = SpaceMonoFamily,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (issue.doneRatio >= 100) green else textMuted,
            )
        }

        LinearProgressIndicator(
            progress = { (issue.doneRatio / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .clip(CircleShape),
            color = if (issue.doneRatio >= 100) green else accent,
            trackColor = border,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

@Composable
private fun CompactFilterChip(
    label: String,
    active: Boolean,
    accent: Color,
    tile: Color,
    border: Color,
    textMuted: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) accent.copy(alpha = 0.16f) else tile)
            .border(BorderStroke(0.8.dp, if (active) accent else border), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.5.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            color = if (active) accent else textMuted,
            maxLines = 1,
        )
    }
}
