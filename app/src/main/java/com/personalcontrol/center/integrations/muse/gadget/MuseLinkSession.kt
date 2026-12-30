package com.personalcontrol.center.integrations.muse.gadget

import android.util.Log
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.websocket.DefaultWebSocketSession
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class MuseSessionOutcome {
    CLOSED,
    AUTH_REJECTED,
    FORBIDDEN,
    UNREACHABLE,
    UNPAIRED,
    STOPPED,
}

data class MuseChatMessage(
    val id: String,
    val role: String,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class MuseDeviceDescription(
    val nodeId: String,
    val displayName: String,
    val version: String,
    val commands: JsonObject,
    val modelId: String = "lumi-home-panel",
    val modelName: String = "Lumi Home Panel",
) {
    fun registerMessage(requestId: String): JsonObject = buildJsonObject {
        put("type", "req")
        put("id", requestId)
        put("method", "link.register")
        put("params", buildJsonObject {
            put("node_id", nodeId)
            put("display_name", displayName)
            put("platform", "linux")
            put("version", version)
            put("device_family", "gadget")
            put("model_id", modelId)
            put("metadata", buildJsonObject {
                put("model_name", modelName)
            })
            put("is_wakeup_supported", false)
            put("commands_v2", commands)
        })
    }
}

/**
 * Pure Kotlin port of meta/muse-gadget-sdk `link_client.py`.
 * Opens a Noise XX WebSocket session to a Muse VM, maintains `/api/gadget/control`,
 * executes `link.invoke` commands, and supports chat send/subscribe/history streams.
 */
class MuseLinkSession(
    private val noiseHost: String,
    private val vmId: String,
    private val vmAuthToken: String,
    private val device: MuseDeviceDescription,
    private val onInvoke: suspend (command: String, params: JsonObject, timeoutMs: Int?) -> JsonObject,
    private val isOwned: () -> Boolean,
    private val onRegistered: (museName: String?) -> Unit,
    private val onUnpaired: () -> Unit,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; explicitNulls = false }
    private val sendMutex = Mutex()
    private val invokeSemaphore = Semaphore(MAX_CONCURRENT_INVOKES)
    private val pendingRequests = ConcurrentHashMap<Long, PendingBufferedRequest>()
    private val activeStreams = ConcurrentHashMap<Long, PendingByteStream>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var wsSession: DefaultWebSocketSession? = null
    @Volatile private var transport: NoiseTransport? = null
    @Volatile private var controlStreamId: Long = 0L
    @Volatile private var registerId: String = ""
    @Volatile private var closed: Boolean = false
    @Volatile var isRegistered: Boolean = false
        private set
    @Volatile var museName: String? = null
        private set

    private val registeredDeferred = CompletableDeferred<Unit>()

    private fun buildNoiseUrl(): String {
        val encodedVmId = URLEncoder.encode(vmId, "UTF-8")
            .replace("+", "%20")
            .replace("%7E", "~")
        return "wss://$noiseHost$NOISE_PATH?vm_id=$encodedVmId"
    }

    suspend fun run(): MuseSessionOutcome {
        if (!isOwned()) return MuseSessionOutcome.STOPPED
        val wsClient = createWsClient()
        var outcome = MuseSessionOutcome.CLOSED
        try {
            wsClient.webSocket(
                urlString = buildNoiseUrl(),
                request = {
                    header(HttpHeaders.Authorization, "Bearer $vmAuthToken")
                    header(HttpHeaders.UserAgent, "musegadget/1.0.0 (Android) LumiHomePanel")
                },
            ) {
                val ws = this
                wsSession = ws
                val established = withTimeout(HANDSHAKE_TIMEOUT_MS) { performHandshake(ws) }
                transport = established
                openControlStream()
                outcome = readLoop(ws, established)
            }
        } catch (ce: CancellationException) {
            outcome = MuseSessionOutcome.STOPPED
            throw ce
        } catch (e: Exception) {
            outcome = classifyOpenFailure(e)
            Log.w(TAG, "Muse Noise session error (${outcome.name}): ${e.javaClass.simpleName}: ${e.message}")
        } finally {
            closed = true
            isRegistered = false
            registeredDeferred.cancel()
            pendingRequests.values.forEach { it.fail(IllegalStateException("Sessão Muse encerrada")) }
            pendingRequests.clear()
            activeStreams.values.forEach { it.close() }
            activeStreams.clear()
            runCatching { wsSession?.close() }
            wsSession = null
            transport = null
            scope.cancel()
            wsClient.close()
        }
        return outcome
    }

    suspend fun close() {
        closed = true
        runCatching { wsSession?.close() }
    }

    suspend fun awaitRegistered(timeoutMs: Long = HANDSHAKE_TIMEOUT_MS) {
        withTimeout(timeoutMs) { registeredDeferred.await() }
    }

    private suspend fun performHandshake(ws: DefaultWebSocketSession): NoiseTransport {
        if (!isOwned()) throw IllegalStateException("Pareamento removido")
        val initiator = NoiseXXInitiator()
        initiator.initialize()
        ws.send(Frame.Binary(true, initiator.writeMessage1()))

        val msg2Frame = ws.incoming.receive()
        if (msg2Frame !is Frame.Binary) throw NoiseProtocolError("Noise handshake received non-binary frame")
        initiator.readMessage2(msg2Frame.readBytes())

        if (!isOwned()) throw IllegalStateException("Pareamento removido")
        ws.send(Frame.Binary(true, initiator.writeMessage3()))
        val (sendState, recvState) = initiator.split()
        return NoiseTransport(sendState, recvState)
    }

    private suspend fun openControlStream() {
        val encrypted = sendEncrypted { t ->
            t.startStreamRequest("POST", CONTROL_PATH, service = MuseServiceType.GADGET)
        }
        controlStreamId = encrypted.streamId
        registerId = UUID.randomUUID().toString()
        val message = device.registerMessage(registerId)
        val encoded = encodeLengthPrefixed(message.toString())
        require(encoded.size <= MAX_CONTROL_MESSAGE_BYTES) {
            "link.register excede o limite de 256 KiB"
        }
        sendControlMessage(message)
        Log.i(TAG, "Sent link.register as ${device.nodeId}")
    }

    private suspend fun sendControlMessage(message: JsonObject) {
        val streamId = controlStreamId
        val encoded = encodeLengthPrefixed(message.toString())
        sendEncrypted { t ->
            t.encryptBodyChunk(streamId, encoded, service = MuseServiceType.GADGET, endBody = false)
        }
    }

    private suspend fun readLoop(ws: DefaultWebSocketSession, noise: NoiseTransport): MuseSessionOutcome {
        val controlDecoder = ControlMessageDecoder()
        for (frame in ws.incoming) {
            if (closed || !isOwned()) return MuseSessionOutcome.STOPPED
            if (frame !is Frame.Binary) continue
            val decrypted = noise.decryptFrame(frame.readBytes()) ?: continue

            if (decrypted.streamId != controlStreamId) {
                val stream = activeStreams[decrypted.streamId]
                if (stream != null) {
                    stream.onFrame(decrypted.value)
                } else {
                    pendingRequests[decrypted.streamId]?.onFrame(decrypted.value)
                }
                continue
            }

            when (val value = decrypted.value) {
                is StreamReset -> {
                    Log.w(TAG, "Control stream reset: ${value.reason}")
                    return MuseSessionOutcome.CLOSED
                }
                is ApplicationResponse -> {
                    if (value.status !in 200..299) {
                        Log.w(TAG, "$CONTROL_PATH refused: HTTP ${value.status}")
                        return if (value.status == 403) MuseSessionOutcome.FORBIDDEN else MuseSessionOutcome.CLOSED
                    }
                    val outcome = processControlBytes(controlDecoder, value.body)
                    if (outcome != null) return outcome
                    if (value.endBody) return MuseSessionOutcome.CLOSED
                }
                is BodyChunk -> {
                    val outcome = processControlBytes(controlDecoder, value.data)
                    if (outcome != null) return outcome
                    if (value.endBody) return MuseSessionOutcome.CLOSED
                }
                is ApplicationRequest -> Unit
            }
        }
        return MuseSessionOutcome.CLOSED
    }

    private fun processControlBytes(decoder: ControlMessageDecoder, bytes: ByteArray): MuseSessionOutcome? {
        val messages = decoder.feed(bytes)
        for (msg in messages) {
            val outcome = handleControlMessage(msg)
            if (outcome != null) return outcome
        }
        return null
    }

    private fun handleControlMessage(message: JsonObject): MuseSessionOutcome? {
        val id = message.stringOrNull("id")
        val method = message.stringOrNull("method")
        if (id == registerId && method == null) {
            val isError = message["error"] != null || (message["ok"] as? JsonPrimitive)?.booleanOrNull == false
            if (isError) {
                registeredDeferred.completeExceptionally(IllegalStateException("Registro rejeitado pela Muse"))
                return MuseSessionOutcome.FORBIDDEN
            }
            val first = !isRegistered
            isRegistered = true
            registeredDeferred.complete(Unit)
            if (first) {
                scope.launch {
                    val name = readMuseName()
                    museName = name
                    onRegistered(name)
                }
            }
            return null
        }

        val event = message.stringOrNull("event")
        if (event == "link.unpaired" || event == "node.unpaired") {
            Log.w(TAG, "Muse removed this device")
            runCatching { onUnpaired() }
            return MuseSessionOutcome.UNPAIRED
        }

        if (method == "link.invoke") {
            scope.launch { handleInvoke(message) }
        }
        return null
    }

    private suspend fun handleInvoke(message: JsonObject) {
        val invokeId = message.stringOrNull("id") ?: return
        val command = message.stringOrNull("command") ?: ""
        val params = (message["params"] as? JsonObject) ?: JsonObject(emptyMap())
        val timeoutMs = (message["timeout_ms"] as? JsonPrimitive)?.intOrNull

        if (command.isEmpty()) {
            sendControlMessage(buildJsonObject {
                put("method", "link.result")
                put("id", invokeId)
                put("ok", false)
                put("error", "command must be a non-empty string")
            })
            return
        }

        val result = invokeSemaphore.withPermit {
            if (!isOwned()) return@withPermit null
            try {
                onInvoke(command, params, timeoutMs)
            } catch (e: Exception) {
                Log.w(TAG, "invoke $command failed: ${e.javaClass.simpleName}")
                buildJsonObject {
                    put("ok", false)
                    put("error", "command failed")
                }
            }
        } ?: return

        val reply = buildJsonObject {
            put("method", "link.result")
            put("id", invokeId)
            result.forEach { (k, v) -> put(k, v) }
        }
        runCatching { sendControlMessage(reply) }
    }

    private suspend fun readMuseName(): String? = runCatching {
        val resp = request(
            method = "GET",
            path = GADGET_ME_PATH,
            service = MuseServiceType.GADGET,
            headers = httpHeaders(),
        )
        if (!resp.ok) return@runCatching null
        val obj = resp.json as? JsonObject ?: return@runCatching null
        val result = obj["result"] as? JsonObject ?: return@runCatching null
        result.stringOrNull("muse_name")?.takeIf { it.isNotBlank() }
    }.getOrNull()

    suspend fun sendChat(message: String, outputModality: String = "text"): MuseHttpResponse {
        val body = buildJsonObject {
            put("message", message)
            put("output_modality", outputModality)
            put("device_id", device.nodeId)
        }.toString().encodeToByteArray()

        return request(
            method = "POST",
            path = CHAT_PATH,
            body = body,
            service = MuseServiceType.DAEMON,
            headers = httpHeaders(listOf(NoiseHeader("Content-Type", "application/json"))),
        )
    }

    suspend fun sendVoiceNote(wavBytes: ByteArray, outputModality: String = "text"): MuseHttpResponse {
        val payload = buildVoiceNotePayload(device.nodeId, wavBytes, outputModality)
        val headers = httpHeaders(listOf(NoiseHeader("Content-Type", "application/json")))
        val pending = PendingBufferedRequest()
        var streamId: Long? = null
        try {
            val encrypted = sendEncrypted { t ->
                val enc = t.startStreamRequest("POST", CHAT_PATH, MuseServiceType.DAEMON, headers)
                streamId = enc.streamId
                pendingRequests[enc.streamId] = pending
                enc
            }
            val activeStreamId = encrypted.streamId
            streamId = activeStreamId
            var offset = 0
            while (offset < payload.size) {
                val end = minOf(offset + VOICE_UPLOAD_CHUNK_BYTES, payload.size)
                val chunk = payload.copyOfRange(offset, end)
                val isLast = end >= payload.size
                sendEncrypted { t ->
                    t.encryptBodyChunk(activeStreamId, chunk, MuseServiceType.DAEMON, endBody = isLast)
                }
                offset = end
            }
            val (status, respBytes) = withTimeout(REQUEST_TIMEOUT_MS) { pending.deferred.await() }
            val parsed = if (respBytes.isNotEmpty()) {
                runCatching { json.parseToJsonElement(respBytes.decodeToString()) }.getOrNull()
            } else null
            return MuseHttpResponse(ok = status in 200..299, status = status, json = parsed, rawBytes = respBytes)
        } finally {
            streamId?.let { pendingRequests.remove(it) }
        }
    }

    suspend fun subscribeChat(onEvent: suspend (JsonObject) -> Unit) {
        val body = "{}".encodeToByteArray()
        val headers = httpHeaders(
            listOf(
                NoiseHeader("Content-Type", "application/json"),
                NoiseHeader("Accept", "application/x-ndjson"),
            ),
        )
        val stream = PendingByteStream()
        var streamId: Long? = null
        try {
            val encrypted = sendEncrypted { t ->
                val enc = t.encryptHttpRequest("POST", "/chat/subscribe", body, MuseServiceType.DAEMON, headers)
                streamId = enc.streamId
                activeStreams[enc.streamId] = stream
                enc
            }
            streamId = encrypted.streamId
            val status = withTimeout(REQUEST_TIMEOUT_MS) { stream.statusDeferred.await() }
            if (status !in 200..299) {
                throw IllegalStateException("Muse /chat/subscribe HTTP $status")
            }

            val lineBuffer = ByteArrayOutputStream()
            for (chunk in stream.chunks) {
                for (b in chunk) {
                    if (b == '\n'.code.toByte()) {
                        processNdjsonLine(lineBuffer.toByteArray(), onEvent)
                        lineBuffer.reset()
                    } else if (lineBuffer.size() < MAX_CHAT_EVENT_BYTES) {
                        lineBuffer.write(b.toInt())
                    }
                }
            }
            if (lineBuffer.size() > 0) {
                processNdjsonLine(lineBuffer.toByteArray(), onEvent)
            }
        } finally {
            streamId?.let { id ->
                activeStreams.remove(id)
                if (!closed) {
                    runCatching {
                        sendEncrypted { t -> t.encryptReset(id, MuseServiceType.DAEMON, "consumer closed") }
                    }
                }
            }
            stream.close()
        }
    }

    private suspend fun processNdjsonLine(raw: ByteArray, onEvent: suspend (JsonObject) -> Unit) {
        val text = raw.decodeToString().trim()
        if (text.isEmpty()) return
        val obj = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return
        if (obj.stringOrNull("type") == "event") {
            onEvent(obj)
        }
    }

    suspend fun fetchHistory(limit: Int = 20): List<MuseChatMessage> {
        val clamped = limit.coerceIn(1, 200)
        var resp = request(
            method = "GET",
            path = "/chat/history?limit=$clamped",
            service = MuseServiceType.DAEMON,
            headers = httpHeaders(),
        )
        if (resp.status == 404 || resp.status == 410) {
            val gadgetLimit = minOf(clamped, 50)
            resp = request(
                method = "GET",
                path = "/api/gadget/chat/history?limit=$gadgetLimit",
                service = MuseServiceType.GADGET,
                headers = httpHeaders(),
            )
        }
        if (!resp.ok) return emptyList()
        return parseHistory(resp.json)
    }

    suspend fun request(
        method: String,
        path: String,
        body: ByteArray = ByteArray(0),
        service: MuseServiceType = MuseServiceType.DAEMON,
        headers: List<NoiseHeader> = emptyList(),
        timeoutMs: Long = REQUEST_TIMEOUT_MS,
    ): MuseHttpResponse {
        val pending = PendingBufferedRequest()
        var streamId: Long? = null
        try {
            val encrypted = sendEncrypted { t ->
                val enc = t.encryptHttpRequest(method, path, body, service, headers)
                streamId = enc.streamId
                pendingRequests[enc.streamId] = pending
                enc
            }
            streamId = encrypted.streamId
            val (status, respBytes) = withTimeout(timeoutMs) { pending.deferred.await() }
            val parsed = if (respBytes.isNotEmpty()) {
                runCatching { json.parseToJsonElement(respBytes.decodeToString()) }.getOrNull()
            } else null
            return MuseHttpResponse(ok = status in 200..299, status = status, json = parsed, rawBytes = respBytes)
        } finally {
            streamId?.let { pendingRequests.remove(it) }
        }
    }

    private suspend fun <T> sendEncrypted(block: (NoiseTransport) -> T): T = sendMutex.withLock {
        if (closed) throw IllegalStateException("Sessão Muse encerrada")
        if (!isOwned()) throw IllegalStateException("Pareamento removido")
        val ws = wsSession ?: throw IllegalStateException("WebSocket Muse não conectado")
        val noise = transport ?: throw IllegalStateException("NoiseTransport não inicializado")
        val result = block(noise)
        val frames = when (result) {
            is EncryptedFrames -> result.frames
            is List<*> -> result.filterIsInstance<ByteArray>()
            else -> emptyList()
        }
        for (frame in frames) {
            ws.send(Frame.Binary(true, frame))
        }
        result
    }

    private fun httpHeaders(extra: List<NoiseHeader> = emptyList()): List<NoiseHeader> = extra + listOf(
        NoiseHeader("x-request-id", UUID.randomUUID().toString()),
        NoiseHeader("x-app-id", APP_ID),
    )

    private fun classifyOpenFailure(e: Exception): MuseSessionOutcome {
        val msg = e.message.orEmpty()
        return when {
            msg.contains("401") -> MuseSessionOutcome.AUTH_REJECTED
            msg.contains("403") -> MuseSessionOutcome.FORBIDDEN
            msg.contains("502") || msg.contains("503") || msg.contains("504") -> MuseSessionOutcome.UNREACHABLE
            else -> MuseSessionOutcome.CLOSED
        }
    }

    private fun createWsClient(): HttpClient = HttpClient(OkHttp) {
        install(WebSockets) {
            pingIntervalMillis = PING_INTERVAL_MS
        }
        followRedirects = false
        engine {
            config {
                connectTimeout(HANDSHAKE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                readTimeout(0, TimeUnit.MILLISECONDS)
                pingInterval(PING_INTERVAL_MS, TimeUnit.MILLISECONDS)
                followRedirects(false)
                followSslRedirects(false)
            }
        }
    }

    companion object {
        private const val TAG = "MuseLinkSession"
        const val NOISE_PATH = "/v1/noise"
        const val CONTROL_PATH = "/api/gadget/control"
        const val CHAT_PATH = "/chat/stream"
        const val GADGET_ME_PATH = "/api/gadget/me"
        const val APP_ID = "musegadget"

        private const val HANDSHAKE_TIMEOUT_MS = 20_000L
        private const val PING_INTERVAL_MS = 20_000L
        private const val REQUEST_TIMEOUT_MS = 60_000L
        private const val VOICE_UPLOAD_CHUNK_BYTES = 32 * 1024
        private const val MAX_CONCURRENT_INVOKES = 4
        private const val MAX_CONTROL_MESSAGE_BYTES = 256 * 1024
        private const val MAX_INBOUND_MESSAGE_BYTES = 4 * 1024 * 1024
        private const val MAX_RESPONSE_BYTES = 1024 * 1024
        private const val MAX_CHAT_EVENT_BYTES = 256 * 1024

        fun buildVoiceNotePayload(
            nodeId: String,
            wavBytes: ByteArray,
            outputModality: String = "text",
        ): ByteArray {
            val base64 = Base64.getEncoder().encodeToString(wavBytes)
            val jsonBody = buildJsonObject {
                put("node_id", nodeId)
                put("message", "")
                put("output_modality", outputModality)
                put("items", kotlinx.serialization.json.buildJsonArray {
                    add(buildJsonObject {
                        put("type", "file")
                        put("mime_type", "audio/wav")
                        put("filename", "voice_note.wav")
                        put("data_base64", base64)
                    })
                })
            }
            return jsonBody.toString().encodeToByteArray()
        }

        fun encodeLengthPrefixed(jsonText: String): ByteArray {
            val payload = jsonText.encodeToByteArray()
            val buf = ByteBuffer.allocate(4 + payload.size).order(ByteOrder.LITTLE_ENDIAN)
            buf.putInt(payload.size)
            buf.put(payload)
            return buf.array()
        }

        fun parseHistory(element: kotlinx.serialization.json.JsonElement?): List<MuseChatMessage> {
            val rows = findHistoryRows(element) ?: return emptyList()
            val out = mutableListOf<MuseChatMessage>()
            rows.forEachIndexed { idx, row ->
                val obj = row as? JsonObject ?: return@forEachIndexed
                val payload = (obj["payload"] as? JsonObject) ?: obj
                var role = payload.stringOrNull("role") ?: obj.stringOrNull("role")
                if (role == null) {
                    val eventName = obj.stringOrNull("event_name") ?: obj.stringOrNull("event")
                    role = eventName?.substringAfterLast('.')
                }
                if (role != "user" && role != "assistant") return@forEachIndexed
                val text = listOf("display_text", "content", "text")
                    .firstNotNullOfOrNull { k -> payload.stringOrNull(k)?.takeIf { it.isNotBlank() } }
                    ?: return@forEachIndexed
                val id = payload.stringOrNull("message_id")
                    ?: obj.stringOrNull("message_id")
                    ?: "hist_$idx"
                out += MuseChatMessage(id = id, role = role, text = text)
            }
            return out
        }

        private fun findHistoryRows(el: kotlinx.serialization.json.JsonElement?): JsonArray? = when (el) {
            is JsonArray -> el
            is JsonObject -> {
                val keys = listOf("result", "chat_events", "messages", "items", "history", "events")
                keys.firstNotNullOfOrNull { k -> findHistoryRows(el[k])?.takeIf { it.isNotEmpty() } }
            }
            else -> null
        }

        private fun JsonObject.stringOrNull(key: String): String? =
            (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
    }

    private class PendingBufferedRequest {
        val deferred = CompletableDeferred<Pair<Int, ByteArray>>()
        private var status = 0
        private val body = ByteArrayOutputStream()

        fun fail(error: Throwable) {
            if (!deferred.isCompleted) deferred.completeExceptionally(error)
        }

        fun onFrame(value: ServiceFrameValue) {
            if (deferred.isCompleted) return
            when (value) {
                is StreamReset -> fail(IllegalStateException("stream reset: ${value.reason}"))
                is ApplicationResponse -> {
                    status = value.status
                    if (body.size() + value.body.size > MAX_RESPONSE_BYTES) {
                        fail(IllegalStateException("response too large"))
                        return
                    }
                    body.write(value.body)
                    if (value.endBody) deferred.complete(status to body.toByteArray())
                }
                is BodyChunk -> {
                    if (status == 0) {
                        fail(IllegalStateException("body chunk before response headers"))
                        return
                    }
                    if (body.size() + value.data.size > MAX_RESPONSE_BYTES) {
                        fail(IllegalStateException("response too large"))
                        return
                    }
                    body.write(value.data)
                    if (value.endBody) deferred.complete(status to body.toByteArray())
                }
                is ApplicationRequest -> Unit
            }
        }
    }

    private class PendingByteStream {
        val statusDeferred = CompletableDeferred<Int>()
        val chunks = Channel<ByteArray>(capacity = 64)

        fun onFrame(value: ServiceFrameValue) {
            when (value) {
                is StreamReset -> {
                    if (!statusDeferred.isCompleted) {
                        statusDeferred.completeExceptionally(IllegalStateException("stream reset: ${value.reason}"))
                    }
                    chunks.close()
                }
                is ApplicationResponse -> {
                    if (!statusDeferred.isCompleted) statusDeferred.complete(value.status)
                    if (value.body.isNotEmpty()) chunks.trySend(value.body)
                    if (value.endBody) chunks.close()
                }
                is BodyChunk -> {
                    if (value.data.isNotEmpty()) chunks.trySend(value.data)
                    if (value.endBody) chunks.close()
                }
                is ApplicationRequest -> Unit
            }
        }

        fun close() {
            statusDeferred.cancel()
            chunks.close()
        }
    }

    private class ControlMessageDecoder {
        private val json = Json { ignoreUnknownKeys = true; isLenient = true }
        private var buf = ByteArray(0)

        fun feed(data: ByteArray): List<JsonObject> {
            val combined = ByteArray(buf.size + data.size)
            buf.copyInto(combined, 0)
            data.copyInto(combined, buf.size)
            buf = combined

            val out = mutableListOf<JsonObject>()
            var offset = 0
            while (buf.size - offset >= 4) {
                val length = ByteBuffer.wrap(buf, offset, 4).order(ByteOrder.LITTLE_ENDIAN).int
                if (length < 0 || length > MAX_INBOUND_MESSAGE_BYTES) {
                    buf = ByteArray(0)
                    throw IllegalStateException("inbound control message too large: $length")
                }
                if (buf.size - offset - 4 < length) break
                val raw = buf.copyOfRange(offset + 4, offset + 4 + length)
                offset += 4 + length
                if (raw.isEmpty()) continue
                val parsed = runCatching { json.parseToJsonElement(raw.decodeToString()) as? JsonObject }.getOrNull()
                if (parsed != null) out += parsed
            }
            buf = if (offset == 0) buf else buf.copyOfRange(offset, buf.size)
            return out
        }
    }
}

data class MuseHttpResponse(
    val ok: Boolean,
    val status: Int,
    val json: kotlinx.serialization.json.JsonElement?,
    val rawBytes: ByteArray,
)
