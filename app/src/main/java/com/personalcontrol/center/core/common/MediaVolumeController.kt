package com.personalcontrol.center.core.common

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt

/** Safely unwraps a [Context] (e.g. from `LocalContext.current`) to its hosting [Activity]. */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Reusable media volume controller synced with system `VOLUME_CHANGED_ACTION` broadcasts.
 * Guards against broadcast echoes while the user is actively dragging a Slider so the thumb
 * never jumps or flickers mid-gesture.
 */
@Stable
class MediaVolumeController internal constructor(
    private val audioManager: AudioManager?,
    val maxVolume: Int,
    initialVolume: Float,
    private val onUserInteraction: () -> Unit,
) {
    var volume by mutableFloatStateOf(initialVolume.coerceIn(0f, maxVolume.toFloat()))
        private set
    private var lastNonZeroVolume by mutableFloatStateOf(initialVolume.coerceAtLeast(1f))
    private var lastAppliedStep: Int = initialVolume.roundToInt()
    private var isDragging by mutableStateOf(false)

    val percent: Int
        get() = ((volume / maxVolume.toFloat()) * 100f).roundToInt().coerceIn(0, 100)

    val isMuted: Boolean
        get() = volume < 0.5f

    internal fun syncFromSystem() {
        if (audioManager == null || isDragging) return
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
        volume = current
        lastAppliedStep = current.roundToInt()
        if (current >= 1f) lastNonZeroVolume = current
    }

    fun onVolumeDrag(rawValue: Float) {
        isDragging = true
        val clamped = rawValue.coerceIn(0f, maxVolume.toFloat())
        val step = clamped.roundToInt()
        volume = clamped
        if (step > 0) lastNonZeroVolume = step.toFloat()
        if (step != lastAppliedStep) {
            lastAppliedStep = step
            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
        }
        onUserInteraction()
    }

    fun onVolumeDragFinished() {
        isDragging = false
        val step = volume.roundToInt().coerceIn(0, maxVolume)
        volume = step.toFloat()
        if (step != lastAppliedStep) {
            lastAppliedStep = step
            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
        }
    }

    fun toggleMute() {
        val target = if (isMuted) lastNonZeroVolume else 0f
        onVolumeDrag(target)
        onVolumeDragFinished()
    }
}

@Composable
fun rememberMediaVolumeController(onUserInteraction: () -> Unit = {}): MediaVolumeController {
    val context = LocalContext.current
    val interactionRef by rememberUpdatedState(onUserInteraction)
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val maxVolume = remember(audioManager) {
        audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
    }
    val controller = remember(audioManager, maxVolume) {
        val initial = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC)?.toFloat() ?: 0f
        MediaVolumeController(
            audioManager = audioManager,
            maxVolume = maxVolume,
            initialVolume = initial,
            onUserInteraction = { interactionRef() },
        )
    }

    DisposableEffect(context, audioManager, controller) {
        if (audioManager == null) return@DisposableEffect onDispose {}
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val streamType = intent?.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1) ?: -1
                if (streamType == -1 || streamType == AudioManager.STREAM_MUSIC) {
                    controller.syncFromSystem()
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
            ContextCompat.RECEIVER_EXPORTED,
        )
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    return controller
}
