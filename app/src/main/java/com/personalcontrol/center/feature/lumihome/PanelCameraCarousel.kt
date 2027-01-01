package com.personalcontrol.center.feature.lumihome

import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.delay

internal data class PanelCameraSource(
    val id: String, val name: String, val entity: HomeEntity? = null, val tapo: TapoCamera? = null,
)

/** Mantém os cliques internos e reconhece apenas deslocamentos horizontais. */
@Composable
internal fun Modifier.panelSwipe(
    previous: () -> Unit,
    next: () -> Unit,
    canSwitch: Boolean = true,
): Modifier {
    val prev by rememberUpdatedState(previous)
    val following by rememberUpdatedState(next)
    val enabled by rememberUpdatedState(canSwitch)
    val haptic = LocalHapticFeedback.current
    val threshold = with(LocalDensity.current) { 36.dp.toPx() }
    // Sem setas na tela, o leitor de tela oferece as mesmas ações.
    return semantics {
        if (canSwitch) {
            customActions = listOf(
                CustomAccessibilityAction("Anterior") { prev(); true },
                CustomAccessibilityAction("Próximo") { following(); true },
            )
        }
    }.pointerInput(threshold) {
        var distance = 0f
        detectHorizontalDragGestures(
            onDragStart = { distance = 0f },
            onDragCancel = { distance = 0f },
            onDragEnd = {
                if (enabled && distance >= threshold) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    prev()
                } else if (enabled && distance <= -threshold) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    following()
                }
                distance = 0f
            },
            onHorizontalDrag = { change, amount ->
                change.consume()
                distance += amount
            },
        )
    }
}

internal fun resolveSelectedCameraIndex(
    cameras: List<PanelCameraSource>,
    selectedId: String?,
): Int = if (cameras.isEmpty()) 0 else cameras.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)

internal fun nextCameraId(
    cameras: List<PanelCameraSource>,
    currentId: String?,
    step: Int,
): String? {
    if (cameras.size <= 1) return null
    val index = resolveSelectedCameraIndex(cameras, currentId)
    return cameras[(index + step + cameras.size) % cameras.size].id
}

@OptIn(UnstableApi::class)
@Composable
internal fun PanelCameraCarousel(
    cameras: List<PanelCameraSource>,
    vm: LumiHomeViewModel,
    modifier: Modifier,
    tileUid: String,
    open: () -> Unit,
) {
    val config by vm.config.collectAsStateWithLifecycle()
    val savedId = config.cameraTileSelections[tileUid]
    var selectedId by remember(tileUid) { mutableStateOf(savedId) }
    LaunchedEffect(savedId) {
        if (savedId != null && savedId != selectedId) {
            selectedId = savedId
        }
    }
    val index = resolveSelectedCameraIndex(cameras, selectedId)
    val camera = cameras.getOrNull(index)
    fun move(step: Int) {
        val nextId = nextCameraId(cameras, selectedId, step) ?: return
        selectedId = nextId
        vm.updateConfig { cfg ->
            cfg.copy(cameraTileSelections = cfg.cameraTileSelections + (tileUid to nextId))
        }
    }
    val isPageActive = LocalPagerPageActive.current
    val owner = LocalLifecycleOwner.current
    val lifecycleState by owner.lifecycle.currentStateAsState()
    var shot by remember(camera?.id) { mutableStateOf<ImageBitmap?>(camera?.id?.let { vm.cameraShots[it] }) }
    var videoFailed by remember(camera?.id) { mutableStateOf(false) }
    var attempt by remember(camera?.id) { mutableIntStateOf(0) }
    var liveStreamAllowed by remember(camera?.id) { mutableStateOf(false) }
    LaunchedEffect(isPageActive, camera?.id) {
        if (!isPageActive) {
            liveStreamAllowed = false
        } else {
            delay(180L)
            liveStreamAllowed = true
        }
    }
    LaunchedEffect(owner, camera?.id, camera?.entity?.available, isPageActive) {
        if (!isPageActive) return@LaunchedEffect
        val entity = camera?.entity ?: return@LaunchedEffect
        if (!entity.available) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var failures = 0
            while (true) {
                val fresh = vm.cameraShot(entity.id)
                if (fresh != null) { shot = fresh; failures = 0 } else failures++
                delay(if (failures == 0) 10_000L else (10_000L * failures).coerceAtMost(60_000L))
            }
        }
    }
    LaunchedEffect(videoFailed) {
        if (videoFailed) { delay(15_000); attempt++; videoFailed = false }
    }
    Box(
        modifier
            .panelCard(CardStyle().background)
            .clickable(onClick = open)
            .panelSwipe(
                previous = { move(-1) },
                next = { move(1) },
                canSwitch = cameras.size > 1,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (shot != null) Image(shot!!, camera?.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else if (camera?.tapo == null) Icon(Icons.Rounded.VideocamOff, null, Modifier.size(25.dp), tint = Color.White.copy(alpha = .7f))
        val tapo = camera?.tapo
        if (tapo != null && liveStreamAllowed && lifecycleState.isAtLeast(Lifecycle.State.STARTED) && !videoFailed) {
            LivePlayer(key = tapo to attempt, source = { tapoSource(tapo, "stream2") },
                modifier = Modifier.fillMaxSize(), muted = true, startTimeoutMs = 15_000, local = true,
                onError = { videoFailed = true })
        }
        LumiLabel(camera?.name ?: "Câmeras", 11, Color.White, modifier = Modifier.align(Alignment.BottomStart)
            .padding(6.dp).background(Color.Black.copy(alpha = .55f)).padding(3.dp))
        if (cameras.size > 1) {
            PageDots(
                index,
                cameras.size,
                Color.White,
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = .45f))
                    .clickable { move(1) }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
    }
}
