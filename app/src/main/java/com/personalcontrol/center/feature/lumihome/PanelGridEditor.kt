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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.personalcontrol.center.core.common.InstalledAppInfo
import com.personalcontrol.center.core.common.InstalledAppsHelper
import com.personalcontrol.center.core.common.rememberAppIcon
import com.personalcontrol.center.core.design.LocalReducedMotion
import com.personalcontrol.center.core.design.ServiceBrandIcons
import com.personalcontrol.center.core.design.UrbanistFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    onCancel: () -> Unit,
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

                        // Botão "Editar" no canto superior direito (ex: editar apps do grupo)
                        if (onEditTile != null && tile.widget?.type == "app_group") {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 4.dp, y = (-4).dp)
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xE61B2322))
                                    .border(1.dp, Color(0xFF80CBC4), CircleShape)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onEditTile(tile)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Edit, "Editar apps do grupo", Modifier.size(15.dp), tint = Color.White)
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
internal fun AppGroupEditorDialog(
    initialPackages: List<String>,
    initialLayout: String? = null,
    onDismiss: () -> Unit,
    onSave: (List<String>, String) -> Unit,
) {
    val context = LocalContext.current
    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var loadingApps by remember { mutableStateOf(true) }
    var groupQuery by remember { mutableStateOf("") }
    var groupLayout by remember(initialLayout) { mutableStateOf(if (initialLayout == "row") "row" else "grid") }
    var groupSelection by remember(initialPackages) {
        mutableStateOf(initialPackages.distinct().take(InstalledAppsHelper.MAX_GROUP_APPS))
    }

    LaunchedEffect(Unit) {
        installedApps = withContext(Dispatchers.IO) { InstalledAppsHelper.loadLaunchableApps(context) }
        loadingApps = false
    }

    val filteredGroupApps = remember(installedApps, groupQuery) {
        val q = groupQuery.trim()
        if (q.isEmpty()) installedApps
        else installedApps.filter {
            it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
        }
    }

    LumiAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar apps (${groupSelection.size}/${InstalledAppsHelper.MAX_GROUP_APPS})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Disposição:", color = Color.LightGray, fontSize = 12.sp)
                    LumiChip("Grade 2×2", groupLayout == "grid") { groupLayout = "grid" }
                    LumiChip("1 linha", groupLayout == "row") { groupLayout = "row" }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(InstalledAppsHelper.MAX_GROUP_APPS) { slotIndex ->
                        val pkg = groupSelection.getOrNull(slotIndex)
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = if (pkg != null) 0.14f else 0.05f))
                                .border(
                                    1.dp,
                                    if (pkg != null) Color(0xFF80CBC4) else Color.White.copy(alpha = 0.2f),
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable(enabled = pkg != null) {
                                    if (pkg != null) groupSelection = groupSelection - pkg
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (pkg != null) {
                                DialogAppIcon(pkg, size = 30.dp)
                            } else {
                                Text("${slotIndex + 1}", color = Color.White.copy(alpha = 0.35f), fontSize = 12.sp)
                            }
                        }
                    }
                    Text(
                        "Toque para remover",
                        color = Color.LightGray,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }

                OutlinedTextField(
                    value = groupQuery,
                    onValueChange = { groupQuery = it },
                    label = { Text("Buscar aplicativo instalado") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (loadingApps) {
                        item {
                            Text(
                                "Carregando aplicativos instalados…",
                                color = Color.LightGray,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(8.dp),
                            )
                        }
                    }
                    items(filteredGroupApps, key = { it.packageName }) { app ->
                        val selected = app.packageName in groupSelection
                        val canSelectMore = groupSelection.size < InstalledAppsHelper.MAX_GROUP_APPS
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) Color(0xFF416660).copy(alpha = 0.55f)
                                    else Color.White.copy(alpha = 0.06f),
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
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            DialogAppIcon(app.packageName, size = 24.dp)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    app.label,
                                    color = if (selected || canSelectMore) Color.White else Color.Gray,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    app.packageName,
                                    color = Color.LightGray,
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
        },
        dismissButton = {
            LumiChip("Cancelar", onClick = onDismiss)
        },
        confirmButton = {
            LumiChip(
                "Salvar",
                selected = groupSelection.isNotEmpty(),
            ) {
                if (groupSelection.isNotEmpty()) {
                    onSave(groupSelection, groupLayout)
                }
            }
        },
    )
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
    var query by remember { mutableStateOf("") }
    var selectedSize by remember { mutableStateOf(1 to 1) }
    var userPickedSize by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf("Todos") }
    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var loadingApps by remember { mutableStateOf(true) }

    var buildingGroup by remember { mutableStateOf(false) }
    var groupQuery by remember { mutableStateOf("") }
    var groupLayout by remember { mutableStateOf("grid") }
    var groupSelection by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(Unit) {
        installedApps = withContext(Dispatchers.IO) { InstalledAppsHelper.loadLaunchableApps(context) }
        loadingApps = false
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
            add(AddWidgetOption("Recados / Post-it", "Anotações rápidas da casa", "Utilidades", Icons.Rounded.StickyNote2, "widget", "widget1", PanelWidget("postit", "default", icon = "postit"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Resumo do Redmine", "Horas do dia e tarefas abertas", "Utilidades", Icons.Rounded.Assignment, "widget", "widget1", PanelWidget("redmine_summary", "default", icon = "redmine"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Próximo evento", "Compromisso com contagem regressiva", "Utilidades", Icons.Rounded.Event, "widget", "widget1", PanelWidget("next_event", "default", icon = "event"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Lista de Lembretes / Compras", "Itens com checkbox e botão +", "Utilidades", Icons.Rounded.Checklist, "widget", "widget1", PanelWidget("reminders_list", "default", icon = "reminders"), defaultSpan = 2 to 2))
            add(AddWidgetOption("Controles do tablet", "Brilho, volume e descanso", "Utilidades", Icons.Rounded.Tune, "widget", "widget1", PanelWidget("device_controls", "default", icon = "controls"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Modo descanso", "Atalho de 1 toque para descansar", "Utilidades", Icons.Rounded.Bedtime, "widget", "widget1", PanelWidget("rest_shortcut", "default", icon = "rest"), defaultSpan = 1 to 1))
            add(AddWidgetOption("Cotações rápidas", "Dólar, Euro e Bitcoin em tempo real", "Utilidades", Icons.Rounded.CurrencyExchange, "widget", "widget1", PanelWidget("quotes", "default", icon = "quotes"), defaultSpan = 2 to 1))
            add(AddWidgetOption("Bateria e rede", "Carga do tablet e status do Wi-Fi", "Utilidades", Icons.Rounded.BatteryStd, "widget", "widget1", PanelWidget("battery_network", "default", icon = "battery"), defaultSpan = 1 to 1))
            add(AddWidgetOption("Receitas & TudoGostoso", "Receita do dia, ingredientes e busca TudoGostoso", "Utilidades", Icons.Rounded.RestaurantMenu, "widget", "widget1", PanelWidget("recipes", "default", icon = "recipes"), defaultSpan = 2 to 2))

            add(AddWidgetOption("Muse", "Chat e assistente Meta Muse", "Apps", ServiceBrandIcons.Muse, "widget", "widget1", PanelWidget("muse", "chat", icon = "muse")))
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

    if (buildingGroup) {
        LumiAlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Grupo de apps (${groupSelection.size}/${InstalledAppsHelper.MAX_GROUP_APPS})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Tamanho:", color = Color.LightGray, fontSize = 12.sp)
                        listOf(1 to 1, 2 to 1, 1 to 2, 2 to 2).forEach { size ->
                            LumiChip("${size.first}×${size.second}", selectedSize == size) {
                                selectedSize = size
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Disposição:", color = Color.LightGray, fontSize = 12.sp)
                        LumiChip("Grade 2×2", groupLayout == "grid") { groupLayout = "grid" }
                        LumiChip("1 linha", groupLayout == "row") { groupLayout = "row" }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(InstalledAppsHelper.MAX_GROUP_APPS) { slotIndex ->
                            val pkg = groupSelection.getOrNull(slotIndex)
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = if (pkg != null) 0.14f else 0.05f))
                                    .border(
                                        1.dp,
                                        if (pkg != null) Color(0xFF80CBC4) else Color.White.copy(alpha = 0.2f),
                                        RoundedCornerShape(10.dp),
                                    )
                                    .clickable(enabled = pkg != null) {
                                        if (pkg != null) groupSelection = groupSelection - pkg
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (pkg != null) {
                                    DialogAppIcon(pkg, size = 30.dp)
                                } else {
                                    Text("${slotIndex + 1}", color = Color.White.copy(alpha = 0.35f), fontSize = 12.sp)
                                }
                            }
                        }
                        Text(
                            "Toque para remover",
                            color = Color.LightGray,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }

                    OutlinedTextField(
                        value = groupQuery,
                        onValueChange = { groupQuery = it },
                        label = { Text("Buscar aplicativo instalado") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 170.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (loadingApps) {
                            item {
                                Text(
                                    "Carregando aplicativos instalados…",
                                    color = Color.LightGray,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(8.dp),
                                )
                            }
                        }
                        items(filteredGroupApps, key = { it.packageName }) { app ->
                            val selected = app.packageName in groupSelection
                            val canSelectMore = groupSelection.size < InstalledAppsHelper.MAX_GROUP_APPS
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) Color(0xFF416660).copy(alpha = 0.55f)
                                        else Color.White.copy(alpha = 0.06f),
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
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                DialogAppIcon(app.packageName, size = 24.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        app.label,
                                        color = if (selected || canSelectMore) Color.White else Color.Gray,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        app.packageName,
                                        color = Color.LightGray,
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
            },
            dismissButton = {
                LumiChip("Voltar") {
                    buildingGroup = false
                    groupQuery = ""
                }
            },
            confirmButton = {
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
            },
        )
        return
    }

    LumiAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adicionar widget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Tamanho:", color = Color.LightGray, fontSize = 12.sp)
                    listOf(1 to 1, 2 to 1, 1 to 2, 2 to 2).forEach { size ->
                        LumiChip("${size.first}×${size.second}", userPickedSize && selectedSize == size) {
                            selectedSize = size
                            userPickedSize = true
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    categories.forEach { cat ->
                        LumiChip(cat, selectedCategory == cat) { selectedCategory = cat }
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Buscar widget, app, dispositivo ou rotina") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 175.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(filtered) { opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (opt.isGroupBuilder) Color(0xFF416660).copy(alpha = 0.45f)
                                    else Color.White.copy(alpha = 0.06f),
                                )
                                .clickable {
                                    if (opt.isGroupBuilder) {
                                        groupSelection = emptyList()
                                        groupQuery = ""
                                        groupLayout = "grid"
                                        buildingGroup = true
                                    } else {
                                        val span = if (userPickedSize) selectedSize else opt.defaultSpan
                                        onAdd(
                                            opt.kind,
                                            span.first,
                                            span.second,
                                            opt.styleKey,
                                            opt.widget,
                                        )
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (opt.appPackage != null) {
                                DialogAppIcon(opt.appPackage, size = 24.dp)
                            } else {
                                Icon(opt.icon, null, Modifier.size(22.dp), tint = Color(0xFF80CBC4))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    opt.title,
                                    color = Color.White,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${opt.group} · ${opt.detail}",
                                    color = Color.LightGray,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                if (opt.isGroupBuilder) Icons.Rounded.ChevronRight else Icons.Rounded.AddCircleOutline,
                                null,
                                Modifier.size(18.dp),
                                tint = Color.White.copy(alpha = 0.8f),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { LumiChip("Fechar") { onDismiss() } },
    )
}
