package com.personalcontrol.center.feature.lumihome

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.core.common.DevicePowerController
import com.personalcontrol.center.core.common.HomeLauncherHelper
import com.personalcontrol.center.core.common.findActivity
import com.personalcontrol.center.core.datastore.BrightnessMode
import com.personalcontrol.center.core.datastore.IdleTimeout
import com.personalcontrol.center.core.datastore.RestBackground
import com.personalcontrol.center.core.datastore.RestChangeInterval
import com.personalcontrol.center.core.datastore.RestClockFont
import com.personalcontrol.center.core.datastore.RestClockScale
import com.personalcontrol.center.core.datastore.RestClockWeight
import com.personalcontrol.center.core.datastore.RestDisplayMode
import com.personalcontrol.center.core.datastore.UserPreferences
import com.personalcontrol.center.core.design.ServiceBrandIcons
import com.personalcontrol.center.core.design.thumbnailRes
import com.personalcontrol.center.core.design.toFontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.personalcontrol.center.feature.settings.SettingsViewModel

/** Seções das configurações. O [id] pode ser aberto direto pela rota "config:id". */
internal enum class SettingsSection(
    val id: String, val group: String, val title: String, val detail: String, val icon: ImageVector,
) {
    CARDS("cards", "Painel", "Cor dos cards", "Cor e opacidade dos cards e botões em todas as telas.", Icons.Rounded.Palette),
    PROFILE("perfil", "Painel", "Perfil e cabeçalho", "Foto de perfil e título exibidos no cabeçalho.", Icons.Rounded.AccountCircle),
    WIDGETS("widgets", "Painel", "Widgets", "O que aparece nos quatro cards de baixo do Painel.", Icons.Rounded.Dashboard),
    WALLPAPER("fundo", "Painel", "Papel de parede", "Fundo de todas as telas do Lumi Home.", Icons.Rounded.Wallpaper),
    SCREEN("tela", "Aparelho", "Tela e brilho", "Brilho, energia e animações.", Icons.Rounded.BrightnessMedium),
    REST("descanso", "Aparelho", "Modo descanso", "Quando a tela descansa e o que ela mostra.", Icons.Rounded.Bedtime),
    CONNECTIONS("conexoes", "Casa", "Conexões", "Home Assistant e Samsung SmartThings.", Icons.Rounded.Link),
    MUSE("muse", "Casa", "Muse", "Parear via Bluetooth com o app Muse e controlar o painel.", ServiceBrandIcons.Muse),
    ROOMS("ambientes", "Casa", "Ambientes", "Dispositivos que pertencem a cada ambiente.", Icons.Rounded.MeetingRoom),
    PHOTOS("fotos", "Mais", "Google Fotos", "Álbuns exibidos no Lumi Home.", Icons.Rounded.PhotoLibrary),
    BACKUP("backup", "Mais", "Backup e migração", "Exportar e importar chaves, dados e configurações.", Icons.Rounded.Backup),
    UPDATES("atualizacoes", "Mais", "Atualizações", "Atualização automática via servidor MinIO.", Icons.Rounded.SystemUpdate),
    APP("aplicativo", "Mais", "Aplicativo", "Trabalho, integrações, sons e sincronização.", Icons.Rounded.Settings);

    companion object {
        fun from(id: String) = entries.firstOrNull { it.id == id } ?: CARDS
    }
}

@Composable
internal fun LumiSettings(
    initial: String,
    vm: LumiHomeViewModel,
    onAppSettings: () -> Unit,
    modifier: Modifier,
    onOpenModule: (String) -> Unit = {},
) {
    var section by rememberSaveable(initial) { mutableStateOf(SettingsSection.from(initial)) }
    BoxWithConstraints(modifier) {
        if (maxWidth >= 560.dp) {
            val sidebarWidth = (maxWidth * 0.27f).coerceIn(240.dp, 290.dp)
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.width(sidebarWidth).fillMaxHeight().clip(RoundedCornerShape(20.dp)).background(LumiSurface)
                    .border(1.dp, LumiBorder, RoundedCornerShape(20.dp)).verticalScroll(rememberScrollState()).padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SettingsSection.entries.groupBy { it.group }.forEach { (group, items) ->
                        LumiLabel(group, 11, LumiMuted, modifier = Modifier.padding(start = 10.dp, top = 6.dp, bottom = 2.dp))
                        items.forEach { SectionRow(it, it == section) { section = it } }
                    }
                }
                SectionContent(section, vm, onAppSettings, Modifier.weight(1f).fillMaxHeight(), onOpenModule)
            }
        } else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSection.entries.forEach { LumiChip(it.title, it == section, it.icon) { section = it } }
            }
            SectionContent(section, vm, onAppSettings, Modifier.fillMaxWidth().weight(1f), onOpenModule)
        }
    }
}

@Composable
private fun SectionRow(section: SettingsSection, selected: Boolean, onClick: () -> Unit) {
    val ink = if (selected) LumiInk else LumiText
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
        .background(if (selected) LumiPrimary else Color.Transparent)
        .selectable(selected, role = Role.Tab, onClick = onClick).heightIn(min = 44.dp).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Icon(section.icon, null, Modifier.size(18.dp), tint = if (selected) LumiInk else LumiPrimary)
        LumiLabel(section.title, 13, ink, true)
    }
}

@Composable
private fun SectionContent(
    section: SettingsSection,
    vm: LumiHomeViewModel,
    onAppSettings: () -> Unit,
    modifier: Modifier,
    onOpenModule: (String) -> Unit = {},
) {
    // Cada seção começa do topo.
    key(section) {
        Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.clip(RoundedCornerShape(14.dp)).background(LumiSurface)
                .padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LumiLabel(section.title, 16, bold = true)
                LumiLabel(section.detail, 12, LumiMuted, modifier = Modifier.weight(1f, fill = false))
            }
            when (section) {
                SettingsSection.PROFILE -> ProfileSettingsPanel(vm)
                SettingsSection.CARDS -> PanelCardSettings(vm)
                SettingsSection.WIDGETS -> { LiveHome(vm); PanelWidgetSettings(vm) }
                SettingsSection.WALLPAPER -> PanelWallpaperSettings(vm)
                SettingsSection.SCREEN -> ScreenSettings()
                SettingsSection.REST -> RestSettings()
                SettingsSection.CONNECTIONS -> { LiveHome(vm); HomeConnectionSettings(vm); SmartThingsSettings(vm) }
                SettingsSection.MUSE -> MuseSettingsPanel(vm, onOpenChat = { onOpenModule("muse") })
                SettingsSection.ROOMS -> { LiveHome(vm); RoomDeviceSettings(vm) }
                SettingsSection.PHOTOS -> GooglePhotosSettings(vm.googlePhotos)
                SettingsSection.BACKUP -> BackupSettingsPanel(vm)
                SettingsSection.UPDATES -> AppUpdateSettingsPanel(vm)
                SettingsSection.APP -> LumiPanel {
                    val config by vm.config.collectAsStateWithLifecycle()
                    LumiLabel("Tela ao iniciar e sair do descanso", 15, bold = true)
                    ChoiceRow(LumiStartupDestination.entries, config.startupDestination, { it.label }) { destination ->
                        vm.updateConfig { it.copy(startupDestination = destination) }
                    }
                    LumiLabel("As opções do painel de trabalho ficam em uma tela separada.", 13, LumiMuted)
                    LumiChip("Abrir configurações do aplicativo", true, Icons.Rounded.Settings, onAppSettings)
                }
            }
        }
    }
}

@Composable
private fun rememberPreferences(settings: SettingsViewModel): UserPreferences {
    val state by settings.uiState.collectAsStateWithLifecycle()
    return state.preferences
}

@Composable
private fun SwitchRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
        .toggleable(checked, role = Role.Switch, onValueChange = onChange).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            LumiLabel(title, 14, bold = true)
            LumiLabel(detail, 12, LumiMuted)
        }
        Switch(checked, null, colors = SwitchDefaults.colors(checkedTrackColor = LumiPrimary, checkedThumbColor = LumiInk,
            uncheckedTrackColor = LumiCard, uncheckedThumbColor = LumiMuted, uncheckedBorderColor = LumiBorder))
    }
}

@Composable
private fun <T> ChoiceRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { option -> LumiChip(label(option), option == selected) { onSelect(option) } }
    }
}

@Composable
private fun ScreenSettings(settings: SettingsViewModel = hiltViewModel()) {
    val prefs = rememberPreferences(settings)
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var localDayBrightness by remember { mutableFloatStateOf(prefs.manualBrightness.coerceIn(0.05f, 1f)) }
    var draggingDay by remember { mutableStateOf(false) }
    var localNightBrightness by remember { mutableFloatStateOf(prefs.nightBrightness.coerceIn(0.03f, 1f)) }
    var draggingNight by remember { mutableStateOf(false) }
    LaunchedEffect(prefs.manualBrightness, draggingDay) {
        if (!draggingDay) {
            localDayBrightness = prefs.manualBrightness.coerceIn(0.05f, 1f)
        }
    }
    LaunchedEffect(prefs.nightBrightness, draggingNight) {
        if (!draggingNight) {
            localNightBrightness = prefs.nightBrightness.coerceIn(0.03f, 1f)
        }
    }
    val dayStartLabel = prefs.nightEndHour.toString().padStart(2, '0')
    val nightStartLabel = prefs.nightStartHour.toString().padStart(2, '0')

    LauncherSettingsPanel()
    LumiPanel {
        LumiLabel("Brilho", 16, bold = true)
        LumiLabel("Vale só para o aplicativo, sem mudar o brilho do aparelho.", 12, LumiMuted)
        ChoiceRow(BrightnessMode.entries, prefs.brightnessMode, { it.label }) { settings.setBrightnessMode(it) }

        SwitchRow(
            "Brilho automático por horário (Dia / Noite)",
            "Dia das ${dayStartLabel}h às ${nightStartLabel}h · Noite das ${nightStartLabel}h às ${dayStartLabel}h.",
            prefs.autoNightDimEnabled,
        ) { settings.setAutoNightDim(it) }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            LumiLabel("Brilho padrão — Dia", 14, bold = true)
            LumiLabel("${(localDayBrightness * 100f).toInt()}%", 13, LumiPrimary, bold = true)
        }
        Slider(
            value = localDayBrightness,
            onValueChange = {
                draggingDay = true
                localDayBrightness = it
                activity?.let { act -> DevicePowerController.applyWindowBrightness(act, it) }
            },
            onValueChangeFinished = {
                draggingDay = false
                settings.setManualBrightness(localDayBrightness)
            },
            valueRange = .05f..1f,
            colors = SliderDefaults.colors(
                thumbColor = LumiPrimary,
                activeTrackColor = LumiPrimary,
                inactiveTrackColor = LumiBorder,
            ),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            LumiLabel("Brilho padrão — Noite", 14, bold = true)
            LumiLabel("${(localNightBrightness * 100f).toInt()}%", 13, LumiPrimary, bold = true)
        }
        Slider(
            value = localNightBrightness,
            onValueChange = {
                draggingNight = true
                localNightBrightness = it
                activity?.let { act -> DevicePowerController.applyWindowBrightness(act, it) }
            },
            onValueChangeFinished = {
                draggingNight = false
                settings.setNightBrightness(localNightBrightness)
                activity?.let { act ->
                    val restored = DevicePowerController.resolveTargetBrightness(
                        preferences = prefs.copy(nightBrightness = localNightBrightness),
                        isIdleLocked = false,
                        currentHour = java.time.LocalTime.now().hour,
                    )
                    DevicePowerController.applyWindowBrightness(act, restored)
                }
            },
            valueRange = .03f..1f,
            colors = SliderDefaults.colors(
                thumbColor = LumiPrimary,
                activeTrackColor = LumiPrimary,
                inactiveTrackColor = LumiBorder,
            ),
        )

        LumiLabel("Horário do Dia (início)", 14, bold = true)
        HourSchedulePicker(
            hour = prefs.nightEndHour,
            presets = listOf(6, 7, 8, 9),
            onChange = { settings.setNightEndHour(it) },
        )

        LumiLabel("Horário da Noite (início)", 14, bold = true)
        HourSchedulePicker(
            hour = prefs.nightStartHour,
            presets = listOf(19, 20, 21, 22, 23),
            onChange = { settings.setNightStartHour(it) },
        )
    }
    LumiPanel {
        LumiLabel("Energia e movimento", 16, bold = true)
        SwitchRow("Manter a tela ligada", "O aparelho não bloqueia enquanto o Lumi Home está aberto.",
            prefs.standByModeEnabled) { settings.setStandByMode(it) }
        SwitchRow("Modo econômico", "Reduz sincronizações e animações.", prefs.ecoModeEnabled) { settings.setEcoMode(it) }
        SwitchRow("Proteger tela OLED", "Ajuda a evitar marcas permanentes na tela.",
            prefs.oledBurnInProtection) { settings.setOledProtection(it) }
        SwitchRow("Animações suaves", "Transições entre telas e controles.", prefs.animationsEnabled) { settings.setAnimationsEnabled(it) }
    }
}

@Composable
private fun HourSchedulePicker(
    hour: Int,
    presets: List<Int>,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        LumiChip("−", false) { onChange((hour + 23) % 24) }
        LumiLabel("${hour.toString().padStart(2, '0')}:00", 14, LumiText, bold = true)
        LumiChip("+", false) { onChange((hour + 1) % 24) }
        Spacer(Modifier.width(4.dp))
        presets.forEach { preset ->
            LumiChip("${preset.toString().padStart(2, '0')}h", hour == preset) { onChange(preset) }
        }
    }
}

@Composable
private fun LauncherSettingsPanel() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isDefault by remember { mutableStateOf(HomeLauncherHelper.isDefaultHome(context)) }
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        isDefault = HomeLauncherHelper.isDefaultHome(context)
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isDefault = HomeLauncherHelper.isDefaultHome(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LumiPanel {
        LumiLabel("Tela inicial (Launcher)", 16, bold = true)
        LumiLabel(
            if (isDefault) "Ativo como tela inicial padrão" else "Não está definido como tela inicial",
            13,
            if (isDefault) LumiGood else LumiMuted,
            bold = true,
        )
        LumiLabel(
            "Como tela inicial, o botão Início sempre volta ao Painel e ele reabre automaticamente ao ligar o aparelho.",
            12,
            LumiMuted,
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!isDefault) {
                LumiChip("Definir como tela inicial", true, Icons.Rounded.Home) {
                    val intent = HomeLauncherHelper.createSetDefaultHomeIntent(context)
                    runCatching { roleLauncher.launch(intent) }
                        .onFailure { HomeLauncherHelper.openHomeSettings(context) }
                }
            } else {
                LumiChip("Trocar tela inicial", false, Icons.Rounded.Home) {
                    HomeLauncherHelper.openHomeSettings(context)
                }
            }
            LumiChip("Ajustes do Android", false, Icons.Rounded.Settings) {
                HomeLauncherHelper.openAndroidSettings(context)
            }
        }
    }
}

@Composable
private fun ProfileSettingsPanel(vm: LumiHomeViewModel) {
    val profilePhoto by vm.profilePhoto.collectAsStateWithLifecycle()
    val config by vm.config.collectAsStateWithLifecycle()
    var titleInput by rememberSaveable(config.homeTitle) { mutableStateOf(config.homeTitle) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.setProfilePhoto(uri)
    }

    LumiPanel {
        LumiLabel("Foto de perfil", 16, bold = true)
        LumiLabel("Exibida no canto direito do cabeçalho. Ao tocar na foto, as configurações são abertas.", 12, LumiMuted)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(LumiCard)
                    .border(1.dp, LumiBorder, androidx.compose.foundation.shape.CircleShape)
                    .clickable { photoPicker.launch("image/*") },
                contentAlignment = Alignment.Center,
            ) {
                val photo = profilePhoto
                if (photo != null) {
                    Image(
                        bitmap = photo,
                        contentDescription = "Foto de perfil",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Icon(Icons.Rounded.Person, "Sem foto de perfil", Modifier.size(36.dp), tint = LumiMuted)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LumiChip("Escolher foto", selected = true, icon = Icons.Rounded.Photo) {
                    photoPicker.launch("image/*")
                }
                if (profilePhoto != null) {
                    LumiChip("Remover foto", icon = Icons.Rounded.Delete) {
                        vm.clearProfilePhoto()
                    }
                }
            }
        }
    }

    LumiPanel {
        LumiLabel("Título do cabeçalho", 16, bold = true)
        OutlinedTextField(
            value = titleInput,
            onValueChange = { titleInput = it },
            label = { Text("Nome exibido (ex.: Minha Casa)") },
            singleLine = true,
            colors = lumiFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        LumiChip("Salvar título", selected = true, icon = Icons.Rounded.Check) {
            val clean = titleInput.trim().ifBlank { "Minha Casa" }
            vm.updateConfig { it.copy(homeTitle = clean) }
            vm.notify("Título atualizado")
        }
        SwitchRow(
            "Ocultar abas no topo",
            "Remove a barra de abas do cabeçalho; continue arrastando para os lados para trocar de tela.",
            config.hideTopTabs,
        ) { hidden ->
            vm.updateConfig { it.copy(hideTopTabs = hidden) }
        }
    }
}

@Composable
private fun AppUpdateSettingsPanel(vm: LumiHomeViewModel) {
    val state by vm.appUpdateState.collectAsStateWithLifecycle()
    val status = state.status
    val busy = status == com.personalcontrol.center.core.update.AppUpdateStatus.CHECKING ||
        status == com.personalcontrol.center.core.update.AppUpdateStatus.DOWNLOADING ||
        status == com.personalcontrol.center.core.update.AppUpdateStatus.VERIFYING ||
        status == com.personalcontrol.center.core.update.AppUpdateStatus.INSTALLING

    val lastCheckedLabel = state.lastCheckedAtMs?.let { ts ->
        remember(ts) {
            java.text.SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", java.util.Locale.forLanguageTag("pt-BR"))
                .format(java.util.Date(ts))
        }
    } ?: "Nunca verificado"

    LumiPanel {
        LumiLabel("Versão instalada", 16, bold = true)
        LumiLabel(
            "Lumi Home v${state.currentVersionName} (build ${state.currentVersionCode})",
            14,
            LumiText,
            true,
        )
        val repoInfo = if (state.configured) {
            "Repositório: MinIO · ${com.personalcontrol.center.BuildConfig.OTA_S3_BUCKET}/${com.personalcontrol.center.BuildConfig.OTA_S3_PREFIX}"
        } else {
            "Repositório MinIO não configurado neste build."
        }
        LumiLabel(repoInfo, 12, if (state.configured) LumiMuted else LumiError)
        LumiLabel("Última verificação: $lastCheckedLabel", 12, LumiMuted)

        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                LumiLabel("Atualização automática", 13, LumiText, true)
                LumiLabel("Verifica a cada 3h e baixa/instala novas versões automaticamente.", 11, LumiMuted)
            }
            androidx.compose.material3.Switch(
                checked = state.autoUpdateEnabled,
                onCheckedChange = { vm.setAutoUpdateEnabled(it) },
            )
        }

        state.message?.let { msg ->
            LumiLabel(msg, 12, if (status == com.personalcontrol.center.core.update.AppUpdateStatus.UP_TO_DATE) LumiGood else LumiText, true)
        }
        state.error?.let { err ->
            LumiLabel(err, 12, LumiError, true)
        }

        if (status == com.personalcontrol.center.core.update.AppUpdateStatus.DOWNLOADING ||
            status == com.personalcontrol.center.core.update.AppUpdateStatus.VERIFYING
        ) {
            androidx.compose.material3.LinearProgressIndicator(
                progress = { state.downloadProgress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                color = LumiPrimary,
                trackColor = Color.White.copy(alpha = 0.14f),
            )
            if (state.totalBytes > 0L) {
                val dlMb = state.downloadedBytes / (1024.0 * 1024.0)
                val totalMb = state.totalBytes / (1024.0 * 1024.0)
                LumiLabel(
                    String.format(java.util.Locale.US, "%.1f MB / %.1f MB", dlMb, totalMb),
                    11,
                    LumiMuted,
                )
            }
        }

        state.availableRelease?.let { rel ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, LumiPrimary.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LumiLabel("Nova versão: v${rel.versionName} (build ${rel.versionCode})", 13, LumiPrimary, true)
                if (rel.releaseNotes.isNotBlank()) {
                    LumiLabel(rel.releaseNotes, 12, LumiText)
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LumiChip(
                label = if (status == com.personalcontrol.center.core.update.AppUpdateStatus.CHECKING) {
                    "Verificando…"
                } else {
                    "Verificar atualização"
                },
                selected = true,
                icon = Icons.Rounded.Refresh,
            ) {
                if (!busy) vm.checkForAppUpdate()
            }

            if (status == com.personalcontrol.center.core.update.AppUpdateStatus.AVAILABLE ||
                status == com.personalcontrol.center.core.update.AppUpdateStatus.READY_TO_INSTALL
            ) {
                LumiChip(
                    label = if (status == com.personalcontrol.center.core.update.AppUpdateStatus.READY_TO_INSTALL) {
                        "Instalar agora"
                    } else {
                        "Baixar e instalar"
                    },
                    selected = false,
                    icon = Icons.Rounded.Download,
                ) {
                    vm.installAvailableUpdate()
                }
            }

            if (status == com.personalcontrol.center.core.update.AppUpdateStatus.NEEDS_PERMISSION) {
                LumiChip(
                    label = "Permitir instalar atualizações",
                    selected = false,
                    icon = Icons.Rounded.Security,
                ) {
                    vm.openInstallPermissionSettings()
                }
            }
        }
    }
}

@Composable
private fun BackupSettingsPanel(vm: LumiHomeViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var exportPassword by rememberSaveable { mutableStateOf("") }
    var exportConfirm by rememberSaveable { mutableStateOf("") }
    var exportPasswordVisible by remember { mutableStateOf(false) }
    var exportStatus by remember { mutableStateOf<String?>(null) }
    var exportIsError by remember { mutableStateOf(false) }

    var importPassword by rememberSaveable { mutableStateOf("") }
    var importPasswordVisible by remember { mutableStateOf(false) }
    var importStatus by remember { mutableStateOf<String?>(null) }
    var importIsError by remember { mutableStateOf(false) }

    val passwordKeyboard = KeyboardOptions(
        keyboardType = KeyboardType.Password,
        autoCorrectEnabled = false,
        capitalization = KeyboardCapitalization.None,
    )

    var busy by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val pwd = exportPassword
        busy = true
        exportStatus = "Gerando backup criptografado…"
        exportIsError = false
        scope.launch {
            val result = vm.exportBackup(pwd).mapCatching { (bytes, summary) ->
                withContext(Dispatchers.IO) {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: error("Não foi possível gravar o arquivo selecionado.")
                    out.use { it.write(bytes) }
                }
                summary
            }
            busy = false
            result.onSuccess { summary ->
                exportPassword = ""
                exportConfirm = ""
                exportIsError = false
                exportStatus = "Backup exportado: ${summary.credentialsCount} chaves, " +
                    "${summary.tapoCount} câmeras Tapo, ${summary.preferencesCount} preferências, " +
                    "${summary.remindersCount} lembretes."
            }.onFailure { err ->
                exportIsError = true
                exportStatus = err.message ?: "Falha ao exportar backup."
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val pwd = importPassword
        busy = true
        importStatus = "Restaurando backup…"
        importIsError = false
        scope.launch {
            var readSize = -1
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: error("Não foi possível ler o arquivo selecionado.")
                    input.use { it.readBytes() }.also { readSize = it.size }
                }
            }.mapCatching { bytes ->
                vm.importBackup(bytes, pwd).getOrThrow()
            }
            busy = false
            result.onSuccess { summary ->
                importPassword = ""
                importIsError = false
                importStatus = "Restaurado: ${summary.credentialsCount} chaves, " +
                    "${summary.tapoCount} câmeras Tapo, ${summary.preferencesCount} preferências, " +
                    "${summary.remindersCount} lembretes."
                vm.notify("Backup restaurado com sucesso")
            }.onFailure { err ->
                android.util.Log.w("AppBackup", "Falha ao importar ($readSize bytes): ${err.message}")
                importIsError = true
                importStatus = err.message ?: "Falha ao importar backup."
            }
        }
    }

    LumiPanel {
        LumiLabel("Exportar backup criptografado", 16, bold = true)
        LumiLabel(
            "Inclui tokens e chaves de API (Home Assistant, SmartThings, Google, Spotify, Microsoft, Redmine, OpenAI, Muse, Dot), " +
                "câmeras Tapo, widgets, cores, ambientes, rotinas e lembretes. " +
                "O arquivo .lumi é protegido com AES-256-GCM usando a senha abaixo.",
            12,
            LumiMuted,
        )
        OutlinedTextField(
            value = exportPassword,
            onValueChange = { exportPassword = it; exportStatus = null },
            label = { Text("Senha do backup (mín. 4 caracteres)") },
            visualTransformation = if (exportPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = passwordKeyboard,
            trailingIcon = {
                IconButton(onClick = { exportPasswordVisible = !exportPasswordVisible }) {
                    Icon(
                        if (exportPasswordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (exportPasswordVisible) "Ocultar senha" else "Mostrar senha",
                        tint = LumiMuted,
                    )
                }
            },
            singleLine = true,
            colors = lumiFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = exportConfirm,
            onValueChange = { exportConfirm = it; exportStatus = null },
            label = { Text("Confirmar senha") },
            visualTransformation = if (exportPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = passwordKeyboard,
            singleLine = true,
            colors = lumiFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        exportStatus?.let {
            LumiLabel(it, 12, if (exportIsError) LumiError else LumiGood, bold = true)
        }
        LumiChip(if (busy) "Aguarde…" else "Exportar arquivo .lumi", selected = true, icon = Icons.Rounded.UploadFile) {
            if (busy) return@LumiChip
            when {
                exportPassword.length < 4 -> {
                    exportIsError = true
                    exportStatus = "A senha deve ter pelo menos 4 caracteres."
                }
                exportPassword != exportConfirm -> {
                    exportIsError = true
                    exportStatus = "As senhas não coincidem."
                }
                else -> {
                    exportStatus = null
                    exportLauncher.launch("painel-backup-${LocalDate.now()}.lumi")
                }
            }
        }
    }

    LumiPanel {
        LumiLabel("Importar backup no tablet / outro aparelho", 16, bold = true)
        LumiLabel(
            "As chaves serão re-criptografadas com o Keystore deste aparelho. " +
                "Após importar, você pode apagar o arquivo .lumi.",
            12,
            LumiMuted,
        )
        OutlinedTextField(
            value = importPassword,
            onValueChange = { importPassword = it; importStatus = null },
            label = { Text("Senha do backup") },
            visualTransformation = if (importPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = passwordKeyboard,
            trailingIcon = {
                IconButton(onClick = { importPasswordVisible = !importPasswordVisible }) {
                    Icon(
                        if (importPasswordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (importPasswordVisible) "Ocultar senha" else "Mostrar senha",
                        tint = LumiMuted,
                    )
                }
            },
            singleLine = true,
            colors = lumiFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        importStatus?.let {
            LumiLabel(it, 12, if (importIsError) LumiError else LumiGood, bold = true)
        }
        LumiChip(if (busy) "Aguarde…" else "Escolher arquivo .lumi e restaurar", selected = true, icon = Icons.Rounded.Download) {
            if (busy) return@LumiChip
            if (importPassword.isBlank()) {
                importIsError = true
                importStatus = "Informe a senha usada na exportação."
            } else {
                importStatus = null
                importLauncher.launch(arrayOf("*/*"))
            }
        }
    }
}

@Composable
private fun RestSettings(settings: SettingsViewModel = hiltViewModel()) {
    val prefs = rememberPreferences(settings)
    LumiPanel {
        LumiLabel("Entrar em descanso após", 16, bold = true)
        ChoiceRow(IdleTimeout.entries, prefs.idleTimeout, { it.label }) { settings.setIdleTimeout(it) }
        LumiLabel("Mostrar", 16, bold = true)
        ChoiceRow(RestDisplayMode.entries, prefs.restDisplayMode, { it.label }) { settings.setRestDisplayMode(it) }
        LumiLabel("Tipo de relógio", 16, bold = true)
        ChoiceRow(com.personalcontrol.center.core.datastore.RestClockStyle.entries, prefs.restClockStyle, { it.label }) { settings.setRestClockStyle(it) }
        LumiLabel("Cor do relógio", 14, bold = true)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            com.personalcontrol.center.core.datastore.RestAnalogClockColor.entries.chunked(3).forEach { rowColors ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowColors.forEach { swatch ->
                        val selected = prefs.restAnalogClockColor == swatch
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) LumiPrimary.copy(alpha = 0.22f) else LumiCard)
                                .border(if (selected) 1.5.dp else 1.dp, if (selected) LumiPrimary else LumiBorder, RoundedCornerShape(12.dp))
                                .clickable { settings.setRestAnalogClockColor(swatch) }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(Color(swatch.bgArgb))
                                    .border(1.dp, Color.White.copy(alpha = 0.4f), androidx.compose.foundation.shape.CircleShape),
                            )
                            LumiLabel(swatch.label, 12, LumiText, selected)
                        }
                    }
                    repeat(3 - rowColors.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        LumiLabel("Fonte do relógio", 14, bold = true)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RestClockFont.entries.chunked(3).forEach { rowFonts ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowFonts.forEach { fontOption ->
                        val selected = prefs.restClockFont == fontOption
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) LumiPrimary.copy(alpha = 0.22f) else LumiCard)
                                .border(if (selected) 1.5.dp else 1.dp, if (selected) LumiPrimary else LumiBorder, RoundedCornerShape(12.dp))
                                .clickable { settings.setRestClockFont(fontOption) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = fontOption.label,
                                color = LumiText,
                                fontFamily = fontOption.toFontFamily(),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            LumiLabel(fontOption.styleTag, 11, LumiMuted)
                        }
                    }
                    repeat(3 - rowFonts.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        LumiLabel("Tamanho da fonte do relógio", 14, bold = true)
        ChoiceRow(RestClockScale.entries, prefs.restClockScale, { it.label }) { settings.setRestClockScale(it) }
        LumiLabel("Grossura da fonte do relógio", 14, bold = true)
        ChoiceRow(RestClockWeight.entries, prefs.restClockWeight, { it.label }) { settings.setRestClockWeight(it) }
        SwitchRow(
            "Exibir letra da música",
            "Mostra a letra sincronizada do Spotify na tela Música do modo descanso.",
            prefs.restMusicLyricsEnabled,
        ) { settings.setRestMusicLyricsEnabled(it) }
        LumiLabel("Tamanho da hora no descanso", 16, bold = true)
        ChoiceRow(com.personalcontrol.center.core.datastore.RestTimeSize.entries, prefs.restTimeSize, { it.label }) { settings.setRestTimeSize(it) }
        LumiChip("Testar agora", icon = Icons.Rounded.PlayArrow) { settings.triggerIdleStandbyTest() }
    }
    LumiPanel {
        val random = prefs.restRandomEnabled
        LumiLabel("Fundos", 16, bold = true)
        SwitchRow("Trocar fundos automaticamente", "Sorteia entre os fundos marcados abaixo.", random) { settings.setRestRandomEnabled(it) }
        if (random) {
            LumiLabel("Trocar a cada", 13, LumiMuted)
            ChoiceRow(RestChangeInterval.entries, prefs.restChangeInterval, { it.label }) { settings.setRestChangeInterval(it) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                LumiLabel("${prefs.restRandomBackgrounds.size} de ${RestBackground.entries.size} no sorteio", 13, LumiMuted,
                    modifier = Modifier.weight(1f))
                if (prefs.restRandomBackgrounds.size < RestBackground.entries.size)
                    LumiChip("Marcar todos") { settings.setRestRandomBackgrounds(RestBackground.entries.toSet()) }
            }
        }
        RestBackground.entries.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { background ->
                    val chosen = prefs.restRandomBackgrounds
                    val active = if (random) background in chosen else background == prefs.restBackground
                    RestBackgroundTile(background, active, Modifier.weight(1f)) {
                        if (!random) settings.setRestBackground(background)
                        else (if (active) chosen - background else chosen + background)
                            .takeIf { it.isNotEmpty() }?.let { settings.setRestRandomBackgrounds(it) }
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun RestBackgroundTile(background: RestBackground, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(modifier.clip(shape).background(LumiCard)
        .border(if (active) 2.dp else 1.dp, if (active) LumiPrimary else LumiBorder, shape)
        .clickable(onClick = onClick).padding(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp))) {
            Image(painterResource(background.thumbnailRes), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            if (active) Icon(Icons.Rounded.CheckCircle, "Selecionado", Modifier.align(Alignment.TopEnd).padding(5.dp).size(20.dp),
                tint = Color.White)
        }
        LumiLabel(background.label, 11, LumiText, active, Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
    }
}
