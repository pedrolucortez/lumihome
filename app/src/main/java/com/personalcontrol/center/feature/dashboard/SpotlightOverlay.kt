package com.personalcontrol.center.feature.dashboard

import android.Manifest
import android.content.pm.PackageManager
import android.view.ViewTreeObserver
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.Comment
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.personalcontrol.center.R
import com.personalcontrol.center.core.common.VoiceCapture
import com.personalcontrol.center.core.common.VoicePhase
import com.personalcontrol.center.core.common.VoiceUiState
import com.personalcontrol.center.core.design.AiAuraTheme
import com.personalcontrol.center.core.design.GeistFamily
import com.personalcontrol.center.core.design.IndustrialColors
import com.personalcontrol.center.core.design.InstalledAppIcon
import com.personalcontrol.center.core.design.MetaAiRingIcon
import com.personalcontrol.center.core.design.SpaceGroteskFamily
import com.personalcontrol.center.core.design.SpaceMonoFamily
import com.personalcontrol.center.core.design.MesaColors
import com.personalcontrol.center.core.design.UrbanistFamily
import com.personalcontrol.center.core.design.LocalAppThemeStyle
import com.personalcontrol.center.core.datastore.AppThemeStyle
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

/** Regras puras do Spotlight, separadas da interface para poderem ser testadas sem Android. */
internal object SpotlightLogic {
    private val diacritics = Regex("\\p{M}+")
    private val whitespace = Regex("\\s+")

    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(diacritics, "")
            .lowercase(Locale.ROOT)
            .trim()

    fun matches(action: SpotlightAction, query: String): Boolean {
        val terms = normalize(query).split(whitespace).filter { it.isNotEmpty() }
        if (terms.isEmpty()) return true
        val haystack = normalize(
            buildList {
                add(action.label)
                add(action.subtitle)
                addAll(action.keywords)
            }.joinToString(" "),
        )
        return terms.all { haystack.contains(it) }
    }

    /**
     * A primeira linha vira o título. Se ela for maior que [titleLimit], o restante continua no
     * corpo em vez de ser cortado, para a captura não perder conteúdo.
     */
    fun splitCapture(text: String, titleLimit: Int = 120): Pair<String, String>? {
        val clean = text.trim()
        if (clean.isEmpty()) return null
        val lines = clean.lines()
        val firstLine = lines.first().trim()
        val rest = lines.drop(1).joinToString("\n").trim()
        val title = if (firstLine.length <= titleLimit) firstLine else firstLine.take(titleLimit).trimEnd()
        val overflow = if (firstLine.length <= titleLimit) "" else firstLine.drop(titleLimit).trim()
        val body = listOf(overflow, rest).filter { it.isNotBlank() }.joinToString("\n")
        return title to body
    }

    fun appendDictation(current: String, spoken: String): String {
        val left = current.trimEnd()
        val right = spoken.trim()
        return when {
            right.isEmpty() -> left
            left.isEmpty() -> right
            else -> "$left $right"
        }
    }

    /** O relógio aceita deslizar para cima ou para baixo; os dois sentidos abrem o Spotlight. */
    fun isSpotlightSwipe(totalDragPx: Float, thresholdPx: Float): Boolean =
        abs(totalDragPx) >= thresholdPx
}

internal enum class SpotlightAction(
    val label: String,
    val subtitle: String,
    val keywords: List<String> = emptyList(),
) {
    DASHBOARD("Painel", "Visão geral dos widgets", listOf("dashboard", "inicio", "home", "principal")),
    PLAYER("Player", "Música em tela cheia", listOf("spotify", "musica", "tocar")),
    FOCUS("Foco", "Relógio grande e Pomodoro", listOf("pomodoro", "timer", "relogio", "clock")),
    CODEX("Codex", "Uso e limites da OpenAI", listOf("openai", "tokens", "limites", "gpt")),
    SPOTIFY("Spotify", "Detalhes e controle da música", listOf("musica", "player", "tocando")),
    MUSE("Muse", "Alertas e central do Muse", listOf("meta", "ia", "alertas")),
    DOT("Dot", "Conversas e notas do ChatGPT", listOf("chatgpt", "openai", "voz", "transcricoes")),
    AGENDA("Agenda", "Calendário do aparelho", listOf("calendario", "eventos", "reunioes", "compromissos")),
    REDMINE("Redmine", "Tarefas e sprints", listOf("tarefas", "issues", "sprint", "projetos")),
    STREAM_DECK("Stream Deck", "Botões para controlar o Mac", listOf("mac", "atalhos", "deck", "botoes", "volume")),
    REMINDERS("Lembretes", "Tarefas sincronizadas e locais", listOf("todos", "tarefas", "lembrete")),
    WIDGETS("Widgets", "Visibilidade dos widgets", listOf("painel", "visiveis", "mostrar", "ocultar")),
    SETTINGS("Ajustes", "Integrações e sistema", listOf("config", "configuracoes", "settings", "sincronizacao")),
    CHATGPT_APP("App ChatGPT", "Abrir o ChatGPT", listOf("openai", "gpt")),
    MUSE_APP("App Muse", "Abrir o Muse / Meta AI", listOf("meta", "ia")),
    SCRATCHPAD("Post-it", "Abrir a nota rápida", listOf("nota", "notes", "anotacao", "recado")),
    END_OF_DAY("Fechar dia", "Checklist e pendências", listOf("fim do dia", "revisao", "eod")),
    QUICK_ADD_REMINDER("Novo lembrete", "Criar um lembrete rápido", listOf("adicionar", "tarefa", "task")),
}

internal enum class SpotlightCaptureTarget(val label: String) {
    REMINDER("Lembrete"),
    NOTE("Nota"),
    CHATGPT("ChatGPT"),
    MUSE("Muse"),
    REDMINE("Redmine"),
}

private data class SpotlightPalette(
    val scrim: Color,
    val surface: Color,
    val field: Color,
    val card: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color,
    val headingFont: FontFamily,
    val labelFont: FontFamily,
)

private fun spotlightPalette(isIndustrial: Boolean): SpotlightPalette = if (isIndustrial) {
    SpotlightPalette(
        scrim = Color.Black.copy(alpha = 0.78f),
        surface = IndustrialColors.Surface,
        field = IndustrialColors.PillBg,
        card = IndustrialColors.PillBg,
        border = IndustrialColors.SurfaceBorder,
        textPrimary = IndustrialColors.TextPrimary,
        textSecondary = IndustrialColors.TextMuted,
        accent = IndustrialColors.Orange,
        onAccent = Color.Black,
        danger = IndustrialColors.Danger,
        headingFont = GeistFamily,
        labelFont = SpaceMonoFamily,
    )
} else {
    SpotlightPalette(
        scrim = Color.Black.copy(alpha = 0.76f),
        surface = Color(0xFF14161B),
        field = Color(0xFF1E2027),
        card = Color(0xFF1E2027),
        border = Color(0xFF2D3038),
        textPrimary = Color(0xFFF5F5F7),
        textSecondary = Color(0xFF9A9CA6),
        accent = Color(0xFF5BD15F),
        onAccent = Color.Black,
        danger = Color(0xFFF05252),
        headingFont = SpaceGroteskFamily,
        labelFont = SpaceMonoFamily,
    )
}

private fun SpotlightPalette.captureTint(target: SpotlightCaptureTarget): Color = when (target) {
    SpotlightCaptureTarget.REMINDER -> Color(0xFF5BD15F)
    SpotlightCaptureTarget.NOTE -> Color(0xFFF59E0B)
    SpotlightCaptureTarget.CHATGPT -> AiAuraTheme.CHATGPT.accent
    SpotlightCaptureTarget.MUSE -> AiAuraTheme.META_AI.accent
    SpotlightCaptureTarget.REDMINE -> Color(0xFFF97316)
}

/**
 * Gesto compartilhado pelos relógios do painel e das telas Player/Foco: deslizar no sentido
 * vertical sobre o relógio abre o Spotlight.
 */
@Composable
internal fun rememberSpotlightSwipeModifier(onOpen: () -> Unit): Modifier {
    val haptics = LocalHapticFeedback.current
    val latestOnOpen by rememberUpdatedState(onOpen)
    return Modifier.pointerInput(haptics) {
        var totalDrag = 0f
        detectVerticalDragGestures(
            onDragStart = { totalDrag = 0f },
            onVerticalDrag = { _, dragAmount -> totalDrag += dragAmount },
            onDragEnd = {
                if (SpotlightLogic.isSpotlightSwipe(totalDrag, 44.dp.toPx())) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestOnOpen()
                }
                totalDrag = 0f
            },
            onDragCancel = { totalDrag = 0f },
        )
    }
}

/**
 * Spotlight do painel: atalhos para as telas/ações disponíveis e uma captura universal por texto
 * ou voz que pode ser salva como lembrete/nota ou enviada para ChatGPT, Muse ou Redmine.
 */
@Composable
internal fun QuickCaptureSpotlight(
    isIndustrial: Boolean,
    currentPage: StandByPage,
    canCreateRedmineTask: Boolean,
    onDismiss: () -> Unit,
    onAction: (SpotlightAction) -> Unit,
    onCapture: (SpotlightCaptureTarget, String) -> Unit,
) {
    val mesa = LocalAppThemeStyle.current == AppThemeStyle.MESA
    val mesaAccent = if (mesa) MesaColors.Green else Color.Unspecified
    val palette = remember(isIndustrial, mesa, mesaAccent) {
        if (mesa) SpotlightPalette(
            scrim = Color.Black.copy(alpha = 0.76f), surface = MesaColors.Screen,
            field = MesaColors.Tile, card = MesaColors.Panel, border = MesaColors.Border,
            textPrimary = MesaColors.Text, textSecondary = MesaColors.Muted,
            accent = mesaAccent, onAccent = MesaColors.OnGreen, danger = MesaColors.Danger,
            headingFont = UrbanistFamily, labelFont = UrbanistFamily,
        ) else spotlightPalette(isIndustrial)
    }
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val voice = remember { VoiceCapture(context.applicationContext) }
    val imeVisible by rememberSpotlightImeVisible()
    var query by remember { mutableStateOf("") }
    var voiceOpen by remember { mutableStateOf(false) }
    val voiceState = voice.state

    DisposableEffect(voice) {
        onDispose { voice.release() }
    }

    val dismissAll: () -> Unit = {
        voice.cancel()
        onDismiss()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            voice.start()
        } else {
            voice.fail("Permita o uso do microfone para ditar por voz.")
        }
    }

    val startVoice: () -> Unit = {
        focusManager.clearFocus()
        voiceOpen = true
        when {
            !voice.isAvailable() -> voice.fail("Reconhecimento de voz indisponível neste aparelho.")
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED -> voice.start()
            else -> permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(voice.state.phase, voice.state.text) {
        if (voiceOpen && voice.state.phase == VoicePhase.RESULT && voice.state.text.isNotBlank()) {
            query = SpotlightLogic.appendDictation(query, voice.state.text)
            voiceOpen = false
            voice.cancel()
        }
    }

    val captureTargets = remember(canCreateRedmineTask) {
        SpotlightCaptureTarget.entries.filter {
            it != SpotlightCaptureTarget.REDMINE || canCreateRedmineTask
        }
    }
    val filteredActions = remember(query, mesa) {
        SpotlightAction.entries.filter { (!mesa || it != SpotlightAction.FOCUS) && SpotlightLogic.matches(it, query) }
    }

    Dialog(
        onDismissRequest = dismissAll,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = dismissAll,
                ),
            contentAlignment = if (imeVisible) Alignment.TopCenter else Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .widthIn(max = 680.dp)
                    .heightIn(max = if (imeVisible) 210.dp else 360.dp)
                    .padding(top = if (imeVisible) 10.dp else 0.dp)
                    .shadow(24.dp, RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(palette.surface)
                    .border(BorderStroke(1.dp, palette.border), RoundedCornerShape(24.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(palette.accent.copy(alpha = 0.15f))
                            .border(BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f)), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SPOTLIGHT",
                            fontFamily = palette.labelFont,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            color = palette.textSecondary,
                        )
                        Text(
                            text = when {
                                voiceOpen -> "Ditado por voz"
                                query.isBlank() -> "Atalhos e captura rápida"
                                else -> "Escolha para onde enviar"
                            },
                            fontFamily = palette.headingFont,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(onClick = dismissAll),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Fechar Spotlight",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }

                SpotlightComposer(
                    palette = palette,
                    query = query,
                    onQueryChange = { value -> if (!voiceOpen) query = value.take(4_000) },
                    voiceOpen = voiceOpen,
                    listening = voiceState.phase == VoicePhase.STARTING ||
                        voiceState.phase == VoicePhase.LISTENING,
                    onMicClick = {
                        when {
                            voiceOpen && (voiceState.phase == VoicePhase.STARTING ||
                                voiceState.phase == VoicePhase.LISTENING) -> voice.stop()
                            voiceOpen && voiceState.phase == VoicePhase.ERROR -> startVoice()
                            voiceOpen -> {
                                voice.cancel()
                                voiceOpen = false
                            }
                            else -> startVoice()
                        }
                    },
                    onClear = { query = "" },
                )

                if (voiceOpen) {
                    SpotlightVoicePanel(
                        state = voiceState,
                        palette = palette,
                        onCancel = {
                            voice.cancel()
                            voiceOpen = false
                        },
                        onRetry = startVoice,
                        onFinish = voice::stop,
                    )
                } else {
                    val canCapture = query.isNotBlank()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        captureTargets.forEach { target ->
                            SpotlightCaptureButton(
                                target = target,
                                palette = palette,
                                enabled = canCapture,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val text = query.trim()
                                    if (text.isNotEmpty()) {
                                        onCapture(target, text)
                                        dismissAll()
                                    }
                                },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (query.isBlank()) "DISPONÍVEIS" else "ATALHOS",
                            fontFamily = palette.labelFont,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = palette.textSecondary,
                        )
                        Text(
                            text = filteredActions.size.toString(),
                            fontFamily = palette.labelFont,
                            fontSize = 10.sp,
                            color = palette.textSecondary,
                        )
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = if (imeVisible) 44.dp else 220.dp),
                    ) {
                        if (filteredActions.isEmpty()) {
                            item {
                                Text(
                                    text = "Nenhum atalho encontrado. Use a captura acima.",
                                    fontSize = 11.5.sp,
                                    fontFamily = palette.headingFont,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                )
                            }
                        } else {
                            items(filteredActions.chunked(3)) { actions ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    actions.forEach { action ->
                                        val current = action.isCurrentPage(currentPage)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(vertical = 3.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(palette.card)
                                                .border(1.dp, if (current) palette.accent else palette.border, RoundedCornerShape(12.dp))
                                                .clickable {
                                                    onAction(action)
                                                    dismissAll()
                                                }
                                                .padding(horizontal = 6.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                SpotlightActionIcon(action, if (current) palette.accent else palette.textPrimary, Modifier.size(16.dp))
                                                Text(action.label, fontFamily = palette.headingFont, fontSize = 11.sp,
                                                    color = palette.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                    repeat(3 - actions.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotlightComposer(
    palette: SpotlightPalette,
    query: String,
    onQueryChange: (String) -> Unit,
    voiceOpen: Boolean,
    listening: Boolean,
    onMicClick: () -> Unit,
    onClear: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val focusManager = LocalFocusManager.current
    val shape = RoundedCornerShape(15.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.field)
            .border(BorderStroke(1.dp, if (focused) palette.accent else palette.border), shape)
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = if (focused) palette.accent else palette.textSecondary,
            modifier = Modifier.size(17.dp),
        )
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            enabled = !voiceOpen,
            maxLines = 2,
            interactionSource = interactionSource,
            textStyle = TextStyle(
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontFamily = palette.headingFont,
            ),
            cursorBrush = SolidColor(palette.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = if (voiceOpen) "Ouvindo…" else "Digite ou fale qualquer coisa…",
                            fontSize = 14.sp,
                            fontFamily = palette.headingFont,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    inner()
                }
            },
        )
        if (query.isNotEmpty() && !voiceOpen) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClear),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Limpar captura",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (voiceOpen) palette.accent else palette.card)
                .border(
                    BorderStroke(1.dp, if (voiceOpen) palette.accent else palette.border),
                    CircleShape,
                )
                .clickable(onClick = onMicClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (voiceOpen && listening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                contentDescription = when {
                    voiceOpen && listening -> "Concluir ditado"
                    voiceOpen -> "Fechar ditado"
                    else -> "Ditar por voz"
                },
                tint = if (voiceOpen) palette.onAccent else palette.textPrimary,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
private fun SpotlightCaptureButton(
    target: SpotlightCaptureTarget,
    palette: SpotlightPalette,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val tint = palette.captureTint(target)
    val shape = RoundedCornerShape(11.dp)
    Row(
        modifier = modifier
            .height(38.dp)
            .clip(shape)
            .background(if (enabled) tint.copy(alpha = 0.14f) else palette.card)
            .border(
                BorderStroke(1.dp, if (enabled) tint.copy(alpha = 0.55f) else palette.border),
                shape,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
            CaptureTargetIcon(
                target = target,
                tint = if (enabled) tint else palette.textSecondary,
                modifier = Modifier.size(15.dp),
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = target.label,
            fontFamily = palette.headingFont,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) palette.textPrimary else palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CaptureTargetIcon(
    target: SpotlightCaptureTarget,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    when (target) {
        SpotlightCaptureTarget.REMINDER -> Icon(
            imageVector = Icons.Rounded.TaskAlt,
            contentDescription = null,
            tint = tint,
            modifier = modifier,
        )
        SpotlightCaptureTarget.NOTE -> Icon(
            imageVector = Icons.Rounded.EditNote,
            contentDescription = null,
            tint = tint,
            modifier = modifier,
        )
        SpotlightCaptureTarget.CHATGPT -> Icon(
            painter = painterResource(R.drawable.ic_brand_chatgpt),
            contentDescription = null,
            tint = tint,
            modifier = modifier,
        )
        SpotlightCaptureTarget.MUSE -> InstalledAppIcon(
            packageName = "com.facebook.aura",
            contentDescription = null,
            modifier = modifier,
            fallback = { MetaAiRingIcon(modifier = modifier, strokeWidth = 1.6.dp, active = true) },
        )
        SpotlightCaptureTarget.REDMINE -> Icon(
            imageVector = Icons.AutoMirrored.Rounded.Assignment,
            contentDescription = null,
            tint = tint,
            modifier = modifier,
        )
    }
}

@Composable
private fun SpotlightActionRow(
    action: SpotlightAction,
    isCurrent: Boolean,
    palette: SpotlightPalette,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(palette.card)
                .border(BorderStroke(1.dp, palette.border), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            SpotlightActionIcon(
                action = action,
                tint = if (isCurrent) palette.accent else palette.textPrimary,
                modifier = Modifier.size(15.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = action.label,
                    fontFamily = palette.headingFont,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isCurrent) {
                    Text(
                        text = "atual",
                        fontFamily = palette.labelFont,
                        fontSize = 9.sp,
                        color = palette.accent,
                    )
                }
            }
            Text(
                text = action.subtitle,
                fontFamily = palette.headingFont,
                fontSize = 10.5.sp,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SpotlightActionIcon(
    action: SpotlightAction,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    when (action) {
        SpotlightAction.DASHBOARD -> SpotlightVectorIcon(Icons.Rounded.GridView, "Painel", tint, modifier)
        SpotlightAction.PLAYER -> SpotlightVectorIcon(Icons.Rounded.MusicNote, "Player", tint, modifier)
        SpotlightAction.FOCUS -> SpotlightVectorIcon(Icons.Rounded.Timer, "Foco", tint, modifier)
        SpotlightAction.CODEX -> SpotlightVectorIcon(Icons.Rounded.AutoAwesome, "Codex", tint, modifier)
        SpotlightAction.SPOTIFY -> SpotlightVectorIcon(Icons.Rounded.PlayCircle, "Spotify", tint, modifier)
        SpotlightAction.MUSE -> InstalledAppIcon(
            packageName = "com.facebook.aura",
            contentDescription = "Muse",
            modifier = modifier,
            fallback = { MetaAiRingIcon(modifier = modifier, strokeWidth = 1.6.dp, active = true) },
        )
        SpotlightAction.DOT -> SpotlightVectorIcon(
            Icons.AutoMirrored.Rounded.Comment,
            "Dot",
            tint,
            modifier,
        )
        SpotlightAction.AGENDA -> SpotlightVectorIcon(Icons.Rounded.CalendarToday, "Agenda", tint, modifier)
        SpotlightAction.REDMINE -> SpotlightVectorIcon(
            Icons.AutoMirrored.Rounded.Assignment,
            "Redmine",
            tint,
            modifier,
        )
        SpotlightAction.STREAM_DECK -> SpotlightVectorIcon(Icons.Rounded.Apps, "Stream Deck", tint, modifier)
        SpotlightAction.REMINDERS -> SpotlightVectorIcon(Icons.Rounded.TaskAlt, "Lembretes", tint, modifier)
        SpotlightAction.WIDGETS -> SpotlightVectorIcon(Icons.Rounded.Tune, "Widgets", tint, modifier)
        SpotlightAction.SETTINGS -> SpotlightVectorIcon(Icons.Rounded.Settings, "Ajustes", tint, modifier)
        SpotlightAction.CHATGPT_APP -> Icon(
            painter = painterResource(R.drawable.ic_brand_chatgpt),
            contentDescription = "ChatGPT",
            tint = tint,
            modifier = modifier,
        )
        SpotlightAction.MUSE_APP -> InstalledAppIcon(
            packageName = "com.facebook.aura",
            contentDescription = "Muse",
            modifier = modifier,
            fallback = { MetaAiRingIcon(modifier = modifier, strokeWidth = 1.6.dp, active = true) },
        )
        SpotlightAction.SCRATCHPAD -> SpotlightVectorIcon(Icons.Rounded.EditNote, "Post-it", tint, modifier)
        SpotlightAction.END_OF_DAY -> SpotlightVectorIcon(Icons.Rounded.Checklist, "Fechar dia", tint, modifier)
        SpotlightAction.QUICK_ADD_REMINDER -> SpotlightVectorIcon(Icons.Rounded.Add, "Novo lembrete", tint, modifier)
    }
}

@Composable
private fun SpotlightVectorIcon(
    icon: ImageVector,
    description: String,
    tint: Color,
    modifier: Modifier,
) {
    Icon(
        imageVector = icon,
        contentDescription = description,
        tint = tint,
        modifier = modifier,
    )
}

@Composable
private fun SpotlightVoicePanel(
    state: VoiceUiState,
    palette: SpotlightPalette,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onFinish: () -> Unit,
) {
    val listening = state.phase == VoicePhase.STARTING || state.phase == VoicePhase.LISTENING
    val working = listening || state.phase == VoicePhase.PROCESSING
    val headline = when (state.phase) {
        VoicePhase.STARTING -> "Preparando o microfone…"
        VoicePhase.LISTENING -> if (state.partial.isBlank()) "Ouvindo. Pode falar." else state.partial
        VoicePhase.PROCESSING -> if (state.partial.isBlank()) "Transcrevendo…" else state.partial
        VoicePhase.RESULT -> state.text
        VoicePhase.ERROR -> state.error ?: "Não foi possível ouvir."
        VoicePhase.IDLE -> ""
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(palette.card)
            .border(BorderStroke(1.dp, palette.border), RoundedCornerShape(13.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(palette.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = headline,
                modifier = Modifier.weight(1f),
                fontFamily = palette.headingFont,
                fontSize = 13.sp,
                color = if (state.phase == VoicePhase.ERROR) palette.danger else palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (state.phase == VoicePhase.ERROR) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SpotlightPillButton(
                    label = "Fechar",
                    icon = Icons.Rounded.Close,
                    palette = palette,
                    filled = false,
                    onClick = onCancel,
                )
                SpotlightPillButton(
                    label = "Tentar de novo",
                    icon = Icons.Rounded.Mic,
                    palette = palette,
                    filled = true,
                    onClick = onRetry,
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SpotlightPillButton(
                    label = "Cancelar",
                    icon = Icons.Rounded.Close,
                    palette = palette,
                    filled = false,
                    onClick = onCancel,
                )
                SpotlightPillButton(
                    label = if (state.phase == VoicePhase.PROCESSING) "Transcrevendo" else "Concluir",
                    icon = if (state.phase == VoicePhase.PROCESSING) Icons.Rounded.Check else Icons.Rounded.Stop,
                    palette = palette,
                    filled = true,
                    enabled = working,
                    onClick = onFinish,
                )
            }
        }
    }
}

@Composable
private fun SpotlightPillButton(
    label: String,
    icon: ImageVector,
    palette: SpotlightPalette,
    filled: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(999.dp)
    val alpha = if (enabled) 1f else 0.5f
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (filled) palette.accent.copy(alpha = alpha) else palette.card)
            .border(BorderStroke(1.dp, if (filled) Color.Transparent else palette.border), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (filled) palette.onAccent else palette.textPrimary,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = label,
            fontFamily = palette.headingFont,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (filled) palette.onAccent else palette.textPrimary,
            maxLines = 1,
        )
    }
}

private fun SpotlightAction.isCurrentPage(page: StandByPage): Boolean = when (this) {
    SpotlightAction.DASHBOARD -> page == StandByPage.DASHBOARD
    SpotlightAction.PLAYER -> page == StandByPage.PLAYER
    SpotlightAction.FOCUS -> page == StandByPage.FOCUS
    else -> false
}

/** Verdadeiro enquanto o teclado está aberto (a janela do diálogo não repassa os insets ao Compose). */
@Composable
private fun rememberSpotlightImeVisible(): State<Boolean> {
    val view = LocalView.current
    val visible = remember { mutableStateOf(false) }
    DisposableEffect(view) {
        val listener = ViewTreeObserver.OnGlobalLayoutListener {
            visible.value = ViewCompat.getRootWindowInsets(view)
                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
        }
        view.viewTreeObserver.addOnGlobalLayoutListener(listener)
        onDispose { view.viewTreeObserver.removeOnGlobalLayoutListener(listener) }
    }
    return visible
}
