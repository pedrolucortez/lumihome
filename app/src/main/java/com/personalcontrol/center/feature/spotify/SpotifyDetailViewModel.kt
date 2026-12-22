package com.personalcontrol.center.feature.spotify

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalcontrol.center.core.database.SpotifyDao
import com.personalcontrol.center.domain.model.SpotifyPlayback
import com.personalcontrol.center.integrations.spotify.SpotifyApiClient
import com.personalcontrol.center.integrations.spotify.SpotifyControlAction
import com.personalcontrol.center.integrations.spotify.SpotifyLocalMediaBridge
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SpotifyDetailUiState(
    val playback: SpotifyPlayback? = null,
    val feedbackMessage: String? = null,
)

@HiltViewModel
class SpotifyDetailViewModel @Inject constructor(
    spotifyDao: SpotifyDao,
    private val spotifyLocalBridge: SpotifyLocalMediaBridge,
    private val spotifyApiClient: SpotifyApiClient,
) : ViewModel() {

    private val _feedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SpotifyDetailUiState> = combine(
        spotifyDao.observePlayback(),
        _feedback.asStateFlow(),
    ) { entity, feedback ->
        SpotifyDetailUiState(
            playback = entity?.let {
                SpotifyPlayback(
                    trackId = it.trackId,
                    trackName = it.trackName,
                    artistName = it.artistName,
                    albumName = it.albumName,
                    albumArtUrl = it.albumArtUrl,
                    durationMs = it.durationMs,
                    progressMs = it.progressMs,
                    isPlaying = it.isPlaying,
                    deviceName = it.deviceName,
                    deviceVolumePercent = it.deviceVolumePercent,
                    isPremiumAccount = it.isPremiumAccount,
                    syncedAt = it.syncedAt,
                )
            },
            feedbackMessage = feedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SpotifyDetailUiState(),
    )

    fun control(action: SpotifyControlAction) {
        viewModelScope.launch {
            if (spotifyLocalBridge.hasActiveSession() || spotifyLocalBridge.hasNotificationAccess()) {
                spotifyLocalBridge.controlLocal(action)
                    .onSuccess { return@launch }
            }
            if (spotifyApiClient.isConfigured()) {
                spotifyApiClient.sendControl(action)
                    .onFailure { err ->
                        _feedback.value = err.message ?: "Erro ao controlar Spotify"
                    }
                return@launch
            }
            spotifyLocalBridge.controlLocal(action)
        }
    }

    fun openSpotifyApp() {
        if (!spotifyLocalBridge.openSpotifyApp()) {
            _feedback.value = "Spotify não encontrado neste aparelho"
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }
}
