package com.personalcontrol.center.core.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.secureCredentialsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "secure_credentials",
)

object CredentialKeys {
    val SPOTIFY_CLIENT_ID = stringPreferencesKey("spotify_client_id")
    val SPOTIFY_ACCESS_TOKEN = stringPreferencesKey("spotify_access_token")
    val SPOTIFY_REFRESH_TOKEN = stringPreferencesKey("spotify_refresh_token")

    val GOOGLE_CLIENT_ID = stringPreferencesKey("google_client_id")
    val GOOGLE_ACCESS_TOKEN = stringPreferencesKey("google_access_token")
    val GOOGLE_REFRESH_TOKEN = stringPreferencesKey("google_refresh_token")

    val REDMINE_BASE_URL = stringPreferencesKey("redmine_base_url")
    val REDMINE_API_KEY = stringPreferencesKey("redmine_api_key")

    val OPENAI_ADMIN_API_KEY = stringPreferencesKey("openai_admin_api_key")

    val MUSE_META_API_KEY = stringPreferencesKey("muse_meta_api_key")
    val MUSE_ENDPOINT_URL = stringPreferencesKey("muse_endpoint_url")
    val MUSE_AUTH_TOKEN = stringPreferencesKey("muse_auth_token")

    val OPENAI_CHAT_API_KEY = stringPreferencesKey("openai_chat_api_key")
    val DOT_ENDPOINT_URL = stringPreferencesKey("dot_endpoint_url")
    val DOT_AUTH_TOKEN = stringPreferencesKey("dot_auth_token")

    val MICROSOFT_CLIENT_ID = stringPreferencesKey("microsoft_client_id")
    val MICROSOFT_ACCESS_TOKEN = stringPreferencesKey("microsoft_access_token")
    val MICROSOFT_REFRESH_TOKEN = stringPreferencesKey("microsoft_refresh_token")
}

@Singleton
class SecureCredentialStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val crypto: KeystoreCryptoManager,
) {
    suspend fun putSecret(key: Preferences.Key<String>, value: String?) {
        context.secureCredentialsDataStore.edit { prefs ->
            if (value.isNullOrBlank()) {
                prefs.remove(key)
            } else {
                prefs[key] = crypto.encrypt(value.trim())
            }
        }
    }

    suspend fun getSecret(key: Preferences.Key<String>): String? {
        val encrypted = context.secureCredentialsDataStore.data
            .map { it[key] }
            .first()
        return encrypted?.let(crypto::decrypt)
    }

    suspend fun hasSecret(key: Preferences.Key<String>): Boolean = !getSecret(key).isNullOrBlank()

    suspend fun clearAll(vararg keys: Preferences.Key<String>) {
        context.secureCredentialsDataStore.edit { prefs ->
            keys.forEach(prefs::remove)
        }
    }
}
