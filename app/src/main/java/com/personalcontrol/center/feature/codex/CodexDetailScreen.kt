package com.personalcontrol.center.feature.codex

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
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
import com.personalcontrol.center.core.common.TimeFormatters
import com.personalcontrol.center.core.datastore.AppThemeStyle
import com.personalcontrol.center.core.design.ConcentricActivityRings
import com.personalcontrol.center.core.design.EmptyWidgetHint
import com.personalcontrol.center.core.design.LocalAppThemeStyle
import com.personalcontrol.center.core.design.ScreenCompactHeader
import com.personalcontrol.center.core.design.StandByColors
import com.personalcontrol.center.core.design.StandByFilterPill
import com.personalcontrol.center.core.design.StandByTypography
import com.personalcontrol.center.core.design.StandByWidgetCard
import com.personalcontrol.center.core.design.StatusPill
import com.personalcontrol.center.domain.model.CodexDataSource
import com.personalcontrol.center.domain.model.CodexExecution
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun CodexDetailScreen(
    onBack: () -> Unit,
    viewModel: CodexDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val accent = if (com.personalcontrol.center.core.design.LocalAppThemeStyle.current == com.personalcontrol.center.core.datastore.AppThemeStyle.MESA) com.personalcontrol.center.core.design.MesaColors.Green else StandByColors.CodexAccent

    val jsonlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val fileName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && nameIdx >= 0) cursor.getString(nameIdx) else null
                } ?: "rollout.jsonl"
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Não foi possível ler o arquivo selecionado.")
                viewModel.importJsonl(fileName, content)
            }.onFailure { error ->
                viewModel.showFeedback(error.message ?: "Erro ao ler arquivo JSONL")
            }
        }
    }

    LaunchedEffect(state.feedbackMessage) {
        if (state.feedbackMessage != null) {
            delay(3_000L)
            viewModel.clearFeedback()
        }
    }

    val isIndustrial = LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED
    if (isIndustrial) {
        IndustrialCodexContent(
            state = state,
            onBack = onBack,
            onOpenLimits = { viewModel.setLimitsDialogVisible(true) },
            onImportJsonl = { jsonlLauncher.launch(arrayOf("*/*")) },
            onSelectFilter = viewModel::selectStatusFilter,
            onSelectExecution = viewModel::selectExecution,
        )
        if (state.showLimitsDialog) {
            CodexLimitsDialog(
                initialDailyMinutes = state.summary.dailyLimitMinutes,
                initialWeeklyMinutes = state.summary.weeklyLimitMinutes,
                onDismiss = { viewModel.setLimitsDialogVisible(false) },
                onSave = viewModel::saveLimits,
            )
        }
        state.selectedExecution?.let { exec ->
            CodexExecutionDialog(
                execution = exec,
                onDismiss = { viewModel.selectExecution(null) },
            )
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ScreenCompactHeader(
            title = "Detalhes do Codex",
            accentColor = accent,
            subtitle = state.summary.source.label,
            onBack = onBack,
            trailing = {
                CompactActionChip(
                    label = "Limites",
                    icon = Icons.Rounded.Tune,
                    accent = accent,
                    onClick = { viewModel.setLimitsDialogVisible(true) },
                )
                CompactActionChip(
                    label = "Importar JSONL",
                    icon = Icons.Rounded.UploadFile,
                    accent = StandByColors.DotAccent,
                    onClick = { jsonlLauncher.launch(arrayOf("*/*")) },
                )
            },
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

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isLandscape = maxWidth >= 560.dp
            if (isLandscape) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CodexSummaryColumn(
                        state = state,
                        accent = accent,
                        onSelectPeriod = viewModel::selectPeriod,
                        modifier = Modifier
                            .weight(0.43f)
                            .fillMaxHeight(),
                    )
                    CodexHistoryColumn(
                        state = state,
                        accent = accent,
                        onSelectFilter = viewModel::selectStatusFilter,
                        onSelectExecution = viewModel::selectExecution,
                        modifier = Modifier
                            .weight(0.57f)
                            .fillMaxHeight(),
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CodexSummaryColumn(
                        state = state,
                        accent = accent,
                        onSelectPeriod = viewModel::selectPeriod,
                        modifier = Modifier.fillMaxWidth().height(260.dp),
                    )
                    CodexHistoryColumn(
                        state = state,
                        accent = accent,
                        onSelectFilter = viewModel::selectStatusFilter,
                        onSelectExecution = viewModel::selectExecution,
                        modifier = Modifier.fillMaxWidth().height(320.dp),
                    )
                }
            }
        }
    }

    if (state.showLimitsDialog) {
        CodexLimitsDialog(
            initialDailyMinutes = state.summary.dailyLimitMinutes,
            initialWeeklyMinutes = state.summary.weeklyLimitMinutes,
            onDismiss = { viewModel.setLimitsDialogVisible(false) },
            onSave = viewModel::saveLimits,
        )
    }

    state.selectedExecution?.let { exec ->
        CodexExecutionDialog(
            execution = exec,
            onDismiss = { viewModel.selectExecution(null) },
        )
    }
}

@Composable
private fun CodexSummaryColumn(
    state: CodexDetailUiState,
    accent: Color,
    onSelectPeriod: (CodexPeriod) -> Unit,
    modifier: Modifier = Modifier,
) {
    val summary = state.summary
    val isConnected = summary.source != CodexDataSource.UNAVAILABLE
    val hasTime = isConnected && summary.hasTimeUsage
    val isToday = state.selectedPeriod == CodexPeriod.TODAY

    val usedMin = if (isToday) summary.dailyUsedMinutes else summary.weeklyUsedMinutes
    val limitMin = if (isToday) summary.dailyLimitMinutes else summary.weeklyLimitMinutes
    val remainingMin = (limitMin - usedMin).coerceAtLeast(0)
    val tokensReal = if (isToday) summary.dailyTokensUsed else summary.weeklyTokensUsed
    val activePct = if (limitMin > 0) ((usedMin.toFloat() / limitMin) * 100f).toInt().coerceIn(0, 100) else 0

    val startOfToday = remember {
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
    val todayExecCount = state.executions.count { it.startedAt >= startOfToday }
    val trendLabel = when {
        state.executions.isEmpty() -> "Sem histórico"
        isToday -> "$todayExecCount exec. hoje"
        else -> "${state.executions.size} exec. total"
    }

    StandByWidgetCard(
        modifier = modifier,
        accentColor = accent,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CodexPeriod.entries.forEach { period ->
                StandByFilterPill(
                    label = period.label,
                    selected = state.selectedPeriod == period,
                    accentColor = accent,
                    onClick = { onSelectPeriod(period) },
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            StatusPill(
                text = when {
                    hasTime -> "$activePct%"
                    isConnected -> "N/D"
                    else -> "OFF"
                },
                color = if (isConnected) accent else StandByColors.TextTertiary,
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ConcentricActivityRings(
                outerProgress = if (hasTime) summary.dailyPercent else 0.08f,
                innerProgress = if (hasTime) summary.weeklyPercent else 0.05f,
                outerColor = accent,
                innerColor = StandByColors.DotAccent,
                strokeWidth = 7.dp,
                ringGap = 3.5.dp,
                modifier = Modifier.size(86.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (hasTime) "$activePct%" else "—",
                        style = StandByTypography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    Text(
                        text = if (isToday) "hoje" else "semana",
                        style = StandByTypography.labelSmall,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetricTile(
                        label = "Tempo usado",
                        value = if (hasTime) TimeFormatters.formatMinutesAsHours(usedMin) else "N/D",
                        accent = accent,
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "Disponível",
                        value = if (hasTime) TimeFormatters.formatMinutesAsHours(remainingMin) else "N/D",
                        accent = StandByColors.DotAccent,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetricTile(
                        label = "Tokens reais",
                        value = if (isConnected && tokensReal > 0L) TimeFormatters.formatTokenCount(tokensReal) else "N/D",
                        accent = StandByColors.TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "Tendência",
                        value = trendLabel,
                        accent = StandByColors.RemindersAccent,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Text(
            text = if (isConnected && !hasTime) {
                "A API da OpenAI só informa tokens; o tempo de 5h/semana só aparece ao importar sessões (rollout-*.jsonl) do Codex CLI."
            } else {
                "Limites de tempo (${TimeFormatters.formatMinutesAsHours(summary.dailyLimitMinutes)}/dia · ${TimeFormatters.formatMinutesAsHours(summary.weeklyLimitMinutes)}/sem) são configuráveis; tokens exibem apenas dados reais."
            },
            style = StandByTypography.labelSmall,
            color = StandByColors.TextTertiary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(StandByColors.SurfaceSecondary)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = StandByTypography.labelSmall,
            color = StandByColors.TextTertiary,
            maxLines = 1,
        )
        Text(
            text = value,
            style = StandByTypography.titleSmall.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
                color = accent,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CodexHistoryColumn(
    state: CodexDetailUiState,
    accent: Color,
    onSelectFilter: (CodexStatusFilter) -> Unit,
    onSelectExecution: (CodexExecution) -> Unit,
    modifier: Modifier = Modifier,
) {
    StandByWidgetCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Histórico de execuções",
                style = StandByTypography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            CodexStatusFilter.entries.forEach { filter ->
                StandByFilterPill(
                    label = filter.label,
                    selected = state.statusFilter == filter,
                    accentColor = accent,
                    onClick = { onSelectFilter(filter) },
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (state.filteredExecutions.isEmpty()) {
            Spacer(modifier = Modifier.weight(1f))
            EmptyWidgetHint(
                text = "Nenhuma execução registrada. Importe um arquivo rollout-*.jsonl do Codex CLI ou configure a OpenAI Admin Usage API em Ajustes.",
                accent = accent,
            )
            Spacer(modifier = Modifier.weight(1f))
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(state.filteredExecutions, key = { it.id }) { exec ->
                    val statusColor = when {
                        exec.status.equals("Erro", ignoreCase = true) -> StandByColors.Danger
                        exec.status.equals("Concluído", ignoreCase = true) -> StandByColors.Success
                        else -> StandByColors.DotAccent
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(StandByColors.SurfaceSecondary)
                            .border(0.6.dp, StandByColors.BorderSubtle, RoundedCornerShape(11.dp))
                            .clickable { onSelectExecution(exec) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = exec.sessionName,
                                style = StandByTypography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            StatusPill(text = exec.status, color = statusColor)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = exec.model,
                                style = StandByTypography.labelSmall,
                                color = accent,
                                maxLines = 1,
                            )
                            Text(
                                text = "${TimeFormatters.formatShortDate(exec.startedAt)} • ${TimeFormatters.formatClock(exec.startedAt)}",
                                style = StandByTypography.labelSmall,
                                color = StandByColors.TextSecondary,
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = "${exec.durationSeconds}s",
                                style = StandByTypography.labelSmall,
                                color = StandByColors.TextSecondary,
                            )
                            exec.totalTokens?.let { tokens ->
                                Text(
                                    text = "${TimeFormatters.formatTokenCount(tokens)} tok",
                                    style = StandByTypography.labelSmall,
                                    color = StandByColors.TextPrimary,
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
private fun CompactActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.7.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .height(24.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(12.dp))
            Text(label, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = accent, maxLines = 1)
        }
    }
}

@Composable
private fun CodexLimitsDialog(
    initialDailyMinutes: Int,
    initialWeeklyMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (Int, Int) -> Unit,
) {
    var dailyHours by remember { mutableFloatStateOf((initialDailyMinutes / 60f).coerceIn(1f, 16f)) }
    var weeklyHours by remember { mutableFloatStateOf((initialWeeklyMinutes / 60f).coerceIn(5f, 80f)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StandByColors.SurfacePrimary,
        title = { Text("Configurar limites do Codex", style = StandByTypography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Limite diário: ${dailyHours.toInt()}h (referência padrão: 5h)",
                    style = StandByTypography.bodyMedium,
                )
                Slider(
                    value = dailyHours,
                    onValueChange = { dailyHours = it },
                    valueRange = 1f..16f,
                    colors = SliderDefaults.colors(thumbColor = StandByColors.CodexAccent, activeTrackColor = StandByColors.CodexAccent),
                )
                Text(
                    "Limite semanal: ${weeklyHours.toInt()}h",
                    style = StandByTypography.bodyMedium,
                )
                Slider(
                    value = weeklyHours,
                    onValueChange = { weeklyHours = it },
                    valueRange = 5f..80f,
                    colors = SliderDefaults.colors(thumbColor = StandByColors.DotAccent, activeTrackColor = StandByColors.DotAccent),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(dailyHours.toInt() * 60, weeklyHours.toInt() * 60) },
                colors = ButtonDefaults.buttonColors(containerColor = StandByColors.CodexAccent, contentColor = StandByColors.BgPrimary),
            ) { Text("Salvar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = StandByColors.TextSecondary) }
        },
    )
}

@Composable
private fun CodexExecutionDialog(
    execution: CodexExecution,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StandByColors.SurfacePrimary,
        title = { Text(execution.sessionName, style = StandByTypography.titleMedium, maxLines = 2) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Modelo: ${execution.model}", style = StandByTypography.bodySmall)
                Text("Fonte: ${execution.sourceType.label}", style = StandByTypography.bodySmall)
                Text("Duração: ${execution.durationSeconds}s", style = StandByTypography.bodySmall)
                Text(
                    text = "Tokens: ${execution.totalTokens?.let { "${TimeFormatters.formatTokenCount(it)} (in: ${execution.inputTokens ?: 0} / out: ${execution.outputTokens ?: 0})" } ?: "Indisponível"}",
                    style = StandByTypography.bodySmall,
                )
                Text(execution.summary, style = StandByTypography.bodyMedium)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar", color = StandByColors.CodexAccent) }
        },
    )
}
