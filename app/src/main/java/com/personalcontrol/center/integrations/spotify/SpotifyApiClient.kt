package com.personalcontrol.center.integrations.spotify

import com.personalcontrol.center.core.database.SpotifyDao
import com.personalcontrol.center.core.database.SpotifyPlaybackEntity
import com.personalcontrol.center.core.security.CredentialKeys
import com.personalcontrol.center.core.security.OAuthCallbackManager
import com.personalcontrol.center.core.security.PendingOAuthSession
import com.personalcontrol.center.core.security.PkceHelper
import com.personalcontrol.center.core.security.SecureCredentialStore
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.url
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.http.contentType
import io.ktor.http.encodeURLQueryComponent
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

enum class SpotifyControlAction(val label: String) {
    PLAY("tocar"),
    PAUSE("pausar"),
    NEXT("próxima faixa"),
    PREVIOUS("faixa anterior"),
}

@Serializable
private data class SpotifyTokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String? = null,
)

@Serializable
private data class SpotifyProfileResponse(
    @SerialName("display_name") val displayName: String? = null,
    val product: String? = null,
)

@Serializable
private data class SpotifyImageDto(val url: String)

@Serializable
private data class SpotifyArtistDto(val name: String)

@Serializable
private data class SpotifyAlbumDto(val name: String, val images: List<SpotifyImageDto> = emptyList())

@Serializable
private data class SpotifyTrackDto(
    val id: String? = null,
    val name: String,
    @SerialName("duration_ms") val durationMs: Long = 0L,
    val artists: List<SpotifyArtistDto> = emptyList(),
    val album: SpotifyAlbumDto? = null,
)

@Serializable
private data class SpotifyDeviceDto(
    val id: String? = null,
    val name: String? = null,
    val type: String? = null,
    @SerialName("is_active") val isActive: Boolean = false,
    @SerialName("volume_percent") val volumePercent: Int? = null,
)

@Serializable
private data class SpotifyDevicesResponse(
    val devices: List<SpotifyDeviceDto> = emptyList(),
)

@Serializable
private data class SpotifyTransferRequest(
    @SerialName("device_ids") val deviceIds: List<String>,
    val play: Boolean = true,
)

@Serializable
private data class SpotifyPlayerResponse(
    @SerialName("is_playing") val isPlaying: Boolean = false,
    @SerialName("progress_ms") val progressMs: Long? = null,
    val item: SpotifyTrackDto? = null,
    val device: SpotifyDeviceDto? = null,
)

@Singleton
class SpotifyApiClient @Inject constructor(
    private val httpClient: HttpClient,
    private val credentials: SecureCredentialStore,
    private val oauthManager: OAuthCallbackManager,
    private val spotifyDao: SpotifyDao,
) {
    @Volatile private var cachedIsPremium: Boolean? = null

    suspend fun isConfigured(): Boolean = credentials.hasSecret(CredentialKeys.SPOTIFY_ACCESS_TOKEN)

    suspend fun buildAuthorizeUrl(clientId: String): String {
        val cleanId = clientId.trim()
        credentials.putSecret(CredentialKeys.SPOTIFY_CLIENT_ID, cleanId)
        val pkce = PkceHelper.generate()
        oauthManager.registerSession(
            state = pkce.state,
            session = PendingOAuthSession(
                provider = "spotify",
                clientId = cleanId,
                codeVerifier = pkce.codeVerifier,
                redirectUri = OAuthCallbackManager.SPOTIFY_REDIRECT_URI,
            ),
        )
        val scopes = "user-read-playback-state user-modify-playback-state user-read-currently-playing user-read-private"
        return "https://accounts.spotify.com/authorize" +
            "?client_id=${cleanId.encodeURLQueryComponent()}" +
            "&response_type=code" +
            "&redirect_uri=${OAuthCallbackManager.SPOTIFY_REDIRECT_URI.encodeURLQueryComponent()}" +
            "&code_challenge_method=S256" +
            "&code_challenge=${pkce.codeChallenge.encodeURLQueryComponent()}" +
            "&state=${pkce.state.encodeURLQueryComponent()}" +
            "&scope=${scopes.encodeURLQueryComponent()}"
    }

    suspend fun exchangeCode(code: String, session: PendingOAuthSession): Result<Unit> = runCatching {
        val response = httpClient.submitForm(
            url = "https://accounts.spotify.com/api/token",
            formParameters = Parameters.build {
                append("grant_type", "authorization_code")
                append("code", code)
                append("redirect_uri", session.redirectUri)
                append("client_id", session.clientId)
                append("code_verifier", session.codeVerifier)
            },
        )
        if (!response.status.isSuccess()) {
            error("Spotify OAuth HTTP ${response.status.value}: ${response.bodyAsText().take(120)}")
        }
        val token = response.body<SpotifyTokenResponse>()
        credentials.putSecret(CredentialKeys.SPOTIFY_ACCESS_TOKEN, token.accessToken)
        token.refreshToken?.let { credentials.putSecret(CredentialKeys.SPOTIFY_REFRESH_TOKEN, it) }
    }

    private suspend fun refreshAccessToken(): Boolean {
        val clientId = credentials.getSecret(CredentialKeys.SPOTIFY_CLIENT_ID) ?: return false
        val refreshToken = credentials.getSecret(CredentialKeys.SPOTIFY_REFRESH_TOKEN) ?: return false
        val response = runCatching {
            httpClient.submitForm(
                url = "https://accounts.spotify.com/api/token",
                formParameters = Parameters.build {
                    append("grant_type", "refresh_token")
                    append("refresh_token", refreshToken)
                    append("client_id", clientId)
                },
            )
        }.getOrNull() ?: return false
        if (!response.status.isSuccess()) return false
        val token = runCatching { response.body<SpotifyTokenResponse>() }.getOrNull() ?: return false
        credentials.putSecret(CredentialKeys.SPOTIFY_ACCESS_TOKEN, token.accessToken)
        token.refreshToken?.let { credentials.putSecret(CredentialKeys.SPOTIFY_REFRESH_TOKEN, it) }
        return true
    }

    suspend fun testConnection(): Result<String> = runCatching {
        val token = credentials.getSecret(CredentialKeys.SPOTIFY_ACCESS_TOKEN)
            ?: error("Spotify não autenticado")
        var response = httpClient.get("https://api.spotify.com/v1/me") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }
        if (response.status == HttpStatusCode.Unauthorized && refreshAccessToken()) {
            val newToken = credentials.getSecret(CredentialKeys.SPOTIFY_ACCESS_TOKEN)!!
            response = httpClient.get("https://api.spotify.com/v1/me") {
                header(HttpHeaders.Authorization, "Bearer $newToken")
            }
        }
        if (!response.status.isSuccess()) error("Spotify HTTP ${response.status.value}")
        val profile = response.body<SpotifyProfileResponse>()
        val isPremium = profile.product.equals("premium", ignoreCase = true)
        cachedIsPremium = isPremium
        val tierLabel = if (isPremium) "Premium" else "Free (somente leitura)"
        "Conectado: ${profile.displayName ?: "Usuário"} • $tierLabel"
    }

    suspend fun syncPlayback(): Result<Unit> = runCatching {
        var token = credentials.getSecret(CredentialKeys.SPOTIFY_ACCESS_TOKEN)
            ?: error("Spotify não autenticado")
        var response = httpClient.get("https://api.spotify.com/v1/me/player") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }
        if (response.status == HttpStatusCode.Unauthorized && refreshAccessToken()) {
            token = credentials.getSecret(CredentialKeys.SPOTIFY_ACCESS_TOKEN)!!
            response = httpClient.get("https://api.spotify.com/v1/me/player") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
        }
        if (response.status == HttpStatusCode.NoContent) {
            return@runCatching
        }
        if (!response.status.isSuccess()) {
            error("Spotify HTTP ${response.status.value}")
        }
        val player = response.body<SpotifyPlayerResponse>()
        val track = player.item ?: return@runCatching
        spotifyDao.upsertPlayback(
            SpotifyPlaybackEntity(
                id = 1,
                trackId = track.id ?: track.name,
                trackName = track.name,
                artistName = track.artists.joinToString(", ") { it.name },
                albumName = track.album?.name.orEmpty(),
                albumArtUrl = track.album?.images?.firstOrNull()?.url,
                durationMs = track.durationMs,
                progressMs = player.progressMs ?: 0L,
                isPlaying = player.isPlaying,
                deviceName = player.device?.name,
                deviceVolumePercent = player.device?.volumePercent,
                isPremiumAccount = cachedIsPremium,
                syncedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun seekTo(positionMs: Long): Result<Unit> = runCatching {
        val token = credentials.getSecret(CredentialKeys.SPOTIFY_ACCESS_TOKEN)
            ?: error("Conecte o Spotify em Ajustes")
        val response = httpClient.put("https://api.spotify.com/v1/me/player/seek") {
            header(HttpHeaders.Authorization, "Bearer $token")
            url { parameters.append("position_ms", positionMs.coerceAtLeast(0).toString()) }
        }
        check(response.status.isSuccess()) { "Spotify HTTP ${response.status.value}" }
        syncPlayback()
        Unit
    }

    suspend fun sendControl(action: SpotifyControlAction): Result<Unit> = runCatching {
        val token = credentials.getSecret(CredentialKeys.SPOTIFY_ACCESS_TOKEN)
            ?: error("Conecte o Spotify em Ajustes")
        val response = when (action) {
            SpotifyControlAction.PLAY -> httpClient.put("https://api.spotify.com/v1/me/player/play") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
            SpotifyControlAction.PAUSE -> httpClient.put("https://api.spotify.com/v1/me/player/pause") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
            SpotifyControlAction.NEXT -> httpClient.post("https://api.spotify.com/v1/me/player/next") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
            SpotifyControlAction.PREVIOUS -> httpClient.post("https://api.spotify.com/v1/me/player/previous") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
        }
        when (response.status) {
            HttpStatusCode.Forbidden -> error("Spotify Premium exigido para controlar reprodução.")
            HttpStatusCode.NotFound -> {
                if (action == SpotifyControlAction.PLAY && tryTransferAndPlay(token)) {
                    syncPlayback()
                    return@runCatching
                }
                error("Nenhum dispositivo Spotify ativo.")
            }
            else -> if (!response.status.isSuccess()) error("Spotify HTTP ${response.status.value}")
        }
        syncPlayback()
    }

    private suspend fun tryTransferAndPlay(token: String): Boolean {
        val devicesResp = runCatching {
            httpClient.get("https://api.spotify.com/v1/me/player/devices") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
        }.getOrNull() ?: return false
        if (!devicesResp.status.isSuccess()) return false
        val devices = runCatching { devicesResp.body<SpotifyDevicesResponse>().devices }.getOrNull()
            ?: return false
        val target = devices.firstOrNull { it.type.equals("Smartphone", ignoreCase = true) && !it.id.isNullOrBlank() }
            ?: devices.firstOrNull { !it.id.isNullOrBlank() }
            ?: return false
        val transferResp = runCatching {
            httpClient.put("https://api.spotify.com/v1/me/player") {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(SpotifyTransferRequest(deviceIds = listOf(target.id!!), play = true))
            }
        }.getOrNull() ?: return false
        return transferResp.status.isSuccess()
    }
}
