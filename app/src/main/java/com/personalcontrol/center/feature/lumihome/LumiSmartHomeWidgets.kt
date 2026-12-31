package com.personalcontrol.center.feature.lumihome

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.core.design.UrbanistFamily
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.json.JSONArray
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val smartGreen = Color(0xFF4ADE80)

private data class QuickSceneOption(
    val id: String,
    val label: String,
    val detail: String,
    val icon: ImageVector,
    val chip: QuickChip? = null,
    val entity: HomeEntity? = null,
)

/**
 * 1. Botões de Cenas Rápidas (até 4 botões: chips do painel + scenes/scripts do HA).
 */
@Composable
internal fun QuickScenesWidget(
    config: HomeConfig,
    entities: List<HomeEntity>,
    vm: LumiHomeViewModel,
    modifier: Modifier,
) {
    val style = LocalCardStyle.current
    val context = LocalContext.current
    var selectedIds by remember { mutableStateOf(LumiWidgetPrefs.loadStringList(context, "quick_scenes_ids")) }
    var showPicker by remember { mutableStateOf(false) }

    val allOptions = remember(config.chips, entities) {
        val chipOpts = config.chips.mapIndexed { idx, chip ->
            QuickSceneOption(
                id = "chip:$idx:${chip.name}",
                label = chip.name,
                detail = "Atalho rápido (${chip.actions.size} ações)",
                icon = Icons.Rounded.AutoAwesome,
                chip = chip,
            )
        }
        val haOpts = entities.filter { it.domain == "scene" || it.domain == "script" }
            .sortedBy { it.name }
            .map { ent ->
                QuickSceneOption(
                    id = ent.id,
                    label = ent.name,
                    detail = if (ent.domain == "scene") "Cena HA" else "Script HA",
                    icon = if (ent.domain == "scene") Icons.Rounded.Movie else Icons.Rounded.Bolt,
                    entity = ent,
                )
            }
        chipOpts + haOpts
    }

    val activeItems = remember(allOptions, selectedIds) {
        val picked = selectedIds.mapNotNull { id -> allOptions.firstOrNull { it.id == id } }
        if (picked.isNotEmpty()) picked.take(4) else allOptions.take(4)
    }

    BoxWithConstraints(modifier.panelCard(style.background).padding(10.dp)) {
        val isTall = maxHeight >= 115.dp
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp), tint = style.accent)
                Text(
                    "Cenas rápidas",
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    Icons.Rounded.Edit,
                    "Escolher cenas",
                    Modifier.size(16.dp).clickable { showPicker = true },
                    tint = style.ink.copy(alpha = 0.72f),
                )
            }

            if (activeItems.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        "Nenhuma cena configurada",
                        color = style.ink.copy(alpha = 0.65f),
                        fontFamily = UrbanistFamily,
                        fontSize = 11.sp,
                    )
                }
            } else if (isTall && activeItems.size >= 3) {
                Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    activeItems.chunked(2).forEach { rowItems ->
                        Row(
                            Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            rowItems.forEach { opt ->
                                ScenePillButton(opt, vm, Modifier.weight(1f).fillMaxHeight())
                            }
                            if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    activeItems.forEach { opt ->
                        ScenePillButton(opt, vm, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }

    if (showPicker) {
        var draft by remember { mutableStateOf(activeItems.map { it.id }) }
        LumiAlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text("Escolher cenas (até 4)") },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (allOptions.isEmpty()) {
                        Text("Conecte o Home Assistant ou configure atalhos.", color = Color.LightGray)
                    }
                    allOptions.forEach { opt ->
                        val selected = opt.id in draft
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) Color(0xFF416660).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.08f))
                                .border(0.75.dp, if (selected) Color(0xFF80CBC4) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                                .clickable {
                                    draft = if (selected) draft - opt.id
                                    else if (draft.size < 4) draft + opt.id
                                    else draft
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(opt.icon, null, Modifier.size(18.dp), tint = Color.White)
                            Column(Modifier.weight(1f)) {
                                Text(opt.label, color = Color.White, fontFamily = UrbanistFamily, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(opt.detail, color = Color.White.copy(alpha = 0.65f), fontFamily = UrbanistFamily, fontSize = 11.sp)
                            }
                            Icon(
                                if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                null,
                                Modifier.size(18.dp),
                                tint = if (selected) Color(0xFF80CBC4) else Color.White.copy(alpha = 0.4f),
                            )
                        }
                    }
                }
            },
            dismissButton = { LumiChip("Cancelar") { showPicker = false } },
            confirmButton = {
                LumiChip("Salvar", selected = true) {
                    selectedIds = draft
                    LumiWidgetPrefs.saveStringList(context, "quick_scenes_ids", draft)
                    showPicker = false
                }
            },
        )
    }
}

@Composable
private fun ScenePillButton(
    option: QuickSceneOption,
    vm: LumiHomeViewModel,
    modifier: Modifier,
) {
    val style = LocalCardStyle.current
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(style.ink.copy(alpha = 0.10f))
            .border(0.75.dp, style.ink.copy(alpha = 0.20f), RoundedCornerShape(12.dp))
            .clickable {
                if (option.chip != null) vm.runChip(option.chip)
                else if (option.entity != null) {
                    vm.command(option.entity.domain, "turn_on", option.entity.id)
                    vm.notify("Executando ${option.label}…")
                }
            }
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(option.icon, null, Modifier.size(18.dp), tint = style.accent)
        Spacer(Modifier.height(3.dp))
        Text(
            option.label,
            color = style.ink,
            fontFamily = UrbanistFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 2. Mini-controle de Ar-Condicionado (ideal para os WindFree).
 */
@Composable
internal fun ClimateMiniWidget(
    entities: List<HomeEntity>,
    vm: LumiHomeViewModel,
    modifier: Modifier,
) {
    val style = LocalCardStyle.current
    val context = LocalContext.current
    val prefs = remember(context) { LumiWidgetPrefs.prefs(context) }
    val climates = remember(entities) { entities.filter { it.domain == "climate" }.sortedBy { it.name } }
    var savedId by remember { mutableStateOf(prefs.getString("climate_mini_id", null)) }
    val pendingTargets by vm.climateTargets.collectAsStateWithLifecycle()

    val entity = remember(climates, savedId) {
        climates.firstOrNull { it.id == savedId } ?: climates.firstOrNull()
    }

    fun cycleClimate() {
        if (climates.size <= 1) return
        val idx = climates.indexOfFirst { it.id == entity?.id }.coerceAtLeast(0)
        val next = climates[(idx + 1) % climates.size]
        savedId = next.id
        prefs.edit().putString("climate_mini_id", next.id).apply()
    }

    if (entity == null) {
        Box(modifier.panelCard(style.background).padding(12.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.AcUnit, null, Modifier.size(22.dp), tint = style.ink.copy(alpha = 0.6f))
                Text("Sem ar-condicionado", color = style.ink.copy(alpha = 0.72f), fontFamily = UrbanistFamily, fontSize = 11.sp)
            }
        }
        return
    }

    val isOn = entity.climateOn
    val targetTemp = pendingTargets[entity.id] ?: entity.temperature
    val ambient = entity.ambient
    val caps = remember(entity) { entity.climateCapabilities() }
    val accent = if (isOn) Color(0xFF38BDF8) else style.ink.copy(alpha = 0.55f)
    val availableModes = remember(caps) {
        caps.hvacModes.filter { it != "off" }.ifEmpty { listOf("cool", "auto", "fan_only", "dry") }.take(4)
    }

    BoxWithConstraints(modifier.panelCard(style.background).padding(10.dp)) {
        val wide = maxWidth >= 185.dp
        val tall = maxHeight >= 110.dp
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    Modifier.weight(1f).clickable(enabled = climates.size > 1) { cycleClimate() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.AcUnit, null, Modifier.size(16.dp), tint = accent)
                    Text(
                        entity.name,
                        color = style.ink,
                        fontFamily = UrbanistFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (climates.size > 1) {
                        Icon(Icons.Rounded.SwapHoriz, "Trocar AC", Modifier.size(14.dp), tint = style.ink.copy(alpha = 0.6f))
                    }
                }
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (isOn) accent.copy(alpha = 0.25f) else style.ink.copy(alpha = 0.12f))
                        .border(1.dp, if (isOn) accent else style.ink.copy(alpha = 0.22f), CircleShape)
                        .clickable(enabled = entity.available) { vm.toggle(entity) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PowerSettingsNew, "Ligar/Desligar", Modifier.size(15.dp), tint = if (isOn) accent else style.ink)
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(style.ink.copy(alpha = 0.12f))
                        .clickable(enabled = entity.available && targetTemp != null) { vm.adjustTemperature(entity, -1) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Remove, "Diminuir", Modifier.size(16.dp), tint = style.ink)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        targetTemp?.let { "${it.roundToInt()}°" } ?: if (isOn) "Ligado" else "Off",
                        color = if (isOn) style.ink else style.ink.copy(alpha = 0.65f),
                        fontFamily = UrbanistFamily,
                        fontSize = if (wide) 22.sp else 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (ambient != null) {
                        Text(
                            "Ambiente ${ambient.roundToInt()}°",
                            color = style.ink.copy(alpha = 0.68f),
                            fontFamily = UrbanistFamily,
                            fontSize = 10.sp,
                        )
                    }
                }
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(style.ink.copy(alpha = 0.12f))
                        .clickable(enabled = entity.available && targetTemp != null) { vm.adjustTemperature(entity, +1) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Add, "Aumentar", Modifier.size(16.dp), tint = style.ink)
                }
            }

            if (wide || tall) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    availableModes.forEach { mode ->
                        val active = entity.state.equals(mode, ignoreCase = true)
                        val label = when (mode) {
                            "cool" -> "Cool"
                            "heat" -> "Heat"
                            "dry" -> "Dry"
                            "fan_only" -> "Fan"
                            "auto", "heat_cool" -> "Auto"
                            else -> mode.replaceFirstChar { it.uppercase() }
                        }
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (active) accent.copy(alpha = 0.28f) else style.ink.copy(alpha = 0.08f))
                                .border(0.75.dp, if (active) accent else style.ink.copy(alpha = 0.16f), RoundedCornerShape(50))
                                .clickable(enabled = entity.available) {
                                    vm.command("climate", "set_hvac_mode", entity.id, buildJsonObject { put("hvac_mode", mode) })
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                label,
                                color = style.ink,
                                fontFamily = UrbanistFamily,
                                fontSize = 10.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                    caps.presetModes.filter { it.contains("wind", ignoreCase = true) || it.contains("quiet", ignoreCase = true) }
                        .take(2)
                        .forEach { preset ->
                            val active = caps.presetMode.equals(preset, ignoreCase = true)
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (active) style.accent.copy(alpha = 0.28f) else style.ink.copy(alpha = 0.08f))
                                    .border(0.75.dp, if (active) style.accent else style.ink.copy(alpha = 0.16f), RoundedCornerShape(50))
                                    .clickable(enabled = entity.available) {
                                        vm.command("climate", "set_preset_mode", entity.id, buildJsonObject { put("preset_mode", preset) })
                                    }
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    preset.replaceFirstChar { it.uppercase() },
                                    color = style.ink,
                                    fontFamily = UrbanistFamily,
                                    fontSize = 10.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                }
            }
        }
    }
}

/**
 * 3. Monitor de Sensores / Consumo (até 4 sensores do Home Assistant).
 */
@Composable
internal fun SensorMonitorWidget(
    entities: List<HomeEntity>,
    modifier: Modifier,
) {
    val style = LocalCardStyle.current
    val context = LocalContext.current
    var selectedIds by remember { mutableStateOf(LumiWidgetPrefs.loadStringList(context, "sensor_monitor_ids")) }
    var showPicker by remember { mutableStateOf(false) }

    val sensors = remember(entities) {
        entities.filter { it.domain == "sensor" || it.domain == "binary_sensor" }
            .sortedWith(compareByDescending<HomeEntity> { it.available }.thenBy { it.name })
    }
    val activeSensors = remember(sensors, selectedIds) {
        val picked = selectedIds.mapNotNull { id -> sensors.firstOrNull { it.id == id } }
        if (picked.isNotEmpty()) picked.take(4)
        else sensors.filter { it.available && it.state != "unknown" }.take(4)
    }

    fun sensorIcon(entity: HomeEntity): ImageVector {
        val cls = entity.attributes["device_class"]?.jsonPrimitive?.content.orEmpty()
        return when (cls) {
            "temperature" -> Icons.Rounded.Thermostat
            "humidity" -> Icons.Rounded.WaterDrop
            "power", "energy" -> Icons.Rounded.Bolt
            "battery" -> Icons.Rounded.BatteryStd
            "door", "window", "opening" -> Icons.Rounded.SensorDoor
            "motion", "occupancy" -> Icons.Rounded.Sensors
            else -> if (entity.domain == "binary_sensor") Icons.Rounded.Sensors else Icons.Rounded.Speed
        }
    }

    fun sensorValue(entity: HomeEntity): String {
        val unit = entity.attributes["unit_of_measurement"]?.jsonPrimitive?.content.orEmpty()
        val raw = when {
            !entity.available -> "—"
            entity.domain == "binary_sensor" && entity.state == "on" -> "Aberto"
            entity.domain == "binary_sensor" && entity.state == "off" -> "OK"
            else -> entity.state
        }
        return if (unit.isNotBlank() && entity.available) "$raw$unit" else raw
    }

    BoxWithConstraints(modifier.panelCard(style.background).padding(10.dp)) {
        val isTall = maxHeight >= 120.dp
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Sensors, null, Modifier.size(16.dp), tint = style.accent)
                Text(
                    "Sensores",
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                Icon(
                    Icons.Rounded.Edit,
                    "Escolher sensores",
                    Modifier.size(16.dp).clickable { showPicker = true },
                    tint = style.ink.copy(alpha = 0.72f),
                )
            }
            if (activeSensors.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("Sem sensores disponíveis", color = style.ink.copy(alpha = 0.65f), fontFamily = UrbanistFamily, fontSize = 11.sp)
                }
            } else {
                val rows = if (isTall || activeSensors.size > 2) activeSensors.chunked(2) else listOf(activeSensors)
                Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    rows.forEach { rowItems ->
                        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            rowItems.forEach { sensor ->
                                Row(
                                    Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(style.ink.copy(alpha = 0.08f))
                                        .padding(horizontal = 7.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(sensorIcon(sensor), null, Modifier.size(15.dp), tint = style.accent)
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            sensor.name,
                                            color = style.ink.copy(alpha = 0.72f),
                                            fontFamily = UrbanistFamily,
                                            fontSize = 9.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            sensorValue(sensor),
                                            color = style.ink,
                                            fontFamily = UrbanistFamily,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            if (rows.size > 1 && rowItems.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    if (showPicker) {
        var draft by remember { mutableStateOf(activeSensors.map { it.id }) }
        LumiAlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text("Escolher sensores (até 4)") },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    sensors.take(80).forEach { sensor ->
                        val selected = sensor.id in draft
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) Color(0xFF416660).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.08f))
                                .border(0.75.dp, if (selected) Color(0xFF80CBC4) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                                .clickable {
                                    draft = if (selected) draft - sensor.id
                                    else if (draft.size < 4) draft + sensor.id
                                    else draft
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(sensor.name, color = Color.White, fontFamily = UrbanistFamily, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(sensorValue(sensor), color = Color.White.copy(alpha = 0.65f), fontFamily = UrbanistFamily, fontSize = 11.sp)
                            }
                            Icon(
                                if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                null,
                                Modifier.size(18.dp),
                                tint = if (selected) Color(0xFF80CBC4) else Color.White.copy(alpha = 0.4f),
                            )
                        }
                    }
                }
            },
            dismissButton = { LumiChip("Cancelar") { showPicker = false } },
            confirmButton = {
                LumiChip("Salvar", selected = true) {
                    selectedIds = draft
                    LumiWidgetPrefs.saveStringList(context, "sensor_monitor_ids", draft)
                    showPicker = false
                }
            },
        )
    }
}

/**
 * 4. Checklist de Segurança ("Antes de Sair") com botão "Desligar tudo".
 */
@Composable
internal fun SecurityChecklistWidget(
    entities: List<HomeEntity>,
    vm: LumiHomeViewModel,
    modifier: Modifier,
    onOpenCasa: () -> Unit,
) {
    val style = LocalCardStyle.current
    val lightsOn = remember(entities) { entities.filter { it.domain == "light" && it.on } }
    val switchesOn = remember(entities) { entities.filter { it.domain == "switch" && it.on } }
    val climatesOn = remember(entities) { entities.filter { it.domain == "climate" && it.climateOn } }
    val unlockedLocks = remember(entities) { entities.filter { it.domain == "lock" && it.state == "unlocked" } }

    val totalPending = lightsOn.size + switchesOn.size + climatesOn.size + unlockedLocks.size
    val allClear = totalPending == 0

    BoxWithConstraints(
        modifier
            .panelCard(style.background)
            .clickable(onClick = onOpenCasa)
            .padding(10.dp),
    ) {
        val wide = maxWidth >= 190.dp
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    if (allClear) Icons.Rounded.VerifiedUser else Icons.Rounded.Shield,
                    null,
                    Modifier.size(16.dp),
                    tint = if (allClear) smartGreen else Color(0xFFFFB74D),
                )
                Text(
                    "Antes de sair",
                    color = style.ink,
                    fontFamily = UrbanistFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                if (!allClear && (lightsOn.isNotEmpty() || switchesOn.isNotEmpty() || climatesOn.isNotEmpty())) {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFFEF4444).copy(alpha = 0.25f))
                            .border(0.75.dp, Color(0xFFF87171).copy(alpha = 0.7f), RoundedCornerShape(50))
                            .clickable {
                                lightsOn.forEach { vm.command("light", "turn_off", it.id) }
                                switchesOn.forEach { vm.command("switch", "turn_off", it.id) }
                                climatesOn.forEach { vm.command("climate", "turn_off", it.id) }
                                vm.notify("Desligando ${lightsOn.size + switchesOn.size + climatesOn.size} dispositivo(s)…")
                            }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(Icons.Rounded.PowerSettingsNew, null, Modifier.size(12.dp), tint = style.ink)
                        Text(
                            if (wide) "Desligar tudo" else "Off",
                            color = style.ink,
                            fontFamily = UrbanistFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (allClear) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(smartGreen.copy(alpha = 0.14f))
                        .border(0.75.dp, smartGreen.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, Modifier.size(18.dp), tint = smartGreen)
                    Text(
                        "Tudo pronto para sair",
                        color = style.ink,
                        fontFamily = UrbanistFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (lightsOn.isNotEmpty()) {
                        ChecklistChip(Icons.Rounded.Lightbulb, "${lightsOn.size} luz(es)", Color(0xFFFFAB19))
                    }
                    if (switchesOn.isNotEmpty()) {
                        ChecklistChip(Icons.Rounded.Power, "${switchesOn.size} tomada(s)", Color(0xFF60A5FA))
                    }
                    if (climatesOn.isNotEmpty()) {
                        ChecklistChip(Icons.Rounded.AcUnit, "${climatesOn.size} AC", Color(0xFF38BDF8))
                    }
                    if (unlockedLocks.isNotEmpty()) {
                        ChecklistChip(Icons.Rounded.LockOpen, "${unlockedLocks.size} porta(s)", Color(0xFFF87171))
                    }
                }
            }
        }
    }
}

@Composable
private fun ChecklistChip(icon: ImageVector, label: String, tint: Color) {
    val style = LocalCardStyle.current
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(tint.copy(alpha = 0.18f))
            .border(0.75.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, Modifier.size(13.dp), tint = tint)
        Text(label, color = style.ink, fontFamily = UrbanistFamily, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * 1-tap gate opener widget: immediately triggers the Gate API on tap, flips the card to solid white
 * with a black door-opening animation and label until the animation completes.
 */
@Composable
internal fun GateOpenerWidget(
    vm: LumiHomeViewModel,
    modifier: Modifier,
) {
    val style = LocalCardStyle.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var animating by remember { mutableStateOf(false) }
    val openProgress = remember { Animatable(0f) }

    val cardBg by animateColorAsState(
        targetValue = if (animating) Color.White else style.background,
        animationSpec = tween(durationMillis = 220),
        label = "gateCardBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (animating) Color.Black else style.ink,
        animationSpec = tween(durationMillis = 220),
        label = "gateContentColor",
    )
    val knobColor = if (animating) Color.White else style.background

    Box(
        modifier = modifier
            .panelCard(cardBg)
            .clickable(enabled = !animating) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                scope.launch {
                    animating = true
                    try {
                        val apiDeferred = async { vm.openGate() }
                        openProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing),
                        )
                        val result = apiDeferred.await()
                        result
                            .onSuccess { msg -> vm.notify(msg) }
                            .onFailure { err -> vm.notify(err.message ?: "Falha ao abrir portão") }
                        delay(1_100L)
                        openProgress.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                        )
                    } finally {
                        openProgress.snapTo(0f)
                        animating = false
                    }
                }
            }
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AnimatedDoorIcon(
                openProgress = openProgress.value,
                color = contentColor,
                knobColor = knobColor,
                modifier = Modifier.size(38.dp),
            )
            Text(
                text = "Portão",
                color = contentColor,
                fontFamily = UrbanistFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun AnimatedDoorIcon(
    openProgress: Float,
    color: Color,
    knobColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokePx = 2.4.dp.toPx()
        val frameLeft = w * 0.22f
        val frameRight = w * 0.78f
        val frameTop = h * 0.12f
        val frameBottom = h * 0.88f
        val doorW = frameRight - frameLeft
        val doorH = frameBottom - frameTop

        // Subtle interior depth behind the swinging door
        if (openProgress > 0.01f) {
            val innerPath = Path().apply {
                moveTo(frameLeft, frameTop)
                lineTo(frameRight, frameTop)
                lineTo(frameRight, frameBottom)
                lineTo(frameLeft, frameBottom)
                close()
            }
            drawPath(innerPath, color = color.copy(alpha = 0.14f * openProgress))
        }

        // Swinging door leaf hinged at left jamb
        val angleRad = (openProgress.coerceIn(0f, 1f) * 72f) * (PI / 180.0)
        val leafWidth = (doorW * cos(angleRad).toFloat()).coerceAtLeast(doorW * 0.22f)
        val perspDrop = doorH * 0.10f * sin(angleRad).toFloat()
        val leafRightX = frameLeft + leafWidth
        val leafTopY = frameTop - perspDrop * 0.25f
        val leafBottomY = frameBottom + perspDrop

        val leafPath = Path().apply {
            moveTo(frameLeft, frameTop)
            lineTo(leafRightX, leafTopY)
            lineTo(leafRightX, leafBottomY)
            lineTo(frameLeft, frameBottom)
            close()
        }
        drawPath(leafPath, color = color)

        // Door knob riding along the swinging edge
        val knobX = frameLeft + leafWidth * 0.76f
        val knobY = (leafTopY + leafBottomY) * 0.52f
        val knobRadius = (w * 0.055f).coerceAtLeast(1.8.dp.toPx())
        drawCircle(
            color = knobColor,
            radius = knobRadius,
            center = Offset(knobX, knobY),
        )

        // Outer door frame + threshold
        val framePath = Path().apply {
            moveTo(frameLeft, frameBottom)
            lineTo(frameLeft, frameTop)
            lineTo(frameRight, frameTop)
            lineTo(frameRight, frameBottom)
        }
        drawPath(
            path = framePath,
            color = color,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawLine(
            color = color,
            start = Offset(w * 0.12f, frameBottom),
            end = Offset(w * 0.88f, frameBottom),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
    }
}
