package com.personalcontrol.center.feature.lumihome

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import com.personalcontrol.center.core.security.KeystoreCryptoManager
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val healthPermissions = setOf(
    HealthPermission.getReadPermission(StepsRecord::class),
    HealthPermission.getReadPermission(HeartRateRecord::class),
    HealthPermission.getReadPermission(SleepSessionRecord::class),
)

private data class HealthSummary(val date: String, val steps: Long?, val bpm: Long?, val sleepMinutes: Long?)

@Composable
internal fun LumiHealth() {
    val context = LocalContext.current
    val store = remember { context.getSharedPreferences("lumi_health", Context.MODE_PRIVATE) }
    val crypto = remember { KeystoreCryptoManager() }
    var relayUrl by remember { mutableStateOf("") }
    var relayToken by remember { mutableStateOf("") }
    var relayConfig by remember { mutableStateOf(store.getString("relay", null)?.let(crypto::decrypt)) }
    var editingRelay by remember { mutableStateOf(false) }
    var profile by rememberSaveable { mutableStateOf("Pedro") }
    var message by remember { mutableStateOf<String?>(null) }
    var pedro by remember { mutableStateOf(loadSummary(store, "pedro")) }
    var paulo by remember { mutableStateOf(loadSummary(store, "paulo")) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(profile, relayConfig) {
        val config = relayConfig ?: return@LaunchedEffect
        if (profile != "Pedro") return@LaunchedEffect
        while (true) {
            runCatching { withContext(Dispatchers.IO) { readHealthRelay(config) } }.onSuccess {
                pedro = it
                saveSummary(store, "pedro", it)
            }.onFailure { message = "Não foi possível atualizar pelo servidor Apple Saúde." }
            delay(60_000)
        }
    }
    val availability = remember { HealthConnectClient.getSdkStatus(context) }
    val permissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        if (granted.containsAll(healthPermissions)) {
            scope.launch {
                runCatching { readGoogleFit(context) }.onSuccess {
                    paulo = it
                    saveSummary(store, "paulo", it)
                    message = "Dados do Paulo atualizados."
                }.onFailure { message = "Não foi possível ler o Health Connect." }
            }
        } else message = "Permita acesso a passos, frequência cardíaca e sono para sincronizar."
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching { withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { readAppleExport(it) }
                    ?: error("Arquivo indisponível")
            } }.onSuccess {
                pedro = it
                saveSummary(store, "pedro", it)
                message = "Dados do Pedro importados."
            }.onFailure { message = "Não foi possível ler o XML exportado do app Saúde." }
        }
    }
    LumiPanel {
        LumiLabel("Perfis de saúde", 17, bold = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Pedro", "Paulo").forEach {
                LumiChip(it, selected = profile == it) { profile = it; message = null }
            }
        }
        LumiLabel(if (profile == "Pedro") "Apple Saúde" else "Google Fit", 19, bold = true)
        if (profile == "Pedro") {
            LumiLabel("Sincronização automática pelo app auxiliar no iPhone e servidor HTTPS. Configure o endereço e o token de leitura.", 13, LumiMuted)
            LumiChip(if (relayConfig == null) "Configurar sincronização" else "Editar sincronização") {
                val saved = relayConfig?.let { runCatching { JSONObject(it) }.getOrNull() }
                relayUrl = saved?.optString("url") ?: ""
                relayToken = saved?.optString("token") ?: ""
                editingRelay = true
            }
            LumiChip("Importar exportação do Saúde", true) {
                importLauncher.launch(arrayOf("text/xml", "application/xml", "application/octet-stream"))
            }
        } else {
            LumiLabel("Leia os dados do Google Fit compartilhados com o Health Connect neste Android.", 13, LumiMuted)
            if (availability == HealthConnectClient.SDK_AVAILABLE) {
                LumiChip("Sincronizar Health Connect", true) { permissionLauncher.launch(healthPermissions) }
            } else {
                LumiLabel("Health Connect indisponível neste dispositivo. Instale ou atualize o serviço para continuar.", 13, LumiMuted)
            }
        }
        message?.let { LumiLabel(it, 13, LumiPrimary) }
    }
    if (editingRelay) androidx.compose.material3.AlertDialog(
        onDismissRequest = { editingRelay = false },
        title = { Text("Apple Saúde · servidor") },
        text = {
            Column {
                OutlinedTextField(relayUrl, { relayUrl = it.trim() }, label = { Text("URL HTTPS do resumo") }, singleLine = true)
                OutlinedTextField(relayToken, { relayToken = it }, label = { Text("Token de leitura") },
                    visualTransformation = PasswordVisualTransformation(), singleLine = true)
            }
        },
        confirmButton = { LumiChip("Salvar", true) {
            val valid = runCatching { URL(relayUrl).protocol == "https" && URL(relayUrl).host.isNotBlank() }.getOrDefault(false)
            if (valid && relayToken.isNotBlank()) {
                val config = JSONObject().put("url", relayUrl).put("token", relayToken).toString()
                store.edit().putString("relay", crypto.encrypt(config)).apply()
                relayConfig = config
                editingRelay = false
                relayToken = ""
                message = null
            } else message = "Informe uma URL HTTPS e um token válidos."
        } },
        dismissButton = { LumiChip("Cancelar") { editingRelay = false; relayToken = "" } },
    )
    val summary = if (profile == "Pedro") pedro else paulo
    LumiPanel {
        LumiLabel("Atividade · $profile", 17, bold = true)
        if (summary == null) LumiLabel("Nenhum dado sincronizado.", 13, LumiMuted)
        else {
            LumiLabel("Data: ${summary.date}", 12, LumiMuted)
            LumiLabel("Passos · ${summary.steps?.toString() ?: "Sem dados"}", 16)
            LumiLabel("Frequência cardíaca · ${summary.bpm?.let { "$it bpm" } ?: "Sem dados"}", 16)
            LumiLabel("Sono · ${summary.sleepMinutes?.let { "${it / 60}h ${it % 60}min" } ?: "Sem dados"}", 16)
        }
    }
}

private fun readHealthRelay(config: String): HealthSummary {
    val settings = JSONObject(config)
    val url = URL(settings.getString("url"))
    require(url.protocol == "https")
    val connection = url.openConnection() as HttpsURLConnection
    connection.connectTimeout = 10_000
    connection.readTimeout = 10_000
    connection.instanceFollowRedirects = false
    connection.setRequestProperty("Authorization", "Bearer " + settings.getString("token"))
    return try {
        require(connection.responseCode == 200)
        val json = connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
        val date = LocalDate.parse(json.getString("date")).toString()
        fun number(key: String) = if (json.isNull(key)) null else json.getLong(key).coerceAtLeast(0)
        HealthSummary(date, number("steps"), number("bpm"), number("sleepMinutes"))
    } finally { connection.disconnect() }
}

private suspend fun readGoogleFit(context: Context): HealthSummary {
    val client = HealthConnectClient.getOrCreate(context)
    val zone = ZoneId.systemDefault()
    val date = LocalDate.now(zone)
    val start = date.atStartOfDay(zone).toInstant()
    val end = Instant.now()
    val range = TimeRangeFilter.between(start, end)
    val origins = setOf(DataOrigin("com.google.android.apps.fitness"))
    val totals = client.aggregate(AggregateRequest(
        metrics = setOf(StepsRecord.COUNT_TOTAL, HeartRateRecord.BPM_AVG),
        timeRangeFilter = range, dataOriginFilter = origins
    ))
    val sleep = client.aggregate(AggregateRequest(
        metrics = setOf(SleepSessionRecord.SLEEP_DURATION_TOTAL),
        timeRangeFilter = TimeRangeFilter.between(start.minusSeconds(43200), end), dataOriginFilter = origins
    ))[SleepSessionRecord.SLEEP_DURATION_TOTAL]?.toMinutes()
    return HealthSummary(date.toString(), totals[StepsRecord.COUNT_TOTAL], totals[HeartRateRecord.BPM_AVG], sleep)
}

private fun readAppleExport(input: java.io.InputStream): HealthSummary {
    val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
    parser.setInput(input, null)
    val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss Z")
    var latest: LocalDate? = null
    val steps = mutableMapOf<String, Long>()
    val heart = mutableListOf<Long>()
    while (parser.eventType != XmlPullParser.END_DOCUMENT) {
        if (parser.eventType == XmlPullParser.START_TAG && parser.name == "Record") {
            val type = parser.getAttributeValue(null, "type")
            if (type == "HKQuantityTypeIdentifierStepCount" || type == "HKQuantityTypeIdentifierHeartRate") {
                val date = runCatching {
                    OffsetDateTime.parse(parser.getAttributeValue(null, "startDate"), formatter).toLocalDate()
                }.getOrNull()
                val value = parser.getAttributeValue(null, "value")?.toDoubleOrNull()?.toLong()
                if (date != null && value != null && (latest == null || date >= latest)) {
                    if (latest != date) { latest = date; steps.clear(); heart.clear() }
                    if (type == "HKQuantityTypeIdentifierStepCount") {
                        val source = parser.getAttributeValue(null, "sourceName") ?: "Apple Saúde"
                        steps[source] = (steps[source] ?: 0) + value
                    } else heart.add(value)
                }
            }
        }
        parser.next()
    }
    return HealthSummary((latest ?: error("Sem registros de saúde")).toString(),
        steps.values.maxOrNull(), heart.takeIf { it.isNotEmpty() }?.average()?.toLong(), null)
}

private fun saveSummary(store: android.content.SharedPreferences, key: String, data: HealthSummary) {
    store.edit().putString(key, listOf(data.date, data.steps, data.bpm, data.sleepMinutes).joinToString("|")).apply()
}

private fun loadSummary(store: android.content.SharedPreferences, key: String): HealthSummary? {
    val parts = store.getString(key, null)?.split("|") ?: return null
    if (parts.size != 4) return null
    return HealthSummary(parts[0], parts[1].toLongOrNull(), parts[2].toLongOrNull(), parts[3].toLongOrNull())
}
