package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.personalcontrol.center.core.design.UrbanistFamily
import kotlinx.serialization.Serializable

/** Cor (ARGB opaco) e opacidade do fundo dos cards e botões do Lumi Home. */
@Serializable
data class CardStyle(val color: Long = 0xFF101918, val opacity: Float = .8f)

internal data class CardColor(val name: String, val argb: Long)

internal val cardColors = listOf(
    // Neutros
    CardColor("Vidro escuro", 0xFF101918), CardColor("Preto", 0xFF000000),
    CardColor("Grafite", 0xFF3A3F47), CardColor("Cinza", 0xFF8C949E),
    CardColor("Areia", 0xFFE3D5BC), CardColor("Branco", 0xFFFFFFFF),
    // Quentes e vibrantes
    CardColor("Amarelo", 0xFFEAB308), CardColor("Âmbar", 0xFFD97706),
    CardColor("Laranja", 0xFFEA580C), CardColor("Terracota", 0xFF9A4A2F),
    CardColor("Coral", 0xFFE15B64), CardColor("Vermelho", 0xFFB91C1C),
    // Profundos e roxos
    CardColor("Vinho", 0xFF6B1F35), CardColor("Rosa", 0xFFBE185D),
    CardColor("Roxo", 0xFF4A2F73), CardColor("Violeta", 0xFF7C3AED),
    CardColor("Índigo", 0xFF312E81), CardColor("Café", 0xFF4E342E),
    // Frios e verdes
    CardColor("Azul noite", 0xFF14264A), CardColor("Azul", 0xFF2459A6),
    CardColor("Ciano", 0xFF0891B2), CardColor("Petróleo", 0xFF0F4C5C),
    CardColor("Esmeralda", 0xFF059669), CardColor("Verde", 0xFF255C3F),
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
    val cardStyle by remember(vm) {
        vm.config.map { it.panelCardStyle }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = vm.config.value.panelCardStyle)
    CompositionLocalProvider(LocalCardStyle provides cardStyle, content = content)
}

@Composable
internal fun InsideCard(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalInsideCard provides true, content = content)

internal val LumiGlassDialogFill = Color(0xFF101918).copy(alpha = 0.84f)
internal val LumiGlassDialogHighlight = Color.White.copy(alpha = 0.09f)
internal val LumiGlassDialogBorder = Color.White.copy(alpha = 0.24f)
internal val LumiGlassDialogShape = RoundedCornerShape(24.dp)

/** Superfície translúcida padrão Liquid Glass para diálogos e modais do Lumi Home. */
internal fun Modifier.lumiGlassModalSurface(
    shape: Shape = LumiGlassDialogShape,
    borderColor: Color = LumiGlassDialogBorder,
): Modifier = clip(shape)
    .background(LumiGlassDialogFill)
    .background(Brush.verticalGradient(listOf(LumiGlassDialogHighlight, Color.Transparent), endY = 240f))
    .border(1.dp, borderColor, shape)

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
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .padding(20.dp)
                .widthIn(min = 320.dp, max = 560.dp)
                .fillMaxWidth(0.92f)
                .heightIn(max = 640.dp)
                .lumiGlassModalSurface()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            title?.let {
                CompositionLocalProvider(LocalContentColor provides Color(0xFFF4F6F7)) {
                    ProvideTextStyle(
                        TextStyle(
                            fontFamily = UrbanistFamily,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF4F6F7),
                        ),
                        content = it,
                    )
                }
            }
            text?.let {
                Box(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                    CompositionLocalProvider(LocalContentColor provides Color(0xFFE6ECEB)) {
                        ProvideTextStyle(
                            TextStyle(
                                fontFamily = UrbanistFamily,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = Color(0xFFE6ECEB),
                            ),
                            content = it,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                dismissButton?.invoke()
                confirmButton()
            }
        }
    }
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

@Composable
internal fun TileStyleProvider(
    config: HomeConfig,
    tile: PanelGridTile,
    fallbackStyleKey: String,
    content: @Composable () -> Unit,
) {
    val resolved = tile.cardStyle ?: config.cardStyle(fallbackStyleKey)
    CompositionLocalProvider(LocalCardStyle provides resolved, content = content)
}
