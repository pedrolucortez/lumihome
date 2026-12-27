package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.floatOrNull
import java.util.Locale

private fun HomeEntity.number(key: String) = (attributes[key] as? JsonPrimitive)?.floatOrNull

/** Temperatura do ambiente medida pelo próprio ar-condicionado. */
internal val HomeEntity.ambient: Float? get() = number("current_temperature")
internal val HomeEntity.climateOn: Boolean get() = domain == "climate" && available && state != "off"

/** Próxima temperatura desejada, dentro dos limites do aparelho. */
internal fun HomeEntity.nextTarget(from: Float, step: Int): Float {
    val limits = targetLimits
    return (from + step).coerceIn(limits.start, limits.endInclusive)
}

/** Menor e maior temperatura aceitas pelo aparelho. */
internal val HomeEntity.targetLimits: ClosedFloatingPointRange<Float>
    get() {
        val min = number("min_temp") ?: 16f
        return min..maxOf(min, number("max_temp") ?: 30f)
    }

internal fun degrees(value: Float?): String = when {
    value == null -> "—°"
    value % 1f == 0f -> "${value.toInt()}°"
    else -> String.format(Locale.forLanguageTag("pt-BR"), "%.1f°", value)
}

@Composable
internal fun ClimateStepper(device: HomeEntity, vm: LumiHomeViewModel, ink: Color, button: Color) {
    val targets by vm.climateTargets.collectAsStateWithLifecycle()
    val target = targets[device.id] ?: device.temperature
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StepButton(Icons.Rounded.Remove, "Diminuir temperatura", target != null, ink, button) { vm.adjustTemperature(device, -1) }
        LumiLabel(degrees(target), 22, ink, true)
        StepButton(Icons.Rounded.Add, "Aumentar temperatura", target != null, ink, button) { vm.adjustTemperature(device, 1) }
    }
}

/** Indica a página atual de um card que muda ao deslizar para o lado. */
@Composable
internal fun PageDots(page: Int, pages: Int, ink: Color, modifier: Modifier = Modifier) {
    if (pages < 2) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(pages) { Box(Modifier.size(6.dp).clip(CircleShape).background(ink.copy(alpha = if (it == page) 1f else .35f))) }
    }
}

@Composable
private fun StepButton(icon: ImageVector, label: String, enabled: Boolean, ink: Color, background: Color, action: () -> Unit) {
    Box(Modifier.size(36.dp).clip(CircleShape).background(background).clickable(enabled = enabled, onClick = action),
        contentAlignment = Alignment.Center) {
        Icon(icon, label, Modifier.size(20.dp), tint = ink.copy(alpha = if (enabled) 1f else .4f))
    }
}
