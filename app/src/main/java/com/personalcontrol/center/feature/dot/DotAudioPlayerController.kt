package com.personalcontrol.center.feature.dot

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AudioPlayerState(
    val currentRecordId: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 0.85f,
    val error: String? = null,
)

/**
 * Wraps AndroidX Media3 ExoPlayer for optional Dot voice-note audio playback.
 * Polls playback position strictly while playing and releases resources on cleanup.
 */
class DotAudioPlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private var player: ExoPlayer? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null

    private val _state = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = _state.asStateFlow()

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        return ExoPlayer.Builder(context).build().also { exo ->
            exo.volume = _state.value.volume
            exo.addListener(
                object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _state.update { it.copy(isPlaying = isPlaying, durationMs = exo.duration.coerceAtLeast(0L)) }
                        if (isPlaying) startTicker() else stopTicker()
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        stopTicker()
                        _state.update {
                            it.copy(isPlaying = false, error = "Erro ao reproduzir áudio: ${error.errorCodeName}")
                        }
                    }
                },
            )
            player = exo
        }
    }

    fun togglePlay(recordId: String, audioUrl: String) {
        val exo = ensurePlayer()
        if (_state.value.currentRecordId != recordId) {
            _state.update {
                it.copy(currentRecordId = recordId, positionMs = 0L, durationMs = 0L, error = null)
            }
            exo.setMediaItem(MediaItem.fromUri(audioUrl))
            exo.prepare()
            exo.play()
        } else if (exo.isPlaying) {
            exo.pause()
        } else {
            exo.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val exo = player ?: return
        exo.seekTo(positionMs.coerceAtLeast(0L))
        _state.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun setVolume(volume: Float) {
        val safe = volume.coerceIn(0f, 1f)
        player?.volume = safe
        _state.update { it.copy(volume = safe) }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (true) {
                val exo = player ?: break
                _state.update {
                    it.copy(
                        positionMs = exo.currentPosition.coerceAtLeast(0L),
                        durationMs = exo.duration.coerceAtLeast(it.durationMs),
                    )
                }
                delay(250L)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    fun release() {
        stopTicker()
        player?.release()
        player = null
        _state.value = AudioPlayerState()
    }
}
