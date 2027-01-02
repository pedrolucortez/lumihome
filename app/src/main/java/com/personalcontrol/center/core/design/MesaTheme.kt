package com.personalcontrol.center.core.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.paint
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.personalcontrol.center.R
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.round
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalcontrol.center.core.datastore.AppThemeStyle
import com.personalcontrol.center.core.datastore.MesaAccent

val LocalMesaAccent = staticCompositionLocalOf { MesaAccent.GREEN }

object MesaColors {
    val Background = Color.Black
    val Screen = Color.Black
    val Panel = Color(0xFF1A2024)
    val Tile = Color(0xFF1D2327)
    val Border = Color(0xFF27312F)
    val Track = Color(0xFF343B41)
    val Text = Color(0xFFDEE3EB)
    val Muted = Color(0xFFBCCBB9)
    val Green: Color
        @Composable get() = Color(LocalMesaAccent.current.rgb)
    val Success = Color(0xFF4BE277)
    val OnGreen = Color(0xFF003915)
    val Amber = Color(0xFFFFB95F)
    val Blue = Color(0xFF7CD0FF)
    val Danger = Color(0xFFFFB3AD)
}

enum class MesaDestination { HOME, SPOTLIGHT, PLAYER, AGENDA, REDMINE, DECK, SETTINGS, AUXILIARY }
val LocalOpenLumiHome = staticCompositionLocalOf<() -> Unit> { {} }
val LocalMesaNavigate = staticCompositionLocalOf<(MesaDestination) -> Unit> { {} }

@Composable
fun MesaFrame(
    selected: MesaDestination,
    modifier: Modifier = Modifier,
    onSpotlight: (() -> Unit)? = null,
    onEndOfDay: (() -> Unit)? = null,
    highlightEndOfDay: Boolean = false,
    onDestinationSelected: ((MesaDestination) -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val navigate = LocalMesaNavigate.current
    val openLumiHome = LocalOpenLumiHome.current
    val wallpaper = LocalMesaWallpaper.current
    var frameSize by remember { mutableStateOf(IntSize.Zero) }
    val showsWallpaper = selected == MesaDestination.HOME || selected == MesaDestination.DECK
    val glassImage = if (showsWallpaper) ImageBitmap.imageResource(wallpaper.glassResource) else null
    val density = LocalDensity.current
    val railInset = with(density) { IntOffset(10.dp.roundToPx(), 7.dp.roundToPx()) }
    val homeBackground = if (showsWallpaper) {
        Modifier.paint(painterResource(wallpaper.imageResource), sizeToIntrinsics = false, contentScale = ContentScale.Crop)
    } else Modifier
    var frameOrigin by remember { mutableStateOf(Offset.Zero) }
    val glass = remember(glassImage, frameSize, frameOrigin) {
        glassImage?.takeIf { frameSize.width > 0 && frameSize.height > 0 }?.let { MesaGlass(it, frameSize, frameOrigin) }
    }
    CompositionLocalProvider(LocalMesaGlass provides glass) {
    Row(modifier.fillMaxSize().onSizeChanged { frameSize = it }.onGloballyPositioned { frameOrigin = it.positionInRoot() }.background(MesaColors.Background).then(homeBackground).padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.width(56.dp).fillMaxHeight().clip(RoundedCornerShape(15.dp))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(15.dp))) {
            if (glass != null) Canvas(Modifier.matchParentSize()) { drawGlass(glass, railInset) }
            Column(Modifier.fillMaxSize().background(MesaColors.Panel.copy(alpha = if (glassImage != null) 0.60f else 0.9f))
                .padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val links = listOf(
                Triple(MesaDestination.HOME, Icons.Rounded.Home, "Painel"),
                Triple(MesaDestination.SPOTLIGHT, Icons.Rounded.Search, "Spotlight"),
                Triple(MesaDestination.AGENDA, Icons.Rounded.CalendarMonth, "Agenda e lembretes"),
                Triple(MesaDestination.REDMINE, Icons.Rounded.ShowChart, "Redmine"),
                Triple(MesaDestination.DECK, Icons.Rounded.Apps, "Stream Deck"),
            )
            links.forEach { (destination, icon, label) ->
                MesaRailItem(destination == selected, icon, label,
                    onLongClick = if (destination == MesaDestination.HOME) openLumiHome else null) {
                    onDestinationSelected?.invoke(destination)
                    if (destination == MesaDestination.SPOTLIGHT && onSpotlight != null) onSpotlight()
                    else navigate(destination)
                }
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.weight(1f))
            if (onEndOfDay != null) {
                MesaRailItem(false, Icons.Rounded.Checklist, "Fechar meu dia", onClick = onEndOfDay)
                Spacer(Modifier.height(8.dp))
            }
            MesaRailItem(selected == MesaDestination.SETTINGS, Icons.Rounded.Settings, "Configurações") {
                navigate(MesaDestination.SETTINGS)
            }
        }
        }
        Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(16.dp))
            .background(if (showsWallpaper) Color.Transparent else MesaColors.Screen)
            .padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp), content = content)
    }
    }
}

/** Papel de parede já desfocado e onde ele está na tela, para desenhar vidro em qualquer posição. */
class MesaGlass(val image: ImageBitmap, val frame: IntSize, val origin: Offset)

/** Null nas telas sem papel de parede e nos outros temas. */
val LocalMesaGlass = staticCompositionLocalOf<MesaGlass?> { null }

/** [inset] é a distância entre o canto do quadro e o canto de quem desenha. */
private fun DrawScope.drawGlass(glass: MesaGlass, inset: IntOffset) {
    val scale = maxOf(glass.frame.width.toFloat() / glass.image.width, glass.frame.height.toFloat() / glass.image.height)
    val width = (glass.image.width * scale).toInt()
    val height = (glass.image.height * scale).toInt()
    drawImage(glass.image,
        dstOffset = IntOffset((glass.frame.width - width) / 2 - inset.x, (glass.frame.height - height) / 2 - inset.y),
        dstSize = IntSize(width, height))
}

/** Fundo de vidro: o papel de parede desfocado exatamente atrás deste elemento. */
@Composable
fun MesaGlassBackdrop(modifier: Modifier = Modifier) {
    val glass = LocalMesaGlass.current ?: return
    var position by remember { mutableStateOf<Offset?>(null) }
    Canvas(modifier.onGloballyPositioned { position = it.positionInRoot() }) {
        position?.let { drawGlass(glass, (it - glass.origin).round()) }
    }
}

@Composable
private fun MesaRailItem(selected: Boolean, icon: ImageVector, label: String, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp))
        .background(if (selected) MesaColors.Green else Color.Transparent)
        .then(if (onLongClick != null) Modifier.combinedClickable(
            onClickLabel = label, onLongClickLabel = "Abrir Lumi Home", onClick = onClick, onLongClick = onLongClick,
        ) else Modifier.clickable(onClick = onClick)),
        contentAlignment = Alignment.Center) {
        Icon(icon, label, Modifier.size(22.dp), tint = if (selected) MesaColors.OnGreen else MesaColors.Muted)
    }
}

@Composable
fun MesaOptionalFrame(selected: MesaDestination, content: @Composable ColumnScope.() -> Unit) {
    if (LocalAppThemeStyle.current == AppThemeStyle.MESA) MesaFrame(selected, content = content)
    else Column(Modifier.fillMaxSize(), content = content)
}

@Composable
fun MesaAuxiliaryFrame(content: @Composable () -> Unit) {
    if (LocalAppThemeStyle.current == AppThemeStyle.MESA) MesaFrame(MesaDestination.AUXILIARY) { content() }
    else content()
}

@Composable
fun MesaOrIndustrialFrame(selected: MesaDestination, contentPadding: androidx.compose.ui.unit.Dp = 8.dp,
                          content: @Composable ColumnScope.() -> Unit) {
    if (LocalAppThemeStyle.current == AppThemeStyle.MESA) MesaFrame(selected, content = content)
    else IndustrialScreenFrame(contentPadding = contentPadding, content = content)
}

@Composable
fun MesaText(text: String, size: Int = 14, color: Color = MesaColors.Text, bold: Boolean = false,
             modifier: Modifier = Modifier, lines: Int = 1) {
    Text(text, modifier, color = color, fontSize = size.sp, fontFamily = UrbanistFamily,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        maxLines = lines, overflow = TextOverflow.Ellipsis)
}

@Composable
fun MesaCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(RoundedCornerShape(15.dp)).background(MesaColors.Panel)
        .border(1.dp, MesaColors.Border, RoundedCornerShape(15.dp)).padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp), content = content)
}

@Composable
fun MesaPill(label: String, selected: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(30.dp))
        .background(if (selected) MesaColors.Green else MesaColors.Tile).clickable(onClick = onClick)
        .padding(horizontal = 10.dp, vertical = 5.dp)) {
        MesaText(label, 12, if (selected) MesaColors.OnGreen else MesaColors.Muted, selected)
    }
}
