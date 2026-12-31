package com.personalcontrol.center.feature.lumihome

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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

    Column(
        modifier
            .panelCard(style.background)
            .panelSwipe(
                previous = { vm.previousBrazilRadioStation() },
                next = { vm.nextBrazilRadioStation() },
                canSwitch = state.stations.size > 1,
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Cabeçalho com favicon, nome da estação, favorita e busca
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StationBadge(
                favicon = currentStation?.favicon.orEmpty(),
                size = 34.dp,
                tint = if (state.playing) radioLiveColor else style.accent,
                bg = style.ink.copy(alpha = 0.10f),
                modifier = Modifier.clickable { showBrowser = true },
            )
            Column(
                Modifier
                    .weight(1f)
                    .clickable { showBrowser = true },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (state.playing && !state.buffering) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(radioLiveColor),
                        )
                    }
                    Text(
                        text = currentStation?.name ?: "Rádio Brasil",
                        color = style.ink,
                        fontFamily = UrbanistFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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
                Icon(
                    imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = if (isFav) "Remover favorita" else "Favoritar rádio",
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .clickable { vm.toggleBrazilRadioFavorite(currentStation) },
                    tint = if (isFav) radioStarColor else style.ink.copy(alpha = 0.7f),
                )
            }
            Box(
                Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(50))
                    .background(style.ink.copy(alpha = 0.12f))
                    .border(0.75.dp, style.ink.copy(alpha = 0.22f), RoundedCornerShape(50))
                    .clickable { showBrowser = true }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Pesquisar rádios brasileiras",
                        modifier = Modifier.size(14.dp),
                        tint = style.ink,
                    )
                    Text(
                        text = "Buscar",
                        color = style.ink,
                        fontFamily = UrbanistFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Categorias rápidas
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            BrazilRadioCategory.entries.forEach { cat ->
                val active = state.category == cat && state.searchQuery.isEmpty()
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (active) style.accent.copy(alpha = 0.28f) else style.ink.copy(alpha = 0.08f))
                        .border(0.75.dp, if (active) style.accent else style.ink.copy(alpha = 0.16f), RoundedCornerShape(50))
                        .clickable { vm.selectBrazilRadioCategory(cat) }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = cat.label,
                        color = style.ink,
                        fontFamily = UrbanistFamily,
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }

        // Controles de transporte e volume
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(style.ink.copy(alpha = 0.10f))
                    .clickable { vm.previousBrazilRadioStation() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.SkipPrevious, "Rádio anterior", Modifier.size(16.dp), tint = style.ink)
            }
            Box(
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (state.playing) style.accent.copy(alpha = 0.30f) else style.ink.copy(alpha = 0.14f))
                    .border(1.dp, if (state.playing) style.accent else style.ink.copy(alpha = 0.24f), CircleShape)
                    .clickable { vm.toggleBrazilRadio() },
                contentAlignment = Alignment.Center,
            ) {
                if (state.buffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = style.ink,
                    )
                } else {
                    Icon(
                        imageVector = if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.playing) "Pausar rádio" else "Ouvir rádio",
                        modifier = Modifier.size(18.dp),
                        tint = style.ink,
                    )
                }
            }
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(style.ink.copy(alpha = 0.10f))
                    .clickable { vm.nextBrazilRadioStation() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.SkipNext, "Próxima rádio", Modifier.size(16.dp), tint = style.ink)
            }
            Icon(Icons.AutoMirrored.Rounded.VolumeDown, null, Modifier.size(13.dp), tint = style.ink.copy(alpha = 0.65f))
            Slider(
                value = state.volume,
                onValueChange = { vm.setBrazilRadioVolume(it) },
                valueRange = 0.05f..1f,
                modifier = Modifier.weight(1f).height(20.dp),
                colors = SliderDefaults.colors(
                    thumbColor = style.accent,
                    activeTrackColor = style.accent,
                    inactiveTrackColor = style.ink.copy(alpha = 0.20f),
                ),
            )
            Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.size(13.dp), tint = style.ink.copy(alpha = 0.65f))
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

                // Categorias
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BrazilRadioCategory.entries.forEach { cat ->
                        val label = if (cat == BrazilRadioCategory.FAVORITES && state.favorites.isNotEmpty()) {
                            "${cat.label} (${state.favorites.size})"
                        } else {
                            cat.label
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
