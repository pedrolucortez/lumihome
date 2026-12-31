package com.personalcontrol.center.integrations.muse.gadget

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.personalcontrol.center.BuildConfig
import com.personalcontrol.center.core.common.WavAudioEncoder
import com.personalcontrol.center.core.database.MuseAlertEntity
import com.personalcontrol.center.core.database.MuseDao
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.core.security.CredentialKeys
import com.personalcontrol.center.core.security.SecureCredentialStore
import com.personalcontrol.center.integrations.muse.MuseWebhookClient
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

enum class MuseConnectionStatus(val label: String) {
    UNPAIRED("Não pareado"),
    PAIRING("Pareando…"),
    CONNECTING("Conectando…"),
    CONNECTED("Conectado"),
    RECONNECTING("Reconectando…"),
    ERROR("Erro"),
}

data class MuseGadgetUiState(
    val paired: Boolean = false,
    val connectionStatus: MuseConnectionStatus = MuseConnectionStatus.UNPAIRED,
    val statusDetail: String = "Configure o pareamento ou Meta API Key em Ajustes → Muse",
    val museName: String? = null,
    val identity: MuseIdentity? = null,
    val sdkTokenSet: Boolean = false,
    val metaApiConfigured: Boolean = false,
    val metaModel: String = "muse-spark-1.3",
    val allowHomeControl: Boolean = false,
    val pairingProgress: String? = null,
    val activeCard: MuseScreenCard? = null,
    val spaceCard: MuseScreenCard? = null,
    val replyCard: MuseReplyCard? = null,
    val chatMessages: List<MuseChatMessage> = emptyList(),
    val streamingReply: String? = null,
    val agentActivity: String? = null,
    val isSending: Boolean = false,
) {
    val isConnected: Boolean get() = connectionStatus == MuseConnectionStatus.CONNECTED
    val canChat: Boolean get() = isConnected || metaApiConfigured
    val headerStatusLabel: String
        get() = when {
            isConnected -> "Conectado"
            paired -> connectionStatus.label
            metaApiConfigured -> "Meta API"
            connectionStatus == MuseConnectionStatus.PAIRING -> connectionStatus.label
            sdkTokenSet -> "Aguardando BLE"
            else -> "Não conectado"
        }
}

/**
 * Singleton coordinator owning Muse identity, pairing credentials, BLE setup,
 * Noise XX cloud reconnect loop, streaming chat, and floating `screen.show` cards.
 */
@Singleton
class MuseGadgetManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val credentials: SecureCredentialStore,
    private val cloudApi: MuseCloudApi,
    private val commandHandler: MuseGadgetCommandHandler,
    private val museDao: MuseDao,
    private val museWebhookClient: MuseWebhookClient,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val json: Json,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(MuseGadgetUiState())
    val state: StateFlow<MuseGadgetUiState> = _state.asStateFlow()
    private val _navigationEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val navigationEvents: SharedFlow<String> = _navigationEvents.asSharedFlow()

    @Volatile private var started = false
    @Volatile private var pairingData: MusePairingData? = null
    @Volatile private var pairingGeneration = 0L
    @Volatile private var identity: MuseIdentity? = null
    @Volatile private var sdkToken: String? = null
    @Volatile private var allowHomeControl = false
    @Volatile private var standbyActive = false
    @Volatile private var restDisplayMode = "background"
    @Volatile private var activeSession: MuseLinkSession? = null

    private var connectionJob: Job? = null
    private var tokenRefreshJob: Job? = null
    private var subscribeJob: Job? = null
    private var cardExpiryJob: Job? = null
    private var spaceCardExpiryJob: Job? = null
    private var replyCardExpiryJob: Job? = null
    private var bleTransport: MuseBlePeripheralTransport? = null
    private var bleController: MuseBleSetupController? = null
    private val refreshMutex = Mutex()
    private val reconnectSignal = Channel<Unit>(Channel.CONFLATED)
    @Volatile private var networkCallbackRegistered = false

    private sealed interface RefreshOutcome {
        data class Refreshed(val data: MusePairingData) : RefreshOutcome
        data class TransientFailure(val status: Int?) : RefreshOutcome
        data class AuthRejected(val status: Int?, val detail: String? = null) : RefreshOutcome
    }

    private val streamingBuffers = LinkedHashMap<String, StringBuilder>()

    init {
        commandHandler.allowHomeControlProvider = { allowHomeControl }
        commandHandler.activeCardGetter = { _state.value.activeCard }
        commandHandler.spaceCardGetter = { _state.value.spaceCard }
        commandHandler.onShowCard = ::showCard
        commandHandler.onClearCard = ::dismissCard
        commandHandler.onShowSpaceCard = ::showSpaceCard
        commandHandler.onClearSpaceCard = ::dismissSpaceCard
        commandHandler.onNavigate = { target -> _navigationEvents.tryEmit(target) }
        commandHandler.connectionStatusProvider = { _state.value.connectionStatus.name.lowercase() }
        commandHandler.standbyActiveProvider = { standbyActive }
        commandHandler.restDisplayModeProvider = { restDisplayMode }
    }

    fun updateStandbyState(isStandby: Boolean, mode: String) {
        standbyActive = isStandby
        restDisplayMode = mode
    }

    fun start() {
        if (started) return
        started = true
        // Restore Bluetooth adapter name if a previous run exited mid-pairing.
        MuseBluetoothName.giveBack(context)
        registerNetworkCallback()
        scope.launch { loadAndConnect() }
    }

    private fun registerNetworkCallback() {
        if (networkCallbackRegistered) return
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(
                request,
                object : ConnectivityManager.NetworkCallback() {
                    @Volatile private var initialDelivered = false

                    override fun onAvailable(network: Network) {
                        if (!initialDelivered) {
                            initialDelivered = true
                            return
                        }
                        reconnectSignal.trySend(Unit)
                    }
                },
            )
            networkCallbackRegistered = true
        }.onFailure { err ->
            Log.w(TAG, "Unable to register network callback: ${err.message}")
        }
    }

    fun reconnectNow() {
        reconnectSignal.trySend(Unit)
        if (pairingData != null && connectionJob?.isActive != true) {
            startConnectionLoop()
        }
    }

    fun reloadFromStorage() {
        scope.launch {
            stopPairing()
            disconnectSession()
            loadAndConnect()
        }
    }

    fun isConnected(): Boolean = activeSession?.isRegistered == true

    private suspend fun loadAndConnect() {
        val loadedIdentity = loadOrCreateIdentity()
        val loadedPairing = loadPairing()
        val loadedSdk = credentials.getSecret(CredentialKeys.MUSE_GADGET_SDK_TOKEN)
        val loadedAllowHome = credentials.getSecret(CredentialKeys.MUSE_GADGET_ALLOW_HOME) == "true"
        val metaApiConfigured = credentials.hasSecret(CredentialKeys.MUSE_META_API_KEY)
        val metaModel = runCatching { preferencesDataStore.preferences.first().museModel }
            .getOrDefault("muse-spark-1.3")
        val persistedChat = runCatching {
            museDao.observeAlerts(limit = 60).first()
                .filter { it.id.startsWith("muse_u_") || it.id.startsWith("muse_a_") }
                .sortedBy { it.createdAt }
                .map { entity ->
                    MuseChatMessage(
                        id = entity.id,
                        role = if (entity.id.startsWith("muse_u_")) "user" else "assistant",
                        text = entity.fullDescription.ifBlank { entity.preview },
                        timestampMs = entity.createdAt,
                    )
                }
        }.getOrDefault(emptyList())

        val persistedCard = loadStandbyCard()
        val persistedSpaceCard = loadSpaceCard()

        identity = loadedIdentity.forPairing(loadedPairing)
        pairingData = loadedPairing
        sdkToken = loadedSdk
        allowHomeControl = loadedAllowHome

        _state.update {
            it.copy(
                identity = identity,
                paired = loadedPairing != null,
                sdkTokenSet = !loadedSdk.isNullOrBlank(),
                metaApiConfigured = metaApiConfigured,
                metaModel = metaModel,
                allowHomeControl = loadedAllowHome,
                activeCard = it.activeCard ?: persistedCard,
                spaceCard = it.spaceCard ?: persistedSpaceCard,
                chatMessages = if (it.chatMessages.isNotEmpty()) it.chatMessages else persistedChat,
                connectionStatus = if (loadedPairing != null) MuseConnectionStatus.CONNECTING else MuseConnectionStatus.UNPAIRED,
                statusDetail = when {
                    loadedPairing != null -> "Conectando à Muse…"
                    metaApiConfigured -> "Chat direto via Meta API ($metaModel)"
                    !loadedSdk.isNullOrBlank() -> "Token SDK salvo. Pareie via Bluetooth no app Muse."
                    else -> "Pronto para conectar via Meta API ou Bluetooth"
                },
            )
        }
        if (loadedPairing != null) {
            startConnectionLoop()
        }
    }

    private suspend fun loadOrCreateIdentity(): MuseIdentity {
        val savedMac = credentials.getSecret(CredentialKeys.MUSE_GADGET_IDENTITY_MAC)
        if (!savedMac.isNullOrBlank() && MuseIdentity.MAC_REGEX.matches(savedMac)) {
            return MuseIdentity(savedMac)
        }
        val freshMac = MuseIdentity.generateMac()
        credentials.putSecret(CredentialKeys.MUSE_GADGET_IDENTITY_MAC, freshMac)
        return MuseIdentity(freshMac)
    }

    private suspend fun loadPairing(): MusePairingData? {
        val raw = credentials.getSecret(CredentialKeys.MUSE_GADGET_PAIRING_JSON) ?: return null
        return runCatching { json.decodeFromString<MusePairingData>(raw) }.getOrNull()
    }

    private suspend fun savePairing(data: MusePairingData): Boolean {
        val encoded = json.encodeToString(data)
        credentials.putSecret(CredentialKeys.MUSE_GADGET_PAIRING_JSON, encoded)
        pairingData = data
        identity = identity?.forPairing(data)
        return true
    }

    suspend fun saveMetaApiKey(rawKey: String): Result<Unit> = runCatching {
        val clean = rawKey.trim()
        if (clean.isEmpty()) {
            credentials.clearAll(CredentialKeys.MUSE_META_API_KEY)
            _state.update {
                it.copy(
                    metaApiConfigured = false,
                    statusDetail = if (it.paired) it.statusDetail else "Pronto para conectar via Meta API ou Bluetooth",
                )
            }
        } else {
            credentials.putSecret(CredentialKeys.MUSE_META_API_KEY, clean)
            _state.update {
                it.copy(
                    metaApiConfigured = true,
                    statusDetail = if (it.isConnected) it.statusDetail else "Chat direto via Meta API (${it.metaModel})",
                )
            }
        }
    }

    suspend fun testMetaApiConnection(): Result<String> = museWebhookClient.testConnection()

    suspend fun setMetaModel(model: String) {
        preferencesDataStore.setMuseModel(model)
        _state.update {
            it.copy(
                metaModel = model,
                statusDetail = if (!it.isConnected && it.metaApiConfigured) "Chat direto via Meta API ($model)" else it.statusDetail,
            )
        }
    }

    suspend fun saveSdkToken(rawToken: String): Result<String> = runCatching {
        val clean = rawToken.trim()
        when {
            clean.isEmpty() -> {
                credentials.clearAll(CredentialKeys.MUSE_GADGET_SDK_TOKEN)
                sdkToken = null
                _state.update { it.copy(sdkTokenSet = false) }
                "Token SDK removido."
            }
            clean.startsWith("LLM_") -> {
                saveMetaApiKey(clean).getOrThrow()
                "Chave Meta API (LLM_...) detectada e salva! O chat direto já está liberado."
            }
            MuseServerHosts.isValidSdkToken(clean) -> {
                credentials.putSecret(CredentialKeys.MUSE_GADGET_SDK_TOKEN, clean)
                sdkToken = clean
                _state.update {
                    it.copy(
                        sdkTokenSet = true,
                        statusDetail = if (!it.paired && !it.metaApiConfigured) {
                            "Token SDK salvo. Pareie via Bluetooth no app Muse."
                        } else {
                            it.statusDetail
                        },
                    )
                }
                "Token SDK (mgst_...) salvo. Agora toque em Parear via Bluetooth no app oficial Muse para concluir a vinculação."
            }
            else -> throw IllegalArgumentException(
                "Token inválido. Use mgst_... (SDK Token do Muse Gadget) ou LLM_... (Meta Model API Key de dev.meta.ai).",
            )
        }
    }

    suspend fun importPairingJson(rawJson: String): Result<Unit> = runCatching {
        val clean = rawJson.trim()
        require(clean.isNotEmpty()) { "Cole o conteúdo JSON do pairing.json." }
        val obj = runCatching { json.parseToJsonElement(clean) as? JsonObject }.getOrNull()
            ?: error("JSON inválido.")
        val accessToken = obj.stringOrNull("access_token") ?: obj.stringOrNull("accessToken")
        val refreshToken = obj.stringOrNull("refresh_token") ?: obj.stringOrNull("refreshToken")
        require(!accessToken.isNullOrBlank() && !refreshToken.isNullOrBlank()) {
            "O JSON precisa conter access_token e refresh_token."
        }
        val apiUrl = obj.stringOrNull("api_url") ?: obj.stringOrNull("apiUrl").orEmpty()
        val apiUrlV2 = obj.stringOrNull("api_url_v2") ?: obj.stringOrNull("apiUrlV2").orEmpty()
        val noiseHost = obj.stringOrNull("noise_host") ?: obj.stringOrNull("noiseHost").orEmpty()
        require(
            MuseServerHosts.isApiAllowed(apiUrl) &&
                MuseServerHosts.isApiAllowed(apiUrlV2) &&
                MuseServerHosts.isNoiseAllowed(noiseHost),
        ) { "Host no JSON não é permitido." }

        val currentIdentity = identity ?: loadOrCreateIdentity()
        val nodeId = (obj.stringOrNull("node_id") ?: obj.stringOrNull("nodeId"))
            ?.takeIf { MuseIdentity.NODE_ID_REGEX.matches(it) }
            ?: currentIdentity.setupNodeId
        val apiRoot = MuseServerHosts.resolveApiRoot(apiUrlV2)
        val vmResult = cloudApi.fetchVms(accessToken, apiRoot)
        if (vmResult.status == 401 || vmResult.status == 403) {
            error("Credenciais recusadas pela Muse (HTTP ${vmResult.status}).")
        }
        if (vmResult.vms.isEmpty()) {
            error("Nenhuma VM encontrada para estas credenciais (HTTP ${vmResult.status ?: 0}).")
        }

        val imported = MusePairingData(
            accessToken = accessToken,
            refreshToken = refreshToken,
            nodeId = nodeId,
            username = obj.stringOrNull("username").orEmpty(),
            apiUrl = apiUrl,
            apiUrlV2 = apiUrlV2,
            noiseHost = noiseHost,
            preferredVmId = MuseIdentity.normalizePreferredVmId(
                obj.stringOrNull("preferred_vm_id") ?: obj.stringOrNull("preferredVmId"),
            ),
            refreshedAtMs = System.currentTimeMillis(),
        )
        stopPairing()
        pairingGeneration++
        savePairing(imported)
        identity = currentIdentity.forPairing(imported)
        _state.update {
            it.copy(
                paired = true,
                identity = identity,
                connectionStatus = MuseConnectionStatus.CONNECTING,
                statusDetail = "Pareamento importado! Conectando à Muse…",
            )
        }
        startConnectionLoop()
    }

    suspend fun setAllowHomeControl(enabled: Boolean) {
        allowHomeControl = enabled
        credentials.putSecret(CredentialKeys.MUSE_GADGET_ALLOW_HOME, if (enabled) "true" else "false")
        _state.update { it.copy(allowHomeControl = enabled) }
    }

    fun startPairing(): Result<Unit> = runCatching {
        stopPairing()
        val id = identity ?: error("Identidade Muse ainda carregando")
        val pairingSession = PairingSession(
            nodeId = id.setupNodeId,
            deviceId = id.deviceId,
            mac = id.mac,
            firmwareVersion = BuildConfig.VERSION_NAME,
            sdkToken = sdkToken,
        )
        val transport = MuseBlePeripheralTransport(context.applicationContext)
        val controller = MuseBleSetupController(
            pairing = pairingSession,
            identity = id,
            version = BuildConfig.VERSION_NAME,
            transport = transport,
            isOnline = ::isOnline,
            onProgress = { msg ->
                _state.update { it.copy(pairingProgress = msg, statusDetail = msg) }
            },
            onProvision = { creds, commit ->
                handleProvision(id, creds, commit)
            },
            onComplete = {
                scope.launch {
                    delay(1_200L)
                    stopPairing()
                    startConnectionLoop()
                }
            },
        )
        controller.start()
        transport.attachController(controller)

        bleTransport = transport
        bleController = controller

        _state.update {
            it.copy(
                connectionStatus = MuseConnectionStatus.PAIRING,
                pairingProgress = "Iniciando Bluetooth…",
                statusDetail = "Abrindo pareamento BLE (${id.bleName})…",
            )
        }

        scope.launch {
            runCatching {
                transport.open(id.bleName)
                _state.update {
                    it.copy(
                        pairingProgress = "Visível como ${id.bleName}. Abra o app Muse para adicionar este dispositivo.",
                        statusDetail = "Aguardando app Muse (${id.bleName})…",
                    )
                }
            }.onFailure { err ->
                stopPairing()
                _state.update {
                    it.copy(
                        connectionStatus = if (pairingData != null) MuseConnectionStatus.RECONNECTING else MuseConnectionStatus.ERROR,
                        pairingProgress = null,
                        statusDetail = err.message ?: "Falha ao iniciar pareamento Bluetooth",
                    )
                }
            }
        }
    }

    fun stopPairing() {
        bleController?.stop()
        bleController = null
        bleTransport?.shutdown()
        bleTransport = null
        _state.update { state ->
            state.copy(
                pairingProgress = null,
                connectionStatus = when {
                    state.connectionStatus != MuseConnectionStatus.PAIRING -> state.connectionStatus
                    pairingData != null -> MuseConnectionStatus.CONNECTING
                    else -> MuseConnectionStatus.UNPAIRED
                },
            )
        }
    }

    private suspend fun handleProvision(
        setupIdentity: MuseIdentity,
        creds: MuseProvisionCredentials,
        commit: (() -> Boolean) -> Boolean,
    ) {
        val apiRoot = MuseServerHosts.resolveApiRoot(creds.apiUrlV2)
        val vmResult = cloudApi.fetchVms(creds.accessToken, apiRoot)
        if (vmResult.status == 401 || vmResult.status == 403) {
            throw MuseProvisionFailed("error_auth_invalid")
        }
        if (vmResult.vms.isEmpty()) {
            throw MuseProvisionFailed("error_auth_failed")
        }
        val newPairing = MusePairingData(
            accessToken = creds.accessToken,
            refreshToken = creds.refreshToken,
            nodeId = setupIdentity.setupNodeId,
            username = creds.username,
            apiUrl = creds.apiUrl,
            apiUrlV2 = creds.apiUrlV2,
            noiseHost = creds.noiseHost,
            preferredVmId = creds.preferredVmId,
            refreshedAtMs = System.currentTimeMillis(),
        )
        var saved = false
        val encoded = json.encodeToString(newPairing)
        val committed = commit {
            saved = true
            true
        }
        if (!committed || !saved) throw MuseProvisionFailed("error_pairing_cancelled")

        pairingGeneration++
        credentials.putSecret(CredentialKeys.MUSE_GADGET_PAIRING_JSON, encoded)
        pairingData = newPairing
        identity = setupIdentity.forPairing(newPairing)
        _state.update {
            it.copy(
                paired = true,
                identity = identity,
                statusDetail = "Conta validada! Conectando à Muse…",
            )
        }
    }

    fun unpair(reason: String = "Dispositivo despareado") {
        stopPairing()
        pairingGeneration++
        pairingData = null
        identity = identity?.forPairing(null)
        disconnectSession()
        scope.launch {
            credentials.clearAll(CredentialKeys.MUSE_GADGET_PAIRING_JSON)
            clearStandbyCardFile()
            clearSpaceCardFile()
        }
        _state.update {
            it.copy(
                paired = false,
                museName = null,
                identity = identity,
                connectionStatus = MuseConnectionStatus.UNPAIRED,
                statusDetail = reason,
                activeCard = null,
                spaceCard = null,
                replyCard = null,
                streamingReply = null,
                agentActivity = null,
                isSending = false,
            )
        }
    }

    private fun startConnectionLoop() {
        connectionJob?.cancel()
        tokenRefreshJob?.cancel()
        val runGen = pairingGeneration
        startProactiveTokenRefreshLoop(runGen)
        connectionJob = scope.launch {
            var backoffMs = 2_000L
            var forceRefreshNext = false
            var consecutiveAuthFailures = 0

            while (runGen == pairingGeneration) {
                val current = pairingData ?: break
                val id = identity ?: break
                if (!isOnline()) {
                    _state.update {
                        it.copy(
                            connectionStatus = MuseConnectionStatus.RECONNECTING,
                            statusDetail = "Sem conexão com a internet",
                        )
                    }
                    awaitReconnectOrDelay(5_000L)
                    continue
                }

                _state.update {
                    it.copy(
                        connectionStatus = MuseConnectionStatus.CONNECTING,
                        statusDetail = "Buscando VM da Muse…",
                    )
                }

                val activePairing = when (val refresh = maybeRefreshToken(current, id, force = forceRefreshNext)) {
                    is RefreshOutcome.Refreshed -> {
                        forceRefreshNext = false
                        consecutiveAuthFailures = 0
                        refresh.data
                    }
                    is RefreshOutcome.TransientFailure -> {
                        _state.update {
                            it.copy(
                                connectionStatus = MuseConnectionStatus.RECONNECTING,
                                statusDetail = "Aguardando renovação do token Muse…",
                            )
                        }
                        awaitReconnectOrDelay(backoffMs)
                        backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
                        continue
                    }
                    is RefreshOutcome.AuthRejected -> {
                        if (!forceRefreshNext) {
                            // Keep trying with the current access token first in case it is still valid.
                            current
                        } else {
                            consecutiveAuthFailures += 1
                            forceRefreshNext = true
                            val expired = consecutiveAuthFailures >= 3
                            _state.update {
                                it.copy(
                                    connectionStatus = if (expired) MuseConnectionStatus.ERROR else MuseConnectionStatus.RECONNECTING,
                                    statusDetail = if (expired) {
                                        buildAuthExpiredDetail(refresh.status, refresh.detail)
                                    } else {
                                        "Sessão Muse recusada (HTTP ${refresh.status ?: 401}). Tentando reconectar…"
                                    },
                                )
                            }
                            if (expired) {
                                awaitReconnectOrDelay(LONG_AUTH_BACKOFF_MS)
                            } else {
                                awaitReconnectOrDelay(backoffMs)
                                backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
                            }
                            continue
                        }
                    }
                }

                val apiRoot = MuseServerHosts.resolveApiRoot(activePairing.apiUrlV2)
                var vmResult = cloudApi.fetchVms(activePairing.accessToken, apiRoot)
                if (vmResult.status == 401 || vmResult.status == 403) {
                    when (val forced = refreshNow(activePairing, id, force = true)) {
                        is RefreshOutcome.Refreshed -> {
                            consecutiveAuthFailures = 0
                            forceRefreshNext = false
                            vmResult = cloudApi.fetchVms(forced.data.accessToken, apiRoot)
                        }
                        is RefreshOutcome.TransientFailure -> {
                            _state.update {
                                it.copy(
                                    connectionStatus = MuseConnectionStatus.RECONNECTING,
                                    statusDetail = "Aguardando renovação do token Muse…",
                                )
                            }
                            awaitReconnectOrDelay(backoffMs)
                            backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
                            continue
                        }
                        is RefreshOutcome.AuthRejected -> {
                            consecutiveAuthFailures += 1
                            forceRefreshNext = true
                            val expired = consecutiveAuthFailures >= 3
                            _state.update {
                                it.copy(
                                    connectionStatus = if (expired) MuseConnectionStatus.ERROR else MuseConnectionStatus.RECONNECTING,
                                    statusDetail = if (expired) {
                                        buildAuthExpiredDetail(forced.status, forced.detail)
                                    } else {
                                        "Sessão Muse recusada (HTTP ${forced.status ?: 401}). Tentando reconectar…"
                                    },
                                )
                            }
                            if (expired) {
                                awaitReconnectOrDelay(LONG_AUTH_BACKOFF_MS)
                            } else {
                                awaitReconnectOrDelay(backoffMs)
                                backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
                            }
                            continue
                        }
                    }
                    if (vmResult.status == 401 || vmResult.status == 403) {
                        consecutiveAuthFailures += 1
                        forceRefreshNext = true
                        val expired = consecutiveAuthFailures >= 3
                        _state.update {
                            it.copy(
                                connectionStatus = if (expired) MuseConnectionStatus.ERROR else MuseConnectionStatus.RECONNECTING,
                                statusDetail = if (expired) {
                                    buildAuthExpiredDetail(vmResult.status, vmResult.errorDetail)
                                } else {
                                    "Sessão Muse recusada (HTTP ${vmResult.status}). Tentando reconectar…"
                                },
                            )
                        }
                        if (expired) {
                            awaitReconnectOrDelay(LONG_AUTH_BACKOFF_MS)
                        } else {
                            awaitReconnectOrDelay(backoffMs)
                            backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
                        }
                        continue
                    }
                }
                val vm = pickVm(vmResult.vms, activePairing.preferredVmId)
                if (vm == null) {
                    _state.update {
                        it.copy(
                            connectionStatus = MuseConnectionStatus.RECONNECTING,
                            statusDetail = "Nenhuma VM disponível (HTTP ${vmResult.status ?: 0})",
                        )
                    }
                    awaitReconnectOrDelay(backoffMs)
                    backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
                    continue
                }

                val vmSessionId = vm.sessionId()
                if (vmSessionId.isEmpty()) {
                    awaitReconnectOrDelay(backoffMs)
                    backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
                    continue
                }

                val noiseHost = MuseServerHosts.resolveNoiseHost(activePairing.noiseHost)
                val deviceDesc = MuseDeviceDescription(
                    nodeId = id.nodeId,
                    displayName = "Lumi Home Panel",
                    version = BuildConfig.VERSION_NAME,
                    commands = commandHandler.commandsV2(),
                )
                val session = MuseLinkSession(
                    noiseHost = noiseHost,
                    vmId = vmSessionId,
                    vmAuthToken = vm.vmAuthToken,
                    device = deviceDesc,
                    onInvoke = commandHandler::execute,
                    isOwned = { runGen == pairingGeneration && pairingData != null },
                    onRegistered = { museName ->
                        backoffMs = 2_000L
                        consecutiveAuthFailures = 0
                        _state.update {
                            it.copy(
                                connectionStatus = MuseConnectionStatus.CONNECTED,
                                museName = museName ?: it.museName,
                                statusDetail = museName?.let { n -> "Conectado à $n" } ?: "Conectado à Muse",
                            )
                        }
                        startChatSubscription(runGen)
                        scope.launch { refreshHistory() }
                    },
                    onUnpaired = { unpair("A Muse removeu este dispositivo.") },
                )
                activeSession = session
                val outcome = session.run()
                if (activeSession === session) activeSession = null
                subscribeJob?.cancel()
                subscribeJob = null

                when (outcome) {
                    MuseSessionOutcome.UNPAIRED -> break
                    MuseSessionOutcome.STOPPED -> break
                    MuseSessionOutcome.UNREACHABLE -> {
                        _state.update {
                            it.copy(
                                connectionStatus = MuseConnectionStatus.RECONNECTING,
                                statusDetail = "Acordando VM da Muse…",
                            )
                        }
                        cloudApi.wakeVm(activePairing.accessToken, vmSessionId, apiRoot)
                        awaitReconnectOrDelay(5_000L)
                    }
                    MuseSessionOutcome.AUTH_REJECTED, MuseSessionOutcome.FORBIDDEN -> {
                        forceRefreshNext = true
                        _state.update {
                            it.copy(
                                connectionStatus = MuseConnectionStatus.RECONNECTING,
                                statusDetail = "Renovando sessão Muse…",
                            )
                        }
                        awaitReconnectOrDelay(3_000L)
                    }
                    MuseSessionOutcome.CLOSED -> {
                        _state.update {
                            it.copy(
                                connectionStatus = MuseConnectionStatus.RECONNECTING,
                                statusDetail = "Reconectando em ${backoffMs / 1000}s…",
                            )
                        }
                        awaitReconnectOrDelay(backoffMs)
                        backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
                    }
                }
            }
        }
    }

    private suspend fun awaitReconnectOrDelay(delayMs: Long) {
        withTimeoutOrNull(delayMs) {
            reconnectSignal.receive()
        }
    }

    private fun buildAuthExpiredDetail(status: Int?, detail: String?): String {
        val code = status ?: 401
        val clean = detail?.trim()?.takeIf { it.isNotEmpty() && it.length <= 80 }
        return if (clean != null) {
            "Sessão Muse expirada (HTTP $code: $clean). Toque em Revalidar para parear novamente via Bluetooth."
        } else {
            "Sessão Muse expirada (HTTP $code). Toque em Revalidar para parear novamente via Bluetooth."
        }
    }

    private fun startProactiveTokenRefreshLoop(runGen: Long) {
        tokenRefreshJob?.cancel()
        tokenRefreshJob = scope.launch {
            while (runGen == pairingGeneration) {
                delay(TOKEN_CHECK_INTERVAL_MS)
                val current = pairingData ?: break
                val id = identity ?: break
                if (activeSession?.isRegistered != true) continue
                if (!isOnline()) continue
                val ageMs = System.currentTimeMillis() - current.refreshedAtMs
                if (current.refreshedAtMs <= 0L || ageMs >= TOKEN_REFRESH_AGE_MS) {
                    runCatching { refreshNow(current, id, force = false) }
                        .onFailure { err -> Log.w(TAG, "Proactive token refresh failed: ${err.message}") }
                }
            }
        }
    }

    private suspend fun maybeRefreshToken(
        current: MusePairingData,
        id: MuseIdentity,
        force: Boolean = false,
    ): RefreshOutcome {
        if (!force) {
            val ageMs = System.currentTimeMillis() - current.refreshedAtMs
            if (current.refreshedAtMs > 0L && ageMs < TOKEN_REFRESH_AGE_MS) {
                return RefreshOutcome.Refreshed(current)
            }
        }
        return refreshNow(current, id, force = force)
    }

    private suspend fun refreshNow(
        current: MusePairingData,
        id: MuseIdentity,
        force: Boolean = false,
    ): RefreshOutcome = refreshMutex.withLock {
        val latest = pairingData ?: current
        if (!force) {
            val ageMs = System.currentTimeMillis() - latest.refreshedAtMs
            if (latest.refreshedAtMs > 0L && ageMs < MIN_REFRESH_INTERVAL_MS) {
                return@withLock RefreshOutcome.Refreshed(latest)
            }
        }
        val apiRoot = MuseServerHosts.resolveApiRoot(latest.apiUrlV2)
        val result = cloudApi.refreshDeviceToken(
            refreshToken = latest.refreshToken,
            deviceId = id.deviceId,
            apiRoot = apiRoot,
            sdkToken = sdkToken,
        )
        val tokens = result.tokens
        if (tokens != null) {
            val updated = latest.copy(
                accessToken = tokens.accessToken,
                refreshToken = tokens.refreshToken,
                refreshedAtMs = System.currentTimeMillis(),
            )
            savePairing(updated)
            return@withLock RefreshOutcome.Refreshed(updated)
        }
        if (result.status == 401 || result.status == 403) {
            val detailSuffix = result.errorDetail?.let { " ($it)" }.orEmpty()
            Log.w(TAG, "Token refresh rejected (HTTP ${result.status})$detailSuffix; keeping pairing for retry")
            return@withLock RefreshOutcome.AuthRejected(result.status, result.errorDetail)
        }
        Log.w(TAG, "Token refresh deferred (HTTP ${result.status ?: -1})")
        return@withLock RefreshOutcome.TransientFailure(result.status)
    }

    private fun pickVm(vms: List<MuseVm>, preferredId: String): MuseVm? {
        if (vms.isEmpty()) return null
        if (preferredId.isNotEmpty()) {
            vms.firstOrNull { it.vmId == preferredId || it.sessionId() == preferredId }?.let { return it }
        }
        return vms.firstOrNull { it.isDefault } ?: vms.first()
    }

    private fun startChatSubscription(runGen: Long) {
        subscribeJob?.cancel()
        subscribeJob = scope.launch {
            while (runGen == pairingGeneration) {
                val session = activeSession ?: break
                try {
                    session.subscribeChat { event -> handleChatEvent(event) }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Log.d(TAG, "chat subscribe ended: ${e.message}")
                    delay(2_000L)
                }
            }
        }
    }

    private suspend fun handleChatEvent(event: JsonObject) {
        val name = event.stringOrNull("event") ?: return
        val payload = event["payload"] as? JsonObject ?: return

        when (name) {
            "agent.status" -> {
                val text = payload.stringOrNull("activity_text")
                val code = payload.stringOrNull("activity_code")
                val active = code !in setOf("", "idle", "online", null)
                _state.update { it.copy(agentActivity = if (active) (text ?: code) else null) }
            }
            "task.status" -> {
                val status = payload.stringOrNull("status")
                if (status in setOf("completed", "failed", "errored", "cancelled", "canceled")) {
                    _state.update { it.copy(agentActivity = null, isSending = false) }
                }
            }
            "delta.text_append" -> {
                val id = payload.stringOrNull("message_id") ?: event.stringOrNull("message_id") ?: "live"
                val delta = payload.stringOrNull("text").orEmpty()
                if (delta.isNotEmpty()) {
                    val buf = synchronized(streamingBuffers) {
                        streamingBuffers.getOrPut(id) { StringBuilder() }.also { it.append(delta) }.toString()
                    }
                    _state.update { it.copy(streamingReply = buf) }
                }
            }
            "delta.message_done", "message.assistant" -> {
                val role = payload.stringOrNull("role")
                if (role == "user") return
                val id = payload.stringOrNull("message_id") ?: event.stringOrNull("message_id") ?: payload.stringOrNull("id")
                    ?: "muse_${System.currentTimeMillis()}"
                val text = payload.stringOrNull("display_text")
                    ?: payload.stringOrNull("content")
                    ?: synchronized(streamingBuffers) { streamingBuffers.remove(id)?.toString() }
                    ?: return
                if (text.isBlank()) return
                synchronized(streamingBuffers) { streamingBuffers.remove(id) }
                val msg = MuseChatMessage(id = id, role = "assistant", text = text.trim())
                upsertMessage(msg)
                showReplyCard(msg.id, msg.text)
                persistChatToDao(msg)
            }
        }
    }

    suspend fun sendChat(rawText: String): Result<Unit> = runCatching {
        val text = rawText.trim()
        require(text.isNotEmpty()) { "Digite uma mensagem para a Muse" }
        dismissReplyCard()

        val session = activeSession?.takeIf { it.isRegistered }
        if (session != null) {
            val localId = "local_u_${UUID.randomUUID()}"
            val userMsg = MuseChatMessage(id = localId, role = "user", text = text)
            upsertMessage(userMsg)
            persistChatToDao(userMsg)
            _state.update { it.copy(isSending = true, streamingReply = null) }

            val resp = session.sendChat(text)
            if (!resp.ok) {
                _state.update { it.copy(isSending = false) }
                error("Falha ao enviar para Muse (HTTP ${resp.status})")
            }
            return@runCatching
        }

        if (credentials.hasSecret(CredentialKeys.MUSE_META_API_KEY)) {
            val history = _state.value.chatMessages
                .takeLast(8)
                .map { msg -> msg.role to msg.text }
            val localId = "muse_u_${System.currentTimeMillis()}"
            upsertMessage(MuseChatMessage(id = localId, role = "user", text = text))
            _state.update { it.copy(isSending = true, streamingReply = null) }

            val reply = museWebhookClient.sendChatMessage(text, history).getOrThrow()
            upsertMessage(
                MuseChatMessage(
                    id = reply.id,
                    role = "assistant",
                    text = reply.fullDescription,
                    timestampMs = reply.createdAt,
                ),
            )
            _state.update { it.copy(metaApiConfigured = true) }
            showReplyCard(reply.id, reply.fullDescription)
            return@runCatching
        }

        val hint = if (_state.value.sdkTokenSet) {
            "O token SDK (mgst_...) precisa do pareamento inicial via Bluetooth no app Muse. Para conversar sem Bluetooth, salve sua Meta API Key (LLM_...) em Configurações → Muse."
        } else {
            "Conecte a Muse em Configurações → Muse (pareamento Bluetooth ou Meta API Key LLM_...)."
        }
        error(hint)
    }.onFailure {
        _state.update { it.copy(isSending = false) }
    }

    suspend fun sendVoiceNote(wavBytes: ByteArray, durationMs: Long): Result<Unit> = runCatching {
        require(wavBytes.size > WavAudioEncoder.WAV_HEADER_BYTES) { "Áudio muito curto ou vazio." }
        dismissReplyCard()
        val session = activeSession?.takeIf { it.isRegistered }
            ?: error("O envio de áudio gravado requer o Muse Gadget conectado. No modo Meta API, use o microfone do chat.")
        val localId = "local_u_${UUID.randomUUID()}"
        val label = "🎤 Áudio (${WavAudioEncoder.formatDuration(durationMs)})"
        val userMsg = MuseChatMessage(id = localId, role = "user", text = label)
        upsertMessage(userMsg)
        persistChatToDao(userMsg)
        _state.update { it.copy(isSending = true, streamingReply = null) }

        val resp = session.sendVoiceNote(wavBytes)
        if (!resp.ok) {
            _state.update { it.copy(isSending = false) }
            error("Falha ao enviar áudio para Muse (HTTP ${resp.status})")
        }
    }.onFailure {
        _state.update { it.copy(isSending = false) }
    }

    private fun showReplyCard(id: String, rawText: String) {
        replyCardExpiryJob?.cancel()
        replyCardExpiryJob = null
        val cleanText = rawText.trim()
        if (cleanText.isEmpty()) {
            _state.update { it.copy(replyCard = null, streamingReply = null, agentActivity = null, isSending = false) }
            return
        }
        val seconds = MuseReadingTime.readingSecondsFor(cleanText)
        val now = System.currentTimeMillis()
        val card = MuseReplyCard(
            id = id,
            text = cleanText,
            createdAtMs = now,
            expiresAtMs = now + seconds * 1_000L,
        )
        _state.update {
            it.copy(
                replyCard = card,
                streamingReply = null,
                agentActivity = null,
                isSending = false,
            )
        }
        replyCardExpiryJob = scope.launch {
            delay(seconds * 1_000L)
            _state.update { if (it.replyCard?.id == card.id) it.copy(replyCard = null) else it }
        }
    }

    fun dismissReplyCard() {
        replyCardExpiryJob?.cancel()
        replyCardExpiryJob = null
        _state.update { if (it.replyCard != null) it.copy(replyCard = null) else it }
    }

    suspend fun refreshHistory() {
        val session = activeSession?.takeIf { it.isRegistered } ?: return
        runCatching {
            val history = session.fetchHistory(25)
            if (history.isNotEmpty()) {
                _state.update { it.copy(chatMessages = history) }
            }
        }
    }

    fun pressCardButton(buttonId: String, label: String) {
        dismissCard()
        scope.launch {
            sendChat("Botão pressionado no painel: $label ($buttonId)")
        }
    }

    fun showCard(card: MuseScreenCard) {
        cardExpiryJob?.cancel()
        _state.update { it.copy(activeCard = card) }
        val expiresAt = card.expiresAtMs
        if (expiresAt == null) {
            scope.launch { saveStandbyCard(card) }
            return
        }
        scope.launch { clearStandbyCardFile() }
        val delayMs = (expiresAt - System.currentTimeMillis()).coerceAtLeast(1_000L)
        cardExpiryJob = scope.launch {
            delay(delayMs)
            _state.update { if (it.activeCard?.id == card.id) it.copy(activeCard = null) else it }
        }
    }

    fun dismissCard() {
        cardExpiryJob?.cancel()
        cardExpiryJob = null
        _state.update { it.copy(activeCard = null) }
        scope.launch { clearStandbyCardFile() }
    }

    fun pressSpaceButton(buttonId: String, label: String) {
        scope.launch {
            sendChat("Botão pressionado no Espaço do Muse: $label ($buttonId)")
        }
    }

    fun showSpaceCard(card: MuseScreenCard) {
        spaceCardExpiryJob?.cancel()
        _state.update { it.copy(spaceCard = card) }
        val expiresAt = card.expiresAtMs
        if (expiresAt == null) {
            scope.launch { saveSpaceCard(card) }
            return
        }
        scope.launch { clearSpaceCardFile() }
        val delayMs = (expiresAt - System.currentTimeMillis()).coerceAtLeast(1_000L)
        spaceCardExpiryJob = scope.launch {
            delay(delayMs)
            _state.update { if (it.spaceCard?.id == card.id) it.copy(spaceCard = null) else it }
        }
    }

    fun dismissSpaceCard() {
        spaceCardExpiryJob?.cancel()
        spaceCardExpiryJob = null
        _state.update { it.copy(spaceCard = null) }
        scope.launch { clearSpaceCardFile() }
    }

    private fun spaceCardFile(): File = File(context.filesDir, "muse_space_card.json")

    private fun loadSpaceCard(): MuseScreenCard? = runCatching {
        val file = spaceCardFile()
        if (!file.exists()) return null
        val card = json.decodeFromString<MuseScreenCard>(file.readText())
        val expires = card.expiresAtMs
        if (expires != null && expires <= System.currentTimeMillis()) {
            file.delete()
            null
        } else card
    }.getOrNull()

    private fun saveSpaceCard(card: MuseScreenCard) {
        runCatching { spaceCardFile().writeText(json.encodeToString(card)) }
    }

    private fun clearSpaceCardFile() {
        runCatching { spaceCardFile().delete() }
    }

    private fun standbyCardFile(): File = File(context.filesDir, "muse_standby_card.json")

    private fun loadStandbyCard(): MuseScreenCard? = runCatching {
        val file = standbyCardFile()
        if (!file.exists()) return null
        val card = json.decodeFromString<MuseScreenCard>(file.readText())
        val expires = card.expiresAtMs
        if (expires != null && expires <= System.currentTimeMillis()) {
            file.delete()
            null
        } else card
    }.getOrNull()

    private fun saveStandbyCard(card: MuseScreenCard) {
        runCatching { standbyCardFile().writeText(json.encodeToString(card)) }
    }

    private fun clearStandbyCardFile() {
        runCatching { standbyCardFile().delete() }
    }

    private fun upsertMessage(msg: MuseChatMessage) {
        _state.update { current ->
            val list = current.chatMessages.toMutableList()
            val idx = list.indexOfFirst { it.id == msg.id }
            if (idx >= 0) list[idx] = msg else list.add(msg)
            current.copy(chatMessages = list.takeLast(100))
        }
    }

    private suspend fun persistChatToDao(msg: MuseChatMessage) {
        runCatching {
            val now = msg.timestampMs
            val isUser = msg.role == "user"
            val prefix = if (isUser) "muse_u_" else "muse_a_"
            val id = if (msg.id.startsWith("muse_")) msg.id else "$prefix${msg.id}"
            museDao.upsertAlerts(
                listOf(
                    MuseAlertEntity(
                        id = id,
                        title = msg.text.take(64),
                        preview = msg.text.take(140),
                        fullDescription = msg.text,
                        category = if (isUser) "CHAT" else "MUSE GADGET",
                        source = if (isUser) "Você" else (_state.value.museName ?: "Muse"),
                        sourceUrl = null,
                        metadataJson = null,
                        createdAt = now,
                        isRead = isUser,
                        updatedAt = now,
                    ),
                ),
            )
        }
    }

    private fun disconnectSession() {
        connectionJob?.cancel()
        connectionJob = null
        tokenRefreshJob?.cancel()
        tokenRefreshJob = null
        subscribeJob?.cancel()
        subscribeJob = null
        replyCardExpiryJob?.cancel()
        replyCardExpiryJob = null
        val session = activeSession
        activeSession = null
        if (session != null) {
            scope.launch { session.close() }
        }
    }

    private fun isOnline(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun JsonObject.stringOrNull(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

    companion object {
        private const val TAG = "MuseGadgetManager"
        private const val TOKEN_REFRESH_AGE_MS = 2L * 60L * 60L * 1000L
        private const val TOKEN_CHECK_INTERVAL_MS = 15L * 60L * 1000L
        private const val MIN_REFRESH_INTERVAL_MS = 60_000L
        private const val MAX_BACKOFF_MS = 30_000L
        private const val LONG_AUTH_BACKOFF_MS = 15L * 60L * 1000L
    }
}
