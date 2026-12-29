package com.personalcontrol.center.feature.lumihome

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personalcontrol.center.core.common.InstalledAppInfo
import com.personalcontrol.center.core.common.InstalledAppsHelper
import com.personalcontrol.center.core.common.rememberAppIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import com.personalcontrol.center.integrations.weather.WeatherConditionKind
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.Text
import com.personalcontrol.center.core.design.LocalAnimationsEnabled
import com.personalcontrol.center.core.design.UrbanistFamily
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.R
import com.personalcontrol.center.integrations.weather.WeatherSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val glass = Color(0xFF101918)
private val edge = Color.White.copy(alpha = .25f)
private val localeBr = Locale.forLanguageTag("pt-BR")
private val cardShape = RoundedCornerShape(18.dp)
private val pill = RoundedCornerShape(50)

@Composable
fun LumiHomeScreen(
    viewModel: LumiHomeViewModel,
    onModule: (String) -> Unit,
    onWork: () -> Unit,
    onEditingChanged: (Boolean) -> Unit = {},
) {
    LiveHome(viewModel)
    val config by viewModel.config.collectAsStateWithLifecycle()
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val weather by viewModel.weather.collectAsStateWithLifecycle()
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    var editing by rememberSaveable { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingGroupTile by remember { mutableStateOf<PanelGridTile?>(null) }
    var layoutBeforeEdit by remember { mutableStateOf<List<PanelGridTile>?>(null) }
    var hasEditSnapshot by remember { mutableStateOf(false) }

    fun startEditing() {
        layoutBeforeEdit = config.homeLayout
        hasEditSnapshot = true
        editing = true
    }

    fun cancelEditing() {
        if (hasEditSnapshot) viewModel.updateConfig { it.copy(homeLayout = layoutBeforeEdit) }
        hasEditSnapshot = false
        showAddDialog = false
        editingGroupTile = null
        editing = false
        viewModel.notify("Edição cancelada.")
    }

    fun finishEditing() {
        hasEditSnapshot = false
        editing = false
    }

    LaunchedEffect(editing) { onEditingChanged(editing) }
    DisposableEffect(Unit) { onDispose { onEditingChanged(false) } }
    BackHandler(enabled = editing) { finishEditing() }

    val layoutTiles = remember(config.homeLayout) {
        config.homeLayout ?: PanelGridLogic.defaultHomeLayout()
    }
    val cameras = remember(connection.entities, viewModel) {
        val homeCameras = connection.entities.filter { it.domain == "camera" }.sortedBy { it.name }
            .map { PanelCameraSource(it.id, it.name, entity = it) }
        val tapo = viewModel.tapoCameras().map { PanelCameraSource("tapo:" + it.host, it.name, tapo = it) }
        homeCameras + tapo
    }

    fun saveLayout(next: List<PanelGridTile>) {
        viewModel.updateConfig { it.copy(homeLayout = next) }
    }

    @Composable
    fun RenderHomeTile(tile: PanelGridTile, modifier: Modifier) {
        val styleKey = tile.styleKey ?: when (tile.kind) {
            "home_weather", "weather" -> "clima"
            "clock" -> "relogio"
            "camera" -> "cameras"
            "music" -> "musica"
            else -> "widget1"
        }
        when (tile.kind) {
            "home_work" -> ImageTile(R.drawable.lumi_home_work, "Trabalho", Icons.Rounded.WorkOutline, modifier, onWork, accent = true)
            "home_casa" -> ImageTile(R.drawable.lumi_home_casa, "Dispositivos", Icons.Rounded.Home, modifier, { onModule("casa") })
            "home_agenda" -> LumiAgendaPreview(snapshot, modifier, viewModel::createReminder) { onModule("agenda") }
            "home_weather", "weather" -> StyledCard(config, styleKey) {
                WeatherTile(weather, "clima" !in config.panelCardOverrides, modifier) { onModule("clima") }
            }
            "home_stopwatch" -> StopwatchTile(viewModel.tools, modifier)
            "home_calculator" -> CalculatorTile(modifier) { onModule("calculadora") }
            "clock" -> StyledCard(config, styleKey) { ClockCard(modifier) }
            "camera" -> PanelCameraCarousel(cameras, viewModel, modifier) { onModule("cameras") }
            "music" -> StyledCard(config, styleKey) {
                PanelMusic(snapshot.spotify, viewModel, modifier) { onModule("musica") }
            }
            else -> StyledCard(config, styleKey) {
                PanelWidgetSlot(
                    widget = tile.widget,
                    entities = connection.entities,
                    vm = viewModel,
                    modifier = modifier,
                    openSettings = { onModule("config:widgets") },
                    onOpenModule = onModule,
                )
            }
        }
    }

    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(12.dp)) {
            val wide = maxWidth >= 600.dp && maxHeight >= 260.dp
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (editing) {
                    PanelEditTopBar(
                        freeCells = PanelGridLogic.freeCells(layoutTiles, PanelGridLogic.HOME_COLS, PanelGridLogic.HOME_ROWS),
                        onAdd = { showAddDialog = true },
                        onReset = {
                            viewModel.updateConfig { it.copy(homeLayout = null) }
                            viewModel.notify("Layout restaurado para o padrão.")
                        },
                        onCancel = { cancelEditing() },
                        onDone = { finishEditing() },
                    )
                } else {
                    LumiMainHeader(
                        selectedTab = "inicio",
                        vm = viewModel,
                        onPanel = { onModule("painel") },
                        onHome = {},
                        onTimer = { onModule("timer") },
                        onMusic = { onModule("musica") },
                        onWeather = { onModule("clima") },
                        onSettings = { onModule("config") },
                        onEdit = { startEditing() },
                        trailingPrefix = { MuseAction { onModule("muse") } },
                    )
                }
                if (wide) {
                    PanelEditableGrid(
                        tiles = layoutTiles,
                        editing = editing,
                        cols = PanelGridLogic.HOME_COLS,
                        rows = PanelGridLogic.HOME_ROWS,
                        cornerRadius = 18.dp,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        onMove = { uid, col, row ->
                            val next = PanelGridLogic.moveTile(
                                tiles = layoutTiles,
                                uid = uid,
                                targetCol = col,
                                targetRow = row,
                                cols = PanelGridLogic.HOME_COLS,
                                rows = PanelGridLogic.HOME_ROWS,
                            )
                            if (next != layoutTiles) {
                                saveLayout(next)
                            } else {
                                viewModel.notify("Sem espaço para mover esse widget aí.")
                            }
                        },
                        onResize = { uid, cSpan, rSpan ->
                            val next = PanelGridLogic.resizeTile(
                                tiles = layoutTiles,
                                uid = uid,
                                newColSpan = cSpan,
                                newRowSpan = rSpan,
                                cols = PanelGridLogic.HOME_COLS,
                                rows = PanelGridLogic.HOME_ROWS,
                            )
                            if (next != null) {
                                saveLayout(next)
                            } else {
                                viewModel.notify("Sem espaço para aumentar para ${cSpan}×${rSpan}.")
                            }
                        },
                        onCycleResize = { uid ->
                            val next = PanelGridLogic.cycleResizeTile(
                                tiles = layoutTiles,
                                uid = uid,
                                cols = PanelGridLogic.HOME_COLS,
                                rows = PanelGridLogic.HOME_ROWS,
                            )
                            if (next != null) {
                                saveLayout(next)
                            } else {
                                viewModel.notify("Sem espaço livre para redimensionar este widget.")
                            }
                        },
                        onRemove = { uid ->
                            saveLayout(PanelGridLogic.removeTile(layoutTiles, uid))
                        },
                        onEditTile = { editingGroupTile = it },
                        tileContent = { tile, tileModifier -> RenderHomeTile(tile, tileModifier) },
                    )
                } else {
                    val ordered = remember(layoutTiles) {
                        layoutTiles.sortedWith(compareBy({ it.row }, { it.col }))
                    }
                    Column(
                        Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ordered.forEach { tile ->
                            val tileHeight = when {
                                tile.kind == "home_agenda" -> (100 * tile.rowSpan).dp.coerceAtLeast(140.dp)
                                tile.kind == "home_weather" || tile.kind == "weather" -> (72 * tile.rowSpan).dp.coerceAtLeast(100.dp)
                                else -> (68 * tile.rowSpan).dp.coerceAtLeast(96.dp)
                            }
                            Box(Modifier.fillMaxWidth().height(tileHeight)) {
                                RenderHomeTile(tile, Modifier.fillMaxSize())
                                if (editing) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(4.dp)
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xE6343838))
                                            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                            .clickable { saveLayout(PanelGridLogic.removeTile(layoutTiles, tile.uid)) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Remove, "Remover widget", Modifier.size(16.dp), tint = Color.White)
                                    }
                                    if (tile.widget?.type == "app_group") {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xE61B2322))
                                                .border(1.dp, Color(0xFF80CBC4), CircleShape)
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    editingGroupTile = tile
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Rounded.Edit, "Editar apps do grupo", Modifier.size(15.dp), tint = Color.White)
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(4.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xE61B2322))
                                            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                            .clickable {
                                                val next = PanelGridLogic.cycleResizeTile(
                                                    tiles = layoutTiles,
                                                    uid = tile.uid,
                                                    cols = PanelGridLogic.HOME_COLS,
                                                    rows = PanelGridLogic.HOME_ROWS,
                                                )
                                                if (next != null) saveLayout(next)
                                                else viewModel.notify("Sem espaço livre para redimensionar.")
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    ) {
                                        LumiLabel("${tile.colSpan}×${tile.rowSpan}", 11, Color.White, true)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (showAddDialog) {
            PanelAddWidgetDialog(
                entities = connection.entities,
                routines = routines,
                forHome = true,
                onDismiss = { showAddDialog = false },
                onAdd = { kind, colSpan, rowSpan, styleKey, widget ->
                    val updated = PanelGridLogic.addTile(
                        tiles = layoutTiles,
                        kind = kind,
                        colSpan = colSpan,
                        rowSpan = rowSpan,
                        styleKey = styleKey,
                        widget = widget,
                        cols = PanelGridLogic.HOME_COLS,
                        rows = PanelGridLogic.HOME_ROWS,
                    )
                    if (updated != null) {
                        saveLayout(updated)
                        showAddDialog = false
                    } else {
                        viewModel.notify("Sem espaço livre na tela Início. Remova ou reduza um widget primeiro.")
                    }
                },
            )
        }
        editingGroupTile?.let { target ->
            AppGroupEditorDialog(
                initialPackages = InstalledAppsHelper.parseAppGroup(target.widget?.id.orEmpty()),
                initialLayout = target.widget?.layout,
                onDismiss = { editingGroupTile = null },
                onSave = { packages, layout ->
                    val encoded = InstalledAppsHelper.encodeAppGroup(packages)
                    val next = layoutTiles.map { t ->
                        if (t.uid == target.uid && t.widget != null) {
                            t.copy(widget = t.widget.copy(id = encoded, layout = layout))
                        } else t
                    }
                    saveLayout(next)
                    editingGroupTile = null
                    viewModel.notify("Apps do grupo atualizados.")
                },
            )
        }
        message?.let {
            LumiToast(it, Modifier.align(Alignment.BottomCenter)) { viewModel.clearMessage() }
        }
    }
}

@Composable
private fun InstalledAppsDrawerDialog(
    vm: LumiHomeViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { InstalledAppsHelper.loadLaunchableApps(context) }
        loading = false
    }

    val filtered = remember(apps, query) {
        val q = query.trim()
        if (q.isEmpty()) apps
        else apps.filter {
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
                    .padding(20.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF101918).copy(alpha = 0.90f))
                    .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(24.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Apps, null, Modifier.size(22.dp), tint = Color(0xFFF4F6F7))
                    Text(
                        text = "Aplicativos",
                        color = Color(0xFFF4F6F7),
                        fontFamily = UrbanistFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (!loading) {
                        Box(
                            modifier = Modifier
                                .clip(pill)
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
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Close, "Fechar", Modifier.size(18.dp), tint = Color(0xFFF4F6F7))
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar aplicativo…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(18.dp)) },
                    singleLine = true,
                    colors = lumiFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                when {
                    loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text("Carregando aplicativos instalados…", color = Color.White.copy(alpha = 0.72f), fontFamily = UrbanistFamily, fontSize = 14.sp)
                    }
                    filtered.isEmpty() -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text("Nenhum aplicativo encontrado.", color = Color.White.copy(alpha = 0.72f), fontFamily = UrbanistFamily, fontSize = 14.sp)
                    }
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 104.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    ) {
                        items(filtered, key = { it.packageName }) { app ->
                            val icon = rememberAppIcon(app.packageName)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                                    .clickable {
                                        if (!InstalledAppsHelper.launchApp(context, app.packageName)) {
                                            vm.notify("Não foi possível abrir ${app.label}")
                                        }
                                        onDismiss()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (icon != null) {
                                    Image(
                                        bitmap = icon,
                                        contentDescription = app.label,
                                        modifier = Modifier.size(50.dp).clip(RoundedCornerShape(12.dp)),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.White.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Apps, app.label, Modifier.size(26.dp), tint = Color(0xFFF4F6F7))
                                    }
                                }
                                Text(
                                    text = app.label,
                                    color = Color(0xFFF4F6F7),
                                    fontFamily = UrbanistFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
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
 * Native HorizontalPager hosting the 4 main tabs (Início, Casa, Timer, Música)
 * so horizontal swiping works smoothly from anywhere on screen at 60fps.
 */
@Composable
internal fun LumiPrimaryPagerScreen(
    vm: LumiHomeViewModel,
    targetPage: Int,
    pageRequestNonce: Int,
    onPageSettled: (Int) -> Unit,
    onModule: (String) -> Unit,
    onWork: () -> Unit,
) {
    val pagerState = rememberPagerState(
        initialPage = targetPage.coerceIn(0, 3),
        pageCount = { 4 },
    )
    val scope = rememberCoroutineScope()
    var panelEditing by remember { mutableStateOf(false) }
    var homeEditing by remember { mutableStateOf(false) }
    val editingActive = (pagerState.currentPage == 0 && panelEditing) ||
        (pagerState.currentPage == 1 && homeEditing)

    LaunchedEffect(pageRequestNonce) {
        if (pageRequestNonce > 0) {
            val dest = targetPage.coerceIn(0, 3)
            if (pagerState.currentPage != dest) {
                pagerState.animateScrollToPage(
                    page = dest,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
                )
            }
        }
    }
    LaunchedEffect(pagerState.settledPage) {
        onPageSettled(pagerState.settledPage)
    }

    fun scrollToPage(page: Int) {
        scope.launch {
            pagerState.animateScrollToPage(
                page = page.coerceIn(0, 3),
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
            )
        }
    }

    fun handleModule(module: String) {
        when (module) {
            "painel" -> scrollToPage(0)
            "timer" -> scrollToPage(2)
            "musica" -> scrollToPage(3)
            else -> onModule(module)
        }
    }

    HorizontalPager(
        state = pagerState,
        userScrollEnabled = !editingActive,
        beyondViewportPageCount = 1,
        pageSpacing = 12.dp,
        modifier = Modifier.fillMaxSize(),
    ) { page ->
        val pageOffset = abs((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scale = 1f - pageOffset * 0.025f
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - pageOffset * 0.16f
                },
        ) {
            when (page) {
                0 -> LumiCenterPanel(
                    vm = vm,
                    onModule = ::handleModule,
                    onHome = { scrollToPage(1) },
                    onEditingChanged = { panelEditing = it },
                )
                1 -> LumiHomeScreen(
                    viewModel = vm,
                    onModule = ::handleModule,
                    onWork = onWork,
                    onEditingChanged = { homeEditing = it },
                )
                2 -> LumiTimerScreen(
                    vm = vm,
                    onHome = { scrollToPage(1) },
                    onModule = ::handleModule,
                )
                else -> LumiMusicScreen(
                    vm = vm,
                    onHome = { scrollToPage(1) },
                    onModule = ::handleModule,
                )
            }
        }
    }
}

@Composable
internal fun HomeClockPill() {
    val now = currentTime()
    val time = remember(now) { SimpleDateFormat("HH:mm", localeBr).format(Date(now)) }
    Row(Modifier.clip(pill).background(LumiSurface).border(1.dp, edge, pill)
        .height(36.dp).padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(Icons.Rounded.Schedule, "Hora local", Modifier.size(15.dp), tint = LumiText)
        LumiLabel(time, 13, LumiText, true)
    }
}

@Composable
internal fun HomeTabs(selected: String, onPanel: () -> Unit, onTimer: () -> Unit, onMusic: () -> Unit, onHome: () -> Unit = {}) {
    val animations = LocalAnimationsEnabled.current
    val style = LocalCardStyle.current
    Row(
        Modifier.height(42.dp).clip(pill).background(LumiSurface)
            .border(1.dp, edge, pill).padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        listOf(
            Triple("painel", "Início", onPanel),
            Triple("inicio", "Casa", onHome),
            Triple("timer", "Timer", onTimer),
            Triple("musica", "Música", onMusic),
        ).forEach { (id, label, action) ->
            val selectedTab = selected == id
            val background by animateColorAsState(
                if (selectedTab) style.ink.copy(alpha = 0.16f) else style.ink.copy(alpha = 0f),
                tween(if (animations) 160 else 0),
                label = "Fundo da aba",
            )
            val borderColor by animateColorAsState(
                if (selectedTab) style.ink.copy(alpha = 0.55f) else Color.Transparent,
                tween(if (animations) 160 else 0),
                label = "Borda da aba",
            )
            val foreground by animateColorAsState(
                if (selectedTab) style.ink else style.ink.copy(alpha = 0.75f),
                tween(if (animations) 160 else 0),
                label = "Texto da aba",
            )
            Box(
                Modifier.widthIn(min = 60.dp).fillMaxHeight().clip(pill)
                    .background(background)
                    .border(1.dp, borderColor, pill)
                    .clickable(onClick = action)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = foreground,
                    fontFamily = UrbanistFamily,
                    fontSize = 12.sp,
                    fontWeight = if (selectedTab) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun LumiMainHeader(
    selectedTab: String,
    vm: LumiHomeViewModel,
    onPanel: () -> Unit,
    onHome: () -> Unit,
    onTimer: () -> Unit,
    onMusic: () -> Unit,
    onWeather: () -> Unit,
    onSettings: () -> Unit,
    onEdit: (() -> Unit)? = null,
    trailingPrefix: (@Composable () -> Unit)? = null,
) {
    val config by vm.config.collectAsStateWithLifecycle()
    val connection by vm.connection.collectAsStateWithLifecycle()
    val weather by vm.weather.collectAsStateWithLifecycle()
    val profilePhoto by vm.profilePhoto.collectAsStateWithLifecycle()
    val style = LocalCardStyle.current
    val haptic = LocalHapticFeedback.current
    val now = currentTime()

    val timeText = remember(now) { SimpleDateFormat("HH:mm", localeBr).format(Date(now)) }
    val dateText = remember(now) {
        SimpleDateFormat("EEE, d 'de' MMM", localeBr).format(Date(now))
            .replaceFirstChar { it.uppercase() }
    }

    val activeCount = remember(connection.entities) {
        connection.entities.count { entity ->
            when (entity.domain) {
                "light", "switch", "fan", "media_player" -> entity.on
                "climate" -> entity.climateOn
                else -> false
            }
        }
    }
    val unlockedCount = remember(connection.entities) {
        connection.entities.count { it.domain == "lock" && it.state == "unlocked" }
    }
    val statusSubtitle = remember(activeCount, unlockedCount) {
        val activeLabel = when (activeCount) {
            0 -> "Nenhum ativo"
            1 -> "1 dispositivo ativo"
            else -> "$activeCount dispositivos ativos"
        }
        val securityLabel = when (unlockedCount) {
            0 -> "Tudo seguro"
            1 -> "1 fechadura aberta"
            else -> "$unlockedCount fechaduras abertas"
        }
        "$activeLabel · $securityLabel"
    }
    val homeTitle = config.homeTitle.ifBlank { "Minha Casa" }

    @Composable
    fun LeftSection(modifier: Modifier = Modifier) {
        var menuExpanded by remember { mutableStateOf(false) }
        var showAppsDrawer by remember { mutableStateOf(false) }
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (menuExpanded) style.ink.copy(alpha = 0.22f) else LumiSurface)
                        .border(1.dp, if (menuExpanded) style.ink.copy(alpha = 0.55f) else edge, CircleShape)
                        .clickable { menuExpanded = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Menu, "Menu", Modifier.size(19.dp), tint = LumiText)
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    offset = DpOffset(0.dp, 8.dp),
                    shape = RoundedCornerShape(18.dp),
                    containerColor = Color(0xFF101918).copy(alpha = 0.86f),
                    tonalElevation = 0.dp,
                    shadowElevation = 12.dp,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                ) {
                    if (onEdit != null) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Editar widgets",
                                    color = Color(0xFFF4F6F7),
                                    fontFamily = UrbanistFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp), tint = style.accent)
                            },
                            onClick = {
                                menuExpanded = false
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onEdit()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Apps",
                                color = Color(0xFFF4F6F7),
                                fontFamily = UrbanistFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Apps, null, Modifier.size(18.dp), tint = Color(0xFFF4F6F7))
                        },
                        onClick = {
                            menuExpanded = false
                            showAppsDrawer = true
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Configurações",
                                color = Color(0xFFF4F6F7),
                                fontFamily = UrbanistFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Settings, null, Modifier.size(18.dp), tint = Color(0xFFF4F6F7))
                        },
                        onClick = {
                            menuExpanded = false
                            onSettings()
                        },
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Text(
                    text = homeTitle,
                    color = LumiText,
                    fontFamily = UrbanistFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = statusSubtitle,
                    color = LumiText.copy(alpha = 0.72f),
                    fontFamily = UrbanistFamily,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (showAppsDrawer) {
            InstalledAppsDrawerDialog(
                vm = vm,
                onDismiss = { showAppsDrawer = false },
            )
        }
    }

    @Composable
    fun RightSection(showDate: Boolean, modifier: Modifier = Modifier) {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            trailingPrefix?.invoke()
            Row(
                modifier = Modifier
                    .height(42.dp)
                    .clip(pill)
                    .background(LumiSurface)
                    .border(1.dp, edge, pill)
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Row(
                    modifier = Modifier.clickable(onClick = onWeather),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(weatherIcon(weather), "Clima", Modifier.size(18.dp), tint = style.accent)
                    Text(
                        text = weather?.let { "${it.tempC}°" } ?: "—",
                        color = LumiText,
                        fontFamily = UrbanistFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
                if (showDate) {
                    Text("·", color = LumiMuted, fontFamily = UrbanistFamily, fontSize = 12.sp)
                    Text(
                        text = dateText,
                        color = LumiText.copy(alpha = 0.85f),
                        fontFamily = UrbanistFamily,
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                }
                Text(
                    text = timeText,
                    color = LumiText,
                    fontFamily = UrbanistFamily,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                val avatarClick = if (onEdit != null) {
                    Modifier.combinedClickable(
                        onClick = onSettings,
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onEdit()
                        },
                    )
                } else {
                    Modifier.clickable(onClick = onSettings)
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(LumiText.copy(alpha = 0.14f))
                        .border(1.dp, LumiText.copy(alpha = 0.45f), CircleShape)
                        .then(avatarClick),
                    contentAlignment = Alignment.Center,
                ) {
                    val photo = profilePhoto
                    if (photo != null) {
                        Image(
                            bitmap = photo,
                            contentDescription = "Configurações",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Icon(Icons.Rounded.Person, "Configurações", Modifier.size(20.dp), tint = LumiText)
                    }
                }
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val totalWidth = maxWidth
        if (totalWidth >= 760.dp) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                LeftSection(Modifier.align(Alignment.CenterStart))
                HomeTabs(selectedTab, onPanel, onTimer, onMusic, onHome)
                RightSection(showDate = totalWidth >= 900.dp, modifier = Modifier.align(Alignment.CenterEnd))
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    LeftSection(Modifier.weight(1f))
                    RightSection(showDate = totalWidth >= 540.dp)
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    HomeTabs(selectedTab, onPanel, onTimer, onMusic, onHome)
                }
            }
        }
    }
}

@Composable
internal fun BackAction(modifier: Modifier = Modifier, onBack: () -> Unit) {
    Row(modifier.clip(pill).background(LumiSurface).border(1.dp, edge, pill)
        .clickable(onClick = onBack).height(36.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(Icons.Rounded.ArrowBack, "Voltar", Modifier.size(18.dp), tint = LumiText)
        LumiLabel("Voltar", 13, LumiText, true)
    }
}

@Composable
internal fun YouTubeAction(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(modifier.clip(pill).background(LumiSurface).border(1.dp, edge, pill)
        .clickable(onClick = onClick).height(36.dp).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(Icons.Rounded.SmartDisplay, "YouTube", Modifier.size(18.dp), tint = youTubeBrandRed)
        LumiLabel("YouTube", 13, LumiText, true)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun SettingsAction(
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier.clickable(onClick = onClick)
    }
    Box(
        modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(LumiSurface)
            .border(1.dp, edge, CircleShape)
            .then(clickModifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Settings, "Configurações", Modifier.size(20.dp), tint = LumiText)
    }
}

internal fun weatherIcon(weather: WeatherSnapshot?): ImageVector = when (weather?.conditionKind) {
    WeatherConditionKind.CLEAR_DAY -> Icons.Rounded.WbSunny
    WeatherConditionKind.CLEAR_NIGHT -> Icons.Rounded.NightsStay
    WeatherConditionKind.RAIN, WeatherConditionKind.STORM -> Icons.Rounded.WaterDrop
    WeatherConditionKind.SNOW -> Icons.Rounded.AcUnit
    WeatherConditionKind.CLOUDY, WeatherConditionKind.FOG -> Icons.Rounded.Cloud
    else -> Icons.Rounded.WbCloudy
}

@Composable
internal fun WeatherPill(weather: WeatherSnapshot?, onClick: () -> Unit, modifier: Modifier = Modifier, showRange: Boolean = false) {
    Row(modifier.clip(pill).background(LumiSurface).border(1.dp, edge, pill)
        .clickable(onClick = onClick).height(36.dp).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        if (showRange) {
            Icon(weatherIcon(weather), "Clima", Modifier.size(18.dp), tint = LocalCardStyle.current.accent)
            LumiLabel(weather?.let { "${it.tempC}°" } ?: "Clima", 14, LumiText, true)
            if (weather != null) LumiLabel("· Máx ${weather.maxTempC ?: "—"}° · Mín ${weather.minTempC ?: "—"}°", 11, LumiText)
        } else {
            val now = currentTime()
            val time = remember(now) { SimpleDateFormat("HH:mm", localeBr).format(Date(now)) }
            LumiLabel(time, 15, LumiText, true)
            LumiLabel("·", 12, LumiMuted)
            Icon(weatherIcon(weather), "Clima", Modifier.size(16.dp), tint = LocalCardStyle.current.accent)
            LumiLabel(weather?.let { "${it.tempC}°" } ?: "Clima", 12, LumiText)
        }
    }
}

@Composable
private fun ImageTile(res: Int, label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit, accent: Boolean = false) {
    // A foto cobre o card, então a cor escolhida vai no fundo do nome.
    val style = LocalCardStyle.current
    Box(modifier.clip(cardShape).background(glass).border(1.dp, edge, cardShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Image(painterResource(res), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .3f)))
        Column(Modifier.clip(RoundedCornerShape(14.dp)).background(style.background).padding(horizontal = 14.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(icon, null, Modifier.size(26.dp), tint = if (accent) style.accent else style.ink)
            LumiLabel(label, 13, style.ink, true)
        }
    }
}

@Composable
private fun WeatherTile(weather: WeatherSnapshot?, picture: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val style = LocalCardStyle.current
    val ink = if (picture) Color.White else style.ink
    BoxWithConstraints(modifier.clip(cardShape).background(style.background).border(1.dp, edge, cardShape).clickable(onClick = onClick)) {
        if (picture) WeatherWidgetBackdrop(weather)
        val iconTint = if (picture) Color(0xFFFFAB19) else style.accent
        if (maxWidth >= 220.dp) {
            Row(Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    LumiLabel(weather?.city ?: "Local", 12, ink)
                    LumiLabel(weather?.let { "${it.tempC}°" } ?: "—", 40, ink, true)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Icon(weatherIcon(weather), null, Modifier.size(30.dp), tint = iconTint)
                    LumiLabel(weather?.conditionLabel ?: "Aguardando previsão", 12, ink)
                    if (weather != null) LumiLabel("Máx ${weather.maxTempC ?: "—"}° · Mín ${weather.minTempC ?: "—"}°", 11, ink)
                }
            }
        } else {
            Box(Modifier.fillMaxSize().padding(10.dp)) {
                Column(Modifier.align(Alignment.TopStart)) {
                    LumiLabel(weather?.city ?: "Local", 13, ink, true)
                    LumiLabel(weather?.conditionLabel ?: "Aguardando previsão", 10, ink)
                }
                Icon(weatherIcon(weather), null, Modifier.align(Alignment.TopEnd).size(22.dp), tint = iconTint)
                LumiLabel(weather?.let { "${it.tempC}°" } ?: "—", 28, ink, true, Modifier.align(Alignment.BottomStart))
                LumiLabel(
                    "Máx ${weather?.maxTempC ?: "—"}° · Mín ${weather?.minTempC ?: "—"}°",
                    10,
                    ink,
                    modifier = Modifier.align(Alignment.BottomEnd),
                )
            }
        }
    }
}

@Composable
private fun CalendarTile(day: String, number: String, month: String, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(cardShape).background(Color(0xFFF4F4F4)).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().background(Color(0xFFB91C1C)).padding(5.dp), contentAlignment = Alignment.Center) {
            LumiLabel(day, 12, Color.White)
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            LumiLabel(number, 23, glass, true)
            LumiLabel(month, 12, glass)
        }
    }
}
