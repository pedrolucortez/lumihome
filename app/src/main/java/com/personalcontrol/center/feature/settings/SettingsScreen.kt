package com.personalcontrol.center.feature.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.personalcontrol.center.core.datastore.IdleTimeout
import com.personalcontrol.center.core.datastore.RestDisplayMode
import com.personalcontrol.center.core.datastore.RestChangeInterval
import com.personalcontrol.center.core.datastore.RestBackground
import com.personalcontrol.center.core.design.thumbnailRes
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.BuildConfig
import com.personalcontrol.center.core.common.LogLevel
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.common.SoundEvent
import com.personalcontrol.center.core.common.TonePreset
import com.personalcontrol.center.core.common.TimeFormatters
import com.personalcontrol.center.core.datastore.UserPreferences
import com.personalcontrol.center.core.datastore.AppThemeStyle
import com.personalcontrol.center.core.datastore.MesaAccent
import com.personalcontrol.center.core.datastore.MesaWallpaper
import com.personalcontrol.center.core.design.thumbnailResource
import com.personalcontrol.center.core.design.IndustrialColors
import com.personalcontrol.center.core.design.LocalAppThemeStyle
import com.personalcontrol.center.core.design.MesaColors
import com.personalcontrol.center.core.design.MesaDestination
import com.personalcontrol.center.core.design.MesaFrame
import com.personalcontrol.center.core.design.MesaCard
import com.personalcontrol.center.core.design.MesaText
import com.personalcontrol.center.core.design.MesaPill
import com.personalcontrol.center.core.datastore.BrightnessMode
import com.personalcontrol.center.core.datastore.UiScale
import com.personalcontrol.center.core.design.ScreenCompactHeader
import com.personalcontrol.center.core.design.StandByColors
import com.personalcontrol.center.core.design.StandByFilterPill
import com.personalcontrol.center.core.design.StandByToggle
import com.personalcontrol.center.core.design.StandByTypography
import com.personalcontrol.center.core.design.StandByWidgetCard
import com.personalcontrol.center.core.design.StatusPill
import com.personalcontrol.center.core.design.serviceIcon
import com.personalcontrol.center.core.security.OAuthCallbackManager
import com.personalcontrol.center.core.synchronization.SyncState
import com.personalcontrol.center.domain.model.ServiceSyncStatus
import com.personalcontrol.center.feature.lumihome.HomeAssistantSettings
import com.personalcontrol.center.feature.lumihome.LiveHome
import com.personalcontrol.center.feature.lumihome.LumiHomeViewModel
import com.personalcontrol.center.integrations.dot.DotBackendClient
import com.personalcontrol.center.integrations.muse.MuseWebhookClient
import kotlinx.coroutines.delay

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.feedbackMessage) {
        if (state.feedbackMessage != null) {
            delay(3_200L)
            viewModel.clearFeedback()
        }
    }

    if (LocalAppThemeStyle.current == AppThemeStyle.MESA) {
        MesaSettingsContent(state, viewModel, onBack)
        return
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ScreenCompactHeader(
            title = "Ajustes & Central de Sincronização",
            accentColor = StandByColors.CodexAccent,
            subtitle = state.selectedCategory.label,
            onBack = onBack,
            trailing = {
                if (state.selectedCategory == SettingsCategory.SYNC) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = StandByColors.CodexAccent.copy(alpha = 0.16f),
                        border = BorderStroke(0.7.dp, StandByColors.CodexAccent.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .height(24.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = viewModel::syncAll),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = StandByColors.CodexAccent, modifier = Modifier.size(12.dp))
                            Text("Atualizar tudo", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = StandByColors.CodexAccent)
                        }
                    }
                }
            },
        )

        AnimatedVisibility(visible = state.feedbackMessage != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = StandByColors.CodexAccent.copy(alpha = 0.14f),
                border = BorderStroke(0.6.dp, StandByColors.CodexAccent.copy(alpha = 0.35f)),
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
                    StandByWidgetCard(
                        modifier = Modifier.weight(0.34f).fillMaxHeight(),
                        contentPadding = 8.dp,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            SettingsCategory.entries.forEach { cat ->
                                val selected = state.selectedCategory == cat
                                val isIndustrial = LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED
                                val activeColor = if (isIndustrial) IndustrialColors.Orange else StandByColors.CodexAccent
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (selected) activeColor.copy(alpha = 0.20f) else Color.Transparent,
                                        )
                                        .clickable { viewModel.selectCategory(cat) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(22.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) activeColor else Color.Transparent),
                                    )
                                    Text(
                                        text = cat.label,
                                        fontSize = 15.sp,
                                        lineHeight = 20.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = StandByColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    StandByWidgetCard(
                        modifier = Modifier.weight(0.66f).fillMaxHeight(),
                        contentPadding = 10.dp,
                    ) {
                        SettingsDetailContent(state = state, viewModel = viewModel)
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SettingsCategory.entries.forEach { cat ->
                            StandByFilterPill(
                                label = cat.label,
                                selected = state.selectedCategory == cat,
                                accentColor = StandByColors.CodexAccent,
                                onClick = { viewModel.selectCategory(cat) },
                            )
                        }
                    }
                    StandByWidgetCard(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        SettingsDetailContent(state = state, viewModel = viewModel)
                    }
                }
            }
        }
    }
}

@Composable
private fun MesaSettingsContent(state: SettingsUiState, vm: SettingsViewModel, onBack: () -> Unit) {
    var detail by remember { mutableStateOf(false) }
    var wallpaperPicker by remember { mutableStateOf(false) }
    BackHandler(enabled = detail || wallpaperPicker) {
        if (wallpaperPicker) wallpaperPicker = false else detail = false
    }
    fun open(category: SettingsCategory) { vm.selectCategory(category); detail = true }
    MesaFrame(MesaDestination.SETTINGS) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MesaText(if (wallpaperPicker) "Papel de parede" else if (detail) state.selectedCategory.label else "Configurações", 20, bold = true,
                modifier = Modifier.weight(1f))
            MesaPill(if (detail || wallpaperPicker) "Voltar" else "Fechar") {
                if (wallpaperPicker) wallpaperPicker = false else if (detail) detail = false else onBack()
            }
        }
        state.feedbackMessage?.let { MesaText(it, 12, MesaColors.Green, lines = 2) }
        if (wallpaperPicker) {
            MesaWallpaperPicker(state.preferences.mesaWallpaper, vm::setMesaWallpaper, Modifier.fillMaxWidth().weight(1f))
        } else if (detail) {
            MesaCard(Modifier.fillMaxWidth().weight(1f)) { SettingsDetailContent(state, vm) }
        } else {
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                MesaCard(Modifier.weight(1f).fillMaxHeight()) {
                    MesaText("Integrações e Turno", 17, bold = true)
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf(SettingsCategory.HOME_ASSISTANT, SettingsCategory.REDMINE, SettingsCategory.CALENDAR,
                            SettingsCategory.REMINDERS, SettingsCategory.SYNC, SettingsCategory.SPOTIFY).forEach {
                            MesaSettingsLink(it.label) { open(it) }
                        }
                    }
                }
                MesaCard(Modifier.weight(1f).fillMaxHeight()) {
                    MesaText("Foco, Senha e Tela", 17, bold = true)
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        MesaText("Tema da interface", 13, MesaColors.Muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            AppThemeStyle.entries.forEach { style ->
                                MesaPill(style.label, state.preferences.themeStyle == style) { vm.setThemeStyle(style) }
                            }
                        }
                        MesaText("Cor principal do Mesa", 13, MesaColors.Muted)
                        MesaAccentPicker(state.preferences.mesaAccent, vm::setMesaAccent)
                        MesaSettingsLink("Papel de parede · ${state.preferences.mesaWallpaper.label}") { wallpaperPicker = true }
                        MesaSettingsToggle("Proteção AMOLED", "Proteção contra marcas na tela",
                            state.preferences.oledBurnInProtection, vm::setOledProtection)
                        MesaSettingsToggle("Animações", "Transições da interface",
                            state.preferences.animationsEnabled, vm::setAnimationsEnabled)
                        MesaSettingsToggle("Tela de descanso", "Ativação automática",
                            state.preferences.standByModeEnabled, vm::setStandByMode)
                        SettingsCategory.entries.filter { it !in setOf(SettingsCategory.HOME_ASSISTANT,
                            SettingsCategory.REDMINE, SettingsCategory.CALENDAR, SettingsCategory.REMINDERS,
                            SettingsCategory.SYNC, SettingsCategory.SPOTIFY) }.forEach {
                            MesaSettingsLink(it.label) { open(it) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MesaWallpaperPicker(selected: MesaWallpaper, onSelect: (MesaWallpaper) -> Unit, modifier: Modifier = Modifier) {
    val accent = MesaColors.Green
    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        items(MesaWallpaper.entries) { wallpaper ->
            val shape = RoundedCornerShape(12.dp)
            Column(Modifier.clip(shape).background(MesaColors.Panel)
                .border(if (wallpaper == selected) 2.dp else 1.dp,
                    if (wallpaper == selected) accent else MesaColors.Border, shape)
                .clickable { onSelect(wallpaper) }.padding(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Image(painterResource(wallpaper.thumbnailResource), contentDescription = null,
                    modifier = Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop)
                Row(Modifier.fillMaxWidth().padding(horizontal = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    MesaText(wallpaper.label, 13, bold = wallpaper == selected, modifier = Modifier.weight(1f))
                    if (wallpaper == selected) MesaText("Ativo", 11, accent)
                }
            }
        }
    }
}

@Composable
private fun MesaAccentPicker(selected: MesaAccent, onSelect: (MesaAccent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        MesaAccent.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { accent ->
                    val shape = RoundedCornerShape(10.dp)
                    Row(Modifier.weight(1f).clip(shape).background(MesaColors.Tile)
                        .border(if (selected == accent) 2.dp else 1.dp,
                            if (selected == accent) Color(accent.rgb) else MesaColors.Border, shape)
                        .clickable { onSelect(accent) }.padding(horizontal = 7.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(16.dp).clip(CircleShape).background(Color(accent.rgb)))
                        MesaText(accent.label, 12, bold = selected == accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun MesaSettingsLink(label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MesaColors.Tile)
        .clickable(onClick = onClick).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        MesaText(label, 14, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.ChevronRight, null, Modifier.size(17.dp), tint = MesaColors.Muted)
    }
}

@Composable
private fun MesaSettingsToggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MesaColors.Tile)
        .clickable { onChange(!checked) }.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            MesaText(title, 14)
            MesaText(subtitle, 11, MesaColors.Muted)
        }
        Switch(checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = MesaColors.Green))
    }
}

@Composable
private fun SettingsDetailContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    val context = LocalContext.current
    when (state.selectedCategory) {
        SettingsCategory.SYNC -> SyncCenterPanel(state = state, viewModel = viewModel)
        SettingsCategory.APPEARANCE -> AppearancePanel(state = state, viewModel = viewModel)
        SettingsCategory.SOUNDS -> SoundsPanel(state = state, viewModel = viewModel)
        SettingsCategory.WIDGETS -> WidgetsSettingsPanel(state = state, viewModel = viewModel)
        SettingsCategory.HOME_ASSISTANT -> HomeAssistantPanel()
        SettingsCategory.CODEX -> CodexConfigPanel(state = state, viewModel = viewModel)
        SettingsCategory.SPOTIFY -> SpotifyConfigPanel(state = state, viewModel = viewModel, onConnect = { viewModel.startSpotifyOAuth(context) })
        SettingsCategory.CALENDAR -> CalendarConfigPanel(state = state, viewModel = viewModel, onConnect = { viewModel.startGoogleOAuth(context) })
        SettingsCategory.REDMINE -> RedmineConfigPanel(state = state, viewModel = viewModel)
        SettingsCategory.REMINDERS -> RemindersConfigPanel(state = state, viewModel = viewModel, onConnect = { viewModel.startMicrosoftOAuth(context) })
        SettingsCategory.MUSE_DOT -> MuseDotConfigPanel(state = state, viewModel = viewModel)
        SettingsCategory.SYSTEM -> SystemDiagnosticsPanel(state = state, viewModel = viewModel)
    }
}

@Composable
private fun HomeAssistantPanel(home: LumiHomeViewModel = hiltViewModel()) {
    val message by home.message.collectAsStateWithLifecycle()
    LaunchedEffect(message) {
        if (message != null) {
            delay(3_200L)
            home.clearMessage()
        }
    }
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        message?.let { Text(it, style = StandByTypography.labelMedium, color = StandByColors.TextPrimary) }
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LiveHome(home)
            HomeAssistantSettings(home)
        }
    }
}

@Composable
private fun SyncCenterPanel(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InlineToggle("Modo Econômico", state.preferences.ecoModeEnabled, StandByColors.RemindersAccent, viewModel::setEcoMode, Modifier.weight(1f))
            InlineToggle("Dados móveis", state.preferences.allowMobileDataSync, StandByColors.DotAccent, viewModel::setAllowMobileDataSync, Modifier.weight(1f))
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            items(state.syncStatuses, key = { it.service.name }) { status ->
                SyncServiceRow(
                    status = status,
                    onRefresh = { viewModel.syncOne(status.service) },
                    onTest = { viewModel.testOne(status.service) },
                    onDisconnect = { viewModel.disconnect(status.service) },
                    onConfigure = {
                        val target = when (status.service) {
                            ServiceType.CODEX -> SettingsCategory.CODEX
                            ServiceType.SPOTIFY -> SettingsCategory.SPOTIFY
                            ServiceType.CALENDAR -> SettingsCategory.CALENDAR
                            ServiceType.REDMINE -> SettingsCategory.REDMINE
                            ServiceType.MUSE, ServiceType.DOT -> SettingsCategory.MUSE_DOT
                            ServiceType.REMINDERS -> SettingsCategory.REMINDERS
                        }
                        viewModel.selectCategory(target)
                    },
                )
            }
        }
    }
}

@Composable
private fun SyncServiceRow(
    status: ServiceSyncStatus,
    onRefresh: () -> Unit,
    onTest: () -> Unit,
    onDisconnect: () -> Unit,
    onConfigure: () -> Unit,
) {
    val accent = StandByColors.accentFor(status.service)
    val stateColor = when (status.state) {
        SyncState.SYNCED -> StandByColors.Success
        SyncState.SYNCING -> StandByColors.DotAccent
        SyncState.ERROR -> StandByColors.Danger
        SyncState.AWAITING_AUTH -> StandByColors.MuseAccent
        SyncState.STALE -> StandByColors.Warning
        SyncState.DISCONNECTED -> StandByColors.TextTertiary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StandByColors.SurfaceSecondary)
            .border(0.6.dp, StandByColors.BorderSubtle, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)).background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(serviceIcon(status.service), contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(status.service.shortName, style = StandByTypography.titleSmall)
                StatusPill(status.state.label, stateColor)
            }
            Text(
                text = status.lastError?.take(60)
                    ?: "Últ.: ${TimeFormatters.formatRelative(status.lastSyncedAt)} · Auth: ${status.authState}",
                style = StandByTypography.labelSmall,
                color = if (status.lastError != null) StandByColors.Danger else StandByColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        MiniBtn("Testar", StandByColors.DotAccent, onTest)
        MiniBtn("Sync", accent, onRefresh)
        if (status.authState == "CONNECTED") {
            MiniBtn("Sair", StandByColors.Danger, onDisconnect)
        } else {
            MiniBtn("Conectar", StandByColors.RemindersAccent, onConfigure)
        }
    }
}

@Composable
private fun AppearancePanel(state: SettingsUiState, viewModel: SettingsViewModel) {
    val prefs = state.preferences
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Tema / Layout da Interface", style = StandByTypography.labelMedium, color = StandByColors.TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AppThemeStyle.entries.forEach { style ->
                StandByFilterPill(
                    label = style.label,
                    selected = prefs.themeStyle == style,
                    accentColor = IndustrialColors.Orange,
                    onClick = { viewModel.setThemeStyle(style) },
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text("Tamanho da fonte", style = StandByTypography.labelMedium, color = StandByColors.TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            UiScale.entries.forEach { scale ->
                StandByFilterPill(
                    label = scale.label,
                    selected = prefs.uiScale == scale,
                    accentColor = StandByColors.DotAccent,
                    onClick = { viewModel.setUiScale(scale) },
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text("Rotina & Expediente", style = StandByTypography.titleSmall, color = StandByColors.CodexAccent)
        ToggleRow("Modo Trabalho / Noite (08h–18h)", prefs.autoWorkNightModeEnabled, viewModel::setAutoWorkNightMode)
        Text(
            text = "Redmine atualiza a cada 15s no expediente e 5m fora do expediente.",
            style = StandByTypography.labelSmall,
            color = StandByColors.TextTertiary,
        )
        Text("Horário do lembrete \"Fechar dia\"", style = StandByTypography.labelMedium, color = StandByColors.TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(17 to 30, 17 to 45, 18 to 0, 18 to 30).forEach { (h, m) ->
                StandByFilterPill(
                    label = "%02d:%02d".format(h, m),
                    selected = prefs.endOfDayHour == h && prefs.endOfDayMinute == m,
                    accentColor = StandByColors.MuseAccent,
                    onClick = { viewModel.setEndOfDayTime(h, m) },
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text("Tela e modo descanso", style = StandByTypography.titleSmall, color = StandByColors.CodexAccent)
        DisplaySettingsContent(prefs, viewModel)
    }
}

/** Controles compartilhados de descanso, energia e aparência da tela. */
@Composable
fun DisplaySettingsContent(prefs: UserPreferences, viewModel: SettingsViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ToggleRow("Modo Painel (tela ligada com FLAG_KEEP_SCREEN_ON)", prefs.standByModeEnabled, viewModel::setStandByMode)
        ToggleRow("Modo Econômico (reduz sincronizações e animações)", prefs.ecoModeEnabled, viewModel::setEcoMode)
        ToggleRow("Proteção OLED anti-burn-in", prefs.oledBurnInProtection, viewModel::setOledProtection)
        ToggleRow("Brilho noturno automático (22h – 07h)", prefs.autoNightDimEnabled, viewModel::setAutoNightDim)
        AccentButton(
            label = "Testar Modo Espera (AMOLED)",
            accent = IndustrialColors.Orange,
            onClick = viewModel::triggerIdleStandbyTest,
        )
        Text(
            text = "Abre a tela de espera para testar a aparência selecionada.",
            style = StandByTypography.labelSmall,
            color = StandByColors.TextTertiary,
        )
        Spacer(Modifier.height(4.dp))
        Text("Tempo sem interação para entrar em espera", style = StandByTypography.labelMedium, color = StandByColors.TextSecondary)
        IdleTimeout.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { timeout ->
                    StandByFilterPill(
                        label = timeout.label,
                        selected = prefs.idleTimeout == timeout,
                        accentColor = StandByColors.DotAccent,
                        onClick = { viewModel.setIdleTimeout(timeout) },
                    )
                }
            }
        }
        Text("Modo ao entrar em espera", style = StandByTypography.labelMedium, color = StandByColors.TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RestDisplayMode.entries.forEach { mode ->
                StandByFilterPill(
                    label = mode.label,
                    selected = prefs.restDisplayMode == mode,
                    accentColor = StandByColors.DotAccent,
                    onClick = { viewModel.setRestDisplayMode(mode) },
                )
            }
        }
        Text(
            "O modo escolhido é ativado após ${prefs.idleTimeout.label} sem interação.",
            style = StandByTypography.labelSmall, color = StandByColors.TextTertiary,
        )
        Text("Tamanho da hora no descanso", style = StandByTypography.labelMedium, color = StandByColors.TextSecondary)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            com.personalcontrol.center.core.datastore.RestTimeSize.entries.forEach { size ->
                StandByFilterPill(label = size.label, selected = prefs.restTimeSize == size,
                    accentColor = StandByColors.DotAccent, onClick = { viewModel.setRestTimeSize(size) })
            }
        }
        Text("Fundos do modo descanso", style = StandByTypography.labelMedium, color = StandByColors.TextSecondary)
        ToggleRow("Troca aleatória de fundos", prefs.restRandomEnabled, viewModel::setRestRandomEnabled)
        if (prefs.restRandomEnabled) {
            Text("Intervalo entre fundos", style = StandByTypography.labelMedium, color = StandByColors.TextSecondary)
            RestChangeInterval.entries.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { interval ->
                        StandByFilterPill(
                            label = interval.label,
                            selected = prefs.restChangeInterval == interval,
                            accentColor = StandByColors.DotAccent,
                            onClick = { viewModel.setRestChangeInterval(interval) },
                        )
                    }
                }
            }
            Text("Selecione os fundos que participam do sorteio.", style = StandByTypography.labelSmall, color = StandByColors.TextTertiary)
            StandByFilterPill(
                label = "Selecionar todos",
                selected = prefs.restRandomBackgrounds.size == RestBackground.entries.size,
                accentColor = StandByColors.DotAccent,
                onClick = { viewModel.setRestRandomBackgrounds(RestBackground.entries.toSet()) },
            )
        } else {
            Text("Escolha a imagem exibida durante o descanso.", style = StandByTypography.labelSmall, color = StandByColors.TextTertiary)
        }
        RestBackground.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { background ->
                    val selected = if (prefs.restRandomEnabled) background in prefs.restRandomBackgrounds else prefs.restBackground == background
                    val shape = RoundedCornerShape(9.dp)
                    Column(
                        modifier = Modifier.weight(1f).clip(shape)
                            .border(1.dp, if (selected) StandByColors.DotAccent else StandByColors.BorderSubtle, shape)
                            .clickable {
                                if (prefs.restRandomEnabled) {
                                    val current = prefs.restRandomBackgrounds
                                    val updated = if (background in current) current - background else current + background
                                    if (updated.isNotEmpty()) viewModel.setRestRandomBackgrounds(updated)
                                } else viewModel.setRestBackground(background)
                            }.padding(4.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Image(
                            painterResource(background.thumbnailRes), contentDescription = null,
                            modifier = Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(5.dp)),
                            contentScale = ContentScale.Crop,
                        )
                        Text(background.label, style = StandByTypography.labelSmall,
                            color = if (selected) StandByColors.DotAccent else StandByColors.TextSecondary,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        ToggleRow("Animações suaves", prefs.animationsEnabled, viewModel::setAnimationsEnabled)

        Text("Brilho da janela (não altera sistema global)", style = StandByTypography.labelMedium, color = StandByColors.TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BrightnessMode.entries.forEach { mode ->
                StandByFilterPill(
                    label = mode.label,
                    selected = prefs.brightnessMode == mode,
                    accentColor = StandByColors.CodexAccent,
                    onClick = { viewModel.setBrightnessMode(mode) },
                )
            }
        }
        if (prefs.brightnessMode == BrightnessMode.MANUAL) {
            Slider(
                value = prefs.manualBrightness,
                onValueChange = viewModel::setManualBrightness,
                valueRange = 0.05f..1.0f,
                colors = SliderDefaults.colors(thumbColor = StandByColors.CodexAccent, activeTrackColor = StandByColors.CodexAccent),
            )
        }
    }
}

@Composable
private fun SoundsPanel(state: SettingsUiState, viewModel: SettingsViewModel) {
    val isIndustrial = LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED
    val accent = if (isIndustrial) IndustrialColors.Orange else StandByColors.CodexAccent
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Escolha um som para cada tipo de aviso. Tocar numa opção já mostra como ela soa. " +
                "Os sons usam o volume de notificação do aparelho.",
            style = StandByTypography.labelSmall,
            color = StandByColors.TextTertiary,
        )
        SoundEvent.entries.forEach { event ->
            val selected = state.preferences.toneFor(event)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(StandByColors.SurfaceSecondary)
                    .border(0.6.dp, StandByColors.BorderSubtle, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(event.label, style = StandByTypography.titleSmall, color = StandByColors.TextPrimary)
                        Text(event.description, style = StandByTypography.labelSmall, color = StandByColors.TextSecondary)
                    }
                    AccentButton("Ouvir", accent) { viewModel.previewTone(selected) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TonePreset.entries.forEach { tone ->
                        StandByFilterPill(
                            label = tone.label,
                            selected = selected == tone,
                            accentColor = accent,
                            onClick = { viewModel.setSoundTone(event, tone) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetsSettingsPanel(state: SettingsUiState, viewModel: SettingsViewModel) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text("Visibilidade e intervalo (app aberto)", style = StandByTypography.labelMedium, color = StandByColors.TextSecondary)
        ServiceType.entries.forEach { service ->
            val visible = service in state.preferences.visibleWidgets
            val intervalSec = state.preferences.syncIntervalsSeconds[service] ?: 0
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(StandByColors.SurfaceSecondary)
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(service.displayName, style = StandByTypography.bodyMedium, modifier = Modifier.weight(1f))
                if (!service.isLocalOnly) {
                    Text("${intervalSec}s", style = StandByTypography.labelSmall, color = StandByColors.TextTertiary)
                    MiniBtn("+30s", StandByColors.DotAccent) { viewModel.setSyncInterval(service, (intervalSec + 30).coerceAtMost(900)) }
                }
                StandByToggle(
                    checked = visible,
                    onCheckedChange = { viewModel.setWidgetVisible(service, it) },
                    accentColor = StandByColors.accentFor(service),
                )
            }
        }
    }
}

@Composable
private fun CodexConfigPanel(state: SettingsUiState, viewModel: SettingsViewModel) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("OpenAI Organization Usage/Costs API", style = StandByTypography.titleSmall, color = StandByColors.CodexAccent)
        SecretInputField(
            value = state.drafts.openAiKey,
            label = "OpenAI Admin API Key (sk-admin-...)",
            onChange = { v -> viewModel.updateDrafts { it.copy(openAiKey = v) } },
        )
        Text(
            "Limites de 5h e semanais da assinatura ChatGPT não existem na API pública; os tokens refletem apenas dados reais ou arquivos rollout-*.jsonl importados.",
            style = StandByTypography.labelSmall,
            color = StandByColors.TextTertiary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentButton("Salvar e testar", StandByColors.CodexAccent, viewModel::saveOpenAiAndTest)
            AccentButton("Desconectar", StandByColors.Danger) { viewModel.disconnect(ServiceType.CODEX) }
        }
    }
}

@Composable
private fun SpotifyConfigPanel(state: SettingsUiState, viewModel: SettingsViewModel, onConnect: () -> Unit) {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Spotify no celular (toca música direto · grátis)", style = StandByTypography.titleSmall, color = StandByColors.SpotifyAccent)
            StatusPill(
                text = if (state.hasNotificationAccess) "Ativo" else "Ativar",
                color = if (state.hasNotificationAccess) StandByColors.Success else StandByColors.MuseAccent,
            )
        }
        Text(
            "Lê capa, faixa e progresso e toca/controla o áudio direto no SM-A165M (funciona no Free e Premium, sem API Key).",
            style = StandByTypography.labelSmall,
            color = StandByColors.TextSecondary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentButton("Acesso às Notificações", StandByColors.SpotifyAccent) {
                runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                viewModel.refreshPermissionStates()
            }
            AccentButton("Abrir Spotify", StandByColors.DotAccent, viewModel::openSpotifyApp)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text("Opcional: Spotify Web API (OAuth 2.0 PKCE)", style = StandByTypography.labelMedium, color = StandByColors.TextSecondary)
        PlainInputField(
            value = state.drafts.spotifyClientId,
            label = "Spotify Client ID",
            onChange = { v -> viewModel.updateDrafts { it.copy(spotifyClientId = v) } },
        )
        Text("Redirect URI: ${OAuthCallbackManager.SPOTIFY_REDIRECT_URI}", style = StandByTypography.labelSmall, color = StandByColors.TextTertiary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentButton("Conectar OAuth", StandByColors.SpotifyAccent, onConnect)
            AccentButton("Testar", StandByColors.DotAccent) { viewModel.testOne(ServiceType.SPOTIFY) }
            AccentButton("Desconectar", StandByColors.Danger) { viewModel.disconnect(ServiceType.SPOTIFY) }
        }
    }
}

@Composable
private fun CalendarConfigPanel(state: SettingsUiState, viewModel: SettingsViewModel, onConnect: () -> Unit) {
    val calendarPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onCalendarPermissionResult(granted)
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Agenda nativa do celular (100% grátis)", style = StandByTypography.titleSmall, color = StandByColors.AgendaAccent)
            StatusPill(
                text = if (state.hasCalendarPermission) "Ativa" else "Permitir",
                color = if (state.hasCalendarPermission) StandByColors.Success else StandByColors.MuseAccent,
            )
        }
        Text(
            "Lê sua Google Agenda já sincronizada no Samsung SM-A165M — sem Google Cloud e sem API Key.",
            style = StandByTypography.labelSmall,
            color = StandByColors.TextSecondary,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AccentButton("Permitir Agenda", StandByColors.RemindersAccent) {
                calendarPermLauncher.launch(Manifest.permission.READ_CALENDAR)
            }
            AccentButton("Listar calendários", StandByColors.DotAccent, viewModel::loadCalendars)
            AccentButton("Sincronizar", StandByColors.AgendaAccent) { viewModel.syncOne(ServiceType.CALENDAR) }
        }
        if (state.availableCalendars.isNotEmpty()) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.availableCalendars.forEach { (id, name) ->
                    StandByFilterPill(
                        label = name,
                        selected = id in state.preferences.selectedCalendarIds,
                        accentColor = StandByColors.AgendaAccent,
                        onClick = { viewModel.toggleCalendarId(id) },
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text("Opcional: Google Calendar API (OAuth)", style = StandByTypography.labelMedium, color = StandByColors.TextSecondary)
        PlainInputField(
            value = state.drafts.googleClientId,
            label = "Google OAuth Client ID",
            onChange = { v -> viewModel.updateDrafts { it.copy(googleClientId = v) } },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentButton("Conectar Google", StandByColors.AgendaAccent, onConnect)
            AccentButton("Desconectar", StandByColors.Danger) { viewModel.disconnect(ServiceType.CALENDAR) }
        }
    }
}

@Composable
private fun RedmineConfigPanel(state: SettingsUiState, viewModel: SettingsViewModel) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Redmine REST API", style = StandByTypography.titleSmall, color = StandByColors.RedmineAccent)
        PlainInputField(
            value = state.drafts.redmineUrl,
            label = "URL base (https://redmine.exemplo.com)",
            onChange = { v -> viewModel.updateDrafts { it.copy(redmineUrl = v) } },
        )
        SecretInputField(
            value = state.drafts.redmineKey,
            label = "Redmine API Key",
            onChange = { v -> viewModel.updateDrafts { it.copy(redmineKey = v) } },
        )
        Text(
            text = "Sprint ativa: ${state.preferences.redmineActiveSprintName ?: "Automática (ao sincronizar)"}",
            style = StandByTypography.labelSmall,
            color = StandByColors.TextSecondary,
        )
        ToggleRow(
            label = "Apenas minhas tarefas da sprint no painel",
            checked = state.preferences.redmineOnlyMyIssues,
            onCheckedChange = viewModel::setRedmineOnlyMyIssues,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AccentButton("Salvar e testar", StandByColors.RedmineAccent, viewModel::saveRedmineAndTest)
            AccentButton("Sincronizar", StandByColors.DotAccent) { viewModel.syncOne(ServiceType.REDMINE) }
            AccentButton("Sprints", StandByColors.CodexAccent, viewModel::loadRedmineSprints)
            AccentButton("Desconectar", StandByColors.Danger) { viewModel.disconnect(ServiceType.REDMINE) }
        }
        if (state.availableRedmineSprints.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StandByFilterPill(
                    label = "Auto (Sprint atual)",
                    selected = state.preferences.redmineSelectedVersionId == null,
                    accentColor = StandByColors.RedmineAccent,
                    onClick = { viewModel.selectRedmineSprint(null) },
                )
                state.availableRedmineSprints.forEach { (id, name) ->
                    StandByFilterPill(
                        label = name,
                        selected = state.preferences.redmineSelectedVersionId == id,
                        accentColor = StandByColors.RedmineAccent,
                        onClick = { viewModel.selectRedmineSprint(id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RemindersConfigPanel(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onConnect: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "Lembretes da Apple via Microsoft To Do (Graph API)",
            style = StandByTypography.titleSmall,
            color = StandByColors.RemindersAccent,
        )
        PlainInputField(
            value = state.drafts.microsoftClientId,
            label = "Microsoft Application (Client) ID",
            onChange = { v -> viewModel.updateDrafts { it.copy(microsoftClientId = v) } },
        )
        Text(
            "Redirect URI: ${OAuthCallbackManager.MICROSOFT_REDIRECT_URI}",
            style = StandByTypography.labelSmall,
            color = StandByColors.TextSecondary,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AccentButton("Conectar Microsoft", StandByColors.RemindersAccent, onConnect)
            AccentButton("Listar listas", StandByColors.DotAccent, viewModel::loadTodoLists)
            AccentButton("Sincronizar", StandByColors.CodexAccent) { viewModel.syncOne(ServiceType.REMINDERS) }
            AccentButton("Desconectar", StandByColors.Danger) { viewModel.disconnect(ServiceType.REMINDERS) }
        }
        if (state.availableTodoLists.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StandByFilterPill(
                    label = "Todas as listas",
                    selected = state.preferences.selectedTodoListId == null,
                    accentColor = StandByColors.RemindersAccent,
                    onClick = { viewModel.selectTodoList(null) },
                )
                state.availableTodoLists.forEach { (id, name) ->
                    StandByFilterPill(
                        label = name,
                        selected = id == state.preferences.selectedTodoListId,
                        accentColor = StandByColors.RemindersAccent,
                        onClick = { viewModel.selectTodoList(id) },
                    )
                }
            }
        }
        Text(
            "No iPhone: Ajustes → Lembretes → Contas → Adicionar Conta → Outlook/Microsoft e ative Lembretes. Marcar, criar ou excluir aqui sincroniza nos dois lados (inclusive Siri).",
            style = StandByTypography.labelSmall,
            color = StandByColors.TextTertiary,
        )
    }
}

@Composable
private fun MuseDotConfigPanel(state: SettingsUiState, viewModel: SettingsViewModel) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Muse — Meta AI (api.meta.ai/v1)", style = StandByTypography.titleSmall, color = StandByColors.MuseAccent)
        SecretInputField(
            value = state.drafts.museMetaApiKey,
            label = "Meta Model API Key (LLM_... de dev.meta.ai)",
            onChange = { v -> viewModel.updateDrafts { it.copy(museMetaApiKey = v) } },
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MuseWebhookClient.AVAILABLE_MODELS.forEach { model ->
                StandByFilterPill(
                    label = model,
                    selected = state.preferences.museModel == model,
                    accentColor = StandByColors.MuseAccent,
                    onClick = { viewModel.setMuseModel(model) },
                )
            }
        }
        PlainInputField(
            value = state.drafts.museUrl,
            label = "Webhook Muse URL (opcional)",
            onChange = { v -> viewModel.updateDrafts { it.copy(museUrl = v) } },
        )
        SecretInputField(
            value = state.drafts.museToken,
            label = "Bearer Token Webhook Muse (opcional)",
            onChange = { v -> viewModel.updateDrafts { it.copy(museToken = v) } },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentButton("Salvar e testar Muse", StandByColors.MuseAccent, viewModel::saveMuseAndTest)
            AccentButton("Desconectar", StandByColors.Danger) { viewModel.disconnect(ServiceType.MUSE) }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text("Dot — ChatGPT (api.openai.com/v1)", style = StandByTypography.titleSmall, color = StandByColors.DotAccent)
        SecretInputField(
            value = state.drafts.dotOpenAiApiKey,
            label = "OpenAI Project API Key (sk-proj-...)",
            onChange = { v -> viewModel.updateDrafts { it.copy(dotOpenAiApiKey = v) } },
        )
        Text(
            text = "Chave sk-admin do Codex não serve para chat/voz; gere uma sk-proj em platform.openai.com/api-keys.",
            style = StandByTypography.labelSmall,
            color = StandByColors.TextTertiary,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DotBackendClient.AVAILABLE_MODELS.forEach { model ->
                StandByFilterPill(
                    label = model,
                    selected = state.preferences.dotModel == model,
                    accentColor = StandByColors.DotAccent,
                    onClick = { viewModel.setDotModel(model) },
                )
            }
        }
        PlainInputField(
            value = state.drafts.dotUrl,
            label = "Backend Dot URL (opcional)",
            onChange = { v -> viewModel.updateDrafts { it.copy(dotUrl = v) } },
        )
        SecretInputField(
            value = state.drafts.dotToken,
            label = "Bearer Token Backend Dot (opcional)",
            onChange = { v -> viewModel.updateDrafts { it.copy(dotToken = v) } },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentButton("Salvar e testar Dot", StandByColors.DotAccent, viewModel::saveDotAndTest)
            AccentButton("Desconectar", StandByColors.Danger) { viewModel.disconnect(ServiceType.DOT) }
        }
    }
}

@Composable
private fun SystemDiagnosticsPanel(state: SettingsUiState, viewModel: SettingsViewModel) {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Versão ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = StandByTypography.titleSmall)
                Text(
                    "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.SUPPORTED_ABIS.firstOrNull() ?: ""}",
                    style = StandByTypography.labelSmall,
                    color = StandByColors.TextSecondary,
                )
            }
            MiniBtn("Bateria", StandByColors.RemindersAccent) {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }
            MiniBtn("Limpar logs", StandByColors.TextSecondary, viewModel::clearLogs)
        }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(StandByColors.SurfaceSecondary)
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (state.logs.isEmpty()) {
                item { Text("Sem logs registrados.", style = StandByTypography.labelSmall) }
            } else {
                items(state.logs) { entry ->
                    val color = when (entry.level) {
                        LogLevel.ERROR -> StandByColors.Danger
                        LogLevel.WARN -> StandByColors.MuseAccent
                        LogLevel.INFO -> StandByColors.TextSecondary
                    }
                    Text(
                        text = "[${TimeFormatters.formatClockWithSeconds(entry.timestampMs)}] ${entry.tag}: ${entry.message}",
                        style = StandByTypography.labelSmall,
                        color = color,
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = StandByTypography.bodySmall, color = StandByColors.TextPrimary, modifier = Modifier.weight(1f))
        StandByToggle(checked = checked, onCheckedChange = onCheckedChange, accentColor = StandByColors.CodexAccent)
    }
}

@Composable
private fun InlineToggle(
    label: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(StandByColors.SurfaceSecondary)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = StandByTypography.labelMedium, color = StandByColors.TextPrimary)
        StandByToggle(checked = checked, onCheckedChange = onCheckedChange, accentColor = accent)
    }
}

@Composable
private fun MiniBtn(label: String, accent: Color, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.6.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun AccentButton(label: String, accent: Color, onClick: () -> Unit) {
    val isIndustrial = LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED
    val resolvedAccent = if (isIndustrial && accent != StandByColors.Danger) IndustrialColors.Orange else accent
    Button(
        onClick = onClick,
        modifier = Modifier.height(32.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isIndustrial && resolvedAccent == IndustrialColors.Orange) {
                IndustrialColors.Orange
            } else {
                resolvedAccent.copy(alpha = 0.2f)
            },
            contentColor = if (isIndustrial && resolvedAccent == IndustrialColors.Orange) {
                IndustrialColors.BgPure
            } else {
                resolvedAccent
            },
        ),
    ) {
        Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PlainInputField(value: String, label: String, onChange: (String) -> Unit) {
    val isIndustrial = LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED
    val focusColor = if (isIndustrial) IndustrialColors.Orange else StandByColors.CodexAccent
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 11.sp) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = focusColor,
            unfocusedBorderColor = if (isIndustrial) IndustrialColors.ScreenBorder else StandByColors.BorderSubtle,
            focusedTextColor = StandByColors.TextPrimary,
            unfocusedTextColor = StandByColors.TextPrimary,
        ),
    )
}

@Composable
private fun SecretInputField(value: String, label: String, onChange: (String) -> Unit) {
    val isIndustrial = LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED
    val focusColor = if (isIndustrial) IndustrialColors.Orange else StandByColors.CodexAccent
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 11.sp) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = focusColor,
            unfocusedBorderColor = if (isIndustrial) IndustrialColors.ScreenBorder else StandByColors.BorderSubtle,
            focusedTextColor = StandByColors.TextPrimary,
            unfocusedTextColor = StandByColors.TextPrimary,
        ),
    )
}
