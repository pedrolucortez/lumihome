package com.personalcontrol.center.feature.widgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.common.WidgetCategory
import com.personalcontrol.center.data.repository.WidgetOverviewRepository
import com.personalcontrol.center.domain.model.WidgetOverviewItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

object WidgetsFilterHelper {
    fun filter(
        items: List<WidgetOverviewItem>,
        category: WidgetCategory?,
    ): List<WidgetOverviewItem> =
        if (category == null) items else items.filter { it.service.category == category }
}

data class WidgetsOverviewUiState(
    val allItems: List<WidgetOverviewItem> = emptyList(),
    val filteredItems: List<WidgetOverviewItem> = emptyList(),
    val selectedCategory: WidgetCategory? = null,
) {
    val visibleCount: Int get() = allItems.count { it.isVisible }
}

@HiltViewModel
class WidgetsOverviewViewModel @Inject constructor(
    private val repository: WidgetOverviewRepository,
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow<WidgetCategory?>(null)

    val uiState: StateFlow<WidgetsOverviewUiState> = combine(
        repository.observeWidgets(),
        _selectedCategory.asStateFlow(),
    ) { items, category ->
        WidgetsOverviewUiState(
            allItems = items,
            filteredItems = WidgetsFilterHelper.filter(items, category),
            selectedCategory = category,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = WidgetsOverviewUiState(),
    )

    fun selectCategory(category: WidgetCategory?) {
        _selectedCategory.value = category
    }

    fun setWidgetVisible(service: ServiceType, visible: Boolean) {
        viewModelScope.launch {
            repository.setWidgetVisible(service, visible)
        }
    }
}
