package com.personalcontrol.center.feature.lumihome

import androidx.datastore.preferences.core.stringPreferencesKey
import com.personalcontrol.center.core.security.SecureCredentialStore
import io.ktor.client.HttpClient
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

data class SmartThingsClimateState(
    val configured: Boolean = false,
    val loading: Boolean = false,
    val entities: List<HomeEntity> = emptyList(),
    val error: String? = null,
)

private class SmartThingsBusyException :
    IllegalStateException("O SmartThings recebeu consultas demais. Aguarde um minuto; não é preciso trocar o token.")

/** SmartThings cloud devices exposed as climate entities for the Lumi Home controls. */
@Singleton
class SmartThingsClimateRepository @Inject constructor(
    private val http: HttpClient,
    private val credentials: SecureCredentialStore,
    private val json: Json,
) {
    private val tokenKey = stringPreferencesKey("lumi_smartthings_token")
    private val mutable = MutableStateFlow(SmartThingsClimateState())
    val state = mutable.asStateFlow()
    private val version = MutableStateFlow(0)
    private val mutex = Mutex()
    @Volatile private var loadedAt = 0L

    val live: Flow<Unit> = flow {
        version.collectLatest {
            val token = credentials.getSecret(tokenKey)
            if (token.isNullOrBlank()) {
                mutable.value = SmartThingsClimateState()
            } else {
                // Trocar de tela não deve repetir uma consulta recente: a Samsung limita os pedidos.
                val age = android.os.SystemClock.elapsedRealtime() - loadedAt
                if (loadedAt > 0 && age < 15_000) {
                    mutable.update { it.copy(configured = true) }
                    delay(30_000 - age)
                }
                while (currentCoroutineContext().isActive) {
                    refresh(token)
                    delay(30_000)
                }
            }
        }
    }

    suspend fun configure(raw: String): Result<Unit> = runCatching {
        val token = raw.trim().ifBlank { credentials.getSecret(tokenKey).orEmpty() }
        require(token.isNotBlank()) { "Informe o token do SmartThings." }
        val entities = loadDevices(token)
        credentials.putSecret(tokenKey, token)
        loadedAt = android.os.SystemClock.elapsedRealtime()
        mutable.value = SmartThingsClimateState(configured = true, entities = entities)
        version.update { it + 1 }
    }

    suspend fun disconnect() {
        credentials.clearAll(tokenKey)
        loadedAt = 0
        version.update { it + 1 }
        mutable.value = SmartThingsClimateState()
    }

    fun reloadFromStorage() {
        loadedAt = 0
        version.update { it + 1 }
    }

    suspend fun refresh(): Result<Unit> {
        val token = credentials.getSecret(tokenKey)
            ?: return Result.failure(IllegalStateException("Conecte o SmartThings."))
        return refresh(token)
    }

    private suspend fun refresh(token: String): Result<Unit> = mutex.withLock {
        mutable.update { it.copy(configured = true, loading = it.entities.isEmpty()) }
        runCatching {
            val entities = loadDevices(token)
            loadedAt = android.os.SystemClock.elapsedRealtime()
            mutable.value = SmartThingsClimateState(configured = true, entities = entities)
        }.onFailure { error ->
            currentCoroutineContext().ensureActive()
            mutable.update { it.copy(loading = false, error = error.message ?: "Falha no SmartThings.") }
        }
    }

    private suspend fun get(path: String, token: String): JsonObject {
        val response = http.get(BASE + path) { bearerAuth(token) }
        checkStatus(response.status.value)
        return json.parseToJsonElement(response.bodyAsText()).jsonObject
    }

    private fun checkStatus(status: Int) {
        when (status) {
            in 200..299 -> Unit
            401 -> error("Token SmartThings expirado ou inválido.")
            403 -> error("O token não tem permissão para estes dispositivos.")
            429 -> throw SmartThingsBusyException()
            else -> error("SmartThings: HTTP $status.")
        }
    }

    private suspend fun loadDevices(token: String): List<HomeEntity> {
        val known = mutable.value.entities.associateBy { it.id }
        val devices = mutableListOf<JsonObject>()
        var page = "/devices"
        val visited = mutableSetOf<String>()
        while (visited.add(page)) {
            val result = get(page, token)
            result["items"]?.jsonArray?.mapNotNullTo(devices) { it as? JsonObject }
            val next = result["_links"]?.jsonObject?.get("next")?.jsonObject?.get("href")?.jsonPrimitive?.contentOrNull
            if (next.isNullOrBlank()) break
            val uri = java.net.URI(next)
            if (uri.host != null && uri.host != "api.smartthings.com") break
            val path = uri.rawPath.orEmpty().removePrefix("/v1")
            if (!path.startsWith("/devices")) break
            page = path + (uri.rawQuery?.let { "?$it" } ?: "")
        }
        return coroutineScope {
            val permits = kotlinx.coroutines.sync.Semaphore(4)
            devices.filter { device ->
                val caps = device["components"]?.jsonArray.orEmpty().flatMap { component ->
                    component.jsonObject["capabilities"]?.jsonArray.orEmpty().mapNotNull {
                        it.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                    }
                }
                caps.any { it in setOf("airConditionerMode", "airConditionerFanMode", "thermostatCoolingSetpoint") }
            }.map { device ->
                async {
                    permits.acquire()
                    try {
                        val id = device["deviceId"]?.jsonPrimitive?.contentOrNull ?: return@async null
                        if (!id.matches(Regex("[a-zA-Z0-9-]+"))) return@async null
                        val entityId = "climate.smartthings_" + id.lowercase().replace('-', '_')
                        val answer = runCatching { get("/devices/$id/status", token) }
                        currentCoroutineContext().ensureActive()
                        // Uma falha passageira mantém o último estado em vez de marcar como indisponível.
                        val problem = answer.exceptionOrNull()
                        if (problem is SmartThingsBusyException || problem is java.io.IOException) {
                            known[entityId]?.let { return@async it }
                        }
                        val status = answer.getOrNull()
                        val main = status?.get("components")?.jsonObject?.get("main")?.jsonObject
                        fun value(cap: String, attr: String): JsonPrimitive? =
                            (main?.get(cap) as? JsonObject)?.get(attr)?.let { it as? JsonObject }
                                ?.get("value") as? JsonPrimitive
                        fun arrayValue(cap: String, attr: String): List<String> =
                            ((main?.get(cap) as? JsonObject)?.get(attr)?.let { it as? JsonObject }
                                ?.get("value") as? JsonArray)?.mapNotNull {
                                (it as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)
                            }.orEmpty()
                        fun normalizeMode(raw: String): String = if (raw == "wind") "fan_only" else raw
                        val power = value("switch", "switch")?.contentOrNull
                        val mode = value("airConditionerMode", "airConditionerMode")?.contentOrNull?.let(::normalizeMode)
                        val supportedModes = arrayValue("airConditionerMode", "supportedAcModes")
                            .map(::normalizeMode)
                            .let { list -> if (list.isEmpty()) list else (listOf("off") + list).distinct() }
                        val fanMode = value("airConditionerFanMode", "fanMode")?.contentOrNull
                        val supportedFanModes = arrayValue("airConditionerFanMode", "supportedAcFanModes")
                        val swingMode = value("fanOscillationMode", "fanOscillationMode")?.contentOrNull
                        val supportedSwingModes = arrayValue("fanOscillationMode", "supportedFanOscillationModes")
                        val setpoint = value("thermostatCoolingSetpoint", "coolingSetpoint")?.floatOrNull
                            ?: value("thermostatSetpoint", "thermostatSetpoint")?.floatOrNull
                        val name = device["label"]?.jsonPrimitive?.contentOrNull
                            ?: device["name"]?.jsonPrimitive?.contentOrNull ?: id
                        HomeEntity(entityId,
                            if (status == null) "unavailable" else if (power == "off" || mode == "off") "off" else mode ?: "cool",
                            buildJsonObject {
                                put("friendly_name", name)
                                put("smartthings_id", id)
                                if (setpoint != null) put("temperature", setpoint)
                                value("temperatureMeasurement", "temperature")?.floatOrNull?.let { put("current_temperature", it) }
                                if (supportedModes.isNotEmpty()) {
                                    put("hvac_modes", buildJsonArray { supportedModes.forEach { add(JsonPrimitive(it)) } })
                                }
                                if (!fanMode.isNullOrBlank()) put("fan_mode", fanMode)
                                if (supportedFanModes.isNotEmpty()) {
                                    put("fan_modes", buildJsonArray { supportedFanModes.forEach { add(JsonPrimitive(it)) } })
                                }
                                if (!swingMode.isNullOrBlank()) put("swing_mode", swingMode)
                                if (supportedSwingModes.isNotEmpty()) {
                                    put("swing_modes", buildJsonArray { supportedSwingModes.forEach { add(JsonPrimitive(it)) } })
                                }
                            })
                    } finally { permits.release() }
                }
            }.awaitAll().filterNotNull()
        }
    }

    suspend fun command(entity: HomeEntity, service: String, extra: JsonObject): Result<Unit> = runCatching {
        val token = credentials.getSecret(tokenKey) ?: error("Conecte o SmartThings.")
        val id = entity.attributes["smartthings_id"]?.jsonPrimitive?.contentOrNull ?: error("Aparelho não encontrado.")
        require(id.matches(Regex("[a-zA-Z0-9-]+")))
        var expectedOn: Boolean? = null
        val commands = buildJsonArray {
            fun addCommand(capability: String, command: String, args: JsonArray = JsonArray(emptyList())) {
                add(buildJsonObject {
                    put("component", "main")
                    put("capability", capability)
                    put("command", command)
                    put("arguments", args)
                })
            }
            when (service) {
                "turn_on" -> {
                    expectedOn = true
                    addCommand("switch", "on")
                }
                "turn_off" -> {
                    expectedOn = false
                    addCommand("switch", "off")
                }
                "set_temperature" -> {
                    val temp = extra["temperature"]?.jsonPrimitive?.floatOrNull ?: error("Temperatura inválida.")
                    require(temp in 10f..35f)
                    addCommand("thermostatCoolingSetpoint", "setCoolingSetpoint", buildJsonArray { add(JsonPrimitive(temp)) })
                }
                "set_hvac_mode" -> {
                    val mode = extra["hvac_mode"]?.jsonPrimitive?.contentOrNull ?: error("Modo inválido.")
                    if (mode == "off") {
                        expectedOn = false
                        addCommand("switch", "off")
                    } else {
                        expectedOn = true
                        if (!entity.climateOn) addCommand("switch", "on")
                        val stMode = if (mode == "fan_only") "wind" else mode
                        addCommand("airConditionerMode", "setAirConditionerMode", buildJsonArray { add(JsonPrimitive(stMode)) })
                    }
                }
                "set_fan_mode" -> {
                    val fanMode = extra["fan_mode"]?.jsonPrimitive?.contentOrNull ?: error("Ventilação inválida.")
                    addCommand("airConditionerFanMode", "setFanMode", buildJsonArray { add(JsonPrimitive(fanMode)) })
                }
                "set_swing_mode" -> {
                    val swingMode = extra["swing_mode"]?.jsonPrimitive?.contentOrNull ?: error("Oscilação inválida.")
                    addCommand("fanOscillationMode", "setFanOscillationMode", buildJsonArray { add(JsonPrimitive(swingMode)) })
                }
                else -> error("Comando SmartThings não suportado.")
            }
        }
        val response = http.post(BASE + "/devices/$id/commands") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("commands", commands) }.toString())
        }
        checkStatus(response.status.value)
        delay(800)
        // O comando já foi aceito. Uma falha só na releitura aparece no estado da conexão.
        refresh(token)
        // A nuvem pode demorar a refletir o liga/desliga. Confere mais uma vez antes da próxima consulta.
        if (expectedOn != null) {
            val on = mutable.value.entities.firstOrNull { it.id == entity.id }?.climateOn
            if (on != expectedOn) { delay(3_000); refresh(token) }
        }
        Unit
    }

    companion object { private const val BASE = "https://api.smartthings.com/v1" }
}
