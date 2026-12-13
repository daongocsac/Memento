package com.example.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CategoryEntity
import com.example.data.local.EventWithCategory
import com.example.data.local.ImportanceLevel
import com.example.data.repository.MementoRepository
import com.example.util.VietnameseDateTimeUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

enum class DateRangePreset(val labelVi: String) {
    ALL("Mọi thời gian"),
    TODAY("Hôm nay"),
    LAST_7_DAYS("7 ngày qua"),
    LAST_30_DAYS("30 ngày qua"),
    THIS_MONTH("Tháng này"),
    CUSTOM("Tùy chọn")
}

data class SearchFilterState(
    val query: String = "",
    val selectedCategoryId: Long? = null,
    val selectedImportance: ImportanceLevel? = null,
    val dateRangePreset: DateRangePreset = DateRangePreset.ALL,
    val customStartDate: Long? = null,
    val customEndDate: Long? = null
) {
    val hasActiveFilters: Boolean
        get() = query.isNotBlank() ||
            selectedCategoryId != null ||
            selectedImportance != null ||
            dateRangePreset != DateRangePreset.ALL
}

data class SearchUiState(
    val filter: SearchFilterState = SearchFilterState(),
    val categories: List<CategoryEntity> = emptyList(),
    val results: List<EventWithCategory> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModel(
    private val repository: MementoRepository
) : ViewModel() {

    private val _filter = MutableStateFlow(SearchFilterState())

    private val filterAndResultsFlow = _filter.flatMapLatest { filter ->
        val (startDate, endDate) = resolveDateRange(filter)
        repository.searchEvents(
            query = filter.query,
            categoryId = filter.selectedCategoryId,
            importance = filter.selectedImportance,
            startDate = startDate,
            endDate = endDate
        ).map { results -> filter to results }
    }

    val uiState: StateFlow<SearchUiState> = combine(
        repository.observeCategories(),
        filterAndResultsFlow
    ) { categories, (filter, results) ->
        SearchUiState(
            filter = filter,
            categories = categories,
            results = results
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SearchUiState()
    )

    fun onQueryChange(query: String) {
        _filter.update { it.copy(query = query) }
    }

    fun onCategorySelected(categoryId: Long?) {
        _filter.update { it.copy(selectedCategoryId = categoryId) }
    }

    fun onImportanceSelected(importance: ImportanceLevel?) {
        _filter.update { it.copy(selectedImportance = importance) }
    }

    fun onDatePresetSelected(preset: DateRangePreset) {
        _filter.update {
            it.copy(
                dateRangePreset = preset,
                customStartDate = if (preset == DateRangePreset.CUSTOM) it.customStartDate else null,
                customEndDate = if (preset == DateRangePreset.CUSTOM) it.customEndDate else null
            )
        }
    }

    fun onCustomDateRangeSelected(startMillis: Long?, endMillis: Long?) {
        if (startMillis == null && endMillis == null) return
        val start = startMillis ?: endMillis
        val end = endMillis ?: startMillis
        _filter.update {
            it.copy(
                dateRangePreset = DateRangePreset.CUSTOM,
                customStartDate = start,
                customEndDate = end
            )
        }
    }

    fun clearAllFilters() {
        _filter.value = SearchFilterState()
    }

    private fun resolveDateRange(filter: SearchFilterState): Pair<Long?, Long?> {
        val today = VietnameseDateTimeUtils.todayUtcMidnightMillis()
        return when (filter.dateRangePreset) {
            DateRangePreset.ALL -> null to null
            DateRangePreset.TODAY -> today to today
            DateRangePreset.LAST_7_DAYS -> VietnameseDateTimeUtils.addDaysUtc(today, -6) to today
            DateRangePreset.LAST_30_DAYS -> VietnameseDateTimeUtils.addDaysUtc(today, -29) to today
            DateRangePreset.THIS_MONTH -> {
                val (year, month, _) = VietnameseDateTimeUtils.getYearMonthDayUtc(today)
                VietnameseDateTimeUtils.monthRangeUtc(year, month)
            }
            DateRangePreset.CUSTOM -> filter.customStartDate to filter.customEndDate
        }
    }

    class Factory(private val repository: MementoRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SearchViewModel(repository) as T
        }
    }
}
