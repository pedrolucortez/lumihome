package com.personalcontrol.center.feature.lumihome

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlinx.serialization.Serializable

/** Cor (ARGB opaco) e opacidade do fundo de um card do Painel. */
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

/** Sem [card], a mudança vale para o Painel inteiro e os cards personalizados voltam a acompanhar. */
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

internal val LocalCardStyle = compositionLocalOf { CardStyle() }

@Composable
internal fun StyledCard(config: HomeConfig, card: String, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalCardStyle provides config.cardStyle(card), content = content)
