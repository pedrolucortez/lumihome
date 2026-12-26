package com.personalcontrol.center.core.design

import android.app.AlarmManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessAlarm
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.abs
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.personalcontrol.center.core.common.TimeFormatters
import com.personalcontrol.center.core.datastore.RestBackground
import com.personalcontrol.center.core.datastore.RestChangeInterval
import com.personalcontrol.center.core.datastore.RestDisplayMode
import com.personalcontrol.center.domain.model.CalendarEvent
import com.personalcontrol.center.domain.model.SpotifyPlayback
import com.personalcontrol.center.integrations.weather.WeatherSnapshot
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val RestGreen = Color(0xFF00E65A)
private val RestWhite = Color(0xFFF1F1F3)
private val RestMuted = Color(0xFF9B9DA5)
private val RestBlack = Color(0xFF101111)
private val RestPill = Color(0xFF202122)
private val RestBorder = Color(0xFF353637)
private val RestPositions = listOf(
    0f to 0f, 1f to -1f, -1f to 1f, 1f to 1f,
    -1f to -1f, 0f to 1f, -1f to 0f, 1f to 0f,
)

@Composable
fun IdleStandbyOverlay(
    visible: Boolean,
    background: RestBackground,
    randomEnabled: Boolean = false,
    changeInterval: RestChangeInterval = RestChangeInterval.FIVE_MINUTES,
    randomBackgrounds: Set<RestBackground> = RestBackground.entries.toSet(),
    displayMode: RestDisplayMode,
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
) {
    val clockMode = displayMode == RestDisplayMode.CLOCK
    var shuffledBackground by remember { mutableStateOf<RestBackground?>(null) }
    LaunchedEffect(visible, clockMode, randomEnabled, changeInterval, randomBackgrounds) {
        if (!visible || clockMode || !randomEnabled) return@LaunchedEffect
        val candidates = randomBackgrounds.ifEmpty { RestBackground.entries.toSet() }
        fun nextBackground(): RestBackground =
            candidates.filterNot { it == shuffledBackground }.ifEmpty { candidates.toList() }.random()
        shuffledBackground = nextBackground()
        while (true) {
            delay(changeInterval.millis)
            shuffledBackground = nextBackground()
        }
    }
    val displayedBackground = if (randomEnabled) shuffledBackground?.takeIf { it in randomBackgrounds } ?: background else background
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var overlayHeight by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    var settleJob by remember { androidx.compose.runtime.mutableStateOf<Job?>(null) }
    val wakeCallback by rememberUpdatedState(onWake)
    val interactionCallback by rememberUpdatedState(onInteraction)
    val density = LocalDensity.current
    val wakeThreshold = with(density) { 96.dp.toPx() }
    val swipeThreshold = with(density) { 48.dp.toPx() }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val context = LocalContext.current
    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        settleJob?.cancel()
        dragOffset = 0f
        now = System.currentTimeMillis()
        while (true) {
            delay((60_000L - now % 60_000L).coerceAtLeast(1_000L))
            now = System.currentTimeMillis()
        }
    }
    val locale = Locale.forLanguageTag("pt-BR")
    val date = remember(now / 60_000) {
        SimpleDateFormat("EEEE, d 'de' MMMM", locale).format(Date(now)).replaceFirstChar { it.titlecase(locale) }
    }
    val shortDate = remember(now / 60_000) {
        SimpleDateFormat("EEE, d MMM", locale).format(Date(now)).replace(".", "").uppercase(locale)
    }
    val nextEvent = remember(events, now / 60_000) {
        events.filter { it.endTimeMs > now }.minByOrNull { it.startTimeMs }
    }
    val position = if (protectOled) {
        RestPositions[((now / 60_000L) % RestPositions.size).toInt()]
    } else 0f to 0f
    val driftX by animateFloatAsState(
        position.first, tween(3_000, easing = FastOutSlowInEasing), label = "restDriftX",
    )
    val driftY by animateFloatAsState(
        position.second, tween(3_000, easing = FastOutSlowInEasing), label = "restDriftY",
    )
    val alarm = remember(context, visible, now / 60_000) {
        val trigger = runCatching {
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).nextAlarmClock?.triggerTime
        }.getOrNull()
        trigger?.takeIf { it > now }?.let { TimeFormatters.formatClock(it) }
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(450)),
        exit = fadeOut(tween(300)),
        modifier = modifier,
    ) {
        Box(
            Modifier.fillMaxSize()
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
                .pointerInput(visible, wakeThreshold) {
                    if (!visible) return@pointerInput
                    detectVerticalDragGestures(
                        onDragStart = { settleJob?.cancel() },
                        onVerticalDrag = { change, amount ->
                            change.consume()
                            dragOffset = (dragOffset + amount).coerceAtMost(0f)
                        },
                        onDragEnd = {
                            val shouldWake = -dragOffset >= wakeThreshold
                            settleJob = scope.launch {
                                animate(
                                    initialValue = dragOffset,
                                    targetValue = if (shouldWake) -overlayHeight else 0f,
                                    animationSpec = tween(if (shouldWake) 240 else 220),
                                ) { value, _ -> dragOffset = value }
                                if (shouldWake) wakeCallback()
                            }
                        },
                        onDragCancel = {
                            settleJob = scope.launch {
                                animate(dragOffset, 0f, animationSpec = tween(220)) { value, _ -> dragOffset = value }
                            }
                        },
                    )
                },
        ) {
            if (!clockMode) {
                Image(
                    painterResource(displayedBackground.drawableRes), contentDescription = null,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        if (protectOled) {
                            scaleX = 1.025f
                            scaleY = 1.025f
                            translationX = size.width * driftX * 0.008f
                            translationY = size.height * driftY * 0.008f
                        }
                    }, contentScale = ContentScale.Crop,
                )
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.38f)))
            } else {
                BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val clockSize = (minOf(maxHeight.value * 0.62f, maxWidth.value * 0.27f) / density.fontScale).sp
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val time = TimeFormatters.formatClock(now)
                        Text(
                            buildAnnotatedString {
                                time.forEach { char ->
                                    if (char == ':') withStyle(SpanStyle(color = Color(0xFF696970))) { append(char) }
                                    else append(char)
                                }
                            },
                            fontSize = clockSize, lineHeight = clockSize, fontWeight = FontWeight.Bold,
                            fontFamily = UrbanistFamily, color = RestWhite,
                            letterSpacing = (-clockSize.value * 0.025f).sp, maxLines = 1,
                        )
                    }
                }
            }
            Box(
                Modifier.fillMaxSize().offset(x = (driftX * 5).dp, y = (driftY * 4).dp),
            ) {
                Box(Modifier.align(Alignment.TopStart).padding(12.dp)) {
                    if (clockMode) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(shortDate, color = Color(0xFFFF3045), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            WeatherPill(weather)
                        }
                    } else {
                        Column {
                            Text(
                                TimeFormatters.formatClock(now), color = RestWhite,
                                fontFamily = UrbanistFamily, fontSize = 34.sp, fontWeight = FontWeight.Bold,
                            )
                            Text(
                                listOfNotNull(date, weather?.let { "${it.tempC}° ${it.conditionLabel}" }).joinToString(" · "),
                                color = RestWhite, fontSize = 13.sp,
                            )
                        }
                    }
                }
                Row(
                    Modifier.align(Alignment.TopEnd).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RestChip(icon = Icons.Rounded.Schedule, label = "Modo relógio", active = clockMode) {
                        onDisplayModeChange(if (clockMode) RestDisplayMode.BACKGROUND else RestDisplayMode.CLOCK)
                    }
                    RestChip(icon = Icons.Rounded.Lock, label = null, description = "Deslize para cima para desbloquear")
                }
                if (playback != null) {
                    Row(
                        Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
                            .background(RestPill, RoundedCornerShape(if (clockMode) 24.dp else 14.dp))
                            .border(1.dp, RestBorder, RoundedCornerShape(if (clockMode) 24.dp else 14.dp))
                            .pointerInput(swipeThreshold) {
                                var total = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = { total = 0f },
                                    onHorizontalDrag = { _, amount -> total += amount },
                                    onDragEnd = {
                                        if (abs(total) >= swipeThreshold) {
                                            onSpotifyControl(if (total < 0) "próxima faixa" else "faixa anterior")
                                        }
                                    },
                                    onDragCancel = { total = 0f },
                                )
                            }
                            .clickable { onSpotifyControl(if (playback.isPlaying) "pausar" else "tocar") }
                            .padding(horizontal = 9.dp, vertical = if (clockMode) 5.dp else 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        playback.albumArtUrl?.let {
                            AsyncImage(model = it, contentDescription = null, contentScale = ContentScale.Crop,
                                modifier = Modifier.size(if (clockMode) 22.dp else 34.dp).background(RestBorder, RoundedCornerShape(4.dp)))
                        }
                        if (clockMode) {
                            Text("${playback.trackName} · ${playback.artistName}", color = RestWhite,
                                fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else {
                            Column {
                                Text("● ${playback.trackName}", color = RestWhite, fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(playback.artistName, color = RestMuted, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                        if (!clockMode) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Faixa anterior", tint = RestMuted,
                                modifier = Modifier.size(17.dp).clickable { onSpotifyControl("faixa anterior") })
                        }
                        Box(
                            Modifier.size(if (clockMode) 22.dp else 30.dp).background(RestGreen, CircleShape)
                                .clickable { onSpotifyControl(if (playback.isPlaying) "pausar" else "tocar") },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playback.isPlaying) "Pausar" else "Tocar",
                                tint = RestBlack, modifier = Modifier.size(17.dp))
                        }
                        if (!clockMode) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Próxima faixa", tint = RestMuted,
                                modifier = Modifier.size(17.dp).clickable { onSpotifyControl("próxima faixa") })
                        }
                    }
                }
                if (clockMode) {
                    if (alarm != null) {
                        Box(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                            RestChip(Icons.Rounded.AccessAlarm, "Despertador · $alarm")
                        }
                    }
                    Box(Modifier.align(Alignment.BottomEnd).padding(12.dp)) {
                        RestChip(Icons.Rounded.Wifi, "${if (isCharging) "ϟ " else ""}${if (batteryPct >= 0) "$batteryPct%" else "—"}")
                    }
                } else {
                    Box(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                        RestChip(Icons.Rounded.Schedule, "Desk Hub · Em espera")
                    }
                    if (nextEvent != null) {
                        val whenText = if (nextEvent.isAllDay) "Dia todo" else TimeFormatters.formatClock(nextEvent.startTimeMs)
                        Box(Modifier.align(Alignment.BottomEnd).padding(12.dp)) {
                            RestChip(Icons.Rounded.CalendarToday, "Próximo: ${nextEvent.title} · $whenText")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherPill(weather: WeatherSnapshot?) {
    if (weather != null) RestChip(Icons.Rounded.WbSunny, "${weather.tempC}° ${weather.conditionLabel}")
}

@Composable
private fun RestChip(
    icon: ImageVector,
    label: String?,
    active: Boolean = false,
    description: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier.background(if (active) RestGreen else RestPill, RoundedCornerShape(30.dp))
            .border(1.dp, if (active) RestGreen else RestBorder, RoundedCornerShape(30.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = description, tint = if (active) RestBlack else RestMuted, modifier = Modifier.size(13.dp))
        if (label != null) Text(label, color = if (active) RestBlack else RestWhite, fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
