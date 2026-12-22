package com.personalcontrol.center.feature.dashboard

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personalcontrol.center.core.common.TimeFormatters
import com.personalcontrol.center.core.common.WorkSchedule
import com.personalcontrol.center.core.design.IndustrialColors
import com.personalcontrol.center.core.design.SpaceMonoFamily
import com.personalcontrol.center.core.design.StandByTypography
import com.personalcontrol.center.domain.model.CalendarEvent
import com.personalcontrol.center.domain.model.RedmineIssue
import com.personalcontrol.center.domain.model.Reminder
import java.util.Locale

private fun buildSpeechIntent(prompt: String): Intent =
    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
        putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
    }

private data class ModalPalette(
    val surface: Color,
    val tile: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val positive: Color,
    val warning: Color,
)

private fun modalPaletteFor(isIndustrial: Boolean): ModalPalette = if (isIndustrial) {
    ModalPalette(
        surface = IndustrialColors.Surface,
        tile = IndustrialColors.PillBg,
        border = IndustrialColors.SurfaceBorder,
        textPrimary = IndustrialColors.TextPrimary,
        textSecondary = IndustrialColors.TextMuted,
        accent = IndustrialColors.Orange,
        positive = IndustrialColors.Green,
        warning = IndustrialColors.Gold,
    )
} else {
    ModalPalette(
        surface = Color(0xFF14161B),
        tile = Color(0xFF1E2027),
        border = Color(0xFF2D3038),
        textPrimary = Color(0xFFF5F5F7),
        textSecondary = Color(0xFF9A9CA6),
        accent = Color(0xFF5BD15F),
        positive = Color(0xFF5BD15F),
        warning = Color(0xFFF59E0B),
    )
}

@Composable
fun ScratchpadModalDialog(
    text: String,
    isIndustrial: Boolean,
    hasRedmineIssues: Boolean,
    onTextChange: (String) -> Unit,
    onAppendVoice: (String) -> Unit,
    onClear: () -> Unit,
    onConvertToReminder: () -> Unit,
    onConvertToRedmine: () -> Unit,
    onDismiss: () -> Unit,
) {
    val p = remember(isIndustrial) { modalPaletteFor(isIndustrial) }
    val haptics = LocalHapticFeedback.current
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) onAppendVoice(spoken)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = p.surface,
            border = BorderStroke(1.dp, p.border),
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 580.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = null,
                        tint = p.warning,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Post-it Rápido",
                        style = StandByTypography.titleMedium,
                        color = p.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    FilterPillSmall(
                        label = "Ditar voz",
                        selected = false,
                        accent = p.accent,
                        textColor = p.textPrimary,
                        tile = p.tile,
                        border = p.border,
                        icon = Icons.Rounded.Mic,
                        onClick = {
                            runCatching { voiceLauncher.launch(buildSpeechIntent("Fale sua nota rápida…")) }
                        },
                    )
                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClear()
                        },
                        enabled = text.isNotBlank(),
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Limpar",
                            tint = if (text.isNotBlank()) p.textSecondary else p.border,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Fechar",
                            tint = p.textSecondary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }

                OutlinedTextField(
                    value = text,
                    onValueChange = onTextChange,
                    placeholder = {
                        Text(
                            "Anote uma ideia, #ID de ticket ou dite por voz…\nA primeira linha vira o título ao converter.",
                            fontSize = 12.sp,
                            color = p.textSecondary,
                        )
                    },
                    minLines = 4,
                    maxLines = 7,
                    textStyle = StandByTypography.bodyMedium.copy(color = p.textPrimary),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = p.warning,
                        unfocusedBorderColor = p.border,
                        cursorColor = p.warning,
                        focusedContainerColor = p.tile,
                        unfocusedContainerColor = p.tile,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onConvertToReminder()
                            onDismiss()
                        },
                        enabled = text.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = p.positive,
                            contentColor = Color.Black,
                            disabledContainerColor = p.tile,
                            disabledContentColor = p.textSecondary,
                        ),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Rounded.TaskAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.size(5.dp))
                        Text("Virar Lembrete", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onConvertToRedmine()
                            onDismiss()
                        },
                        enabled = text.isNotBlank() && hasRedmineIssues,
                        border = BorderStroke(1.dp, if (text.isNotBlank() && hasRedmineIssues) p.accent else p.border),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = "Criar no Redmine",
                            fontSize = 11.5.sp,
                            color = if (text.isNotBlank() && hasRedmineIssues) p.accent else p.textSecondary,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) {
                        Text("Fechar", color = p.textSecondary, fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun EndOfDayChecklistDialog(
    redmineIssues: List<RedmineIssue>,
    loggedTodayHours: Double,
    dailyHoursGoal: Double,
    reminders: List<Reminder>,
    tomorrowEvents: List<CalendarEvent>,
    isIndustrial: Boolean,
    onQuickLogRemaining: (issueId: Int, hours: Double) -> Unit,
    onOpenRedmine: () -> Unit,
    onOpenReminders: () -> Unit,
    onDismissForToday: () -> Unit,
    onDismiss: () -> Unit,
) {
    val p = remember(isIndustrial) { modalPaletteFor(isIndustrial) }
    val remainingHours = remember(loggedTodayHours, dailyHoursGoal) {
        WorkSchedule.remainingHours(loggedTodayHours, dailyHoursGoal)
    }
    val progress = remember(loggedTodayHours, dailyHoursGoal) {
        if (dailyHoursGoal > 0.0) (loggedTodayHours / dailyHoursGoal).toFloat().coerceIn(0f, 1f) else 1f
    }
    val inProgressIssues = remember(redmineIssues) {
        val active = redmineIssues.filter {
            it.statusName.contains("andamento", ignoreCase = true) ||
                it.statusName.contains("progress", ignoreCase = true)
        }
        (if (active.isNotEmpty()) active else redmineIssues).take(3)
    }
    val pendingReminders = remember(reminders) { reminders.filter { !it.isCompleted } }
    val targetIssueForLog = inProgressIssues.firstOrNull()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = p.surface,
            border = BorderStroke(1.dp, p.border),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 640.dp)
                .heightIn(max = 345.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Checklist,
                        contentDescription = null,
                        tint = p.warning,
                        modifier = Modifier.size(19.dp),
                    )
                    Text(
                        text = "Fechar meu dia",
                        style = StandByTypography.titleMedium,
                        color = p.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = p.textSecondary, modifier = Modifier.size(17.dp))
                    }
                }

                // 2-column landscape summary grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ChecklistSectionCard(
                            title = "Horas Redmine hoje",
                            icon = Icons.Rounded.Schedule,
                            accent = if (remainingHours <= 0.0) p.positive else p.warning,
                            palette = p,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%.1fh / %.0fh", loggedTodayHours, dailyHoursGoal),
                                    fontFamily = SpaceMonoFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = p.textPrimary,
                                )
                                Text(
                                    text = if (remainingHours <= 0.0) "Meta concluída" else String.format(Locale.US, "Faltam %.2fh", remainingHours),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (remainingHours <= 0.0) p.positive else p.warning,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                                color = if (remainingHours <= 0.0) p.positive else p.warning,
                                trackColor = p.border,
                                gapSize = 0.dp,
                                drawStopIndicator = {},
                            )
                            if (remainingHours > 0.0 && targetIssueForLog != null) {
                                FilterPillSmall(
                                    label = String.format(Locale.US, "+%.2fh em #%d", remainingHours, targetIssueForLog.id),
                                    selected = true,
                                    accent = p.warning,
                                    textColor = p.textPrimary,
                                    tile = p.tile,
                                    border = p.border,
                                    onClick = { onQuickLogRemaining(targetIssueForLog.id, remainingHours) },
                                )
                            }
                        }

                        ChecklistSectionCard(
                            title = "Em andamento (${inProgressIssues.size})",
                            icon = Icons.Rounded.CheckCircle,
                            accent = p.accent,
                            palette = p,
                            onClick = {
                                onDismiss()
                                onOpenRedmine()
                            },
                        ) {
                            if (inProgressIssues.isEmpty()) {
                                Text("Nenhuma tarefa aberta.", fontSize = 11.sp, color = p.textSecondary)
                            } else {
                                inProgressIssues.forEach { issue ->
                                    Text(
                                        text = "#${issue.id} · ${issue.subject}",
                                        fontSize = 11.sp,
                                        color = p.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ChecklistSectionCard(
                            title = "Lembretes pendentes (${pendingReminders.size})",
                            icon = Icons.Rounded.TaskAlt,
                            accent = p.positive,
                            palette = p,
                            onClick = {
                                onDismiss()
                                onOpenReminders()
                            },
                        ) {
                            if (pendingReminders.isEmpty()) {
                                Text("Tudo concluído por hoje!", fontSize = 11.sp, color = p.positive)
                            } else {
                                pendingReminders.take(3).forEach { rem ->
                                    Text(
                                        text = "• ${rem.title}",
                                        fontSize = 11.sp,
                                        color = p.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        ChecklistSectionCard(
                            title = "Amanhã na Agenda",
                            icon = Icons.Rounded.CalendarToday,
                            accent = Color(0xFF5CC8FF),
                            palette = p,
                        ) {
                            if (tomorrowEvents.isEmpty()) {
                                Text("Agenda livre amanhã.", fontSize = 11.sp, color = p.textSecondary)
                            } else {
                                tomorrowEvents.take(2).forEach { ev ->
                                    val time = if (ev.isAllDay) "Dia todo" else TimeFormatters.formatClock(ev.startTimeMs)
                                    Text(
                                        text = "$time · ${ev.title}",
                                        fontSize = 11.sp,
                                        color = p.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = {
                            onDismissForToday()
                            onDismiss()
                        },
                    ) {
                        Text("Dispensar hoje", color = p.textSecondary, fontSize = 11.5.sp)
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = p.accent,
                            contentColor = Color.Black,
                        ),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Fechar", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun EndOfDayPromptBanner(
    loggedTodayHours: Double,
    dailyHoursGoal: Double,
    isIndustrial: Boolean,
    onOpenChecklist: () -> Unit,
    onDismissForToday: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = remember(isIndustrial) { modalPaletteFor(isIndustrial) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(p.warning.copy(alpha = 0.14f))
            .border(BorderStroke(0.8.dp, p.warning.copy(alpha = 0.5f)), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Checklist,
            contentDescription = null,
            tint = p.warning,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = String.format(
                Locale.US,
                "Hora de fechar o dia · %.1fh / %.0fh no Redmine",
                loggedTodayHours,
                dailyHoursGoal,
            ),
            style = StandByTypography.labelMedium,
            color = p.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(p.warning)
                .clickable(onClick = onOpenChecklist)
                .padding(horizontal = 9.dp, vertical = 3.dp),
        ) {
            Text(
                text = "Abrir checklist",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black,
            )
        }
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Dispensar hoje",
            tint = p.textSecondary,
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .clickable(onClick = onDismissForToday),
        )
    }
}

@Composable
private fun ChecklistSectionCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    palette: ModalPalette,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(palette.tile)
            .border(BorderStroke(0.8.dp, palette.border), RoundedCornerShape(13.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
            Text(
                text = title,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
            )
        }
        content()
    }
}

@Composable
private fun FilterPillSmall(
    label: String,
    selected: Boolean,
    accent: Color,
    textColor: Color,
    tile: Color,
    border: Color,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) accent.copy(alpha = 0.2f) else tile)
            .border(BorderStroke(0.8.dp, if (selected) accent else border), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else textColor,
                modifier = Modifier.size(12.dp),
            )
        }
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) accent else textColor,
        )
    }
}

@Composable
fun RedmineTaskQuickActionsDialog(
    issue: RedmineIssue,
    isIndustrial: Boolean,
    onMoveToInProgress: () -> Unit,
    onMarkResolved: () -> Unit,
    onStartPomodoro: () -> Unit,
    onOpenQuickLog: () -> Unit,
    onOpenDetail: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val p = remember(isIndustrial) { modalPaletteFor(isIndustrial) }
    val alreadyInProgress = issue.statusName.contains("andamento", ignoreCase = true) ||
        issue.statusName.contains("progress", ignoreCase = true)
    val blue = if (isIndustrial) IndustrialColors.Blue else Color(0xFF5CC8FF)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = p.surface,
            border = BorderStroke(1.dp, p.border),
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .widthIn(max = 520.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "#${issue.id} · ${issue.subject}",
                            style = StandByTypography.titleSmall,
                            color = p.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${issue.statusName} · ${issue.priorityName} · ${issue.projectName}",
                            fontFamily = SpaceMonoFamily,
                            fontSize = 9.5.sp,
                            color = p.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(26.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Fechar",
                            tint = p.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                // 2x2 Quick Actions Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickActionTileButton(
                        label = "Em andamento",
                        icon = Icons.Rounded.PlayArrow,
                        accent = blue,
                        enabled = !alreadyInProgress,
                        palette = p,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onMoveToInProgress()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionTileButton(
                        label = "Marcar resolvida",
                        icon = Icons.Rounded.CheckCircle,
                        accent = p.positive,
                        enabled = true,
                        palette = p,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onMarkResolved()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickActionTileButton(
                        label = "Pomodoro 25m",
                        icon = Icons.Rounded.Timer,
                        accent = p.accent,
                        enabled = true,
                        palette = p,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onStartPomodoro()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionTileButton(
                        label = "Copiar #ID e título",
                        icon = Icons.Rounded.ContentCopy,
                        accent = p.warning,
                        enabled = true,
                        palette = p,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(
                                ClipData.newPlainText("Redmine", "#${issue.id} - ${issue.subject}"),
                            )
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                // Footer shortcuts
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterPillSmall(
                        label = "Apontar horas",
                        selected = false,
                        accent = p.warning,
                        textColor = p.textPrimary,
                        tile = p.tile,
                        border = p.border,
                        icon = Icons.Rounded.Schedule,
                        onClick = {
                            onDismiss()
                            onOpenQuickLog()
                        },
                    )
                    FilterPillSmall(
                        label = "Abrir detalhes",
                        selected = true,
                        accent = p.accent,
                        textColor = p.textPrimary,
                        tile = p.tile,
                        border = p.border,
                        onClick = {
                            onDismiss()
                            onOpenDetail()
                        },
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) {
                        Text("Fechar", color = p.textSecondary, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTileButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    enabled: Boolean,
    palette: ModalPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (enabled) accent.copy(alpha = 0.14f) else palette.tile.copy(alpha = 0.5f))
            .border(
                BorderStroke(0.9.dp, if (enabled) accent.copy(alpha = 0.55f) else palette.border),
                RoundedCornerShape(12.dp),
            )
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) accent else palette.textSecondary.copy(alpha = 0.45f),
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) palette.textPrimary else palette.textSecondary.copy(alpha = 0.45f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
