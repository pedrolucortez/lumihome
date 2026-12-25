package com.personalcontrol.center.core.design

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.personalcontrol.center.core.datastore.AppThemeStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.common.TimeFormatters
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

fun serviceIcon(service: ServiceType): ImageVector = when (service) {
    ServiceType.CODEX -> ServiceBrandIcons.Codex
    ServiceType.SPOTIFY -> ServiceBrandIcons.Spotify
    ServiceType.MUSE -> ServiceBrandIcons.Muse
    ServiceType.DOT -> ServiceBrandIcons.DotChatGpt
    ServiceType.CALENDAR -> ServiceBrandIcons.Agenda
    ServiceType.REDMINE -> ServiceBrandIcons.Redmine
    ServiceType.REMINDERS -> ServiceBrandIcons.Reminders
}

/**
 * Premium graphite OLED widget container inspired by Apple StandBy / iOS widgets.
 */
@Composable
fun StandByWidgetCard(
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 10.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val mesa = LocalAppThemeStyle.current == AppThemeStyle.MESA
    val isIndustrial = LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED
    val animationsEnabled = LocalAnimationsEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null && animationsEnabled) 0.975f else 1f,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "cardScale",
    )
    val shape = RoundedCornerShape(if (mesa) 15.dp else if (isIndustrial) 14.dp else 18.dp)
    val bgColor = if (mesa) MesaColors.Panel else if (isIndustrial) IndustrialColors.Surface else StandByColors.SurfacePrimary
    val borderWidth = if (isIndustrial) 1.dp else 0.8.dp
    val borderColor = when {
        mesa -> MesaColors.Border
        isIndustrial && isPressed && onClick != null -> IndustrialColors.Orange
        isIndustrial -> IndustrialColors.SurfaceBorder
        isPressed && accentColor != null -> accentColor.copy(alpha = 0.45f)
        else -> StandByColors.BorderSubtle
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bgColor)
            .border(BorderStroke(borderWidth, borderColor), shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun WidgetHeader(
    service: ServiceType,
    modifier: Modifier = Modifier,
    titleOverride: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val accent = StandByColors.accentFor(service)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = serviceIcon(service),
                contentDescription = service.displayName,
                tint = accent,
                modifier = Modifier.size(11.dp),
            )
        }
        Text(
            text = titleOverride ?: service.shortName,
            style = StandByTypography.titleSmall,
            color = StandByColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 8.5.sp,
) {
    val isIndustrial = LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED
    val pillColor = if (isIndustrial) {
        if (color == StandByColors.TextTertiary) IndustrialColors.TextMuted else IndustrialColors.Orange
    } else {
        color
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (isIndustrial) IndustrialColors.PillBg else pillColor.copy(alpha = 0.15f))
            .border(
                if (isIndustrial) 1.dp else 0.6.dp,
                if (isIndustrial) IndustrialColors.ScreenBorder else pillColor.copy(alpha = 0.30f),
                RoundedCornerShape(999.dp),
            )
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontFamily = if (isIndustrial) SpaceMonoFamily else null,
            fontSize = fontSize,
            fontWeight = FontWeight.SemiBold,
            lineHeight = fontSize * 1.2f,
            color = pillColor,
            maxLines = 1,
        )
    }
}

/**
 * Apple Fitness-inspired dual concentric activity rings rendered via Compose Canvas.
 */
@Composable
fun ConcentricActivityRings(
    outerProgress: Float,
    innerProgress: Float,
    outerColor: Color,
    innerColor: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 6.5.dp,
    ringGap: Dp = 3.dp,
    centerContent: (@Composable BoxScope.() -> Unit)? = null,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val animatedOuter by animateFloatAsState(
        targetValue = outerProgress.coerceIn(0f, 1f),
        animationSpec = if (animationsEnabled) tween(650, easing = FastOutSlowInEasing) else tween(0),
        label = "outerRing",
    )
    val animatedInner by animateFloatAsState(
        targetValue = innerProgress.coerceIn(0f, 1f),
        animationSpec = if (animationsEnabled) tween(750, easing = FastOutSlowInEasing) else tween(0),
        label = "innerRing",
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val gapPx = ringGap.toPx()
            val outerDiameter = size.minDimension - strokePx
            val outerTopLeft = Offset(
                (size.width - outerDiameter) / 2f,
                (size.height - outerDiameter) / 2f,
            )

            // Outer track
            drawArc(
                color = outerColor.copy(alpha = 0.16f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = outerTopLeft,
                size = Size(outerDiameter, outerDiameter),
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            // Outer progress
            if (animatedOuter > 0.005f) {
                drawArc(
                    color = outerColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedOuter,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = Size(outerDiameter, outerDiameter),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }

            // Inner ring
            val innerDiameter = (outerDiameter - (strokePx + gapPx) * 2f).coerceAtLeast(8f)
            val innerTopLeft = Offset(
                (size.width - innerDiameter) / 2f,
                (size.height - innerDiameter) / 2f,
            )
            drawArc(
                color = innerColor.copy(alpha = 0.16f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = innerTopLeft,
                size = Size(innerDiameter, innerDiameter),
                style = Stroke(width = strokePx * 0.85f, cap = StrokeCap.Round),
            )
            if (animatedInner > 0.005f) {
                drawArc(
                    color = innerColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedInner,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = Size(innerDiameter, innerDiameter),
                    style = Stroke(width = strokePx * 0.85f, cap = StrokeCap.Round),
                )
            }
        }
        centerContent?.invoke(this)
    }
}

/**
 * Three concentric fitness-style activity rings for the StandBy Classic Codex widget.
 */
@Composable
fun TripleConcentricActivityRings(
    outerProgress: Float,
    middleProgress: Float,
    innerProgress: Float,
    outerColor: Color,
    middleColor: Color,
    innerColor: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 6.dp,
    ringGap: Dp = 2.5.dp,
    trackColor: Color = Color(0xFF23262E),
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val animOuter by animateFloatAsState(
        targetValue = outerProgress.coerceIn(0f, 1f),
        animationSpec = if (animationsEnabled) tween(650, easing = FastOutSlowInEasing) else tween(0),
        label = "tripleOuter",
    )
    val animMiddle by animateFloatAsState(
        targetValue = middleProgress.coerceIn(0f, 1f),
        animationSpec = if (animationsEnabled) tween(720, easing = FastOutSlowInEasing) else tween(0),
        label = "tripleMiddle",
    )
    val animInner by animateFloatAsState(
        targetValue = innerProgress.coerceIn(0f, 1f),
        animationSpec = if (animationsEnabled) tween(780, easing = FastOutSlowInEasing) else tween(0),
        label = "tripleInner",
    )

    Canvas(modifier = modifier) {
        val strokePx = strokeWidth.toPx()
        val gapPx = ringGap.toPx()
        val step = strokePx + gapPx

        fun drawRing(diameter: Float, progress: Float, color: Color) {
            if (diameter <= strokePx) return
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            if (progress > 0.005f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }

        val outerDiameter = size.minDimension - strokePx
        drawRing(outerDiameter, animOuter, outerColor)
        drawRing(outerDiameter - step * 2f, animMiddle, middleColor)
        drawRing(outerDiameter - step * 4f, animInner, innerColor)
    }
}

/**
 * Periodically micro-shifts child content by ±2dp to mitigate OLED image retention
 * during extended StandBy display sessions.
 */
@Composable
fun OledBurnInContainer(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(enabled) {
        if (!enabled) {
            step = 0
            return@LaunchedEffect
        }
        while (true) {
            delay(90_000L)
            step = (step + 1) % 8
        }
    }

    val (dx, dy) = when (step) {
        0 -> 0f to 0f
        1 -> 1.5f to 0.8f
        2 -> 2.0f to 0f
        3 -> 1.2f to -1.2f
        4 -> 0f to -1.6f
        5 -> -1.5f to -0.8f
        6 -> -2.0f to 0f
        else -> -1.2f to 1.2f
    }

    Box(
        modifier = modifier.offset {
            if (enabled) IntOffset(dx.dp.toPx().roundToInt(), dy.dp.toPx().roundToInt()) else IntOffset.Zero
        },
        content = content,
    )
}

@Composable
fun CompactTopStatusBar(
    nowMs: Long,
    standByEnabled: Boolean,
    ecoEnabled: Boolean,
    connectedServicesCount: Int,
    totalExternalServices: Int,
    onToggleEcoMode: () -> Unit,
    onCycleBrightness: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = TimeFormatters.formatClockWithSeconds(nowMs),
                style = TabularClockStyle,
            )
            Text(
                text = TimeFormatters.formatShortDate(nowMs),
                style = StandByTypography.labelMedium,
                color = StandByColors.TextSecondary,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Connection summary dot
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = StandByColors.SurfacePrimary,
                border = BorderStroke(0.6.dp, StandByColors.BorderSubtle),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(
                                if (connectedServicesCount > 0) StandByColors.Success else StandByColors.TextTertiary,
                            ),
                    )
                    Text(
                        text = "$connectedServicesCount/$totalExternalServices APIs",
                        style = StandByTypography.labelSmall,
                        color = StandByColors.TextSecondary,
                    )
                }
            }

            // Quick StandBy / Eco toggle pill
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (ecoEnabled) {
                    StandByColors.RemindersAccent.copy(alpha = 0.14f)
                } else {
                    StandByColors.CodexAccent.copy(alpha = 0.14f)
                },
                border = BorderStroke(
                    0.6.dp,
                    if (ecoEnabled) {
                        StandByColors.RemindersAccent.copy(alpha = 0.35f)
                    } else {
                        StandByColors.CodexAccent.copy(alpha = 0.35f)
                    },
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onToggleEcoMode),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = if (ecoEnabled) StandByColors.RemindersAccent else StandByColors.CodexAccent,
                        modifier = Modifier.size(10.dp),
                    )
                    Text(
                        text = when {
                            ecoEnabled -> "ECONÔMICO"
                            standByEnabled -> "PAINEL"
                            else -> "LIVRE"
                        },
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (ecoEnabled) StandByColors.RemindersAccent else StandByColors.CodexAccent,
                    )
                }
            }

            // Quick brightness cycle button
            TopBarIconButton(
                icon = Icons.Rounded.Brightness4,
                contentDescription = "Alternar brilho",
                onClick = onCycleBrightness,
            )

            // Quick Widgets overview button
            TopBarIconButton(
                icon = Icons.Rounded.GridView,
                contentDescription = "Widgets",
                onClick = onOpenWidgets,
            )

            // Settings button
            TopBarIconButton(
                icon = Icons.Rounded.Settings,
                contentDescription = "Configurações",
                onClick = onOpenSettings,
            )
        }
    }
}

@Composable
private fun TopBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(StandByColors.SurfacePrimary)
            .border(0.6.dp, StandByColors.BorderSubtle, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = StandByColors.TextSecondary,
            modifier = Modifier.size(12.dp),
        )
    }
}

@Composable
fun EmptyWidgetHint(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .width(2.5.dp)
                .height(18.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.55f)),
        )
        Text(
            text = text,
            style = StandByTypography.bodySmall,
            color = StandByColors.TextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Sleek iOS-inspired capsule toggle sized for compact StandBy OLED interfaces.
 */
@Composable
fun StandByToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val isIndustrial = LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED
    val activeAccent = if (LocalAppThemeStyle.current == AppThemeStyle.MESA) MesaColors.Green else if (isIndustrial) IndustrialColors.Orange else accentColor
    val animationsEnabled = LocalAnimationsEnabled.current
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 18.dp else 2.dp,
        animationSpec = if (animationsEnabled) tween(160, easing = FastOutSlowInEasing) else tween(0),
        label = "standByToggleThumb",
    )
    val trackColor = if (checked) activeAccent else if (isIndustrial) IndustrialColors.Track else StandByColors.SurfaceElevated
    val borderColor = if (checked) activeAccent.copy(alpha = 0.7f) else if (isIndustrial) IndustrialColors.ScreenBorder else StandByColors.BorderHighlight

    Box(
        modifier = modifier
            .size(width = 36.dp, height = 20.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(0.8.dp, borderColor, CircleShape)
            .clickable { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(16.dp)
                .clip(CircleShape)
                .background(if (checked) StandByColors.BgPrimary else StandByColors.TextPrimary),
        )
    }
}

@Composable
fun StandByFilterPill(
    label: String,
    selected: Boolean,
    accentColor: Color,
    count: Int? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isIndustrial = LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED
    val mesa = LocalAppThemeStyle.current == AppThemeStyle.MESA
    val bgColor = when {
        mesa && selected -> MesaColors.Green
        mesa -> MesaColors.Tile
        isIndustrial && selected -> IndustrialColors.Orange
        isIndustrial -> IndustrialColors.PillBg
        selected -> accentColor.copy(alpha = 0.18f)
        else -> StandByColors.SurfacePrimary
    }
    val borderColor = when {
        mesa && selected -> MesaColors.Green
        mesa -> MesaColors.Border
        isIndustrial && selected -> IndustrialColors.Orange
        isIndustrial -> IndustrialColors.ScreenBorder
        selected -> accentColor.copy(alpha = 0.48f)
        else -> StandByColors.BorderSubtle
    }
    val textColor = when {
        mesa && selected -> MesaColors.OnGreen
        mesa -> MesaColors.Muted
        isIndustrial && selected -> IndustrialColors.BgPure
        isIndustrial -> IndustrialColors.TextPrimary
        selected -> accentColor
        else -> StandByColors.TextSecondary
    }

    Row(
        modifier = modifier
            .height(25.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bgColor)
            .border(if (isIndustrial) 1.dp else 0.8.dp, borderColor, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            fontFamily = if (mesa) UrbanistFamily else if (isIndustrial) GeistFamily else null,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
        )
        if (count != null) {
            Text(
                text = count.toString(),
                style = (if (isIndustrial) IndustrialTypography.monoSm else StandByTypography.labelSmall).copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        mesa && selected -> MesaColors.OnGreen
                        mesa -> MesaColors.Muted
                        isIndustrial && selected -> IndustrialColors.BgPure
                        isIndustrial -> IndustrialColors.TextMuted
                        selected -> accentColor
                        else -> StandByColors.TextTertiary
                    },
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
fun ScreenCompactHeader(
    title: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val isIndustrial = LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED
    if (LocalAppThemeStyle.current == AppThemeStyle.MESA) {
        Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onBack != null) IndustrialBackButton(onClick = onBack)
            Column(Modifier.weight(1f)) {
                MesaText(title, 19, bold = true)
                if (!subtitle.isNullOrBlank()) MesaText(subtitle, 12, MesaColors.Muted)
            }
            if (trailing != null) Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp), content = trailing)
        }
        return
    }
    if (isIndustrial) {
        Column(modifier = modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (onBack != null) {
                        IndustrialBackButton(onClick = onBack)
                    }
                    Text(
                        text = title.uppercase(),
                        style = IndustrialTypography.monoMd.copy(
                            fontSize = 11.5.sp,
                            letterSpacing = 0.8.sp,
                            color = IndustrialColors.TextPrimary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = "· $subtitle",
                            style = IndustrialTypography.monoSm.copy(color = IndustrialColors.TextMuted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (trailing != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        content = trailing,
                    )
                }
            }
            HorizontalDivider(thickness = 1.dp, color = IndustrialColors.ScreenBorder)
        }
        return
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            if (onBack != null) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(StandByColors.SurfacePrimary)
                        .border(0.6.dp, StandByColors.BorderSubtle, CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Voltar",
                        tint = StandByColors.TextPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(16.dp)
                    .clip(CircleShape)
                    .background(accentColor),
            )
            Text(
                text = title,
                style = StandByTypography.titleMedium.copy(fontSize = 15.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = StandByTypography.labelMedium,
                    color = StandByColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                content = trailing,
            )
        }
    }
}
