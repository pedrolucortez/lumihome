package com.personalcontrol.center.feature.lumihome

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.personalcontrol.center.core.common.InstalledAppInfo
import com.personalcontrol.center.core.common.InstalledAppsHelper
import com.personalcontrol.center.core.common.rememberAppIcon
import com.personalcontrol.center.core.design.LocalReducedMotion
import com.personalcontrol.center.core.design.ServiceBrandIcons
import com.personalcontrol.center.core.design.UrbanistFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.roundToInt

private val editPillShape = RoundedCornerShape(50)
private val editAccent = Color(0xFFFFFFFF)
private val editAccentInk = Color(0xFF0E1413)
private val editDeleteBg = Color(0xE6343838)
private val editSlotBorder = Color.White.copy(alpha = 0.16f)
private val editPreviewFill = Color.White.copy(alpha = 0.14f)
private val editPreviewBorder = Color.White.copy(alpha = 0.65f)

internal fun PanelGridTile.resolvedStyleKey(): String = styleKey ?: when (kind) {
    "room" -> "ambiente"
    "home_weather", "weather" -> "clima"
    "clock" -> "relogio"
    "camera" -> "cameras"
    "music" -> "musica"
    else -> "widget1"
}

/** Shared portrait edit-mode controls (remove, edit group, style color/opacity, cycle resize). */
@Composable
internal fun BoxScope.PortraitTileEditOverlay(
    tile: PanelGridTile,
    onRemove: () -> Unit,
    onEditGroup: (() -> Unit)?,
    onStyle: () -> Unit,
    onCycleResize: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(4.dp)
            .size(28.dp)
            .clip(CircleShape)
            .background(Color(0xE6343838))
            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
            .clickable(onClick = onRemove),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Remove, "Remover widget", Modifier.size(16.dp), tint = Color.White)
    }
    Row(
        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (onEditGroup != null && tile.widget?.type in setOf("app_group", "entity", "custom_static")) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(0xE61B2322))
                    .border(1.dp, Color(0xFF80CBC4), CircleShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onEditGroup()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Edit, "Editar widget", Modifier.size(15.dp), tint = Color.White)
            }
        }
        val hasCustom = tile.cardStyle != null
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (hasCustom) Color(0xE61D3A37) else Color(0xE61B2322))
                .border(
                    1.dp,
                    if (hasCustom) Color(0xFF80CBC4) else Color.White.copy(alpha = 0.45f),
                    CircleShape,
                )
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onStyle()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Palette,
                "Cor e opacidade",
                Modifier.size(15.dp),
                tint = if (hasCustom) Color(0xFF80CBC4) else Color.White,
            )
        }
    }
    if (onCycleResize != null) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(4.dp)
                .clip(CircleShape)
                .background(Color(0xE61B2322))
                .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                .clickable(onClick = onCycleResize)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            LumiLabel("${tile.colSpan}×${tile.rowSpan}", 11, Color.White, true)
        }
    }
}

@Composable
internal fun PanelEditTopBar(
    freeCells: Int,
    onAdd: () -> Unit,
    onReset: () -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    onEditTabs: (() -> Unit)? = null,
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
            if (onEditTabs != null) {
                Row(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(editPillShape)
                        .background(LumiSurface)
                        .border(1.dp, Color(0xFF80CBC4).copy(alpha = 0.55f), editPillShape)
                        .clickable(onClick = onEditTabs)
                        .padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.Tab, "Editar abas", Modifier.size(16.dp), tint = Color(0xFF80CBC4))
                    LumiLabel("Abas", 12, Color.White, true)
                }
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

        Column(
            modifier = Modifier.weight(1f, fill = false).padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LumiLabel("Editar widgets", 13, Color.White, true)
            LumiLabel(
                if (freeCells > 0) "Arraste para mover · $freeCells livre(s)" else "Arraste para mover ou redimensionar",
                10,
                Color.White.copy(alpha = 0.72f),
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .height(36.dp)
                    .clip(editPillShape)
                    .background(LumiSurface)
                    .border(1.dp, Color.White.copy(alpha = 0.28f), editPillShape)
                    .clickable(onClick = onCancel)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                LumiLabel("Cancelar", 12, Color.White.copy(alpha = 0.9f), true)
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
}

@Composable
internal fun PanelEditableGrid(
    tiles: List<PanelGridTile>,
    editing: Boolean,
    modifier: Modifier = Modifier,
    cols: Int = PanelGridLogic.COLS,
    rows: Int = PanelGridLogic.ROWS,
    cornerRadius: Dp = 16.dp,
    onMove: (uid: String, targetCol: Int, targetRow: Int) -> Unit,
    onResize: (uid: String, newColSpan: Int, newRowSpan: Int) -> Unit,
    onCycleResize: (uid: String) -> Unit,
    onRemove: (uid: String) -> Unit,
    onEditTile: ((PanelGridTile) -> Unit)? = null,
    onStyleTile: ((PanelGridTile) -> Unit)? = null,
    tileContent: @Composable (tile: PanelGridTile, modifier: Modifier) -> Unit,
) {
    val gap = 8.dp
    val tileShape = RoundedCornerShape(cornerRadius)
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
        val cellW = (maxWidth - gap * (cols - 1)) / cols
        val cellH = (maxHeight - gap * (rows - 1)) / rows
        val cellWPx = with(density) { cellW.toPx() }
        val cellHPx = with(density) { cellH.toPx() }
        val gapPx = with(density) { gap.toPx() }
        val stepXPx = (cellWPx + gapPx).coerceAtLeast(1f)
        val stepYPx = (cellHPx + gapPx).coerceAtLeast(1f)

        // Slots vazios visíveis no modo edição
        if (editing) {
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    Box(
                        modifier = Modifier
                            .offset(x = (cellW + gap) * c, y = (cellH + gap) * r)
                            .size(width = cellW, height = cellH)
                            .clip(tileShape)
                            .border(1.dp, editSlotBorder, tileShape),
                    )
                }
            }
        }

        // Preview da posição de soltura ao arrastar
        if (editing && draggingUid != null) {
            val active = tiles.firstOrNull { it.uid == draggingUid }
            if (active != null) {
                val targetCol = (active.col + (dragDelta.x / stepXPx).roundToInt())
                    .coerceIn(0, cols - active.colSpan)
                val targetRow = (active.row + (dragDelta.y / stepYPx).roundToInt())
                    .coerceIn(0, rows - active.rowSpan)
                Box(
                    modifier = Modifier
                        .offset(x = (cellW + gap) * targetCol, y = (cellH + gap) * targetRow)
                        .size(
                            width = cellW * active.colSpan + gap * (active.colSpan - 1),
                            height = cellH * active.rowSpan + gap * (active.rowSpan - 1),
                        )
                        .clip(tileShape)
                        .background(editPreviewFill)
                        .border(1.5.dp, editPreviewBorder, tileShape),
                )
            }
        }

        // Preview de redimensionamento ao arrastar alça inferior direita
        if (editing && resizingUid != null) {
            val active = tiles.firstOrNull { it.uid == resizingUid }
            if (active != null) {
                val newColSpan = (active.colSpan + (resizeDelta.x / stepXPx).roundToInt())
                    .coerceIn(1, cols - active.col)
                val newRowSpan = (active.rowSpan + (resizeDelta.y / stepYPx).roundToInt())
                    .coerceIn(1, rows - active.row)
                Box(
                    modifier = Modifier
                        .zIndex(15f)
                        .offset(x = (cellW + gap) * active.col, y = (cellH + gap) * active.row)
                        .size(
                            width = cellW * newColSpan + gap * (newColSpan - 1),
                            height = cellH * newRowSpan + gap * (newRowSpan - 1),
                        )
                        .clip(tileShape)
                        .background(Color(0xFF4FD1C5).copy(alpha = 0.20f))
                        .border(2.dp, Color(0xFF4FD1C5), tileShape),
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
                                .clip(tileShape)
                                .border(
                                    width = if (isDragging || isResizing) 2.dp else 1.dp,
                                    color = if (isDragging || isResizing) Color.White else Color.White.copy(alpha = 0.35f),
                                    shape = tileShape,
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

                        // Ações no canto superior direito (editar apps/ícone e cor/opacidade do widget)
                        val showEditGroup = onEditTile != null && tile.widget?.type in setOf("app_group", "entity", "custom_static")
                        if (showEditGroup || onStyleTile != null) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 4.dp, y = (-4).dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (showEditGroup) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xE61B2322))
                                            .border(1.dp, Color(0xFF80CBC4), CircleShape)
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onEditTile?.invoke(tile)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Edit, "Editar apps do grupo", Modifier.size(15.dp), tint = Color.White)
                                    }
                                }
                                if (onStyleTile != null) {
                                    val hasCustom = tile.cardStyle != null
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(if (hasCustom) Color(0xE61D3A37) else Color(0xE61B2322))
                                            .border(
                                                1.dp,
                                                if (hasCustom) Color(0xFF80CBC4) else Color.White.copy(alpha = 0.45f),
                                                CircleShape,
                                            )
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onStyleTile(tile)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Rounded.Palette,
                                            "Cor e opacidade",
                                            Modifier.size(15.dp),
                                            tint = if (hasCustom) Color(0xFF80CBC4) else Color.White,
                                        )
                                    }
                                }
                            }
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
                                                .coerceIn(1, cols)
                                            val newRowSpan = (t.rowSpan + (resizeDelta.y / stepYPx).roundToInt())
                                                .coerceIn(1, rows)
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
    val appPackage: String? = null,
    val isGroupBuilder: Boolean = false,
    val isStaticBuilder: Boolean = false,
    val entityRef: HomeEntity? = null,
)

private val addableDeviceDomains = setOf(
    "light", "switch", "fan", "climate", "cover", "lock",
    "media_player", "scene", "script", "automation",
)

@Composable
private fun DialogAppIcon(packageName: String, size: Dp = 24.dp, tint: Color = Color(0xFF80CBC4)) {
    val icon = rememberAppIcon(packageName)
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = packageName,
            modifier = Modifier.size(size).clip(RoundedCornerShape(6.dp)),
        )
    } else {
        Icon(Icons.Rounded.Apps, null, Modifier.size(size), tint = tint)
    }
}

@Composable
private fun GlassModalIconButton(
    icon: ImageVector,
    contentDescription: String,
    loading: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.10f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
            .clickable(enabled = !loading, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = Color(0xFFF4F6F7),
            )
        } else {
            Icon(icon, contentDescription, Modifier.size(19.dp), tint = Color(0xFFF4F6F7))
        }
    }
}

@Composable
private fun AppGroupSlotStrip(
    selection: List<String>,
    onRemove: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(InstalledAppsHelper.MAX_GROUP_APPS) { slotIndex ->
            val pkg = selection.getOrNull(slotIndex)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = if (pkg != null) 0.14f else 0.06f))
                    .border(
                        1.dp,
                        if (pkg != null) Color(0xFF80CBC4) else Color.White.copy(alpha = 0.22f),
                        RoundedCornerShape(12.dp),
                    )
                    .clickable(enabled = pkg != null) {
                        if (pkg != null) onRemove(pkg)
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (pkg != null) {
                    DialogAppIcon(pkg, size = 32.dp)
                } else {
                    Text("${slotIndex + 1}", color = Color.White.copy(alpha = 0.4f), fontSize = 13.sp, fontFamily = UrbanistFamily)
                }
            }
        }
        Text(
            "Toque em um slot para remover",
            color = Color.White.copy(alpha = 0.72f),
            fontFamily = UrbanistFamily,
            fontSize = 12.sp,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@Composable
internal fun AppGroupEditorDialog(
    initialPackages: List<String>,
    initialLayout: String? = null,
    onDismiss: () -> Unit,
    onSave: (List<String>, String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var installedApps by remember { mutableStateOf(InstalledAppsHelper.getCachedLaunchableApps().orEmpty()) }
    var loadingApps by remember { mutableStateOf(installedApps.isEmpty()) }
    var refreshingApps by remember { mutableStateOf(false) }
    var groupQuery by remember { mutableStateOf("") }
    var groupLayout by remember(initialLayout) { mutableStateOf(if (initialLayout == "row") "row" else "grid") }
    var groupSelection by remember(initialPackages) {
        mutableStateOf(initialPackages.distinct().take(InstalledAppsHelper.MAX_GROUP_APPS))
    }

    LaunchedEffect(Unit) {
        if (installedApps.isEmpty()) {
            installedApps = withContext(Dispatchers.IO) { InstalledAppsHelper.loadLaunchableApps(context) }
            loadingApps = false
        }
    }

    fun refreshApps() {
        if (refreshingApps) return
        refreshingApps = true
        scope.launch {
            installedApps = withContext(Dispatchers.IO) {
                InstalledAppsHelper.loadLaunchableApps(context, forceRefresh = true)
            }
            loadingApps = false
            refreshingApps = false
        }
    }

    val filteredGroupApps = remember(installedApps, groupQuery) {
        val q = groupQuery.trim()
        if (q.isEmpty()) installedApps
        else installedApps.filter {
            it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        DialogStyle {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp)
                    .lumiGlassModalSurface()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.GridView, null, Modifier.size(22.dp), tint = Color(0xFF80CBC4))
                    Text(
                        text = "Editar apps (${groupSelection.size}/${InstalledAppsHelper.MAX_GROUP_APPS})",
                        color = Color(0xFFF4F6F7),
                        fontFamily = UrbanistFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    GlassModalIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Atualizar aplicativos",
                        loading = refreshingApps,
                        onClick = ::refreshApps,
                    )
                    GlassModalIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Fechar",
                        onClick = onDismiss,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Disposição:", color = Color.White.copy(alpha = 0.72f), fontFamily = UrbanistFamily, fontSize = 12.sp)
                    LumiChip("Grade 2×2", groupLayout == "grid") { groupLayout = "grid" }
                    LumiChip("1 linha", groupLayout == "row") { groupLayout = "row" }
                }

                AppGroupSlotStrip(
                    selection = groupSelection,
                    onRemove = { pkg -> groupSelection = groupSelection - pkg },
                )

                OutlinedTextField(
                    value = groupQuery,
                    onValueChange = { groupQuery = it },
                    placeholder = { Text("Buscar aplicativo instalado…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(18.dp)) },
                    singleLine = true,
                    colors = lumiFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                when {
                    loadingApps -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            "Carregando aplicativos instalados…",
                            color = Color.White.copy(alpha = 0.72f),
                            fontFamily = UrbanistFamily,
                            fontSize = 14.sp,
                        )
                    }
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 220.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    ) {
                        items(filteredGroupApps, key = { it.packageName }) { app ->
                            val selected = app.packageName in groupSelection
                            val canSelectMore = groupSelection.size < InstalledAppsHelper.MAX_GROUP_APPS
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) Color(0xFF416660).copy(alpha = 0.58f)
                                        else Color.White.copy(alpha = 0.08f),
                                    )
                                    .border(
                                        0.75.dp,
                                        if (selected) Color(0xFF80CBC4).copy(alpha = 0.65f)
                                        else Color.White.copy(alpha = 0.16f),
                                        RoundedCornerShape(14.dp),
                                    )
                                    .clickable(enabled = selected || canSelectMore) {
                                        groupSelection = if (selected) {
                                            groupSelection - app.packageName
                                        } else if (canSelectMore) {
                                            groupSelection + app.packageName
                                        } else {
                                            groupSelection
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                DialogAppIcon(app.packageName, size = 30.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        app.label,
                                        color = if (selected || canSelectMore) Color(0xFFF4F6F7) else Color.Gray,
                                        fontFamily = UrbanistFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        app.packageName,
                                        color = Color.White.copy(alpha = 0.60f),
                                        fontFamily = UrbanistFamily,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    null,
                                    Modifier.size(20.dp),
                                    tint = if (selected) Color(0xFF80CBC4) else Color.White.copy(alpha = if (canSelectMore) 0.55f else 0.25f),
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LumiChip("Cancelar", onClick = onDismiss)
                    LumiChip("Salvar", selected = groupSelection.isNotEmpty()) {
                        if (groupSelection.isNotEmpty()) {
                            onSave(groupSelection, groupLayout)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PanelAddWidgetDialog(
    entities: List<HomeEntity>,
    routines: Map<String, List<LumiRoutine>>,
    forHome: Boolean = false,
    onDismiss: () -> Unit,
    onAdd: (kind: String, colSpan: Int, rowSpan: Int, styleKey: String?, widget: PanelWidget?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var selectedSize by remember { mutableStateOf(1 to 1) }
    var userPickedSize by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf("Todos") }
    var installedApps by remember { mutableStateOf(InstalledAppsHelper.getCachedLaunchableApps().orEmpty()) }
    var loadingApps by remember { mutableStateOf(installedApps.isEmpty()) }
    var refreshingApps by remember { mutableStateOf(false) }

    var buildingGroup by remember { mutableStateOf(false) }
    var groupQuery by remember { mutableStateOf("") }
    var groupLayout by remember { mutableStateOf("grid") }
    var groupSelection by remember { mutableStateOf<List<String>>(emptyList()) }

    var configuringEntity by remember { mutableStateOf<HomeEntity?>(null) }
    var buildingStatic by remember { mutableStateOf(false) }
    var pickedIconKey by remember { mutableStateOf("luz") }
    var pickedLabel by remember { mutableStateOf("") }
    var previewActive by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        if (installedApps.isEmpty()) {
            installedApps = withContext(Dispatchers.IO) { InstalledAppsHelper.loadLaunchableApps(context) }
            loadingApps = false
        }
    }

    fun refreshApps() {
        if (refreshingApps) return
        refreshingApps = true
        scope.launch {
            installedApps = withContext(Dispatchers.IO) {
                InstalledAppsHelper.loadLaunchableApps(context, forceRefresh = true)
            }
            loadingApps = false
            refreshingApps = false
        }
    }

    val primaryGroupLabel = if (forHome) "Início" else "Painel"
    val categories = remember(forHome) {
        listOf("Todos", "Utilidades", "Apps", primaryGroupLabel, "Dispositivos", "Rotinas")
    }

    val options = remember(entities, routines, installedApps, forHome) {
        buildList {
            if (forHome) {
                add(AddWidgetOption("Trabalho", "Atalho para modo trabalho", "Início", Icons.Rounded.WorkOutline, "home_work"))
                add(AddWidgetOption("Dispositivos", "Atalho para casa inteligente", "Início", Icons.Rounded.Home, "home_casa"))
                add(AddWidgetOption("Agenda", "Calendário e lembretes", "Início", Icons.Rounded.CalendarMonth, "home_agenda", defaultSpan = 2 to 1))
                add(AddWidgetOption("Clima", "Temperatura e previsão", "Início", Icons.Rounded.WbSunny, "home_weather", "clima", defaultSpan = 2 to 1))
                add(AddWidgetOption("Cronômetro", "Iniciar e pausar contagem", "Início", Icons.Rounded.Timer, "home_stopwatch"))
                add(AddWidgetOption("Calculadora", "Abrir calculadora rápida", "Início", Icons.Rounded.Calculate, "home_calculator"))
            } else {
                add(AddWidgetOption("Ambiente / Casa", "Visão geral e controles do cômodo", "Painel", Icons.Rounded.Home, "room", "ambiente", defaultSpan = 2 to 2))
            }
            add(AddWidgetOption("Relógio", "Hora local e data", "Painel", Icons.Rounded.Schedule, "clock", "relogio"))
            if (!forHome) {
                add(AddWidgetOption("Clima", "Temperatura e previsão", "Painel", Icons.Rounded.WbSunny, "weather", "clima"))
            }
            add(AddWidgetOption("Câmeras", "Carrossel ao vivo", "Painel", Icons.Rounded.Videocam, "camera", "cameras"))
            add(AddWidgetOption("Música", "Controle do Spotify", "Painel", Icons.Rounded.MusicNote, "music", "musica"))

            // Novos widgets de produtividade e utilidades do tablet
            add(AddWidgetOption("Recados / Post-it", "Anotações rápidas da casa", "Utilidades", Icons.AutoMirrored.Rounded.StickyNote2, "widget", "widget1", PanelWidget("postit", "default", icon = "postit"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Resumo do Redmine", "Horas do dia e tarefas abertas", "Utilidades", Icons.AutoMirrored.Rounded.Assignment, "widget", "widget1", PanelWidget("redmine_summary", "default", icon = "redmine"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Próximo evento", "Compromisso com contagem regressiva", "Utilidades", Icons.Rounded.Event, "widget", "widget1", PanelWidget("next_event", "default", icon = "event"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Lista de Lembretes / Compras", "Itens com checkbox e botão +", "Utilidades", Icons.Rounded.Checklist, "widget", "widget1", PanelWidget("reminders_list", "default", icon = "reminders"), defaultSpan = 2 to 2))
            add(AddWidgetOption("Controles do tablet", "Brilho, volume e descanso", "Utilidades", Icons.Rounded.Tune, "widget", "widget1", PanelWidget("device_controls", "default", icon = "controls"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Modo descanso", "Atalho de 1 toque para descansar", "Utilidades", Icons.Rounded.Bedtime, "widget", "widget1", PanelWidget("rest_shortcut", "default", icon = "rest"), defaultSpan = 1 to 1))
            add(AddWidgetOption("Cotações rápidas", "Dólar, Euro e Bitcoin em tempo real", "Utilidades", Icons.Rounded.CurrencyExchange, "widget", "widget1", PanelWidget("quotes", "default", icon = "quotes"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Bateria e rede", "Carga do tablet e status do Wi-Fi", "Utilidades", Icons.Rounded.BatteryStd, "widget", "widget1", PanelWidget("battery_network", "default", icon = "battery"), defaultSpan = 1 to 1))
            add(AddWidgetOption("Receitas & TudoGostoso", "Receita do dia, ingredientes e busca TudoGostoso", "Utilidades", Icons.Rounded.RestaurantMenu, "widget", "widget1", PanelWidget("recipes", "default", icon = "recipes"), defaultSpan = 2 to 2))
            add(AddWidgetOption("Timer", "Atalho direto para o Timer (abre mesmo sem a aba)", "Utilidades", Icons.Rounded.Timer, "widget", "widget1", PanelWidget("timer_shortcut", "default", icon = "timer"), defaultSpan = 1 to 1))
            add(AddWidgetOption("Foco / Pomodoro", "Ciclos 25m, 50m e 5m com play e pausa", "Utilidades", Icons.Rounded.HourglassTop, "widget", "widget1", PanelWidget("pomodoro_focus", "default", icon = "pomodoro"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Relógio Mundial", "Brasília, Lisboa, Nova York e Tóquio", "Utilidades", Icons.Rounded.Public, "widget", "widget1", PanelWidget("world_clock", "default", icon = "world_clock"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Resumo da Casa", "Luzes, clima, tomadas e fechaduras com ação rápida", "Utilidades", Icons.Rounded.Dashboard, "widget", "widget1", PanelWidget("home_summary", "default", icon = "home_summary"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Hidratação / Água", "Controle diário de copos de 250 ml (meta 2L)", "Utilidades", Icons.Rounded.WaterDrop, "widget", "widget1", PanelWidget("water_tracker", "default", icon = "water"), defaultSpan = 1 to 1))
            add(AddWidgetOption("Frase do Dia", "Citações inspiradoras com troca por toque", "Utilidades", Icons.Rounded.FormatQuote, "widget", "widget1", PanelWidget("daily_quote", "default", icon = "quote"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Cenas Rápidas", "Até 4 botões de cenas/atalhos da casa", "Dispositivos", Icons.Rounded.AutoAwesome, "widget", "widget1", PanelWidget("quick_scenes", "default", icon = "scenes"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Mini-controle de AC", "Temperatura, energia e modos do ar-condicionado", "Dispositivos", Icons.Rounded.AcUnit, "widget", "widget1", PanelWidget("climate_mini", "default", icon = "climate_mini"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Monitor de Sensores", "Até 4 sensores e consumo do Home Assistant", "Dispositivos", Icons.Rounded.Sensors, "widget", "widget1", PanelWidget("sensor_monitor", "default", icon = "sensors"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Antes de Sair", "Checklist de segurança com botão Desligar tudo", "Dispositivos", Icons.Rounded.Shield, "widget", "widget1", PanelWidget("security_checklist", "default", icon = "security"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Portão", "Abrir o portão com 1 toque", "Dispositivos", Icons.Rounded.DoorFront, "widget", "widget1", PanelWidget("gate", "default", icon = "gate"), defaultSpan = 1 to 1))
            add(AddWidgetOption("Moldura de Fotos", "Slideshow com fotos escolhidas do dispositivo", "Utilidades", Icons.Rounded.PhotoLibrary, "widget", "widget1", PanelWidget("photo_frame", "default", icon = "photos"), defaultSpan = 2 to 2))
            add(AddWidgetOption("Previsão Horas / 5 dias", "Temperatura, chuva e condições por período", "Utilidades", Icons.Rounded.WbSunny, "widget", "widget1", PanelWidget("weather_forecast", "default", icon = "forecast"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Rastreador de Hábitos", "Rotinas diárias Pedro/Paulo com sequência", "Utilidades", Icons.Rounded.TaskAlt, "widget", "widget1", PanelWidget("habit_tracker", "default", icon = "habits"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Contagem Regressiva", "Dias restantes até viagem, festa ou meta", "Utilidades", Icons.Rounded.EventAvailable, "widget", "widget1", PanelWidget("countdown", "default", icon = "countdown"), defaultSpan = 1 to 1))
            add(AddWidgetOption("Calendário Mensal", "Grade compacta com eventos e lembretes", "Utilidades", Icons.Rounded.CalendarMonth, "widget", "widget1", PanelWidget("mini_calendar", "default", icon = "calendar_mini"), defaultSpan = 2 to 2))
            add(AddWidgetOption("Ponto / Expediente", "Entrada, pausa, saída e meta do dia", "Utilidades", Icons.Rounded.WorkHistory, "widget", "widget1", PanelWidget("workday_clock", "default", icon = "workday"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Lançar Horas Redmine", "Lance +30m, +1h ou inicie foco na tarefa", "Utilidades", Icons.Rounded.Schedule, "widget", "widget1", PanelWidget("redmine_quick_log", "default", icon = "redmine_log"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Prompts Rápidos Muse", "4 perguntas favoritas direto para a Muse", "Apps", Icons.Rounded.Mic, "widget", "widget1", PanelWidget("muse_prompts", "default", icon = "muse_prompts"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Spotify Favoritos", "4 atalhos de playlists e álbuns favoritos", "Apps", Icons.Rounded.LibraryMusic, "widget", "widget1", PanelWidget("spotify_favorites", "default", icon = "spotify_fav"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Notícias (RSS)", "Manchetes de G1, Tecnoblog e InfoMoney", "Utilidades", Icons.Rounded.Newspaper, "widget", "widget1", PanelWidget("news_headlines", "default", icon = "news"), defaultSpan = 2 to 1))
            add(AddWidgetOption("QR Code do Wi-Fi", "Mostre o QR do Wi-Fi para visitas conectarem", "Utilidades", Icons.Rounded.QrCode2, "widget", "widget1", PanelWidget("wifi_qr", "default", icon = "wifi_qr"), defaultSpan = 1 to 1))
            add(AddWidgetOption("Som Ambiente", "Boutique, spa, café, chuva, natureza e lareira (streams ao vivo)", "Utilidades", Icons.Rounded.GraphicEq, "widget", "widget1", PanelWidget("ambient_noise", "default", icon = "ambient_noise"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Rádio Brasil", "Emissoras brasileiras ao vivo com busca e favoritas", "Utilidades", Icons.Rounded.Radio, "widget", "widget1", PanelWidget("brazil_radio", "default", icon = "brazil_radio"), defaultSpan = 2 to 1))
            add(
                AddWidgetOption(
                    title = "Dispositivo sem ação (simular)",
                    detail = "Ícone e nome com simulação liga/desliga; vincule depois ao editar",
                    group = "Dispositivos",
                    icon = Icons.Rounded.Widgets,
                    kind = "widget",
                    styleKey = "widget1",
                    isStaticBuilder = true,
                ),
            )

            add(AddWidgetOption("Muse", "Chat e assistente Meta Muse", "Apps", ServiceBrandIcons.Muse, "widget", "widget1", PanelWidget("muse", "chat", icon = "muse")))
            add(AddWidgetOption("Espaço do Muse", "Tela livre para a Muse exibir HTML, SVG, textos, imagens ou botões", "Apps", ServiceBrandIcons.Muse, "widget", "widget1", PanelWidget("muse_space", "default", icon = "muse_space"), defaultSpan = 2 to 2))
            add(AddWidgetOption("YouTube (atalho)", "Abrir app oficial do YouTube", "Apps", Icons.Rounded.SmartDisplay, "widget", "widget2", PanelWidget("youtube", "app", icon = "youtube")))
            add(
                AddWidgetOption(
                    title = "Grupo de apps (até 4 ícones)",
                    detail = "Junte até 4 aplicativos em um único widget",
                    group = "Apps",
                    icon = Icons.Rounded.GridView,
                    kind = "widget",
                    styleKey = "widget1",
                    isGroupBuilder = true,
                ),
            )
            installedApps.forEach { app ->
                add(
                    AddWidgetOption(
                        title = app.label,
                        detail = app.packageName,
                        group = "Apps",
                        icon = Icons.Rounded.Apps,
                        kind = "widget",
                        styleKey = "widget1",
                        widget = PanelWidget("app", app.packageName, icon = "apps", displayName = app.label),
                        appPackage = app.packageName,
                    ),
                )
            }

            entities.filter { it.domain == "light" }.sortedBy { it.name }.forEach { entity ->
                add(
                    AddWidgetOption(
                        title = "Dimmer: ${entity.name}",
                        detail = "Brilho e liga/desliga · ${entity.id}",
                        group = "Dispositivos",
                        icon = Icons.Rounded.Lightbulb,
                        kind = "widget",
                        widget = PanelWidget("light_dimmer", entity.id, icon = "luz", displayName = entity.name),
                        defaultSpan = 2 to 1,
                    ),
                )
            }

            entities.filter { it.domain in addableDeviceDomains }.sortedBy { it.name }.forEach { entity ->
                add(
                    AddWidgetOption(
                        title = entity.name,
                        detail = "${entity.domain} · ${entity.id}",
                        group = "Dispositivos",
                        icon = deviceIcon(entity),
                        kind = "widget",
                        widget = PanelWidget("entity", entity.id),
                        entityRef = entity,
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

    val filtered = remember(options, query, selectedCategory) {
        val q = query.trim()
        options.filter { opt ->
            val matchesCategory = selectedCategory == "Todos" || opt.group == selectedCategory
            val matchesQuery = q.isEmpty() ||
                opt.title.contains(q, ignoreCase = true) ||
                opt.detail.contains(q, ignoreCase = true) ||
                opt.group.contains(q, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }

    val filteredGroupApps = remember(installedApps, groupQuery) {
        val q = groupQuery.trim()
        if (q.isEmpty()) installedApps
        else installedApps.filter {
            it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        DialogStyle {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp)
                    .lumiGlassModalSurface()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (configuringEntity != null || buildingStatic) {
                    val entity = configuringEntity
                    val isStatic = buildingStatic && entity == null
                    val iconList = smartDeviceIconOptions
                    val previewBg = if (previewActive) Color.White else Color(0xFF1A2524)
                    val previewInk = if (previewActive) Color.Black else Color.White

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassModalIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Voltar",
                            onClick = {
                                configuringEntity = null
                                buildingStatic = false
                            },
                        )
                        Text(
                            text = if (isStatic) "Dispositivo sem ação" else (entity?.name ?: "Dispositivo"),
                            color = Color(0xFFF4F6F7),
                            fontFamily = UrbanistFamily,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        GlassModalIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Fechar",
                            onClick = onDismiss,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 128.dp, height = 104.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(previewBg)
                                .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                                .clickable { previewActive = !previewActive }
                                .padding(10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (pickedIconKey != "nenhum") {
                                    SmartDeviceAnimatedIcon(
                                        iconKey = pickedIconKey,
                                        active = previewActive,
                                        animateMotion = previewActive,
                                        color = previewInk,
                                        backgroundColor = previewBg,
                                        modifier = Modifier.size(38.dp),
                                    )
                                }
                                if (pickedLabel.isNotBlank()) {
                                    Text(
                                        text = pickedLabel.trim(),
                                        color = previewInk,
                                        fontFamily = UrbanistFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = pickedLabel,
                                onValueChange = { pickedLabel = it },
                                placeholder = {
                                    Text(
                                        if (isStatic) "Nome (ex.: Ventilador, Luz da Sala…)"
                                        else "Nome do dispositivo",
                                    )
                                },
                                singleLine = true,
                                colors = lumiFieldColors(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Tamanho:", color = Color.White.copy(alpha = 0.72f), fontFamily = UrbanistFamily, fontSize = 12.sp)
                                listOf(1 to 1, 2 to 1, 1 to 2, 2 to 2).forEach { size ->
                                    LumiChip("${size.first}×${size.second}", selectedSize == size) {
                                        selectedSize = size
                                    }
                                }
                                LumiChip(
                                    label = if (previewActive) "Ligado" else "Desligado",
                                    selected = previewActive,
                                ) { previewActive = !previewActive }
                            }
                        }
                    }

                    Text(
                        text = if (isStatic) "Escolha o ícone (simula liga/desliga até vincular a um dispositivo)"
                        else "Escolha o ícone (com animação da natureza do dispositivo)",
                        color = Color.White.copy(alpha = 0.80f),
                        fontFamily = UrbanistFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 98.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    ) {
                        items(iconList, key = { it.key }) { item ->
                            val selected = pickedIconKey == item.key
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) Color(0xFF416660).copy(alpha = 0.62f)
                                        else Color.White.copy(alpha = 0.08f),
                                    )
                                    .border(
                                        if (selected) 1.5.dp else 0.75.dp,
                                        if (selected) Color(0xFF80CBC4) else Color.White.copy(alpha = 0.16f),
                                        RoundedCornerShape(14.dp),
                                    )
                                    .clickable { pickedIconKey = item.key }
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    item.previewIcon,
                                    contentDescription = item.label,
                                    modifier = Modifier.size(26.dp),
                                    tint = if (selected) Color(0xFF80CBC4) else Color(0xFFF4F6F7),
                                )
                                Text(
                                    text = item.label,
                                    color = Color(0xFFF4F6F7),
                                    fontFamily = UrbanistFamily,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LumiChip("Voltar") {
                            configuringEntity = null
                            buildingStatic = false
                        }
                        LumiChip(
                            label = "Adicionar",
                            selected = true,
                        ) {
                            if (isStatic) {
                                onAdd(
                                    "widget",
                                    selectedSize.first,
                                    selectedSize.second,
                                    "widget1",
                                    PanelWidget(
                                        type = "custom_static",
                                        id = "unlinked",
                                        icon = pickedIconKey,
                                        displayName = pickedLabel.trim().takeIf { it.isNotEmpty() },
                                    ),
                                )
                            } else if (entity != null) {
                                onAdd(
                                    "widget",
                                    selectedSize.first,
                                    selectedSize.second,
                                    "widget1",
                                    PanelWidget(
                                        type = "entity",
                                        id = entity.id,
                                        icon = pickedIconKey,
                                        displayName = pickedLabel.trim().takeIf { it.isNotEmpty() } ?: entity.name,
                                    ),
                                )
                            }
                        }
                    }
                } else if (buildingGroup) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassModalIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Voltar",
                            onClick = {
                                buildingGroup = false
                                groupQuery = ""
                            },
                        )
                        Text(
                            text = "Grupo de apps (${groupSelection.size}/${InstalledAppsHelper.MAX_GROUP_APPS})",
                            color = Color(0xFFF4F6F7),
                            fontFamily = UrbanistFamily,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        GlassModalIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "Atualizar aplicativos",
                            loading = refreshingApps,
                            onClick = ::refreshApps,
                        )
                        GlassModalIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Fechar",
                            onClick = onDismiss,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Tamanho:", color = Color.White.copy(alpha = 0.72f), fontFamily = UrbanistFamily, fontSize = 12.sp)
                        listOf(1 to 1, 2 to 1, 1 to 2, 2 to 2).forEach { size ->
                            LumiChip("${size.first}×${size.second}", selectedSize == size) {
                                selectedSize = size
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("Disposição:", color = Color.White.copy(alpha = 0.72f), fontFamily = UrbanistFamily, fontSize = 12.sp)
                        LumiChip("Grade 2×2", groupLayout == "grid") { groupLayout = "grid" }
                        LumiChip("1 linha", groupLayout == "row") { groupLayout = "row" }
                    }

                    AppGroupSlotStrip(
                        selection = groupSelection,
                        onRemove = { pkg -> groupSelection = groupSelection - pkg },
                    )

                    OutlinedTextField(
                        value = groupQuery,
                        onValueChange = { groupQuery = it },
                        placeholder = { Text("Buscar aplicativo instalado…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(18.dp)) },
                        singleLine = true,
                        colors = lumiFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    when {
                        loadingApps -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text(
                                "Carregando aplicativos instalados…",
                                color = Color.White.copy(alpha = 0.72f),
                                fontFamily = UrbanistFamily,
                                fontSize = 14.sp,
                            )
                        }
                        else -> LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 220.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        ) {
                            items(filteredGroupApps, key = { it.packageName }) { app ->
                                val selected = app.packageName in groupSelection
                                val canSelectMore = groupSelection.size < InstalledAppsHelper.MAX_GROUP_APPS
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (selected) Color(0xFF416660).copy(alpha = 0.58f)
                                            else Color.White.copy(alpha = 0.08f),
                                        )
                                        .border(
                                            0.75.dp,
                                            if (selected) Color(0xFF80CBC4).copy(alpha = 0.65f)
                                            else Color.White.copy(alpha = 0.16f),
                                            RoundedCornerShape(14.dp),
                                        )
                                        .clickable(enabled = selected || canSelectMore) {
                                            groupSelection = if (selected) {
                                                groupSelection - app.packageName
                                            } else if (canSelectMore) {
                                                groupSelection + app.packageName
                                            } else {
                                                groupSelection
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    DialogAppIcon(app.packageName, size = 30.dp)
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            app.label,
                                            color = if (selected || canSelectMore) Color(0xFFF4F6F7) else Color.Gray,
                                            fontFamily = UrbanistFamily,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            app.packageName,
                                            color = Color.White.copy(alpha = 0.60f),
                                            fontFamily = UrbanistFamily,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Icon(
                                        if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        null,
                                        Modifier.size(20.dp),
                                        tint = if (selected) Color(0xFF80CBC4) else Color.White.copy(alpha = if (canSelectMore) 0.55f else 0.25f),
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LumiChip("Voltar") {
                            buildingGroup = false
                            groupQuery = ""
                        }
                        LumiChip(
                            "Adicionar grupo (${groupSelection.size})",
                            selected = groupSelection.isNotEmpty(),
                        ) {
                            if (groupSelection.isNotEmpty()) {
                                onAdd(
                                    "widget",
                                    selectedSize.first,
                                    selectedSize.second,
                                    "widget1",
                                    PanelWidget("app_group", InstalledAppsHelper.encodeAppGroup(groupSelection), layout = groupLayout),
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Widgets, null, Modifier.size(22.dp), tint = Color(0xFF80CBC4))
                        Text(
                            text = "Adicionar widget",
                            color = Color(0xFFF4F6F7),
                            fontFamily = UrbanistFamily,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.12f))
                                .padding(horizontal = 9.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "${filtered.size}",
                                color = Color.White.copy(alpha = 0.85f),
                                fontFamily = UrbanistFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        GlassModalIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "Atualizar aplicativos",
                            loading = refreshingApps,
                            onClick = ::refreshApps,
                        )
                        GlassModalIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Fechar",
                            onClick = onDismiss,
                        )
                    }

                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Buscar widget, app, dispositivo ou rotina…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(18.dp)) },
                        singleLine = true,
                        colors = lumiFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            categories.forEach { cat ->
                                LumiChip(cat, selectedCategory == cat) { selectedCategory = cat }
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Tamanho:", color = Color.White.copy(alpha = 0.72f), fontFamily = UrbanistFamily, fontSize = 12.sp)
                            listOf(1 to 1, 2 to 1, 1 to 2, 2 to 2).forEach { size ->
                                LumiChip("${size.first}×${size.second}", userPickedSize && selectedSize == size) {
                                    selectedSize = size
                                    userPickedSize = true
                                }
                            }
                        }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 260.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    ) {
                        items(filtered) { opt ->
                            val span = if (userPickedSize) selectedSize else opt.defaultSpan
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (opt.isGroupBuilder) Color(0xFF416660).copy(alpha = 0.45f)
                                        else Color.White.copy(alpha = 0.08f),
                                    )
                                    .border(
                                        0.75.dp,
                                        if (opt.isGroupBuilder) Color(0xFF80CBC4).copy(alpha = 0.50f)
                                        else Color.White.copy(alpha = 0.16f),
                                        RoundedCornerShape(16.dp),
                                    )
                                    .clickable {
                                        when {
                                            opt.isGroupBuilder -> {
                                                groupSelection = emptyList()
                                                groupQuery = ""
                                                groupLayout = "grid"
                                                buildingGroup = true
                                            }
                                            opt.isStaticBuilder -> {
                                                pickedIconKey = "luz"
                                                pickedLabel = ""
                                                previewActive = true
                                                selectedSize = 1 to 1
                                                buildingStatic = true
                                            }
                                            opt.entityRef != null -> {
                                                val ent = opt.entityRef
                                                pickedIconKey = resolveSmartDeviceIconKey("automatico", ent.domain)
                                                pickedLabel = ent.name
                                                previewActive = true
                                                selectedSize = span
                                                configuringEntity = ent
                                            }
                                            else -> {
                                                onAdd(
                                                    opt.kind,
                                                    span.first,
                                                    span.second,
                                                    opt.styleKey,
                                                    opt.widget,
                                                )
                                            }
                                        }
                                    }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (opt.appPackage != null) {
                                    DialogAppIcon(opt.appPackage, size = 34.dp)
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(Color.White.copy(alpha = 0.10f))
                                            .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(11.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(opt.icon, null, Modifier.size(21.dp), tint = Color(0xFF80CBC4))
                                    }
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = opt.title,
                                        color = Color(0xFFF4F6F7),
                                        fontFamily = UrbanistFamily,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${opt.group} · ${opt.detail}",
                                        color = Color.White.copy(alpha = 0.68f),
                                        fontFamily = UrbanistFamily,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (!opt.isGroupBuilder && !opt.isStaticBuilder && opt.entityRef == null) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(Color.White.copy(alpha = 0.10f))
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = "${span.first}×${span.second}",
                                            color = Color.White.copy(alpha = 0.85f),
                                            fontFamily = UrbanistFamily,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                                Icon(
                                    if (opt.isGroupBuilder || opt.isStaticBuilder || opt.entityRef != null) Icons.Rounded.ChevronRight else Icons.Rounded.AddCircleOutline,
                                    null,
                                    Modifier.size(20.dp),
                                    tint = Color.White.copy(alpha = 0.85f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Modal Liquid Glass para personalizar cor e opacidade de um widget específico.
 */
@Composable
internal fun WidgetStyleDialog(
    initialStyle: CardStyle,
    hasCustomStyle: Boolean,
    onDismiss: () -> Unit,
    onResetDefault: () -> Unit,
    onSave: (CardStyle) -> Unit,
    supportsBackdropToggle: Boolean = false,
    initialUseLiquidGlass: Boolean = false,
    onUseLiquidGlass: (() -> Unit)? = null,
) {
    var selectedColor by remember(initialStyle) { mutableLongStateOf(initialStyle.color) }
    var opacity by remember(initialStyle) { mutableFloatStateOf(initialStyle.opacity.coerceIn(0f, 1f)) }
    val previewStyle = CardStyle(color = selectedColor, opacity = opacity)
    val opacityPercent = (opacity * 100f).roundToInt()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        DialogStyle {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .widthIn(min = 340.dp, max = 560.dp)
                    .fillMaxWidth(0.92f)
                    .lumiGlassModalSurface()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Palette, null, Modifier.size(22.dp), tint = Color(0xFF80CBC4))
                    Text(
                        text = "Cor e opacidade do widget",
                        color = Color(0xFFF4F6F7),
                        fontFamily = UrbanistFamily,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    GlassModalIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Fechar",
                        onClick = onDismiss,
                    )
                }

                if (supportsBackdropToggle) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Estilo do fundo",
                            color = Color.White.copy(alpha = 0.85f),
                            fontFamily = UrbanistFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LumiChip(
                                label = "Liquid Glass",
                                selected = initialUseLiquidGlass && !hasCustomStyle,
                                icon = Icons.Rounded.BlurOn,
                            ) { onUseLiquidGlass?.invoke() }
                            LumiChip(
                                label = "Foto / Clima",
                                selected = !initialUseLiquidGlass && !hasCustomStyle,
                                icon = Icons.Rounded.Image,
                            ) { onResetDefault() }
                        }
                    }
                }

                // Prévia ao vivo sobre fundo médio translúcido
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF2E3A3D))
                        .padding(10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(previewStyle.background)
                            .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Widgets, null, Modifier.size(22.dp), tint = previewStyle.accent)
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Prévia do widget",
                                color = previewStyle.ink,
                                fontFamily = UrbanistFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "Opacidade $opacityPercent%",
                                color = previewStyle.ink.copy(alpha = 0.78f),
                                fontFamily = UrbanistFamily,
                                fontSize = 11.sp,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(previewStyle.insetBackground)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                "Ativo",
                                color = previewStyle.ink,
                                fontFamily = UrbanistFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                Text(
                    "Cor de fundo",
                    color = Color.White.copy(alpha = 0.85f),
                    fontFamily = UrbanistFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    cardColors.chunked(4).forEach { rowColors ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowColors.forEach { swatch ->
                                val selected = selectedColor == swatch.argb
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f))
                                        .border(
                                            if (selected) 1.5.dp else 0.75.dp,
                                            if (selected) Color(0xFF80CBC4) else Color.White.copy(alpha = 0.14f),
                                            RoundedCornerShape(12.dp),
                                        )
                                        .clickable { selectedColor = swatch.argb }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color(swatch.argb))
                                            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            Icon(
                                                Icons.Rounded.Check,
                                                null,
                                                Modifier.size(14.dp),
                                                tint = if (Color(swatch.argb).luminance() > 0.42f) Color(0xFF101918) else Color.White,
                                            )
                                        }
                                    }
                                    Text(
                                        swatch.name,
                                        color = Color(0xFFF4F6F7),
                                        fontFamily = UrbanistFamily,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            repeat(4 - rowColors.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Opacidade",
                            color = Color.White.copy(alpha = 0.85f),
                            fontFamily = UrbanistFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "$opacityPercent%",
                            color = Color(0xFF80CBC4),
                            fontFamily = UrbanistFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Slider(
                        value = opacity,
                        onValueChange = { opacity = it.coerceIn(0f, 1f) },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFF80CBC4),
                            activeTrackColor = Color(0xFF80CBC4),
                            inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                        ),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hasCustomStyle || initialUseLiquidGlass) {
                        LumiChip("Usar padrão", icon = Icons.Rounded.RestartAlt, onClick = onResetDefault)
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LumiChip("Cancelar", onClick = onDismiss)
                        LumiChip("Salvar", selected = true) {
                            onSave(CardStyle(color = selectedColor, opacity = opacity.coerceIn(0f, 1f)))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Modal Liquid Glass para criar, renomear, reordenar, excluir e restaurar abas do painel.
 */
@Composable
internal fun PanelTabsEditorDialog(
    tabs: List<LumiTabConfig>,
    onDismiss: () -> Unit,
    onUpdateTabs: (List<LumiTabConfig>) -> Unit,
    onResetDefaults: () -> Unit,
) {
    var draftTabs by remember(tabs) { mutableStateOf(tabs) }
    var newTabName by remember { mutableStateOf("") }
    var renamingId by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }

    val missingDefaults = remember(draftTabs) {
        val presentIds = draftTabs.map { it.id }.toSet()
        defaultLumiTabs.filter { it.id !in presentIds }
    }

    fun moveTab(index: Int, delta: Int) {
        val target = index + delta
        if (target !in draftTabs.indices) return
        val mutable = draftTabs.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(target, item)
        draftTabs = mutable
        onUpdateTabs(mutable)
    }

    fun deleteTab(id: String) {
        if (draftTabs.size <= 1) return
        val next = draftTabs.filterNot { it.id == id }
        draftTabs = next
        if (renamingId == id) renamingId = null
        onUpdateTabs(next)
    }

    fun commitRename(id: String) {
        val clean = renameText.trim()
        if (clean.isNotEmpty()) {
            val next = draftTabs.map { if (it.id == id) it.copy(label = clean) else it }
            draftTabs = next
            onUpdateTabs(next)
        }
        renamingId = null
    }

    fun createTab() {
        val clean = newTabName.trim()
        if (clean.isEmpty()) return
        val next = draftTabs + LumiTabConfig(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            label = clean,
            kind = "custom",
        )
        draftTabs = next
        newTabName = ""
        onUpdateTabs(next)
    }

    fun restoreDefaultTab(tab: LumiTabConfig) {
        if (draftTabs.any { it.id == tab.id }) return
        val next = draftTabs + tab
        draftTabs = next
        onUpdateTabs(next)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        DialogStyle {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .widthIn(min = 360.dp, max = 660.dp)
                    .fillMaxWidth(0.92f)
                    .heightIn(max = 680.dp)
                    .lumiGlassModalSurface()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Tab, null, Modifier.size(22.dp), tint = Color(0xFF80CBC4))
                    Text(
                        text = "Gerenciar abas",
                        color = Color(0xFFF4F6F7),
                        fontFamily = UrbanistFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    GlassModalIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Fechar",
                        onClick = onDismiss,
                    )
                }

                // Criar nova aba personalizada
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = newTabName,
                        onValueChange = { newTabName = it },
                        placeholder = { Text("Nome da nova aba (ex: Escritório, Mídia)…") },
                        singleLine = true,
                        colors = lumiFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                    LumiChip("Criar aba", selected = newTabName.isNotBlank(), icon = Icons.Rounded.Add) {
                        createTab()
                    }
                }

                // Lista de abas ativas
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    draftTabs.forEachIndexed { index, tab ->
                        val isRenaming = renamingId == tab.id
                        val kindLabel = when (tab.kind) {
                            "painel" -> "Painel principal"
                            "inicio" -> "Casa inteligente"
                            "timer" -> "Timer e Pomodoro"
                            "musica" -> "Música"
                            else -> "Aba personalizada"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (isRenaming) {
                                OutlinedTextField(
                                    value = renameText,
                                    onValueChange = { renameText = it },
                                    singleLine = true,
                                    colors = lumiFieldColors(),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f),
                                )
                                GlassModalIconButton(
                                    icon = Icons.Rounded.Check,
                                    contentDescription = "Salvar nome",
                                    onClick = { commitRename(tab.id) },
                                )
                                GlassModalIconButton(
                                    icon = Icons.Rounded.Close,
                                    contentDescription = "Cancelar",
                                    onClick = { renamingId = null },
                                )
                            } else {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        tab.label,
                                        color = Color(0xFFF4F6F7),
                                        fontFamily = UrbanistFamily,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        kindLabel,
                                        color = Color.White.copy(alpha = 0.62f),
                                        fontFamily = UrbanistFamily,
                                        fontSize = 11.sp,
                                    )
                                }
                                GlassModalIconButton(
                                    icon = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Mover para cima",
                                    onClick = { moveTab(index, -1) },
                                )
                                GlassModalIconButton(
                                    icon = Icons.Rounded.ArrowDownward,
                                    contentDescription = "Mover para baixo",
                                    onClick = { moveTab(index, +1) },
                                )
                                GlassModalIconButton(
                                    icon = Icons.Rounded.Edit,
                                    contentDescription = "Renomear aba",
                                    onClick = {
                                        renamingId = tab.id
                                        renameText = tab.label
                                    },
                                )
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = if (draftTabs.size > 1) 0.10f else 0.04f))
                                        .border(1.dp, Color.White.copy(alpha = if (draftTabs.size > 1) 0.22f else 0.08f), CircleShape)
                                        .clickable(enabled = draftTabs.size > 1) { deleteTab(tab.id) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        "Excluir aba",
                                        Modifier.size(18.dp),
                                        tint = if (draftTabs.size > 1) Color(0xFFFFB49E) else Color.White.copy(alpha = 0.30f),
                                    )
                                }
                            }
                        }
                    }

                    if (missingDefaults.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Restaurar abas removidas",
                            color = Color.White.copy(alpha = 0.72f),
                            fontFamily = UrbanistFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            missingDefaults.forEach { missing ->
                                LumiChip("+ ${missing.label}") { restoreDefaultTab(missing) }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LumiChip("Restaurar padrão", icon = Icons.Rounded.RestartAlt) {
                        draftTabs = defaultLumiTabs
                        renamingId = null
                        onResetDefaults()
                    }
                    LumiChip("Concluir", selected = true, onClick = onDismiss)
                }
            }
        }
    }
}

/**
 * Modal Liquid Glass para editar o ícone animado, texto e vínculo de dispositivo
 * (permite vincular um widget sem ação a uma entidade real do Home Assistant ou desvincular).
 */
@Composable
internal fun WidgetIconLabelEditorDialog(
    isStatic: Boolean,
    domain: String?,
    initialIcon: String,
    initialLabel: String,
    onDismiss: () -> Unit,
    onSave: (iconKey: String, label: String?, linkedEntityId: String?) -> Unit,
    initialEntityId: String? = null,
    entities: List<HomeEntity> = emptyList(),
) {
    val iconList = smartDeviceIconOptions
    var pickedIcon by remember(initialIcon, domain) {
        mutableStateOf(
            if (initialIcon == "nenhum") "luz"
            else resolveSmartDeviceIconKey(initialIcon, domain),
        )
    }
    var pickedLabel by remember(initialLabel) { mutableStateOf(initialLabel) }
    var linkedEntityId by remember(initialEntityId) { mutableStateOf(initialEntityId) }
    var entitySearch by remember { mutableStateOf("") }
    var pickingEntity by remember { mutableStateOf(false) }
    var previewActive by remember { mutableStateOf(true) }
    val previewBg = if (previewActive) Color.White else Color(0xFF1A2524)
    val previewInk = if (previewActive) Color.Black else Color.White

    val linkableEntities = remember(entities) {
        entities.filter { it.domain in addableDeviceDomains }.sortedBy { it.name }
    }
    val filteredEntities = remember(linkableEntities, entitySearch) {
        val q = entitySearch.trim()
        if (q.isEmpty()) linkableEntities
        else linkableEntities.filter {
            it.name.contains(q, ignoreCase = true) || it.id.contains(q, ignoreCase = true)
        }
    }
    val linkedEntity = remember(linkableEntities, linkedEntityId) {
        linkableEntities.firstOrNull { it.id == linkedEntityId }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        DialogStyle {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .widthIn(min = 360.dp, max = 660.dp)
                    .fillMaxWidth(0.92f)
                    .heightIn(max = 680.dp)
                    .lumiGlassModalSurface()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (pickingEntity) {
                        GlassModalIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Voltar",
                            onClick = { pickingEntity = false },
                        )
                    } else {
                        Icon(Icons.Rounded.Edit, null, Modifier.size(22.dp), tint = Color(0xFF80CBC4))
                    }
                    Text(
                        text = when {
                            pickingEntity -> "Vincular dispositivo"
                            isStatic && linkedEntityId == null -> "Editar widget (sem ação)"
                            else -> "Editar ícone e nome"
                        },
                        color = Color(0xFFF4F6F7),
                        fontFamily = UrbanistFamily,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    GlassModalIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Fechar",
                        onClick = onDismiss,
                    )
                }

                if (pickingEntity) {
                    OutlinedTextField(
                        value = entitySearch,
                        onValueChange = { entitySearch = it },
                        placeholder = { Text("Buscar dispositivo do Home Assistant…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(18.dp)) },
                        singleLine = true,
                        colors = lumiFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 220.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    ) {
                        item(key = "__unlink__") {
                            val selected = linkedEntityId == null
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) Color(0xFF416660).copy(alpha = 0.62f)
                                        else Color.White.copy(alpha = 0.08f),
                                    )
                                    .border(
                                        if (selected) 1.5.dp else 0.75.dp,
                                        if (selected) Color(0xFF80CBC4) else Color.White.copy(alpha = 0.16f),
                                        RoundedCornerShape(14.dp),
                                    )
                                    .clickable {
                                        linkedEntityId = null
                                        pickingEntity = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Rounded.LinkOff, null, Modifier.size(22.dp), tint = Color(0xFF80CBC4))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "Sem ação (simular)",
                                        color = Color(0xFFF4F6F7),
                                        fontFamily = UrbanistFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        "Simula liga/desliga localmente",
                                        color = Color.White.copy(alpha = 0.62f),
                                        fontFamily = UrbanistFamily,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                        }
                        items(filteredEntities, key = { it.id }) { ent ->
                            val selected = linkedEntityId == ent.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) Color(0xFF416660).copy(alpha = 0.62f)
                                        else Color.White.copy(alpha = 0.08f),
                                    )
                                    .border(
                                        if (selected) 1.5.dp else 0.75.dp,
                                        if (selected) Color(0xFF80CBC4) else Color.White.copy(alpha = 0.16f),
                                        RoundedCornerShape(14.dp),
                                    )
                                    .clickable {
                                        linkedEntityId = ent.id
                                        if (pickedLabel.isBlank()) pickedLabel = ent.name
                                        if (initialIcon == "automatico" || initialIcon == "nenhum") {
                                            pickedIcon = resolveSmartDeviceIconKey("automatico", ent.domain)
                                        }
                                        pickingEntity = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(deviceIcon(ent), null, Modifier.size(22.dp), tint = Color(0xFF80CBC4))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        ent.name,
                                        color = Color(0xFFF4F6F7),
                                        fontFamily = UrbanistFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${ent.domain} · ${ent.id}",
                                        color = Color.White.copy(alpha = 0.62f),
                                        fontFamily = UrbanistFamily,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        LumiChip("Voltar") { pickingEntity = false }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 118.dp, height = 94.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(previewBg)
                                .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                                .clickable { previewActive = !previewActive }
                                .padding(8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                SmartDeviceAnimatedIcon(
                                    iconKey = pickedIcon,
                                    active = previewActive,
                                    animateMotion = previewActive,
                                    color = previewInk,
                                    backgroundColor = previewBg,
                                    modifier = Modifier.size(36.dp),
                                )
                                if (pickedLabel.isNotBlank()) {
                                    Text(
                                        text = pickedLabel.trim(),
                                        color = previewInk,
                                        fontFamily = UrbanistFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = pickedLabel,
                                onValueChange = { pickedLabel = it },
                                placeholder = { Text("Nome exibido") },
                                singleLine = true,
                                colors = lumiFieldColors(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LumiChip(
                                    label = if (previewActive) "Prévia: ligado" else "Prévia: desligado",
                                    selected = previewActive,
                                ) { previewActive = !previewActive }
                                LumiChip(
                                    label = linkedEntity?.name?.let { "Vínculo: $it" } ?: "Sem ação (vincular…)",
                                    selected = linkedEntity != null,
                                    icon = if (linkedEntity != null) Icons.Rounded.Link else Icons.Rounded.LinkOff,
                                ) { pickingEntity = true }
                            }
                        }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    ) {
                        items(iconList, key = { it.key }) { item ->
                            val selected = pickedIcon == item.key
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) Color(0xFF416660).copy(alpha = 0.62f)
                                        else Color.White.copy(alpha = 0.08f),
                                    )
                                    .border(
                                        if (selected) 1.5.dp else 0.75.dp,
                                        if (selected) Color(0xFF80CBC4) else Color.White.copy(alpha = 0.16f),
                                        RoundedCornerShape(14.dp),
                                    )
                                    .clickable { pickedIcon = item.key }
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    item.previewIcon,
                                    contentDescription = item.label,
                                    modifier = Modifier.size(24.dp),
                                    tint = if (selected) Color(0xFF80CBC4) else Color(0xFFF4F6F7),
                                )
                                Text(
                                    text = item.label,
                                    color = Color(0xFFF4F6F7),
                                    fontFamily = UrbanistFamily,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    ) {
                        LumiChip("Cancelar", onClick = onDismiss)
                        LumiChip("Salvar", selected = true) {
                            onSave(pickedIcon, pickedLabel.trim().takeIf { it.isNotEmpty() }, linkedEntityId)
                        }
                    }
                }
            }
        }
    }
}
