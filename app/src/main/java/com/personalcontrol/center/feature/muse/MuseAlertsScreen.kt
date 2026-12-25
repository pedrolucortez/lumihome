package com.personalcontrol.center.feature.muse

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.common.TimeFormatters
import com.personalcontrol.center.core.design.ServiceBrandIcons
import com.personalcontrol.center.core.datastore.AppThemeStyle
import com.personalcontrol.center.core.design.EmptyWidgetHint
import com.personalcontrol.center.core.design.LocalAppThemeStyle
import com.personalcontrol.center.core.design.ScreenCompactHeader
import com.personalcontrol.center.core.design.StandByColors
import com.personalcontrol.center.core.design.StandByFilterPill
import com.personalcontrol.center.core.design.StandByTypography
import com.personalcontrol.center.core.design.StandByWidgetCard
import com.personalcontrol.center.core.design.StatusPill
import com.personalcontrol.center.domain.model.MuseAlert

@Composable
fun MuseAlertsScreen(
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    viewModel: MuseAlertsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val accent = if (com.personalcontrol.center.core.design.LocalAppThemeStyle.current == com.personalcontrol.center.core.datastore.AppThemeStyle.MESA) com.personalcontrol.center.core.design.MesaColors.Green else StandByColors.MuseAccent
    val isIndustrial = LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED
    if (isIndustrial) {
        IndustrialMuseContent(
            state = state,
            onBack = onBack,
            onOpenSettings = onOpenSettings,
            onSelectFilter = viewModel::selectFilter,
            onSelectAlert = viewModel::selectAlert,
            onToggleRead = viewModel::toggleRead,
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
            title = "Alertas do Muse",
            accentColor = accent,
            subtitle = "${state.allAlerts.size} alerta(s)",
            onBack = onBack,
            trailing = {
                if (state.unreadCount > 0) {
                    StatusPill(text = "${state.unreadCount} não lido(s)", color = accent)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = StandByColors.SurfacePrimary,
                        border = BorderStroke(0.7.dp, StandByColors.BorderSubtle),
                        modifier = Modifier
                            .height(24.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = viewModel::markAllRead),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.DoneAll, contentDescription = null, tint = StandByColors.TextSecondary, modifier = Modifier.size(12.dp))
                            Text("Ler todos", fontSize = 9.5.sp, color = StandByColors.TextSecondary)
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = 0.14f),
                    border = BorderStroke(0.7.dp, accent.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .height(24.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenSettings),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
                        Text("Webhook/FCM", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = accent)
                    }
                }
            },
        )

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isLandscape = maxWidth >= 560.dp
            if (isLandscape) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MuseListColumn(
                        state = state,
                        accent = accent,
                        onSelectFilter = viewModel::selectFilter,
                        onSelectAlert = viewModel::selectAlert,
                        modifier = Modifier.weight(0.42f).fillMaxHeight(),
                    )
                    MuseDetailColumn(
                        alert = state.selectedAlert,
                        accent = accent,
                        onToggleRead = viewModel::toggleRead,
                        onOpenSettings = onOpenSettings,
                        modifier = Modifier.weight(0.58f).fillMaxHeight(),
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MuseListColumn(
                        state = state,
                        accent = accent,
                        onSelectFilter = viewModel::selectFilter,
                        onSelectAlert = viewModel::selectAlert,
                        modifier = Modifier.fillMaxWidth().height(260.dp),
                    )
                    MuseDetailColumn(
                        alert = state.selectedAlert,
                        accent = accent,
                        onToggleRead = viewModel::toggleRead,
                        onOpenSettings = onOpenSettings,
                        modifier = Modifier.fillMaxWidth().height(280.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MuseListColumn(
    state: MuseAlertsUiState,
    accent: Color,
    onSelectFilter: (MuseFilter) -> Unit,
    onSelectAlert: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    StandByWidgetCard(modifier = modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StandByFilterPill(
                label = MuseFilter.ALL.label,
                selected = state.filter == MuseFilter.ALL,
                accentColor = accent,
                count = state.allAlerts.size,
                onClick = { onSelectFilter(MuseFilter.ALL) },
            )
            StandByFilterPill(
                label = MuseFilter.UNREAD.label,
                selected = state.filter == MuseFilter.UNREAD,
                accentColor = accent,
                count = state.unreadCount,
                onClick = { onSelectFilter(MuseFilter.UNREAD) },
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (state.filteredAlerts.isEmpty()) {
            Spacer(modifier = Modifier.weight(1f))
            EmptyWidgetHint(
                text = "Nenhum alerta recebido. Configure um endpoint webhook ou Firebase Cloud Messaging em Ajustes.",
                accent = accent,
            )
            Spacer(modifier = Modifier.weight(1f))
        } else {
            val activeId = state.selectedAlert?.id
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(state.filteredAlerts, key = { it.id }) { alert ->
                    val selected = alert.id == activeId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (selected) accent.copy(alpha = 0.14f) else StandByColors.SurfaceSecondary)
                            .border(
                                0.7.dp,
                                if (selected) accent.copy(alpha = 0.45f) else StandByColors.BorderSubtle,
                                RoundedCornerShape(11.dp),
                            )
                            .clickable { onSelectAlert(alert.id) }
                            .padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(22.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = ServiceBrandIcons.Muse,
                                contentDescription = alert.category,
                                tint = accent,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                if (!alert.isRead) {
                                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(accent))
                                }
                                Text(
                                    text = alert.title,
                                    style = StandByTypography.titleSmall,
                                    color = if (!alert.isRead) StandByColors.TextPrimary else StandByColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Text(
                                text = alert.preview.ifBlank { alert.fullDescription },
                                style = StandByTypography.bodySmall,
                                color = StandByColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${alert.category} • ${TimeFormatters.formatShortDate(alert.createdAt)} ${TimeFormatters.formatClock(alert.createdAt)}",
                                style = StandByTypography.labelSmall,
                                color = StandByColors.TextTertiary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MuseDetailColumn(
    alert: MuseAlert?,
    accent: Color,
    onToggleRead: (MuseAlert) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    StandByWidgetCard(modifier = modifier, accentColor = accent) {
        if (alert == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(18.dp),
                ) {
                    Icon(
                        imageVector = ServiceBrandIcons.Muse,
                        contentDescription = null,
                        tint = accent.copy(alpha = 0.6f),
                        modifier = Modifier.size(28.dp),
                    )
                    Text("Selecione ou aguarde um alerta", style = StandByTypography.titleMedium)
                    Text(
                        "A plataforma Muse não possui API pública universal. Use o adaptador de webhook HTTP ou push via Firebase Cloud Messaging.",
                        style = StandByTypography.bodySmall,
                        color = StandByColors.TextSecondary,
                    )
                    Button(
                        onClick = onOpenSettings,
                        modifier = Modifier.height(34.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent.copy(alpha = 0.18f),
                            contentColor = accent,
                        ),
                    ) {
                        Text("Configurar integração", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatusPill(text = alert.category, color = accent)
                StatusPill(
                    text = if (alert.isRead) "Lido" else "Não lido",
                    color = if (alert.isRead) StandByColors.TextTertiary else StandByColors.Success,
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "${TimeFormatters.formatShortDate(alert.createdAt)} • ${TimeFormatters.formatClock(alert.createdAt)}",
                    style = StandByTypography.labelSmall,
                    color = StandByColors.TextSecondary,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = alert.title, style = StandByTypography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                text = "Origem: ${alert.source}",
                style = StandByTypography.labelMedium,
                color = StandByColors.TextTertiary,
                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StandByColors.SurfaceSecondary)
                    .padding(10.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = alert.fullDescription.ifBlank { alert.preview },
                    style = StandByTypography.bodyMedium,
                    color = StandByColors.TextPrimary,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { onToggleRead(alert) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.copy(alpha = 0.2f),
                        contentColor = accent,
                    ),
                    modifier = Modifier.height(34.dp),
                ) {
                    Icon(
                        imageVector = if (alert.isRead) Icons.Rounded.MarkEmailUnread else Icons.Rounded.MarkEmailRead,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.size(5.dp))
                    Text(
                        text = if (alert.isRead) "Marcar não lido" else "Marcar lido",
                        fontSize = 11.sp,
                    )
                }
                val validUrl = alert.sourceUrl?.takeIf {
                    it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
                }
                if (validUrl != null) {
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(validUrl)))
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StandByColors.SurfaceSecondary,
                            contentColor = StandByColors.TextPrimary,
                        ),
                        modifier = Modifier.height(34.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.size(5.dp))
                        Text("Abrir origem", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}
