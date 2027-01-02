package com.personalcontrol.center.feature.deck

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.core.datastore.AppThemeStyle
import com.personalcontrol.center.core.design.LocalAppThemeStyle
import com.personalcontrol.center.core.design.MesaColors
import com.personalcontrol.center.core.design.MesaDestination
import com.personalcontrol.center.core.design.MesaGlassBackdrop
import com.personalcontrol.center.core.design.MesaOrIndustrialFrame
import com.personalcontrol.center.core.design.MesaText
import com.personalcontrol.center.integrations.deck.DeckActionType
import com.personalcontrol.center.integrations.deck.DeckConnection
import com.personalcontrol.center.integrations.deck.DeckMacState
import com.personalcontrol.center.integrations.deck.DeckStatus

/** Ícones que o editor oferece; a chave é o que fica salvo. */
internal val DeckIcons: Map<String, ImageVector> = linkedMapOf(
    "web" to Icons.Rounded.Public,
    "terminal" to Icons.Rounded.Terminal,
    "code" to Icons.Rounded.Code,
    "app" to Icons.Rounded.Apps,
    "folder" to Icons.Rounded.Folder,
    "mail" to Icons.Rounded.Mail,
    "chat" to Icons.AutoMirrored.Rounded.Chat,
    "calendar" to Icons.Rounded.CalendarMonth,
    "notes" to Icons.Rounded.EditNote,
    "video" to Icons.Rounded.Videocam,
    "music" to Icons.Rounded.MusicNote,
    "image" to Icons.Rounded.Image,
    "play" to Icons.Rounded.PlayArrow,
    "next" to Icons.Rounded.SkipNext,
    "previous" to Icons.Rounded.SkipPrevious,
    "mute" to Icons.AutoMirrored.Rounded.VolumeOff,
    "volume_down" to Icons.AutoMirrored.Rounded.VolumeDown,
    "volume_up" to Icons.AutoMirrored.Rounded.VolumeUp,
    "lock" to Icons.Rounded.Lock,
    "switch" to Icons.Rounded.SwapHoriz,
    "bolt" to Icons.Rounded.Bolt,
    "focus" to Icons.Rounded.DoNotDisturbOn,
    "light" to Icons.Rounded.Lightbulb,
    "star" to Icons.Rounded.Star,
)

private val TileShape = RoundedCornerShape(22.dp)

@Composable
fun StreamDeckScreen(onBack: () -> Unit, viewModel: StreamDeckViewModel = hiltViewModel()) {
    val layout by viewModel.layout.collectAsStateWithLifecycle()
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val pairing by viewModel.pairing.collectAsStateWithLifecycle()
    var requestedPage by rememberSaveable { mutableIntStateOf(0) }
    val page = requestedPage.coerceIn(0, layout.visiblePages - 1)
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var confirming by remember { mutableStateOf<DeckButton?>(null) }
    var showConnection by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current

    MesaOrIndustrialFrame(MesaDestination.DECK, contentPadding = 12.dp) {
        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (LocalAppThemeStyle.current != AppThemeStyle.MESA) {
                RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, "Voltar", onClick = onBack)
            }
            MesaText("Stream Deck", 19, bold = true)
            ConnectionPill(connection) {
                when (connection.status) {
                    DeckStatus.LOADING -> Unit
                    DeckStatus.UNPAIRED -> viewModel.openPairing()
                    else -> showConnection = true
                }
            }
            MesaText(message.orEmpty(), 13, MesaColors.Amber, modifier = Modifier.weight(1f))
            if (layout.visiblePages > 1) PageNavigation(page, layout.visiblePages, layout.pages.size) { requestedPage = it }
        }
        DeckGrid(
            layout = layout, page = page, connection = connection,
            onPress = { button ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                when {
                    connection.status == DeckStatus.UNPAIRED -> viewModel.openPairing()
                    button.confirm -> confirming = button
                    else -> viewModel.press(button)
                }
            },
            onEdit = { editing = it },
            onMove = { from, to -> viewModel.move(page, from, to) },
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
    }

    editing?.let { slot ->
        DeckEditorDialog(
            initial = layout.button(page, slot),
            connected = connection.status == DeckStatus.CONNECTED,
            loadOptions = viewModel::options,
            onSave = { viewModel.save(page, slot, it); editing = null },
            onRemove = { viewModel.save(page, slot, null); editing = null },
            onDismiss = { editing = null },
        )
    }
    confirming?.let { button ->
        DeckConfirmDialog(
            title = "Executar “${button.label}”?", confirmLabel = "Executar",
            onConfirm = { confirming = null; viewModel.press(button) }, onDismiss = { confirming = null },
        )
    }
    pairing?.let { progress ->
        DeckPairingDialog(progress, viewModel.macsNearby, onPair = viewModel::pair, onDismiss = viewModel::closePairing)
    }
    if (showConnection) DeckConnectionDialog(
        connection = connection,
        onRetry = { viewModel.retry(); showConnection = false },
        onPairAgain = { showConnection = false; viewModel.openPairing() },
        onUnpair = { viewModel.unpair(); showConnection = false },
        onDismiss = { showConnection = false },
    )
}

internal fun DeckConnection.label(): String = when (status) {
    DeckStatus.LOADING -> "Carregando…"
    DeckStatus.UNPAIRED -> "Parear Mac"
    DeckStatus.CONNECTING -> "Conectando…"
    DeckStatus.CONNECTED -> macName ?: "Conectado"
    DeckStatus.OFFLINE -> "Mac indisponível"
    DeckStatus.REJECTED -> "Pareie novamente"
}

@Composable
private fun ConnectionPill(connection: DeckConnection, onClick: () -> Unit) {
    val color = when (connection.status) {
        DeckStatus.CONNECTED -> MesaColors.Success
        DeckStatus.OFFLINE, DeckStatus.REJECTED -> MesaColors.Danger
        DeckStatus.UNPAIRED -> MesaColors.Blue
        else -> MesaColors.Amber
    }
    Row(Modifier.height(36.dp).clip(CircleShape).background(Color.Black.copy(alpha = .32f))
        .border(1.dp, Color.White.copy(alpha = .16f), CircleShape)
        .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        MesaText(connection.label(), 13, modifier = Modifier.widthIn(max = 190.dp))
    }
}

@Composable
private fun PageNavigation(page: Int, count: Int, filled: Int, onSelect: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        RoundButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Página anterior", enabled = page > 0) { onSelect(page - 1) }
        repeat(count) { index ->
            // A última, ainda vazia, é onde se cria uma página nova.
            val description = if (index >= filled) "Nova página" else "Página ${index + 1}"
            Box(Modifier.size(width = 24.dp, height = 40.dp).clickable(
                interactionSource = null, indication = null, role = Role.Tab) { onSelect(index) }
                .semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
                val tint = if (index == page) MesaColors.Text else MesaColors.Text.copy(alpha = .4f)
                if (index >= filled) Icon(Icons.Rounded.Add, null, Modifier.size(15.dp), tint = tint)
                else Box(Modifier.size(if (index == page) 9.dp else 7.dp).background(tint, CircleShape))
            }
        }
        RoundButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Próxima página", enabled = page < count - 1) { onSelect(page + 1) }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(icon, label, Modifier.size(24.dp), tint = MesaColors.Text.copy(alpha = if (enabled) 1f else .25f))
    }
}

@Composable
private fun DeckGrid(
    layout: DeckLayout, page: Int, connection: DeckConnection,
    onPress: (DeckButton) -> Unit, onEdit: (Int) -> Unit, onMove: (Int, Int) -> Unit, modifier: Modifier,
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    var dragging by remember(page) { mutableStateOf<Int?>(null) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val target by remember(page) {
        derivedStateOf {
            dragging?.let {
                DeckLayout.dropSlot(it, offset.x, offset.y,
                    size.width.toFloat() / DeckLayout.COLUMNS, size.height.toFloat() / DeckLayout.ROWS)
            }
        }
    }
    val gap = 12.dp
    Column(modifier.onSizeChanged { size = it }, verticalArrangement = Arrangement.spacedBy(gap)) {
        repeat(DeckLayout.ROWS) { row ->
            // O zIndex vale entre irmãos: a linha de onde sai o botão também precisa subir.
            Row(Modifier.fillMaxWidth().weight(1f).zIndex(if (dragging?.div(DeckLayout.COLUMNS) == row) 1f else 0f),
                horizontalArrangement = Arrangement.spacedBy(gap)) {
                repeat(DeckLayout.COLUMNS) { column ->
                    val slot = row * DeckLayout.COLUMNS + column
                    val lifted = dragging == slot
                    DeckTile(
                        button = layout.button(page, slot),
                        slot = slot,
                        connection = connection,
                        highlighted = target == slot && !lifted,
                        onPress = onPress,
                        onEdit = { onEdit(slot) },
                        onDragStart = { dragging = slot; offset = Offset.Zero },
                        onDrag = { offset += it },
                        onDragEnd = { moved ->
                            val to = target
                            dragging = null
                            offset = Offset.Zero
                            if (!moved) onEdit(slot) else if (to != null && to != slot) onMove(slot, to)
                        },
                        onMoveTo = { to -> onMove(slot, to) },
                        modifier = Modifier.weight(1f).fillMaxHeight().zIndex(if (lifted) 1f else 0f).graphicsLayer {
                            if (lifted) {
                                translationX = offset.x
                                translationY = offset.y
                                scaleX = 1.05f
                                scaleY = 1.05f
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DeckTile(
    button: DeckButton?, slot: Int, connection: DeckConnection, highlighted: Boolean,
    onPress: (DeckButton) -> Unit, onEdit: () -> Unit,
    onDragStart: () -> Unit, onDrag: (Offset) -> Unit, onDragEnd: (moved: Boolean) -> Unit,
    onMoveTo: (Int) -> Unit, modifier: Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val online = connection.status == DeckStatus.CONNECTED
    val mac = if (online) connection.mac else DeckMacState()
    val active = button?.isActive(mac) == true
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val accent = MesaColors.Green
    val fill by animateColorAsState(when {
        button == null -> Color.White.copy(alpha = if (highlighted) .16f else .03f)
        active -> accent.copy(alpha = .42f)
        pressed || highlighted -> Color.White.copy(alpha = .24f)
        else -> Color.White.copy(alpha = .09f)
    }, label = "deckTile")
    val start by rememberUpdatedState(onDragStart)
    val drag by rememberUpdatedState(onDrag)
    val end by rememberUpdatedState(onDragEnd)

    Box(
        modifier.clip(TileShape)
            .then(if (button == null) Modifier.border(1.dp, Color.White.copy(alpha = .12f), TileShape)
                // Borda mais clara no alto: a luz batendo na aresta do vidro.
                else Modifier.border(1.dp, Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = .48f), Color.White.copy(alpha = .10f))), TileShape))
            .clickable(interaction, ripple(color = Color.White), role = Role.Button,
                onClickLabel = if (button == null) "Criar botão" else null) { if (button == null) onEdit() else onPress(button) }
            .then(if (button == null) Modifier else Modifier
                .semantics {
                    if (button.isRunning(mac)) stateDescription = if (active) "Em uso" else "Aberto"
                    // Segurar e arrastar não funciona com leitor de tela.
                    customActions = buildList {
                        add(CustomAccessibilityAction("Editar") { onEdit(); true })
                        if (slot > 0) add(CustomAccessibilityAction("Mover para trás") { onMoveTo(slot - 1); true })
                        if (slot < DeckLayout.SLOTS - 1) add(CustomAccessibilityAction("Mover para frente") { onMoveTo(slot + 1); true })
                    }
                }
                // Segurar e soltar edita; segurar e arrastar reorganiza.
                .pointerInput(slot) {
                    var total = Offset.Zero
                    var moved = false
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            total = Offset.Zero
                            moved = false
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            start()
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            total += amount
                            if (total.getDistance() > viewConfiguration.touchSlop) moved = true
                            if (moved) drag(amount)
                        },
                        onDragEnd = { end(moved) },
                        onDragCancel = { end(true) },
                    )
                }),
        contentAlignment = Alignment.Center,
    ) {
        if (button != null) MesaGlassBackdrop(Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(fill))
        if (button == null) {
            Icon(Icons.Rounded.Add, "Posição vazia", Modifier.size(24.dp), tint = Color.White.copy(alpha = .35f))
            return@Box
        }
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            0f to Color.White.copy(alpha = .14f), .45f to Color.Transparent, 1f to Color.Black.copy(alpha = .20f))))
        val content = Color.White.copy(alpha = if (online || connection.status == DeckStatus.UNPAIRED) 1f else .55f)
        CompositionLocalProvider(LocalContentColor provides content) {
            Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(DeckIcons[button.icon] ?: Icons.Rounded.Apps, null, Modifier.size(38.dp))
                MesaText(button.label, 15, content, bold = true)
                val volume = mac.volume
                if (volume != null && (button.action == DeckActionType.VOLUME_UP || button.action == DeckActionType.VOLUME_DOWN)) {
                    MesaText("$volume%", 12, content.copy(alpha = .75f))
                }
            }
        }
        if (button.isRunning(mac)) Box(Modifier.align(Alignment.TopEnd).padding(13.dp).size(7.dp)
            .background(if (active) Color.White else MesaColors.Success, CircleShape))
    }
}
