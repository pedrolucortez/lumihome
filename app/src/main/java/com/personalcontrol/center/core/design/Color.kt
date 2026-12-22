package com.personalcontrol.center.core.design

import androidx.compose.ui.graphics.Color
import com.personalcontrol.center.core.common.ServiceType

object StandByColors {
    val BgPrimary = Color(0xFF000000)
    val SurfacePrimary = Color(0xFF141417)
    val SurfaceSecondary = Color(0xFF1C1C21)
    val SurfaceElevated = Color(0xFF222228)
    val BorderSubtle = Color(0xFF29292F)
    val BorderHighlight = Color(0xFF3A3A44)

    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFF92929C)
    val TextTertiary = Color(0xFF63636D)

    val CodexAccent = Color(0xFFA78BFA)
    val SpotifyAccent = Color(0xFF1DB954)
    val MuseAccent = Color(0xFFF59E0B)
    val DotAccent = Color(0xFF38BDF8)
    val AgendaAccent = Color(0xFFA78BFA)
    val RedmineAccent = Color(0xFFEF6B6B)
    val RemindersAccent = Color(0xFF34D399)

    val Warning = Color(0xFFF59E0B)
    val Danger = Color(0xFFEF6B6B)
    val Success = Color(0xFF34D399)

    fun accentFor(service: ServiceType): Color = when (service) {
        ServiceType.CODEX -> CodexAccent
        ServiceType.SPOTIFY -> SpotifyAccent
        ServiceType.MUSE -> MuseAccent
        ServiceType.DOT -> DotAccent
        ServiceType.CALENDAR -> AgendaAccent
        ServiceType.REDMINE -> RedmineAccent
        ServiceType.REMINDERS -> RemindersAccent
    }
}
