package com.personalcontrol.center.core.common

sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Error(
        val message: String,
        val code: Int? = null,
        val cause: Throwable? = null,
    ) : AppResult<Nothing>
}

enum class WidgetCategory(val displayName: String) {
    PRODUCTIVITY("Produtividade"),
    MUSIC("Música"),
    NOTIFICATIONS("Notificações"),
    ORGANIZATION("Organização"),
}

enum class ServiceType(
    val displayName: String,
    val shortName: String,
    val description: String,
    val category: WidgetCategory,
    val defaultOrder: Int,
    val isLocalOnly: Boolean = false,
) {
    CODEX(
        displayName = "Codex",
        shortName = "Codex",
        description = "Consumo diário e semanal, tokens e histórico de execuções.",
        category = WidgetCategory.PRODUCTIVITY,
        defaultOrder = 0,
    ),
    SPOTIFY(
        displayName = "Spotify",
        shortName = "Spotify",
        description = "Faixa atual, progresso em tempo real e controles de reprodução.",
        category = WidgetCategory.MUSIC,
        defaultOrder = 1,
    ),
    MUSE(
        displayName = "Muse",
        shortName = "Muse",
        description = "Alertas, notificações e eventos recebidos por webhook ou push.",
        category = WidgetCategory.NOTIFICATIONS,
        defaultOrder = 2,
    ),
    DOT(
        displayName = "Dot — ChatGPT",
        shortName = "Dot",
        description = "Resumos recentes, notas de voz e transcrições.",
        category = WidgetCategory.NOTIFICATIONS,
        defaultOrder = 3,
    ),
    CALENDAR(
        displayName = "Agenda",
        shortName = "Agenda",
        description = "Calendário do dia e próximos compromissos em ordem cronológica.",
        category = WidgetCategory.ORGANIZATION,
        defaultOrder = 4,
    ),
    REDMINE(
        displayName = "Redmine",
        shortName = "Redmine",
        description = "Projetos, tarefas abertas, prioridades, prazos e atividades.",
        category = WidgetCategory.PRODUCTIVITY,
        defaultOrder = 5,
    ),
    REMINDERS(
        displayName = "Lembretes",
        shortName = "Lembretes",
        description = "Checklist pessoal offline-first com prioridades e horários.",
        category = WidgetCategory.ORGANIZATION,
        defaultOrder = 6,
        isLocalOnly = true,
    ),
}
