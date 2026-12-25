package com.personalcontrol.center.feature.reminders

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.core.design.GeistFamily
import com.personalcontrol.center.core.design.IndustrialColors
import com.personalcontrol.center.core.design.IndustrialDetailHeader
import com.personalcontrol.center.core.design.IndustrialPillButton
import com.personalcontrol.center.core.design.IndustrialScreenFrame
import com.personalcontrol.center.core.design.MesaOrIndustrialFrame
import com.personalcontrol.center.core.design.MesaDestination
import com.personalcontrol.center.core.design.MesaColors
import com.personalcontrol.center.core.design.LocalAppThemeStyle
import com.personalcontrol.center.core.datastore.AppThemeStyle
import com.personalcontrol.center.core.design.IndustrialTypography
import com.personalcontrol.center.core.design.SpaceMonoFamily
import com.personalcontrol.center.domain.model.Reminder
import com.personalcontrol.center.domain.model.ReminderPriority
import kotlinx.coroutines.delay

fun buildVoiceReminderIntent(): Intent =
    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
        putExtra(RecognizerIntent.EXTRA_PROMPT, "Diga o lembrete...")
    }

@Composable
fun RemindersScreen(
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    viewModel: RemindersViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }
    var pendingDeleteReminder by remember { mutableStateOf<Reminder?>(null) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                viewModel.addVoiceReminder(spoken)
            }
        }
    }

    LaunchedEffect(state.feedbackMessage) {
        if (state.feedbackMessage != null) {
            delay(2_800L)
            viewModel.clearFeedback()
        }
    }

    val filteredReminders = remember(state.reminders, state.filter) {
        when (state.filter) {
            ReminderFilter.ALL -> state.reminders
            ReminderFilter.PENDING -> state.reminders.filter { !it.isCompleted }
            ReminderFilter.COMPLETED -> state.reminders.filter { it.isCompleted }
        }
    }
    val completedCount = remember(state.reminders) { state.reminders.count { it.isCompleted } }
    val pendingCount = state.reminders.size - completedCount
    val progress = if (state.reminders.isEmpty()) 0f else completedCount.toFloat() / state.reminders.size.toFloat()

    MesaOrIndustrialFrame(MesaDestination.AGENDA, contentPadding = 10.dp) {
        IndustrialDetailHeader(
            onBack = onBack,
            title = "LEMBRETES",
            leadingIcon = Icons.Rounded.Checklist,
            leadingIconTint = if (LocalAppThemeStyle.current == AppThemeStyle.MESA) MesaColors.Green else IndustrialColors.Gold,
            subtitle = if (state.isAppleSynced) {
                "APPLE · SYNC · $pendingCount pendentes"
            } else {
                "LOCAL · $pendingCount pendentes"
            },
            trailing = {
                IndustrialPillButton(
                    label = "Atualizar",
                    icon = Icons.Rounded.Refresh,
                    onClick = viewModel::refreshNow,
                    accentColor = IndustrialColors.Blue,
                )
                if (!state.isAppleSynced) {
                    IndustrialPillButton(
                        label = "Conectar Apple",
                        onClick = onOpenSettings,
                        accentColor = IndustrialColors.Green,
                    )
                }
                IndustrialPillButton(
                    label = "Por voz",
                    icon = Icons.Rounded.Mic,
                    active = true,
                    accentColor = IndustrialColors.Orange,
                    onClick = {
                        runCatching { voiceLauncher.launch(buildVoiceReminderIntent()) }
                            .onFailure {
                                viewModel.showFeedback("Reconhecimento de voz indisponível neste aparelho")
                            }
                    },
                )
                IndustrialPillButton(
                    label = "Novo",
                    icon = Icons.Rounded.Add,
                    primary = true,
                    accentColor = IndustrialColors.Gold,
                    onClick = { showAddDialog = true },
                )
            },
        )

        AnimatedVisibility(visible = state.feedbackMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(IndustrialColors.SurfaceActive)
                    .border(BorderStroke(1.dp, IndustrialColors.Gold.copy(alpha = 0.7f)), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = state.feedbackMessage.orEmpty(),
                    style = IndustrialTypography.bodySm.copy(color = IndustrialColors.TextPrimary),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ReminderFilter.entries.forEach { option ->
                    val count = when (option) {
                        ReminderFilter.ALL -> state.reminders.size
                        ReminderFilter.PENDING -> pendingCount
                        ReminderFilter.COMPLETED -> completedCount
                    }
                    IndustrialPillButton(
                        label = "${option.label} ($count)",
                        active = state.filter == option,
                        accentColor = IndustrialColors.Gold,
                        onClick = { viewModel.setFilter(option) },
                    )
                }
            }
            Text(
                text = "$completedCount/${state.reminders.size} concluídos",
                fontFamily = SpaceMonoFamily,
                fontSize = 10.sp,
                color = IndustrialColors.TextMuted,
                style = IndustrialTypography.monoSm.copy(fontFeatureSettings = "tnum"),
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape),
            color = IndustrialColors.Gold,
            trackColor = IndustrialColors.Track,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (filteredReminders.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(IndustrialColors.Surface)
                    .border(BorderStroke(1.dp, IndustrialColors.SurfaceBorder), RoundedCornerShape(14.dp))
                    .clickable { showAddDialog = true },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Nenhum lembrete aqui · toque para criar",
                    fontFamily = GeistFamily,
                    fontSize = 13.sp,
                    color = IndustrialColors.TextMuted,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                items(filteredReminders, key = { it.id }) { reminder ->
                    SwipeToDeleteReminderContainer(
                        shape = RoundedCornerShape(12.dp),
                        onRequestDelete = { pendingDeleteReminder = reminder },
                    ) {
                        ReminderRowCard(
                            reminder = reminder,
                            onToggle = { viewModel.toggleReminder(reminder) },
                            onDelete = { pendingDeleteReminder = reminder },
                        )
                    }
                }
            }
        }
    }

    pendingDeleteReminder?.let { reminder ->
        ConfirmDeleteReminderDialog(
            reminder = reminder,
            onConfirm = {
                viewModel.deleteReminder(reminder.id)
                pendingDeleteReminder = null
            },
            onDismiss = { pendingDeleteReminder = null },
        )
    }

    if (showAddDialog) {
        AddReminderModal(
            onDismiss = { showAddDialog = false },
            onConfirm = { title, timeLabel, priority ->
                viewModel.addReminder(title, timeLabel, priority)
                showAddDialog = false
            },
            onVoiceError = viewModel::showFeedback,
        )
    }
}

@Composable
private fun ReminderRowCard(
    reminder: Reminder,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val accentColor = when {
        reminder.isCompleted -> IndustrialColors.TextDim.copy(alpha = 0.35f)
        reminder.priority == ReminderPriority.URGENT -> IndustrialColors.Danger
        reminder.priority == ReminderPriority.HIGH -> IndustrialColors.Orange
        reminder.priority == ReminderPriority.MEDIUM -> IndustrialColors.Gold
        else -> IndustrialColors.Blue
    }
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(IndustrialColors.Surface)
            .border(BorderStroke(1.dp, IndustrialColors.SurfaceBorder), shape)
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (reminder.isCompleted) IndustrialColors.Gold else Color.Transparent)
                .border(
                    width = 1.5.dp,
                    color = if (reminder.isCompleted) IndustrialColors.Gold else IndustrialColors.TextDim,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (reminder.isCompleted) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Concluído",
                    tint = IndustrialColors.BgPure,
                    modifier = Modifier.size(13.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Box(
            modifier = Modifier
                .width(3.dp)
                .height(26.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accentColor),
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = reminder.title,
                fontFamily = GeistFamily,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = if (reminder.isCompleted) IndustrialColors.TextDim else IndustrialColors.TextPrimary,
                textDecoration = if (reminder.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = reminder.dueTimeLabel?.takeIf(String::isNotBlank) ?: "Hoje",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 10.sp,
                    color = IndustrialColors.TextMuted,
                )
                Text(
                    text = reminder.priority.label.uppercase(),
                    fontFamily = SpaceMonoFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (reminder.isCompleted) IndustrialColors.TextDim else accentColor,
                )
                if (reminder.description.isNotBlank()) {
                    Text(
                        text = reminder.description,
                        fontFamily = GeistFamily,
                        fontSize = 10.5.sp,
                        color = IndustrialColors.TextDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        IconButton(
            onClick = onDelete,
            modifier = Modifier.size(30.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Excluir lembrete",
                tint = IndustrialColors.TextDim,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun AddReminderModal(
    onDismiss: () -> Unit,
    onConfirm: (title: String, timeLabel: String, priority: ReminderPriority) -> Unit,
    onVoiceError: (String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var timeLabel by remember { mutableStateOf("Hoje") }
    var priority by remember { mutableStateOf(ReminderPriority.MEDIUM) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                title = spoken
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = IndustrialColors.Surface,
        titleContentColor = IndustrialColors.TextPrimary,
        textContentColor = IndustrialColors.TextMuted,
        title = {
            Text(
                text = "Novo lembrete",
                fontFamily = GeistFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                runCatching { voiceLauncher.launch(buildVoiceReminderIntent()) }
                                    .onFailure { onVoiceError("Reconhecimento de voz indisponível") }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Ditar lembrete",
                                tint = IndustrialColors.Orange,
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = IndustrialColors.Gold,
                        unfocusedBorderColor = IndustrialColors.ScreenBorder,
                        focusedTextColor = IndustrialColors.TextPrimary,
                        unfocusedTextColor = IndustrialColors.TextPrimary,
                        focusedLabelColor = IndustrialColors.Gold,
                        unfocusedLabelColor = IndustrialColors.TextMuted,
                    ),
                )
                OutlinedTextField(
                    value = timeLabel,
                    onValueChange = { timeLabel = it },
                    label = { Text("Horário / Prazo (ex: 18:00)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = IndustrialColors.Gold,
                        unfocusedBorderColor = IndustrialColors.ScreenBorder,
                        focusedTextColor = IndustrialColors.TextPrimary,
                        unfocusedTextColor = IndustrialColors.TextPrimary,
                        focusedLabelColor = IndustrialColors.Gold,
                        unfocusedLabelColor = IndustrialColors.TextMuted,
                    ),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReminderPriority.entries.forEach { option ->
                        val selected = option == priority
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) IndustrialColors.Gold.copy(alpha = 0.2f) else IndustrialColors.PillBg,
                            border = BorderStroke(
                                1.dp,
                                if (selected) IndustrialColors.Gold else IndustrialColors.ScreenBorder,
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { priority = option },
                        ) {
                            Text(
                                text = option.label,
                                fontFamily = SpaceMonoFamily,
                                fontSize = 9.5.sp,
                                color = if (selected) IndustrialColors.Gold else IndustrialColors.TextMuted,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, timeLabel, priority) },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = IndustrialColors.Gold,
                    contentColor = IndustrialColors.BgPure,
                ),
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = IndustrialColors.TextMuted)
            }
        },
    )
}
