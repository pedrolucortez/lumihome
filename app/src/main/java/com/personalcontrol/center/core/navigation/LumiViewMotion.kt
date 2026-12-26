package com.personalcontrol.center.core.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.toRoute

internal val LumiSpringCurve = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

internal fun primaryIndex(entry: NavBackStackEntry): Int? = when {
    entry.destination.hasRoute<AppDestination.LumiPanel>() -> 0
    entry.destination.hasRoute<AppDestination.LumiHome>() -> 1
    entry.destination.hasRoute<AppDestination.LumiModule>() -> when (
        runCatching { entry.toRoute<AppDestination.LumiModule>().module }.getOrNull()
    ) {
        "timer" -> 2
        "musica" -> 3
        else -> null
    }
    else -> null
}

internal fun isLumi(entry: NavBackStackEntry): Boolean =
    entry.destination.hasRoute<AppDestination.LumiPanel>() ||
        entry.destination.hasRoute<AppDestination.LumiHome>() ||
        entry.destination.hasRoute<AppDestination.LumiModule>()

internal fun lumiEnter(from: NavBackStackEntry, to: NavBackStackEntry, motion: Boolean): EnterTransition {
    if (!motion) return fadeIn(tween(150))
    if (!isLumi(from) || !isLumi(to)) return fadeIn(tween(380, easing = LumiSpringCurve))
    val a = primaryIndex(from)
    val b = primaryIndex(to)
    val fade = fadeIn(tween(380, easing = LumiSpringCurve))
    val scaleSpec = tween<Float>(460, easing = LumiSpringCurve)
    return if (a != null && b != null) {
        val sign = if (b > a) 1 else -1
        fade + scaleIn(scaleSpec, initialScale = .985f) +
            slideInHorizontally(tween(460, easing = LumiSpringCurve)) { sign * 28 }
    } else fade + scaleIn(scaleSpec, initialScale = 1.035f)
}

internal fun lumiExit(from: NavBackStackEntry, to: NavBackStackEntry, motion: Boolean): ExitTransition {
    if (!motion) return fadeOut(tween(150))
    if (!isLumi(from) || !isLumi(to)) return fadeOut(tween(380, easing = LumiSpringCurve))
    val a = primaryIndex(from)
    val b = primaryIndex(to)
    val fade = fadeOut(tween(380, easing = LumiSpringCurve))
    val scaleSpec = tween<Float>(460, easing = LumiSpringCurve)
    return if (a != null && b != null) {
        val sign = if (b > a) -1 else 1
        fade + scaleOut(scaleSpec, targetScale = .975f) +
            slideOutHorizontally(tween(460, easing = LumiSpringCurve)) { sign * 28 }
    } else fade + scaleOut(scaleSpec, targetScale = .955f)
}

/** NavHost places both destinations in the same viewport and interrupts in-flight transitions. */
@Composable
internal fun AnimatedVisibilityScope.LumiMotionLayer(
    depth: Boolean,
    motion: Boolean,
    content: @Composable () -> Unit,
) {
    val blurRadius by transition.animateFloat(
        transitionSpec = { tween(420, easing = LumiSpringCurve) },
        label = "Lumi depth blur",
    ) { state ->
        if (!motion || state == EnterExitState.Visible) 0f
        else if (!depth) 6f
        else if (state == EnterExitState.PreEnter) 10f else 8f
    }
    Box(Modifier.fillMaxSize().then(if (blurRadius > .05f) Modifier.blur(blurRadius.dp) else Modifier)) {
        content()
    }
}
