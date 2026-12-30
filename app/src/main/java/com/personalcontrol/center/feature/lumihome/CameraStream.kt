package com.personalcontrol.center.feature.lumihome

import android.graphics.BitmapFactory
import android.net.wifi.WifiManager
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
import androidx.compose.ui.graphics.asImageBitmap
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
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Decodifica com no máximo ~960 px de largura, para gastar menos memória. */
internal fun decodeShot(bytes: ByteArray): ImageBitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    var sample = 1
    while (options.outWidth / (sample * 2) >= 960) sample *= 2
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
        BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}

@OptIn(UnstableApi::class)
internal fun hlsSource(url: String): MediaSource {
    // O Home Assistant pode levar vários segundos para iniciar a transmissão.
    val http = DefaultHttpDataSource.Factory().setConnectTimeoutMs(15_000).setReadTimeoutMs(30_000)
    return HlsMediaSource.Factory(http).createMediaSource(MediaItem.fromUri(url))
}

/** Evita que o Wi-Fi entre em economia de energia, o que atrasa e perde pacotes de vídeo local. */
@Composable
private fun LowLatencyWifi() {
    val context = LocalContext.current
    LifecycleStartEffect(context) {
        val lock = context.applicationContext.getSystemService(WifiManager::class.java)
            .createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY, "lumi:camera")
        lock.setReferenceCounted(false)
        runCatching { lock.acquire() }
        onStopOrDispose { if (lock.isHeld) lock.release() }
    }
}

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
    DialogStyle { Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().padding(16.dp).lumiGlassModalSurface().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                LumiLabel(name, 17, bold = true, modifier = Modifier.weight(1f))
                LumiChip("Fechar", true, onClick = onClose)
            }
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center, content = content)
        }
    } }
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
                source = { hlsSource(stream) },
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
internal fun LivePlayer(key: Any, source: () -> MediaSource, modifier: Modifier = Modifier, muted: Boolean = false,
                        startTimeoutMs: Long = 45_000, local: Boolean = false, centerCrop: Boolean = false,
                        onPlaying: () -> Unit = {}, onError: () -> Unit) {
    val context = LocalContext.current
    val currentOnPlaying by rememberUpdatedState(onPlaying)
    val currentOnError by rememberUpdatedState(onError)
    var started by remember(key) { mutableStateOf(false) }
    var ratio by remember(key) { mutableFloatStateOf(16f / 9f) }
    val player = remember(key) {
        // Pouco vídeo guardado antes de tocar: abre mais rápido e fica mais perto do ao vivo.
        val buffer = DefaultLoadControl.Builder().apply {
            if (local) setBufferDurationsMs(1_000, 5_000, 250, 500) else setBufferDurationsMs(15_000, 30_000, 500, 1_500)
        }.build()
        ExoPlayer.Builder(context).setLoadControl(buffer).build().apply {
            addListener(object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    started = true
                    currentOnPlaying()
                }
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_ENDED) currentOnError()
                }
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
            if (muted) volume = 0f
            playWhenReady = true
        }
    }
    if (local) LowLatencyWifi()
    // Uma câmera fora da rede não gera erro por minutos. O limite evita esperar para sempre.
    LaunchedEffect(player) {
        delay(startTimeoutMs)
        if (!started) currentOnError()
    }
    DisposableEffect(player) { onDispose { player.release() } }
    LifecycleStartEffect(player) {
        player.seekToDefaultPosition()
        player.prepare()
        onStopOrDispose { player.stop() }
    }
    if (centerCrop) {
        BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
            val containerRatio = if (maxHeight > 0.dp) maxWidth / maxHeight else ratio
            val videoModifier = if (containerRatio >= ratio) {
                Modifier.fillMaxWidth().wrapContentHeight(unbounded = true).aspectRatio(ratio)
            } else {
                Modifier.fillMaxHeight().wrapContentWidth(unbounded = true).aspectRatio(ratio)
            }
            AndroidView(
                factory = { TextureView(it) },
                update = { player.setVideoTextureView(it) },
                modifier = videoModifier,
            )
        }
    } else {
        AndroidView(factory = { TextureView(it) }, update = { player.setVideoTextureView(it) },
            modifier = modifier.aspectRatio(ratio))
    }
}
