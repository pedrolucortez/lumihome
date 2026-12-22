package com.personalcontrol.center.core.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap

enum class AiAuraTheme(
    val accent: Color,
    val borderColor: Color,
) {
    CHATGPT(
        accent = Color(0xFF10A37F),
        borderColor = Color(0xFF10A37F).copy(alpha = 0.55f),
    ),
    META_AI(
        accent = Color(0xFF7C6BFF),
        borderColor = Color(0xFF7C6BFF).copy(alpha = 0.55f),
    ),
}

private val MetaRingColors = listOf(
    Color(0xFF0668E1),
    Color(0xFF38BDF8),
    Color(0xFF8B5CF6),
    Color(0xFFD946EF),
    Color(0xFFEC4899),
    Color(0xFF0668E1),
)

/**
 * Loads the real launcher icon of an installed app (e.g. com.facebook.aura for Muse),
 * falling back to [fallback] when unavailable.
 */
@Composable
fun InstalledAppIcon(
    packageName: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    fallback: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val bitmap = remember(packageName) {
        runCatching {
            context.packageManager
                .getApplicationIcon(packageName)
                .toBitmap(width = 96, height = 96)
                .asImageBitmap()
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(CircleShape),
        )
    } else {
        fallback()
    }
}

/**
 * Stylized iridescent ring fallback for Muse / Meta AI when the app icon cannot be loaded.
 */
@Composable
fun MetaAiRingIcon(
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 2.4.dp,
    active: Boolean = false,
) {
    Canvas(modifier = modifier) {
        val strokePx = strokeWidth.toPx()
        val inset = strokePx / 2f + if (active) 1.dp.toPx() else 0.dp.toPx()
        val diameter = (minOf(size.width, size.height) - inset * 2f).coerceAtLeast(1f)
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        val brush = Brush.sweepGradient(colors = MetaRingColors)

        rotate(degrees = -45f) {
            if (active) {
                drawArc(
                    brush = brush,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(diameter, diameter),
                    alpha = 0.35f,
                    style = Stroke(width = strokePx * 2.2f, cap = StrokeCap.Round),
                )
            }
            drawArc(
                brush = brush,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = Size(diameter, diameter),
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
    }
}

/**
 * Clean centered modal dialog with a soft fading backdrop and smooth spring scale/fade entrance.
 */
@Composable
fun AiCenterModalDialog(
    theme: AiAuraTheme,
    backgroundColor: Color,
    cornerRadius: Dp,
    onDismiss: () -> Unit,
    modalWidth: Dp = 380.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val progress = remember { Animatable(if (animationsEnabled) 0f else 1f) }

    LaunchedEffect(animationsEnabled) {
        if (!animationsEnabled) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.82f,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    val t = progress.value.coerceIn(0f, 1f)
    val shape = RoundedCornerShape(cornerRadius)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f * t))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .width(modalWidth)
                    .graphicsLayer {
                        alpha = t
                        val scale = 0.85f + 0.15f * t
                        scaleX = scale
                        scaleY = scale
                    }
                    .shadow(20.dp, shape)
                    .clip(shape)
                    .background(backgroundColor)
                    .border(BorderStroke(1.2.dp, theme.borderColor), shape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(16.dp),
                content = content,
            )
        }
    }
}
