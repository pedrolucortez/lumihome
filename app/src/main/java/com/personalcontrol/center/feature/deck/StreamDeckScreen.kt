package com.personalcontrol.center.feature.deck

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.core.design.MesaColors
import com.personalcontrol.center.core.design.MesaGlassBackdrop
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
    "home" to Icons.Rounded.Home,
    "work" to Icons.Rounded.Work,
    "computer" to Icons.Rounded.Computer,
    "phone" to Icons.Rounded.Smartphone,
    "devices" to Icons.Rounded.Devices,
    "wifi" to Icons.Rounded.Wifi,
    "cloud" to Icons.Rounded.Cloud,
    "storage" to Icons.Rounded.Storage,
    "document" to Icons.Rounded.Description,
    "search" to Icons.Rounded.Search,
    "settings" to Icons.Rounded.Settings,
    "notification" to Icons.Rounded.Notifications,
    "favorite" to Icons.Rounded.Favorite,
    "shield" to Icons.Rounded.Security,
    "link" to Icons.Rounded.Link,
    "dashboard" to Icons.Rounded.Dashboard,
    "build" to Icons.Rounded.Build,
    "widgets" to Icons.Rounded.Widgets,
    "headphones" to Icons.Rounded.Headphones,
    "mic" to Icons.Rounded.Mic,
    "camera" to Icons.Rounded.CameraAlt,
    "chart" to Icons.Rounded.BarChart,
    "location" to Icons.Rounded.MyLocation,
)

private val TileShape = RoundedCornerShape(18.dp)

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun StreamDeckScreen(page: Int = 0, active: Boolean = true, viewModel: StreamDeckViewModel = hiltViewModel(),
                     dragSlot: Int? = null, dragging: Boolean = false, manageSlot: Int? = null,
                     onManageHandled: () -> Unit = {}, onTileBounds: (Int, Rect?) -> Unit = { _, _ -> }) {
    val layout by viewModel.layout.collectAsStateWithLifecycle()
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val pairing by viewModel.pairing.collectAsStateWithLifecycle()
    var editing by rememberSaveable(page) { mutableStateOf<Int?>(null) }
    var managing by rememberSaveable(page) { mutableStateOf<Int?>(null) }
    var moving by rememberSaveable(page) { mutableStateOf<Int?>(null) }
    var deleting by rememberSaveable(page) { mutableStateOf<Int?>(null) }
    var confirming by remember { mutableStateOf<DeckButton?>(null) }
    var settings by remember { mutableStateOf(false) }
    var connectionDialog by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(manageSlot) {
        if (manageSlot != null) {
            managing = manageSlot
            onManageHandled()
        }
    }
    val missingIcons = layout.pages.flatten().filterNotNull()
        .filter { it.action == DeckActionType.OPEN_APP && it.appIcon == null }.mapNotNull { it.value }.distinct()
    LaunchedEffect(active, connection.status, missingIcons) {
        if (!active) return@LaunchedEffect
        if (connection.status == DeckStatus.CONNECTED) viewModel.loadIcons()
    }

    Box(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(layout.rows) { row ->
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(layout.columns) { column ->
                        val slot = row * layout.columns + column
                        val button = layout.button(page, slot)
                        DisposableEffect(page, slot) {
                            onDispose { onTileBounds(slot, null) }
                        }
                        DeckTile(button, connection, Modifier.weight(1f).fillMaxHeight()
                            .onGloballyPositioned { onTileBounds(slot, it.boundsInRoot()) }
                            .graphicsLayer { alpha = if (dragSlot == slot) .35f else 1f },
                            enabled = !dragging,
                            onClick = {
                                if (button == null) {
                                    editing = slot
                                } else if (button.action == DeckActionType.INFO) {
                                    Unit
                                } else {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (connection.status == DeckStatus.UNPAIRED) viewModel.openPairing()
                                    else if (button.needsDeviceSelection()) editing = slot
                                    else if (button.confirm) confirming = button
                                    else viewModel.press(button)
                                }
                            },
                            onManage = {
                                if (button == null) settings = true else managing = slot
                            })
                    }
                }
            }
        }
        if (message != null) MesaText(message.orEmpty(), 12, MesaColors.Amber,
            modifier = Modifier.align(Alignment.TopStart))
    }

    if (active) {
    editing?.let { slot ->
        DeckEditorDialog(
            initial = layout.button(page, slot)?.let { button ->
                if (button.needsDeviceSelection()) button.copy(action = DeckActionType.LOCATE_DEVICE,
                    value = null, icon = "location", appIcon = null) else button
            },
            connected = connection.status == DeckStatus.CONNECTED,
            loadOptions = viewModel::options,
            onSave = { viewModel.save(page, slot, it); editing = null },
            onRemove = { deleting = slot; editing = null },
            onDismiss = { editing = null },
            onSettings = { editing = null; settings = true },
        )
    }
    managing?.let { slot ->
        DeckButtonMenu(
            label = layout.button(page, slot)?.label.orEmpty(),
            onEdit = { managing = null; editing = slot },
            onMove = { managing = null; moving = slot },
            onDelete = { managing = null; deleting = slot },
            onDismiss = { managing = null },
        )
    }
    moving?.let { slot ->
        DeckMoveDialog(layout, page, slot, onMove = { targetPage, targetSlot ->
            viewModel.moveToPage(page, slot, targetPage, targetSlot)
            moving = null
        }, onDismiss = { moving = null })
    }
    deleting?.let { slot ->
        DeckConfirmDialog("Excluir “${layout.button(page, slot)?.label}”?", "Excluir",
            onConfirm = { viewModel.save(page, slot, null); deleting = null }, onDismiss = { deleting = null })
    }
    confirming?.let { button ->
        DeckConfirmDialog("Executar “${button.label}”?", "Executar",
            onConfirm = { confirming = null; viewModel.press(button) }, onDismiss = { confirming = null })
    }
    if (settings) {
        DeckSettingsDialog(layout, onResize = viewModel::resize,
            onConnection = {
                settings = false
                if (connection.status == DeckStatus.UNPAIRED) viewModel.openPairing()
                else connectionDialog = true
            }, onDismiss = { settings = false })
    }
    pairing?.let { progress ->
        DeckPairingDialog(progress, viewModel.macsNearby, onPair = viewModel::pair, onDismiss = viewModel::closePairing)
    }
    if (connectionDialog) DeckConnectionDialog(
        connection = connection,
        onRetry = { viewModel.retry(); connectionDialog = false },
        onPairAgain = { connectionDialog = false; viewModel.openPairing() },
        onUnpair = { viewModel.unpair(); connectionDialog = false },
        onDismiss = { connectionDialog = false },
    )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun DeckTile(button: DeckButton?, connection: DeckConnection, modifier: Modifier,
                     enabled: Boolean, onClick: () -> Unit, onManage: () -> Unit) {
    val mac = if (connection.status == DeckStatus.CONNECTED) connection.mac else DeckMacState()
    val active = button?.isActive(mac) == true
    val fill = when {
        button == null -> Color.White.copy(alpha = .04f)
        active -> MesaColors.Green.copy(alpha = .42f)
        else -> Color(0xFF000000 or button.color.toLong()).copy(alpha = button.opacity.coerceIn(0f, 1f))
    }
    Box(modifier.clip(TileShape)
        .border(1.dp, Color.White.copy(alpha = if (button == null) .12f else .28f), TileShape)
        .deckClickable(button != null, enabled, onClick, onManage)
        .semantics {
            if (button != null) customActions = listOf(CustomAccessibilityAction("Gerenciar botão") { onManage(); true })
        },
        contentAlignment = Alignment.Center) {
        if (button != null) MesaGlassBackdrop(Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(fill))
        if (button == null) {
            Icon(Icons.Rounded.Add, "Criar botão", Modifier.size(24.dp), tint = Color.White.copy(alpha = .35f))
        } else if (button.action == DeckActionType.INFO) {
            DeckInfoContent(button, connection)
        } else {
            BoxWithConstraints(Modifier.fillMaxSize().padding(5.dp), contentAlignment = Alignment.Center) {
                val iconSize = minOf(maxWidth * .42f, maxHeight * .48f, 64.dp)
                val labelSize = if (maxHeight < 75.dp) 11 else 14
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
                    val bitmap = remember(button.appIcon) {
                        button.appIcon?.let { encoded ->
                            runCatching {
                                val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
                                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                            }.getOrNull()
                        }
                    }
                    if (bitmap != null) {
                        androidx.compose.foundation.Image(bitmap, null, Modifier.size(iconSize))
                    } else {
                        DeckIcon(button.icon, Modifier.size(iconSize), Color.White)
                    }
                    MesaText(button.label, labelSize, Color.White, bold = true, lines = 1)
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun Modifier.deckClickable(hasButton: Boolean, enabled: Boolean, onClick: () -> Unit, onManage: () -> Unit): Modifier =
    this.combinedClickable(enabled = enabled, role = Role.Button, onClick = onClick,
        onLongClickLabel = if (hasButton) null else "Configurar Deck",
        onLongClick = if (hasButton) null else onManage)
