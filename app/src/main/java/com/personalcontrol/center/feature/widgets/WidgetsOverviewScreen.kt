package com.personalcontrol.center.feature.widgets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.common.TimeFormatters
import com.personalcontrol.center.core.common.WidgetCategory
import com.personalcontrol.center.core.design.ScreenCompactHeader
import com.personalcontrol.center.core.design.StandByColors
import com.personalcontrol.center.core.design.StandByFilterPill
import com.personalcontrol.center.core.design.StandByToggle
import com.personalcontrol.center.core.design.StandByTypography
import com.personalcontrol.center.core.design.StandByWidgetCard
import com.personalcontrol.center.core.design.StatusPill
import com.personalcontrol.center.core.design.serviceIcon
import com.personalcontrol.center.core.synchronization.SyncState
import com.personalcontrol.center.domain.model.WidgetOverviewItem

@Composable
fun WidgetsOverviewScreen(
    onOpenServiceDetails: (ServiceType) -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    viewModel: WidgetsOverviewViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ScreenCompactHeader(
            title = "Visão Geral de Widgets",
            accentColor = StandByColors.RemindersAccent,
            subtitle = "Ocultar não desconecta nem apaga dados",
            onBack = onBack,
            trailing = {
                StatusPill(
                    text = "${state.visibleCount}/${state.allItems.size} ativos",
                    color = StandByColors.RemindersAccent,
                )
            },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StandByFilterPill(
                label = "Todos",
                selected = state.selectedCategory == null,
                accentColor = StandByColors.RemindersAccent,
                count = state.allItems.size,
                onClick = { viewModel.selectCategory(null) },
            )
            WidgetCategory.entries.forEach { category ->
                val count = state.allItems.count { it.service.category == category }
                StandByFilterPill(
                    label = category.displayName,
                    selected = state.selectedCategory == category,
                    accentColor = StandByColors.RemindersAccent,
                    count = count,
                    onClick = { viewModel.selectCategory(category) },
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val columns = when {
                maxWidth >= 680.dp -> 4
                maxWidth >= 480.dp -> 3
                else -> 2
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.filteredItems, key = { it.service.name }) { item ->
                    WidgetOverviewCard(
                        item = item,
                        onToggleVisibility = { visible ->
                            viewModel.setWidgetVisible(item.service, visible)
                        },
                        onActionClick = {
                            if (item.syncStatus.state == SyncState.DISCONNECTED &&
                                !item.service.isLocalOnly &&
                                (item.service == ServiceType.SPOTIFY || item.service == ServiceType.CALENDAR)
                            ) {
                                onOpenSettings()
                            } else {
                                onOpenServiceDetails(item.service)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetOverviewCard(
    item: WidgetOverviewItem,
    onToggleVisibility: (Boolean) -> Unit,
    onActionClick: () -> Unit,
) {
    val accent = StandByColors.accentFor(item.service)
    val stateColor = when (item.syncStatus.state) {
        SyncState.SYNCED -> StandByColors.Success
        SyncState.SYNCING -> StandByColors.DotAccent
        SyncState.ERROR -> StandByColors.Danger
        SyncState.AWAITING_AUTH -> StandByColors.MuseAccent
        SyncState.STALE -> StandByColors.Warning
        SyncState.DISCONNECTED -> StandByColors.TextTertiary
    }
    val hasDetailScreen = item.service in setOf(
        ServiceType.CODEX,
        ServiceType.MUSE,
        ServiceType.DOT,
        ServiceType.REDMINE,
    )

    StandByWidgetCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp),
        accentColor = if (item.isVisible) accent else null,
        contentPadding = 10.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(accent.copy(alpha = if (item.isVisible) 0.18f else 0.08f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = serviceIcon(item.service),
                        contentDescription = item.service.displayName,
                        tint = if (item.isVisible) accent else StandByColors.TextTertiary,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Text(
                    text = item.service.shortName,
                    style = StandByTypography.titleSmall,
                    color = if (item.isVisible) StandByColors.TextPrimary else StandByColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            StandByToggle(
                checked = item.isVisible,
                onCheckedChange = onToggleVisibility,
                accentColor = accent,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = item.service.description,
            style = StandByTypography.bodySmall,
            color = StandByColors.TextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.weight(1f))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(stateColor),
            )
            Text(
                text = item.syncStatus.state.label,
                style = StandByTypography.labelSmall,
                color = stateColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (item.isVisible) "Visível" else "Oculto",
                style = StandByTypography.labelSmall,
                color = if (item.isVisible) StandByColors.TextSecondary else StandByColors.TextTertiary,
            )
        }

        Spacer(modifier = Modifier.height(5.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Atual.: ${TimeFormatters.formatRelative(item.syncStatus.lastSyncedAt)}",
                style = StandByTypography.labelSmall,
                color = StandByColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (!item.service.isLocalOnly) {
                val actionLabel = if (hasDetailScreen) "Detalhes" else "Ajustar"
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = 0.14f),
                    border = BorderStroke(0.6.dp, accent.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onActionClick),
                ) {
                    Text(
                        text = actionLabel,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = 0.10f),
                    border = BorderStroke(0.6.dp, accent.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onActionClick),
                ) {
                    Text(
                        text = "Local",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}
