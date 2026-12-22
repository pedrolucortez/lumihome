package com.personalcontrol.center.core.design

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalcontrol.center.core.common.TimeFormatters
import kotlinx.coroutines.delay

private val DriftAnchors = listOf(
    0f to 0f,
    0.18f to -0.14f,
    -0.18f to 0.14f,
    0.15f to 0.16f,
    -0.16f to -0.15f,
    0f to -0.18f,
    0.20f to 0f,
    -0.20f to 0.05f,
)

/**
 * Ultra-low-power full-screen pure #000000 AMOLED standby clock.
 * Updates only once per minute (aligned to minute boundary) and gently drifts
 * across 8 safe anchor positions to protect the OLED panel.
 */
@Composable
fun IdleStandbyOverlay(
    visible: Boolean,
    isCharging: Boolean,
    batteryPct: Int,
    onWake: () -> Unit,
    modifier: Modifier = Modifier,
    batteryTimeoutMinutes: Int = 30,
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var anchorIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        nowMs = System.currentTimeMillis()
        while (true) {
            val msToNextMinute = (60_000L - (nowMs % 60_000L)).coerceAtLeast(1_000L)
            delay(msToNextMinute)
            nowMs = System.currentTimeMillis()
            anchorIndex = (anchorIndex + 1) % DriftAnchors.size
        }
    }

    val (targetX, targetY) = DriftAnchors[anchorIndex]
    val xBias by animateFloatAsState(
        targetValue = targetX,
        animationSpec = tween(durationMillis = 3_000, easing = FastOutSlowInEasing),
        label = "idleDriftX",
    )
    val yBias by animateFloatAsState(
        targetValue = targetY,
        animationSpec = tween(durationMillis = 3_000, easing = FastOutSlowInEasing),
        label = "idleDriftY",
    )
    val interactionSource = remember { MutableInteractionSource() }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(durationMillis = 550)),
        exit = fadeOut(animationSpec = tween(durationMillis = 400)) +
            scaleOut(targetScale = 1.05f, animationSpec = tween(durationMillis = 400)),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onWake,
                ),
            contentAlignment = BiasAlignment(xBias, yBias),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = TimeFormatters.formatClock(nowMs),
                    fontFamily = SpaceGroteskFamily,
                    fontWeight = FontWeight.Light,
                    fontSize = 88.sp,
                    lineHeight = 90.sp,
                    letterSpacing = (-3).sp,
                    color = Color(0xFFB8B8C0),
                    style = IndustrialTypography.clockGiant.copy(fontFeatureSettings = "tnum"),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${TimeFormatters.formatWeekdayShort(nowMs)} · ${TimeFormatters.formatDotDate(nowMs)}",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 13.sp,
                    color = Color(0xFF62626A),
                    style = IndustrialTypography.monoMd.copy(fontFeatureSettings = "tnum"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                val batteryLabel = if (batteryPct >= 0) "$batteryPct%" else "—"
                val powerStatus = if (isCharging) {
                    "MODO ESPERA · CARREGANDO ($batteryLabel)"
                } else {
                    "MODO ESPERA · BATERIA $batteryLabel · TELA DESLIGA EM ${batteryTimeoutMinutes}MIN"
                }
                Text(
                    text = powerStatus,
                    fontFamily = SpaceMonoFamily,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.6.sp,
                    color = Color(0xFF4B4B53),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Toque para despertar",
                    fontFamily = GeistFamily,
                    fontSize = 10.sp,
                    color = Color(0xFF3F3F46),
                )
            }
        }
    }
}
