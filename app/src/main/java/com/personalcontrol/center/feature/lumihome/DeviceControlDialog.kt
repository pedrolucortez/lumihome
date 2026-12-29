package com.personalcontrol.center.feature.lumihome

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.core.design.UrbanistFamily
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private val dialogBg = Color(0xFF101918).copy(alpha = 0.96f)
private val dialogEdge = Color.White.copy(alpha = 0.22f)
private val darkKnobInk = Color(0xFF101918)
private val dialogShape = RoundedCornerShape(24.dp)

private val lightColorModeSet = setOf("hs", "rgb", "rgbw", "rgbww", "xy")

private data class QuickColorPreset(val name: String, val r: Int, val g: Int, val b: Int)

private val quickColorPresets = listOf(
    QuickColorPreset("Vermelho", 255, 59, 48),
    QuickColorPreset("Laranja", 255, 138, 0),
    QuickColorPreset("Âmbar", 255, 196, 61),
    QuickColorPreset("Verde", 48, 209, 88),
    QuickColorPreset("Ciano", 50, 215, 224),
    QuickColorPreset("Azul", 10, 132, 255),
    QuickColorPreset("Roxo", 175, 82, 222),
    QuickColorPreset("Rosa", 255, 55, 95),
)

private val kelvinPresets = listOf(
    "Quente" to 2700,
    "Suave" to 3500,
    "Neutro" to 4500,
    "Frio" to 6500,
)

/** Evita que o controle deslizante volte ao valor antigo antes de o servidor confirmar o comando. */
@Composable
private fun rememberSyncedSliderValue(
    entityId: String,
    serverValue: Float,
    dragging: Boolean,
    lastCommitAt: Long,
): MutableFloatState {
    val state = remember(entityId) { mutableFloatStateOf(serverValue) }
    var lastServer by remember(entityId) { mutableFloatStateOf(serverValue) }
    LaunchedEffect(entityId, serverValue, dragging, lastCommitAt) {
        val elapsed = SystemClock.elapsedRealtime() - lastCommitAt
        if (!dragging && (serverValue != lastServer || elapsed > 1_500L)) {
            state.floatValue = serverValue
            lastServer = serverValue
        }
    }
    return state
}

@Composable
internal fun DeviceControlDialog(
    entity: HomeEntity,
    vm: LumiHomeViewModel,
    onDismiss: () -> Unit,
) {
    val climateTargets by vm.climateTargets.collectAsStateWithLifecycle()
    val pendingTemp = climateTargets[entity.id]
    val active = entity.isActiveDevice
    val lightCaps = remember(entity) { if (entity.domain == "light") entity.lightCapabilities() else null }
    val mediaCaps = remember(entity) { if (entity.domain == "media_player") entity.mediaPlayerCapabilities() else null }
    val iconColor = when {
        !entity.available -> Color.White.copy(alpha = 0.45f)
        active && lightCaps?.displayRgb != null -> {
            val (r, g, b) = lightCaps.displayRgb
            Color(r, g, b)
        }
        active -> Color(0xFFFFAB19)
        else -> Color.White
    }
    val hasHeaderPower = entity.available && when (entity.domain) {
        "light", "climate", "fan", "switch", "humidifier" -> true
        "media_player" -> mediaCaps?.supportsPower == true
        else -> false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        DialogStyle {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                val wide = maxWidth >= 560.dp
                val containerModifier = if (wide) {
                    Modifier.widthIn(min = 480.dp, max = 640.dp).heightIn(max = maxHeight * 0.92f)
                } else {
                    Modifier.fillMaxWidth(0.96f).heightIn(max = maxHeight * 0.88f)
                }

                Column(
                    modifier = containerModifier
                        .clip(dialogShape)
                        .background(dialogBg)
                        .border(1.dp, dialogEdge, dialogShape)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(CircleShape)
                                .background(iconColor.copy(alpha = if (active) 0.22f else 0.12f))
                                .border(1.dp, iconColor.copy(alpha = 0.4f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(deviceIconForEntity(entity), null, Modifier.size(22.dp), tint = iconColor)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                entity.name,
                                fontFamily = UrbanistFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            LumiLabel(entity.deviceStatusSummary(pendingTemp), 12, LumiMuted)
                        }
                        if (hasHeaderPower) {
                            Box(
                                modifier = Modifier.size(40.dp).clip(CircleShape)
                                    .background(if (active) Color(0xFFFFAB19) else Color.White.copy(alpha = 0.12f))
                                    .clickable {
                                        if (entity.domain == "media_player") {
                                            vm.command("media_player", if (entity.state == "off" || entity.state == "standby") "turn_on" else "turn_off", entity.id)
                                        } else {
                                            vm.toggle(entity)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.PowerSettingsNew,
                                    "Alternar energia",
                                    Modifier.size(20.dp),
                                    tint = if (active) darkKnobInk else Color.White,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier.size(38.dp).clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.1f))
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Close, "Fechar", Modifier.size(20.dp), tint = Color.White)
                        }
                    }

                    // Body
                    Column(
                        modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (!entity.available) {
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                    .background(LumiError.copy(alpha = 0.15f))
                                    .border(1.dp, LumiError.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Rounded.WifiOff, null, Modifier.size(20.dp), tint = LumiError)
                                LumiLabel("Dispositivo indisponível no momento.", 13, LumiError, true)
                            }
                        } else {
                            when (entity.domain) {
                                "light" -> LightControlPanel(entity, lightCaps ?: entity.lightCapabilities(), vm, wide)
                                "climate" -> ClimateControlPanel(entity, entity.climateCapabilities(), vm, wide)
                                "fan" -> FanControlPanel(entity, entity.fanCapabilities(), vm)
                                "cover" -> CoverControlPanel(entity, entity.coverCapabilities(), vm)
                                "media_player" -> MediaPlayerControlPanel(entity, mediaCaps ?: entity.mediaPlayerCapabilities(), vm)
                                "switch" -> SwitchControlPanel(entity, entity.switchMetrics(), vm)
                                "lock" -> LockControlPanel(entity, vm)
                                "humidifier" -> HumidifierControlPanel(entity, entity.humidifierCapabilities(), vm)
                                "vacuum" -> VacuumControlPanel(entity, entity.vacuumCapabilities(), vm)
                                else -> SwitchControlPanel(entity, SwitchMetrics(null, null, null, false), vm)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun deviceIconForEntity(entity: HomeEntity): ImageVector = when (entity.domain) {
    "light" -> Icons.Rounded.Lightbulb
    "switch" -> if (entity.switchMetrics().isOutlet) Icons.Rounded.Outlet else Icons.Rounded.Power
    "fan" -> Icons.Rounded.Air
    "climate" -> Icons.Rounded.Thermostat
    "cover" -> Icons.Rounded.Blinds
    "media_player" -> Icons.Rounded.Speaker
    "lock" -> if (entity.state in setOf("unlocked", "unlocking")) Icons.Rounded.LockOpen else Icons.Rounded.Lock
    "humidifier" -> Icons.Rounded.WaterDrop
    "vacuum" -> Icons.Rounded.CleaningServices
    else -> Icons.Rounded.Devices
}

// ---------------------------------------------------------------------------
// Shared Tuya-style Controls
// ---------------------------------------------------------------------------

@Composable
private fun SectionTitle(text: String) {
    LumiLabel(text, 12, LumiMuted, bold = true)
}

@Composable
private fun SegmentedTabs(tabs: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        tabs.forEach { tab ->
            val isSelected = tab == selected
            Box(
                modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(50))
                    .background(if (isSelected) Color.White else Color.Transparent)
                    .clickable { onSelect(tab) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    tab,
                    fontFamily = UrbanistFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSelected) darkKnobInk else Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun LumiGradientSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    brush: Brush,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
    label: String,
    valueText: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val currentRange by rememberUpdatedState(valueRange)
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LumiLabel(label, 12, LumiMuted, bold = true)
            LumiLabel(valueText, 13, Color.White, bold = true)
        }
        val a11yModifier = Modifier.semantics {
            contentDescription = label
            progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(valueRange), valueRange)
            if (enabled) {
                setProgress { target ->
                    val clamped = target.coerceIn(valueRange)
                    currentOnChange(clamped)
                    currentOnFinished(clamped)
                    true
                }
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .then(a11yModifier)
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    fun valueAt(x: Float): Float {
                        val pad = 16.dp.toPx()
                        val trackW = (size.width - pad * 2f).coerceAtLeast(1f)
                        val frac = ((x - pad) / trackW).coerceIn(0f, 1f)
                        return currentRange.start + frac * (currentRange.endInclusive - currentRange.start)
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        var latest = valueAt(down.position.x)
                        currentOnChange(latest)
                        drag(down.id) { change ->
                            change.consume()
                            latest = valueAt(change.position.x)
                            currentOnChange(latest)
                        }
                        currentOnFinished(latest)
                    }
                },
        ) {
            val h = size.height
            val w = size.width
            val corner = CornerRadius(h / 2f, h / 2f)
            val pad = 16.dp.toPx()
            val thumbX = pad + fraction * (w - pad * 2f).coerceAtLeast(0f)

            drawRoundRect(brush = brush, size = Size(w, h), cornerRadius = corner, alpha = if (enabled) 1f else 0.4f)
            if (thumbX < w) {
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.52f),
                    topLeft = Offset(thumbX, 0f),
                    size = Size((w - thumbX).coerceAtLeast(0f), h),
                    cornerRadius = corner,
                )
            }
            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                size = Size(w, h),
                cornerRadius = corner,
                style = Stroke(width = 1.dp.toPx()),
            )
            // Thumb
            drawCircle(Color.Black.copy(alpha = 0.35f), radius = 12.5.dp.toPx(), center = Offset(thumbX, h / 2f))
            drawCircle(Color.White, radius = 11.dp.toPx(), center = Offset(thumbX, h / 2f))
            drawCircle(darkKnobInk, radius = 5.dp.toPx(), center = Offset(thumbX, h / 2f))
        }
    }
}

@Composable
internal fun HsvColorWheel(
    hue: Float,
    saturation: Float,
    onColorChange: (Float, Float) -> Unit,
    onColorCommit: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnChange by rememberUpdatedState(onColorChange)
    val currentOnCommit by rememberUpdatedState(onColorCommit)
    val sweepColors = remember {
        listOf(
            Color(0xFFFF0000),
            Color(0xFFFFFF00),
            Color(0xFF00FF00),
            Color(0xFF00FFFF),
            Color(0xFF0000FF),
            Color(0xFFFF00FF),
            Color(0xFFFF0000),
        )
    }

    Canvas(
        modifier = modifier
            .aspectRatio(1f)
            .pointerInput(Unit) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = (minOf(size.width, size.height) / 2f - 6.dp.toPx()).coerceAtLeast(1f)
                fun hsAt(pos: Offset): Pair<Float, Float> {
                    val dx = pos.x - center.x
                    val dy = pos.y - center.y
                    val angle = ((atan2(dy, dx) * 180.0 / PI).toFloat() + 360f) % 360f
                    val dist = (hypot(dx, dy) / radius * 100f).coerceIn(0f, 100f)
                    return angle to dist
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val dx = down.position.x - center.x
                    val dy = down.position.y - center.y
                    if (hypot(dx, dy) > radius + 16.dp.toPx()) return@awaitEachGesture
                    down.consume()
                    var latest = hsAt(down.position)
                    currentOnChange(latest.first, latest.second)
                    drag(down.id) { change ->
                        change.consume()
                        latest = hsAt(change.position)
                        currentOnChange(latest.first, latest.second)
                    }
                    currentOnCommit(latest.first, latest.second)
                }
            },
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = (minOf(size.width, size.height) / 2f - 6.dp.toPx()).coerceAtLeast(1f)

        drawCircle(brush = Brush.sweepGradient(sweepColors, center), radius = radius, center = center)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, Color.Transparent),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.35f),
            radius = radius,
            center = center,
            style = Stroke(width = 1.5.dp.toPx()),
        )

        val rad = hue * PI / 180.0
        val dist = (saturation.coerceIn(0f, 100f) / 100f) * radius
        val marker = Offset(center.x + (cos(rad) * dist).toFloat(), center.y + (sin(rad) * dist).toFloat())
        val (r, g, b) = hsvToRgb(hue, saturation)
        drawCircle(Color.Black.copy(alpha = 0.45f), radius = 12.5.dp.toPx(), center = marker)
        drawCircle(Color.White, radius = 10.5.dp.toPx(), center = marker)
        drawCircle(Color(r, g, b), radius = 7.5.dp.toPx(), center = marker)
    }
}

// ---------------------------------------------------------------------------
// Light Panel
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LightControlPanel(
    entity: HomeEntity,
    caps: LightCapabilities,
    vm: LumiHomeViewModel,
    wide: Boolean,
) {
    val isOnOffOnly = !caps.supportsBrightness && !caps.supportsColor && !caps.supportsColorTemp && caps.effects.isEmpty()
    if (isOnOffOnly) {
        HeroPowerToggle(entity.on, if (entity.on) "Ligada" else "Desligada", Icons.Rounded.Lightbulb) {
            vm.toggle(entity)
        }
        return
    }

    val tabs = remember(caps.supportsColorTemp, caps.supportsWhiteMode, caps.supportsColor, caps.supportsBrightness, caps.effects) {
        buildList {
            if (caps.supportsColorTemp || caps.supportsWhiteMode || (!caps.supportsColor && caps.supportsBrightness)) add("Branco")
            if (caps.supportsColor) add("Cor")
            if (caps.effects.isNotEmpty()) add("Cenas")
        }.ifEmpty { listOf("Branco") }
    }
    var selectedTab by remember(entity.id) {
        val initial = when {
            !caps.activeEffect.isNullOrBlank() && caps.activeEffect.lowercase() != "none" && "Cenas" in tabs -> "Cenas"
            caps.colorMode != null && caps.colorMode in lightColorModeSet && "Cor" in tabs -> "Cor"
            else -> tabs.first()
        }
        mutableStateOf(initial)
    }

    if (tabs.size > 1) {
        SegmentedTabs(tabs, selectedTab) { selectedTab = it }
    }

    var brightnessDragging by remember(entity.id) { mutableStateOf(false) }
    var brightnessCommitAt by remember(entity.id) { mutableLongStateOf(0L) }
    val brightnessState = rememberSyncedSliderValue(
        entity.id,
        (caps.brightnessPct ?: 100).coerceIn(1, 100).toFloat(),
        brightnessDragging,
        brightnessCommitAt,
    )

    var kelvinDragging by remember(entity.id) { mutableStateOf(false) }
    var kelvinCommitAt by remember(entity.id) { mutableLongStateOf(0L) }
    val defaultKelvin = (caps.kelvin ?: ((caps.minKelvin + caps.maxKelvin) / 2)).coerceIn(caps.minKelvin, caps.maxKelvin)
    val kelvinState = rememberSyncedSliderValue(
        entity.id,
        defaultKelvin.toFloat(),
        kelvinDragging,
        kelvinCommitAt,
    )

    var colorDragging by remember(entity.id) { mutableStateOf(false) }
    var colorCommitAt by remember(entity.id) { mutableLongStateOf(0L) }
    var hue by remember(entity.id) { mutableFloatStateOf(caps.hsColor?.first ?: 35f) }
    var sat by remember(entity.id) { mutableFloatStateOf(caps.hsColor?.second ?: 85f) }
    LaunchedEffect(entity.id, caps.hsColor, colorDragging, colorCommitAt) {
        val serverHs = caps.hsColor ?: return@LaunchedEffect
        if (!colorDragging && SystemClock.elapsedRealtime() - colorCommitAt > 1_500L) {
            hue = serverHs.first
            sat = serverHs.second
        }
    }

    val brightnessSlider: @Composable () -> Unit = {
        LumiGradientSlider(
            value = brightnessState.floatValue,
            valueRange = 1f..100f,
            brush = Brush.horizontalGradient(listOf(Color(0xFF2B2E33), Color(0xFFFFD27D), Color.White)),
            onValueChange = {
                brightnessDragging = true
                brightnessState.floatValue = it
                vm.commandDebounced("light_bri:${entity.id}", "light", "turn_on", entity.id, lightBrightnessPayload(it.roundToInt()))
            },
            onValueChangeFinished = {
                brightnessDragging = false
                brightnessCommitAt = SystemClock.elapsedRealtime()
                brightnessState.floatValue = it
                vm.commandDebounced("light_bri:${entity.id}", "light", "turn_on", entity.id, lightBrightnessPayload(it.roundToInt()), delayMs = 0L)
            },
            label = "Luminosidade",
            valueText = "${brightnessState.floatValue.roundToInt()}%",
        )
    }

    when (selectedTab) {
        "Branco" -> {
            if (caps.supportsBrightness) brightnessSlider()
            if (caps.supportsColorTemp && caps.maxKelvin > caps.minKelvin) {
                val currentK = kelvinState.floatValue.roundToInt().coerceIn(caps.minKelvin, caps.maxKelvin)
                LumiGradientSlider(
                    value = kelvinState.floatValue,
                    valueRange = caps.minKelvin.toFloat()..caps.maxKelvin.toFloat(),
                    brush = Brush.horizontalGradient(listOf(Color(0xFFFF9E3D), Color(0xFFFFF6E5), Color(0xFFB8D8FF))),
                    onValueChange = {
                        kelvinDragging = true
                        kelvinState.floatValue = it
                        vm.commandDebounced("light_ct:${entity.id}", "light", "turn_on", entity.id, lightColorTempPayload(it.roundToInt()))
                    },
                    onValueChangeFinished = {
                        kelvinDragging = false
                        kelvinCommitAt = SystemClock.elapsedRealtime()
                        kelvinState.floatValue = it
                        vm.commandDebounced("light_ct:${entity.id}", "light", "turn_on", entity.id, lightColorTempPayload(it.roundToInt()), delayMs = 0L)
                    },
                    label = "Temperatura de cor",
                    valueText = "${currentK}K · ${kelvinLabel(currentK)}",
                )
                val presets = remember(caps.minKelvin, caps.maxKelvin) {
                    val inRange = kelvinPresets.filter { it.second in caps.minKelvin..caps.maxKelvin }
                    if (inRange.size >= 2) inRange
                    else kelvinPresets.map { it.first to it.second.coerceIn(caps.minKelvin, caps.maxKelvin) }.distinctBy { it.second }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    presets.forEach { (name, k) ->
                        val activePreset = kotlin.math.abs(currentK - k) <= 180
                        LumiChip("$name · ${k}K", selected = activePreset) {
                            kelvinCommitAt = SystemClock.elapsedRealtime()
                            kelvinState.floatValue = k.toFloat()
                            vm.command("light", "turn_on", entity.id, lightColorTempPayload(k))
                        }
                    }
                }
            } else if (caps.supportsWhiteMode) {
                LumiChip("Voltar para branco", selected = caps.colorMode == "white", icon = Icons.Rounded.WbSunny) {
                    vm.command("light", "turn_on", entity.id, buildJsonObject {
                        put("white", true)
                    })
                }
            }
        }
        "Cor" -> {
            val (pr, pg, pb) = hsvToRgb(hue, sat)
            val previewColor = Color(pr, pg, pb)
            val wheelContent: @Composable () -> Unit = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HsvColorWheel(
                        hue = hue,
                        saturation = sat,
                        onColorChange = { h, s ->
                            colorDragging = true
                            hue = h
                            sat = s
                            vm.commandDebounced("light_color:${entity.id}", "light", "turn_on", entity.id, lightColorPayload(h, s, caps.preferHsCommand))
                        },
                        onColorCommit = { h, s ->
                            colorDragging = false
                            colorCommitAt = SystemClock.elapsedRealtime()
                            hue = h
                            sat = s
                            vm.commandDebounced("light_color:${entity.id}", "light", "turn_on", entity.id, lightColorPayload(h, s, caps.preferHsCommand), delayMs = 0L)
                        },
                        modifier = Modifier.size(if (wide) 172.dp else 200.dp),
                    )
                    Row(
                        modifier = Modifier.clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.1f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.size(12.dp).clip(CircleShape).background(previewColor).border(1.dp, Color.White, CircleShape))
                        LumiLabel("H ${hue.roundToInt()}° · S ${sat.roundToInt()}%", 11, Color.White)
                    }
                }
            }
            val presetsAndBrightness: @Composable (Modifier) -> Unit = { mod ->
                Column(mod, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionTitle("Cores rápidas")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        quickColorPresets.forEach { preset ->
                            val swatch = Color(preset.r, preset.g, preset.b)
                            val (ph, ps) = rgbToHs(preset.r, preset.g, preset.b)
                            val isSelected = kotlin.math.abs(hue - ph) < 12f && kotlin.math.abs(sat - ps) < 18f
                            Box(
                                modifier = Modifier.size(34.dp).clip(CircleShape)
                                    .background(swatch)
                                    .border(if (isSelected) 2.5.dp else 1.dp, if (isSelected) Color.White else Color.White.copy(alpha = 0.35f), CircleShape)
                                    .clickable {
                                        colorCommitAt = SystemClock.elapsedRealtime()
                                        hue = ph
                                        sat = ps
                                        vm.command("light", "turn_on", entity.id, lightColorPayload(ph, ps, caps.preferHsCommand))
                                    },
                            )
                        }
                    }
                    if (caps.supportsBrightness) brightnessSlider()
                }
            }
            if (wide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    wheelContent()
                    presetsAndBrightness(Modifier.weight(1f))
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    wheelContent()
                    presetsAndBrightness(Modifier.fillMaxWidth())
                }
            }
        }
        "Cenas" -> {
            SectionTitle("Efeitos e cenas")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                caps.effects.forEach { effect ->
                    LumiChip(effect, selected = caps.activeEffect == effect, icon = Icons.Rounded.AutoAwesome) {
                        vm.command("light", "turn_on", entity.id, lightEffectPayload(effect))
                    }
                }
            }
            if (caps.supportsBrightness) brightnessSlider()
        }
    }
}

// ---------------------------------------------------------------------------
// Climate Panel
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClimateControlPanel(
    entity: HomeEntity,
    caps: ClimateCapabilities,
    vm: LumiHomeViewModel,
    wide: Boolean,
) {
    val dialSection: @Composable (Modifier) -> Unit = { mod ->
        Column(mod, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                CircleActionButton(Icons.Rounded.Remove, "Diminuir temperatura", entity.climateOn) {
                    vm.adjustTemperature(entity, -1)
                }
                ClimateDial(
                    device = entity,
                    ambient = caps.ambientTemp,
                    vm = vm,
                    modifier = Modifier.weight(1f).height(132.dp),
                    allowTapOnArc = true,
                )
                CircleActionButton(Icons.Rounded.Add, "Aumentar temperatura", entity.climateOn) {
                    vm.adjustTemperature(entity, 1)
                }
            }
            caps.hvacAction?.takeIf { it.lowercase() != "off" }?.let { action ->
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.1f))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(hvacActionIcon(action), null, Modifier.size(14.dp), tint = Color(0xFFFFAB19))
                    LumiLabel(hvacActionLabel(action), 12, Color.White, true)
                }
            }
        }
    }

    val modes = remember(caps.hvacModes) { caps.hvacModes.filterNot { it.lowercase() == "off" } }
    val showPresets = caps.presetModes.size > 1 || (caps.presetModes.size == 1 && caps.presetModes.first().lowercase() != "none")
    val hasControls = modes.isNotEmpty() || caps.fanModes.isNotEmpty() || caps.swingModes.isNotEmpty() || showPresets

    val controlsSection: @Composable (Modifier) -> Unit = { mod ->
        Column(mod, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (modes.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionTitle("Modo de operação")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        modes.forEach { mode ->
                            LumiChip(hvacModeLabel(mode), selected = entity.state == mode, icon = hvacModeIcon(mode)) {
                                vm.command("climate", "set_hvac_mode", entity.id, buildJsonObject { put("hvac_mode", mode) })
                            }
                        }
                    }
                }
            }
            if (caps.fanModes.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionTitle("Ventilação")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        caps.fanModes.forEach { mode ->
                            LumiChip(fanModeLabel(mode), selected = caps.fanMode == mode, icon = Icons.Rounded.Air) {
                                vm.command("climate", "set_fan_mode", entity.id, buildJsonObject { put("fan_mode", mode) })
                            }
                        }
                    }
                }
            }
            if (caps.swingModes.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionTitle("Oscilação / Aletas")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        caps.swingModes.forEach { mode ->
                            LumiChip(swingModeLabel(mode), selected = caps.swingMode == mode, icon = Icons.Rounded.SwapVert) {
                                vm.command("climate", "set_swing_mode", entity.id, buildJsonObject { put("swing_mode", mode) })
                            }
                        }
                    }
                }
            }
            if (showPresets) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionTitle("Predefinições")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        caps.presetModes.forEach { preset ->
                            LumiChip(presetModeLabel(preset), selected = caps.presetMode == preset) {
                                vm.command("climate", "set_preset_mode", entity.id, buildJsonObject { put("preset_mode", preset) })
                            }
                        }
                    }
                }
            }
        }
    }

    if (wide && hasControls) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.Top,
        ) {
            dialSection(Modifier.weight(1.05f))
            controlsSection(Modifier.weight(1f))
        }
    } else {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            dialSection(Modifier.fillMaxWidth())
            if (hasControls) controlsSection(Modifier.fillMaxWidth())
        }
    }
}

private fun hvacModeIcon(mode: String): ImageVector = when (mode.lowercase()) {
    "cool" -> Icons.Rounded.AcUnit
    "heat" -> Icons.Rounded.LocalFireDepartment
    "auto", "heat_cool" -> Icons.Rounded.AutoMode
    "dry" -> Icons.Rounded.WaterDrop
    "fan_only", "wind" -> Icons.Rounded.Air
    else -> Icons.Rounded.Thermostat
}

private fun hvacActionIcon(action: String): ImageVector = when (action.lowercase()) {
    "cooling" -> Icons.Rounded.AcUnit
    "heating" -> Icons.Rounded.LocalFireDepartment
    "drying" -> Icons.Rounded.WaterDrop
    "fan" -> Icons.Rounded.Air
    else -> Icons.Rounded.Thermostat
}

@Composable
private fun CircleActionButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(40.dp).clip(CircleShape)
            .background(Color.White.copy(alpha = if (enabled) 0.14f else 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, Modifier.size(22.dp), tint = Color.White.copy(alpha = if (enabled) 1f else 0.35f))
    }
}

// ---------------------------------------------------------------------------
// Fan Panel
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FanControlPanel(entity: HomeEntity, caps: FanCapabilities, vm: LumiHomeViewModel) {
    if (!caps.supportsSpeed && !caps.supportsOscillate && !caps.supportsDirection && caps.presetModes.isEmpty()) {
        HeroPowerToggle(entity.on, if (entity.on) "Ligado" else "Desligado", Icons.Rounded.Air) { vm.toggle(entity) }
        return
    }
    if (caps.supportsSpeed) {
        var dragging by remember(entity.id) { mutableStateOf(false) }
        var commitAt by remember(entity.id) { mutableLongStateOf(0L) }
        val speedState = rememberSyncedSliderValue(entity.id, (caps.percentage ?: 0).toFloat(), dragging, commitAt)
        LumiGradientSlider(
            value = speedState.floatValue,
            valueRange = 0f..100f,
            brush = Brush.horizontalGradient(listOf(Color(0xFF1F4E5F), Color(0xFF4CC9B0), Color(0xFF8EF0D8))),
            onValueChange = {
                dragging = true
                speedState.floatValue = it
                vm.commandDebounced("fan_pct:${entity.id}", "fan", "set_percentage", entity.id, buildJsonObject {
                    put("percentage", it.roundToInt())
                })
            },
            onValueChangeFinished = {
                dragging = false
                commitAt = SystemClock.elapsedRealtime()
                speedState.floatValue = it
                vm.commandDebounced("fan_pct:${entity.id}", "fan", "set_percentage", entity.id, buildJsonObject {
                    put("percentage", it.roundToInt())
                }, delayMs = 0L)
            },
            label = "Velocidade",
            valueText = "${speedState.floatValue.roundToInt()}%",
        )
        val presets = remember(caps.percentageStep) {
            if (caps.percentageStep >= 15f) {
                val count = (100f / caps.percentageStep).roundToInt().coerceIn(2, 6)
                (1..count).map { (it * 100f / count).roundToInt() }
            } else {
                listOf(25, 50, 75, 100)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { pct ->
                LumiChip("$pct%", selected = kotlin.math.abs(speedState.floatValue - pct) <= 6f) {
                    commitAt = SystemClock.elapsedRealtime()
                    speedState.floatValue = pct.toFloat()
                    vm.command("fan", "set_percentage", entity.id, buildJsonObject { put("percentage", pct) })
                }
            }
        }
    }
    if (caps.supportsOscillate || caps.supportsDirection) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (caps.supportsOscillate) {
                val oscillating = caps.oscillating == true
                LumiChip(if (oscillating) "Oscilando" else "Oscilar", selected = oscillating, icon = Icons.Rounded.SwapHoriz) {
                    vm.command("fan", "oscillate", entity.id, buildJsonObject { put("oscillating", !oscillating) })
                }
            }
            if (caps.supportsDirection) {
                LumiChip("Ventilar", selected = caps.direction == "forward") {
                    vm.command("fan", "set_direction", entity.id, buildJsonObject { put("direction", "forward") })
                }
                LumiChip("Exaustão", selected = caps.direction == "reverse") {
                    vm.command("fan", "set_direction", entity.id, buildJsonObject { put("direction", "reverse") })
                }
            }
        }
    }
    if (caps.presetModes.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionTitle("Modos")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                caps.presetModes.forEach { preset ->
                    LumiChip(presetModeLabel(preset), selected = caps.presetMode == preset) {
                        vm.command("fan", "set_preset_mode", entity.id, buildJsonObject { put("preset_mode", preset) })
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Cover Panel
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoverControlPanel(entity: HomeEntity, caps: CoverCapabilities, vm: LumiHomeViewModel) {
    val openFraction = when {
        caps.position != null -> (caps.position / 100f).coerceIn(0f, 1f)
        entity.state in setOf("open", "opening") -> 1f
        else -> 0f
    }
    // Preview visual da cortina / persiana
    Box(
        modifier = Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1F313D))
            .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(14.dp)),
    ) {
        val closedFraction = (1f - openFraction).coerceIn(0.08f, 1f)
        Box(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(closedFraction)
                .background(Color(0xFFDDE3E8).copy(alpha = 0.85f)),
        )
        LumiLabel(
            coverStateLabel(entity.state, caps.position),
            12,
            if (closedFraction > 0.55f) darkKnobInk else Color.White,
            bold = true,
            modifier = Modifier.align(Alignment.Center),
        )
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CoverActionButton("Abrir", Icons.Rounded.KeyboardArrowUp, Modifier.weight(1f)) {
            vm.command("cover", "open_cover", entity.id)
        }
        if (caps.supportsStop) {
            CoverActionButton("Parar", Icons.Rounded.Stop, Modifier.weight(1f)) {
                vm.command("cover", "stop_cover", entity.id)
            }
        }
        CoverActionButton("Fechar", Icons.Rounded.KeyboardArrowDown, Modifier.weight(1f)) {
            vm.command("cover", "close_cover", entity.id)
        }
    }

    if (caps.supportsPosition) {
        var dragging by remember(entity.id) { mutableStateOf(false) }
        var commitAt by remember(entity.id) { mutableLongStateOf(0L) }
        val posState = rememberSyncedSliderValue(entity.id, (caps.position ?: (openFraction * 100f).roundToInt()).toFloat(), dragging, commitAt)
        LumiGradientSlider(
            value = posState.floatValue,
            valueRange = 0f..100f,
            brush = Brush.horizontalGradient(listOf(Color(0xFF2B3A42), Color(0xFF6BA6FF), Color(0xFFE0ECFF))),
            onValueChange = {
                dragging = true
                posState.floatValue = it
            },
            onValueChangeFinished = {
                dragging = false
                commitAt = SystemClock.elapsedRealtime()
                posState.floatValue = it
                vm.command("cover", "set_cover_position", entity.id, buildJsonObject { put("position", it.roundToInt()) })
            },
            label = "Posição",
            valueText = "${posState.floatValue.roundToInt()}% aberta",
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 25, 50, 75, 100).forEach { pct ->
                LumiChip("$pct%", selected = kotlin.math.abs(posState.floatValue - pct) <= 5f) {
                    commitAt = SystemClock.elapsedRealtime()
                    posState.floatValue = pct.toFloat()
                    vm.command("cover", "set_cover_position", entity.id, buildJsonObject { put("position", pct) })
                }
            }
        }
    }

    if (caps.supportsTilt) {
        var dragging by remember(entity.id) { mutableStateOf(false) }
        var commitAt by remember(entity.id) { mutableLongStateOf(0L) }
        val tiltState = rememberSyncedSliderValue(entity.id, (caps.tiltPosition ?: 0).toFloat(), dragging, commitAt)
        LumiGradientSlider(
            value = tiltState.floatValue,
            valueRange = 0f..100f,
            brush = Brush.horizontalGradient(listOf(Color(0xFF3A3F47), Color(0xFFFFAB19))),
            onValueChange = {
                dragging = true
                tiltState.floatValue = it
            },
            onValueChangeFinished = {
                dragging = false
                commitAt = SystemClock.elapsedRealtime()
                tiltState.floatValue = it
                vm.command("cover", "set_cover_tilt_position", entity.id, buildJsonObject { put("tilt_position", it.roundToInt()) })
            },
            label = "Inclinação",
            valueText = "${tiltState.floatValue.roundToInt()}%",
        )
    }
}

@Composable
private fun CoverActionButton(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.1f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, label, Modifier.size(24.dp), tint = Color.White)
        LumiLabel(label, 12, Color.White, true)
    }
}

// ---------------------------------------------------------------------------
// Media Player Panel
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MediaPlayerControlPanel(entity: HomeEntity, caps: MediaPlayerCapabilities, vm: LumiHomeViewModel) {
    if (!caps.mediaTitle.isNullOrBlank() || !caps.mediaArtist.isNullOrBlank() || !caps.appName.isNullOrBlank()) {
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                caps.mediaTitle ?: caps.appName ?: "Reproduzindo",
                fontFamily = UrbanistFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            listOfNotNull(caps.mediaArtist, caps.appName?.takeIf { caps.mediaTitle != null })
                .joinToString(" · ")
                .takeIf(String::isNotBlank)
                ?.let { LumiLabel(it, 12, LumiMuted) }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (caps.supportsTracks) {
            CircleActionButton(Icons.Rounded.SkipPrevious, "Anterior", true) {
                vm.command("media_player", "media_previous_track", entity.id)
            }
        }
        Box(
            modifier = Modifier.size(58.dp).clip(CircleShape)
                .background(Color.White)
                .clickable { vm.command("media_player", "media_play_pause", entity.id) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (entity.state == "playing") Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                if (entity.state == "playing") "Pausar" else "Tocar",
                Modifier.size(30.dp),
                tint = darkKnobInk,
            )
        }
        if (caps.supportsTracks) {
            CircleActionButton(Icons.Rounded.SkipNext, "Próxima", true) {
                vm.command("media_player", "media_next_track", entity.id)
            }
        }
    }

    if (caps.supportsVolumeSet) {
        var dragging by remember(entity.id) { mutableStateOf(false) }
        var commitAt by remember(entity.id) { mutableLongStateOf(0L) }
        val volState = rememberSyncedSliderValue(entity.id, (caps.volumePct ?: 50).toFloat(), dragging, commitAt)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (caps.supportsMute) {
                val muted = caps.muted == true
                CircleActionButton(if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp, "Silenciar", true) {
                    vm.command("media_player", "volume_mute", entity.id, buildJsonObject { put("is_volume_muted", !muted) })
                }
            }
            LumiGradientSlider(
                value = volState.floatValue,
                valueRange = 0f..100f,
                brush = Brush.horizontalGradient(listOf(Color(0xFF2459A6), Color(0xFFADC6FF))),
                onValueChange = {
                    dragging = true
                    volState.floatValue = it
                    vm.commandDebounced("media_vol:${entity.id}", "media_player", "volume_set", entity.id, buildJsonObject {
                        put("volume_level", it / 100f)
                    })
                },
                onValueChangeFinished = {
                    dragging = false
                    commitAt = SystemClock.elapsedRealtime()
                    volState.floatValue = it
                    vm.commandDebounced("media_vol:${entity.id}", "media_player", "volume_set", entity.id, buildJsonObject {
                        put("volume_level", it / 100f)
                    }, delayMs = 0L)
                },
                label = "Volume",
                valueText = "${volState.floatValue.roundToInt()}%",
                modifier = Modifier.weight(1f),
            )
        }
    } else if (caps.supportsVolumeStep) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            if (caps.supportsMute) {
                val muted = caps.muted == true
                LumiChip(if (muted) "Com som" else "Mudo", selected = muted, icon = if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp) {
                    vm.command("media_player", "volume_mute", entity.id, buildJsonObject { put("is_volume_muted", !muted) })
                }
            }
            LumiChip("Vol −", icon = Icons.Rounded.VolumeDown) { vm.command("media_player", "volume_down", entity.id) }
            LumiChip("Vol +", icon = Icons.Rounded.VolumeUp) { vm.command("media_player", "volume_up", entity.id) }
        }
    }

    if (caps.sourceList.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionTitle("Entrada")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                caps.sourceList.forEach { src ->
                    LumiChip(src, selected = caps.source == src) {
                        vm.command("media_player", "select_source", entity.id, buildJsonObject { put("source", src) })
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Switch, Lock, Humidifier & Vacuum Panels
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SwitchControlPanel(entity: HomeEntity, metrics: SwitchMetrics, vm: LumiHomeViewModel) {
    HeroPowerToggle(
        active = entity.on,
        label = if (entity.on) "Ligado" else "Desligado",
        icon = if (metrics.isOutlet) Icons.Rounded.Outlet else Icons.Rounded.PowerSettingsNew,
    ) { vm.toggle(entity) }

    val localeBr = remember { Locale.forLanguageTag("pt-BR") }
    val pills = buildList {
        metrics.powerWatts?.let { add("Potência" to "${String.format(localeBr, "%.1f", it)} W") }
        metrics.voltage?.let { add("Tensão" to "${String.format(localeBr, "%.0f", it)} V") }
        metrics.todayKwh?.let { add("Hoje" to "${String.format(localeBr, "%.2f", it)} kWh") }
    }
    if (pills.isNotEmpty()) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            pills.forEach { (title, value) ->
                Column(
                    modifier = Modifier.clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    LumiLabel(title, 11, LumiMuted)
                    LumiLabel(value, 14, Color.White, true)
                }
            }
        }
    }
}

@Composable
private fun LockControlPanel(entity: HomeEntity, vm: LumiHomeViewModel) {
    val unlocked = entity.state in setOf("unlocked", "unlocking")
    HeroPowerToggle(
        active = unlocked,
        label = lockStateLabel(entity.state),
        icon = if (unlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
        actionLabel = if (unlocked) "Trancar" else "Destrancar",
    ) {
        vm.command("lock", if (unlocked) "lock" else "unlock", entity.id)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HumidifierControlPanel(entity: HomeEntity, caps: HumidifierCapabilities, vm: LumiHomeViewModel) {
    caps.currentHumidity?.let { current ->
        Row(
            modifier = Modifier.clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.08f))
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.WaterDrop, null, Modifier.size(14.dp), tint = Color(0xFF6BA6FF))
            LumiLabel("Umidade atual: $current%", 12, Color.White, true)
        }
    }
    var dragging by remember(entity.id) { mutableStateOf(false) }
    var commitAt by remember(entity.id) { mutableLongStateOf(0L) }
    val defaultHum = (caps.humidity ?: ((caps.minHumidity + caps.maxHumidity) / 2)).coerceIn(caps.minHumidity, caps.maxHumidity)
    val humState = rememberSyncedSliderValue(entity.id, defaultHum.toFloat(), dragging, commitAt)
    LumiGradientSlider(
        value = humState.floatValue,
        valueRange = caps.minHumidity.toFloat()..caps.maxHumidity.toFloat(),
        brush = Brush.horizontalGradient(listOf(Color(0xFF1F4E96), Color(0xFF4CC9B0))),
        onValueChange = {
            dragging = true
            humState.floatValue = it
        },
        onValueChangeFinished = {
            dragging = false
            commitAt = SystemClock.elapsedRealtime()
            humState.floatValue = it
            vm.command("humidifier", "set_humidity", entity.id, buildJsonObject { put("humidity", it.roundToInt()) })
        },
        label = "Umidade alvo",
        valueText = "${humState.floatValue.roundToInt()}%",
    )
    if (caps.modes.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionTitle("Modo")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                caps.modes.forEach { mode ->
                    LumiChip(presetModeLabel(mode), selected = caps.mode == mode) {
                        vm.command("humidifier", "set_mode", entity.id, buildJsonObject { put("mode", mode) })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VacuumControlPanel(entity: HomeEntity, caps: VacuumCapabilities, vm: LumiHomeViewModel) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LumiLabel(vacuumStateLabel(entity.state), 15, Color.White, true, Modifier.weight(1f))
        caps.battery?.let { battery ->
            Row(
                modifier = Modifier.clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.1f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.BatteryStd, null, Modifier.size(14.dp), tint = if (battery <= 20) LumiError else LumiGood)
                LumiLabel("$battery%", 12, Color.White, true)
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LumiChip("Limpar", selected = entity.state == "cleaning", icon = Icons.Rounded.PlayArrow) {
            vm.command("vacuum", "start", entity.id)
        }
        LumiChip("Pausar", selected = entity.state == "paused", icon = Icons.Rounded.Pause) {
            vm.command("vacuum", "pause", entity.id)
        }
        LumiChip("Base", selected = entity.state in setOf("docked", "returning"), icon = Icons.Rounded.Home) {
            vm.command("vacuum", "return_to_base", entity.id)
        }
        LumiChip("Localizar", icon = Icons.Rounded.MyLocation) {
            vm.command("vacuum", "locate", entity.id)
        }
    }
    if (caps.fanSpeeds.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionTitle("Sucção")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                caps.fanSpeeds.forEach { speed ->
                    LumiChip(fanModeLabel(speed), selected = caps.fanSpeed == speed) {
                        vm.command("vacuum", "set_fan_speed", entity.id, buildJsonObject { put("fan_speed", speed) })
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroPowerToggle(
    active: Boolean,
    label: String,
    icon: ImageVector,
    actionLabel: String? = null,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val accent = if (active) Color(0xFFFFAB19) else Color.White.copy(alpha = 0.25f)
        Box(
            modifier = Modifier.size(96.dp).clip(CircleShape)
                .background(if (active) accent.copy(alpha = 0.18f) else Color.Transparent)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier.size(80.dp).clip(CircleShape)
                    .background(if (active) Color(0xFFFFAB19) else Color.White.copy(alpha = 0.1f))
                    .border(1.5.dp, if (active) Color(0xFFFFD27D) else Color.White.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, label, Modifier.size(34.dp), tint = if (active) darkKnobInk else Color.White)
            }
        }
        LumiLabel(label, 15, Color.White, true)
        LumiChip(actionLabel ?: if (active) "Desligar" else "Ligar", selected = !active, icon = Icons.Rounded.PowerSettingsNew, onClick = onClick)
    }
}
