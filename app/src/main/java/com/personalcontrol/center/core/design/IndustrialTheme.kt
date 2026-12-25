package com.personalcontrol.center.core.design

import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.personalcontrol.center.core.datastore.AppThemeStyle
import com.personalcontrol.center.R
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

object IndustrialColors {
    val BgPure = Color(0xFF000000)
    val ScreenBorder = Color(0xFF26282C)
    val Surface = Color(0xFF131518)
    val SurfaceBorder = Color(0xFF22252A)
    val SurfaceActive = Color(0xFF181B20)
    val RowDivider = Color(0xFF1E2024)
    val PillBg = Color(0xFF181A1E)
    val Track = Color(0xFF26282C)

    val TextPrimary = Color(0xFFF4F4F5)
    val TextMuted = Color(0xFFA1A1AA)
    val TextDim = Color(0xFF71717A)

    val Orange = Color(0xFFF27B29)
    val Gold = Color(0xFFF4C44E)
    val Green = Color(0xFF34D399)
    val Blue = Color(0xFF38BDF8)
    val Indigo = Color(0xFF818CF8)
    val Magenta = Color(0xFFE879F9)
    val Danger = Color(0xFFEF4444)
}

@OptIn(ExperimentalTextApi::class)
val SpaceGroteskFamily: FontFamily = FontFamily(
    Font(
        resId = R.font.space_grotesk_variable,
        weight = FontWeight.Light,
        variationSettings = FontVariation.Settings(FontVariation.weight(300)),
    ),
    Font(
        resId = R.font.space_grotesk_variable,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        resId = R.font.space_grotesk_variable,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        resId = R.font.space_grotesk_variable,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        resId = R.font.space_grotesk_variable,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
)

@OptIn(ExperimentalTextApi::class)
val GeistFamily: FontFamily = FontFamily(
    Font(
        resId = R.font.geist_variable,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        resId = R.font.geist_variable,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        resId = R.font.geist_variable,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        resId = R.font.geist_variable,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
)

val SpaceMonoFamily: FontFamily = FontFamily(
    Font(resId = R.font.space_mono_regular, weight = FontWeight.Normal),
    Font(resId = R.font.space_mono_bold, weight = FontWeight.Bold),
)

object IndustrialTypography {
    val clockGiant = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Light,
        fontSize = 64.sp,
        lineHeight = 66.sp,
        letterSpacing = (-2.2).sp,
        fontFeatureSettings = "tnum",
        color = IndustrialColors.TextPrimary,
    )
    val headlineLg = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.6).sp,
        fontFeatureSettings = "tnum",
        color = IndustrialColors.TextPrimary,
    )
    val headlineMd = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.3).sp,
        color = IndustrialColors.TextPrimary,
    )
    val titleMd = TextStyle(
        fontFamily = GeistFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        color = IndustrialColors.TextPrimary,
    )
    val bodyMd = TextStyle(
        fontFamily = GeistFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = IndustrialColors.TextPrimary,
    )
    val bodySm = TextStyle(
        fontFamily = GeistFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        color = IndustrialColors.TextMuted,
    )
    val labelSm = TextStyle(
        fontFamily = GeistFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        color = IndustrialColors.TextPrimary,
    )
    val monoMd = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum",
        color = IndustrialColors.TextMuted,
    )
    val monoSm = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 9.5.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.4.sp,
        fontFeatureSettings = "tnum",
        color = IndustrialColors.TextMuted,
    )
}

@Composable
fun IndustrialScreenFrame(
    modifier: Modifier = Modifier,
    contentPadding: Dp = 8.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(IndustrialColors.BgPure)
            .padding(horizontal = contentPadding, vertical = 4.dp),
        content = content,
    )
}

@Composable
fun IndustrialSurfaceCard(
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null && animationsEnabled) 0.98f else 1f,
        animationSpec = tween(durationMillis = 100, easing = FastOutSlowInEasing),
        label = "indCardScale",
    )
    val mesa = LocalAppThemeStyle.current == AppThemeStyle.MESA
    val shape = RoundedCornerShape(if (mesa) 16.dp else 14.dp)
    val bgColor = if (mesa) (if (active) MesaColors.Tile else MesaColors.Panel)
        else if (active) IndustrialColors.SurfaceActive else IndustrialColors.Surface
    val borderColor = if (active || (isPressed && onClick != null)) {
        if (mesa) MesaColors.Green else IndustrialColors.Orange
    } else {
        if (mesa) MesaColors.Border else IndustrialColors.SurfaceBorder
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bgColor)
            .border(BorderStroke(1.dp, borderColor), shape)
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
                .fillMaxWidth()
                .padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun IndustrialPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
    active: Boolean = false,
    accentColor: Color = if (LocalAppThemeStyle.current == AppThemeStyle.MESA) MesaColors.Green else IndustrialColors.Orange,
    large: Boolean = false,
) {
    val mesa = LocalAppThemeStyle.current == AppThemeStyle.MESA
    val shape = RoundedCornerShape(999.dp)
    val bgColor = when {
        primary -> accentColor
        active -> if (mesa) MesaColors.Tile else IndustrialColors.SurfaceActive
        else -> if (mesa) MesaColors.Tile else IndustrialColors.PillBg
    }
    val borderColor = when {
        primary -> accentColor
        active -> accentColor
        else -> if (mesa) MesaColors.Border else IndustrialColors.ScreenBorder
    }
    val contentColor = when {
        primary -> if (mesa) MesaColors.OnGreen else IndustrialColors.BgPure
        active -> accentColor
        else -> IndustrialColors.TextPrimary
    }

    Row(
        modifier = modifier
            .height(if (large) 40.dp else 26.dp)
            .clip(shape)
            .background(bgColor)
            .border(BorderStroke(1.dp, borderColor), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = if (large) 16.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (large) 6.dp else 5.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(if (large) 18.dp else 12.dp),
            )
        }
        Text(
            text = label,
            style = IndustrialTypography.labelSm.copy(
                fontSize = if (large) 16.sp else 10.sp,
                lineHeight = if (large) 19.sp else 12.sp,
                fontWeight = if (primary || active) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
            ),
            maxLines = 1,
        )
    }
}

@Composable
fun IndustrialBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(if (LocalAppThemeStyle.current == AppThemeStyle.MESA) MesaColors.Tile else IndustrialColors.PillBg)
            .border(BorderStroke(1.dp, if (LocalAppThemeStyle.current == AppThemeStyle.MESA) MesaColors.Border else IndustrialColors.ScreenBorder), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Voltar",
            tint = IndustrialColors.TextPrimary,
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
fun IndustrialDetailHeader(
    onBack: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    leadingIconTint: Color = if (LocalAppThemeStyle.current == AppThemeStyle.MESA) MesaColors.Green else IndustrialColors.Orange,
    subtitle: String? = null,
    isMonoTitle: Boolean = true,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                IndustrialBackButton(onClick = onBack)
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = leadingIconTint,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = title,
                        style = if (isMonoTitle) {
                            IndustrialTypography.monoMd.copy(
                                fontSize = 11.5.sp,
                                letterSpacing = 0.8.sp,
                                color = IndustrialColors.TextPrimary,
                            )
                        } else {
                            IndustrialTypography.titleMd.copy(fontSize = 14.sp)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = IndustrialTypography.monoSm.copy(
                                fontSize = 9.sp,
                                color = IndustrialColors.TextMuted,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                content = trailing,
            )
        }
        HorizontalDivider(thickness = 1.dp, color = IndustrialColors.ScreenBorder)
        Spacer(modifier = Modifier.height(8.dp))
    }
}

/**
 * Gold sun peeking behind a clean matte cloud, matching the Industrial OLED Codex card icon.
 */
@Composable
fun IndustrialCodexSunCloudIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(30.dp)) {
        val w = size.width
        val h = size.height
        // Gold sun
        drawCircle(
            color = IndustrialColors.Gold,
            radius = w * 0.23f,
            center = Offset(w * 0.36f, h * 0.36f),
        )
        // Cloud base + puffs
        drawCircle(
            color = IndustrialColors.TextPrimary,
            radius = w * 0.20f,
            center = Offset(w * 0.36f, h * 0.62f),
        )
        drawCircle(
            color = IndustrialColors.TextPrimary,
            radius = w * 0.25f,
            center = Offset(w * 0.54f, h * 0.52f),
        )
        drawCircle(
            color = IndustrialColors.TextPrimary,
            radius = w * 0.19f,
            center = Offset(w * 0.72f, h * 0.63f),
        )
        drawRoundRect(
            color = IndustrialColors.TextPrimary,
            topLeft = Offset(w * 0.16f, h * 0.58f),
            size = Size(w * 0.75f, h * 0.24f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
        )
    }
}

/**
 * Vinyl-style album cover with real artwork via Coil when available.
 */
@Composable
fun IndustrialVinylArtwork(
    albumArtUrl: String?,
    contentDescription: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp,
) {
    val artModel: Any? = remember(albumArtUrl) {
        albumArtUrl?.takeIf(String::isNotBlank)?.let { raw ->
            if (raw.startsWith("file://", ignoreCase = true)) {
                Uri.parse(raw).path?.let(::File) ?: raw
            } else {
                raw
            }
        }
    }
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .border(BorderStroke(1.dp, IndustrialColors.ScreenBorder), shape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        IndustrialColors.Orange.copy(alpha = 0.85f),
                        Color(0xFF3E2212),
                        IndustrialColors.Surface,
                    ),
                    center = center,
                    radius = this.size.maxDimension * 0.75f,
                ),
            )
            drawCircle(
                color = IndustrialColors.TextPrimary.copy(alpha = 0.18f),
                radius = this.size.minDimension * 0.36f,
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
                color = IndustrialColors.TextPrimary.copy(alpha = 0.28f),
                radius = this.size.minDimension * 0.22f,
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
                color = IndustrialColors.TextPrimary.copy(alpha = 0.75f),
                radius = this.size.minDimension * 0.08f,
            )
        }
        if (artModel != null) {
            AsyncImage(
                model = artModel,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Multi-color segmented LED equalizer inspired by desktop audio monitors.
 */
@Composable
fun IndustrialLedEqualizer(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val animate = isPlaying && animationsEnabled
    val phase = if (animate) {
        val transition = rememberInfiniteTransition(label = "eqTransition")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "eqPhase",
        )
        value
    } else {
        0f
    }

    val barColors = remember {
        listOf(
            IndustrialColors.Gold,
            IndustrialColors.Gold,
            IndustrialColors.Orange,
            IndustrialColors.Orange,
            IndustrialColors.Green,
            IndustrialColors.Green,
            IndustrialColors.Blue,
            IndustrialColors.Blue,
            IndustrialColors.Indigo,
            IndustrialColors.Indigo,
            IndustrialColors.Magenta,
            IndustrialColors.Magenta,
        )
    }
    val idleLevels = remember {
        listOf(3, 5, 4, 6, 3, 5, 7, 4, 6, 3, 5, 2)
    }

    Canvas(modifier = modifier) {
        val cols = barColors.size
        val maxSegments = 8
        val gapX = 5.dp.toPx()
        val gapY = 3.dp.toPx()
        val colW = ((size.width - gapX * (cols - 1)) / cols).coerceAtLeast(2f)
        val segH = ((size.height - gapY * (maxSegments - 1)) / maxSegments).coerceAtLeast(2f)

        for (c in 0 until cols) {
            val activeCount = if (animate) {
                val wave = (sin(phase + c * 0.65f) * 0.5f + 0.5f)
                val second = (sin(phase * 1.4f - c * 0.42f) * 0.5f + 0.5f)
                (2 + ((wave * 0.6f + second * 0.4f) * (maxSegments - 2))).toInt().coerceIn(2, maxSegments)
            } else {
                if (isPlaying) idleLevels[c] else (idleLevels[c] / 2).coerceAtLeast(1)
            }
            val color = barColors[c]
            val x = c * (colW + gapX)
            for (s in 0 until maxSegments) {
                val y = size.height - (s + 1) * segH - s * gapY
                val lit = s < activeCount
                drawRoundRect(
                    color = if (lit) color else IndustrialColors.Track.copy(alpha = 0.45f),
                    topLeft = Offset(x, y),
                    size = Size(colW, segH),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
            }
        }
    }
}
