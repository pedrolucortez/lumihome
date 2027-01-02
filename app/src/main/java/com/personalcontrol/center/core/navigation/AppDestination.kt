package com.personalcontrol.center.core.navigation

import kotlinx.serialization.Serializable

sealed interface AppDestination {
    @Serializable data object LumiPanel : AppDestination
    @Serializable data object LumiHome : AppDestination
    @Serializable data class LumiModule(val module: String) : AppDestination
    @Serializable data object Dashboard : AppDestination
    @Serializable data class MesaPage(val destination: String) : AppDestination
    @Serializable data object StreamDeck : AppDestination
    @Serializable data object Widgets : AppDestination
    @Serializable data object Codex : AppDestination
    @Serializable data object Spotify : AppDestination
    @Serializable data object Muse : AppDestination
    @Serializable data object Dot : AppDestination
    @Serializable data class Redmine(val issueId: Int? = null) : AppDestination
    @Serializable data object Reminders : AppDestination
    @Serializable data object Settings : AppDestination
}
