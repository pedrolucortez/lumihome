package com.personalcontrol.center.feature.lumihome

import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal fun homeSocketUrl(baseUrl: String) = baseUrl.replaceFirst("http", "ws") + "/api/websocket"

/** Lê a resposta de `camera/stream` e devolve o endereço HLS completo. */
internal fun homeStreamUrl(baseUrl: String, reply: JsonObject): String {
    val path = (reply["result"] as? JsonObject)?.get("url")?.jsonPrimitive?.contentOrNull
    if (path == null) {
        val reason = (reply["error"] as? JsonObject)?.get("message")?.jsonPrimitive?.contentOrNull
        error("A câmera não oferece vídeo ao vivo." + reason?.let { " ($it)" }.orEmpty())
    }
    require(path.startsWith("/api/hls/")) { "Endereço de vídeo inesperado." }
    return baseUrl + path
}

@Composable
internal fun CameraDialog(name: String, onClose: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(LumiBg).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                LumiLabel(name, 17, bold = true, modifier = Modifier.weight(1f))
                LumiChip("Fechar", true, onClick = onClose)
            }
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center, content = content)
        }
    }
}

/** Vídeo ao vivo de uma câmera do Home Assistant. Mantém a última foto na tela até o vídeo começar. */
@OptIn(UnstableApi::class)
@Composable
internal fun HomeCameraStream(entity: HomeEntity, snapshot: ImageBitmap?, vm: LumiHomeViewModel) {
    var attempt by remember { mutableIntStateOf(0) }
    var url by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var playing by remember { mutableStateOf(false) }
    LaunchedEffect(entity.id, attempt) {
        url = null; error = null; playing = false
        vm.cameraStream(entity.id).onSuccess { url = it }
            .onFailure { error = it.message ?: "Vídeo ao vivo indisponível." }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        url?.takeIf { error == null }?.let { stream ->
            LivePlayer(
                key = stream,
                source = {
                    // O Home Assistant pode levar vários segundos para iniciar a transmissão.
                    val http = DefaultHttpDataSource.Factory().setConnectTimeoutMs(15_000).setReadTimeoutMs(30_000)
                    HlsMediaSource.Factory(http).createMediaSource(MediaItem.fromUri(stream))
                },
                onPlaying = { playing = true },
                onError = { playing = false; error = "Não foi possível abrir o vídeo ao vivo." },
            )
        }
        if (!playing && snapshot != null) {
            Image(snapshot, entity.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
        if (!playing && error == null) CircularProgressIndicator(color = LumiPrimary)
        error?.let {
            Column(Modifier.align(Alignment.BottomCenter).background(LumiBg.copy(alpha = 0.75f)).padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LumiLabel(it, 13)
                LumiChip("Tentar novamente", true) { attempt++ }
            }
        }
    }
}

/** Player compartilhado por HLS e RTSP. Para quando o app sai da tela e volta ao ponto ao vivo no retorno. */
@OptIn(UnstableApi::class)
@Composable
internal fun LivePlayer(key: Any, source: () -> MediaSource, onPlaying: () -> Unit = {}, onError: () -> Unit) {
    val context = LocalContext.current
    val currentOnPlaying by rememberUpdatedState(onPlaying)
    val currentOnError by rememberUpdatedState(onError)
    var ratio by remember(key) { mutableFloatStateOf(16f / 9f) }
    val player = remember(key) {
        ExoPlayer.Builder(context).build().apply {
            addListener(object : Player.Listener {
                override fun onRenderedFirstFrame() = currentOnPlaying()
                override fun onVideoSizeChanged(size: VideoSize) {
                    if (size.width > 0 && size.height > 0) {
                        ratio = size.width * size.pixelWidthHeightRatio / size.height
                    }
                }
                override fun onPlayerError(exception: PlaybackException) {
                    if (exception.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                        seekToDefaultPosition()
                        prepare()
                    } else currentOnError()
                }
            })
            setMediaSource(source())
            playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    LifecycleStartEffect(player) {
        player.seekToDefaultPosition()
        player.prepare()
        onStopOrDispose { player.stop() }
    }
    AndroidView(factory = { TextureView(it) }, update = { player.setVideoTextureView(it) },
        modifier = Modifier.aspectRatio(ratio))
}
