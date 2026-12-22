package com.personalcontrol.center.feature.dot

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personalcontrol.center.core.common.TimeFormatters
import com.personalcontrol.center.core.design.IndustrialColors
import com.personalcontrol.center.core.design.IndustrialDetailHeader
import com.personalcontrol.center.core.design.IndustrialPillButton
import com.personalcontrol.center.core.design.IndustrialScreenFrame
import com.personalcontrol.center.core.design.IndustrialTypography
import com.personalcontrol.center.domain.model.DotRecord
import kotlinx.coroutines.delay

@Composable
fun IndustrialDotContent(
    state: DotRecordsUiState,
    playerState: AudioPlayerState,
    onBack: () -> Unit,
    onImportJson: () -> Unit,
    onSelectFilter: (DotFilter) -> Unit,
    onSelectRecord: (String) -> Unit,
    onCopyTranscript: (String) -> Unit,
    onSpeakOrTogglePlay: (DotRecord) -> Unit,
    onSaveToReminders: (DotRecord) -> Unit,
    onSendMessage: (String) -> Unit,
    onClearFeedback: () -> Unit,
    onShowFeedback: (String) -> Unit,
) {
    val record = state.selectedRecord
    val isPlayingCurrent = record != null && playerState.currentRecordId == record.id && playerState.isPlaying
    val isSaved = record != null && record.id in state.savedReminderRecordIds
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                draft = if (draft.isBlank()) spoken else "$draft $spoken"
            }
        }
    }

    LaunchedEffect(state.feedbackMessage) {
        if (state.feedbackMessage != null) {
            delay(4_500L)
            onClearFeedback()
        }
    }

    val conversationPairs = remember(record?.id, record?.transcript) {
        if (record == null) {
            null
        } else {
            val parts = record.transcript.split("\n\nDot:")
            if (parts.size == 2) {
                parts[0].removePrefix("Você:").trim() to parts[1].trim()
            } else {
                null
            }
        }
    }

    IndustrialScreenFrame {
        IndustrialDetailHeader(
            onBack = onBack,
            leadingIcon = Icons.Rounded.GraphicEq,
            leadingIconTint = IndustrialColors.Gold,
            title = "Dot · ChatGPT Voice",
            subtitle = "MODELO · ${state.activeModel.uppercase()}",
            isMonoTitle = false,
            trailing = {
                if (record != null) {
                    val listenLabel = when {
                        state.isSynthesizingAudio -> "Gerando áudio…"
                        isPlayingCurrent -> "Pausar"
                        record.audioDurationMs != null -> "Ouvir · ${TimeFormatters.formatDurationMs(record.audioDurationMs)}"
                        else -> "Ouvir"
                    }
                    IndustrialPillButton(
                        label = listenLabel,
                        icon = if (isPlayingCurrent) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        active = isPlayingCurrent || state.isSynthesizingAudio,
                        accentColor = IndustrialColors.Gold,
                        onClick = { onSpeakOrTogglePlay(record) },
                    )
                    IndustrialPillButton(
                        label = if (isSaved) "Salvo" else "Salvar em Lembretes",
                        icon = Icons.Rounded.BookmarkAdd,
                        active = isSaved,
                        accentColor = IndustrialColors.Gold,
                        onClick = { onSaveToReminders(record) },
                    )
                    IndustrialPillButton(
                        label = "Copiar",
                        icon = Icons.Rounded.ContentCopy,
                        onClick = { onCopyTranscript(record.transcript) },
                    )
                }
                IndustrialPillButton(
                    label = "JSON",
                    icon = Icons.Rounded.UploadFile,
                    onClick = onImportJson,
                )
            },
        )

        AnimatedVisibility(visible = state.feedbackMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(IndustrialColors.SurfaceActive)
                    .border(BorderStroke(1.dp, IndustrialColors.Gold), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = state.feedbackMessage.orEmpty(),
                    style = IndustrialTypography.bodySm.copy(color = IndustrialColors.TextPrimary),
                )
            }
        }

        if (state.allRecords.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IndustrialPillButton(
                    label = "Todos (${state.allRecords.size})",
                    primary = state.filter == DotFilter.ALL,
                    accentColor = IndustrialColors.Gold,
                    onClick = { onSelectFilter(DotFilter.ALL) },
                )
                IndustrialPillButton(
                    label = "Não lidos (${state.unreadCount})",
                    primary = state.filter == DotFilter.UNREAD,
                    accentColor = IndustrialColors.Gold,
                    onClick = { onSelectFilter(DotFilter.UNREAD) },
                )
                state.filteredRecords.take(8).forEach { item ->
                    IndustrialPillButton(
                        label = item.title.take(22),
                        active = item.id == record?.id,
                        accentColor = IndustrialColors.Gold,
                        onClick = { onSelectRecord(item.id) },
                    )
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (record == null) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(top = 20.dp), contentAlignment = Alignment.CenterStart) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 14.dp))
                                .background(IndustrialColors.Surface)
                                .border(
                                    BorderStroke(1.dp, IndustrialColors.SurfaceBorder),
                                    RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 14.dp),
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "DOT · ${state.activeModel.uppercase()}",
                                style = IndustrialTypography.monoSm.copy(
                                    color = IndustrialColors.Gold,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            Text(
                                text = "Configure uma OpenAI Project API Key (sk-proj-...) em Ajustes → Muse & Dot. A chave sk-admin do Codex não tem permissão para chat/voz. Depois envie ou dite sua mensagem abaixo.",
                                style = IndustrialTypography.bodyMd,
                            )
                        }
                    }
                }
            } else if (conversationPairs != null) {
                val (userText, botText) = conversationPairs
                item {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 480.dp)
                                .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 4.dp, bottomEnd = 14.dp, bottomStart = 14.dp))
                                .background(IndustrialColors.SurfaceActive)
                                .border(
                                    BorderStroke(1.dp, IndustrialColors.Orange),
                                    RoundedCornerShape(topStart = 14.dp, topEnd = 4.dp, bottomEnd = 14.dp, bottomStart = 14.dp),
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "VOCÊ",
                                    style = IndustrialTypography.monoSm.copy(
                                        color = IndustrialColors.Orange,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                                Text(
                                    text = TimeFormatters.formatClock(record.createdAt),
                                    style = IndustrialTypography.monoSm.copy(color = IndustrialColors.TextMuted),
                                )
                            }
                            Text(text = userText, style = IndustrialTypography.bodyMd)
                        }
                    }
                }
                item {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 580.dp)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 14.dp))
                                .background(IndustrialColors.Surface)
                                .border(
                                    BorderStroke(1.dp, IndustrialColors.SurfaceBorder),
                                    RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 14.dp),
                                )
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "DOT · ${record.tags.firstOrNull()?.uppercase() ?: "CHATGPT"}",
                                    style = IndustrialTypography.monoSm.copy(
                                        color = IndustrialColors.Gold,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = TimeFormatters.formatClock(record.createdAt),
                                    style = IndustrialTypography.monoSm.copy(color = IndustrialColors.TextMuted),
                                )
                            }
                            Text(text = botText, style = IndustrialTypography.bodyMd)
                        }
                    }
                }
            } else {
                item {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 14.dp))
                                .background(IndustrialColors.Surface)
                                .border(
                                    BorderStroke(1.dp, IndustrialColors.SurfaceBorder),
                                    RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 14.dp),
                                )
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "DOT · ${record.tags.firstOrNull()?.uppercase() ?: "RESUMO"}",
                                    style = IndustrialTypography.monoSm.copy(
                                        color = IndustrialColors.Gold,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                                Text(
                                    text = TimeFormatters.formatClock(record.createdAt),
                                    style = IndustrialTypography.monoSm.copy(color = IndustrialColors.TextMuted),
                                )
                            }
                            Text(text = record.summary, style = IndustrialTypography.bodyMd)
                            if (record.transcript.isNotBlank() && record.transcript != record.summary) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "TRANSCRIÇÃO",
                                    style = IndustrialTypography.monoSm.copy(color = IndustrialColors.TextDim),
                                )
                                Text(
                                    text = record.transcript,
                                    style = IndustrialTypography.bodySm.copy(color = IndustrialColors.TextMuted),
                                )
                            }
                        }
                    }
                }
            }
            if (state.isSending) {
                item {
                    Text(
                        text = "DOT PENSANDO…",
                        style = IndustrialTypography.monoSm.copy(color = IndustrialColors.Gold),
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(IndustrialColors.Surface)
                .border(BorderStroke(1.dp, IndustrialColors.SurfaceBorder), RoundedCornerShape(14.dp))
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(IndustrialColors.PillBg)
                    .border(BorderStroke(1.dp, IndustrialColors.ScreenBorder), CircleShape)
                    .clickable {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale sua pergunta para o Dot")
                        }
                        runCatching { speechLauncher.launch(intent) }
                            .onFailure { onShowFeedback("Reconhecimento de voz indisponível neste aparelho") }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Microfone",
                    tint = IndustrialColors.Gold,
                    modifier = Modifier.size(16.dp),
                )
            }
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (draft.isEmpty()) {
                    Text(
                        text = if (state.isSending) "Aguardando resposta do ChatGPT…" else "Pergunte ou dite algo para o Dot…",
                        style = IndustrialTypography.bodyMd.copy(color = IndustrialColors.TextDim),
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    enabled = !state.isSending,
                    textStyle = IndustrialTypography.bodyMd,
                    cursorBrush = SolidColor(IndustrialColors.Gold),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (state.isSending) IndustrialColors.Track else IndustrialColors.Orange)
                    .clickable(enabled = !state.isSending) {
                        val trimmed = draft.trim()
                        if (trimmed.isNotEmpty()) {
                            draft = ""
                            onSendMessage(trimmed)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = "Enviar",
                    tint = IndustrialColors.BgPure,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
