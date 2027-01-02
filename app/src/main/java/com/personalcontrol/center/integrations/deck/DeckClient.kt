package com.personalcontrol.center.integrations.deck

import android.os.Build
import com.personalcontrol.center.core.security.CredentialKeys
import com.personalcontrol.center.core.security.SecureCredentialStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.EOFException
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

enum class DeckStatus { LOADING, UNPAIRED, CONNECTING, CONNECTED, OFFLINE, REJECTED }

data class DeckConnection(
    val status: DeckStatus,
    val macName: String? = null,
    val mac: DeckMacState = DeckMacState(),
)

@Serializable
private data class DeckPairing(
    val device: String,
    val macId: String,
    val macName: String,
    val host: String,
    val port: Int,
    val key: String,
)

/**
 * Mantém a conexão com o Mac enquanto alguém observa [connection] (a tela do Stream Deck) e por mais
 * alguns segundos depois. Reconecta sozinho e reencontra o Mac se o endereço dele mudar.
 */
@Singleton
class DeckClient @Inject constructor(
    private val credentials: SecureCredentialStore,
    private val discovery: DeckDiscovery,
) {
    private class Session(val link: DeckLink) {
        val pending = ConcurrentHashMap<Int, CompletableDeferred<JsonObject>>()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val pairing = MutableStateFlow<DeckPairing?>(null)
    private val retry = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val ids = AtomicInteger()
    @Volatile private var session: Session? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    val connection: StateFlow<DeckConnection> = flow {
        pairing.value = load()
        emitAll(pairing.distinctUntilChangedBy { it?.macId to it?.key }.flatMapLatest { saved ->
            if (saved == null) flowOf(DeckConnection(DeckStatus.UNPAIRED)) else keepConnected(saved)
        })
    }.stateIn(
        scope,
        SharingStarted.WhileSubscribed(stopTimeoutMillis = 20_000, replayExpirationMillis = 0),
        DeckConnection(DeckStatus.LOADING),
    )

    fun macsNearby(): Flow<List<DeckEndpoint>> = discovery.macs()

    fun retryNow() { retry.tryEmit(Unit) }

    /** Devolve null em caso de sucesso ou a mensagem de erro. */
    suspend fun pair(host: String, port: Int, code: String): String? = withContext(Dispatchers.IO) {
        try {
            val device = pairing.value?.device ?: load()?.device ?: UUID.randomUUID().toString()
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT)
                socket.soTimeout = 10_000
                val link = DeckLink.open(socket.getInputStream(), socket.getOutputStream(), "pair", device) {
                    DeckProtocol.pairingSecret(code, it)
                }
                link.send(buildJsonObject {
                    put("t", "pair")
                    put("name", "${Build.MANUFACTURER} ${Build.MODEL}")
                })
                val reply = link.receive()
                val key = reply.string("key")
                if (reply.string("t") != "paired" || key == null || Base64.getDecoder().decode(key).size != 32) {
                    return@withContext reply.string("error") ?: "O Mac não concluiu o pareamento."
                }
                save(DeckPairing(device, link.macId, link.macName, host, port, key))
            }
            null
        } catch (error: DeckRefusedException) {
            "Abra o Lumi Deck no Mac e toque em Parear tablet."
        } catch (_: EOFException) {
            // O Mac encerra sem resposta quando o código não confere.
            "Código incorreto ou vencido."
        } catch (_: DeckAuthException) {
            "Código incorreto ou vencido."
        } catch (_: IOException) {
            "Não foi possível falar com o Mac em $host."
        } catch (_: IllegalArgumentException) {
            "Endereço inválido."
        }
    }

    suspend fun unpair() {
        credentials.putSecret(CredentialKeys.DECK_PAIRING, null)
        pairing.value = null
    }

    /** Devolve null em caso de sucesso ou a mensagem de erro. */
    suspend fun perform(action: DeckActionType, value: String?): String? {
        val reply = request("cmd") {
            put("action", DeckJson.encodeToJsonElement(DeckActionType.serializer(), action))
            value?.let { put("value", it) }
        } ?: return if (session == null) "O Mac está desconectado." else "O Mac não respondeu."
        return if (reply["ok"]?.jsonPrimitive?.booleanOrNull == true) null
            else reply.string("error") ?: "O Mac não executou a ação."
    }

    /** "apps" ou "shortcuts". Null quando o Mac não respondeu. */
    suspend fun list(what: String): List<DeckListItem>? = request("list") { put("what", what) }?.get("items")?.let {
        runCatching { DeckJson.decodeFromJsonElement(ListSerializer(DeckListItem.serializer()), it) }.getOrNull()
    }

    private suspend fun request(type: String, fields: JsonObjectBuilder.() -> Unit): JsonObject? {
        val current = session ?: return null
        val id = ids.incrementAndGet()
        val reply = CompletableDeferred<JsonObject>()
        current.pending[id] = reply
        return try {
            withContext(Dispatchers.IO) {
                current.link.send(buildJsonObject { put("t", type); put("id", id); fields() })
            }
            withTimeoutOrNull(12_000) { reply.await() }
        } catch (_: IOException) {
            null
        } finally {
            current.pending.remove(id)
        }
    }

    private fun keepConnected(saved: DeckPairing): Flow<DeckConnection> = channelFlow {
        var target = saved
        var failures = 0
        while (true) {
            if (failures == 0) send(DeckConnection(DeckStatus.CONNECTING, target.macName))
            var status = DeckStatus.OFFLINE
            try {
                runSession(target) { failures = 0 }
            } catch (error: CancellationException) {
                throw error
            } catch (error: DeckRefusedException) {
                status = DeckStatus.REJECTED
            } catch (error: DeckAuthException) {
                status = DeckStatus.REJECTED
            } catch (_: Exception) {
                // Queda de rede, Mac dormindo ou mensagem inválida: tenta de novo.
            }
            send(DeckConnection(status, target.macName))
            failures++
            if (status == DeckStatus.OFFLINE && failures % 2 == 0) {
                val moved = find(target.macId)
                if (moved != null && (moved.host != target.host || moved.port != target.port)) {
                    target = target.copy(host = moved.host, port = moved.port)
                    save(target)
                    continue
                }
            }
            withTimeoutOrNull(retryDelayMs(failures)) { retry.first() }
        }
    }

    private suspend fun find(macId: String): DeckEndpoint? = withTimeoutOrNull(5_000) {
        runCatching { discovery.macs().first { macs -> macs.any { it.macId == macId } } }
            .getOrNull()?.firstOrNull { it.macId == macId }
    }

    private suspend fun ProducerScope<DeckConnection>.runSession(target: DeckPairing, onConnected: () -> Unit) =
        coroutineScope {
            val socket = Socket()
            // Fechar o socket é o que destrava a leitura bloqueante quando a tela sai.
            val closer = launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                try { awaitCancellation() } finally { runCatching { socket.close() } }
            }
            var opened: Session? = null
            try {
                withContext(Dispatchers.IO) {
                    socket.tcpNoDelay = true
                    socket.connect(InetSocketAddress(target.host, target.port), CONNECT_TIMEOUT)
                    socket.soTimeout = READ_TIMEOUT
                    val key = Base64.getDecoder().decode(target.key)
                    val link = DeckLink.open(
                        socket.getInputStream(), socket.getOutputStream(), "session", target.device, target.macId,
                    ) { key }
                    link.send(buildJsonObject { put("t", "hello") })
                    val current = Session(link)
                    opened = current
                    val pinger = launch {
                        while (true) {
                            delay(PING_INTERVAL)
                            link.send(buildJsonObject { put("t", "ping") })
                        }
                    }
                    try {
                        while (true) {
                            val message = link.receive()
                            when (message.string("t")) {
                                "state" -> message["state"]?.let {
                                    // O primeiro estado prova que o Mac conhece a chave.
                                    session = current
                                    onConnected()
                                    send(DeckConnection(DeckStatus.CONNECTED, link.macName.ifBlank { target.macName },
                                        DeckJson.decodeFromJsonElement(DeckMacState.serializer(), it)))
                                }
                                "result", "list" -> message["id"]?.jsonPrimitive?.intOrNull
                                    ?.let { current.pending[it]?.complete(message) }
                            }
                        }
                    } finally {
                        pinger.cancel()
                    }
                }
            } finally {
                if (session === opened) session = null
                opened?.pending?.values?.forEach { it.complete(JsonObject(emptyMap())) }
                closer.cancel()
            }
        }

    private suspend fun load(): DeckPairing? = credentials.getSecret(CredentialKeys.DECK_PAIRING)?.let {
        runCatching { DeckJson.decodeFromString(DeckPairing.serializer(), it) }.getOrNull()
    }

    private suspend fun save(value: DeckPairing) {
        credentials.putSecret(CredentialKeys.DECK_PAIRING, DeckJson.encodeToString(DeckPairing.serializer(), value))
        pairing.value = value
    }

    internal companion object {
        const val CONNECT_TIMEOUT = 3_000
        const val PING_INTERVAL = 15_000L
        /** Dois sinais perdidos e a conexão é dada como morta. */
        const val READ_TIMEOUT = 35_000

        fun retryDelayMs(failures: Int): Long = (1_000L shl (failures - 1).coerceIn(0, 4)).coerceAtMost(15_000L)
    }
}
