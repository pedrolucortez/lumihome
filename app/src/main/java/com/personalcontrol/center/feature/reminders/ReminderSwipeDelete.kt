package com.personalcontrol.center.feature.reminders

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalcontrol.center.domain.model.Reminder
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val DeleteDangerBg = Color(0xFFDC2626)
private val ConfirmDialogBg = Color(0xFF14161B)
private val ConfirmTitleColor = Color(0xFFF5F5F7)
private val ConfirmBodyColor = Color(0xFF9A9CA6)

/**
 * Allows dragging a reminder row left or right to trigger [onRequestDelete].
 * Springs cleanly back to rest so the reminder remains visible until confirmed.
 */
@Composable
fun SwipeToDeleteReminderContainer(
    shape: RoundedCornerShape,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val maxDragPx = remember(density) { with(density) { 108.dp.toPx() } }
    val thresholdPx = remember(density) { with(density) { 56.dp.toPx() } }
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    val currentOffset = offsetX.value
    val revealAlpha = (abs(currentOffset) / thresholdPx).coerceIn(0f, 1f)
    val isSwipingRight = currentOffset > 0f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape),
    ) {
        if (abs(currentOffset) > 1f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(DeleteDangerBg.copy(alpha = 0.25f + 0.75f * revealAlpha))
                    .padding(horizontal = 14.dp),
                contentAlignment = if (isSwipingRight) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Row(
                    modifier = Modifier.graphicsLayer { alpha = revealAlpha },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Excluir",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Excluir",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .pointerInput(thresholdPx, maxDragPx, onRequestDelete) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val next = (offsetX.value + dragAmount).coerceIn(-maxDragPx, maxDragPx)
                            scope.launch { offsetX.snapTo(next) }
                        },
                        onDragEnd = {
                            val triggered = abs(offsetX.value) >= thresholdPx
                            if (triggered) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onRequestDelete()
                            }
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = 0.8f,
                                        stiffness = Spring.StiffnessMedium,
                                    ),
                                )
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = 0.8f,
                                        stiffness = Spring.StiffnessMedium,
                                    ),
                                )
                            }
                        },
                    )
                },
        ) {
            content()
        }
    }
}

@Composable
fun ConfirmDeleteReminderDialog(
    reminder: Reminder,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ConfirmDialogBg,
        titleContentColor = ConfirmTitleColor,
        textContentColor = ConfirmBodyColor,
        title = {
            Text(
                text = "Excluir lembrete?",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Text(
                text = "Deseja excluir \"${reminder.title}\"? Esta ação também remove o lembrete sincronizado.",
                fontSize = 13.sp,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = DeleteDangerBg,
                    contentColor = Color.White,
                ),
            ) {
                Text("Excluir", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = ConfirmBodyColor)
            }
        },
    )
}
