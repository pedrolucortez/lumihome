package com.personalcontrol.center.feature.dot

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.personalcontrol.center.core.design.EmptyWidgetHint
import com.personalcontrol.center.core.design.LocalAppThemeStyle
import com.personalcontrol.center.core.design.ServiceBrandIcons
import com.personalcontrol.center.core.design.ScreenCompactHeader
import com.personalcontrol.center.core.design.StandByColors
import com.personalcontrol.center.core.design.StandByFilterPill
import com.personalcontrol.center.core.design.StandByTypography
import com.personalcontrol.center.core.design.StandByWidgetCard
import com.personalcontrol.center.core.design.StatusPill
import com.personalcontrol.center.domain.model.DotRecord
import kotlinx.coroutines.delay

@Composable
fun DotRecordsScreen(
    onBack: () -> Unit,
    viewModel: DotRecordsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val playerState by viewModel.audioPlayer.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val accent = if (com.personalcontrol.center.core.design.LocalAppThemeStyle.current == com.personalcontrol.center.core.datastore.AppThemeStyle.MESA) com.personalcontrol.center.core.design.MesaColors.Green else StandByColors.DotAccent

    val jsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Não foi possível abrir o arquivo.")
            }.onSuccess { content ->
                viewModel.importExportJson(content)
            }.onFailure { error ->
                viewModel.showFeedback(error.message ?: "Erro ao ler arquivo JSON")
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
        IndustrialDotContent(
            state = state,
            playerState = playerState,
            onBack = onBack,
            onImportJson = { jsonLauncher.launch(arrayOf("application/json", "*/*")) },
            onSelectFilter = viewModel::selectFilter,
            onSelectRecord = viewModel::selectRecord,
            onCopyTranscript = { text ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Transcrição Dot", text))
                viewModel.showFeedback("Transcrição copiada")
            },
            onSpeakOrTogglePlay = viewModel::speakOrTogglePlay,
            onSaveToReminders = viewModel::saveToReminders,
            onSendMessage = viewModel::sendMessage,
            onClearFeedback = viewModel::clearFeedback,
            onShowFeedback = viewModel::showFeedback,
        )
        return
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ScreenCompactHeader(
            title = "Dot — ChatGPT",
            accentColor = accent,
            subtitle = "${state.allRecords.size} registro(s)",
            onBack = onBack,
            trailing = {
                if (state.unreadCount > 0) {
                    StatusPill(text = "${state.unreadCount} novo(s)", color = accent)
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = 0.14f),
                    border = BorderStroke(0.7.dp, accent.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .height(24.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { jsonLauncher.launch(arrayOf("application/json", "*/*")) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
                        Text("Importar JSON", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = accent)
                    }
                }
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
                    DotListColumn(
                        state = state,
                        accent = accent,
                        onSelectFilter = viewModel::selectFilter,
                        onSelectRecord = viewModel::selectRecord,
                        modifier = Modifier.weight(0.42f).fillMaxHeight(),
                    )
                    DotDetailColumn(
                        record = state.selectedRecord,
                        playerState = playerState,
                        accent = accent,
                        onToggleRead = viewModel::toggleRead,
                        onCopyTranscript = { text ->
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Transcrição Dot", text))
                            viewModel.showFeedback("Transcrição copiada")
                        },
                        onTogglePlay = viewModel.audioPlayer::togglePlay,
                        onSeek = viewModel.audioPlayer::seekTo,
                        onVolumeChange = viewModel.audioPlayer::setVolume,
                        modifier = Modifier.weight(0.58f).fillMaxHeight(),
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DotListColumn(
                        state = state,
                        accent = accent,
                        onSelectFilter = viewModel::selectFilter,
                        onSelectRecord = viewModel::selectRecord,
                        modifier = Modifier.fillMaxWidth().height(260.dp),
                    )
                    DotDetailColumn(
                        record = state.selectedRecord,
                        playerState = playerState,
                        accent = accent,
                        onToggleRead = viewModel::toggleRead,
                        onCopyTranscript = { text ->
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Transcrição Dot", text))
                            viewModel.showFeedback("Transcrição copiada")
                        },
                        onTogglePlay = viewModel.audioPlayer::togglePlay,
                        onSeek = viewModel.audioPlayer::seekTo,
                        onVolumeChange = viewModel.audioPlayer::setVolume,
                        modifier = Modifier.fillMaxWidth().height(340.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DotListColumn(
    state: DotRecordsUiState,
    accent: Color,
    onSelectFilter: (DotFilter) -> Unit,
    onSelectRecord: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    StandByWidgetCard(modifier = modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StandByFilterPill(
                label = DotFilter.ALL.label,
                selected = state.filter == DotFilter.ALL,
                accentColor = accent,
                count = state.allRecords.size,
                onClick = { onSelectFilter(DotFilter.ALL) },
            )
            StandByFilterPill(
                label = DotFilter.UNREAD.label,
                selected = state.filter == DotFilter.UNREAD,
                accentColor = accent,
                count = state.unreadCount,
                onClick = { onSelectFilter(DotFilter.UNREAD) },
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (state.filteredRecords.isEmpty()) {
            Spacer(modifier = Modifier.weight(1f))
            EmptyWidgetHint(
                text = "Nenhum registro. Importe conversations.json oficial do ChatGPT ou conecte um backend autorizado/FCM.",
                accent = accent,
            )
            Spacer(modifier = Modifier.weight(1f))
        } else {
            val activeId = state.selectedRecord?.id
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(state.filteredRecords, key = { it.id }) { record ->
                    val selected = record.id == activeId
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
                            .clickable { onSelectRecord(record.id) }
                            .padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            if (!record.isRead) {
                                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(accent))
                            }
                            Text(
                                text = record.title,
                                style = StandByTypography.titleSmall,
                                color = if (!record.isRead) StandByColors.TextPrimary else StandByColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            record.audioDurationMs?.let { dur ->
                                StatusPill(text = TimeFormatters.formatDurationMs(dur), color = accent)
                            }
                        }
                        Text(
                            text = record.summary,
                            style = StandByTypography.bodySmall,
                            color = StandByColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${TimeFormatters.formatShortDate(record.createdAt)} • ${TimeFormatters.formatClock(record.createdAt)}",
                            style = StandByTypography.labelSmall,
                            color = StandByColors.TextTertiary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DotDetailColumn(
    record: DotRecord?,
    playerState: AudioPlayerState,
    accent: Color,
    onToggleRead: (DotRecord) -> Unit,
    onCopyTranscript: (String) -> Unit,
    onTogglePlay: (String, String) -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    StandByWidgetCard(modifier = modifier, accentColor = accent) {
        if (record == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(18.dp),
                ) {
                    Icon(
                        imageVector = ServiceBrandIcons.DotChatGpt,
                        contentDescription = null,
                        tint = accent.copy(alpha = 0.6f),
                        modifier = Modifier.size(28.dp),
                    )
                    Text("Resumos, notas e transcrições", style = StandByTypography.titleMedium)
                    Text(
                        "Dados internos do ChatGPT não possuem API pública aberta. Importe seu export oficial (conversations.json) ou integre um backend intermediário autorizado.",
                        style = StandByTypography.bodySmall,
                        color = StandByColors.TextSecondary,
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                record.tags.take(3).forEach { tag ->
                    StatusPill(text = tag, color = accent)
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "${TimeFormatters.formatShortDate(record.createdAt)} • ${TimeFormatters.formatClock(record.createdAt)}",
                    style = StandByTypography.labelSmall,
                    color = StandByColors.TextSecondary,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = record.title, style = StandByTypography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)

            // Conditional Media3 Audio Player: rendered ONLY when audioUrl is present
            val audioUrl = record.audioUrl?.takeIf(String::isNotBlank)
            if (audioUrl != null) {
                val isCurrent = playerState.currentRecordId == record.id
                val pos = if (isCurrent) playerState.positionMs else 0L
                val dur = if (isCurrent && playerState.durationMs > 0L) playerState.durationMs else (record.audioDurationMs ?: 1L)
                Spacer(modifier = Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.10f))
                        .border(0.7.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.24f))
                                .clickable { onTogglePlay(record.id, audioUrl) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isCurrent && playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Reproduzir",
                                tint = StandByColors.TextPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Slider(
                            value = pos.toFloat().coerceIn(0f, dur.toFloat()),
                            onValueChange = { onSeek(it.toLong()) },
                            valueRange = 0f..dur.toFloat().coerceAtLeast(1f),
                            modifier = Modifier.weight(1f).height(20.dp),
                            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                        )
                        Text(
                            text = "${TimeFormatters.formatDurationMs(pos)} / ${TimeFormatters.formatDurationMs(dur)}",
                            style = StandByTypography.labelSmall,
                            color = StandByColors.TextSecondary,
                        )
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = StandByColors.TextSecondary, modifier = Modifier.size(14.dp))
                        Slider(
                            value = playerState.volume,
                            onValueChange = onVolumeChange,
                            valueRange = 0f..1f,
                            modifier = Modifier.width(64.dp).height(20.dp),
                            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                        )
                    }
                    playerState.error?.takeIf { isCurrent }?.let { err ->
                        Text(err, style = StandByTypography.labelSmall, color = StandByColors.Danger)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StandByColors.SurfaceSecondary)
                    .padding(10.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("Resumo", style = StandByTypography.labelSmall, color = accent)
                Text(record.summary, style = StandByTypography.bodyMedium, color = StandByColors.TextPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Transcrição", style = StandByTypography.labelSmall, color = StandByColors.TextTertiary)
                Text(record.transcript, style = StandByTypography.bodySmall, color = StandByColors.TextSecondary)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onToggleRead(record) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.copy(alpha = 0.2f),
                        contentColor = accent,
                    ),
                    modifier = Modifier.height(34.dp),
                ) {
                    Icon(
                        imageVector = if (record.isRead) Icons.Rounded.MarkEmailUnread else Icons.Rounded.MarkEmailRead,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.size(5.dp))
                    Text(if (record.isRead) "Marcar não lido" else "Marcar lido", fontSize = 11.sp)
                }
                Button(
                    onClick = { onCopyTranscript(record.transcript) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StandByColors.SurfaceSecondary,
                        contentColor = StandByColors.TextPrimary,
                    ),
                    modifier = Modifier.height(34.dp),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.size(5.dp))
                    Text("Copiar transcrição", fontSize = 11.sp)
                }
            }
        }
    }
}
