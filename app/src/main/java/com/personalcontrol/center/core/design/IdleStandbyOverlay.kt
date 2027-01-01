package com.personalcontrol.center.core.design

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import com.personalcontrol.center.core.common.rememberMediaVolumeController
import androidx.compose.foundation.layout.widthIn
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.util.Base64
import android.util.Log
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.pager.PagerState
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
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.personalcontrol.center.R
import com.personalcontrol.center.core.common.BrazilRadioState
import com.personalcontrol.center.core.common.MuseVoiceRecorder
import com.personalcontrol.center.core.common.TimeFormatters
import com.personalcontrol.center.core.common.VoiceCapture
import com.personalcontrol.center.core.common.VoicePhase
import com.personalcontrol.center.core.common.VoiceRecorderPhase
import com.personalcontrol.center.core.common.WavAudioEncoder
import com.personalcontrol.center.core.datastore.RestAnalogClockColor
import com.personalcontrol.center.core.datastore.RestBackground
import com.personalcontrol.center.core.datastore.RestClockFont
import com.personalcontrol.center.core.datastore.RestClockScale
import com.personalcontrol.center.core.datastore.RestClockStyle
import com.personalcontrol.center.core.datastore.RestClockWeight
import com.personalcontrol.center.core.datastore.RestDisplayMode
import com.personalcontrol.center.core.datastore.RestTimeSize
import com.personalcontrol.center.domain.model.CalendarEvent
import com.personalcontrol.center.domain.model.SpotifyPlayback
import com.personalcontrol.center.integrations.muse.gadget.MuseConnectionStatus
import com.personalcontrol.center.integrations.muse.gadget.MuseGadgetUiState
import com.personalcontrol.center.integrations.muse.gadget.MuseScreenCard
import com.personalcontrol.center.integrations.spotify.LrcParser
import com.personalcontrol.center.integrations.spotify.TrackLyricsState
import com.personalcontrol.center.integrations.weather.WeatherConditionKind
import com.personalcontrol.center.integrations.weather.WeatherSnapshot
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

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
    clockStyle: RestClockStyle = RestClockStyle.DIGITAL,
    analogClockColor: RestAnalogClockColor = RestAnalogClockColor.AZUL,
    clockFont: RestClockFont = RestClockFont.FREDOKA,
    clockScale: RestClockScale = RestClockScale.NORMAL,
    clockWeight: RestClockWeight = RestClockWeight.BOLD,
    onClockStyleChange: (RestClockStyle) -> Unit = {},
    onAnalogClockColorChange: (RestAnalogClockColor) -> Unit = {},
    onClockFontChange: (RestClockFont) -> Unit = {},
    onClockScaleChange: (RestClockScale) -> Unit = {},
    onClockWeightChange: (RestClockWeight) -> Unit = {},
    onSpotifySeek: (Long) -> Unit = {},
    onOpenSpotifyApp: () -> Unit = {},
    radioState: BrazilRadioState = BrazilRadioState(),
    onRadioToggle: () -> Unit = {},
    onRadioPrevious: () -> Unit = {},
    onRadioNext: () -> Unit = {},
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
    onBrightnessPreview: (Float) -> Unit = onBrightnessChange,
    onBrightnessCommit: (Float) -> Unit = onBrightnessChange,
    onNightModeToggle: (Boolean) -> Unit = {},
    onNavigateModule: (String) -> Unit = {},
    museState: MuseGadgetUiState = MuseGadgetUiState(),
    onMuseCardButton: (String, String) -> Unit = { _, _ -> },
    onMuseDismissCard: () -> Unit = {},
    onMuseDismissReplyCard: () -> Unit = {},
    onSendMuseMessage: suspend (String) -> Result<Unit> = { Result.failure(IllegalStateException("Muse indisponível")) },
    onSendMuseVoice: suspend (ByteArray, Long) -> Result<Unit> = { _, _ -> Result.failure(IllegalStateException("Áudio indisponível")) },
    onOpenMuseChat: () -> Unit = {},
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
                        val down = awaitFirstDown(requireUnconsumed = false)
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
                val targetMode = allDisplayModes[page]
                val targetClockMode = targetMode == RestDisplayMode.CLOCK
                val targetMusicMode = targetMode == RestDisplayMode.MUSIC
                val targetMuseMode = targetMode == RestDisplayMode.MUSE
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val pageOffset = abs((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
                            val scale = 1f - pageOffset * 0.025f
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - pageOffset * 0.16f
                        },
                ) {
                    if (targetMuseMode) {
                        RestMuseBackdrop(
                            museState = museState,
                            protectOled = protectOled && !drawerOpen,
                            driftX = driftX,
                            driftY = driftY,
                        )
                    } else if (targetMusicMode) {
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
                    } else if (targetClockMode && clockStyle == RestClockStyle.ANALOG) {
                        RestAnalogClockContent(
                            analogColor = analogClockColor,
                            clockFont = clockFont,
                            clockScale = clockScale,
                            clockWeight = clockWeight,
                            weather = weather,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        val clockBgColor = Color(analogClockColor.bgArgb)
                        val isLightClockBg = clockBgColor.luminance() > 0.45f
                        val digitalInk = Color(analogClockColor.digitalInkArgb)
                        val digitalMuted = digitalInk.copy(alpha = 0.72f)
                        var colonVisible by remember { mutableStateOf(true) }
                        LaunchedEffect(Unit) {
                            while (true) {
                                val nowMs = System.currentTimeMillis()
                                colonVisible = ((nowMs / 1_000L) % 2L) == 0L
                                delay((1_000L - nowMs % 1_000L).coerceAtLeast(100L))
                            }
                        }
                        val colonAlpha by animateFloatAsState(
                            targetValue = if (colonVisible) 0.90f else 0.0f,
                            animationSpec = tween(durationMillis = 120),
                            label = "digitalClockColonBlink",
                        )
                        val colonColor = digitalInk.copy(alpha = colonAlpha)
                        val weatherIconTint = if (isLightClockBg) Color(0xFFB45309) else RestAmber
                        val selectedFontFamily = clockFont.toFontFamily()
                        val selectedWeight = FontWeight(clockWeight.weightValue)
                        BoxWithConstraints(
                            Modifier.fillMaxSize().background(clockBgColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            val baseDp = minOf(maxHeight.value * 0.56f, maxWidth.value * 0.25f) * clockScale.factor
                            val clampedDp = baseDp.coerceIn(48f, minOf(maxHeight.value * 0.76f, maxWidth.value * 0.31f))
                            val clockSize = (clampedDp / density.fontScale).sp
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    buildAnnotatedString {
                                        clockText.forEach { ch ->
                                            if (ch == ':') withStyle(SpanStyle(color = colonColor)) { append(ch) }
                                            else append(ch)
                                        }
                                    },
                                    fontSize = clockSize,
                                    lineHeight = clockSize,
                                    fontWeight = selectedWeight,
                                    fontFamily = selectedFontFamily,
                                    color = digitalInk,
                                    letterSpacing = (-clockSize.value * 0.025f).sp,
                                    softWrap = false,
                                    maxLines = 1,
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    weather?.let {
                                        Icon(restWeatherIcon(it), null, Modifier.size(16.dp), tint = weatherIconTint)
                                        Text("${it.tempC}°", color = digitalInk, fontFamily = selectedFontFamily, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                        Text("·", color = digitalMuted, fontSize = 14.sp)
                                    }
                                    Text(shortDate, color = digitalMuted, fontFamily = selectedFontFamily, fontSize = 14.sp)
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
                        // Foto de perfil (Configurações) — canto superior direito (oculto nos modos Música e Muse)
                        if (!targetMusicMode && !targetMuseMode) {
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
                                onOpenAlbumArt = onOpenSpotifyApp,
                                onInteraction = onInteraction,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        // Modo Muse em tela cheia (palco livre da Muse + toque para ouvir/enviar com animações)
                        if (targetMuseMode) {
                            RestMuseContent(
                                clockText = clockText,
                                shortDate = shortDate,
                                weather = weather,
                                museState = museState,
                                isPageActive = visible && !drawerOpen && pagerState.currentPage == page,
                                onInteraction = onInteraction,
                                onSendMessage = onSendMuseMessage,
                                onSendVoice = onSendMuseVoice,
                                onCardButton = { id, label ->
                                    onInteraction()
                                    onMuseCardButton(id, label)
                                },
                                onDismissCard = {
                                    onInteraction()
                                    onMuseDismissCard()
                                },
                                onDismissReplyCard = {
                                    onInteraction()
                                    onMuseDismissReplyCard()
                                },
                                onOpenChat = {
                                    onInteraction()
                                    drawerOpen = false
                                    onOpenMuseChat()
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        // Bloco inferior esquerdo: clima, data, hora grande e setinhas de papel de parede
                        if (!targetClockMode && !targetMusicMode && !targetMuseMode) {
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

                        // Player compacto Liquid Glass no canto inferior direito (Rádio ao vivo ou Spotify)
                        val activeRadioStation = radioState.currentStation.takeIf { radioState.playing }
                        if (!targetMusicMode && !targetMuseMode && activeRadioStation != null) {
                            val radioSubtitle = radioState.nowPlayingTitle?.takeIf { it.isNotBlank() }
                                ?: activeRadioStation.state.ifBlank { "Rádio ao vivo" }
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
                                                    if (total < 0) onRadioNext() else onRadioPrevious()
                                                }
                                            },
                                            onDragCancel = { total = 0f },
                                        )
                                    }
                                    .clickable { onRadioToggle() }
                                    .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.12f))
                                        .border(1.dp, Color(0xFF4ADE80).copy(alpha = 0.7f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Radio, null, Modifier.size(18.dp), tint = Color(0xFF4ADE80))
                                    if (activeRadioStation.favicon.isNotBlank()) {
                                        AsyncImage(
                                            model = activeRadioStation.favicon,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                                        )
                                    }
                                }
                                Column(Modifier.weight(1f, fill = false)) {
                                    Text(
                                        text = activeRadioStation.name,
                                        color = RestWhite,
                                        fontFamily = UrbanistFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = radioSubtitle,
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
                                        .clickable { onRadioToggle() },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (radioState.buffering) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                            color = RestWhite,
                                        )
                                    } else {
                                        Icon(Icons.Rounded.Pause, "Pausar rádio", Modifier.size(16.dp), tint = RestWhite)
                                    }
                                }
                            }
                        } else if (!targetMusicMode && !targetMuseMode && playback?.isPlaying == true) {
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
            val activeClockBg = displayMode == RestDisplayMode.CLOCK
            val isLightClockBg = activeClockBg && Color(analogClockColor.bgArgb).luminance() > 0.45f
            val menuBg = if (isLightClockBg) Color.Black.copy(alpha = 0.12f) else if (activeClockBg) Color.Black.copy(alpha = 0.24f) else RestGlassFill
            val menuBorder = if (isLightClockBg) Color.Black.copy(alpha = 0.16f) else RestGlassBorder
            val menuInk = if (isLightClockBg) Color(analogClockColor.digitalInkArgb) else RestWhite
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(18.dp)
                    .offset(x = (driftX * 4).dp, y = (driftY * 3).dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(menuBg)
                    .border(1.dp, menuBorder, CircleShape)
                    .clickable {
                        onInteraction()
                        drawerOpen = true
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Menu, "Abrir menu rápido", Modifier.size(20.dp), tint = menuInk)
            }

            // Indicador transitório de troca de modo (isolado para não recompor todo o overlay durante o swipe)
            RestModeIndicatorPill(
                pagerState = pagerState,
                allDisplayModes = allDisplayModes,
                showModeIndicator = showModeIndicator,
                drawerOpen = drawerOpen,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 20.dp),
            )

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
                    clockStyle = clockStyle,
                    analogClockColor = analogClockColor,
                    clockFont = clockFont,
                    clockScale = clockScale,
                    clockWeight = clockWeight,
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
                    onSelectClockStyle = { style ->
                        onClockStyleChange(style)
                        onInteraction()
                    },
                    onSelectAnalogClockColor = { color ->
                        onAnalogClockColorChange(color)
                        onInteraction()
                    },
                    onSelectClockFont = { font ->
                        onClockFontChange(font)
                        onInteraction()
                    },
                    onSelectClockScale = { scale ->
                        onClockScaleChange(scale)
                        onInteraction()
                    },
                    onSelectClockWeight = { weight ->
                        onClockWeightChange(weight)
                        onInteraction()
                    },
                    onToggleLyrics = onToggleLyrics,
                    onSelectBackground = onSelectBackground,
                    onToggleDevice = onToggleDevice,
                    onBrightnessPreview = onBrightnessPreview,
                    onBrightnessCommit = onBrightnessCommit,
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
private fun RestModeIndicatorPill(
    pagerState: PagerState,
    allDisplayModes: List<RestDisplayMode>,
    showModeIndicator: Boolean,
    drawerOpen: Boolean,
    modifier: Modifier = Modifier,
) {
    val isScrolling by remember { derivedStateOf { pagerState.isScrollInProgress } }
    val indicatorIdx by remember(allDisplayModes.size) {
        derivedStateOf {
            (if (pagerState.isScrollInProgress) pagerState.targetPage else pagerState.currentPage)
                .coerceIn(allDisplayModes.indices)
        }
    }
    val indicatorMode = allDisplayModes[indicatorIdx]
    AnimatedVisibility(
        visible = (showModeIndicator || isScrolling) && !drawerOpen,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(300)),
        modifier = modifier,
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
}

@Composable
private fun RestAnalogClockContent(
    analogColor: RestAnalogClockColor,
    clockFont: RestClockFont,
    clockScale: RestClockScale,
    clockWeight: RestClockWeight,
    weather: WeatherSnapshot?,
    modifier: Modifier = Modifier,
) {
    val bgColor = Color(analogColor.bgArgb)
    val numeralColor = Color(analogColor.numeralArgb)
    val handColor = Color(analogColor.handArgb)
    val selectedFontFamily = clockFont.toFontFamily()
    val selectedWeight = FontWeight(clockWeight.weightValue)
    val locale = remember { Locale.forLanguageTag("pt-BR") }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay((1_000L - nowMs % 1_000L).coerceAtLeast(100L))
        }
    }

    val cal = remember(nowMs / 1_000L) {
        Calendar.getInstance().apply { timeInMillis = nowMs }
    }
    val hour = cal.get(Calendar.HOUR)
    val minute = cal.get(Calendar.MINUTE)
    val second = cal.get(Calendar.SECOND)
    val dateTag = remember(nowMs / 60_000L) {
        val raw = SimpleDateFormat("EEE dd", locale).format(Date(nowMs)).replace(".", "").uppercase(locale)
        if (weather != null) "$raw · ${weather.tempC}°" else raw
    }

    BoxWithConstraints(
        modifier = modifier.background(bgColor),
    ) {
        val dialDp = minOf(maxWidth, maxHeight) * 0.88f
        val density = LocalDensity.current
        val numeralSp = (dialDp.value * 0.33f * clockScale.factor / density.fontScale).sp
        val numeralStyle = TextStyle(
            fontFamily = selectedFontFamily,
            fontWeight = selectedWeight,
            fontSize = numeralSp,
            lineHeight = numeralSp,
            color = numeralColor,
            letterSpacing = (-numeralSp.value * 0.04f).sp,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.Both,
            ),
        )

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(dialDp),
            contentAlignment = Alignment.Center,
        ) {
            // Numeral 12 (top center, clustered tight around center pivot)
            Text(
                text = "12",
                style = numeralStyle,
                modifier = Modifier.offset(y = -dialDp * 0.255f),
            )
            // Numeral 6 (bottom center)
            Text(
                text = "6",
                style = numeralStyle,
                modifier = Modifier.offset(y = dialDp * 0.275f),
            )
            // Numeral 9 (left center)
            Text(
                text = "9",
                style = numeralStyle,
                modifier = Modifier.offset(x = -dialDp * 0.275f, y = dialDp * 0.01f),
            )
            // Numeral 3 (right center)
            Text(
                text = "3",
                style = numeralStyle,
                modifier = Modifier.offset(x = dialDp * 0.265f, y = dialDp * 0.01f),
            )

            // Clock hands & hollow center ring pivot
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val center = Offset(cx, cy)
                val radius = size.minDimension * 0.5f

                val hourAngleRad = (((hour % 12) + minute / 60f) * 30f - 90f) * (PI / 180.0)
                val minAngleRad = ((minute + second / 60f) * 6f - 90f) * (PI / 180.0)
                val secAngleRad = (second * 6f - 90f) * (PI / 180.0)

                val hx = cos(hourAngleRad).toFloat()
                val hy = sin(hourAngleRad).toFloat()
                val mx = cos(minAngleRad).toFloat()
                val my = sin(minAngleRad).toFloat()
                val sx = cos(secAngleRad).toFloat()
                val sy = sin(secAngleRad).toFloat()

                // Hour hand (thin stem + fat rounded white capsule)
                drawLine(
                    color = handColor,
                    start = Offset(cx + hx * radius * 0.04f, cy + hy * radius * 0.04f),
                    end = Offset(cx + hx * radius * 0.14f, cy + hy * radius * 0.14f),
                    strokeWidth = radius * 0.032f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = handColor,
                    start = Offset(cx + hx * radius * 0.13f, cy + hy * radius * 0.13f),
                    end = Offset(cx + hx * radius * 0.40f, cy + hy * radius * 0.40f),
                    strokeWidth = radius * 0.088f,
                    cap = StrokeCap.Round,
                )

                // Minute hand (thin stem + medium rounded white capsule)
                drawLine(
                    color = handColor,
                    start = Offset(cx + mx * radius * 0.04f, cy + my * radius * 0.04f),
                    end = Offset(cx + mx * radius * 0.14f, cy + my * radius * 0.14f),
                    strokeWidth = radius * 0.026f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = handColor,
                    start = Offset(cx + mx * radius * 0.13f, cy + my * radius * 0.13f),
                    end = Offset(cx + mx * radius * 0.62f, cy + my * radius * 0.62f),
                    strokeWidth = radius * 0.056f,
                    cap = StrokeCap.Round,
                )

                // Second hand (slim white needle + tail dot)
                val tailTip = Offset(cx - sx * radius * 0.13f, cy - sy * radius * 0.13f)
                drawLine(
                    color = handColor,
                    start = tailTip,
                    end = Offset(cx + sx * radius * 0.72f, cy + sy * radius * 0.72f),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = handColor,
                    radius = radius * 0.020f,
                    center = tailTip,
                )

                // Hollow center pivot ring
                drawCircle(
                    color = handColor,
                    radius = radius * 0.046f,
                    center = center,
                )
                drawCircle(
                    color = bgColor,
                    radius = radius * 0.025f,
                    center = center,
                )
            }
        }

        // Tiny bottom-left date + temperature tag
        Text(
            text = dateTag,
            color = numeralColor.copy(alpha = 0.88f),
            fontFamily = selectedFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, bottom = 12.dp),
        )
    }
}

@Composable
private fun RestQuickMenuDrawer(
    background: RestBackground,
    displayMode: RestDisplayMode,
    clockStyle: RestClockStyle,
    analogClockColor: RestAnalogClockColor,
    clockFont: RestClockFont,
    clockScale: RestClockScale,
    clockWeight: RestClockWeight,
    lyricsEnabled: Boolean,
    quickDevices: List<RestQuickDevice>,
    brightness: Float,
    networkLabel: String,
    batteryPct: Int,
    isCharging: Boolean,
    onClose: () -> Unit,
    onSelectDisplayMode: (RestDisplayMode) -> Unit,
    onSelectClockStyle: (RestClockStyle) -> Unit,
    onSelectAnalogClockColor: (RestAnalogClockColor) -> Unit,
    onSelectClockFont: (RestClockFont) -> Unit,
    onSelectClockScale: (RestClockScale) -> Unit,
    onSelectClockWeight: (RestClockWeight) -> Unit,
    onToggleLyrics: (Boolean) -> Unit,
    onSelectBackground: (RestBackground) -> Unit,
    onToggleDevice: (RestQuickDevice) -> Unit,
    onBrightnessPreview: (Float) -> Unit,
    onBrightnessCommit: (Float) -> Unit,
    onInteraction: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var localBrightness by remember { mutableFloatStateOf(brightness.coerceIn(0.05f, 1f)) }
    var draggingBrightness by remember { mutableStateOf(false) }
    LaunchedEffect(brightness, draggingBrightness) {
        if (!draggingBrightness) {
            localBrightness = brightness.coerceIn(0.05f, 1f)
        }
    }
    val volumeController = rememberMediaVolumeController(onUserInteraction = onInteraction)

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

            // Trocar modo de tela (grade 2×2)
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
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickModeButton(
                        label = "Relógio",
                        icon = Icons.Rounded.Schedule,
                        active = displayMode == RestDisplayMode.CLOCK,
                        modifier = Modifier.weight(1f),
                    ) { onSelectDisplayMode(RestDisplayMode.CLOCK) }
                    QuickModeButton(
                        label = "Muse",
                        icon = Icons.Rounded.AutoAwesome,
                        active = displayMode == RestDisplayMode.MUSE,
                        modifier = Modifier.weight(1f),
                    ) { onSelectDisplayMode(RestDisplayMode.MUSE) }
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

            // Tipo de relógio (Digital / Analógico) + cores + fonte + tamanho + grossura
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DrawerSectionTitle("Relógio")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickModeButton(
                        label = "Digital",
                        icon = Icons.Rounded.Timer,
                        active = clockStyle == RestClockStyle.DIGITAL,
                        modifier = Modifier.weight(1f),
                    ) { onSelectClockStyle(RestClockStyle.DIGITAL) }
                    QuickModeButton(
                        label = "Analógico",
                        icon = Icons.Rounded.Schedule,
                        active = clockStyle == RestClockStyle.ANALOG,
                        modifier = Modifier.weight(1f),
                    ) { onSelectClockStyle(RestClockStyle.ANALOG) }
                }
                Text(
                    text = "Cor",
                    color = RestMuted,
                    fontFamily = UrbanistFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
                RestAnalogClockColor.entries.chunked(3).forEach { rowColors ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        rowColors.forEach { swatch ->
                            val selected = analogClockColor == swatch
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) RestGlassActiveFill else RestGlassItemFill)
                                    .border(
                                        1.dp,
                                        if (selected) RestGlassActiveBorder else RestGlassItemBorder,
                                        RoundedCornerShape(50),
                                    )
                                    .clickable { onSelectAnalogClockColor(swatch) }
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(13.dp)
                                        .clip(CircleShape)
                                        .background(Color(swatch.bgArgb))
                                        .border(0.75.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                                )
                                Text(
                                    text = swatch.label,
                                    color = RestWhite,
                                    fontFamily = UrbanistFamily,
                                    fontSize = 9.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        repeat(3 - rowColors.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Text(
                    text = "Fonte",
                    color = RestMuted,
                    fontFamily = UrbanistFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
                RestClockFont.entries.chunked(2).forEach { rowFonts ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        rowFonts.forEach { fontOption ->
                            val selected = clockFont == fontOption
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) RestGlassActiveFill else RestGlassItemFill)
                                    .border(
                                        1.dp,
                                        if (selected) RestGlassActiveBorder else RestGlassItemBorder,
                                        RoundedCornerShape(12.dp),
                                    )
                                    .clickable { onSelectClockFont(fontOption) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = fontOption.label,
                                    color = RestWhite,
                                    fontFamily = fontOption.toFontFamily(),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = fontOption.styleTag,
                                    color = RestMuted,
                                    fontFamily = UrbanistFamily,
                                    fontSize = 9.5.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                        repeat(2 - rowFonts.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Text(
                    text = "Tamanho",
                    color = RestMuted,
                    fontFamily = UrbanistFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
                RestClockScale.entries.chunked(3).forEach { rowScales ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        rowScales.forEach { scaleOption ->
                            val selected = clockScale == scaleOption
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) RestGlassActiveFill else RestGlassItemFill)
                                    .border(
                                        1.dp,
                                        if (selected) RestGlassActiveBorder else RestGlassItemBorder,
                                        RoundedCornerShape(50),
                                    )
                                    .clickable { onSelectClockScale(scaleOption) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = scaleOption.label,
                                    color = RestWhite,
                                    fontFamily = UrbanistFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                        repeat(3 - rowScales.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Text(
                    text = "Grossura",
                    color = RestMuted,
                    fontFamily = UrbanistFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
                RestClockWeight.entries.chunked(3).forEach { rowWeights ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        rowWeights.forEach { weightOption ->
                            val selected = clockWeight == weightOption
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) RestGlassActiveFill else RestGlassItemFill)
                                    .border(
                                        1.dp,
                                        if (selected) RestGlassActiveBorder else RestGlassItemBorder,
                                        RoundedCornerShape(50),
                                    )
                                    .clickable { onSelectClockWeight(weightOption) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = weightOption.label,
                                    color = RestWhite,
                                    fontFamily = clockFont.toFontFamily(),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight(weightOption.weightValue),
                                    maxLines = 1,
                                )
                            }
                        }
                        repeat(3 - rowWeights.size) { Spacer(Modifier.weight(1f)) }
                    }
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
                                draggingBrightness = true
                                localBrightness = it
                                onBrightnessPreview(it)
                            },
                            onValueChangeFinished = {
                                draggingBrightness = false
                                onBrightnessCommit(localBrightness)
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
                            maxLines = 1,
                            softWrap = false,
                            textAlign = TextAlign.End,
                            modifier = Modifier.widthIn(min = 42.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val isMuted = volumeController.isMuted
                        val volumeIcon = when {
                            isMuted -> Icons.AutoMirrored.Rounded.VolumeOff
                            volumeController.volume / volumeController.maxVolume < 0.5f -> Icons.AutoMirrored.Rounded.VolumeDown
                            else -> Icons.AutoMirrored.Rounded.VolumeUp
                        }
                        Icon(
                            imageVector = volumeIcon,
                            contentDescription = if (isMuted) "Ativar som" else "Silenciar",
                            tint = if (isMuted) RestMuted else RestCyan,
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .clickable { volumeController.toggleMute() },
                        )
                        Slider(
                            value = volumeController.volume,
                            onValueChange = volumeController::onVolumeDrag,
                            onValueChangeFinished = volumeController::onVolumeDragFinished,
                            valueRange = 0f..volumeController.maxVolume.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = RestCyan,
                                activeTrackColor = RestCyan,
                                inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                            ),
                            modifier = Modifier.weight(1f).height(28.dp),
                        )
                        Text(
                            text = "${volumeController.percent}%",
                            color = RestMuted,
                            fontFamily = UrbanistFamily,
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false,
                            textAlign = TextAlign.End,
                            modifier = Modifier.widthIn(min = 42.dp),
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
    onOpenAlbumArt: () -> Unit,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        MusicPlayerStage(
            playback = playback,
            lyricsEnabled = lyricsEnabled,
            lyricsState = lyricsState,
            onSpotifyControl = onSpotifyControl,
            onSpotifySeek = onSpotifySeek,
            onOpenAlbumArt = onOpenAlbumArt,
            onInteraction = onInteraction,
            modifier = Modifier.fillMaxSize(),
        )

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

        // Controle discreto de volume no canto inferior direito
        RestMusicDiscreteVolumeControl(
            onInteraction = onInteraction,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 18.dp),
        )
    }
}

@Composable
private fun RestMusicDiscreteVolumeControl(
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val volumeController = rememberMediaVolumeController(onUserInteraction = onInteraction)
    var expanded by remember { mutableStateOf(false) }
    var interactionNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(expanded, interactionNonce) {
        if (!expanded) return@LaunchedEffect
        delay(10_000L)
        expanded = false
    }

    val isMuted = volumeController.isMuted
    val volumeIcon = when {
        isMuted -> Icons.AutoMirrored.Rounded.VolumeOff
        volumeController.volume / volumeController.maxVolume < 0.5f -> Icons.AutoMirrored.Rounded.VolumeDown
        else -> Icons.AutoMirrored.Rounded.VolumeUp
    }

    AnimatedContent(
        targetState = expanded,
        transitionSpec = {
            fadeIn(tween(180)) togetherWith fadeOut(tween(140))
        },
        label = "musicDiscreteVolume",
        modifier = modifier,
    ) { isExpanded ->
        if (isExpanded) {
            Row(
                modifier = Modifier
                    .height(42.dp)
                    .clip(RoundedCornerShape(50))
                    .background(RestGlassFill)
                    .border(1.dp, RestGlassBorder, RoundedCornerShape(50))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = volumeIcon,
                    contentDescription = if (isMuted) "Ativar som" else "Silenciar",
                    tint = if (isMuted) RestMuted else RestWhite,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable {
                            volumeController.toggleMute()
                            interactionNonce++
                            onInteraction()
                        },
                )
                Slider(
                    value = volumeController.volume,
                    onValueChange = {
                        volumeController.onVolumeDrag(it)
                        interactionNonce++
                    },
                    onValueChangeFinished = {
                        volumeController.onVolumeDragFinished()
                        interactionNonce++
                    },
                    valueRange = 0f..volumeController.maxVolume.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = RestWhite,
                        activeTrackColor = RestWhite.copy(alpha = 0.90f),
                        inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                    ),
                    modifier = Modifier.width(148.dp).height(28.dp),
                )
                Text(
                    text = "${volumeController.percent}%",
                    color = RestMuted,
                    fontFamily = UrbanistFamily,
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(min = 34.dp),
                )
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Fechar volume",
                    tint = RestMuted,
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .clickable {
                            expanded = false
                            onInteraction()
                        },
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    .clickable {
                        expanded = true
                        interactionNonce++
                        onInteraction()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = volumeIcon,
                    contentDescription = "Volume",
                    tint = RestWhite.copy(alpha = 0.68f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun RestMuseBackdrop(
    museState: MuseGadgetUiState,
    protectOled: Boolean,
    driftX: Float,
    driftY: Float,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    )
}

private fun decodeDataImage(uri: String): ImageBitmap? {
    if (!uri.startsWith("data:image/", ignoreCase = true)) return null
    val commaIdx = uri.indexOf(',')
    if (commaIdx <= 0 || commaIdx >= uri.lastIndex) return null
    val meta = uri.substring(0, commaIdx)
    if (!meta.contains(";base64", ignoreCase = true)) return null
    return runCatching {
        val bytes = Base64.decode(uri.substring(commaIdx + 1), Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}

private val CANVAS_HTTPS_ORIGIN_REGEX = Regex("""https://([A-Za-z0-9.-]+(?::\d+)?)""", RegexOption.IGNORE_CASE)

private fun resolveCanvasBaseUrl(html: String): String {
    val host = CANVAS_HTTPS_ORIGIN_REGEX.find(html)?.groupValues?.getOrNull(1)
    return if (!host.isNullOrBlank()) "https://$host/" else "https://muse.ai/"
}

@Composable
private fun MuseCanvasWebView(
    html: String,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setBackgroundColor(android.graphics.Color.BLACK)
                overScrollMode = WebView.OVER_SCROLL_NEVER
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                isClickable = false
                isFocusable = false
                isFocusableInTouchMode = false
                setOnTouchListener { _, _ -> false }
                settings.apply {
                    javaScriptEnabled = true
                    loadsImagesAutomatically = true
                    blockNetworkImage = false
                    domStorageEnabled = false
                    allowFileAccess = false
                    allowContentAccess = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        isAlgorithmicDarkeningAllowed = false
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                        consoleMessage?.let {
                            Log.d("MuseCanvasWebView", "${it.messageLevel()}: ${it.message()} (line ${it.lineNumber()})")
                        }
                        return true
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true
                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?,
                    ) {
                        Log.w("MuseCanvasWebView", "Resource error ${error?.errorCode}: ${error?.description} (${request?.url})")
                    }
                    override fun onReceivedHttpError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        errorResponse: WebResourceResponse?,
                    ) {
                        Log.w("MuseCanvasWebView", "HTTP ${errorResponse?.statusCode} for ${request?.url}")
                    }
                }
                tag = html
                loadDataWithBaseURL(resolveCanvasBaseUrl(html), html, "text/html", "UTF-8", null)
            }
        },
        update = { webView ->
            if (webView.tag != html) {
                webView.tag = html
                webView.loadDataWithBaseURL(resolveCanvasBaseUrl(html), html, "text/html", "UTF-8", null)
            }
        },
        onRelease = { webView ->
            webView.stopLoading()
            webView.destroy()
        },
    )
}

@Composable
private fun RestMuseVoiceWave(
    level: Float,
    isProcessing: Boolean,
    modifier: Modifier = Modifier,
) {
    val barCount = 22
    val infinite = rememberInfiniteTransition(label = "museVoiceWave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isProcessing) 900 else 1_100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "museVoicePhase",
    )
    val smoothLevel by animateFloatAsState(
        targetValue = if (isProcessing) 0.45f else level.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 100),
        label = "museVoiceSmoothLevel",
    )

    Canvas(modifier = modifier) {
        val step = size.width / barCount
        val barWidth = (step * 0.46f).coerceIn(2.dp.toPx(), 4.dp.toPx())
        val minH = 4.dp.toPx()
        val maxH = size.height * 0.88f
        val cy = size.height / 2f
        for (i in 0 until barCount) {
            val norm = (i.toFloat() / (barCount - 1)) - 0.5f
            val envelope = 1f - abs(norm) * 1.45f
            val wave = 0.5f + 0.5f * sin(phase + i * 0.55f)
            val amp = ((0.16f + smoothLevel * 0.84f) * wave * envelope.coerceAtLeast(0.25f)).coerceIn(0.08f, 1f)
            val barH = minH + (maxH - minH) * amp
            val x = i * step + (step - barWidth) / 2f
            drawRoundRect(
                color = if (isProcessing) Color(0xFF818CF8).copy(alpha = 0.65f + amp * 0.35f)
                else Color(0xFF67E8F9).copy(alpha = 0.60f + amp * 0.40f),
                topLeft = Offset(x, cy - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
private fun RestMuseContent(
    clockText: String,
    shortDate: String,
    weather: WeatherSnapshot?,
    museState: MuseGadgetUiState,
    isPageActive: Boolean,
    onInteraction: () -> Unit,
    onSendMessage: suspend (String) -> Result<Unit>,
    onSendVoice: suspend (ByteArray, Long) -> Result<Unit>,
    onCardButton: (String, String) -> Unit,
    onDismissCard: () -> Unit,
    onDismissReplyCard: () -> Unit,
    onOpenChat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val voiceRecorder = remember { MuseVoiceRecorder() }
    val voiceCapture = remember(context) { VoiceCapture(context.applicationContext, continuous = true) }
    DisposableEffect(voiceRecorder, voiceCapture) {
        onDispose {
            voiceRecorder.release()
            voiceCapture.release()
        }
    }

    val recorderState = voiceRecorder.state
    val voiceState = voiceCapture.state
    var sendingVoice by remember { mutableStateOf(false) }
    var lastSpokenText by remember { mutableStateOf<String?>(null) }
    var voiceFeedback by remember { mutableStateOf<String?>(null) }
    var feedbackToken by remember { mutableIntStateOf(0) }

    val useNativeRecorder = museState.isConnected
    val isListeningOrStarting = if (useNativeRecorder) {
        recorderState.phase == VoiceRecorderPhase.RECORDING
    } else {
        voiceState.phase == VoicePhase.STARTING || voiceState.phase == VoicePhase.LISTENING
    }
    val isVoiceProcessing = if (useNativeRecorder) {
        recorderState.phase == VoiceRecorderPhase.PROCESSING
    } else {
        voiceState.phase == VoicePhase.PROCESSING
    }
    val isVoiceActive = isListeningOrStarting || isVoiceProcessing
    val activeVoiceLevel = if (useNativeRecorder) recorderState.level else voiceState.level

    fun showVoiceError(message: String) {
        voiceFeedback = message
        feedbackToken += 1
    }

    fun beginListening() {
        voiceFeedback = null
        onInteraction()
        if (useNativeRecorder) {
            if (!voiceRecorder.start()) {
                showVoiceError(voiceRecorder.state.error ?: "Não foi possível gravar áudio.")
            }
            return
        }
        if (!voiceCapture.isAvailable()) {
            showVoiceError("Reconhecimento de voz indisponível neste aparelho.")
            return
        }
        voiceCapture.start()
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) beginListening()
        else showVoiceError("Permita o uso do microfone para falar com a Muse.")
    }

    fun stopAndSendVoice() {
        if (sendingVoice || isVoiceProcessing) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onInteraction()
        if (recorderState.phase == VoiceRecorderPhase.RECORDING) {
            sendingVoice = true
            scope.launch {
                val note = voiceRecorder.stopAndGetWav()
                if (note == null) {
                    sendingVoice = false
                    showVoiceError("Áudio muito curto. Fale por mais tempo e toque para enviar.")
                    return@launch
                }
                lastSpokenText = "Áudio (${WavAudioEncoder.formatDuration(note.durationMs)})"
                onSendVoice(note.wavBytes, note.durationMs)
                    .onFailure { err ->
                        showVoiceError(err.message ?: "Falha ao enviar áudio para a Muse.")
                    }
                sendingVoice = false
            }
        } else {
            voiceCapture.stop()
        }
    }

    fun cancelActiveVoice() {
        voiceRecorder.cancel()
        voiceCapture.cancel()
    }

    fun toggleVoiceByTap() {
        if (sendingVoice || isVoiceProcessing) return
        if (isListeningOrStarting) {
            stopAndSendVoice()
        } else {
            if (!museState.canChat) {
                showVoiceError("Conecte a Muse em Configurações para enviar mensagens.")
                return
            }
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) beginListening()
            else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(isPageActive) {
        if (!isPageActive) {
            voiceRecorder.cancel()
            voiceCapture.cancel()
        }
    }

    LaunchedEffect(isVoiceActive, sendingVoice) {
        while (isVoiceActive || sendingVoice) {
            onInteraction()
            delay(4_000L)
        }
    }

    LaunchedEffect(feedbackToken) {
        if (feedbackToken == 0) return@LaunchedEffect
        delay(4_000L)
        voiceFeedback = null
    }

    LaunchedEffect(voiceState.phase, voiceState.text, voiceState.error) {
        when (voiceState.phase) {
            VoicePhase.RESULT -> {
                val spoken = voiceState.text.trim()
                voiceCapture.cancel()
                if (spoken.isNotEmpty()) {
                    lastSpokenText = spoken
                    sendingVoice = true
                    onInteraction()
                    scope.launch {
                        onSendMessage(spoken)
                            .onFailure { err ->
                                showVoiceError(err.message ?: "Falha ao enviar mensagem para a Muse.")
                            }
                        sendingVoice = false
                    }
                }
            }
            VoicePhase.ERROR -> {
                showVoiceError(voiceState.error ?: "Não consegui ouvir.")
                voiceCapture.cancel()
            }
            else -> Unit
        }
    }

    val activeCard = museState.activeCard
    val liveReply = museState.streamingReply?.takeIf { it.isNotBlank() }
    val finalReply = if (liveReply == null) museState.replyCard?.text?.takeIf { it.isNotBlank() } else null
    val dockReplyText = liveReply ?: finalReply
    val isFinalReply = liveReply == null && finalReply != null
    val activityText = museState.agentActivity?.takeIf { it.isNotBlank() }
    val accent = when {
        isVoiceActive -> Color(0xFF67E8F9)
        sendingVoice || activityText != null -> Color(0xFF818CF8)
        dockReplyText != null || activeCard != null -> Color(0xFF34D399)
        else -> Color(0xFF4FD1C5)
    }
    val statusDotColor = when {
        museState.isConnected || museState.metaApiConfigured -> Color(0xFF34D399)
        museState.connectionStatus == MuseConnectionStatus.ERROR -> Color(0xFFF87171)
        museState.paired -> Color(0xFFFBBF24)
        else -> Color(0xFF94A3B8)
    }

    val idleInfinite = rememberInfiniteTransition(label = "museEmblemIdle")
    val emblemBreath by idleInfinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "museEmblemScale",
    )

    Box(modifier) {
        // 1. Camada visual controlada 100% pela própria Muse (HTML/SVG/imagem/card)
        // WebView fullscreen fica fora de AnimatedContent/graphicsLayer para compor corretamente sem tela preta.
        if (activeCard != null && activeCard.html != null && activeCard.fullscreen) {
            MuseCanvasWebView(
                html = activeCard.html,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            AnimatedContent(
                targetState = activeCard,
                transitionSpec = {
                    (fadeIn(tween(380, easing = FastOutSlowInEasing)) +
                        scaleIn(tween(380, easing = FastOutSlowInEasing), initialScale = 0.96f)) togetherWith
                        (fadeOut(tween(260, easing = FastOutSlowInEasing)) +
                            scaleOut(tween(260, easing = FastOutSlowInEasing), targetScale = 0.98f))
                },
                modifier = Modifier.fillMaxSize(),
                label = "museCanvasContent",
            ) { card ->
                if (card != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp, vertical = 72.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        RestMuseStageCard(
                            card = card,
                            accent = accent,
                            onButton = onCardButton,
                            onDismiss = onDismissCard,
                        )
                    }
                } else {
                    // Estado livre aguardando o visual/olhinhos enviados pela própria Muse
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(96.dp)
                                    .graphicsLayer {
                                        scaleX = emblemBreath
                                        scaleY = emblemBreath
                                    }
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .border(1.dp, accent.copy(alpha = 0.35f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_brand_muse),
                                    contentDescription = "Muse",
                                    modifier = Modifier.size(52.dp),
                                    tint = Color.Unspecified,
                                )
                            }
                            Text(
                                text = when {
                                    isListeningOrStarting -> "Gravando… toque em enviar quando terminar"
                                    sendingVoice || isVoiceProcessing -> "Enviando para a Muse…"
                                    museState.connectionStatus == MuseConnectionStatus.ERROR -> "Sessão Muse expirada · abra Configurações → Muse"
                                    museState.paired && !museState.canChat -> "Reconectando à Muse…"
                                    !museState.canChat -> "Conecte a Muse em Configurações"
                                    else -> "Toque no microfone para falar com a Muse"
                                },
                                color = RestWhite.copy(alpha = 0.72f),
                                fontFamily = UrbanistFamily,
                                fontSize = 15.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }

        // 4. Relógio, clima, data e pílula de status da Muse no canto superior direito
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .zIndex(10f)
                .padding(top = 18.dp, end = 24.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(3.dp),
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
            Row(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(RestGlassFill)
                    .border(1.dp, RestGlassBorder, RoundedCornerShape(50))
                    .clickable(onClick = onOpenChat)
                    .padding(horizontal = 11.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(statusDotColor))
                Text(
                    text = museState.museName?.let { "$it · ${museState.headerStatusLabel}" }
                        ?: "Muse · ${museState.headerStatusLabel}",
                    color = RestWhite,
                    fontFamily = UrbanistFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // 5. Dock inferior Liquid Glass (ondas sonoras ao ouvir / resposta ao vivo / aviso)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .zIndex(10f)
                .padding(
                    start = 24.dp,
                    end = if (!isVoiceActive && !sendingVoice) 92.dp else 24.dp,
                    bottom = 24.dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnimatedVisibility(
                visible = voiceFeedback != null,
                enter = fadeIn(tween(180)) + slideInVertically { it / 2 },
                exit = fadeOut(tween(220)) + slideOutVertically { it / 2 },
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xE03A1B1E))
                        .border(1.dp, Color(0xFFF87171).copy(alpha = 0.55f), RoundedCornerShape(50))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = voiceFeedback.orEmpty(),
                        color = RestWhite,
                        fontFamily = UrbanistFamily,
                        fontSize = 13.sp,
                    )
                }
            }

            AnimatedVisibility(
                visible = isVoiceActive || sendingVoice,
                enter = fadeIn(tween(240)) + slideInVertically { it / 2 } + scaleIn(tween(240), initialScale = 0.94f),
                exit = fadeOut(tween(200)) + slideOutVertically { it / 2 } + scaleOut(tween(200), targetScale = 0.96f),
            ) {
                val orbScale by animateFloatAsState(
                    targetValue = if (isListeningOrStarting) 1f + activeVoiceLevel.coerceIn(0f, 1f) * 0.24f else 1f,
                    animationSpec = tween(durationMillis = 120),
                    label = "voiceOrbScale",
                )
                Row(
                    modifier = Modifier
                        .widthIn(min = 300.dp, max = 660.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(RestGlassDrawerFill)
                        .border(1.dp, accent.copy(alpha = 0.58f), RoundedCornerShape(28.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.size(46.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Anel sônico reativo ao volume da voz
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .graphicsLayer {
                                    scaleX = orbScale
                                    scaleY = orbScale
                                }
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.22f)),
                        )
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.90f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (sendingVoice || isVoiceProcessing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFF041016),
                                )
                            } else {
                                Icon(
                                    Icons.Rounded.Mic,
                                    contentDescription = "Gravando",
                                    modifier = Modifier.size(20.dp),
                                    tint = Color(0xFF041016),
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        RestMuseVoiceWave(
                            level = activeVoiceLevel,
                            isProcessing = sendingVoice || isVoiceProcessing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(24.dp),
                        )
                        Text(
                            text = when {
                                sendingVoice || isVoiceProcessing -> lastSpokenText?.let { "Enviando: \"$it\"" } ?: "Enviando para a Muse…"
                                recorderState.phase == VoiceRecorderPhase.RECORDING ->
                                    "Gravando ${WavAudioEncoder.formatDuration(recorderState.elapsedMs)} · toque em enviar quando terminar"
                                voiceState.partial.isNotBlank() -> voiceState.partial
                                else -> "Ouvindo… toque em enviar quando terminar"
                            },
                            color = RestWhite.copy(alpha = 0.92f),
                            fontFamily = UrbanistFamily,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (!sendingVoice) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(RestGlassItemFill)
                                .border(1.dp, RestGlassItemBorder, CircleShape)
                                .clickable { cancelActiveVoice() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Close, "Cancelar gravação", Modifier.size(17.dp), tint = RestWhite)
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1A8CFF))
                                .clickable(enabled = !isVoiceProcessing) { stopAndSendVoice() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.ArrowUpward, "Enviar áudio", Modifier.size(19.dp), tint = Color.White)
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = !isVoiceActive && !sendingVoice && (activityText != null || dockReplyText != null),
                enter = fadeIn(tween(240)) + slideInVertically { it / 2 },
                exit = fadeOut(tween(200)) + slideOutVertically { it / 2 },
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(min = 260.dp, max = 660.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(RestGlassDrawerFill)
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                        .padding(start = 18.dp, end = if (isFinalReply) 10.dp else 18.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenChat),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (activityText != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 1.8.dp,
                                    color = accent,
                                )
                                Text(
                                    text = activityText,
                                    color = accent,
                                    fontFamily = UrbanistFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        if (dockReplyText != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 180.dp)
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                Text(
                                    text = dockReplyText,
                                    color = RestWhite,
                                    fontFamily = UrbanistFamily,
                                    fontSize = 16.sp,
                                    lineHeight = 22.sp,
                                )
                            }
                        }
                    }
                    if (isFinalReply) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(RestGlassItemFill)
                                .border(1.dp, RestGlassItemBorder, CircleShape)
                                .clickable { onDismissReplyCard() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Close, "Dispensar resposta", Modifier.size(16.dp), tint = RestWhite)
                        }
                    }
                }
            }
        }

        // 6. Botão dedicado de microfone Liquid Glass (único gatilho de voz no modo descanso Muse)
        AnimatedVisibility(
            visible = !isVoiceActive && !sendingVoice,
            enter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.85f),
            exit = fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .zIndex(12f)
                .padding(end = 24.dp, bottom = 24.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(RestGlassFill)
                    .border(
                        width = 1.dp,
                        color = if (museState.canChat) accent.copy(alpha = 0.55f) else RestGlassBorder,
                        shape = CircleShape,
                    )
                    .clickable { toggleVoiceByTap() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Falar com a Muse",
                    modifier = Modifier.size(26.dp),
                    tint = if (museState.canChat) accent else RestWhite.copy(alpha = 0.55f),
                )
            }
        }
    }
}

@Composable
private fun RestMuseStageCard(
    card: MuseScreenCard,
    accent: Color,
    onButton: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(RestGlassFill)
            .border(1.dp, accent.copy(alpha = 0.48f), RoundedCornerShape(24.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (card.title.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = card.title,
                    color = RestWhite,
                    fontFamily = UrbanistFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(RestGlassItemFill)
                        .border(1.dp, RestGlassItemBorder, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, "Dispensar card", Modifier.size(18.dp), tint = RestWhite)
                }
            }
        } else {
            Box(Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(RestGlassItemFill)
                        .border(1.dp, RestGlassItemBorder, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, "Dispensar card", Modifier.size(18.dp), tint = RestWhite)
                }
            }
        }

        card.html?.let { html ->
            MuseCanvasWebView(
                html = html,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 300.dp)
                    .clip(RoundedCornerShape(16.dp)),
            )
        }

        card.imageUrl?.let { imgUrl ->
            val dataBitmap = remember(imgUrl) { decodeDataImage(imgUrl) }
            if (dataBitmap != null) {
                Image(
                    bitmap = dataBitmap,
                    contentDescription = card.title.ifBlank { "Muse" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .clip(RoundedCornerShape(16.dp)),
                )
            } else {
                AsyncImage(
                    model = imgUrl,
                    contentDescription = card.title.ifBlank { "Muse" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .clip(RoundedCornerShape(16.dp)),
                )
            }
        }

        if (card.text.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = card.text,
                    color = RestWhite.copy(alpha = 0.94f),
                    fontFamily = UrbanistFamily,
                    fontSize = 18.sp,
                    lineHeight = 25.sp,
                )
            }
        }

        if (card.buttons.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                card.buttons.take(4).forEach { btn ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(accent.copy(alpha = 0.24f))
                            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(50))
                            .clickable { onButton(btn.id, btn.label) }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = btn.label,
                            color = RestWhite,
                            fontFamily = UrbanistFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
