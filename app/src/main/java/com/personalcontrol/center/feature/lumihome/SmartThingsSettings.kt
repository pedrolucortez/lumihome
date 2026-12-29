package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val stDateFormat = SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("pt-BR"))

private fun formatTimestamp(ms: Long): String = synchronized(stDateFormat) {
    stDateFormat.format(Date(ms))
}

@Composable
internal fun SmartThingsSettings(vm: LumiHomeViewModel) {
    val context = LocalContext.current
    val state by vm.smartThingsState.collectAsStateWithLifecycle()

    var showOAuthForm by remember { mutableStateOf(false) }
    var showLegacyForm by remember { mutableStateOf(false) }

    var clientId by remember(state.savedClientId) { mutableStateOf(state.savedClientId) }
    var clientSecret by remember { mutableStateOf("") }
    var redirectUri by remember(state.savedRedirectUri) {
        mutableStateOf(state.savedRedirectUri.ifBlank { SmartThingsOAuth.DEFAULT_REDIRECT_URI })
    }
    var authCodeOrUrl by remember { mutableStateOf("") }
    var oauthStarted by remember { mutableStateOf(false) }

    var legacyToken by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }

    val isOAuth = state.authMode == SmartThingsAuthMode.OAUTH
    val isLegacy = state.authMode == SmartThingsAuthMode.LEGACY_PAT

    LumiPanel {
        LumiLabel("Samsung SmartThings · Ar-condicionado", 17, bold = true)
        LumiLabel(
            text = when {
                state.configured && state.loading -> "Consultando aparelhos…"
                isOAuth && state.needsReauth -> "OAuth 2.0 · Reconexão necessária"
                isOAuth && state.error != null -> "OAuth 2.0 · Falha na última consulta"
                isOAuth && state.entities.isEmpty() -> "OAuth 2.0 · Conectado (nenhum ar-condicionado encontrado)"
                isOAuth -> "OAuth 2.0 · Renovação automática · ${state.entities.size} aparelho(s)"
                isLegacy && state.error != null -> "PAT legado · Falha na última consulta"
                isLegacy -> "PAT legado (expira em 24h) · ${state.entities.size} aparelho(s)"
                else -> "Desconectado"
            },
            size = 14,
            color = when {
                isOAuth && state.error == null && !state.needsReauth -> LumiGood
                isLegacy && state.error == null -> LumiMuted
                else -> LumiMuted
            },
            bold = true,
        )

        if (isOAuth) {
            state.tokenExpiresAtMs?.let { exp ->
                LumiLabel("Access token válido até: ${formatTimestamp(exp)}", 12, LumiMuted)
            }
            val lastRefreshLabel = state.lastRefreshedAtMs?.let { formatTimestamp(it) } ?: "—"
            LumiLabel(
                "Última renovação: $lastRefreshLabel · ${state.refreshCount} renovação(ões) automática(s)",
                12,
                LumiMuted,
            )
        } else if (isLegacy) {
            LumiLabel(
                "Este modo usa PAT pessoal (24h). Configure OAuth 2.0 abaixo para eliminar a troca diária.",
                12,
                LumiMuted,
            )
        }

        (problem ?: state.error)?.let { LumiLabel(it, 13, LumiError) }
        info?.let { LumiLabel(it, 13, LumiGood) }

        state.entities.forEach { entity ->
            LumiLabel(
                entity.name + " · " + when {
                    !entity.available -> "indisponível"
                    entity.state == "off" -> "desligado"
                    else -> "ligado"
                },
                13,
                LumiText,
            )
        }

        val editingOAuth = showOAuthForm || (!state.configured && !showLegacyForm) || (isOAuth && state.needsReauth)
        val editingLegacy = showLegacyForm && !editingOAuth

        if (editingOAuth) {
            LumiLabel(
                "Crie um app OAuth-In no SmartThings CLI (smartthings apps:create) com os escopos r:devices:* e x:devices:* e a Redirect URI abaixo.",
                12,
                LumiMuted,
            )
            OutlinedTextField(
                colors = lumiFieldColors(),
                value = clientId,
                onValueChange = { clientId = it; problem = null; info = null },
                label = { Text("Client ID (OAuth-In)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                colors = lumiFieldColors(),
                value = clientSecret,
                onValueChange = { clientSecret = it; problem = null; info = null },
                label = {
                    Text(
                        if (state.hasSavedClientSecret && clientId.trim() == state.savedClientId) {
                            "Client Secret (em branco mantém o salvo)"
                        } else {
                            "Client Secret (OAuth-In)"
                        },
                    )
                },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                colors = lumiFieldColors(),
                value = redirectUri,
                onValueChange = { redirectUri = it; problem = null; info = null },
                label = { Text("Redirect URI") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LumiChip(
                    "https://httpbin.org/get",
                    redirectUri.trim() == SmartThingsOAuth.DEFAULT_REDIRECT_URI,
                ) { redirectUri = SmartThingsOAuth.DEFAULT_REDIRECT_URI }
                LumiChip(
                    "Deep link do app",
                    redirectUri.trim() == SmartThingsOAuth.DEEP_LINK_REDIRECT_URI,
                ) { redirectUri = SmartThingsOAuth.DEEP_LINK_REDIRECT_URI }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LumiChip(if (busy) "Aguarde…" else "1. Abrir login Samsung", true) {
                    if (!busy) {
                        busy = true
                        problem = null
                        info = null
                        vm.beginSmartThingsOAuth(clientId, clientSecret, redirectUri) { url, error ->
                            busy = false
                            if (error != null) {
                                problem = error
                            } else if (url != null) {
                                oauthStarted = true
                                info = "Faça login na conta Samsung e cole abaixo a URL de retorno ou o código (code)."
                                vm.oauthManager.openAuthUrl(context, url)
                            }
                        }
                    }
                }
                if (state.configured) {
                    LumiChip("Cancelar") {
                        showOAuthForm = false
                        oauthStarted = false
                        authCodeOrUrl = ""
                        clientSecret = ""
                        problem = null
                        info = null
                    }
                } else {
                    LumiChip("Usar PAT (24h)") {
                        showLegacyForm = true
                        showOAuthForm = false
                        problem = null
                        info = null
                    }
                }
            }

            if (oauthStarted || authCodeOrUrl.isNotBlank()) {
                OutlinedTextField(
                    colors = lumiFieldColors(),
                    value = authCodeOrUrl,
                    onValueChange = { authCodeOrUrl = it; problem = null; info = null },
                    label = { Text("URL de retorno, JSON ou código (code)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LumiChip(if (busy) "Conectando…" else "2. Concluir conexão OAuth", true) {
                    if (authCodeOrUrl.isBlank()) {
                        problem = "Cole a URL de retorno ou o código (code) antes de concluir."
                    } else if (!busy) {
                        busy = true
                        problem = null
                        info = null
                        vm.completeSmartThingsOAuth(authCodeOrUrl) { error ->
                            busy = false
                            if (error != null) {
                                problem = error
                            } else {
                                authCodeOrUrl = ""
                                clientSecret = ""
                                oauthStarted = false
                                showOAuthForm = false
                                info = "OAuth 2.0 conectado! O token agora será renovado automaticamente."
                            }
                        }
                    }
                }
            }
        } else if (editingLegacy) {
            OutlinedTextField(
                colors = lumiFieldColors(),
                value = legacyToken,
                onValueChange = { legacyToken = it; problem = null; info = null },
                label = { Text("Token SmartThings (PAT)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            LumiLabel("Use um token com leitura e execução de dispositivos. PATs expiram em 24 horas.", 12, LumiMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LumiChip(if (busy) "Conectando…" else "Conectar PAT", true) {
                    if (legacyToken.isBlank()) problem = "Cole o token antes de conectar."
                    else if (!busy) {
                        busy = true
                        problem = null
                        vm.connectSmartThings(legacyToken) { error ->
                            busy = false
                            problem = error
                            if (error == null) {
                                legacyToken = ""
                                showLegacyForm = false
                            }
                        }
                    }
                }
                LumiChip("Voltar para OAuth") {
                    showLegacyForm = false
                    legacyToken = ""
                    problem = null
                }
            }
        }

        if (state.configured && !editingOAuth && !editingLegacy) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isLegacy) {
                    LumiChip("Migrar para OAuth 2.0", true) {
                        showOAuthForm = true
                        showLegacyForm = false
                        problem = null
                        info = null
                    }
                }
                LumiChip("Atualizar") { vm.refreshSmartThings() }
                if (isOAuth) {
                    LumiChip(if (busy) "Renovando…" else "Testar renovação") {
                        if (!busy) {
                            busy = true
                            problem = null
                            info = null
                            vm.forceRefreshSmartThingsToken { error ->
                                busy = false
                                if (error != null) problem = error
                                else info = "Refresh token rotacionado e dispositivos atualizados!"
                            }
                        }
                    }
                    LumiChip("Reconfigurar OAuth") {
                        showOAuthForm = true
                        problem = null
                        info = null
                    }
                } else {
                    LumiChip("Trocar PAT") {
                        showLegacyForm = true
                        problem = null
                        info = null
                    }
                }
                LumiChip("Desconectar") { vm.disconnectSmartThings() }
            }
        }
    }
}
