package com.personalcontrol.center.feature.redmine

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalcontrol.center.core.datastore.AppThemeStyle
import com.personalcontrol.center.core.design.IndustrialColors
import com.personalcontrol.center.core.design.LocalAppThemeStyle
import com.personalcontrol.center.core.design.StandByColors
import com.personalcontrol.center.core.design.StandByTypography
import com.personalcontrol.center.domain.model.RedmineTimeActivity
import kotlinx.coroutines.delay

/**
 * Relógio que avança a cada 15 s enquanto [active] for verdadeiro, para o tempo decorrido do
 * cronômetro se atualizar sozinho. Parado, não gasta nada.
 */
@Composable
fun rememberTimerNowMs(active: Boolean): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(active) {
        while (active) {
            now = System.currentTimeMillis()
            delay(15_000L)
        }
    }
    return now
}

/** Confirmação ao parar o cronômetro: ajustar as horas, escolher a atividade e registrar, descartar ou continuar. */
@Composable
fun RedmineTimerStopDialog(
    pending: PendingTimerStop,
    activities: List<RedmineTimeActivity>,
    onLog: (hours: Double, activityId: Int?) -> Unit,
    onDiscard: () -> Unit,
    onContinue: () -> Unit,
) {
    val isIndustrial = LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED
    val accent = if (isIndustrial) IndustrialColors.Orange else StandByColors.RemindersAccent
    val surface = if (isIndustrial) IndustrialColors.Surface else StandByColors.SurfacePrimary
    var hours by remember(pending) { mutableDoubleStateOf(pending.suggestedHours) }
    var selectedActivityId by remember(activities) {
        mutableStateOf(activities.firstOrNull { it.isDefault }?.id ?: activities.firstOrNull()?.id)
    }

    AlertDialog(
        onDismissRequest = onContinue,
        containerColor = surface,
        title = { Text("Parar cronômetro · #${pending.timer.issueId}", style = StandByTypography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = pending.timer.subject,
                    fontSize = 12.sp,
                    color = StandByColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Tempo medido: ${RedmineTimerMath.formatElapsed(pending.elapsedMs)}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = StandByColors.TextPrimary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                ) {
                    StepperButton(Icons.Rounded.Remove, "Menos 15 minutos", accent) {
                        hours = (hours - 0.25).coerceAtLeast(0.25)
                    }
                    Text(
                        text = "${RedmineTimerMath.formatHours(hours)}h",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                    )
                    StepperButton(Icons.Rounded.Add, "Mais 15 minutos", accent) {
                        hours = (hours + 0.25).coerceAtMost(24.0)
                    }
                }
                if (activities.isNotEmpty()) {
                    RedmineActivityChipsRow(
                        activities = activities,
                        selectedActivityId = selectedActivityId,
                        accent = accent,
                        onSelect = { selectedActivityId = it },
                    )
                }
                pending.thenStart?.let { next ->
                    Text(
                        text = "Depois disso, inicia o cronômetro da #${next.issueId}.",
                        fontSize = 11.sp,
                        color = StandByColors.TextTertiary,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onLog(hours, selectedActivityId) },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
            ) { Text("Registrar ${RedmineTimerMath.formatHours(hours)}h", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(onClick = onDiscard) { Text("Descartar", color = StandByColors.Danger) }
                TextButton(onClick = onContinue) { Text("Continuar", color = StandByColors.TextSecondary) }
            }
        },
    )
}

@Composable
private fun StepperButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.14f))
            .border(BorderStroke(0.8.dp, accent.copy(alpha = 0.45f)), RoundedCornerShape(50))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = accent, modifier = Modifier.size(20.dp))
    }
}
