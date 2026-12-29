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
        current = prefs.restBackground
        if (!prefs.restRandomEnabled) {
            return@LaunchedEffect
        }
        val candidates = prefs.restRandomBackgrounds.ifEmpty { RestBackground.entries.toSet() }
        fun next() = candidates.filterNot { it == current }.ifEmpty { candidates.toList() }.random()
        while (true) {
            delay(prefs.restChangeInterval.millis)
            current = next()
        }
    }
    return current
}
