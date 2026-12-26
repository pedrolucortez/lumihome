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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.delay

internal data class PanelCameraSource(
    val id: String, val name: String, val entity: HomeEntity? = null, val tapo: TapoCamera? = null,
)

/** Mantém os cliques internos e reconhece apenas deslocamentos horizontais. */
@Composable
internal fun Modifier.panelSwipe(previous: () -> Unit, next: () -> Unit): Modifier {
    val prev by rememberUpdatedState(previous)
    val following by rememberUpdatedState(next)
    val threshold = with(LocalDensity.current) { 40.dp.toPx() }
    return pointerInput(threshold) {
        var distance = 0f
        detectHorizontalDragGestures(
            onDragStart = { distance = 0f },
            onDragCancel = { distance = 0f },
            onDragEnd = {
                if (distance >= threshold) prev() else if (distance <= -threshold) following()
                distance = 0f
            },
            onHorizontalDrag = { _, amount -> distance += amount },
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun PanelCameraCarousel(cameras: List<PanelCameraSource>, vm: LumiHomeViewModel,
                                 modifier: Modifier, open: () -> Unit) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val index = cameras.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    val camera = cameras.getOrNull(index)
    fun move(step: Int) {
        if (cameras.size > 1) selectedId = cameras[(index + step + cameras.size) % cameras.size].id
    }
    val owner = LocalLifecycleOwner.current
    val lifecycleState by owner.lifecycle.currentStateAsState()
    var shot by remember(camera?.id) { mutableStateOf<ImageBitmap?>(camera?.id?.let { vm.cameraShots[it] }) }
    var videoFailed by remember(camera?.id) { mutableStateOf(false) }
    var attempt by remember(camera?.id) { mutableIntStateOf(0) }
    LaunchedEffect(owner, camera?.id, camera?.entity?.available) {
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
    Box(modifier.panelCard().panelSwipe({ move(-1) }, { move(1) }).clickable(onClick = open),
        contentAlignment = Alignment.Center) {
        if (shot != null) Image(shot!!, camera?.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else if (camera?.tapo == null) Icon(Icons.Rounded.VideocamOff, null, Modifier.size(25.dp), tint = Color.White.copy(alpha = .7f))
        val tapo = camera?.tapo
        if (tapo != null && lifecycleState.isAtLeast(Lifecycle.State.STARTED) && !videoFailed) {
            LivePlayer(key = tapo to attempt, source = { tapoSource(tapo, "stream2") },
                modifier = Modifier.fillMaxSize(), muted = true, startTimeoutMs = 15_000, local = true,
                onError = { videoFailed = true })
        }
        LumiLabel(camera?.name ?: "Câmeras", 11, Color.White, modifier = Modifier.align(Alignment.BottomStart)
            .padding(6.dp).background(Color.Black.copy(alpha = .55f)).padding(3.dp))
        if (cameras.size > 1) {
            Row(Modifier.align(Alignment.TopEnd).padding(5.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                CameraArrow(false) { move(-1) }
                CameraArrow(true) { move(1) }
            }
        }
    }
}

@Composable
private fun CameraArrow(next: Boolean, action: () -> Unit) {
    Box(Modifier.size(26.dp).clip(CircleShape).background(Color.Black.copy(alpha = .55f))
        .clickable(onClick = action), contentAlignment = Alignment.Center) {
        Icon(if (next) Icons.Rounded.ChevronRight else Icons.Rounded.ChevronLeft,
            if (next) "Próxima câmera" else "Câmera anterior", Modifier.size(18.dp), tint = Color.White)
    }
}
