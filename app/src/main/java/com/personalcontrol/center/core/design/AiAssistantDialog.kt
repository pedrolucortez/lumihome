package com.personalcontrol.center.core.design

import android.Manifest
import android.content.pm.PackageManager
import android.view.ViewTreeObserver
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.personalcontrol.center.core.common.VoiceCapture
import com.personalcontrol.center.core.common.VoicePhase

/** Cores e tipografia do diálogo, para o mesmo layout valer nos temas Clássico e Industrial. */
data class AiDialogStyle(
    val surface: Color,
    val field: Color,
    val fieldBorder: Color,
    val chip: Color,
    val chipBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color,
    val corner: Dp,
    val headingFont: FontFamily? = null,
    val labelFont: FontFamily? = null,
    val uppercaseBrand: Boolean = false,
)

data class AiSuggestion(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

/** Os três atalhos do painel (resumo do dia, sprint, próxima reunião), iguais para ChatGPT e Muse. */
fun aiDefaultSuggestions(
    onSummarizeDay: () -> Unit,
    onPrioritizeSprint: () -> Unit,
    onPrepNextMeeting: () -> Unit,
): List<AiSuggestion> = listOf(
    AiSuggestion("Resumir meu dia", "Agenda, tarefas e lembretes", Icons.Rounded.AutoAwesome, onSummarizeDay),
    AiSuggestion("Priorizar a sprint", "O que fazer primeiro no Redmine", Icons.AutoMirrored.Rounded.FormatListBulleted, onPrioritizeSprint),
    AiSuggestion("Próxima reunião", "Briefing e pontos de pauta", Icons.Rounded.Schedule, onPrepNextMeeting),
)

private val AiAuraTheme.orbHighlight: Color
    get() = when (this) {
        AiAuraTheme.CHATGPT -> Color(0xFF9CF0D8)
        AiAuraTheme.META_AI -> Color(0xFF38BDF8)
    }

/**
 * Diálogo de assistente no estilo do app do ChatGPT: saudação, atalhos em cartões, campo
 * arredondado com microfone e botão de enviar, e uma tela de voz própria (orbe que pulsa com a voz,
 * transcrição ao vivo) em vez de abrir a janela de voz do Google.
 */
@Composable
fun AiAssistantDialog(
    theme: AiAuraTheme,
    style: AiDialogStyle,
    brandName: String,
    greeting: String,
    placeholder: String,
    brandIcon: @Composable (Modifier) -> Unit,
    suggestions: List<AiSuggestion>,
    onDismiss: () -> Unit,
    onSend: (String) -> Unit,
    onOpenApp: () -> Unit,
    onOpenAppVoice: () -> Unit,
) {
    val context = LocalContext.current
    val voice = rememberVoiceCapture()
    var prompt by remember { mutableStateOf("") }
    var voiceOpen by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    // Em paisagem o teclado cobre mais da metade da tela: com ele aberto, some a saudação e os
    // atalhos e sobram só o cabeçalho e o campo, que cabem no espaço que resta.
    val imeVisible by rememberImeVisible()

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) voice.start() else voice.fail("Permita o uso do microfone para ditar por voz.")
    }
    val startVoice: () -> Unit = {
        focusManager.clearFocus()
        voiceOpen = true
        when {
            !voice.isAvailable() -> voice.fail("Reconhecimento de voz indisponível neste aparelho.")
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED ->
                voice.start()
            else -> permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    val closeVoice: () -> Unit = {
        voice.cancel()
        voiceOpen = false
    }

    AiCenterModalDialog(
        theme = theme,
        backgroundColor = style.surface,
        cornerRadius = style.corner,
        onDismiss = {
            voice.cancel()
            onDismiss()
        },
        modalWidth = 540.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 330.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            AiDialogHeader(
                style = style,
                brandName = brandName,
                brandIcon = brandIcon,
                subtitle = if (voiceOpen) "Ditado por voz" else null,
                onOpenApp = onOpenApp,
                onClose = if (voiceOpen) closeVoice else null,
            )
            if (voiceOpen) {
                AiVoicePanel(
                    theme = theme,
                    style = style,
                    voice = voice,
                    onCancel = closeVoice,
                    onRetry = startVoice,
                    onEdit = { text ->
                        prompt = text
                        voiceOpen = false
                    },
                    onSend = onSend,
                )
            } else {
                if (!imeVisible) Text(
                    text = greeting,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp),
                    textAlign = TextAlign.Center,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = style.headingFont,
                    color = style.textPrimary,
                ) else Spacer(modifier = Modifier.size(10.dp))
                if (suggestions.isNotEmpty() && !imeVisible) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        suggestions.forEach { suggestion ->
                            AiSuggestionCard(suggestion = suggestion, style = style, modifier = Modifier.weight(1f))
                        }
                    }
                    Spacer(modifier = Modifier.size(12.dp))
                }
                AiComposer(
                    style = style,
                    prompt = prompt,
                    placeholder = placeholder,
                    onPromptChange = { prompt = it },
                    onSend = { if (prompt.isNotBlank()) onSend(prompt.trim()) },
                    onDictate = startVoice,
                    onOpenAppVoice = onOpenAppVoice,
                )
            }
        }
    }
}

@Composable
private fun AiDialogHeader(
    style: AiDialogStyle,
    brandName: String,
    brandIcon: @Composable (Modifier) -> Unit,
    subtitle: String?,
    onOpenApp: () -> Unit,
    onClose: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            brandIcon(Modifier.size(22.dp))
            Text(
                text = if (style.uppercaseBrand) brandName.uppercase() else brandName,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = style.labelFont ?: style.headingFont,
                letterSpacing = if (style.uppercaseBrand) 0.8.sp else 0.sp,
                color = style.textPrimary,
            )
            if (subtitle != null) {
                Text(
                    text = "· $subtitle",
                    fontSize = 12.sp,
                    fontFamily = style.labelFont ?: style.headingFont,
                    color = style.textSecondary,
                )
            }
        }
        if (onClose != null) {
            CircleIconButton(
                icon = Icons.Rounded.Close,
                description = "Fechar ditado",
                background = style.chip,
                border = style.chipBorder,
                tint = style.textSecondary,
                size = 32.dp,
                onClick = onClose,
            )
        } else {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(style.chip)
                    .border(BorderStroke(1.dp, style.chipBorder), RoundedCornerShape(999.dp))
                    .clickable(onClick = onOpenApp)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = "Abrir app",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = style.labelFont,
                    color = style.textSecondary,
                )
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = style.textSecondary, modifier = Modifier.size(13.dp))
            }
        }
    }
}

@Composable
private fun AiSuggestionCard(suggestion: AiSuggestion, style: AiDialogStyle, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(style.chip)
            .border(BorderStroke(1.dp, style.chipBorder), RoundedCornerShape(16.dp))
            .clickable(onClick = suggestion.onClick)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(suggestion.icon, null, tint = style.accent, modifier = Modifier.size(16.dp))
        Text(
            text = suggestion.title,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = style.headingFont,
            color = style.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = suggestion.subtitle,
            fontSize = 10.5.sp,
            fontFamily = style.headingFont,
            color = style.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AiComposer(
    style: AiDialogStyle,
    prompt: String,
    placeholder: String,
    onPromptChange: (String) -> Unit,
    onSend: () -> Unit,
    onDictate: () -> Unit,
    onOpenAppVoice: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(28.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(style.field)
            .border(BorderStroke(1.dp, if (focused) style.accent else style.fieldBorder), shape)
            .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BasicTextField(
            value = prompt,
            onValueChange = onPromptChange,
            singleLine = true,
            interactionSource = interaction,
            textStyle = TextStyle(
                color = style.textPrimary,
                fontSize = 14.sp,
                fontFamily = style.headingFont,
            ),
            cursorBrush = SolidColor(style.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (prompt.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontSize = 14.sp,
                            fontFamily = style.headingFont,
                            color = style.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    inner()
                }
            },
        )
        if (prompt.isBlank()) {
            CircleIconButton(
                icon = Icons.Rounded.Mic,
                description = "Ditar por voz",
                background = Color.Transparent,
                border = Color.Transparent,
                tint = style.textPrimary,
                size = 40.dp,
                onClick = onDictate,
            )
            CircleIconButton(
                icon = Icons.Rounded.GraphicEq,
                description = "Modo de voz do aplicativo",
                background = style.accent,
                border = Color.Transparent,
                tint = style.onAccent,
                size = 40.dp,
                onClick = onOpenAppVoice,
            )
        } else {
            CircleIconButton(
                icon = Icons.Rounded.ArrowUpward,
                description = "Enviar",
                background = style.accent,
                border = Color.Transparent,
                tint = style.onAccent,
                size = 40.dp,
                onClick = onSend,
            )
        }
    }
}

@Composable
private fun AiVoicePanel(
    theme: AiAuraTheme,
    style: AiDialogStyle,
    voice: VoiceCapture,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onEdit: (String) -> Unit,
    onSend: (String) -> Unit,
) {
    val state = voice.state
    val listening = state.phase == VoicePhase.STARTING || state.phase == VoicePhase.LISTENING
    val working = listening || state.phase == VoicePhase.PROCESSING

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        VoiceOrb(
            level = state.level,
            active = state.phase == VoicePhase.LISTENING,
            calm = state.phase == VoicePhase.RESULT || state.phase == VoicePhase.ERROR,
            primary = if (state.phase == VoicePhase.ERROR) style.danger else style.accent,
            highlight = theme.orbHighlight,
            modifier = Modifier.size(132.dp),
        )
        val headline = when (state.phase) {
            VoicePhase.STARTING -> "Preparando o microfone…"
            VoicePhase.LISTENING -> if (state.partial.isBlank()) "Estou ouvindo. Pode falar." else state.partial
            VoicePhase.PROCESSING -> if (state.partial.isBlank()) "Transcrevendo…" else state.partial
            VoicePhase.RESULT -> state.text
            VoicePhase.ERROR -> state.error.orEmpty()
            VoicePhase.IDLE -> ""
        }
        val isTranscript = state.phase == VoicePhase.RESULT ||
            (working && state.partial.isNotBlank())
        Text(
            text = headline,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            textAlign = TextAlign.Center,
            fontSize = if (isTranscript) 17.sp else 14.sp,
            lineHeight = if (isTranscript) 23.sp else 19.sp,
            fontWeight = if (state.phase == VoicePhase.RESULT) FontWeight.Medium else FontWeight.Normal,
            fontFamily = style.headingFont,
            color = when {
                state.phase == VoicePhase.ERROR -> style.danger
                isTranscript -> style.textPrimary
                else -> style.textSecondary
            },
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.size(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (state.phase) {
                VoicePhase.RESULT -> {
                    PillButton("Falar de novo", Icons.Rounded.Replay, style, filled = false, onClick = onRetry)
                    PillButton("Editar", Icons.Rounded.Edit, style, filled = false) { onEdit(state.text) }
                    PillButton("Enviar", Icons.Rounded.ArrowUpward, style, filled = true) { onSend(state.text) }
                }
                VoicePhase.ERROR -> {
                    PillButton("Fechar", Icons.Rounded.Close, style, filled = false, onClick = onCancel)
                    PillButton("Tentar de novo", Icons.Rounded.Mic, style, filled = true, onClick = onRetry)
                }
                else -> {
                    PillButton("Cancelar", Icons.Rounded.Close, style, filled = false, onClick = onCancel)
                    PillButton(
                        label = "Concluir",
                        icon = if (state.phase == VoicePhase.PROCESSING) Icons.Rounded.Check else Icons.Rounded.Stop,
                        style = style,
                        filled = true,
                        enabled = state.phase == VoicePhase.LISTENING || state.phase == VoicePhase.STARTING,
                        onClick = voice::stop,
                    )
                }
            }
        }
    }
}

@Composable
private fun PillButton(
    label: String,
    icon: ImageVector,
    style: AiDialogStyle,
    filled: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(999.dp)
    val alpha = if (enabled) 1f else 0.5f
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (filled) style.accent.copy(alpha = alpha) else style.chip)
            .border(BorderStroke(1.dp, if (filled) Color.Transparent else style.chipBorder), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = if (filled) style.onAccent else style.textPrimary, modifier = Modifier.size(17.dp))
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = style.labelFont ?: style.headingFont,
            color = if (filled) style.onAccent else style.textPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun CircleIconButton(
    icon: ImageVector,
    description: String,
    background: Color,
    border: Color,
    tint: Color,
    size: Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .border(BorderStroke(1.dp, border), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

/**
 * Orbe da tela de voz: o núcleo cresce com o volume da fala e halos concêntricos se expandem em
 * ciclo. Com as animações desligadas nas configurações, fica parado.
 */
@Composable
private fun VoiceOrb(
    level: Float,
    active: Boolean,
    calm: Boolean,
    primary: Color,
    highlight: Color,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val transition = rememberInfiniteTransition(label = "voiceOrb")
    val cycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 2400, easing = LinearEasing), RepeatMode.Restart),
        label = "voiceOrbCycle",
    )
    val smoothLevel by animateFloatAsState(
        targetValue = if (active) level else 0f,
        animationSpec = tween(durationMillis = 110),
        label = "voiceOrbLevel",
    )
    val phase = if (animationsEnabled && !calm) cycle else 0.35f

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val base = size.minDimension / 2f * 0.46f
        val pulse = smoothLevel

        for (i in 0..2) {
            val p = (phase + i / 3f) % 1f
            val radius = base * (1.1f + p * 0.95f + pulse * 0.3f)
            val alpha = (1f - p) * (if (calm) 0.08f else 0.22f + pulse * 0.2f)
            drawCircle(color = primary.copy(alpha = alpha), radius = radius, center = center)
        }

        val coreRadius = base * (1f + pulse * 0.3f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(highlight, primary, primary.copy(alpha = 0.7f)),
                center = center - Offset(coreRadius * 0.25f, coreRadius * 0.3f),
                radius = coreRadius * 1.5f,
            ),
            radius = coreRadius,
            center = center,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.16f),
            radius = coreRadius * 0.42f,
            center = center - Offset(coreRadius * 0.28f, coreRadius * 0.34f),
        )
    }
}

/** Verdadeiro enquanto o teclado está aberto (a janela do diálogo não repassa os insets ao Compose). */
@Composable
private fun rememberImeVisible(): State<Boolean> {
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

@Composable
private fun rememberVoiceCapture(): VoiceCapture {
    val context = LocalContext.current
    val capture = remember { VoiceCapture(context.applicationContext) }
    androidx.compose.runtime.DisposableEffect(capture) {
        onDispose { capture.release() }
    }
    return capture
}
