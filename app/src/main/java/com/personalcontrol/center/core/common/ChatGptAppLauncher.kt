package com.personalcontrol.center.core.common

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import com.personalcontrol.center.domain.model.CalendarEvent
import com.personalcontrol.center.domain.model.RedmineIssue
import com.personalcontrol.center.domain.model.Reminder
import com.personalcontrol.center.domain.model.withoutPasswordList
import com.personalcontrol.center.integrations.gmail.GmailAlertSnapshot
import com.personalcontrol.center.integrations.weather.WeatherSnapshot

/**
 * Integrates directly with the installed ChatGPT Android app (com.openai.chatgpt)
 * using zero API keys or extra billing.
 */
object ChatGptAppLauncher {
    const val CHATGPT_PACKAGE = "com.openai.chatgpt"

    fun openApp(context: Context): Boolean {
        val launched = runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(CHATGPT_PACKAGE)
                ?: return@runCatching false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (launched) return true
        return runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://chatgpt.com"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            true
        }.getOrDefault(false)
    }

    fun openVoiceAssistant(context: Context): Boolean {
        val assistLaunched = runCatching {
            val intent = Intent(Intent.ACTION_ASSIST).apply {
                setPackage(CHATGPT_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        return if (assistLaunched) true else openApp(context)
    }

    fun sendPrompt(context: Context, prompt: String): Boolean {
        val clean = prompt.trim()
        if (clean.isEmpty()) return openApp(context)
        val encoded = Uri.encode(clean)

        val deepLinkOk = runCatching {
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://chatgpt.com/?q=$encoded"),
            ).apply {
                setPackage(CHATGPT_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (deepLinkOk) return true

        val sendOk = runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, clean)
                setPackage(CHATGPT_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (sendOk) return true

        return runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://chatgpt.com/?q=$encoded"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            true
        }.getOrDefault(false)
    }

    fun buildVoicePromptIntent(): Intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Pergunte ao ChatGPT...")
        }

    fun buildDailySummaryPrompt(
        events: List<CalendarEvent>,
        issues: List<RedmineIssue>,
        reminders: List<Reminder>,
        weather: WeatherSnapshot? = null,
        gmail: GmailAlertSnapshot? = null,
    ): String {
        val eventLines = events.take(5).joinToString("\n") { event ->
            val time = if (event.isAllDay) "Dia inteiro" else TimeFormatters.formatClock(event.startTimeMs)
            "- $time: ${event.title}"
        }.ifBlank { "- Nenhum compromisso listado" }

        val issueLines = issues.take(6).joinToString("\n") { issue ->
            "- #${issue.id} (${issue.statusName}, ${issue.priorityName}): ${issue.subject}"
        }.ifBlank { "- Nenhuma tarefa aberta" }

        // A lista "senha" nunca vai para o prompt (é enviado a um app externo).
        val reminderLines = reminders.withoutPasswordList().filter { !it.isCompleted }.take(6).joinToString("\n") { rem ->
            "- ${rem.title} (${rem.dueTimeLabel ?: "Hoje"})"
        }.ifBlank { "- Nenhum lembrete pendente" }

        return buildString {
            appendLine("Resuma meu dia de forma direta e sugira a melhor ordem de prioridades:")
            if (weather != null) {
                appendLine()
                appendLine("Clima:")
                appendLine("- ${weather.tempC}° (${weather.conditionLabel}) em ${weather.city}")
            }
            appendLine()
            appendLine("Agenda:")
            appendLine(eventLines)
            appendLine()
            appendLine("Redmine (sprint atual):")
            appendLine(issueLines)
            appendLine()
            appendLine("Lembretes pendentes:")
            appendLine(reminderLines)
            if (gmail != null && gmail.unreadCount > 0) {
                appendLine()
                appendLine("Gmail (${gmail.unreadCount} não lidos):")
                gmail.items.take(3).forEach { email ->
                    appendLine("- ${email.sender}: ${email.subject}")
                }
            }
        }.trim()
    }

    fun buildSprintPriorityPrompt(issues: List<RedmineIssue>): String {
        val lines = issues.take(8).joinToString("\n") { issue ->
            val due = issue.dueDateMs?.let { ", prazo ${TimeFormatters.formatShortDate(it)}" }.orEmpty()
            "- #${issue.id} [${issue.statusName} | ${issue.priorityName}$due]: ${issue.subject}"
        }.ifBlank { "- Nenhuma tarefa aberta na sprint" }

        return buildString {
            appendLine("Analise minhas tarefas abertas da sprint no Redmine e sugira a ordem ideal de execução hoje, justificando riscos:")
            appendLine()
            appendLine(lines)
        }.trim()
    }

    fun buildNextMeetingPrompt(events: List<CalendarEvent>, nowMs: Long): String {
        val next = events
            .filter { !it.isAllDay && it.endTimeMs > nowMs }
            .minByOrNull { it.startTimeMs }
            ?: events.firstOrNull()
        return if (next != null) {
            val time = if (next.isAllDay) "Dia inteiro" else {
                "${TimeFormatters.formatClock(next.startTimeMs)} – ${TimeFormatters.formatClock(next.endTimeMs)}"
            }
            buildString {
                appendLine("Me ajude a preparar rapidamente minha próxima reunião:")
                appendLine("- Título: ${next.title}")
                appendLine("- Horário: $time")
                if (!next.location.isNullOrBlank()) appendLine("- Local: ${next.location}")
                appendLine()
                appendLine("Sugira uma pauta curta, 3 pontos-chave para levar e perguntas objetivas.")
            }.trim()
        } else {
            "Não tenho reuniões listadas agora. Sugira uma revisão rápida do dia para me preparar para os próximos compromissos."
        }
    }
}

/**
 * Integrates with Muse from Meta (com.facebook.aura), falling back to standalone
 * Meta AI (com.facebook.stella) or a dark Chrome Custom Tab at https://agent.meta.ai/.
 */
object MetaAiAppLauncher {
    const val MUSE_PACKAGE = "com.facebook.aura"
    const val META_AI_PACKAGE = "com.facebook.stella"
    private const val MUSE_URL = "https://agent.meta.ai/"

    fun openApp(context: Context): Boolean {
        for (pkg in listOf(MUSE_PACKAGE, META_AI_PACKAGE)) {
            val launched = runCatching {
                val intent = context.packageManager.getLaunchIntentForPackage(pkg)
                    ?: return@runCatching false
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) return true
        }
        return openInCustomTab(context, MUSE_URL)
    }

    fun openVoiceAssistant(context: Context): Boolean {
        val voiceLaunched = runCatching {
            val intent = Intent("com.facebook.aura.action.START_VOICE_CALL").apply {
                setPackage(MUSE_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        return if (voiceLaunched) true else openApp(context)
    }

    fun sendPrompt(context: Context, prompt: String): Boolean {
        val clean = prompt.trim()
        if (clean.isEmpty()) return openApp(context)

        // Always copy prompt to clipboard so user can paste even if target ignores EXTRA_TEXT/?q=.
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("Muse Prompt", clean))
        }

        for (pkg in listOf(MUSE_PACKAGE, META_AI_PACKAGE)) {
            val sendOk = runCatching {
                val hasApp = context.packageManager.getLaunchIntentForPackage(pkg) != null
                if (!hasApp) return@runCatching false
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, clean)
                    setPackage(pkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (sendOk) return true
        }

        val encoded = Uri.encode(clean)
        return openInCustomTab(context, "$MUSE_URL?q=$encoded")
    }

    fun buildVoicePromptIntent(): Intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Pergunte ao Muse...")
        }

    private fun openInCustomTab(context: Context, url: String): Boolean {
        val customTabOk = runCatching {
            val darkParams = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(Color.BLACK)
                .setNavigationBarColor(Color.BLACK)
                .build()
            val customTabsIntent = CustomTabsIntent.Builder()
                .setDefaultColorSchemeParams(darkParams)
                .setShowTitle(true)
                .build()
            customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            customTabsIntent.launchUrl(context, Uri.parse(url))
            true
        }.getOrDefault(false)
        if (customTabOk) return true

        return runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            true
        }.getOrDefault(false)
    }
}
