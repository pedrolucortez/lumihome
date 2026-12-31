package com.personalcontrol.center.core.design

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.personalcontrol.center.domain.model.SpotifyPlayback
import com.personalcontrol.center.integrations.spotify.LrcParser
import com.personalcontrol.center.integrations.spotify.TrackLyricsState
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val StageGlassActiveFill = Color.White.copy(alpha = 0.18f)
private val StageGlassActiveBorder = Color.White.copy(alpha = 0.58f)
private val StageGlassItemFill = Color.White.copy(alpha = 0.08f)
private val StageGlassBorder = Color.White.copy(alpha = 0.24f)
private val StageWhite = Color(0xFFF4F6F7)
private val StageMuted = Color.White.copy(alpha = 0.68f)

/**
 * Shared Liquid Glass music player + synchronized 6-line lyrics stage used identically
 * by both the Rest Standby Music screen and the main Music tab.
 */
@Composable
fun MusicPlayerStage(
    playback: SpotifyPlayback?,
    lyricsEnabled: Boolean,
    lyricsState: TrackLyricsState,
    onSpotifyControl: (String) -> Unit,
    onSpotifySeek: (Long) -> Unit,
    onOpenAlbumArt: (() -> Unit)? = null,
    onInteraction: () -> Unit = {},
    modifier: Modifier = Modifier,
    startPaddingWithLyrics: Dp = 76.dp,
    topPaddingWithLyrics: Dp = 84.dp,
    startPaddingNoLyrics: Dp = 32.dp,
    topPaddingNoLyrics: Dp = 28.dp,
    sourceLabel: String = "Spotify",
    emptyTitle: String = "Sem reprodução",
    titleOverride: String? = null,
    artistOverride: String? = null,
    isPlayingOverride: Boolean? = null,
    showSeekBar: Boolean = true,
    extraBottomContent: (@Composable () -> Unit)? = null,
) {
    var now by remember(playback?.syncedAt) { mutableLongStateOf(System.currentTimeMillis()) }
    var scrubbingFraction by remember(playback?.trackId) { mutableStateOf<Float?>(null) }
    var optimisticSeekMs by remember(playback?.trackId, playback?.syncedAt) { mutableStateOf<Long?>(null) }
    var optimisticSeekAt by remember(playback?.trackId, playback?.syncedAt) { mutableLongStateOf(0L) }
    var lyricsFocused by remember(lyricsEnabled) { mutableStateOf(false) }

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
    val isPlaying = isPlayingOverride ?: (playback?.isPlaying == true)
    val displayTitle = (titleOverride ?: playback?.trackName)?.takeIf { it.isNotBlank() } ?: emptyTitle
    val displayArtist = (artistOverride ?: playback?.artistName)?.takeIf { it.isNotBlank() }
    val displayAlbum = playback?.albumName?.takeIf { it.isNotBlank() && titleOverride == null }
    val artUrl = playback?.albumArtUrl?.takeIf { titleOverride == null }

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
        val boxW = maxWidth
        val boxH = maxHeight
        if (lyricsEnabled) {
            val leftWidth = (boxW * 0.36f).coerceIn(260.dp, 400.dp)
            val coverSize = minOf(boxH * 0.38f, 200.dp).coerceIn(124.dp, 200.dp)
            val centerGap = (boxW * 0.11f).coerceIn(48.dp, 140.dp)

            AnimatedContent(
                targetState = lyricsFocused,
                transitionSpec = {
                    (fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.96f)) togetherWith
                        (fadeOut(tween(200)) + scaleOut(tween(200), targetScale = 0.98f))
                },
                label = "lyricsFocus",
                modifier = Modifier.fillMaxSize(),
            ) { focused ->
                if (focused) {
                    SyncedLyricsPane(
                        lyricsState = lyricsState,
                        elapsedMs = displayElapsedMs,
                        hasTrack = !playback?.trackName.isNullOrBlank() && titleOverride == null,
                        focused = true,
                        onToggleFocus = {
                            onInteraction()
                            lyricsFocused = false
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 72.dp, vertical = 68.dp),
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = startPaddingWithLyrics, end = 24.dp, top = topPaddingWithLyrics, bottom = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(centerGap),
                    ) {
                        Column(
                            modifier = Modifier.width(leftWidth),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AlbumArtBox(
                    artUrl = artUrl,
                    size = coverSize,
                    onClick = onOpenAlbumArt?.let { open -> { onInteraction(); open() } },
                )
                            Spacer(Modifier.height(6.dp))
                            if (displayAlbum != null) {
                                Text(
                                    text = displayAlbum,
                                    color = StageWhite.copy(alpha = 0.80f),
                                    fontFamily = UrbanistFamily,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = displayTitle,
                                color = StageWhite,
                                fontFamily = UrbanistFamily,
                                fontSize = 32.sp,
                                lineHeight = 36.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (displayArtist != null) {
                                Text(
                                    text = displayArtist,
                                    color = StageWhite,
                                    fontFamily = UrbanistFamily,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = sourceLabel,
                                color = StageWhite.copy(alpha = 0.76f),
                                fontFamily = UrbanistFamily,
                                fontSize = 13.sp,
                                maxLines = 1,
                            )
                            if (showSeekBar) {
                                Spacer(Modifier.height(4.dp))
                                MusicSeekBar(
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
                                        color = StageWhite.copy(alpha = 0.82f),
                                        fontFamily = UrbanistFamily,
                                        fontSize = 11.sp,
                                    )
                                    Text(
                                        text = formatTrackTime(durationMs),
                                        color = StageWhite.copy(alpha = 0.82f),
                                        fontFamily = UrbanistFamily,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            PlayerTransportControls(isPlaying, onSpotifyControl)
                            extraBottomContent?.invoke()
                        }

                        SyncedLyricsPane(
                            lyricsState = lyricsState,
                            elapsedMs = displayElapsedMs,
                            hasTrack = !playback?.trackName.isNullOrBlank() && titleOverride == null,
                            focused = false,
                            onToggleFocus = {
                                onInteraction()
                                lyricsFocused = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(top = 12.dp, bottom = 12.dp),
                        )
                    }
                }
            }
        } else {
            val coverSize = minOf(boxH * 0.48f, boxW * 0.28f).coerceIn(136.dp, 240.dp)
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = startPaddingNoLyrics, end = 32.dp, top = topPaddingNoLyrics),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                AlbumArtBox(
                    artUrl = artUrl,
                    size = coverSize,
                    onClick = onOpenAlbumArt?.let { open -> { onInteraction(); open() } },
                )
                Column(
                    modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (displayAlbum != null) {
                        Text(
                            text = displayAlbum,
                            color = StageWhite.copy(alpha = 0.82f),
                            fontFamily = UrbanistFamily,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = displayTitle,
                        color = StageWhite,
                        fontFamily = UrbanistFamily,
                        fontSize = 36.sp,
                        lineHeight = 40.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (displayArtist != null) {
                        Text(
                            text = displayArtist,
                            color = StageWhite,
                            fontFamily = UrbanistFamily,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = sourceLabel,
                        color = StageWhite.copy(alpha = 0.78f),
                        fontFamily = UrbanistFamily,
                        fontSize = 13.sp,
                        maxLines = 1,
                    )
                    if (showSeekBar) {
                        Spacer(Modifier.height(4.dp))
                        MusicSeekBar(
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
                                color = StageWhite.copy(alpha = 0.82f),
                                fontFamily = UrbanistFamily,
                                fontSize = 11.sp,
                            )
                            Text(
                                text = formatTrackTime(durationMs),
                                color = StageWhite.copy(alpha = 0.82f),
                                fontFamily = UrbanistFamily,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    PlayerTransportControls(isPlaying, onSpotifyControl)
                    extraBottomContent?.invoke()
                }
            }
        }
    }
}

@Composable
private fun AlbumArtBox(
    artUrl: String?,
    size: Dp,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .background(Color.White.copy(alpha = 0.12f))
            .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (!artUrl.isNullOrBlank()) {
            AsyncImage(
                model = artUrl,
                contentDescription = "Capa do álbum",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(Icons.Rounded.MusicNote, null, Modifier.size(size * 0.36f), tint = StageWhite.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun PlayerTransportControls(
    isPlaying: Boolean,
    onSpotifyControl: (String) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MusicCircleButton(
            icon = Icons.Rounded.SkipPrevious,
            label = "Faixa anterior",
            size = 38.dp,
            iconSize = 20.dp,
        ) { onSpotifyControl("faixa anterior") }
        MusicCircleButton(
            icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            label = if (isPlaying) "Pausar" else "Tocar",
            size = 46.dp,
            iconSize = 24.dp,
            primary = true,
        ) { onSpotifyControl(if (isPlaying) "pausar" else "tocar") }
        MusicCircleButton(
            icon = Icons.Rounded.SkipNext,
            label = "Próxima faixa",
            size = 38.dp,
            iconSize = 20.dp,
        ) { onSpotifyControl("próxima faixa") }
    }
}

@Composable
fun MusicSeekBar(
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
                    onDragEnd = { onScrubEnd(lastDragFraction) },
                    onDragCancel = { onScrubEnd(lastDragFraction) },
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
fun SyncedLyricsPane(
    lyricsState: TrackLyricsState,
    elapsedMs: Long,
    hasTrack: Boolean,
    modifier: Modifier = Modifier,
    focused: Boolean = false,
    onToggleFocus: (() -> Unit)? = null,
) {
    val toggleModifier = if (onToggleFocus != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onToggleFocus,
        )
    } else Modifier
    val textAlign = if (focused) TextAlign.Center else TextAlign.Start

    Box(
        modifier = modifier.then(toggleModifier),
        contentAlignment = if (focused) Alignment.Center else Alignment.CenterStart,
    ) {
        when {
            !hasTrack -> Text(
                text = "Reproduza uma música no Spotify para ver a letra",
                color = StageMuted,
                fontFamily = UrbanistFamily,
                fontSize = if (focused) 20.sp else 16.sp,
                textAlign = textAlign,
            )
            lyricsState is TrackLyricsState.Loading -> Text(
                text = "Buscando letra…",
                color = StageMuted,
                fontFamily = UrbanistFamily,
                fontSize = if (focused) 20.sp else 16.sp,
                textAlign = textAlign,
            )
            lyricsState is TrackLyricsState.Loaded && lyricsState.instrumental -> Text(
                text = "Música instrumental",
                color = StageWhite.copy(alpha = 0.78f),
                fontFamily = UrbanistFamily,
                fontSize = if (focused) 24.sp else 18.sp,
                fontWeight = FontWeight.Medium,
                textAlign = textAlign,
            )
            lyricsState is TrackLyricsState.Loaded && lyricsState.syncedLines.isNotEmpty() -> {
                val lines = lyricsState.syncedLines
                val activeIndex = LrcParser.activeLineIndex(lines, elapsedMs)
                val window = LrcParser.visibleWindow(lines.size, activeIndex, above = 2, below = 3)
                Column(
                    modifier = if (focused) Modifier.widthIn(max = 860.dp).fillMaxWidth() else Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(if (focused) 16.dp else 12.dp),
                    horizontalAlignment = if (focused) Alignment.CenterHorizontally else Alignment.Start,
                ) {
                    for (index in window) {
                        val line = lines[index]
                        val isActive = index == activeIndex
                        val distance = if (activeIndex < 0) 2 else abs(index - activeIndex)
                        val alpha = if (focused) {
                            when {
                                isActive -> 1f
                                distance == 1 -> 0.68f
                                else -> 0.44f
                            }
                        } else {
                            when {
                                isActive -> 1f
                                distance == 1 -> 0.64f
                                else -> 0.50f
                            }
                        }
                        val lineFontSize = if (focused) {
                            when {
                                isActive -> 34.sp
                                distance == 1 -> 24.sp
                                else -> 21.sp
                            }
                        } else {
                            if (isActive) 23.sp else 17.sp
                        }
                        val lineHeight = if (focused) {
                            when {
                                isActive -> 44.sp
                                distance == 1 -> 32.sp
                                else -> 28.sp
                            }
                        } else {
                            if (isActive) 30.sp else 23.sp
                        }
                        Text(
                            text = line.text,
                            color = StageWhite.copy(alpha = alpha),
                            fontFamily = UrbanistFamily,
                            fontSize = lineFontSize,
                            lineHeight = lineHeight,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            textAlign = textAlign,
                            maxLines = if (focused) 3 else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            lyricsState is TrackLyricsState.Loaded && lyricsState.plainLines.isNotEmpty() -> {
                LazyColumn(
                    modifier = (if (focused) Modifier.widthIn(max = 860.dp) else Modifier)
                        .fillMaxWidth()
                        .heightIn(max = if (focused) 360.dp else 260.dp),
                    verticalArrangement = Arrangement.spacedBy(if (focused) 14.dp else 10.dp),
                    horizontalAlignment = if (focused) Alignment.CenterHorizontally else Alignment.Start,
                ) {
                    itemsIndexed(lyricsState.plainLines) { _, line ->
                        Text(
                            text = line,
                            color = StageWhite.copy(alpha = 0.84f),
                            fontFamily = UrbanistFamily,
                            fontSize = if (focused) 24.sp else 18.sp,
                            lineHeight = if (focused) 32.sp else 24.sp,
                            textAlign = textAlign,
                            modifier = Modifier.fillMaxWidth().then(toggleModifier),
                        )
                    }
                }
            }
            else -> Text(
                text = "Letra não encontrada para esta faixa",
                color = StageMuted,
                fontFamily = UrbanistFamily,
                fontSize = if (focused) 20.sp else 16.sp,
                textAlign = textAlign,
            )
        }
    }
}

@Composable
fun MusicCircleButton(
    icon: ImageVector,
    label: String,
    size: Dp,
    iconSize: Dp,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (primary) StageGlassActiveFill else StageGlassItemFill)
            .border(
                width = if (primary) 1.5.dp else 1.dp,
                color = if (primary) StageGlassActiveBorder else StageGlassBorder,
                shape = CircleShape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, Modifier.size(iconSize), tint = StageWhite)
    }
}

fun formatTrackTime(ms: Long): String {
    val totalSeconds = (ms / 1_000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
