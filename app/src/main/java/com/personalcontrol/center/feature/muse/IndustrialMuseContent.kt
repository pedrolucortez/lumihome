package com.personalcontrol.center.feature.muse

import android.app.Activity
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Mic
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personalcontrol.center.core.common.TimeFormatters
import com.personalcontrol.center.core.design.IndustrialColors
import com.personalcontrol.center.core.design.IndustrialDetailHeader
import com.personalcontrol.center.core.design.IndustrialPillButton
import com.personalcontrol.center.core.design.IndustrialScreenFrame
import com.personalcontrol.center.core.design.IndustrialTypography
import com.personalcontrol.center.core.design.ServiceBrandIcons
import com.personalcontrol.center.domain.model.MuseAlert
import kotlinx.coroutines.delay

@Composable
fun IndustrialMuseContent(
    state: MuseAlertsUiState,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectFilter: (MuseFilter) -> Unit,
    onSelectAlert: (String) -> Unit,
    onToggleRead: (MuseAlert) -> Unit,
    onSendMessage: (String) -> Unit,
    onClearFeedback: () -> Unit,
    onShowFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val alert = state.selectedAlert
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val chatThread = remember(state.allAlerts) {
        state.allAlerts
            .filter { it.id.startsWith("muse_u_") || it.id.startsWith("muse_a_") }
            .sortedBy { it.createdAt }
    }
    val showThread = chatThread.isNotEmpty() && (alert == null || alert.id.startsWith("muse_"))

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

    LaunchedEffect(chatThread.size, state.isSending) {
        if (showThread && chatThread.isNotEmpty()) {
            listState.animateScrollToItem(chatThread.lastIndex)
        }
    }

    IndustrialScreenFrame {
        IndustrialDetailHeader(
            onBack = onBack,
            leadingIcon = ServiceBrandIcons.Muse,
            leadingIconTint = IndustrialColors.Orange,
            title = if (showThread) "Muse · Meta AI" else (alert?.let { "Muse · ${it.source.ifBlank { it.title }}" } ?: "Muse · Meta AI"),
            subtitle = if (showThread) "MODELO · ${state.activeModel.uppercase()}" else (alert?.let { "ALERTA · ${it.category.uppercase()}" } ?: "META MODEL API · ${state.activeModel.uppercase()}"),
            isMonoTitle = false,
            trailing = {
                if (alert != null && !alert.id.startsWith("muse_u_")) {
                    val validUrl = alert.sourceUrl?.takeIf {
                        it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
                    }
                    if (validUrl != null) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(IndustrialColors.PillBg)
                                .border(BorderStroke(1.dp, IndustrialColors.ScreenBorder), CircleShape)
                                .clickable {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(validUrl)))
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Abrir origem",
                                tint = IndustrialColors.TextMuted,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                    }
                    IndustrialPillButton(
                        label = if (alert.isRead) "Lido" else "Marcar como lido",
                        active = alert.isRead,
                        onClick = { onToggleRead(alert) },
                    )
                }
                IndustrialPillButton(
                    label = "API / Chave",
                    onClick = onOpenSettings,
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
                    .border(BorderStroke(1.dp, IndustrialColors.Orange), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = state.feedbackMessage.orEmpty(),
                    style = IndustrialTypography.bodySm.copy(color = IndustrialColors.TextPrimary),
                )
            }
        }

        // Switcher row when external webhook alerts exist alongside chat
        val externalAlerts = remember(state.allAlerts) {
            state.allAlerts.filterNot { it.id.startsWith("muse_u_") || it.id.startsWith("muse_a_") }
        }
        if (externalAlerts.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IndustrialPillButton(
                    label = "Todos (${state.allAlerts.size})",
                    primary = state.filter == MuseFilter.ALL,
                    onClick = { onSelectFilter(MuseFilter.ALL) },
                )
                IndustrialPillButton(
                    label = "Não lidos (${state.unreadCount})",
                    primary = state.filter == MuseFilter.UNREAD,
                    onClick = { onSelectFilter(MuseFilter.UNREAD) },
                )
                externalAlerts.take(6).forEach { item ->
                    IndustrialPillButton(
                        label = item.title.take(22),
                        active = item.id == alert?.id,
                        onClick = { onSelectAlert(item.id) },
                    )
                }
            }
        }

        // Chat Thread
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when {
                showThread -> {
                    items(chatThread, key = { it.id }) { msg ->
                        val isUser = msg.id.startsWith("muse_u_")
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart,
                        ) {
                            Column(
                                modifier = Modifier
                                    .widthIn(max = 560.dp)
                                    .clip(
                                        if (isUser) {
                                            RoundedCornerShape(topStart = 14.dp, topEnd = 4.dp, bottomEnd = 14.dp, bottomStart = 14.dp)
                                        } else {
                                            RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 14.dp)
                                        },
                                    )
                                    .background(if (isUser) IndustrialColors.SurfaceActive else IndustrialColors.Surface)
                                    .border(
                                        BorderStroke(1.dp, if (isUser) IndustrialColors.Orange else IndustrialColors.SurfaceBorder),
                                        if (isUser) {
                                            RoundedCornerShape(topStart = 14.dp, topEnd = 4.dp, bottomEnd = 14.dp, bottomStart = 14.dp)
                                        } else {
                                            RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 14.dp)
                                        },
                                    )
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (isUser) "VOCÊ" else msg.source.uppercase(),
                                        style = IndustrialTypography.monoSm.copy(
                                            color = if (isUser) IndustrialColors.Gold else IndustrialColors.Orange,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = TimeFormatters.formatClock(msg.createdAt),
                                        style = IndustrialTypography.monoSm.copy(color = IndustrialColors.TextMuted),
                                    )
                                }
                                Text(text = msg.fullDescription, style = IndustrialTypography.bodyMd)
                            }
                        }
                    }
                    if (state.isSending) {
                        item {
                            Text(
                                text = "MUSE PENSANDO…",
                                style = IndustrialTypography.monoSm.copy(color = IndustrialColors.Orange),
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                        }
                    }
                }
                alert != null -> {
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
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = alert.source.ifBlank { alert.category }.uppercase(),
                                        style = IndustrialTypography.monoSm.copy(
                                            color = IndustrialColors.Orange,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = TimeFormatters.formatClock(alert.createdAt),
                                        style = IndustrialTypography.monoSm.copy(color = IndustrialColors.TextMuted),
                                    )
                                }
                                Text(text = alert.title, style = IndustrialTypography.titleMd)
                                Text(text = alert.fullDescription.ifBlank { alert.preview }, style = IndustrialTypography.bodyMd)
                            }
                        }
                    }
                }
                else -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 20.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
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
                                    text = "MUSE · META MODEL API",
                                    style = IndustrialTypography.monoSm.copy(
                                        color = IndustrialColors.Orange,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                                Text(
                                    text = "Configure sua Meta Model API Key (LLM_... de dev.meta.ai) em Ajustes → Muse & Dot e envie uma mensagem abaixo para conversar com a Muse (${state.activeModel}).",
                                    style = IndustrialTypography.bodyMd.copy(color = IndustrialColors.TextPrimary),
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Bottom composer bar with real voice input + Meta Muse API send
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
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale sua mensagem para a Muse")
                        }
                        runCatching { speechLauncher.launch(intent) }
                            .onFailure { onShowFeedback("Reconhecimento de voz indisponível neste aparelho") }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Microfone",
                    tint = IndustrialColors.Orange,
                    modifier = Modifier.size(16.dp),
                )
            }
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (draft.isEmpty()) {
                    Text(
                        text = if (state.isSending) "Aguardando resposta da Muse…" else "Digite ou dite uma mensagem para a Muse…",
                        style = IndustrialTypography.bodyMd.copy(color = IndustrialColors.TextDim),
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    enabled = !state.isSending,
                    textStyle = IndustrialTypography.bodyMd,
                    cursorBrush = SolidColor(IndustrialColors.Orange),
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
