package com.personalcontrol.center.feature.redmine

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.core.datastore.AppThemeStyle
import com.personalcontrol.center.core.design.IndustrialPillButton
import com.personalcontrol.center.core.design.IndustrialColors
import com.personalcontrol.center.core.design.IndustrialTypography
import com.personalcontrol.center.core.design.LocalAppThemeStyle
import com.personalcontrol.center.core.design.MesaOptionalFrame
import com.personalcontrol.center.core.design.MesaDestination
import com.personalcontrol.center.core.design.MesaText
import com.personalcontrol.center.core.design.MesaPill
import com.personalcontrol.center.core.design.ScreenCompactHeader
import com.personalcontrol.center.core.design.StandByColors
import com.personalcontrol.center.core.design.StandByFilterPill
import com.personalcontrol.center.core.design.StandByTypography
import com.personalcontrol.center.core.design.StandByWidgetCard
import com.personalcontrol.center.domain.model.RedmineDailyTask
import com.personalcontrol.center.domain.model.RedmineTimeActivity
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val DAILY_SHORT_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val DAILY_DAY_MONTH_FMT = DateTimeFormatter.ofPattern("dd/MM")
private val DAILY_WEEKDAY_FMT = DateTimeFormatter.ofPattern("EEE", Locale.forLanguageTag("pt-BR"))

internal fun formatDailyHoursShortDate(date: LocalDate): String =
    date.format(DAILY_SHORT_DATE_FMT)

internal fun formatDailyHoursDateLabel(
    date: LocalDate,
    today: LocalDate = LocalDate.now(),
): String {
    val weekday = date.format(DAILY_WEEKDAY_FMT).replace(".", "").replaceFirstChar { it.uppercase() }
    return when (date) {
        today -> "Hoje · $weekday, ${date.format(DAILY_DAY_MONTH_FMT)}"
        today.minusDays(1) -> "Ontem · $weekday, ${date.format(DAILY_DAY_MONTH_FMT)}"
        today.minusDays(2) -> "Anteontem · $weekday, ${date.format(DAILY_DAY_MONTH_FMT)}"
        else -> "$weekday, ${date.format(DAILY_SHORT_DATE_FMT)}"
    }
}

private data class DailyTask(val id: Int, val title: String, val project: String)

private enum class DailyHoursPage { SUMMARY, TASKS, EXTRAS, ENTRY }

private enum class ExtraWork(val label: String, val comment: String, val keywords: List<String>) {
    TEAM("Acompanhamento de equipe", "Pareado com equipe", listOf("acompanhamento", "equipe")),
    TESTING("Testar funcionalidades da sprint", "Testando funcionalidades", listOf("executar a rotina de testes padrao da sprint")),
}

private fun ExtraWork.matchesTitle(title: String): Boolean {
    val normalized = Normalizer.normalize(title, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase(Locale.ROOT)
    return keywords.all { normalized.contains(it) }
}

private data class HoursColors(
    val accent: Color,
    val text: Color,
    val muted: Color,
    val background: Color,
    val track: Color,
)

@Composable
private fun hoursColors(): HoursColors {
    if (LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED) {
        return HoursColors(
            IndustrialColors.Orange, IndustrialColors.TextPrimary, IndustrialColors.TextMuted,
            IndustrialColors.BgPure, IndustrialColors.Track,
        )
    }
    return HoursColors(
        StandByColors.RedmineAccent, StandByColors.TextPrimary, StandByColors.TextSecondary,
        StandByColors.BgPrimary, StandByColors.BorderSubtle,
    )
}

@Composable
private fun hoursTitleStyle(): TextStyle {
    if (LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED) {
        return IndustrialTypography.titleMd
    }
    return StandByTypography.titleMedium
}

@Composable
private fun hoursBodyStyle(): TextStyle {
    if (LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED) {
        return IndustrialTypography.bodyMd
    }
    return StandByTypography.bodyMedium
}

@Composable
fun RedmineDailyHoursScreen(
    state: RedmineDetailUiState,
    viewModel: RedmineDetailViewModel,
    onDismiss: () -> Unit,
) {
    val daily by viewModel.dailyHours.collectAsStateWithLifecycle()
    val colors = hoursColors().copy(accent = RedmineGreen, text = Color(0xFFE0E6ED), muted = RedmineMuted, background = RedmineBg, track = Color(0xFF333A40))
    var page by remember { mutableStateOf(DailyHoursPage.SUMMARY) }
    var task by remember { mutableStateOf<DailyTask?>(null) }
    var extraWork by remember { mutableStateOf<ExtraWork?>(null) }
    var submitting by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    val navigateBack = {
        if (!submitting) {
            when (page) {
                DailyHoursPage.SUMMARY -> onDismiss()
                DailyHoursPage.TASKS -> page = DailyHoursPage.SUMMARY
                DailyHoursPage.EXTRAS -> page = DailyHoursPage.SUMMARY
                DailyHoursPage.ENTRY -> page = if (extraWork != null) DailyHoursPage.EXTRAS else DailyHoursPage.TASKS
            }
        }
    }
    val today = remember { LocalDate.now() }
    val selectedDate = daily.selectedDate
    val isToday = selectedDate == today
    val dateTitle = if (isToday) "Horas de hoje" else "Horas · ${formatDailyHoursShortDate(selectedDate)}"
    LaunchedEffect(Unit) { viewModel.selectDailyHoursDate(LocalDate.now()) }

    Dialog(
        onDismissRequest = navigateBack,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = colors.background) {
            MesaOptionalFrame(MesaDestination.REDMINE) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (page == DailyHoursPage.SUMMARY) {
                    RedmineReferenceHeader(navigateBack)
                } else if (LocalAppThemeStyle.current == AppThemeStyle.MESA) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MesaPill("Voltar", onClick = navigateBack)
                        MesaText(when (page) {
                            DailyHoursPage.TASKS -> "Escolher tarefa"
                            DailyHoursPage.EXTRAS -> "Trabalhos extras"
                            DailyHoursPage.ENTRY -> "Alocar horas"
                            else -> dateTitle
                        }, 19, bold = true)
                    }
                } else ScreenCompactHeader(
                    title = when (page) {
                        DailyHoursPage.SUMMARY -> dateTitle
                        DailyHoursPage.TASKS -> "Escolher tarefa"
                        DailyHoursPage.EXTRAS -> "Trabalhos extras"
                        DailyHoursPage.ENTRY -> "Alocar horas"
                    },
                    accentColor = colors.accent,
                    subtitle = "Redmine · ${formatDailyHoursShortDate(selectedDate)}",
                    onBack = navigateBack,
                )
                val pageScroll = key(page) { rememberScrollState() }
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(pageScroll),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (page) {
                        DailyHoursPage.SUMMARY -> {
                            val total = daily.entries.sumOf { it.hours }
                            DailyHoursDateSelectorBar(
                                selectedDate = selectedDate,
                                today = today,
                                colors = colors,
                                onSelectDate = { viewModel.selectDailyHoursDate(it) },
                            )
                            HoursSummaryCard(total, state.dailyHoursGoal, daily.isLoading, daily.error == null, colors,
                                onAdd = {
                                    saveError = null
                                    extraWork = null
                                    viewModel.loadTimeActivities()
                                    page = DailyHoursPage.TASKS
                                },
                                onExtras = {
                                    saveError = null
                                    viewModel.loadTimeActivities()
                                    page = DailyHoursPage.EXTRAS
                                })
                            RedmineReferencePanel {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                HoursSectionTitle(
                                    if (isToday) "Registros de hoje" else "Registros de ${formatDailyHoursShortDate(selectedDate)}",
                                    colors,
                                )
                                TextButton(onClick = {
                                    onDismiss()
                                    viewModel.openTimeHistory()
                                }) { Text("Histórico de horas", color = colors.accent) }
                                Spacer(Modifier.weight(1f))
                                Text("${daily.entries.size} apontamentos", style = hoursBodyStyle(), color = colors.muted)
                            }
                            if (daily.error != null) {
                                Text(
                                    if (isToday) "Não foi possível carregar todos os dados de hoje."
                                    else "Não foi possível carregar os dados de ${formatDailyHoursShortDate(selectedDate)}.",
                                    color = colors.muted,
                                )
                                TextButton(onClick = { viewModel.loadDailyHours(selectedDate) }) { Text("Tentar novamente", color = colors.accent) }
                            }
                            if (!daily.isLoading && daily.entries.isEmpty() && daily.error == null) {
                                StandByWidgetCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        if (isToday) "Nenhuma hora registrada hoje."
                                        else "Nenhuma hora registrada em ${formatDailyHoursShortDate(selectedDate)}.",
                                        style = hoursBodyStyle(),
                                        color = colors.muted,
                                    )
                                }
                            }
                            daily.entries.forEach { entry ->
                                val title = state.allIssues.firstOrNull { it.id == entry.issueId }?.subject ?: entry.issueName
                                val project = state.allIssues.firstOrNull { it.id == entry.issueId }?.projectName
                                StandByWidgetCard(modifier = Modifier.fillMaxWidth().clickable {
                                    val issueId = entry.issueId
                                    if (issueId != null) {
                                        viewModel.openRelatedIssue(issueId)
                                        onDismiss()
                                    }
                                }, accentColor = colors.accent, contentPadding = 12.dp) {
                                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                      Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Text(entry.issueId?.let { "#$it" } ?: "Apontamento", color = RedmineBlue)
                                                if (!project.isNullOrBlank()) Text(project, color = colors.muted)
                                                if (!entry.activityName.isNullOrBlank()) Text(entry.activityName, color = RedmineGold)
                                            }
                                            Text(title ?: "Tarefa", style = hoursBodyStyle(), color = colors.text)
                                        }
                                        Text(formatDailyHours(entry.hours), style = hoursTitleStyle(), color = colors.accent, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.width(8.dp))
                                      }
                                      if (entry.comments.isNotBlank()) {
                                          Text(entry.comments, style = hoursBodyStyle(), color = colors.muted)
                                      }
                                    }
                                }
                            }
                            }
                        }
                        DailyHoursPage.TASKS -> DailyTaskPicker(
                            issues = daily.openTasks,
                            closedToday = daily.closedToday.map { DailyTask(it.id, it.subject, it.projectName) },
                            isLoading = daily.isLoading,
                            error = daily.error,
                            onRetry = { viewModel.loadDailyHours(selectedDate) },
                            colors = colors,
                            onSelect = {
                                task = it
                                extraWork = null
                                saveError = null
                                page = DailyHoursPage.ENTRY
                            },
                        )
                        DailyHoursPage.EXTRAS -> {
                            val candidates = remember(state.allIssues, state.sprintName, daily.sprintTasks) {
                                val cached = state.allIssues.filter {
                                    state.sprintName != null && it.versionName == state.sprintName
                                }.map { DailyTask(it.id, it.subject, it.projectName) }
                                (daily.sprintTasks.map { DailyTask(it.id, it.subject, it.projectName) } + cached)
                                    .distinctBy { it.id }
                            }
                            HoursSectionTitle("Selecione a tarefa da sprint", colors)
                            ExtraWork.entries.forEach { work ->
                                val match = candidates.firstOrNull { work.matchesTitle(it.title) }
                                HoursActionCard(
                                    label = work.label,
                                    detail = if (match == null) "Tarefa não encontrada" else "#${match.id} · ${work.comment}",
                                    onClick = if (match == null) null else {
                                        {
                                            task = match
                                            extraWork = work
                                            saveError = null
                                            page = DailyHoursPage.ENTRY
                                        }
                                    },
                                )
                            }
                            if (daily.isLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.accent)
                            TextButton(onClick = { viewModel.loadDailyHours(selectedDate) }) { Text("Atualizar tarefas", color = colors.accent) }
                        }
                        DailyHoursPage.ENTRY -> {
                            val selected = task
                            if (selected != null) {
                                DailyHoursEntryForm(
                                    task = selected,
                                    selectedDate = selectedDate,
                                    today = today,
                                    activities = state.timeActivities,
                                    submitting = submitting,
                                    error = saveError,
                                    presetComment = extraWork?.comment,
                                    remainingHours = if (extraWork != null && !daily.isLoading && daily.error == null) {
                                        (state.dailyHoursGoal - daily.entries.sumOf { it.hours }).coerceAtLeast(0.0)
                                    } else null,
                                    colors = colors,
                                    onSelectDate = { viewModel.selectDailyHoursDate(it) },
                                    onChangeTask = {
                                        page = if (extraWork != null) DailyHoursPage.EXTRAS else DailyHoursPage.TASKS
                                    },
                                    onSave = { hours, comments, activity ->
                                        submitting = true
                                        saveError = null
                                        viewModel.submitTimeEntry(
                                            issueId = selected.id,
                                            hoursText = hours,
                                            comments = comments,
                                            activityId = activity,
                                            spentOn = selectedDate,
                                            onSuccess = {
                                                submitting = false
                                                extraWork = null
                                                page = DailyHoursPage.SUMMARY
                                            },
                                            onFailure = {
                                                submitting = false
                                                saveError = "Não foi possível registrar as horas. Tente novamente."
                                            },
                                        )
                                    },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            }
        }
    }
}

@Composable
private fun DailyHoursDateSelectorBar(
    selectedDate: LocalDate,
    today: LocalDate,
    colors: HoursColors,
    onSelectDate: (LocalDate) -> Unit,
) {
    val context = LocalContext.current
    val openDatePicker = {
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                onSelectDate(LocalDate.of(year, month + 1, dayOfMonth))
            },
            selectedDate.year,
            selectedDate.monthValue - 1,
            selectedDate.dayOfMonth,
        ).show()
    }
    RedmineReferencePanel {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = { onSelectDate(selectedDate.minusDays(1)) }) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Dia anterior", tint = colors.text)
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.accent.copy(alpha = 0.14f))
                        .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .clickable(onClick = openDatePicker)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.accent)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatDailyHoursDateLabel(selectedDate, today),
                        style = hoursTitleStyle(),
                        color = colors.text,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                IconButton(onClick = { onSelectDate(selectedDate.plusDays(1)) }) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Próximo dia", tint = colors.text)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StandByFilterPill(
                    label = "Hoje",
                    selected = selectedDate == today,
                    accentColor = colors.accent,
                    onClick = { onSelectDate(today) },
                )
                StandByFilterPill(
                    label = "Ontem",
                    selected = selectedDate == today.minusDays(1),
                    accentColor = colors.accent,
                    onClick = { onSelectDate(today.minusDays(1)) },
                )
                StandByFilterPill(
                    label = "Anteontem",
                    selected = selectedDate == today.minusDays(2),
                    accentColor = colors.accent,
                    onClick = { onSelectDate(today.minusDays(2)) },
                )
                StandByFilterPill(
                    label = "Escolher data",
                    selected = selectedDate !in listOf(today, today.minusDays(1), today.minusDays(2)),
                    accentColor = colors.accent,
                    onClick = openDatePicker,
                )
            }
        }
    }
}

@Composable
private fun HoursSummaryCard(total: Double, goal: Double, loading: Boolean, hasData: Boolean, colors: HoursColors, onAdd: () -> Unit, onExtras: () -> Unit) {
    RedmineReferencePanel {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("META DIÁRIA DO TURNO", style = StandByTypography.labelMedium, color = colors.muted)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (loading) "Carregando…" else if (!hasData) "Horas indisponíveis" else formatDailyHours(total),
                            style = hoursTitleStyle().copy(fontSize = 25.sp, lineHeight = 30.sp), color = colors.accent, fontWeight = FontWeight.Bold)
                        Text("  /  ${formatDailyHours(goal)}", style = hoursTitleStyle().copy(fontSize = 18.sp), color = colors.muted, fontWeight = FontWeight.SemiBold)
                        if (!loading && hasData) {
                            Text("  (faltam ${formatDailyHours((goal - total).coerceAtLeast(0.0))})", style = hoursBodyStyle(), color = RedmineGold)
                        }
                    }
                }
                IndustrialPillButton("Adicionar horas", onAdd, icon = Icons.Rounded.Add, primary = true, accentColor = RedmineGreen, large = true)
                Spacer(Modifier.width(8.dp))
                IndustrialPillButton("Trabalhos extras", onExtras, icon = Icons.Rounded.Work, active = true, accentColor = RedmineGold, large = true)
            }
            val progress = if (goal > 0) (total / goal).toFloat().coerceIn(0f, 1f) else 0f
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.weight(1f), color = colors.accent, trackColor = colors.track)
                Text("${(progress * 100).roundToInt()}%", style = hoursBodyStyle(), color = colors.accent, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun HoursSectionTitle(title: String, colors: HoursColors) {
    val style = if (LocalAppThemeStyle.current == AppThemeStyle.INDUSTRIAL_OLED) {
        IndustrialTypography.monoMd
    } else {
        StandByTypography.titleSmall
    }
    Text(title, style = style, color = colors.text, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun HoursActionCard(
    label: String,
    detail: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = hoursColors()
    StandByWidgetCard(
        modifier = modifier.fillMaxWidth(),
        accentColor = colors.accent,
        onClick = onClick,
        contentPadding = 12.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(label, style = hoursTitleStyle(), color = if (onClick == null) colors.muted else colors.text)
                if (detail != null) Text(detail, style = hoursBodyStyle(), color = colors.muted)
            }
        }
    }
}

@Composable
private fun DailyTaskPicker(
    issues: List<RedmineDailyTask>,
    closedToday: List<DailyTask>,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    colors: HoursColors,
    onSelect: (DailyTask) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    fun matches(task: DailyTask): Boolean {
        val search = query.trim().removePrefix("#")
        if (search.isBlank()) return true
        if (task.id.toString().contains(search)) return true
        if (task.title.contains(search, ignoreCase = true)) return true
        return task.project.contains(search, ignoreCase = true)
    }
    val inProgress = issues.filter {
        it.statusName.contains("andamento", ignoreCase = true) || it.statusName.contains("progress", ignoreCase = true)
    }
    val progressIds = inProgress.map { it.id }.toSet()
    val groups = listOf(
        "Em andamento" to inProgress.map { DailyTask(it.id, it.subject, it.projectName) },
        "Abertas" to issues.filterNot { it.id in progressIds }.map { DailyTask(it.id, it.subject, it.projectName) },
        "Fechadas hoje" to closedToday,
    )
    OutlinedTextField(
        value = query, onValueChange = { query = it },
        label = { Text("Buscar por ID ou título") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
    )
    if (isLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.accent)
    if (error != null) {
        Text("Não foi possível carregar todos os dados de hoje.", color = colors.muted)
        TextButton(onClick = onRetry) { Text("Tentar novamente", color = colors.accent) }
    }
    groups.forEach { (label, tasks) ->
        val filtered = tasks.filter(::matches)
        if (filtered.isNotEmpty()) {
            HoursSectionTitle(label, colors)
            filtered.forEach { item ->
                HoursActionCard(
                    label = "#${item.id} · ${item.title}", detail = item.project,
                    onClick = { onSelect(item) },
                )
            }
        }
    }
    if (!isLoading && groups.none { (_, tasks) -> tasks.any(::matches) }) {
        Text("Nenhuma tarefa encontrada.", color = colors.muted)
    }
}

@Composable
private fun DailyHoursEntryForm(
    task: DailyTask,
    selectedDate: LocalDate,
    today: LocalDate,
    activities: List<RedmineTimeActivity>,
    submitting: Boolean,
    error: String?,
    presetComment: String?,
    remainingHours: Double?,
    colors: HoursColors,
    onSelectDate: (LocalDate) -> Unit,
    onChangeTask: () -> Unit,
    onSave: (String, String, Int?) -> Unit,
) {
    val context = LocalContext.current
    var hours by remember(task.id) { mutableStateOf("1.0") }
    var comments by remember(task.id, presetComment) { mutableStateOf(presetComment.orEmpty()) }
    var activityId by remember(activities) {
        mutableStateOf(activities.firstOrNull { it.isDefault }?.id ?: activities.firstOrNull()?.id)
    }
    StandByWidgetCard(modifier = Modifier.fillMaxWidth(), accentColor = colors.accent) {
        Text("Tarefa selecionada", style = StandByTypography.labelMedium, color = colors.muted)
        Text("#${task.id} · ${task.title}", style = hoursTitleStyle(), color = colors.text)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(14.dp), tint = colors.accent)
                Text(
                    text = "Data: ${formatDailyHoursDateLabel(selectedDate, today)}",
                    style = hoursBodyStyle(),
                    color = colors.accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Row {
                TextButton(onClick = {
                    DatePickerDialog(
                        context,
                        { _, year, month, dayOfMonth ->
                            onSelectDate(LocalDate.of(year, month + 1, dayOfMonth))
                        },
                        selectedDate.year,
                        selectedDate.monthValue - 1,
                        selectedDate.dayOfMonth,
                    ).show()
                }) { Text("Alterar dia", color = colors.accent) }
                TextButton(onClick = onChangeTask) { Text("Trocar tarefa", color = colors.accent) }
            }
        }
    }
    HoursSectionTitle("Duração", colors)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf("15 min" to "0.25", "30 min" to "0.5", "1 h" to "1.0", "2 h" to "2.0").forEach { (label, value) ->
            StandByFilterPill(label = label, selected = hours == value, accentColor = colors.accent, onClick = { hours = value })
        }
    }
    if (remainingHours != null && remainingHours > 0) {
        val minutes = (remainingHours * 60).roundToInt()
        StandByFilterPill(
            label = "Restante ${minutes / 60}h${(minutes % 60).toString().padStart(2, '0')}",
            selected = false, accentColor = colors.accent,
            onClick = { hours = String.format(Locale.US, "%.2f", remainingHours) },
        )
    }
    OutlinedTextField(
        value = hours, onValueChange = { hours = it },
        label = { Text("Horas") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
    )
    if (activities.isNotEmpty()) {
        HoursSectionTitle("Atividade", colors)
        RedmineActivityChipsRow(activities = activities, selectedActivityId = activityId, accent = colors.accent, onSelect = { activityId = it })
    }
    OutlinedTextField(
        value = comments, onValueChange = { comments = it },
        label = { Text("Observação") }, modifier = Modifier.fillMaxWidth(),
    )
    if (error != null) Text(error, color = colors.accent)
    val validHours = hours.replace(",", ".").toDoubleOrNull()
    Button(
        modifier = Modifier.fillMaxWidth(),
        enabled = !submitting && validHours != null && validHours > 0,
        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.background),
        onClick = { onSave(hours, comments, activityId) },
    ) {
        Icon(Icons.Rounded.Schedule, contentDescription = null)
        Text(if (submitting) "Salvando…" else "Alocar horas")
    }
}

private fun formatDailyHours(hours: Double): String {
    val minutes = (hours * 60).roundToInt().coerceAtLeast(0)
    return "${minutes / 60}h${(minutes % 60).toString().padStart(2, '0')}"
}
