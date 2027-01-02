package com.personalcontrol.center.feature.deck

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
internal fun DeckWorkspace(initialDeck: Boolean, panel: @Composable () -> Unit) {
    val deck: StreamDeckViewModel = hiltViewModel()
    val layout by deck.layout.collectAsStateWithLifecycle()
    val pager = rememberPagerState(initialPage = if (initialDeck) 1 else 0, pageCount = { layout.deckPages + 1 })
    HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
        if (page == 0) {
            panel()
        } else {
            StreamDeckScreen(page = page - 1, active = pager.currentPage == page, viewModel = deck)
        }
    }
}
