package com.personalcontrol.center.core.design

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.personalcontrol.center.core.common.TimeFormatters
import com.personalcontrol.center.core.datastore.RestBackground
import com.personalcontrol.center.core.datastore.RestDisplayMode
import com.personalcontrol.center.core.datastore.RestTimeSize
import com.personalcontrol.center.domain.model.CalendarEvent
import com.personalcontrol.center.domain.model.SpotifyPlayback
import com.personalcontrol.center.integrations.spotify.LrcParser
import com.personalcontrol.center.integrations.spotify.TrackLyricsState
import com.personalcontrol.center.integrations.weather.WeatherConditionKind
import com.personalcontrol.center.integrations.weather.WeatherSnapshot
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class RestQuickDevice(
    val id: String,
    val name: String,
    val domain: String,
    val isOn: Boolean,
    val available: Boolean,
)

private val RestGlassFill = Color(0xFF101918).copy(alpha = 0.62f)
private val RestGlassDrawerFill = Color(0xFF101918).copy(alpha = 0.86f)
private val RestGlassBorder = Color.White.copy(alpha = 0.24f)
private val RestGlassActiveFill = Color.White.copy(alpha = 0.18f)
private val RestGlassActiveBorder = Color.White.copy(alpha = 0.58f)
private val RestGlassItemFill = Color.White.copy(alpha = 0.08f)
private val RestGlassItemBorder = Color.White.copy(alpha = 0.18f)
private val RestAmber = Color(0xFFFFAB19)
private val RestCyan = Color(0xFF67E8F9)
private val RestWhite = Color(0xFFF4F6F7)
private val RestMuted = Color.White.copy(alpha = 0.68f)

private val RestPositions = listOf(
    0f to 0f, 1f to -1f, -1f to 1f, 1f to 1f,
    -1f to -1f, 0f to 1f, -1f to 0f, 1f to 0f,
)

private val QuickWallpaperPresets = listOf(
    Triple("Oceano", RestBackground.OCEAN_DUSK, Icons.Rounded.Waves),
    Triple("Fiordes", RestBackground.MISTY_FJORD, Icons.Rounded.Landscape),
    Triple("Lagoa", RestBackground.ALPINE_LAKE, Icons.Rounded.Water),
    Triple("Maré", RestBackground.TROPICAL_COVE, Icons.Rounded.NightsStay),
)

@Composable
fun IdleStandbyOverlay(
    visible: Boolean,
    background: RestBackground,
    displayMode: RestDisplayMode,
    timeSize: RestTimeSize,
    onDisplayModeChange: (RestDisplayMode) -> Unit,
    protectOled: Boolean,
    onInteraction: () -> Unit,
    isCharging: Boolean,
    batteryPct: Int,
    weather: WeatherSnapshot?,
    playback: SpotifyPlayback?,
    events: List<CalendarEvent>,
    onSpotifyControl: (String) -> Unit,
    onWake: () -> Unit,
    modifier: Modifier = Modifier,
    onSpotifySeek: (Long) -> Unit = {},
    lyricsEnabled: Boolean = true,
    lyricsState: TrackLyricsState = TrackLyricsState.Idle,
    onToggleLyrics: (Boolean) -> Unit = {},
    profilePhoto: ImageBitmap? = null,
    quickDevices: List<RestQuickDevice> = emptyList(),
    brightness: Float = 0.72f,
    nightModeEnabled: Boolean = false,
    onSelectBackground: (RestBackground) -> Unit = {},
    onToggleDevice: (RestQuickDevice) -> Unit = {},
    onBrightnessChange: (Float) -> Unit = {},
    onNightModeToggle: (Boolean) -> Unit = {},
    onNavigateModule: (String) -> Unit = {},
) {
    var drawerOpen by remember { mutableStateOf(false) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var overlayHeight by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val wakeCallback by rememberUpdatedState(onWake)
    val interactionCallback by rememberUpdatedState(onInteraction)
    val density = LocalDensity.current
    val wakeThreshold = with(density) { 96.dp.toPx() }
    val swipeThreshold = with(density) { 48.dp.toPx() }
    var modeIndicatorToken by remember { mutableIntStateOf(0) }
    var showModeIndicator by remember { mutableStateOf(false) }
    val allDisplayModes = remember { RestDisplayMode.entries }
    val currentDisplayMode by rememberUpdatedState(displayMode)
    val onDisplayModeChangeCallback by rememberUpdatedState(onDisplayModeChange)
    val pagerState = rememberPagerState(
        initialPage = allDisplayModes.indexOf(displayMode).coerceAtLeast(0),
        pageCount = { allDisplayModes.size },
    )
    var pagerReady by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val context = LocalContext.current

    BackHandler(enabled = visible && drawerOpen) { drawerOpen = false }

    LaunchedEffect(modeIndicatorToken) {
        if (modeIndicatorToken == 0) return@LaunchedEffect
        showModeIndicator = true
        delay(1_800L)
        showModeIndicator = false
    }

    LaunchedEffect(visible) {
        if (!visible) {
            pagerReady = false
            drawerOpen = false
            showModeIndicator = false
            return@LaunchedEffect
        }
        settleJob?.cancel()
        dragOffset = 0f
        val idx = allDisplayModes.indexOf(currentDisplayMode).coerceAtLeast(0)
        if (pagerState.currentPage != idx) pagerState.scrollToPage(idx)
        pagerReady = true
        now = System.currentTimeMillis()
        while (true) {
            delay((60_000L - now % 60_000L).coerceAtLeast(1_000L))
            now = System.currentTimeMillis()
        }
    }

    LaunchedEffect(displayMode, pagerReady) {
        if (!pagerReady) return@LaunchedEffect
        val targetIdx = allDisplayModes.indexOf(displayMode).coerceAtLeast(0)
        if (pagerState.currentPage != targetIdx && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(
                page = targetIdx,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
            )
        }
    }

    LaunchedEffect(pagerState.settledPage, pagerReady) {
        if (!pagerReady) return@LaunchedEffect
        val settledMode = allDisplayModes[pagerState.settledPage.coerceIn(allDisplayModes.indices)]
        if (settledMode != currentDisplayMode) {
            onDisplayModeChangeCallback(settledMode)
            interactionCallback()
            modeIndicatorToken += 1
        }
    }

    val locale = remember { Locale.forLanguageTag("pt-BR") }
    val shortDate = remember(now / 60_000L) {
        SimpleDateFormat("EEE, d 'de' MMM", locale)
            .format(Date(now))
            .replaceFirstChar { it.titlecase(locale) }
    }
    val clockText = remember(now / 60_000L) { TimeFormatters.formatClock(now) }
    val position = if (protectOled && !drawerOpen) {
        RestPositions[((now / 60_000L) % RestPositions.size).toInt()]
    } else 0f to 0f
    val driftX by animateFloatAsState(
        position.first,
        tween(3_000, easing = FastOutSlowInEasing),
        label = "restDriftX",
    )
    val driftY by animateFloatAsState(
        position.second,
        tween(3_000, easing = FastOutSlowInEasing),
        label = "restDriftY",
    )

    val allBackgrounds = remember { RestBackground.entries }
    fun stepBackground(delta: Int) {
        val currentIdx = allBackgrounds.indexOf(background).let { if (it < 0) 0 else it }
        val nextIdx = (currentIdx + delta + allBackgrounds.size) % allBackgrounds.size
        onSelectBackground(allBackgrounds[nextIdx])
        onInteraction()
    }

    val networkLabel = remember(context, visible, drawerOpen) { readNetworkStatusLabel(context) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(420)),
        exit = fadeOut(tween(280)),
        modifier = modifier,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .onSizeChanged { overlayHeight = it.height.toFloat() }
                .offset { IntOffset(0, dragOffset.roundToInt()) }
                .background(Color.Black)
                .pointerInput(visible) {
                    if (!visible) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.any { it.changedToDownIgnoreConsumed() }) interactionCallback()
                        }
                    }
                }
                .pointerInput(visible, drawerOpen, wakeThreshold) {
                    if (!visible || drawerOpen) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        var overY = 0f
                        val drag = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
                            change.consume()
                            overY = over
                        } ?: return@awaitEachGesture

                        settleJob?.cancel()
                        dragOffset = overY.coerceAtMost(0f)
                        val completed = verticalDrag(drag.id) { change ->
                            val dy = change.positionChange().y
                            change.consume()
                            dragOffset = (dragOffset + dy).coerceAtMost(0f)
                        }
                        val shouldWake = completed && -dragOffset >= wakeThreshold
                        settleJob = scope.launch {
                            animate(
                                initialValue = dragOffset,
                                targetValue = if (shouldWake) -overlayHeight else 0f,
                                animationSpec = tween(if (shouldWake) 240 else 220),
                            ) { value, _ -> dragOffset = value }
                            if (shouldWake) wakeCallback()
                        }
                    }
                },
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !drawerOpen,
                beyondViewportPageCount = 1,
                pageSpacing = 12.dp,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val pageOffset = abs((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
                val targetMode = allDisplayModes[page]
                val targetClockMode = targetMode == RestDisplayMode.CLOCK
                val targetMusicMode = targetMode == RestDisplayMode.MUSIC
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
                    if (targetMusicMode) {
                        RestMusicBackdrop(
                            playback = playback,
                            fallbackBackground = background,
                            protectOled = protectOled && !drawerOpen,
                            driftX = driftX,
                            driftY = driftY,
                        )
                    } else if (!targetClockMode) {
                        Image(
                            painter = painterResource(background.drawableRes),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().graphicsLayer {
                                if (protectOled && !drawerOpen) {
                                    scaleX = 1.025f
                                    scaleY = 1.025f
                                    translationX = size.width * driftX * 0.008f
                                    translationY = size.height * driftY * 0.008f
                                }
                            },
                            contentScale = ContentScale.Crop,
                        )
                        // Scrim suave + gradiente escuro no canto inferior esquerdo para contraste nítido
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.22f)))
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        0.50f to Color.Transparent,
                                        1.0f to Color.Black.copy(alpha = 0.58f),
                                    ),
                                ),
                        )
                    } else {
                        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            val clockSize = (minOf(maxHeight.value * 0.62f, maxWidth.value * 0.27f) / density.fontScale).sp
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    buildAnnotatedString {
                                        clockText.forEach { ch ->
                                            if (ch == ':') withStyle(SpanStyle(color = Color(0xFF696970))) { append(ch) }
                                            else append(ch)
                                        }
                                    },
                                    fontSize = clockSize,
                                    lineHeight = clockSize,
                                    fontWeight = FontWeight.Light,
                                    fontFamily = UrbanistFamily,
                                    color = RestWhite,
                                    letterSpacing = (-clockSize.value * 0.025f).sp,
                                    maxLines = 1,
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    weather?.let {
                                        Icon(restWeatherIcon(it), null, Modifier.size(16.dp), tint = RestAmber)
                                        Text("${it.tempC}°", color = RestWhite, fontFamily = UrbanistFamily, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                        Text("·", color = RestMuted, fontSize = 14.sp)
                                    }
                                    Text(shortDate, color = RestMuted, fontFamily = UrbanistFamily, fontSize = 14.sp)
                                }
                            }
                        }
                    }

                    // Controles específicos do modo (acompanham a transição animada)
                    Box(
                        Modifier
                            .fillMaxSize()
                            .offset(x = (driftX * 4).dp, y = (driftY * 3).dp),
                    ) {
                        // Foto de perfil (Configurações) — canto superior direito (oculto no modo Música)
                        if (!targetMusicMode) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(18.dp)
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(RestGlassFill)
                                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                    .clickable {
                                        onInteraction()
                                        drawerOpen = false
                                        onNavigateModule("config")
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (profilePhoto != null) {
                                    Image(
                                        bitmap = profilePhoto,
                                        contentDescription = "Configurações",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                    )
                                } else {
                                    Icon(Icons.Rounded.Person, "Configurações", Modifier.size(22.dp), tint = RestWhite)
                                }
                            }
                        }

                        // Modo Música em tela cheia (layout igual à imagem de referência)
                        if (targetMusicMode) {
                            RestMusicContent(
                                clockText = clockText,
                                shortDate = shortDate,
                                weather = weather,
                                playback = playback,
                                lyricsEnabled = lyricsEnabled,
                                lyricsState = lyricsState,
                                onSpotifyControl = onSpotifyControl,
                                onSpotifySeek = onSpotifySeek,
                                onInteraction = onInteraction,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        // Bloco inferior esquerdo: clima, data, hora grande e setinhas de papel de parede
                        if (!targetClockMode && !targetMusicMode) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(start = 24.dp, bottom = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                if (weather != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(restWeatherIcon(weather), null, Modifier.size(16.dp), tint = RestAmber)
                                        Text(
                                            text = "${weather.tempC}°",
                                            color = RestWhite,
                                            fontFamily = UrbanistFamily,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                                Text(
                                    text = shortDate,
                                    color = RestWhite,
                                    fontFamily = UrbanistFamily,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                val bigClockSp = (timeSize.fontSizeSp + 24).coerceIn(84, 118).sp
                                Text(
                                    text = clockText,
                                    color = RestWhite,
                                    fontFamily = UrbanistFamily,
                                    fontSize = bigClockSp,
                                    lineHeight = bigClockSp,
                                    fontWeight = FontWeight.Light,
                                    letterSpacing = (-2.0).sp,
                                    maxLines = 1,
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(RestGlassFill)
                                            .border(1.dp, RestGlassBorder, CircleShape)
                                            .clickable { stepBackground(-1) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.ChevronLeft, "Papel de parede anterior", Modifier.size(26.dp), tint = RestWhite)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(RestGlassFill)
                                            .border(1.dp, RestGlassBorder, CircleShape)
                                            .clickable { stepBackground(1) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.ChevronRight, "Próximo papel de parede", Modifier.size(26.dp), tint = RestWhite)
                                    }
                                }
                            }
                        }

                        // Player compacto Liquid Glass no canto inferior direito apenas quando estiver tocando (fora do modo Música)
                        if (!targetMusicMode && playback?.isPlaying == true) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 24.dp, bottom = 22.dp)
                                    .widthIn(max = 280.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(RestGlassFill)
                                    .border(1.dp, RestGlassBorder, RoundedCornerShape(50))
                                    .pointerInput(swipeThreshold) {
                                        var total = 0f
                                        detectHorizontalDragGestures(
                                            onDragStart = { total = 0f },
                                            onHorizontalDrag = { change, amount ->
                                                change.consume()
                                                total += amount
                                            },
                                            onDragEnd = {
                                                if (abs(total) >= swipeThreshold) {
                                                    onSpotifyControl(if (total < 0) "próxima faixa" else "faixa anterior")
                                                }
                                            },
                                            onDragCancel = { total = 0f },
                                        )
                                    }
                                    .clickable { onSpotifyControl("pausar") }
                                    .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val art = playback.albumArtUrl
                                    if (!art.isNullOrBlank()) {
                                        AsyncImage(
                                            model = art,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Icon(Icons.Rounded.MusicNote, null, Modifier.size(18.dp), tint = RestWhite)
                                    }
                                }
                                Column(Modifier.weight(1f, fill = false)) {
                                    Text(
                                        text = playback.trackName,
                                        color = RestWhite,
                                        fontFamily = UrbanistFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = playback.artistName,
                                        color = RestMuted,
                                        fontFamily = UrbanistFamily,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(RestGlassActiveFill)
                                        .border(1.dp, RestGlassActiveBorder, CircleShape)
                                        .clickable { onSpotifyControl("pausar") },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Pause, "Pausar", Modifier.size(16.dp), tint = RestWhite)
                                }
                            }
                        }
                    }
                }
            }

            // Botão sanduíche (Menu rápido) — fixo no canto superior esquerdo
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(18.dp)
                    .offset(x = (driftX * 4).dp, y = (driftY * 3).dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(RestGlassFill)
                    .border(1.dp, RestGlassBorder, CircleShape)
                    .clickable {
                        onInteraction()
                        drawerOpen = true
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Menu, "Abrir menu rápido", Modifier.size(20.dp), tint = RestWhite)
            }

            // Indicador transitório de troca de modo (acompanha o HorizontalPager)
            val indicatorIdx = (if (pagerState.isScrollInProgress) pagerState.targetPage else pagerState.currentPage)
                .coerceIn(allDisplayModes.indices)
            val indicatorMode = allDisplayModes[indicatorIdx]
            AnimatedVisibility(
                visible = (showModeIndicator || pagerState.isScrollInProgress) && !drawerOpen,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(300)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 20.dp),
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(RestGlassFill)
                        .border(1.dp, RestGlassBorder, RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        allDisplayModes.forEach { mode ->
                            val isActive = mode == indicatorMode
                            Box(
                                modifier = Modifier
                                    .width(if (isActive) 16.dp else 6.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isActive) RestWhite else Color.White.copy(alpha = 0.35f)),
                            )
                        }
                    }
                    Text(
                        text = indicatorMode.label,
                        color = RestWhite,
                        fontFamily = UrbanistFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Scrim ao abrir o Menu rápido
            AnimatedVisibility(
                visible = drawerOpen,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(180)),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable { drawerOpen = false },
                )
            }

            // Drawer lateral esquerdo "Menu rápido" — Liquid Glass
            AnimatedVisibility(
                visible = drawerOpen,
                enter = slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { -it },
                exit = slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { -it },
                modifier = Modifier.align(Alignment.CenterStart),
            ) {
                RestQuickMenuDrawer(
                    background = background,
                    displayMode = displayMode,
                    lyricsEnabled = lyricsEnabled,
                    quickDevices = quickDevices,
                    brightness = brightness,
                    networkLabel = networkLabel,
                    batteryPct = batteryPct,
                    isCharging = isCharging,
                    onClose = { drawerOpen = false },
                    onSelectDisplayMode = { mode ->
                        onDisplayModeChange(mode)
                        scope.launch {
                            val idx = allDisplayModes.indexOf(mode).coerceAtLeast(0)
                            pagerState.animateScrollToPage(
                                page = idx,
                                animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
                            )
                        }
                        drawerOpen = false
                    },
                    onToggleLyrics = onToggleLyrics,
                    onSelectBackground = onSelectBackground,
                    onToggleDevice = onToggleDevice,
                    onBrightnessChange = onBrightnessChange,
                    onInteraction = onInteraction,
                    onOpenSettings = {
                        drawerOpen = false
                        onNavigateModule("config")
                    },
                )
            }
        }
    }
}

@Composable
private fun RestQuickMenuDrawer(
    background: RestBackground,
    displayMode: RestDisplayMode,
    lyricsEnabled: Boolean,
    quickDevices: List<RestQuickDevice>,
    brightness: Float,
    networkLabel: String,
    batteryPct: Int,
    isCharging: Boolean,
    onClose: () -> Unit,
    onSelectDisplayMode: (RestDisplayMode) -> Unit,
    onToggleLyrics: (Boolean) -> Unit,
    onSelectBackground: (RestBackground) -> Unit,
    onToggleDevice: (RestQuickDevice) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onInteraction: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    var localBrightness by remember(brightness) { mutableFloatStateOf(brightness.coerceIn(0.05f, 1f)) }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val maxVolume = remember(audioManager) {
        audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
    }
    var localVolume by remember(audioManager) {
        mutableFloatStateOf(audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC)?.toFloat() ?: 0f)
    }
    var lastNonZeroVolume by remember {
        mutableFloatStateOf(localVolume.coerceAtLeast(1f))
    }

    DisposableEffect(context, audioManager) {
        if (audioManager == null) return@DisposableEffect onDispose {}
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val streamType = intent?.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1) ?: -1
                if (streamType == -1 || streamType == AudioManager.STREAM_MUSIC) {
                    val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                    localVolume = current
                    if (current >= 1f) lastNonZeroVolume = current
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
            ContextCompat.RECEIVER_EXPORTED,
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    fun applyVolume(value: Float) {
        val clamped = value.coerceIn(0f, maxVolume.toFloat())
        val rounded = clamped.roundToInt()
        localVolume = clamped
        if (rounded > 0) lastNonZeroVolume = rounded.toFloat()
        audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, rounded, 0)
        onInteraction()
    }

    Column(
        modifier = Modifier
            .width(310.dp)
            .fillMaxHeight()
            .background(RestGlassDrawerFill)
            .border(width = 1.dp, color = Color.White.copy(alpha = 0.16f))
            .clickable(enabled = false) {},
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Cabeçalho do drawer
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Menu rápido",
                    color = RestWhite,
                    fontFamily = UrbanistFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(RestGlassItemFill)
                        .border(1.dp, RestGlassItemBorder, CircleShape)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, "Fechar menu", Modifier.size(18.dp), tint = RestWhite)
                }
            }

            // Trocar modo de tela
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DrawerSectionTitle("Trocar modo de tela")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickModeButton(
                        label = "Padrão",
                        icon = Icons.Rounded.Dashboard,
                        active = displayMode == RestDisplayMode.BACKGROUND,
                        modifier = Modifier.weight(1f),
                    ) { onSelectDisplayMode(RestDisplayMode.BACKGROUND) }
                    QuickModeButton(
                        label = "Música",
                        icon = Icons.Rounded.MusicNote,
                        active = displayMode == RestDisplayMode.MUSIC,
                        modifier = Modifier.weight(1f),
                    ) { onSelectDisplayMode(RestDisplayMode.MUSIC) }
                    QuickModeButton(
                        label = "Relógio",
                        icon = Icons.Rounded.Schedule,
                        active = displayMode == RestDisplayMode.CLOCK,
                        modifier = Modifier.weight(1f),
                    ) { onSelectDisplayMode(RestDisplayMode.CLOCK) }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (lyricsEnabled) RestGlassActiveFill else RestGlassItemFill)
                        .border(
                            1.dp,
                            if (lyricsEnabled) RestGlassActiveBorder else RestGlassItemBorder,
                            RoundedCornerShape(50),
                        )
                        .clickable {
                            onToggleLyrics(!lyricsEnabled)
                            onInteraction()
                        }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Rounded.Lyrics,
                        null,
                        Modifier.size(18.dp),
                        tint = if (lyricsEnabled) RestWhite else RestMuted,
                    )
                    Text(
                        text = "Letra da música",
                        color = RestWhite,
                        fontFamily = UrbanistFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (lyricsEnabled) "Ativada" else "Desativada",
                        color = if (lyricsEnabled) RestWhite else RestMuted,
                        fontFamily = UrbanistFamily,
                        fontSize = 12.sp,
                    )
                }
            }

            // Papéis de parede
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DrawerSectionTitle("Papéis de parede")
                QuickWallpaperPresets.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowItems.forEach { (label, preset, icon) ->
                            val selected = background == preset
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) RestGlassActiveFill else RestGlassItemFill)
                                    .border(
                                        1.dp,
                                        if (selected) RestGlassActiveBorder else RestGlassItemBorder,
                                        RoundedCornerShape(50),
                                    )
                                    .clickable { onSelectBackground(preset) }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(icon, null, Modifier.size(17.dp), tint = if (selected) RestWhite else RestMuted)
                                Text(
                                    text = label,
                                    color = RestWhite,
                                    fontFamily = UrbanistFamily,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Casa inteligente
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DrawerSectionTitle("Casa inteligente")
                if (quickDevices.isEmpty()) {
                    Text(
                        text = "Conecte sua casa em Configurações para ver dispositivos aqui.",
                        color = RestMuted,
                        fontFamily = UrbanistFamily,
                        fontSize = 12.sp,
                    )
                } else {
                    quickDevices.forEach { device ->
                        val icon = when (device.domain) {
                            "light" -> Icons.Rounded.Lightbulb
                            "climate" -> Icons.Rounded.AcUnit
                            "fan" -> Icons.Rounded.Air
                            else -> Icons.Rounded.Power
                        }
                        val statusLabel = when {
                            !device.available -> "Offline"
                            device.domain == "light" && device.isOn -> "Ligada"
                            device.domain == "light" -> "Desligada"
                            device.isOn -> "Ligado"
                            else -> "Desligado"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (device.isOn) RestGlassActiveFill else RestGlassItemFill)
                                .border(
                                    1.dp,
                                    if (device.isOn) RestGlassActiveBorder else RestGlassItemBorder,
                                    RoundedCornerShape(50),
                                )
                                .clickable(enabled = device.available) { onToggleDevice(device) }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                icon,
                                null,
                                Modifier.size(18.dp),
                                tint = if (device.isOn) RestWhite else RestMuted,
                            )
                            Text(
                                text = device.name,
                                color = RestWhite,
                                fontFamily = UrbanistFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = statusLabel,
                                color = if (device.isOn) RestWhite else RestMuted,
                                fontFamily = UrbanistFamily,
                                fontSize = 12.sp,
                                fontWeight = if (device.isOn) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Brilho e volume
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DrawerSectionTitle("Brilho e volume")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(RestGlassItemFill)
                        .border(1.dp, RestGlassItemBorder, RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Brightness6, "Brilho", Modifier.size(20.dp), tint = RestAmber)
                        Slider(
                            value = localBrightness,
                            onValueChange = {
                                localBrightness = it
                                onBrightnessChange(it)
                            },
                            valueRange = 0.05f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = RestCyan,
                                activeTrackColor = RestCyan,
                                inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                            ),
                            modifier = Modifier.weight(1f).height(28.dp),
                        )
                        Text(
                            text = "${(localBrightness * 100f).roundToInt()}%",
                            color = RestMuted,
                            fontFamily = UrbanistFamily,
                            fontSize = 11.sp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(34.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val volumeIcon = when {
                            localVolume < 0.5f -> Icons.AutoMirrored.Rounded.VolumeOff
                            localVolume / maxVolume < 0.5f -> Icons.AutoMirrored.Rounded.VolumeDown
                            else -> Icons.AutoMirrored.Rounded.VolumeUp
                        }
                        val isMuted = localVolume < 0.5f
                        Icon(
                            imageVector = volumeIcon,
                            contentDescription = if (isMuted) "Ativar som" else "Silenciar",
                            tint = if (isMuted) RestMuted else RestCyan,
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .clickable {
                                    if (isMuted) applyVolume(lastNonZeroVolume) else applyVolume(0f)
                                },
                        )
                        Slider(
                            value = localVolume,
                            onValueChange = { applyVolume(it) },
                            valueRange = 0f..maxVolume.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = RestCyan,
                                activeTrackColor = RestCyan,
                                inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                            ),
                            modifier = Modifier.weight(1f).height(28.dp),
                        )
                        Text(
                            text = "${((localVolume / maxVolume) * 100f).roundToInt()}%",
                            color = RestMuted,
                            fontFamily = UrbanistFamily,
                            fontSize = 11.sp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(34.dp),
                        )
                    }
                }
            }
        }

        // Rodapé fixo: Wi-Fi + Configurações
        HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Wifi, null, Modifier.size(16.dp), tint = RestCyan)
                val batterySuffix = if (batteryPct >= 0) " · ${if (isCharging) "⚡" else ""}$batteryPct%" else ""
                Text(
                    text = networkLabel + batterySuffix,
                    color = RestMuted,
                    fontFamily = UrbanistFamily,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(RestGlassItemFill)
                    .border(1.dp, RestGlassItemBorder, CircleShape)
                    .clickable(onClick = onOpenSettings),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Settings, "Configurações", Modifier.size(18.dp), tint = RestWhite)
            }
        }
    }
}

@Composable
private fun DrawerSectionTitle(text: String) {
    Text(
        text = text,
        color = RestMuted,
        fontFamily = UrbanistFamily,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
private fun QuickModeButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(50))
            .background(if (active) RestGlassActiveFill else RestGlassItemFill)
            .border(
                1.dp,
                if (active) RestGlassActiveBorder else RestGlassItemBorder,
                RoundedCornerShape(50),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            icon,
            null,
            Modifier.size(15.dp),
            tint = if (active) RestWhite else RestCyan,
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = RestWhite,
            fontFamily = UrbanistFamily,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun restWeatherIcon(weather: WeatherSnapshot): ImageVector = when (weather.conditionKind) {
    WeatherConditionKind.CLEAR_DAY -> Icons.Rounded.WbSunny
    WeatherConditionKind.CLEAR_NIGHT -> Icons.Rounded.NightsStay
    WeatherConditionKind.RAIN, WeatherConditionKind.STORM -> Icons.Rounded.WaterDrop
    WeatherConditionKind.SNOW -> Icons.Rounded.AcUnit
    WeatherConditionKind.CLOUDY, WeatherConditionKind.FOG -> Icons.Rounded.Cloud
    else -> Icons.Rounded.WbCloudy
}

private fun readNetworkStatusLabel(context: Context): String {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return "Offline"
    val caps = cm.activeNetwork?.let(cm::getNetworkCapabilities) ?: return "Offline"
    return when {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi conectado"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Dados móveis"
        else -> "Online"
    }
}

@Composable
private fun RestMusicBackdrop(
    playback: SpotifyPlayback?,
    fallbackBackground: RestBackground,
    protectOled: Boolean,
    driftX: Float,
    driftY: Float,
) {
    val artUrl = playback?.albumArtUrl?.takeIf { it.isNotBlank() }
    val driftMod = Modifier.fillMaxSize().graphicsLayer {
        if (protectOled) {
            scaleX = 1.12f
            scaleY = 1.12f
            translationX = size.width * driftX * 0.006f
            translationY = size.height * driftY * 0.006f
        } else {
            scaleX = 1.08f
            scaleY = 1.08f
        }
    }.blur(56.dp)

    if (artUrl != null) {
        AsyncImage(
            model = artUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = driftMod,
        )
    } else {
        Image(
            painter = painterResource(fallbackBackground.drawableRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = driftMod,
        )
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
}

@Composable
private fun RestMusicContent(
    clockText: String,
    shortDate: String,
    weather: WeatherSnapshot?,
    playback: SpotifyPlayback?,
    lyricsEnabled: Boolean,
    lyricsState: TrackLyricsState,
    onSpotifyControl: (String) -> Unit,
    onSpotifySeek: (Long) -> Unit,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var now by remember(playback?.syncedAt) { mutableLongStateOf(System.currentTimeMillis()) }
    var scrubbingFraction by remember(playback?.trackId) { mutableStateOf<Float?>(null) }
    var optimisticSeekMs by remember(playback?.trackId, playback?.syncedAt) { mutableStateOf<Long?>(null) }
    var optimisticSeekAt by remember(playback?.trackId, playback?.syncedAt) { mutableLongStateOf(0L) }

    LaunchedEffect(playback?.trackId, playback?.isPlaying, playback?.syncedAt, lyricsEnabled) {
        val track = playback ?: return@LaunchedEffect
        val tickMs = if (lyricsEnabled) 250L else 1_000L
        while (track.isPlaying && now - track.syncedAt + track.progressMs < track.durationMs) {
            delay(tickMs)
            now = System.currentTimeMillis()
        }
    }
    val durationMs = playback?.durationMs?.coerceAtLeast(0L) ?: 0L
    val liveElapsedMs = if (playback != null) {
        val basePos = optimisticSeekMs ?: playback.progressMs
        val baseAt = if (optimisticSeekMs != null) optimisticSeekAt else playback.syncedAt
        (basePos + if (playback.isPlaying) (now - baseAt).coerceAtLeast(0L) else 0L)
            .coerceIn(0L, durationMs)
    } else 0L
    val previewFraction = scrubbingFraction
    val displayFraction = previewFraction
        ?: if (durationMs > 0L) (liveElapsedMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val displayElapsedMs = if (previewFraction != null && durationMs > 0L) {
        (previewFraction * durationMs).toLong().coerceIn(0L, durationMs)
    } else liveElapsedMs
    val isPlaying = playback?.isPlaying == true

    fun handleScrub(fraction: Float) {
        scrubbingFraction = fraction.coerceIn(0f, 1f)
        onInteraction()
    }

    fun handleScrubEnd(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        scrubbingFraction = null
        if (durationMs > 0L) {
            val targetMs = (clamped * durationMs).toLong().coerceIn(0L, durationMs)
            val stamp = System.currentTimeMillis()
            optimisticSeekMs = targetMs
            optimisticSeekAt = stamp
            now = stamp
            onInteraction()
            onSpotifySeek(targetMs)
        }
    }

    BoxWithConstraints(modifier) {
        // Hora, clima e data no canto superior direito
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 18.dp, end = 24.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = clockText,
                color = RestWhite,
                fontFamily = UrbanistFamily,
                fontSize = 52.sp,
                lineHeight = 52.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = (-1.0).sp,
                maxLines = 1,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (weather != null) {
                    Icon(restWeatherIcon(weather), null, Modifier.size(15.dp), tint = RestAmber)
                    Text(
                        text = "${weather.tempC}°",
                        color = RestWhite,
                        fontFamily = UrbanistFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text("·", color = RestMuted, fontSize = 13.sp)
                }
                Text(
                    text = shortDate,
                    color = RestWhite.copy(alpha = 0.88f),
                    fontFamily = UrbanistFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        if (lyricsEnabled) {
            val leftWidth = (maxWidth * 0.36f).coerceIn(280.dp, 400.dp)
            val coverSize = minOf(maxHeight * 0.38f, 200.dp).coerceIn(136.dp, 200.dp)
            val centerGap = (maxWidth * 0.11f).coerceIn(64.dp, 140.dp)

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 76.dp, end = 24.dp, top = 84.dp, bottom = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(centerGap),
            ) {
                // Coluna esquerda: capa em cima + metadados, progresso interativo e controles
                Column(
                    modifier = Modifier.width(leftWidth),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(coverSize)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        val artUrl = playback?.albumArtUrl
                        if (!artUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = artUrl,
                                contentDescription = "Capa do álbum",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(Icons.Rounded.MusicNote, null, Modifier.size(coverSize * 0.36f), tint = RestWhite.copy(alpha = 0.7f))
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    val album = playback?.albumName?.takeIf { it.isNotBlank() }
                    if (album != null) {
                        Text(
                            text = album,
                            color = RestWhite.copy(alpha = 0.80f),
                            fontFamily = UrbanistFamily,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = playback?.trackName?.takeIf { it.isNotBlank() } ?: "Sem reprodução",
                        color = RestWhite,
                        fontFamily = UrbanistFamily,
                        fontSize = 32.sp,
                        lineHeight = 36.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val artist = playback?.artistName?.takeIf { it.isNotBlank() }
                    if (artist != null) {
                        Text(
                            text = artist,
                            color = RestWhite,
                            fontFamily = UrbanistFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "Spotify",
                        color = RestWhite.copy(alpha = 0.76f),
                        fontFamily = UrbanistFamily,
                        fontSize = 13.sp,
                        maxLines = 1,
                    )

                    Spacer(Modifier.height(4.dp))

                    RestMusicSeekBar(
                        fraction = displayFraction,
                        isDragging = previewFraction != null,
                        enabled = durationMs > 0L,
                        onScrub = ::handleScrub,
                        onScrubEnd = ::handleScrubEnd,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatTrackTime(displayElapsedMs),
                            color = RestWhite.copy(alpha = 0.82f),
                            fontFamily = UrbanistFamily,
                            fontSize = 11.sp,
                        )
                        Text(
                            text = formatTrackTime(durationMs),
                            color = RestWhite.copy(alpha = 0.82f),
                            fontFamily = UrbanistFamily,
                            fontSize = 11.sp,
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    // Controles Liquid Glass
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RestMusicCircleButton(
                            icon = Icons.Rounded.SkipPrevious,
                            label = "Faixa anterior",
                            size = 38.dp,
                            iconSize = 20.dp,
                        ) { onSpotifyControl("faixa anterior") }
                        RestMusicCircleButton(
                            icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            label = if (isPlaying) "Pausar" else "Tocar",
                            size = 46.dp,
                            iconSize = 24.dp,
                            primary = true,
                        ) { onSpotifyControl(if (isPlaying) "pausar" else "tocar") }
                        RestMusicCircleButton(
                            icon = Icons.Rounded.SkipNext,
                            label = "Próxima faixa",
                            size = 38.dp,
                            iconSize = 20.dp,
                        ) { onSpotifyControl("próxima faixa") }
                    }
                }

                // Coluna direita: letra sincronizada (6 linhas)
                RestSyncedLyricsPane(
                    lyricsState = lyricsState,
                    elapsedMs = displayElapsedMs,
                    hasTrack = !playback?.trackName.isNullOrBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(top = 12.dp, bottom = 12.dp),
                )
            }
        } else {
            val coverSize = minOf(maxHeight * 0.48f, maxWidth * 0.28f).coerceIn(136.dp, 240.dp)

            // Capa + informações + barra de progresso interativa + controles no centro-esquerda
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 32.dp, end = 32.dp, top = 28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(coverSize)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    val artUrl = playback?.albumArtUrl
                    if (!artUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = artUrl,
                            contentDescription = "Capa do álbum",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(Icons.Rounded.MusicNote, null, Modifier.size(coverSize * 0.36f), tint = RestWhite.copy(alpha = 0.7f))
                    }
                }

                Column(
                    modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    val album = playback?.albumName?.takeIf { it.isNotBlank() }
                    if (album != null) {
                        Text(
                            text = album,
                            color = RestWhite.copy(alpha = 0.82f),
                            fontFamily = UrbanistFamily,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = playback?.trackName?.takeIf { it.isNotBlank() } ?: "Sem reprodução",
                        color = RestWhite,
                        fontFamily = UrbanistFamily,
                        fontSize = 36.sp,
                        lineHeight = 40.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val artist = playback?.artistName?.takeIf { it.isNotBlank() }
                    if (artist != null) {
                        Text(
                            text = artist,
                            color = RestWhite,
                            fontFamily = UrbanistFamily,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "Spotify",
                        color = RestWhite.copy(alpha = 0.78f),
                        fontFamily = UrbanistFamily,
                        fontSize = 13.sp,
                        maxLines = 1,
                    )

                    Spacer(Modifier.height(4.dp))

                    RestMusicSeekBar(
                        fraction = displayFraction,
                        isDragging = previewFraction != null,
                        enabled = durationMs > 0L,
                        onScrub = ::handleScrub,
                        onScrubEnd = ::handleScrubEnd,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatTrackTime(displayElapsedMs),
                            color = RestWhite.copy(alpha = 0.82f),
                            fontFamily = UrbanistFamily,
                            fontSize = 11.sp,
                        )
                        Text(
                            text = formatTrackTime(durationMs),
                            color = RestWhite.copy(alpha = 0.82f),
                            fontFamily = UrbanistFamily,
                            fontSize = 11.sp,
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    // Controles Liquid Glass
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RestMusicCircleButton(
                            icon = Icons.Rounded.SkipPrevious,
                            label = "Faixa anterior",
                            size = 38.dp,
                            iconSize = 20.dp,
                        ) { onSpotifyControl("faixa anterior") }
                        RestMusicCircleButton(
                            icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            label = if (isPlaying) "Pausar" else "Tocar",
                            size = 46.dp,
                            iconSize = 24.dp,
                            primary = true,
                        ) { onSpotifyControl(if (isPlaying) "pausar" else "tocar") }
                        RestMusicCircleButton(
                            icon = Icons.Rounded.SkipNext,
                            label = "Próxima faixa",
                            size = 38.dp,
                            iconSize = 20.dp,
                        ) { onSpotifyControl("próxima faixa") }
                    }
                }
            }
        }
    }
}

@Composable
private fun RestMusicSeekBar(
    fraction: Float,
    isDragging: Boolean,
    enabled: Boolean,
    onScrub: (Float) -> Unit,
    onScrubEnd: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val density = LocalDensity.current
    val thumbSize = if (isDragging) 15.dp else 12.dp
    val trackHeight = if (isDragging) 6.dp else 4.dp
    var barWidthPx by remember { mutableFloatStateOf(1f) }
    var lastDragFraction by remember { mutableFloatStateOf(clamped) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
            .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val target = (offset.x / barWidthPx).coerceIn(0f, 1f)
                    onScrubEnd(target)
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val target = (offset.x / barWidthPx).coerceIn(0f, 1f)
                        lastDragFraction = target
                        onScrub(target)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val target = (change.position.x / barWidthPx).coerceIn(0f, 1f)
                        lastDragFraction = target
                        onScrub(target)
                    },
                    onDragEnd = {
                        onScrubEnd(lastDragFraction)
                    },
                    onDragCancel = {
                        onScrubEnd(lastDragFraction)
                    },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.25f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(clamped)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White),
            )
        }
        if (enabled) {
            val thumbPx = with(density) { thumbSize.toPx() }
            val offsetX = ((barWidthPx - thumbPx) * clamped).coerceAtLeast(0f).roundToInt()
            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetX, 0) }
                    .size(thumbSize)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}

@Composable
private fun RestSyncedLyricsPane(
    lyricsState: TrackLyricsState,
    elapsedMs: Long,
    hasTrack: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart,
    ) {
        when {
            !hasTrack -> Text(
                text = "Reproduza uma música no Spotify para ver a letra",
                color = RestMuted,
                fontFamily = UrbanistFamily,
                fontSize = 16.sp,
            )
            lyricsState is TrackLyricsState.Loading -> Text(
                text = "Buscando letra…",
                color = RestMuted,
                fontFamily = UrbanistFamily,
                fontSize = 16.sp,
            )
            lyricsState is TrackLyricsState.Loaded && lyricsState.instrumental -> Text(
                text = "Música instrumental",
                color = RestWhite.copy(alpha = 0.78f),
                fontFamily = UrbanistFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
            )
            lyricsState is TrackLyricsState.Loaded && lyricsState.syncedLines.isNotEmpty() -> {
                val lines = lyricsState.syncedLines
                val activeIndex = LrcParser.activeLineIndex(lines, elapsedMs)
                val window = LrcParser.visibleWindow(lines.size, activeIndex, above = 2, below = 3)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    for (index in window) {
                        val line = lines[index]
                        val isActive = index == activeIndex
                        val distance = if (activeIndex < 0) 2 else abs(index - activeIndex)
                        val alpha = when {
                            isActive -> 1f
                            distance == 1 -> 0.64f
                            else -> 0.50f
                        }
                        Text(
                            text = line.text,
                            color = RestWhite.copy(alpha = alpha),
                            fontFamily = UrbanistFamily,
                            fontSize = if (isActive) 23.sp else 17.sp,
                            lineHeight = if (isActive) 30.sp else 23.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            lyricsState is TrackLyricsState.Loaded && lyricsState.plainLines.isNotEmpty() -> {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(lyricsState.plainLines) { _, line ->
                        Text(
                            text = line,
                            color = RestWhite.copy(alpha = 0.84f),
                            fontFamily = UrbanistFamily,
                            fontSize = 18.sp,
                            lineHeight = 24.sp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            else -> Text(
                text = "Letra não encontrada para esta faixa",
                color = RestMuted,
                fontFamily = UrbanistFamily,
                fontSize = 16.sp,
            )
        }
    }
}

@Composable
private fun RestMusicCircleButton(
    icon: ImageVector,
    label: String,
    size: androidx.compose.ui.unit.Dp,
    iconSize: androidx.compose.ui.unit.Dp,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (primary) RestGlassActiveFill else RestGlassItemFill)
            .border(
                width = if (primary) 1.5.dp else 1.dp,
                color = if (primary) RestGlassActiveBorder else RestGlassBorder,
                shape = CircleShape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, Modifier.size(iconSize), tint = RestWhite)
    }
}

private fun formatTrackTime(ms: Long): String {
    val totalSeconds = (ms / 1_000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
