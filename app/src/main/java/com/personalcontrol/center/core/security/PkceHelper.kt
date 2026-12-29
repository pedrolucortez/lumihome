package com.personalcontrol.center.core.security

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

data class PkcePair(
    val codeVerifier: String,
    val codeChallenge: String,
    val state: String,
)

object PkceHelper {
    private val secureRandom = SecureRandom()

    fun generate(): PkcePair {
        val verifierBytes = ByteArray(48)
        secureRandom.nextBytes(verifierBytes)
        val verifier = Base64.getUrlEncoder().withoutPadding().encodeToString(verifierBytes)
        val stateBytes = ByteArray(16)
        secureRandom.nextBytes(stateBytes)
        val state = Base64.getUrlEncoder().withoutPadding().encodeToString(stateBytes)
        return PkcePair(
            codeVerifier = verifier,
            codeChallenge = challengeFor(verifier),
            state = state,
        )
    }

    fun challengeFor(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }
}

data class PendingOAuthSession(
    val provider: String, // "spotify" or "google"
    val clientId: String,
    val codeVerifier: String,
    val redirectUri: String,
)

@Singleton
class OAuthCallbackManager @Inject constructor() {
    private val pendingSessions = ConcurrentHashMap<String, PendingOAuthSession>()
    private val _callbacks = MutableSharedFlow<Uri>(extraBufferCapacity = 4)
    val callbacks: SharedFlow<Uri> = _callbacks.asSharedFlow()

    fun registerSession(state: String, session: PendingOAuthSession) {
        pendingSessions[state] = session
    }

    fun consumeSession(state: String?): PendingOAuthSession? =
        if (state.isNullOrBlank()) null else pendingSessions.remove(state)

    fun onCallbackUri(uri: Uri) {
        _callbacks.tryEmit(uri)
    }

    fun openAuthUrl(context: Context, url: String) {
        val parsed = Uri.parse(url)
        runCatching {
            val customTabs = CustomTabsIntent.Builder().build()
            customTabs.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            customTabs.launchUrl(context, parsed)
        }.onFailure {
            val fallback = Intent(Intent.ACTION_VIEW, parsed).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(fallback)
        }
    }

    companion object {
        const val SPOTIFY_REDIRECT_URI = "personalcontrol://callback/spotify"
        const val GOOGLE_REDIRECT_URI = "personalcontrol://callback/google"
        const val MICROSOFT_REDIRECT_URI = "personalcontrol://callback/microsoft"
        const val SMARTTHINGS_REDIRECT_URI = "personalcontrol://callback/smartthings"
    }
}
