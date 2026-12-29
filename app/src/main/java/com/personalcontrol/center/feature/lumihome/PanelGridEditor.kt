package com.personalcontrol.center.feature.lumihome

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.personalcontrol.center.core.design.LocalReducedMotion
import com.personalcontrol.center.core.design.UrbanistFamily
import kotlin.math.roundToInt

private val editPillShape = RoundedCornerShape(50)
private val editAccent = Color(0xFFFFFFFF)
private val editAccentInk = Color(0xFF0E1413)
private val editDeleteBg = Color(0xE6343838)
private val editSlotBorder = Color.White.copy(alpha = 0.16f)
private val editPreviewFill = Color.White.copy(alpha = 0.14f)
private val editPreviewBorder = Color.White.copy(alpha = 0.65f)

@Composable
internal fun PanelEditTopBar(
    freeCells: Int,
    onAdd: () -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .height(36.dp)
                    .clip(editPillShape)
                    .background(LumiSurface)
                    .border(1.dp, Color.White.copy(alpha = 0.35f), editPillShape)
                    .clickable(onClick = onAdd)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(Icons.Rounded.Add, "Adicionar widget", Modifier.size(17.dp), tint = Color.White)
                LumiLabel("Adicionar", 13, Color.White, true)
            }
            Row(
                modifier = Modifier
                    .height(36.dp)
                    .clip(editPillShape)
                    .background(LumiSurface)
                    .border(1.dp, Color.White.copy(alpha = 0.22f), editPillShape)
                    .clickable(onClick = onReset)
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.RestartAlt, "Restaurar padrão", Modifier.size(16.dp), tint = Color.White.copy(alpha = 0.85f))
                LumiLabel("Restaurar", 12, Color.White.copy(alpha = 0.85f))
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LumiLabel("Editar widgets", 13, Color.White, true)
            LumiLabel(
                if (freeCells > 0) "Arraste para mover · $freeCells livre(s)" else "Arraste para mover ou redimensionar",
                10,
                Color.White.copy(alpha = 0.72f),
            )
        }

        Box(
            modifier = Modifier
                .height(36.dp)
                .clip(editPillShape)
                .background(editAccent)
                .clickable(onClick = onDone)
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "OK",
                color = editAccentInk,
                fontFamily = UrbanistFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
internal fun PanelEditableGrid(
    tiles: List<PanelGridTile>,
    editing: Boolean,
    modifier: Modifier = Modifier,
    onMove: (uid: String, targetCol: Int, targetRow: Int) -> Unit,
    onResize: (uid: String, newColSpan: Int, newRowSpan: Int) -> Unit,
    onCycleResize: (uid: String) -> Unit,
    onRemove: (uid: String) -> Unit,
    tileContent: @Composable (tile: PanelGridTile, modifier: Modifier) -> Unit,
) {
    val gap = 8.dp
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current

    val jiggleAngle = if (editing && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "panel_jiggle")
        transition.animateFloat(
            initialValue = -1.0f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(145, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "jiggle_angle",
        ).value
    } else 0f

    var draggingUid by remember { mutableStateOf<String?>(null) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }
    var resizingUid by remember { mutableStateOf<String?>(null) }
    var resizeDelta by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(editing) {
        if (!editing) {
            draggingUid = null
            dragDelta = Offset.Zero
            resizingUid = null
            resizeDelta = Offset.Zero
        }
    }

    BoxWithConstraints(modifier = modifier) {
        val cellW = (maxWidth - gap * (PanelGridLogic.COLS - 1)) / PanelGridLogic.COLS
        val cellH = (maxHeight - gap * (PanelGridLogic.ROWS - 1)) / PanelGridLogic.ROWS
        val cellWPx = with(density) { cellW.toPx() }
        val cellHPx = with(density) { cellH.toPx() }
        val gapPx = with(density) { gap.toPx() }
        val stepXPx = (cellWPx + gapPx).coerceAtLeast(1f)
        val stepYPx = (cellHPx + gapPx).coerceAtLeast(1f)

        // Slots vazios visíveis no modo edição
        if (editing) {
            for (r in 0 until PanelGridLogic.ROWS) {
                for (c in 0 until PanelGridLogic.COLS) {
                    Box(
                        modifier = Modifier
                            .offset(x = (cellW + gap) * c, y = (cellH + gap) * r)
                            .size(width = cellW, height = cellH)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, editSlotBorder, RoundedCornerShape(16.dp)),
                    )
                }
            }
        }

        // Preview da posição de soltura ao arrastar
        if (editing && draggingUid != null) {
            val active = tiles.firstOrNull { it.uid == draggingUid }
            if (active != null) {
                val targetCol = (active.col + (dragDelta.x / stepXPx).roundToInt())
                    .coerceIn(0, PanelGridLogic.COLS - active.colSpan)
                val targetRow = (active.row + (dragDelta.y / stepYPx).roundToInt())
                    .coerceIn(0, PanelGridLogic.ROWS - active.rowSpan)
                Box(
                    modifier = Modifier
                        .offset(x = (cellW + gap) * targetCol, y = (cellH + gap) * targetRow)
                        .size(
                            width = cellW * active.colSpan + gap * (active.colSpan - 1),
                            height = cellH * active.rowSpan + gap * (active.rowSpan - 1),
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .background(editPreviewFill)
                        .border(1.5.dp, editPreviewBorder, RoundedCornerShape(16.dp)),
                )
            }
        }

        // Preview de redimensionamento ao arrastar alça inferior direita
        if (editing && resizingUid != null) {
            val active = tiles.firstOrNull { it.uid == resizingUid }
            if (active != null) {
                val newColSpan = (active.colSpan + (resizeDelta.x / stepXPx).roundToInt())
                    .coerceIn(1, PanelGridLogic.COLS - active.col)
                val newRowSpan = (active.rowSpan + (resizeDelta.y / stepYPx).roundToInt())
                    .coerceIn(1, PanelGridLogic.ROWS - active.row)
                Box(
                    modifier = Modifier
                        .zIndex(15f)
                        .offset(x = (cellW + gap) * active.col, y = (cellH + gap) * active.row)
                        .size(
                            width = cellW * newColSpan + gap * (newColSpan - 1),
                            height = cellH * newRowSpan + gap * (newRowSpan - 1),
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF4FD1C5).copy(alpha = 0.20f))
                        .border(2.dp, Color(0xFF4FD1C5), RoundedCornerShape(16.dp)),
                )
            }
        }

        tiles.forEachIndexed { idx, tile ->
            key(tile.uid) {
                val isDragging = draggingUid == tile.uid
                val isResizing = resizingUid == tile.uid
                val targetX = (cellW + gap) * tile.col
                val targetY = (cellH + gap) * tile.row
                val targetW = cellW * tile.colSpan + gap * (tile.colSpan - 1)
                val targetH = cellH * tile.rowSpan + gap * (tile.rowSpan - 1)

                val animX by animateDpAsState(targetX, spring(stiffness = 450f, dampingRatio = 0.85f), label = "tile_x")
                val animY by animateDpAsState(targetY, spring(stiffness = 450f, dampingRatio = 0.85f), label = "tile_y")
                val animW by animateDpAsState(targetW, spring(stiffness = 450f, dampingRatio = 0.85f), label = "tile_w")
                val animH by animateDpAsState(targetH, spring(stiffness = 450f, dampingRatio = 0.85f), label = "tile_h")

                val currentTile by rememberUpdatedState(tile)
                val tileModifier = Modifier
                    .zIndex(if (isDragging || isResizing) 20f else 1f)
                    .offset(x = if (isDragging) targetX else animX, y = if (isDragging) targetY else animY)
                    .offset {
                        if (isDragging) IntOffset(dragDelta.x.roundToInt(), dragDelta.y.roundToInt())
                        else IntOffset.Zero
                    }
                    .size(width = animW, height = animH)
                    .graphicsLayer {
                        val shouldJiggle = editing && !isDragging && !isResizing
                        rotationZ = if (shouldJiggle) (if (idx % 2 == 0) jiggleAngle else -jiggleAngle) else 0f
                        val scale = if (isDragging) 1.04f else 1f
                        scaleX = scale
                        scaleY = scale
                    }

                Box(modifier = tileModifier) {
                    tileContent(tile, Modifier.fillMaxSize())

                    if (editing) {
                        // Camada transparente para interceptar cliques e permitir arrastar o widget inteiro
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    width = if (isDragging || isResizing) 2.dp else 1.dp,
                                    color = if (isDragging || isResizing) Color.White else Color.White.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .pointerInput(tile.uid, stepXPx, stepYPx) {
                                    detectDragGestures(
                                        onDragStart = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            draggingUid = currentTile.uid
                                            dragDelta = Offset.Zero
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragDelta += dragAmount
                                        },
                                        onDragEnd = {
                                            val t = currentTile
                                            val newCol = t.col + (dragDelta.x / stepXPx).roundToInt()
                                            val newRow = t.row + (dragDelta.y / stepYPx).roundToInt()
                                            draggingUid = null
                                            dragDelta = Offset.Zero
                                            onMove(t.uid, newCol, newRow)
                                        },
                                        onDragCancel = {
                                            draggingUid = null
                                            dragDelta = Offset.Zero
                                        },
                                    )
                                },
                        )

                        // Botão "-" no canto superior esquerdo (remover widget)
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(x = (-4).dp, y = (-4).dp)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(editDeleteBg)
                                .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRemove(tile.uid)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Remove, "Remover widget", Modifier.size(16.dp), tint = Color.White)
                        }

                        // Alça de redimensionamento no canto inferior direito (toque alterna tamanho / arraste ajusta livre)
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                                .height(26.dp)
                                .clip(CircleShape)
                                .background(Color(0xE61B2322))
                                .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onCycleResize(tile.uid)
                                }
                                .pointerInput(tile.uid, stepXPx, stepYPx) {
                                    detectDragGestures(
                                        onDragStart = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            resizingUid = currentTile.uid
                                            resizeDelta = Offset.Zero
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            resizeDelta += dragAmount
                                        },
                                        onDragEnd = {
                                            val t = currentTile
                                            val newColSpan = (t.colSpan + (resizeDelta.x / stepXPx).roundToInt())
                                                .coerceIn(1, PanelGridLogic.COLS)
                                            val newRowSpan = (t.rowSpan + (resizeDelta.y / stepYPx).roundToInt())
                                                .coerceIn(1, PanelGridLogic.ROWS)
                                            resizingUid = null
                                            resizeDelta = Offset.Zero
                                            if (newColSpan != t.colSpan || newRowSpan != t.rowSpan) {
                                                onResize(t.uid, newColSpan, newRowSpan)
                                            }
                                        },
                                        onDragCancel = {
                                            resizingUid = null
                                            resizeDelta = Offset.Zero
                                        },
                                    )
                                }
                                .padding(horizontal = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = "${tile.colSpan}×${tile.rowSpan}",
                                color = Color.White,
                                fontFamily = UrbanistFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Icon(Icons.Rounded.OpenInFull, "Ajustar tamanho", Modifier.size(12.dp), tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}

private data class AddWidgetOption(
    val title: String,
    val detail: String,
    val group: String,
    val icon: ImageVector,
    val kind: String,
    val styleKey: String? = null,
    val widget: PanelWidget? = null,
    val defaultSpan: Pair<Int, Int> = 1 to 1,
)

private val addableDeviceDomains = setOf(
    "light", "switch", "fan", "climate", "cover", "lock",
    "media_player", "scene", "script", "automation",
)

@Composable
internal fun PanelAddWidgetDialog(
    entities: List<HomeEntity>,
    routines: Map<String, List<LumiRoutine>>,
    onDismiss: () -> Unit,
    onAdd: (kind: String, colSpan: Int, rowSpan: Int, styleKey: String?, widget: PanelWidget?) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedSize by remember { mutableStateOf(1 to 1) }

    val options = remember(entities, routines) {
        buildList {
            add(AddWidgetOption("Ambiente / Casa", "Visão geral e controles do cômodo", "Painel", Icons.Rounded.Home, "room", "ambiente", defaultSpan = 2 to 2))
            add(AddWidgetOption("Relógio", "Hora local e data", "Painel", Icons.Rounded.Schedule, "clock", "relogio"))
            add(AddWidgetOption("Clima", "Temperatura e previsão", "Painel", Icons.Rounded.WbSunny, "weather", "clima"))
            add(AddWidgetOption("Câmeras", "Carrossel ao vivo", "Painel", Icons.Rounded.Videocam, "camera", "cameras"))
            add(AddWidgetOption("Música", "Controle do Spotify", "Painel", Icons.Rounded.MusicNote, "music", "musica"))

            add(AddWidgetOption("Muse", "Chat e assistente Meta Muse", "Apps e IA", Icons.Rounded.AutoAwesome, "widget", "widget1", PanelWidget("muse", "chat", icon = "muse")))
            add(AddWidgetOption("YouTube", "Abrir app oficial do YouTube", "Apps e IA", Icons.Rounded.SmartDisplay, "widget", "widget2", PanelWidget("youtube", "app", icon = "youtube")))

            entities.filter { it.domain in addableDeviceDomains }.sortedBy { it.name }.forEach { entity ->
                add(
                    AddWidgetOption(
                        title = entity.name,
                        detail = "${entity.domain} · ${entity.id}",
                        group = "Dispositivos",
                        icon = deviceIcon(entity),
                        kind = "widget",
                        widget = PanelWidget("entity", entity.id),
                    ),
                )
            }

            routines.toSortedMap().forEach { (profile, list) ->
                list.forEach { routine ->
                    add(
                        AddWidgetOption(
                            title = routine.name,
                            detail = "Rotina · $profile",
                            group = "Rotinas",
                            icon = Icons.Rounded.CheckCircle,
                            kind = "widget",
                            widget = PanelWidget("routine", "$profile:${routine.id}"),
                        ),
                    )
                }
            }
        }
    }

    val filtered = remember(options, query) {
        val q = query.trim()
        if (q.isEmpty()) options
        else options.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.detail.contains(q, ignoreCase = true) ||
                it.group.contains(q, ignoreCase = true)
        }
    }

    LumiAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adicionar widget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tamanho inicial:", color = Color.LightGray, fontSize = 12.sp)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(1 to 1, 2 to 1, 1 to 2, 2 to 2).forEach { size ->
                        LumiChip("${size.first}×${size.second}", selectedSize == size) {
                            selectedSize = size
                        }
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Buscar widget, dispositivo ou rotina") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(filtered) { opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .clickable {
                                    onAdd(
                                        opt.kind,
                                        selectedSize.first,
                                        selectedSize.second,
                                        opt.styleKey,
                                        opt.widget,
                                    )
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(opt.icon, null, Modifier.size(20.dp), tint = Color(0xFF80CBC4))
                            Column(Modifier.weight(1f)) {
                                Text(opt.title, color = Color.White, fontWeight = FontWeight.Medium)
                                Text("${opt.group} · ${opt.detail}", color = Color.LightGray, fontSize = 11.sp)
                            }
                            Icon(Icons.Rounded.AddCircleOutline, null, Modifier.size(18.dp), tint = Color.White.copy(alpha = 0.8f))
                        }
                    }
                }
            }
        },
        confirmButton = { LumiChip("Fechar") { onDismiss() } },
    )
}
