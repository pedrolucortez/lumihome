package com.personalcontrol.center.feature.lumihome

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.personalcontrol.center.R
import com.personalcontrol.center.core.common.MuseVoiceRecorder
import com.personalcontrol.center.core.common.TimeFormatters
import com.personalcontrol.center.core.common.VoiceCapture
import com.personalcontrol.center.core.common.VoicePhase
import com.personalcontrol.center.core.common.VoiceRecorderPhase
import com.personalcontrol.center.core.common.WavAudioEncoder
import com.personalcontrol.center.core.design.UrbanistFamily
import com.personalcontrol.center.integrations.muse.MuseWebhookClient
import com.personalcontrol.center.integrations.muse.gadget.MuseConnectionStatus
import com.personalcontrol.center.integrations.muse.gadget.MuseGadgetUiState
import com.personalcontrol.center.integrations.muse.gadget.MuseScreenCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal val museAccentColor = Color(0xFF4FD1C5)
private val museGreen = Color(0xFF34D399)
private val museAmber = Color(0xFFFBBF24)
private val museRed = Color(0xFFF87171)

// Paleta opaca estilo ChatGPT para a tela de chat da Muse (sem transparência)
private val museScreenBg = Color(0xFF000000)
private val museBarBg = Color(0xFF1B1B1B)
private val museBarBorder = Color(0xFF2D2D2D)
private val museBannerBg = Color(0xFF141414)
private val museBannerBorder = Color(0xFF2A2A2A)
private val museControlBg = Color(0xFF2E2E2E)
private val museUserBubbleBg = Color(0xFF232323)
private val museAssistantBubbleBg = Color(0xFF111111)
private val museAssistantBubbleBorder = Color(0xFF222222)
private val museSendBlue = Color(0xFF1A8CFF)
private val museTextMuted = Color(0xFF8E8E93)
private val museLocaleBr = Locale.forLanguageTag("pt-BR")

private fun statusColor(state: MuseGadgetUiState): Color = when {
    state.isConnected || state.metaApiConfigured -> museGreen
    state.connectionStatus == MuseConnectionStatus.ERROR -> museRed
    state.connectionStatus == MuseConnectionStatus.PAIRING ||
        state.connectionStatus == MuseConnectionStatus.CONNECTING ||
        state.connectionStatus == MuseConnectionStatus.RECONNECTING ||
        state.sdkTokenSet -> museAmber
    else -> Color(0xFF94A3B8)
}

@Composable
private fun MuseBodyText(
    text: String,
    size: Int = 13,
    color: Color = LumiMuted,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier,
        fontFamily = UrbanistFamily,
        fontSize = size.sp,
        lineHeight = (size + 5).sp,
        color = color,
    )
}

@Composable
internal fun MuseAction(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(LumiSurface)
            .border(1.dp, Color.White.copy(alpha = .25f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_brand_muse),
            contentDescription = "Muse",
            modifier = Modifier.size(20.dp),
            tint = Color.Unspecified,
        )
    }
}

@Composable
internal fun MuseSettingsPanel(vm: LumiHomeViewModel, onOpenChat: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by vm.museGadget.state.collectAsStateWithLifecycle()
    var metaApiInput by remember { mutableStateOf("") }
    var sdkTokenInput by remember { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonInput by remember { mutableStateOf("") }
    var testingMetaApi by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    val startPairingSafely = {
        vm.museGadget.startPairing()
            .onFailure { err -> feedback = err.message ?: "Falha ao iniciar pareamento Bluetooth" }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val allGranted = grants.values.all { it }
        if (allGranted) {
            startPairingSafely()
        } else {
            feedback = "Permita Bluetooth (Conectar e Anunciar) para parear com o app Muse."
        }
    }

    fun requestBluetoothAndPair() {
        val needed = arrayOf(
            Manifest.permission.BLUETOOTH_ADVERTISE,
            Manifest.permission.BLUETOOTH_CONNECT,
        )
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            startPairingSafely()
        } else {
            btPermissionLauncher.launch(missing.toTypedArray())
        }
    }

    val badgeColor = statusColor(state)

    // Resumo de status + atalho para o chat
    LumiPanel {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_brand_muse), null, Modifier.size(24.dp), tint = Color.Unspecified)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                LumiLabel(
                    state.museName?.let { "Muse · $it" } ?: "Meta Muse",
                    16,
                    LumiText,
                    true,
                )
                MuseBodyText(state.statusDetail, 12, LumiMuted)
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(badgeColor.copy(alpha = 0.16f))
                    .border(1.dp, badgeColor.copy(alpha = 0.5f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(badgeColor))
                LumiLabel(state.headerStatusLabel, 12, badgeColor, true)
            }
        }

        if (onOpenChat != null) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LumiChip(
                    label = "Abrir chat Muse",
                    selected = state.canChat || state.paired,
                    icon = Icons.AutoMirrored.Rounded.Chat,
                    onClick = onOpenChat,
                )
            }
        }

        feedback?.let {
            MuseBodyText(it, 12, museAmber)
        }
    }

    // Opção 1: Chat direto via Meta Model API (sem Bluetooth)
    LumiPanel {
        LumiLabel("Chat direto (Meta Model API — sem Bluetooth)", 15, bold = true)
        MuseBodyText(
            if (state.metaApiConfigured) {
                "Chave Meta API salva (${state.metaModel}). O chat funciona direto pela internet sem precisar parear via Bluetooth."
            } else {
                "Para conversar direto no painel sem Bluetooth, gere uma Meta Model API Key em dev.meta.ai (começa com LLM_)."
            },
            12,
            if (state.metaApiConfigured) museGreen else LumiMuted,
        )
        OutlinedTextField(
            value = metaApiInput,
            onValueChange = { metaApiInput = it },
            label = { Text("Meta API Key (LLM_...)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MuseWebhookClient.AVAILABLE_MODELS.forEach { model ->
                LumiChip(model, state.metaModel == model) {
                    scope.launch { vm.museGadget.setMetaModel(model) }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LumiChip("Salvar chave", true, Icons.Rounded.Save) {
                scope.launch {
                    vm.museGadget.saveMetaApiKey(metaApiInput)
                        .onSuccess {
                            metaApiInput = ""
                            feedback = "Chave Meta API salva! Você já pode conversar na tela Muse."
                        }
                        .onFailure { err ->
                            feedback = err.message ?: "Falha ao salvar chave."
                        }
                }
            }
            if (state.metaApiConfigured) {
                LumiChip(if (testingMetaApi) "Testando…" else "Testar conexão", false, Icons.Rounded.NetworkCheck) {
                    if (!testingMetaApi) {
                        testingMetaApi = true
                        scope.launch {
                            vm.museGadget.testMetaApiConnection()
                                .onSuccess { msg -> feedback = msg }
                                .onFailure { err -> feedback = err.message ?: "Falha ao testar Meta API." }
                            testingMetaApi = false
                        }
                    }
                }
                if (onOpenChat != null) {
                    LumiChip("Abrir chat", false, Icons.AutoMirrored.Rounded.Chat, onOpenChat)
                }
                LumiChip("Remover", false, Icons.Rounded.DeleteOutline) {
                    scope.launch {
                        vm.museGadget.saveMetaApiKey("")
                        feedback = "Chave Meta API removida."
                    }
                }
            }
        }
    }

    // Opção 2: Muse Gadget (pareamento BLE único + conexão nuvem Noise XX)
    LumiPanel {
        LumiLabel("Muse Gadget (app oficial Muse)", 15, bold = true)
        MuseBodyText(
            "O token SDK (mgst_...) acompanha o pareamento único via Bluetooth no app oficial Muse. Depois de pareado, funciona 100% pela internet com cards, voz e controle da casa.",
            12,
            LumiMuted,
        )

        state.identity?.let { id ->
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfoBadge("Bluetooth", id.bleName)
                InfoBadge("Node ID", id.nodeId)
            }
        }

        AnimatedVisibility(visible = state.pairingProgress != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(LumiCard)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = museAmber,
                )
                MuseBodyText(state.pairingProgress.orEmpty(), 13, LumiText, modifier = Modifier.weight(1f))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.connectionStatus == MuseConnectionStatus.PAIRING) {
                LumiChip("Cancelar pareamento", false, Icons.Rounded.Close) {
                    vm.museGadget.stopPairing()
                }
            } else if (!state.paired) {
                LumiChip("Parear via Bluetooth", true, Icons.Rounded.Bluetooth) {
                    requestBluetoothAndPair()
                }
            } else {
                LumiChip("Parear novamente", state.connectionStatus == MuseConnectionStatus.ERROR, Icons.Rounded.Bluetooth) {
                    requestBluetoothAndPair()
                }
                LumiChip("Reconectar", false, Icons.Rounded.Refresh) {
                    vm.museGadget.reconnectNow()
                    feedback = "Tentando reconectar à Muse…"
                }
                LumiChip("Desparear", false, Icons.Rounded.LinkOff) {
                    vm.museGadget.unpair()
                    feedback = "Dispositivo despareado."
                }
            }
            LumiChip("Importar pairing.json", false, Icons.Rounded.DataObject) {
                importJsonInput = ""
                showImportDialog = true
            }
        }

        MuseBodyText(
            if (state.sdkTokenSet) "Token SDK (mgst_...) salvo neste dispositivo."
            else "Token SDK opcional de gadgets.muse.ai/settings/sdk-tokens (se colar uma chave LLM_..., ela será salva automaticamente em Meta Model API).",
            12,
            if (state.sdkTokenSet) museGreen else LumiMuted,
        )
        OutlinedTextField(
            value = sdkTokenInput,
            onValueChange = { sdkTokenInput = it },
            label = { Text("SDK Token (mgst_...)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LumiChip("Salvar token", true, Icons.Rounded.Save) {
                scope.launch {
                    vm.museGadget.saveSdkToken(sdkTokenInput)
                        .onSuccess { message ->
                            sdkTokenInput = ""
                            feedback = message
                        }
                        .onFailure { err ->
                            feedback = err.message ?: "Token inválido."
                        }
                }
            }
            if (state.sdkTokenSet) {
                LumiChip("Remover token", false, Icons.Rounded.DeleteOutline) {
                    scope.launch {
                        vm.museGadget.saveSdkToken("")
                            .onSuccess { message -> feedback = message }
                    }
                }
            }
        }
    }

    // Controle da casa pela Muse
    LumiPanel {
        LumiLabel("Integração com a Casa", 15, bold = true)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Switch) {
                    scope.launch { vm.museGadget.setAllowHomeControl(!state.allowHomeControl) }
                }
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                LumiLabel("Permitir controle do Home Assistant pela Muse", 14, bold = true)
                MuseBodyText("Quando ativo, a Muse pode ligar/desligar luzes e aparelhos via comando.", 12, LumiMuted)
            }
            Switch(
                checked = state.allowHomeControl,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = LumiPrimary,
                    checkedThumbColor = LumiInk,
                    uncheckedTrackColor = LumiCard,
                    uncheckedThumbColor = LumiMuted,
                    uncheckedBorderColor = LumiBorder,
                ),
            )
        }
    }

    if (showImportDialog) {
        LumiAlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Importar pairing.json") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Cole o conteúdo do pairing.json gerado pelo muse-gadget-sdk em outro aparelho (com access_token e refresh_token).",
                        color = Color.LightGray,
                    )
                    OutlinedTextField(
                        value = importJsonInput,
                        onValueChange = { importJsonInput = it },
                        label = { Text("JSON de pareamento") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                LumiChip("Importar", true, Icons.Rounded.Check) {
                    scope.launch {
                        vm.museGadget.importPairingJson(importJsonInput)
                            .onSuccess {
                                showImportDialog = false
                                importJsonInput = ""
                                feedback = "Pareamento importado! Conectando à Muse…"
                            }
                            .onFailure { err ->
                                feedback = err.message ?: "Falha ao importar pairing.json."
                            }
                    }
                }
            },
            dismissButton = {
                LumiChip("Cancelar") { showImportDialog = false }
            },
        )
    }
}

@Composable
private fun InfoBadge(label: String, value: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(LumiCard)
            .border(1.dp, LumiBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LumiLabel("$label:", 11, LumiMuted)
        LumiLabel(value, 12, LumiText, true)
    }
}

@Composable
internal fun LumiMuseScreen(
    vm: LumiHomeViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val state by vm.museGadget.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }
    var autoSendOnVoiceResult by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val voiceRecorder = remember { MuseVoiceRecorder() }
    val voiceCapture = remember(context) { VoiceCapture(context.applicationContext, continuous = true) }
    DisposableEffect(voiceRecorder, voiceCapture) {
        onDispose {
            voiceRecorder.release()
            voiceCapture.release()
        }
    }
    val recorderState = voiceRecorder.state
    val voiceState = voiceCapture.state
    val isRecorderActive = recorderState.phase == VoiceRecorderPhase.RECORDING ||
        recorderState.phase == VoiceRecorderPhase.PROCESSING
    val isSpeechActive = voiceState.phase == VoicePhase.STARTING ||
        voiceState.phase == VoicePhase.LISTENING ||
        voiceState.phase == VoicePhase.PROCESSING
    val isVoiceActive = isRecorderActive || isSpeechActive
    val activeVoiceLevel = if (isRecorderActive) recorderState.level else voiceState.level
    val isVoiceProcessing = recorderState.phase == VoiceRecorderPhase.PROCESSING ||
        voiceState.phase == VoicePhase.PROCESSING

    fun beginListening() {
        feedback = null
        autoSendOnVoiceResult = false
        if (state.isConnected) {
            if (!voiceRecorder.start()) {
                feedback = voiceRecorder.state.error ?: "Não foi possível gravar áudio."
            }
            return
        }
        if (!voiceCapture.isAvailable()) {
            feedback = "Reconhecimento de voz indisponível neste aparelho."
            return
        }
        voiceCapture.start()
    }

    fun sendRecordedVoice() {
        if (recorderState.phase != VoiceRecorderPhase.RECORDING) return
        scope.launch {
            val note = voiceRecorder.stopAndGetWav()
            if (note == null) {
                feedback = "Áudio muito curto. Grave por mais tempo antes de enviar."
                return@launch
            }
            vm.museGadget.sendVoiceNote(note.wavBytes, note.durationMs)
                .onFailure { err -> feedback = err.message ?: "Falha ao enviar áudio" }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            beginListening()
        } else {
            feedback = "Permita o uso do microfone para falar com a Muse."
        }
    }

    fun startVoiceInput() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            beginListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun sendText(raw: String) {
        val clean = raw.trim()
        if (clean.isEmpty()) return
        if (!state.canChat) {
            feedback = if (state.sdkTokenSet) {
                "O token mgst_... requer pareamento via Bluetooth no app Muse. Para chat direto, adicione uma Meta API Key (LLM_...) em Configurações."
            } else {
                "Configure a Meta API Key (LLM_...) ou pareie via Bluetooth em Configurações → Muse."
            }
            return
        }
        draft = ""
        feedback = null
        scope.launch {
            vm.museGadget.sendChat(clean)
                .onFailure { err -> feedback = err.message ?: "Falha ao enviar" }
        }
    }

    LaunchedEffect(voiceState.phase, voiceState.text, voiceState.error) {
        when (voiceState.phase) {
            VoicePhase.RESULT -> {
                val spoken = voiceState.text.trim()
                val shouldSend = autoSendOnVoiceResult
                autoSendOnVoiceResult = false
                voiceCapture.cancel()
                if (spoken.isNotEmpty()) {
                    val combined = if (draft.isBlank()) spoken else "$draft $spoken"
                    if (shouldSend) {
                        draft = combined
                        sendText(combined)
                    } else {
                        draft = combined
                    }
                }
            }
            VoicePhase.ERROR -> {
                autoSendOnVoiceResult = false
                feedback = voiceState.error
                voiceCapture.cancel()
            }
            else -> Unit
        }
    }

    LaunchedEffect(state.chatMessages.size, state.streamingReply) {
        val total = state.chatMessages.size + if (state.streamingReply != null) 1 else 0
        if (total > 0) listState.animateScrollToItem(total - 1)
    }

    val badgeColor = statusColor(state)
    val now = currentTime()
    val clockText = remember(now) { SimpleDateFormat("HH:mm", museLocaleBr).format(Date(now)) }

    Box(Modifier.fillMaxSize().background(museScreenBg)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Cabeçalho opaco estilo ChatGPT
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(museBarBg)
                            .border(1.dp, museBarBorder, CircleShape)
                            .clickable(onClick = onBack)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Voltar",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Voltar",
                            color = Color.White,
                            fontFamily = UrbanistFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Icon(
                        painterResource(R.drawable.ic_brand_muse),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = Color.Unspecified,
                    )
                    Text(
                        text = state.museName?.let { "Muse · $it" } ?: "Muse",
                        color = Color.White,
                        fontFamily = UrbanistFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(museBarBg)
                            .border(1.dp, museBarBorder, CircleShape)
                            .clickable(onClick = onOpenSettings)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(badgeColor))
                        Text(
                            text = state.headerStatusLabel,
                            color = Color.White,
                            fontFamily = UrbanistFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(museBarBg)
                            .border(1.dp, museBarBorder, CircleShape)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Schedule, "Hora local", Modifier.size(15.dp), tint = Color.White)
                        Text(
                            text = clockText,
                            color = Color.White,
                            fontFamily = UrbanistFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(museBarBg)
                            .border(1.dp, museBarBorder, CircleShape)
                            .clickable(onClick = onOpenSettings),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Settings, "Configurações", Modifier.size(19.dp), tint = Color.White)
                    }
                }
            }

            // Aviso não-bloqueante quando ainda não há canal ativo de chat
            if (!state.canChat) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(museBannerBg)
                        .border(1.dp, museBannerBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (state.sdkTokenSet) {
                        Icon(Icons.Rounded.Bluetooth, null, Modifier.size(18.dp), tint = badgeColor)
                    } else {
                        Icon(painterResource(R.drawable.ic_brand_muse), null, Modifier.size(18.dp), tint = Color.Unspecified)
                    }
                    MuseBodyText(
                        text = when {
                            state.paired -> state.statusDetail
                            state.sdkTokenSet -> "Token SDK (mgst_...) salvo. Ele só autentica durante o pareamento único via Bluetooth no app oficial Muse. Para conversar direto sem Bluetooth, cole uma Meta API Key (LLM_...) em Configurações."
                            else -> "Configure sua Meta API Key (LLM_...) para chat direto pela internet, ou pareie via Bluetooth com o app oficial Muse."
                        },
                        size = 12,
                        color = Color(0xFFD1D1D6),
                        modifier = Modifier.weight(1f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (state.paired) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(museControlBg)
                                    .border(1.dp, museBarBorder, CircleShape)
                                    .clickable { vm.museGadget.reconnectNow() }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = "Reconectar",
                                    color = Color.White,
                                    fontFamily = UrbanistFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable(onClick = onOpenSettings)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = if (state.paired && state.connectionStatus == MuseConnectionStatus.ERROR) {
                                    "Revalidar"
                                } else {
                                    "Configurar"
                                },
                                color = Color.Black,
                                fontFamily = UrbanistFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = 820.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                if (state.chatMessages.isEmpty() && state.streamingReply == null) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 56.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = when {
                                    state.canChat -> "Como posso ajudar?"
                                    else -> "Muse"
                                },
                                color = Color.White,
                                fontFamily = UrbanistFamily,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            MuseBodyText(
                                text = when {
                                    state.isConnected -> "Muse Gadget conectado"
                                    state.metaApiConfigured -> state.metaModel
                                    else -> "Toque no microfone ou digite após conectar"
                                },
                                size = 13,
                                color = museTextMuted,
                            )
                            if (state.isConnected) {
                                Row(
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .clip(CircleShape)
                                        .background(museBarBg)
                                        .border(1.dp, museBarBorder, CircleShape)
                                        .clickable { scope.launch { vm.museGadget.refreshHistory() } }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Rounded.Refresh, null, Modifier.size(15.dp), tint = Color.White)
                                    Text("Atualizar histórico", color = Color.White, fontFamily = UrbanistFamily, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                items(state.chatMessages, key = { it.id }) { msg ->
                    val isUser = msg.role == "user"
                    MuseChatBubble(
                        label = if (isUser) "Você" else (state.museName ?: "Muse"),
                        text = msg.text,
                        time = TimeFormatters.formatClock(msg.timestampMs),
                        isUser = isUser,
                    )
                }

                state.streamingReply?.let { liveText ->
                    item(key = "streaming") {
                        MuseChatBubble(
                            label = state.museName ?: "Muse",
                            text = liveText,
                            time = "agora",
                            isUser = false,
                        )
                    }
                }

                if (state.isSending || state.agentActivity != null) {
                    item(key = "activity") {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = museSendBlue,
                            )
                            Text(
                                text = state.agentActivity ?: "Pensando…",
                                color = museTextMuted,
                                fontFamily = UrbanistFamily,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }

            // Transcrição em tempo real enquanto grava
            AnimatedVisibility(visible = isVoiceActive && voiceState.partial.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .widthIn(max = 820.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(museBannerBg)
                        .border(1.dp, museBannerBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = voiceState.partial,
                        color = Color(0xFFE5E5EA),
                        fontFamily = UrbanistFamily,
                        fontSize = 13.sp,
                    )
                }
            }

            feedback?.let { msg ->
                MuseBodyText(
                    msg,
                    12,
                    museAmber,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .widthIn(max = 820.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                )
            }

            // Barra inferior estilo ChatGPT (modo texto ou barra de gravação inline)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isVoiceActive) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 820.dp)
                            .fillMaxWidth()
                            .height(58.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(museBarBg)
                            .border(1.dp, museBarBorder, RoundedCornerShape(999.dp))
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Cancelar gravação
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(museControlBg)
                                .clickable {
                                    autoSendOnVoiceResult = false
                                    voiceRecorder.cancel()
                                    voiceCapture.cancel()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Close, "Cancelar gravação", Modifier.size(20.dp), tint = Color.White)
                        }

                        // Onda sonora em tempo real
                        MuseVoiceWaveform(
                            level = activeVoiceLevel,
                            isProcessing = isVoiceProcessing,
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp),
                        )

                        if (isRecorderActive) {
                            Text(
                                text = WavAudioEncoder.formatDuration(recorderState.elapsedMs),
                                color = Color.White,
                                fontFamily = UrbanistFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        } else {
                            // Parar (mantém texto no campo no modo Meta API)
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(museControlBg)
                                    .clickable(enabled = !isVoiceProcessing) {
                                        autoSendOnVoiceResult = false
                                        voiceCapture.stop()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Stop, "Parar gravação", Modifier.size(18.dp), tint = Color.White)
                            }
                        }

                        // Enviar áudio / texto (botão azul)
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(museSendBlue)
                                .clickable(enabled = !isVoiceProcessing) {
                                    if (isRecorderActive) {
                                        sendRecordedVoice()
                                    } else {
                                        autoSendOnVoiceResult = true
                                        voiceCapture.stop()
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isVoiceProcessing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White,
                                )
                            } else {
                                Icon(Icons.Rounded.ArrowUpward, "Enviar áudio", Modifier.size(20.dp), tint = Color.White)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 820.dp)
                            .fillMaxWidth()
                            .height(58.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(museBarBg)
                            .border(1.dp, museBarBorder, RoundedCornerShape(999.dp))
                            .padding(start = 20.dp, end = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (draft.isEmpty()) {
                                Text(
                                    text = "Pergunte qualquer coisa",
                                    color = museTextMuted,
                                    fontFamily = UrbanistFamily,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = draft,
                                onValueChange = { draft = it },
                                singleLine = true,
                                enabled = !state.isSending,
                                textStyle = TextStyle(
                                    color = Color.White,
                                    fontFamily = UrbanistFamily,
                                    fontSize = 15.sp,
                                ),
                                cursorBrush = SolidColor(Color.White),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        if (draft.isBlank()) {
                            // Microfone proeminente em branco sólido quando o campo está vazio
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .clickable(enabled = !state.isSending) { startVoiceInput() },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.Mic,
                                    contentDescription = "Falar com a Muse",
                                    modifier = Modifier.size(22.dp),
                                    tint = Color(0xFF0D0D0D),
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(museControlBg)
                                    .clickable(enabled = !state.isSending) { startVoiceInput() },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.Mic,
                                    contentDescription = "Ditar mais",
                                    modifier = Modifier.size(20.dp),
                                    tint = Color.White,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(museSendBlue)
                                    .clickable(enabled = !state.isSending) { sendText(draft) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowUpward,
                                    contentDescription = "Enviar",
                                    modifier = Modifier.size(20.dp),
                                    tint = Color.White,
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
private fun MuseVoiceWaveform(
    level: Float,
    isProcessing: Boolean,
    modifier: Modifier = Modifier,
) {
    val barCount = 52
    val samples = remember { mutableStateListOf<Float>().apply { repeat(barCount) { add(0f) } } }
    val latestLevel by rememberUpdatedState(level)
    val latestProcessing by rememberUpdatedState(isProcessing)

    LaunchedEffect(Unit) {
        var tick = 0
        while (true) {
            tick++
            val amp = if (latestProcessing) {
                0.28f + 0.14f * sin(tick * 0.6f)
            } else {
                val base = latestLevel.coerceIn(0f, 1f)
                val pulse = 0.05f + 0.03f * sin(tick * 0.9f)
                if (base > 0.08f) base else pulse
            }
            samples.removeAt(0)
            samples.add(amp.coerceIn(0.04f, 1f))
            delay(60L)
        }
    }

    Canvas(modifier = modifier) {
        val count = samples.size
        if (count == 0) return@Canvas
        val step = size.width / count
        val barWidth = (step * 0.34f).coerceIn(2.dp.toPx(), 3.2.dp.toPx())
        val minHeight = 3.dp.toPx()
        val maxHeight = size.height * 0.86f
        val centerY = size.height / 2f

        for (i in 0 until count) {
            val progress = i.toFloat() / (count - 1).coerceAtLeast(1)
            val amp = samples[i]
            val isRecent = progress > 0.62f
            val h = if (isRecent) {
                minHeight + (maxHeight - minHeight) * amp
            } else {
                minHeight + (maxHeight - minHeight) * amp * 0.25f
            }
            val color = if (isRecent) {
                Color.White.copy(alpha = 0.55f + 0.45f * amp)
            } else {
                Color(0xFF4F4F52)
            }
            val x = i * step + (step - barWidth) / 2f
            drawRoundRect(
                color = color,
                topLeft = Offset(x, centerY - h / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
private fun MuseChatBubble(label: String, text: String, time: String, isUser: Boolean) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .clip(shape)
                .background(if (isUser) museUserBubbleBg else museAssistantBubbleBg)
                .then(
                    if (isUser) Modifier
                    else Modifier.border(1.dp, museAssistantBubbleBorder, shape),
                )
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    color = if (isUser) Color(0xFFD1D1D6) else museSendBlue,
                    fontFamily = UrbanistFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = time,
                    color = museTextMuted,
                    fontFamily = UrbanistFamily,
                    fontSize = 10.sp,
                )
            }
            Text(
                text = text,
                color = Color.White,
                fontFamily = UrbanistFamily,
                fontSize = 15.sp,
                lineHeight = 21.sp,
            )
        }
    }
}

@Composable
internal fun MuseScreenCardOverlay(
    card: MuseScreenCard,
    onButton: (id: String, label: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 300.dp, max = 560.dp)
                .lumiGlassModalSurface(
                    shape = RoundedCornerShape(22.dp),
                    borderColor = museAccentColor.copy(alpha = 0.45f),
                )
                .clickable(enabled = false) {}
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(painterResource(R.drawable.ic_brand_muse), null, Modifier.size(22.dp), tint = Color.Unspecified)
                Text(
                    text = card.title,
                    color = Color.White,
                    fontFamily = UrbanistFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.1f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, "Fechar", Modifier.size(16.dp), tint = Color.White)
                }
            }

            card.imageUrl?.let { imgUrl ->
                AsyncImage(
                    model = imgUrl,
                    contentDescription = card.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
            }

            if (card.text.isNotBlank()) {
                Text(
                    text = card.text,
                    color = Color.White.copy(alpha = 0.92f),
                    fontFamily = UrbanistFamily,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                )
            }

            if (card.buttons.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    card.buttons.forEach { btn ->
                        LumiChip(btn.label, true) { onButton(btn.id, btn.label) }
                    }
                }
            }
        }
    }
}

/**
 * Widget "Espaço do Muse": área livre no painel onde a Muse pode renderizar HTML/SVG/JS,
 * imagens, textos e botões via `muse_space.show` (ou `screen.show(target="space")`).
 */
@Composable
internal fun MuseSpaceWidget(
    vm: LumiHomeViewModel,
    modifier: Modifier,
    onOpenMuse: () -> Unit,
) {
    val style = LocalCardStyle.current
    val museState by vm.museGadget.state.collectAsStateWithLifecycle()
    val card = museState.spaceCard

    Box(modifier = modifier.panelCard(style.background)) {
        if (card == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onOpenMuse)
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_brand_muse),
                    contentDescription = "Espaço do Muse",
                    modifier = Modifier.size(34.dp),
                    tint = Color.Unspecified,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Espaço do Muse",
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (museState.canChat) "Livre para a Muse exibir qualquer conteúdo"
                    else "Conecte a Muse em Ajustes",
                    color = style.ink.copy(alpha = 0.65f),
                    fontFamily = UrbanistFamily,
                    fontSize = 10.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        } else if (card.html != null) {
            MuseSpaceHtmlView(
                html = card.html,
                modifier = Modifier.fillMaxSize(),
            )
            if (card.buttons.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                ) {
                    card.buttons.forEach { btn ->
                        LumiChip(btn.label, true) {
                            vm.museGadget.pressSpaceButton(btn.id, btn.label)
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { vm.museGadget.dismissSpaceCard() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Close, "Limpar espaço", Modifier.size(14.dp), tint = Color.White)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_brand_muse),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = Color.Unspecified,
                    )
                    Text(
                        text = card.title.ifBlank { "Espaço do Muse" },
                        color = style.ink,
                        fontFamily = UrbanistFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(style.ink.copy(alpha = 0.12f))
                            .clickable { vm.museGadget.dismissSpaceCard() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Close, "Limpar espaço", Modifier.size(13.dp), tint = style.ink)
                    }
                }
                card.imageUrl?.let { imgUrl ->
                    AsyncImage(
                        model = imgUrl,
                        contentDescription = card.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 160.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                }
                if (card.text.isNotBlank()) {
                    Text(
                        text = card.text,
                        color = style.ink.copy(alpha = 0.90f),
                        fontFamily = UrbanistFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
                if (card.buttons.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        card.buttons.forEach { btn ->
                            LumiChip(btn.label, true) {
                                vm.museGadget.pressSpaceButton(btn.id, btn.label)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MuseSpaceHtmlView(
    html: String,
    modifier: Modifier = Modifier,
) {
    androidx.compose.ui.viewinterop.AndroidView(
        modifier = modifier,
        factory = { ctx ->
            android.webkit.WebView(ctx).apply {
                layoutParams = android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                overScrollMode = android.webkit.WebView.OVER_SCROLL_NEVER
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                isClickable = false
                isFocusable = false
                isFocusableInTouchMode = false
                setOnTouchListener { _, _ -> false }
                settings.apply {
                    javaScriptEnabled = true
                    loadsImagesAutomatically = true
                    blockNetworkImage = false
                    domStorageEnabled = false
                    allowFileAccess = false
                    allowContentAccess = false
                    mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                        isAlgorithmicDarkeningAllowed = false
                    }
                }
                webViewClient = object : android.webkit.WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: android.webkit.WebView?,
                        request: android.webkit.WebResourceRequest?,
                    ): Boolean = true
                }
                tag = html
                loadDataWithBaseURL("https://muse.ai/", html, "text/html", "UTF-8", null)
            }
        },
        update = { webView ->
            if (webView.tag != html) {
                webView.tag = html
                webView.loadDataWithBaseURL("https://muse.ai/", html, "text/html", "UTF-8", null)
            }
        },
        onRelease = { webView ->
            webView.stopLoading()
            webView.destroy()
        },
    )
}
