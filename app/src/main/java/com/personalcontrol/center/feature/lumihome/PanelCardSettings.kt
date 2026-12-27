package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt

/** Cor e opacidade dos cards em todas as telas. A prévia repete a disposição do Painel e serve para escolher o card. */
@Composable
internal fun PanelCardSettings(vm: LumiHomeViewModel) {
    val config by vm.config.collectAsStateWithLifecycle()
    var card by rememberSaveable { mutableStateOf<String?>(null) }
    val saved = card?.let(config::cardStyle) ?: config.panelCardStyle
    // Durante o arraste a mudança aparece só na prévia. Ela é gravada ao soltar.
    var opacity by remember(card, saved) { mutableFloatStateOf(saved.opacity) }
    val shown = if (opacity == saved.opacity) config else config.withCardStyle(card, saved.copy(opacity = opacity))
    fun save(style: CardStyle) = vm.updateConfig { it.withCardStyle(card, style) }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 480.dp) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) { PreviewPanel(vm, shown, card) { card = it } }
            Box(Modifier.weight(1f)) { StylePanel(vm, config, card, saved, opacity, { opacity = it }, ::save) }
        } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PreviewPanel(vm, shown, card) { card = it }
            StylePanel(vm, config, card, saved, opacity, { opacity = it }, ::save)
        }
    }
}

@Composable
private fun PreviewPanel(vm: LumiHomeViewModel, config: HomeConfig, selected: String?, onSelect: (String?) -> Unit) {
    val weather by vm.weather.collectAsStateWithLifecycle()
    LumiPanel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LumiLabel("Prévia", 15, bold = true, modifier = Modifier.weight(1f))
            LumiChip("Todos os cards", selected == null) { onSelect(null) }
        }
        val gap = Arrangement.spacedBy(5.dp)
        Box(Modifier.fillMaxWidth().height(186.dp).clip(RoundedCornerShape(14.dp))) {
            LumiWallpaper(vm)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .17f)))
            @Composable
            fun Sample(key: String, icon: ImageVector, modifier: Modifier) =
                StyledCard(config, key) {
                    PreviewCard(key, icon, selected == key, key in config.panelCardOverrides, modifier,
                        backdrop = if (key == "clima" && key !in config.panelCardOverrides) ({ WeatherWidgetBackdrop(weather) }) else null) {
                        onSelect(if (selected == key) null else key)
                    }
                }
            Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = gap) {
                Row(Modifier.fillMaxWidth().weight(2.05f), horizontalArrangement = gap) {
                    Sample("ambiente", Icons.Rounded.Home, Modifier.weight(1f).fillMaxHeight())
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = gap) {
                        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = gap) {
                            Sample("relogio", Icons.Rounded.Schedule, Modifier.weight(1f).fillMaxHeight())
                            Sample("clima", Icons.Rounded.WbSunny, Modifier.weight(1f).fillMaxHeight())
                        }
                        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = gap) {
                            // A imagem da câmera cobre o card inteiro, por isso ele não é editável.
                            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(9.dp))
                                .background(Color.Black.copy(alpha = .6f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Videocam, "Câmera", Modifier.size(16.dp), tint = Color.White.copy(alpha = .6f))
                            }
                            Sample("musica", Icons.Rounded.MusicNote, Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = gap) {
                    repeat(4) { Sample("widget${it + 1}", Icons.Rounded.Lightbulb, Modifier.weight(1f).fillMaxHeight()) }
                }
            }
        }
        LumiLabel("Toque em um card para mudar só ele. O ponto marca os personalizados.", 12, LumiMuted)
    }
}

@Composable
private fun PreviewCard(key: String, icon: ImageVector, selected: Boolean, custom: Boolean,
                        modifier: Modifier, backdrop: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val style = LocalCardStyle.current
    val ink = if (backdrop != null) Color.White else style.ink
    val shape = RoundedCornerShape(9.dp)
    Box(modifier.clip(shape).background(style.background)
        .border(if (selected) 2.dp else 1.dp, if (selected) LumiPrimary else Color.White.copy(alpha = .22f), shape)
        .selectable(selected, role = Role.RadioButton, onClick = onClick), contentAlignment = Alignment.Center) {
        backdrop?.invoke()
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(15.dp), tint = ink)
            LumiLabel(panelCardNames.getValue(key), 9, ink, true)
        }
        if (custom) Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(6.dp).clip(CircleShape).background(LumiPrimary))
    }
}

@Composable
private fun StylePanel(vm: LumiHomeViewModel, config: HomeConfig, card: String?, style: CardStyle, opacity: Float,
                       onOpacity: (Float) -> Unit, save: (CardStyle) -> Unit) {
    LumiPanel {
        LumiLabel(card?.let(panelCardNames::getValue) ?: "Todos os cards", 15, bold = true)
        LumiLabel("Cor · " + (cardColors.firstOrNull { it.argb == style.color }?.name ?: "Personalizada"), 12, LumiMuted)
        cardColors.chunked(6).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { option ->
                    val active = option.argb == style.color
                    val color = Color(option.argb)
                    Box(Modifier.size(40.dp).clip(CircleShape)
                        .selectable(active, role = Role.RadioButton) { save(style.copy(color = option.argb)) }
                        .semantics { contentDescription = option.name }
                        .border(2.dp, if (active) LumiPrimary else Color.Transparent, CircleShape)
                        .padding(5.dp).clip(CircleShape).background(color)
                        .border(1.dp, Color.White.copy(alpha = .3f), CircleShape), contentAlignment = Alignment.Center) {
                        if (active) Icon(Icons.Rounded.Check, null, Modifier.size(16.dp),
                            tint = if (color.luminance() > .4f) Color.Black else Color.White)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            LumiLabel("Opacidade", 12, LumiMuted, modifier = Modifier.weight(1f))
            LumiLabel("${(opacity * 100).roundToInt()}%", 13, bold = true)
        }
        Slider(opacity, onOpacity, Modifier.fillMaxWidth().height(32.dp).semantics { contentDescription = "Opacidade" },
            onValueChangeFinished = { save(style.copy(opacity = (opacity * 100).roundToInt() / 100f)) },
            colors = SliderDefaults.colors(thumbColor = LumiPrimary, activeTrackColor = LumiPrimary, inactiveTrackColor = LumiBorder))
        when {
            card == null -> {
                if (config.panelCardOverrides.isNotEmpty())
                    LumiLabel("Mudar aqui substitui a aparência dos cards personalizados.", 12, LumiMuted)
                LumiLabel("Vale também para o Início, as outras telas e os botões do topo.", 12, LumiMuted)
                LumiLabel("O card de clima mantém a imagem do tempo até receber uma cor própria.", 12, LumiMuted)
                if (config.panelCardStyle != CardStyle() || config.panelCardOverrides.isNotEmpty())
                    LumiChip("Restaurar padrão", icon = Icons.Rounded.Refresh) { save(CardStyle()) }
            }
            card in config.panelCardOverrides -> LumiChip(
                if (card == "clima") "Voltar à imagem do tempo" else "Usar a aparência geral", icon = Icons.Rounded.Refresh) {
                vm.updateConfig { it.copy(panelCardOverrides = it.panelCardOverrides - card) }
            }
        }
    }
}
