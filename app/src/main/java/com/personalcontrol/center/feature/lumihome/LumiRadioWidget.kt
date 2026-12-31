package com.personalcontrol.center.feature.lumihome

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.personalcontrol.center.core.common.BrazilRadioCategory
import com.personalcontrol.center.core.common.BrazilRadioState
import com.personalcontrol.center.core.common.BrazilRadioStation
import com.personalcontrol.center.core.design.UrbanistFamily
import kotlinx.coroutines.delay

private val radioLiveColor = Color(0xFF4ADE80)
private val radioStarColor = Color(0xFFFBBF24)

@Composable
internal fun BrazilRadioWidget(
    vm: LumiHomeViewModel,
    modifier: Modifier,
) {
    val style = LocalCardStyle.current
    val state by vm.brazilRadio.collectAsStateWithLifecycle()
    var showBrowser by remember { mutableStateOf(false) }
    var showVolumeMenu by remember { mutableStateOf(false) }
    var volumeInteractionNonce by remember { mutableIntStateOf(0) }
    LaunchedEffect(showVolumeMenu, volumeInteractionNonce) {
        if (!showVolumeMenu) return@LaunchedEffect
        kotlinx.coroutines.delay(10_000L)
        showVolumeMenu = false
    }

    LaunchedEffect(Unit) {
        vm.ensureBrazilRadioLoaded()
    }

    val currentStation = state.currentStation
    val isFav = currentStation != null && state.isFavorite(currentStation)
    val subtitle = when {
        state.error != null -> state.error
        state.buffering -> "Conectando…"
        state.playing && !state.nowPlayingTitle.isNullOrBlank() -> state.nowPlayingTitle
        state.playing && currentStation != null -> buildString {
            append("Ao vivo")
            if (currentStation.state.isNotBlank()) append(" · ${currentStation.state}")
        }
        currentStation != null && currentStation.state.isNotBlank() -> currentStation.state
        currentStation != null -> "Toque para ouvir ao vivo"
        else -> "Emissoras do Brasil ao vivo"
    }

    val starScale by animateFloatAsState(
        targetValue = if (isFav) 1.18f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "radioStarScale",
    )
    val playBg by animateColorAsState(
        targetValue = if (state.playing) style.accent.copy(alpha = 0.32f) else style.ink.copy(alpha = 0.14f),
        animationSpec = tween(220),
        label = "radioPlayBg",
    )
    val playBorder by animateColorAsState(
        targetValue = if (state.playing) style.accent else style.ink.copy(alpha = 0.24f),
        animationSpec = tween(220),
        label = "radioPlayBorder",
    )

    val liveHaloPulse = if (state.playing && !state.buffering) {
        val transition = rememberInfiniteTransition(label = "radioLivePulse")
        val p by transition.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1_100, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "radioPulseScale",
        )
        p
    } else 1f

    Column(
        modifier
            .panelCard(style.background)
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Cabeçalho limpo: favicon com halo animado, estação, estrela e menu sanduíche
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier.size(38.dp).clickable { showBrowser = true },
                contentAlignment = Alignment.Center,
            ) {
                if (state.playing && !state.buffering) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .graphicsLayer {
                                scaleX = liveHaloPulse
                                scaleY = liveHaloPulse
                            }
                            .clip(RoundedCornerShape(11.dp))
                            .border(1.5.dp, radioLiveColor.copy(alpha = 0.55f), RoundedCornerShape(11.dp)),
                    )
                }
                StationBadge(
                    favicon = currentStation?.favicon.orEmpty(),
                    size = 34.dp,
                    tint = if (state.playing) radioLiveColor else style.accent,
                    bg = style.ink.copy(alpha = 0.10f),
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .clickable { showBrowser = true },
            ) {
                AnimatedContent(
                    targetState = currentStation?.name ?: "Rádio Brasil",
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(140)) },
                    label = "radioStationTitle",
                ) { stationTitle ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (state.playing && !state.buffering) {
                            RadioEqualizerBars(
                                playing = true,
                                color = radioLiveColor,
                                modifier = Modifier.height(11.dp),
                            )
                        }
                        Text(
                            text = stationTitle,
                            color = style.ink,
                            fontFamily = UrbanistFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        color = if (state.error != null) Color(0xFFFFB49E) else style.ink.copy(alpha = 0.72f),
                        fontFamily = UrbanistFamily,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (currentStation != null) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { vm.toggleBrazilRadioFavorite(currentStation) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (isFav) "Remover favorita" else "Favoritar rádio",
                        modifier = Modifier.size(19.dp).graphicsLayer {
                            scaleX = starScale
                            scaleY = starScale
                        },
                        tint = if (isFav) radioStarColor else style.ink.copy(alpha = 0.72f),
                    )
                }
            }
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(style.ink.copy(alpha = 0.12f))
                    .border(0.75.dp, style.ink.copy(alpha = 0.22f), CircleShape)
                    .clickable { showBrowser = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = "Favoritas e buscar rádios",
                    modifier = Modifier.size(16.dp),
                    tint = style.ink,
                )
            }
        }

        // Controles limpos: setinhas ao lado do play + ícone de volume que abre slider em popup
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(Modifier.size(30.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(style.ink.copy(alpha = 0.10f))
                        .clickable { vm.previousBrazilRadioStation() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.ChevronLeft, "Rádio anterior", Modifier.size(20.dp), tint = style.ink)
                }
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(playBg)
                        .border(1.dp, playBorder, CircleShape)
                        .clickable { vm.toggleBrazilRadio() },
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = Pair(state.buffering, state.playing),
                        transitionSpec = {
                            (fadeIn(tween(150)) + scaleIn(tween(150), initialScale = 0.78f)) togetherWith
                                (fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.78f))
                        },
                        label = "radioPlayIcon",
                    ) { (isBuffering, isPlaying) ->
                        if (isBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = style.ink,
                            )
                        } else {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pausar rádio" else "Ouvir rádio",
                                modifier = Modifier.size(20.dp),
                                tint = style.ink,
                            )
                        }
                    }
                }
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(style.ink.copy(alpha = 0.10f))
                        .clickable { vm.nextBrazilRadioStation() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.ChevronRight, "Próxima rádio", Modifier.size(20.dp), tint = style.ink)
                }
            }

            Box {
                val volIcon = when {
                    state.volume <= 0.06f -> Icons.AutoMirrored.Rounded.VolumeOff
                    state.volume < 0.5f -> Icons.AutoMirrored.Rounded.VolumeDown
                    else -> Icons.AutoMirrored.Rounded.VolumeUp
                }
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (showVolumeMenu) style.accent.copy(alpha = 0.28f) else style.ink.copy(alpha = 0.10f))
                        .border(0.75.dp, if (showVolumeMenu) style.accent else Color.Transparent, CircleShape)
                        .clickable {
                            showVolumeMenu = true
                            volumeInteractionNonce++
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(volIcon, "Volume da rádio", Modifier.size(17.dp), tint = style.ink)
                }
                DropdownMenu(
                    expanded = showVolumeMenu,
                    onDismissRequest = { showVolumeMenu = false },
                    offset = DpOffset(0.dp, (-6).dp),
                    shape = RoundedCornerShape(16.dp),
                    containerColor = Color(0xFF101918).copy(alpha = 0.90f),
                    tonalElevation = 0.dp,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                ) {
                    Column(
                        modifier = Modifier.width(210.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Volume da rádio",
                                color = Color(0xFFF4F6F7),
                                fontFamily = UrbanistFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "${(state.volume * 100f).roundToInt()}%",
                                color = Color(0xFF80CBC4),
                                fontFamily = UrbanistFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Slider(
                            value = state.volume,
                            onValueChange = {
                                vm.setBrazilRadioVolume(it)
                                volumeInteractionNonce++
                            },
                            onValueChangeFinished = { volumeInteractionNonce++ },
                            valueRange = 0.05f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFF80CBC4),
                                activeTrackColor = Color(0xFF80CBC4),
                                inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                            ),
                        )
                    }
                }
            }
        }
    }

    if (showBrowser) {
        BrazilRadioBrowserDialog(
            state = state,
            onDismiss = { showBrowser = false },
            onSelectCategory = { vm.selectBrazilRadioCategory(it) },
            onSearch = { vm.searchBrazilRadio(it) },
            onPlay = {
                vm.playBrazilRadioStation(it)
                showBrowser = false
            },
            onToggleFavorite = { vm.toggleBrazilRadioFavorite(it) },
            onRetry = {
                if (state.searchQuery.isNotBlank()) vm.searchBrazilRadio(state.searchQuery)
                else vm.selectCategoryOrReload(state.category)
            },
        )
    }
}

private fun LumiHomeViewModel.selectCategoryOrReload(category: BrazilRadioCategory) {
    selectBrazilRadioCategory(category, force = true)
}

@Composable
private fun RadioEqualizerBars(
    playing: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val phase = if (playing) {
        val transition = rememberInfiniteTransition(label = "radioEqBars")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1_100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "radioEqPhase",
        )
        p
    } else 0f
    val offsets = listOf(0.0f, 1.7f, 3.1f, 4.5f)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(1.5.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        offsets.forEach { offset ->
            val frac = if (playing) {
                0.28f + 0.72f * ((sin(phase * 2f * PI + offset).toFloat() + 1f) * 0.5f)
            } else 0.25f
            Box(
                modifier = Modifier
                    .width(2.2.dp)
                    .fillMaxHeight(frac)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color),
            )
        }
    }
}

@Composable
private fun StationBadge(
    favicon: String,
    size: Dp,
    tint: Color,
    bg: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Radio, null, Modifier.size((size * 0.56f)), tint = tint)
        if (favicon.isNotBlank()) {
            AsyncImage(
                model = favicon,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
private fun BrazilRadioBrowserDialog(
    state: BrazilRadioState,
    onDismiss: () -> Unit,
    onSelectCategory: (BrazilRadioCategory) -> Unit,
    onSearch: (String) -> Unit,
    onPlay: (BrazilRadioStation) -> Unit,
    onToggleFavorite: (BrazilRadioStation) -> Unit,
    onRetry: () -> Unit,
) {
    var searchInput by remember(state.searchQuery) { mutableStateOf(state.searchQuery) }
    LaunchedEffect(Unit) {
        if (state.searchQuery.isEmpty() && state.favorites.isNotEmpty()) {
            onSelectCategory(BrazilRadioCategory.FAVORITES)
        }
    }
    val quickSuggestions = remember {
        listOf("Jovem Pan", "CBN", "BandNews", "Antena 1", "Mix FM", "Alpha FM", "Itatiaia", "Gaúcha", "Tupi", "89 FM")
    }
    LaunchedEffect(searchInput) {
        val clean = searchInput.trim()
        if (clean.length >= 2 && clean != state.searchQuery) {
            delay(450L)
            onSearch(clean)
        }
    }
    val textColor = Color(0xFFF4F6F7)
    val mutedColor = Color(0xFFBAC8C6)
    val accent = Color(0xFF80CBC4)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        DialogStyle {
            Column(
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 18.dp)
                    .widthIn(min = 340.dp, max = 660.dp)
                    .fillMaxHeight(0.86f)
                    .lumiGlassModalSurface()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Radio, null, Modifier.size(22.dp), tint = accent)
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Rádios do Brasil",
                            color = textColor,
                            fontFamily = UrbanistFamily,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (state.playing && state.currentStation != null) {
                                "Tocando: ${state.currentStation.name}"
                            } else {
                                "Catálogo ao vivo · Radio-Browser"
                            },
                            color = if (state.playing) radioLiveColor else mutedColor,
                            fontFamily = UrbanistFamily,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Close, "Fechar", Modifier.size(18.dp), tint = textColor)
                    }
                }

                // Busca
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = searchInput,
                        onValueChange = { searchInput = it },
                        placeholder = { Text("Buscar emissora (ex.: Jovem Pan, CBN, Antena 1)") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(18.dp)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSearch(searchInput) }),
                        colors = lumiFieldColors(),
                        modifier = Modifier.weight(1f),
                    )
                    LumiChip("Buscar", selected = true, icon = Icons.Rounded.Search) {
                        onSearch(searchInput)
                    }
                    if (searchInput.isNotEmpty() || state.searchQuery.isNotEmpty()) {
                        LumiChip("Limpar") {
                            searchInput = ""
                            onSearch("")
                        }
                    }
                }

                // Atalhos rápidos de busca para estações populares do Brasil
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    quickSuggestions.forEach { preset ->
                        LumiChip(
                            label = preset,
                            selected = state.searchQuery.equals(preset, ignoreCase = true),
                        ) {
                            searchInput = preset
                            onSearch(preset)
                        }
                    }
                }

                // Favoritas primeiro + demais categorias de exploração
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val orderedCategories = remember {
                        listOf(BrazilRadioCategory.FAVORITES, BrazilRadioCategory.POPULAR) +
                            BrazilRadioCategory.entries.filter {
                                it != BrazilRadioCategory.FAVORITES && it != BrazilRadioCategory.POPULAR
                            }
                    }
                    orderedCategories.forEach { cat ->
                        val label = when {
                            cat == BrazilRadioCategory.FAVORITES -> "Favoritas (${state.favorites.size})"
                            cat == BrazilRadioCategory.POPULAR -> "Populares BR"
                            else -> cat.label
                        }
                        LumiChip(
                            label = label,
                            selected = state.category == cat && state.searchQuery.isEmpty(),
                        ) {
                            searchInput = ""
                            onSelectCategory(cat)
                        }
                    }
                }

                // Lista de emissoras
                when {
                    state.loadingList -> {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(color = accent, strokeWidth = 2.5.dp)
                                Text(
                                    "Carregando emissoras brasileiras…",
                                    color = mutedColor,
                                    fontFamily = UrbanistFamily,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    }
                    state.stations.isEmpty() -> {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    state.error ?: "Nenhuma emissora disponível.",
                                    color = mutedColor,
                                    fontFamily = UrbanistFamily,
                                    fontSize = 13.sp,
                                )
                                if (state.category != BrazilRadioCategory.FAVORITES) {
                                    LumiChip("Tentar novamente", selected = true, icon = Icons.Rounded.Refresh, onClick = onRetry)
                                }
                            }
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(state.stations, key = { it.id }) { station ->
                                val isCurrent = state.currentStation?.id == station.id || state.currentStation?.url == station.url
                                val isStationPlaying = isCurrent && state.playing
                                val isStationFav = state.isFavorite(station)
                                val meta = listOfNotNull(
                                    station.state.takeIf(String::isNotBlank),
                                    station.tags.takeIf(String::isNotBlank),
                                    station.bitrate.takeIf { it > 0 }?.let { "$it kbps" },
                                ).joinToString(" · ")

                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isStationPlaying) accent.copy(alpha = 0.20f)
                                            else Color.White.copy(alpha = 0.06f),
                                        )
                                        .border(
                                            width = if (isStationPlaying) 1.dp else 0.75.dp,
                                            color = if (isStationPlaying) accent else Color.White.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(14.dp),
                                        )
                                        .clickable { onPlay(station) }
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    StationBadge(
                                        favicon = station.favicon,
                                        size = 40.dp,
                                        tint = if (isStationPlaying) radioLiveColor else accent,
                                        bg = Color.White.copy(alpha = 0.08f),
                                    )
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = station.name,
                                            color = textColor,
                                            fontFamily = UrbanistFamily,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (meta.isNotBlank()) {
                                            Text(
                                                text = meta,
                                                color = mutedColor,
                                                fontFamily = UrbanistFamily,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (isStationPlaying) {
                                        Icon(
                                            imageVector = if (state.buffering) Icons.Rounded.HourglassTop else Icons.Rounded.GraphicEq,
                                            contentDescription = "Tocando",
                                            modifier = Modifier.size(18.dp),
                                            tint = radioLiveColor,
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isStationFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                        contentDescription = if (isStationFav) "Remover favorita" else "Favoritar",
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .clickable { onToggleFavorite(station) }
                                            .padding(2.dp),
                                        tint = if (isStationFav) radioStarColor else mutedColor,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
