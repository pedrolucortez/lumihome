package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.serialization.Serializable

/** Cor (ARGB opaco) e opacidade do fundo dos cards e botões do Lumi Home. */
@Serializable
data class CardStyle(val color: Long = 0xFF101918, val opacity: Float = .8f)

internal data class CardColor(val name: String, val argb: Long)

internal val cardColors = listOf(
    CardColor("Vidro escuro", 0xFF101918), CardColor("Preto", 0xFF000000),
    CardColor("Grafite", 0xFF3A3F47), CardColor("Azul noite", 0xFF14264A),
    CardColor("Azul", 0xFF2459A6), CardColor("Petróleo", 0xFF0F4C5C),
    CardColor("Verde", 0xFF255C3F), CardColor("Roxo", 0xFF4A2F73),
    CardColor("Vinho", 0xFF6B1F35), CardColor("Terracota", 0xFF9A4A2F),
    CardColor("Areia", 0xFFE3D5BC), CardColor("Branco", 0xFFFFFFFF),
)

/** Cards do Painel que podem ter aparência própria. A chave é gravada nas preferências. */
internal val panelCardNames = linkedMapOf(
    "ambiente" to "Ambiente", "relogio" to "Relógio", "clima" to "Clima", "musica" to "Música",
    "widget1" to "Widget 1", "widget2" to "Widget 2", "widget3" to "Widget 3", "widget4" to "Widget 4",
)

internal fun HomeConfig.cardStyle(card: String): CardStyle = panelCardOverrides[card] ?: panelCardStyle

/** Sem [card], a mudança vale para todas as telas e os cards personalizados voltam a acompanhar. */
internal fun HomeConfig.withCardStyle(card: String?, style: CardStyle): HomeConfig {
    val safe = style.copy(opacity = style.opacity.coerceIn(0f, 1f))
    return if (card == null) copy(panelCardStyle = safe, panelCardOverrides = emptyMap())
        else copy(panelCardOverrides = panelCardOverrides + (card to safe))
}

private val darkInk = Color(0xFF182321)
/** Tom médio dos papéis de parede, usado para estimar o contraste através de um card translúcido. */
private val averageBackdrop = Color(0xFF3A3F3D)

internal val CardStyle.background: Color get() = Color(color).copy(alpha = opacity.coerceIn(0f, 1f))
internal val CardStyle.light: Boolean get() = background.compositeOver(averageBackdrop).luminance() > .22f
/** Texto e ícones: claros ou escuros conforme o fundo resultante. */
internal val CardStyle.ink: Color get() = if (light) darkInk else Color.White
/** Dispositivo ligado precisa se destacar também quando o card já é claro. */
internal val CardStyle.activeBackground: Color
    get() = if (light) Color(0xFF101918).copy(alpha = .88f) else Color.White.copy(alpha = .86f)
internal val CardStyle.activeInk: Color get() = if (light) Color.White else darkInk
/** Fundo de botões e itens dentro do card. */
internal val CardStyle.insetBackground: Color
    get() = if (light) darkInk.copy(alpha = .12f) else Color.Black.copy(alpha = .24f)

/** Destaque âmbar, escurecido quando o fundo é claro. */
internal val CardStyle.accent: Color get() = if (light) Color(0xFF9A5200) else Color(0xFFFFAB19)

internal val LocalCardStyle = compositionLocalOf { CardStyle() }
/** Verdadeiro dentro de um card, onde botões e itens usam só um tom sobre o fundo dele. */
private val LocalInsideCard = compositionLocalOf { false }

// Cores das telas do Lumi Home. Todas acompanham a aparência escolhida em "Cor dos cards".
internal val LumiBg = Color.Black
internal val LumiSurface: Color @Composable get() = LocalCardStyle.current.background
internal val LumiCard: Color
    @Composable get() {
        val style = LocalCardStyle.current
        return if (LocalInsideCard.current) style.ink.copy(alpha = .1f) else style.background
    }
internal val LumiText: Color @Composable get() = LocalCardStyle.current.ink
internal val LumiMuted: Color @Composable get() = LumiText.copy(alpha = .78f)
internal val LumiBorder: Color @Composable get() = LumiText.copy(alpha = .22f)
internal val LumiPrimary: Color
    @Composable get() = if (LocalCardStyle.current.light) Color(0xFF1F4E96) else Color(0xFFADC6FF)
/** Texto sobre [LumiPrimary]. */
internal val LumiInk: Color
    @Composable get() = if (LocalCardStyle.current.light) Color.White else Color(0xFF002E6A)
internal val LumiError: Color
    @Composable get() = if (LocalCardStyle.current.light) Color(0xFF9C2A12) else Color(0xFFFFB49E)
internal val LumiGood: Color
    @Composable get() = if (LocalCardStyle.current.light) Color(0xFF14592F) else Color(0xFF8FE3B0)

/** Aplica a aparência geral a uma tela do Lumi Home. O painel de trabalho não usa. */
@Composable
internal fun LumiStyledScreen(vm: LumiHomeViewModel, content: @Composable () -> Unit) {
    val config by vm.config.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalCardStyle provides config.panelCardStyle, content = content)
}

@Composable
internal fun InsideCard(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalInsideCard provides true, content = content)

/** Diálogos e menus têm fundo escuro próprio e não seguem a cor dos cards. */
@Composable
internal fun DialogStyle(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalCardStyle provides CardStyle(), LocalInsideCard provides true, content = content)

@Composable
internal fun LumiAlertDialog(
    onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null, title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) = DialogStyle {
    AlertDialog(onDismissRequest = onDismissRequest, confirmButton = confirmButton,
        dismissButton = dismissButton, title = title, text = text)
}

/** Campo de texto legível sobre um card de qualquer cor. */
@Composable
internal fun lumiFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = LumiText, unfocusedTextColor = LumiText, cursorColor = LumiPrimary,
    focusedBorderColor = LumiPrimary, unfocusedBorderColor = LumiText.copy(alpha = .5f),
    focusedLabelColor = LumiPrimary, unfocusedLabelColor = LumiMuted,
    focusedPlaceholderColor = LumiMuted, unfocusedPlaceholderColor = LumiMuted,
)

/** Aviso no rodapé. Fica quase opaco para ser lido por cima do conteúdo da tela. */
@Composable
internal fun LumiToast(message: String, modifier: Modifier, onClick: () -> Unit) {
    val style = LocalCardStyle.current.let { it.copy(opacity = it.opacity.coerceAtLeast(.94f)) }
    Box(modifier.padding(12.dp).clip(RoundedCornerShape(14.dp)).background(style.background)
        .clickable(onClick = onClick).padding(12.dp)) { LumiLabel(message, color = style.ink) }
}

@Composable
internal fun StyledCard(config: HomeConfig, card: String, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalCardStyle provides config.cardStyle(card), content = content)
