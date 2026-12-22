package com.personalcontrol.center.feature.codex

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalcontrol.center.core.common.TimeFormatters
import com.personalcontrol.center.core.design.IndustrialColors
import com.personalcontrol.center.core.design.IndustrialDetailHeader
import com.personalcontrol.center.core.design.IndustrialPillButton
import com.personalcontrol.center.core.design.IndustrialScreenFrame
import com.personalcontrol.center.core.design.IndustrialSurfaceCard
import com.personalcontrol.center.core.design.IndustrialTypography
import com.personalcontrol.center.domain.model.CodexDataSource
import com.personalcontrol.center.domain.model.CodexExecution

@Composable
fun IndustrialCodexContent(
    state: CodexDetailUiState,
    onBack: () -> Unit,
    onOpenLimits: () -> Unit,
    onImportJsonl: () -> Unit,
    onSelectFilter: (CodexStatusFilter) -> Unit,
    onSelectExecution: (CodexExecution) -> Unit,
) {
    val summary = state.summary
    val isConnected = summary.source != CodexDataSource.UNAVAILABLE
    val hasTime = isConnected && summary.hasTimeUsage
    val dailyPct = (summary.dailyPercent * 100f).toInt()
    val weeklyPct = (summary.weeklyPercent * 100f).toInt()
    val tokenProgress = if (summary.dailyTokenGoal > 0L) {
        (summary.dailyTokensUsed.toFloat() / summary.dailyTokenGoal.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    IndustrialScreenFrame {
        IndustrialDetailHeader(
            onBack = onBack,
            title = "CODEX · TELEMETRIA",
            trailing = {
                Text(
                    text = if (isConnected) "AGENTE ATIVO" else "DESCONECTADO",
                    style = IndustrialTypography.monoSm.copy(
                        color = if (isConnected) IndustrialColors.Orange else IndustrialColors.TextMuted,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                IndustrialPillButton(
                    label = "Limites",
                    icon = Icons.Rounded.Tune,
                    onClick = onOpenLimits,
                )
                IndustrialPillButton(
                    label = "Importar JSONL",
                    icon = Icons.Rounded.UploadFile,
                    onClick = onImportJsonl,
                )
            },
        )

        AnimatedVisibility(visible = state.feedbackMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(IndustrialColors.SurfaceActive)
                    .border(BorderStroke(1.dp, IndustrialColors.Orange), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = state.feedbackMessage.orEmpty(),
                    style = IndustrialTypography.bodySm.copy(color = IndustrialColors.TextPrimary),
                )
            }
        }

        // Top 3 Metric Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IndustrialMetricCard(
                label = "LIMITE ${TimeFormatters.formatMinutesAsHours(summary.dailyLimitMinutes).uppercase()}",
                value = if (hasTime) "$dailyPct%" else "—",
                valueColor = IndustrialColors.Orange,
                progress = if (hasTime) summary.dailyPercent else 0f,
                barColor = IndustrialColors.Orange,
                modifier = Modifier.weight(1f),
            )
            IndustrialMetricCard(
                label = "LIMITE SEMANAL",
                value = if (hasTime) "$weeklyPct%" else "—",
                valueColor = IndustrialColors.Gold,
                progress = if (hasTime) summary.weeklyPercent else 0f,
                barColor = IndustrialColors.Gold,
                modifier = Modifier.weight(1f),
            )
            IndustrialMetricCard(
                label = "TOKENS TOTAIS",
                value = if (isConnected) TimeFormatters.formatTokenCount(summary.dailyTokensUsed) else "N/D",
                valueColor = IndustrialColors.TextPrimary,
                progress = if (isConnected) tokenProgress else 0f,
                barColor = IndustrialColors.Green,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // History Card
        IndustrialSurfaceCard(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = 12.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "HISTÓRICO RECENTE",
                    style = IndustrialTypography.monoSm.copy(
                        color = IndustrialColors.TextMuted,
                        letterSpacing = 0.7.sp,
                    ),
                    modifier = Modifier.weight(1f),
                )
                CodexStatusFilter.entries.forEach { filter ->
                    val selected = state.statusFilter == filter
                    IndustrialPillButton(
                        label = filter.label,
                        primary = selected,
                        onClick = { onSelectFilter(filter) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (state.filteredExecutions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Nenhuma execução registrada. Importe um rollout-*.jsonl ou configure a OpenAI Admin Usage API em Ajustes.",
                        style = IndustrialTypography.bodySm,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    itemsIndexed(state.filteredExecutions, key = { _, e -> e.id }) { index, exec ->
                        if (index > 0) {
                            HorizontalDivider(thickness = 1.dp, color = IndustrialColors.RowDivider)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectExecution(exec) }
                                .padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = exec.sessionName,
                                style = IndustrialTypography.bodyMd,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = exec.model,
                                style = IndustrialTypography.monoSm.copy(color = IndustrialColors.TextDim),
                                maxLines = 1,
                            )
                            val metaColor = when {
                                index == 0 -> IndustrialColors.Orange
                                exec.status.equals("Erro", ignoreCase = true) -> IndustrialColors.Danger
                                else -> IndustrialColors.TextMuted
                            }
                            Text(
                                text = buildString {
                                    exec.totalTokens?.let { append("${TimeFormatters.formatTokenCount(it)} · ") }
                                    append(TimeFormatters.formatClock(exec.startedAt))
                                },
                                style = IndustrialTypography.monoSm.copy(color = metaColor),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IndustrialMetricCard(
    label: String,
    value: String,
    valueColor: Color,
    progress: Float,
    barColor: Color,
    modifier: Modifier = Modifier,
) {
    IndustrialSurfaceCard(modifier = modifier, contentPadding = 12.dp) {
        Text(
            text = label,
            style = IndustrialTypography.monoSm.copy(color = IndustrialColors.TextMuted),
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = IndustrialTypography.headlineLg.copy(
                fontSize = 28.sp,
                lineHeight = 32.sp,
                color = valueColor,
            ),
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape),
            color = barColor,
            trackColor = IndustrialColors.Track,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}
