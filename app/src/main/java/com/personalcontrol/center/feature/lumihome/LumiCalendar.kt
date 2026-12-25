package com.personalcontrol.center.feature.lumihome

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import com.personalcontrol.center.core.design.UrbanistFamily
import com.personalcontrol.center.domain.model.CalendarEvent
import com.personalcontrol.center.domain.model.Reminder
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun LumiCalendar(events: List<CalendarEvent>, reminders: List<Reminder>) {
    val zone = ZoneId.systemDefault()
    val locale = Locale.forLanguageTag("pt-BR")
    val today = LocalDate.now(zone)
    var selectedIso by rememberSaveable { mutableStateOf(today.toString()) }
    val selected = LocalDate.parse(selectedIso)
    val month = YearMonth.from(selected)
    val first = month.atDay(1)
    val gridStart = first.minusDays((first.dayOfWeek.value % 7).toLong())
    val weeks = ((first.dayOfWeek.value % 7) + month.lengthOfMonth() + 6) / 7
    fun selectMonth(target: YearMonth) {
        selectedIso = target.atDay(selected.dayOfMonth.coerceAtMost(target.lengthOfMonth())).toString()
    }
    fun eventsOn(day: LocalDate): List<CalendarEvent> {
        val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return events.filter { it.startTimeMs < end && it.endTimeMs > start }.sortedBy { it.startTimeMs }
    }
    val colors = listOf(Color(0xFF8AB4F8), Color(0xFF81C995), Color(0xFFFDD663), Color(0xFFCCA8E8))
    fun eventColor(event: CalendarEvent) = colors[(event.calendarName.hashCode() and Int.MAX_VALUE) % colors.size]
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
            val cellHeight = ((maxHeight - 83.dp) / weeks).coerceIn(16.dp, 46.dp)
            Column(Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)).background(LumiSurface)
                .border(1.dp, LumiBorder, RoundedCornerShape(18.dp)).padding(9.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    LumiLabel(month.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
                        .replaceFirstChar { it.titlecase(locale) }, 16, bold = true, modifier = Modifier.weight(1f))
                    LumiChip("Hoje") { selectedIso = today.toString() }
                    listOf(false, true).forEach { next ->
                        Box(Modifier.size(27.dp).clip(CircleShape).background(LumiCard).clickable {
                            selectMonth(if (next) month.plusMonths(1) else month.minusMonths(1))
                        }, contentAlignment = Alignment.Center) {
                            Icon(if (next) Icons.Rounded.ChevronRight else Icons.Rounded.ChevronLeft,
                                if (next) "Próximo mês" else "Mês anterior", Modifier.size(19.dp), tint = LumiText)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    listOf("D", "S", "T", "Q", "Q", "S", "S").forEach {
                        Box(Modifier.weight(1f).height(20.dp), contentAlignment = Alignment.Center) {
                            LumiLabel(it, 11, LumiMuted)
                        }
                    }
                }
                repeat(weeks) { week ->
                    Row(Modifier.fillMaxWidth()) {
                        repeat(7) { column ->
                            val day = gridStart.plusDays((week * 7 + column).toLong())
                            val dayEvents = eventsOn(day)
                            Box(Modifier.weight(1f).height(cellHeight).border(0.5.dp, LumiBorder)
                                .background(if (day == selected) LumiPrimary.copy(alpha = 0.14f) else Color.Transparent)
                                .clickable { selectedIso = day.toString() }, contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(Modifier.size(23.dp).clip(CircleShape)
                                        .background(if (day == today) LumiPrimary else Color.Transparent),
                                        contentAlignment = Alignment.Center) {
                                        LumiLabel(day.dayOfMonth.toString(), 12, when {
                                            day == today -> LumiInk
                                            YearMonth.from(day) != month -> LumiMuted.copy(alpha = 0.45f)
                                            else -> LumiText
                                        }, day == selected || day == today)
                                    }
                                    if (cellHeight >= 28.dp) Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        dayEvents.take(3).forEach {
                                            Box(Modifier.size(4.dp).clip(CircleShape).background(eventColor(it)))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactAgendaPanel("Compromissos", Modifier.weight(1f)) {
                val dayEvents = eventsOn(selected)
                LumiLabel(selected.format(DateTimeFormatter.ofPattern("EEE, d 'de' MMM", locale)), 12, LumiMuted)
                if (dayEvents.isEmpty()) LumiLabel("Nenhum compromisso neste dia.", 12, LumiMuted)
                val limit = ((maxHeight.value - 64) / 34).toInt().coerceAtLeast(1)
                dayEvents.take(limit).forEach { event ->
                    val time = if (event.isAllDay) "Dia todo" else DateTimeFormatter.ofPattern("HH:mm", locale)
                        .withZone(zone).format(Instant.ofEpochMilli(event.startTimeMs))
                    AgendaLine("$time · ${event.title}", true)
                }
                if (dayEvents.size > limit) LumiLabel("+ ${dayEvents.size - limit} compromissos", 11, LumiMuted)
            }
            CompactAgendaPanel("Lembretes", Modifier.weight(1f)) {
                val pending = reminders.filterNot { it.isCompleted }
                val limit = ((maxHeight.value - 40) / 24).toInt().coerceAtLeast(1)
                if (pending.isEmpty()) LumiLabel("Nenhum lembrete pendente.", 12, LumiMuted)
                pending.take(limit).forEach { AgendaLine("• ${it.title}") }
                if (pending.size > limit) LumiLabel("+ ${pending.size - limit} lembretes", 11, LumiMuted)
            }
        }
    }
}

@Composable
private fun AgendaLine(text: String, bold: Boolean = false) {
    Text(text, fontFamily = UrbanistFamily, fontSize = 13.sp, color = LumiText,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium,
        maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun CompactAgendaPanel(title: String, modifier: Modifier, content: @Composable BoxWithConstraintsScope.() -> Unit) {
    BoxWithConstraints(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(LumiSurface)
        .border(1.dp, LumiBorder, RoundedCornerShape(18.dp)).padding(10.dp)) {
        val constraints = this
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LumiLabel(title, 16, bold = true)
            content(constraints)
        }
    }
}
