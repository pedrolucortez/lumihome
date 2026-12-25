package com.personalcontrol.center.feature.lumihome

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

internal class HomeAuthException : IllegalStateException("O Home Assistant recusou o token de acesso.")

/** Pedidos e respostas de uma conexão WebSocket já autenticada. */
internal class HomeSocket(private val send: suspend (String) -> Unit) {
    private val ids = AtomicInteger()
    private val pending = ConcurrentHashMap<Int, CompletableDeferred<JsonObject?>>()

    suspend fun post(type: String, fields: JsonObject = JsonObject(emptyMap()), id: Int = ids.incrementAndGet()): Int {
        send(buildJsonObject {
            put("id", id)
            put("type", type)
            fields.forEach { (key, value) -> put(key, value) }
        }.toString())
        return id
    }

    /** Devolve null se a conexão cair ou o prazo acabar. */
    suspend fun request(type: String, fields: JsonObject = JsonObject(emptyMap()), timeoutMs: Long = 20_000): JsonObject? {
        val id = ids.incrementAndGet()
        val reply = CompletableDeferred<JsonObject?>()
        pending[id] = reply
        return try {
            withTimeoutOrNull(timeoutMs) {
                post(type, fields, id)
                reply.await()
            }
        } finally {
            pending.remove(id)
        }
    }

    fun complete(id: Int, message: JsonObject) { pending[id]?.complete(message) }
    fun close() { pending.values.forEach { it.complete(null) } }
}

/**
 * Aplica um evento de `subscribe_entities`, que envia só o que mudou:
 * "a" traz entidades completas, "c" as diferenças e "r" as removidas.
 */
internal fun applyEntityEvent(current: Map<String, HomeEntity>, event: JsonObject): Map<String, HomeEntity> {
    val next = LinkedHashMap(current)
    (event["a"] as? JsonObject)?.forEach { (id, value) ->
        val data = value as? JsonObject ?: return@forEach
        next[id] = HomeEntity(id, data.text("s") ?: "unknown", data["a"] as? JsonObject ?: JsonObject(emptyMap()))
    }
    (event["c"] as? JsonObject)?.forEach { (id, value) ->
        val old = next[id] ?: return@forEach
        val added = (value as? JsonObject)?.get("+") as? JsonObject
        val removed = ((value as? JsonObject)?.get("-") as? JsonObject)?.get("a") as? JsonArray
        val gone = removed?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty().toSet()
        val changed = added?.get("a") as? JsonObject
        next[id] = old.copy(
            state = added?.text("s") ?: old.state,
            attributes = if (changed == null && gone.isEmpty()) old.attributes
                else JsonObject(old.attributes.filterKeys { it !in gone } + changed.orEmpty()),
        )
    }
    (event["r"] as? JsonArray)?.forEach { next.remove(it.jsonPrimitive.content) }
    return next
}

/** Entidades cujo estado veio do servidor neste evento. */
internal fun changedStates(event: JsonObject): Set<String> {
    val changed = (event["c"] as? JsonObject)?.filterValues { value: JsonElement ->
        ((value as? JsonObject)?.get("+") as? JsonObject)?.containsKey("s") == true
    }?.keys.orEmpty()
    return changed + (event["a"] as? JsonObject)?.keys.orEmpty()
}

private fun JsonObject.text(key: String) = this[key]?.jsonPrimitive?.contentOrNull
