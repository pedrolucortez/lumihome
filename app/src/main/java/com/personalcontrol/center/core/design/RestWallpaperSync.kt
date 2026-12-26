package com.personalcontrol.center.core.design

import androidx.compose.runtime.*
import com.personalcontrol.center.core.datastore.RestBackground
import com.personalcontrol.center.core.datastore.UserPreferences
import kotlinx.coroutines.delay

/** Fundo compartilhado pelo descanso e pelas telas que o seguem. */
val LocalRestWallpaper = staticCompositionLocalOf { RestBackground.DESK }

@Composable
fun rememberRestWallpaper(prefs: UserPreferences): RestBackground {
    var current by remember { mutableStateOf(prefs.restBackground) }
    LaunchedEffect(prefs.restBackground, prefs.restRandomEnabled, prefs.restChangeInterval, prefs.restRandomBackgrounds) {
        if (!prefs.restRandomEnabled) {
            current = prefs.restBackground
            return@LaunchedEffect
        }
        val candidates = prefs.restRandomBackgrounds.ifEmpty { RestBackground.entries.toSet() }
        fun next() = candidates.filterNot { it == current }.ifEmpty { candidates.toList() }.random()
        current = next()
        while (true) {
            delay(prefs.restChangeInterval.millis)
            current = next()
        }
    }
    return if (!prefs.restRandomEnabled) prefs.restBackground
        else current.takeIf { it in prefs.restRandomBackgrounds } ?: prefs.restBackground
}
