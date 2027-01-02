package com.personalcontrol.center.feature.deck

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalcontrol.center.core.design.MesaColors
import com.personalcontrol.center.core.design.MesaText
import kotlinx.coroutines.delay

private data class DeckDrag(val page: Int, val slot: Int, val position: Offset, val edge: Int = 0)

@Composable
internal fun DeckWorkspace(initialDeck: Boolean, panel: @Composable () -> Unit) {
    val deck: StreamDeckViewModel = hiltViewModel()
    val layout by deck.layout.collectAsStateWithLifecycle()
    val currentLayout by rememberUpdatedState(layout)
    val pager = rememberPagerState(initialPage = if (initialDeck) 1 else 0, pageCount = { layout.deckPages + 1 })
    val bounds = remember { mutableMapOf<Pair<Int, Int>, Rect>() }
    val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var dragging by remember { mutableStateOf<DeckDrag?>(null) }
    var manageRequest by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    LaunchedEffect(dragging?.edge) {
        val edge = dragging?.edge ?: return@LaunchedEffect
        if (edge == 0) return@LaunchedEffect
        delay(500)
        while (dragging?.edge == edge) {
            val next = (pager.currentPage + edge).coerceIn(1, pager.pageCount - 1)
            if (next == pager.currentPage) break
            pager.animateScrollToPage(next)
            delay(600)
        }
    }

    Box(Modifier.fillMaxSize().onGloballyPositioned { coordinates[0] = it }.pointerInput(pager) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val root = coordinates[0] ?: return@awaitEachGesture
            val start = root.localToRoot(down.position)
            val source = bounds.entries.firstOrNull { (key, rect) ->
                key.first == pager.currentPage - 1 && rect.contains(start) &&
                    currentLayout.button(key.first, key.second) != null
            }?.key ?: return@awaitEachGesture
            val held = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
            var moved = false
            var completed = false
            dragging = DeckDrag(source.first, source.second, held.position)
            try {
                completed = drag(held.id) { change ->
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                    val edgeWidth = root.size.width * .12f
                    val edge = when {
                        !moved -> 0
                        change.position.x < edgeWidth -> -1
                        change.position.x > root.size.width - edgeWidth -> 1
                        else -> 0
                    }
                    dragging = DeckDrag(source.first, source.second, change.position, edge)
                    change.consume()
                }
                if (completed) {
                    if (!moved) {
                        manageRequest = source
                    } else {
                        val targetPosition = dragging?.position ?: down.position
                        val targetRoot = root.localToRoot(targetPosition)
                        val page = pager.currentPage - 1
                        val target = bounds.entries.firstOrNull { (key, rect) ->
                            key.first == page && rect.contains(targetRoot)
                        }?.key
                        if (target != null) deck.moveToPage(source.first, source.second, target.first, target.second)
                    }
                }
            } finally {
                dragging = null
            }
        }
    }) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), userScrollEnabled = dragging == null) { page ->
            if (page == 0) {
                panel()
            } else {
                StreamDeckScreen(
                    page = page - 1, active = pager.currentPage == page, viewModel = deck,
                    dragSlot = dragging?.takeIf { it.page == page - 1 }?.slot,
                    dragging = dragging != null,
                    manageSlot = manageRequest?.takeIf { it.first == page - 1 }?.second,
                    onManageHandled = { manageRequest = null },
                    onTileBounds = { slot, rect ->
                        val key = page - 1 to slot
                        if (rect == null) bounds.remove(key) else bounds[key] = rect
                    },
                )
            }
        }
        dragging?.let { drag ->
            val label = layout.button(drag.page, drag.slot)?.label.orEmpty()
            Box(Modifier.offset { IntOffset(drag.position.x.toInt() - 48, drag.position.y.toInt() - 32) }
                .clip(RoundedCornerShape(12.dp)).background(MesaColors.Panel)
                .border(1.dp, MesaColors.Green, RoundedCornerShape(12.dp)).padding(10.dp)) {
                MesaText(label, 14, bold = true, lines = 1)
            }
        }
    }
}
