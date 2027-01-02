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
    val DEMANDER_MCP_KEY = stringPreferencesKey("demander_mcp_key")
    val REDMINE_API_KEY = stringPreferencesKey("redmine_api_key")

    val OPENAI_ADMIN_API_KEY = stringPreferencesKey("openai_admin_api_key")

    val MUSE_META_API_KEY = stringPreferencesKey("muse_meta_api_key")
    val MUSE_ENDPOINT_URL = stringPreferencesKey("muse_endpoint_url")
    val MUSE_AUTH_TOKEN = stringPreferencesKey("muse_auth_token")

    val MUSE_GADGET_IDENTITY_MAC = stringPreferencesKey("muse_gadget_identity_mac")
    val MUSE_GADGET_PAIRING_JSON = stringPreferencesKey("muse_gadget_pairing_json")
    val MUSE_GADGET_SDK_TOKEN = stringPreferencesKey("muse_gadget_sdk_token")
    val MUSE_GADGET_ALLOW_HOME = stringPreferencesKey("muse_gadget_allow_home")

    val OPENAI_CHAT_API_KEY = stringPreferencesKey("openai_chat_api_key")
    val DOT_ENDPOINT_URL = stringPreferencesKey("dot_endpoint_url")
    val DOT_AUTH_TOKEN = stringPreferencesKey("dot_auth_token")

    val MICROSOFT_CLIENT_ID = stringPreferencesKey("microsoft_client_id")
    val MICROSOFT_ACCESS_TOKEN = stringPreferencesKey("microsoft_access_token")
    val MICROSOFT_REFRESH_TOKEN = stringPreferencesKey("microsoft_refresh_token")

    val SMARTTHINGS_OAUTH_CONFIG = stringPreferencesKey("lumi_smartthings_oauth_config")
    val SMARTTHINGS_OAUTH_TOKENS = stringPreferencesKey("lumi_smartthings_oauth_tokens")

    val DECK_PAIRING = stringPreferencesKey("lumi_deck_pairing")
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

    suspend fun exportAllDecrypted(): Map<String, String> {
        val raw = context.secureCredentialsDataStore.data.first().asMap()
        val result = linkedMapOf<String, String>()
        raw.forEach { (key, value) ->
            val encoded = value as? String ?: return@forEach
            val decrypted = crypto.decrypt(encoded)
            if (!decrypted.isNullOrBlank()) {
                result[key.name] = decrypted
            }
        }
        return result
    }

    suspend fun importAllEncrypted(entries: Map<String, String>) {
        if (entries.isEmpty()) return
        context.secureCredentialsDataStore.edit { prefs ->
            entries.forEach { (name, value) ->
                if (value.isNotBlank()) {
                    prefs[stringPreferencesKey(name)] = crypto.encrypt(value.trim())
                }
            }
        }
    }
}
