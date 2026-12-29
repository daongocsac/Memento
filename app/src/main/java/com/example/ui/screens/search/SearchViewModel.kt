package com.example.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CategoryEntity
import com.example.data.local.EventWithCategory
import com.example.data.repository.MementoRepository
import com.example.util.ContentMatchSnippet
import com.example.util.SearchScope
import com.example.util.VietnameseDateTimeUtils
import com.example.util.VietnameseSearchMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

enum class DateRangePreset(val labelVi: String) {
    ALL("Mọi thời gian"),
    THIS_MONTH("Tháng này"),
    CUSTOM("Tùy chọn")
}

data class SearchFilterState(
    val query: String = "",
    val scope: SearchScope = SearchScope.ALL,
    val selectedCategoryId: Long? = null,
    val dateRangePreset: DateRangePreset = DateRangePreset.ALL,
    val customStartDate: Long? = null,
    val customEndDate: Long? = null
) {
    val hasActiveFilters: Boolean
        get() = query.isNotBlank() ||
            scope != SearchScope.ALL ||
            selectedCategoryId != null ||
            dateRangePreset != DateRangePreset.ALL
}

data class SearchUiState(
    val filter: SearchFilterState = SearchFilterState(),
    val categories: List<CategoryEntity> = emptyList(),
    val results: List<EventWithCategory> = emptyList(),
    val pagedResults: List<EventWithCategory> = emptyList(),
    val totalResultCount: Int = 0,
    val currentPage: Int = 0,
    val totalPages: Int = 0,
    val pageSize: Int = SearchViewModel.PAGE_SIZE,
    val snippetsByEventId: Map<Long, ContentMatchSnippet> = emptyMap()
)

private data class SearchCriteria(
    val scope: SearchScope = SearchScope.ALL,
    val selectedCategoryId: Long? = null,
    val dateRangePreset: DateRangePreset = DateRangePreset.ALL,
    val customStartDate: Long? = null,
    val customEndDate: Long? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModel(
    private val repository: MementoRepository
) : ViewModel() {

    private val _query = MutableStateFlow("")
    private val _criteria = MutableStateFlow(SearchCriteria())
    private val _currentPage = MutableStateFlow(0)

    private val dbFilteredEventsFlow = _criteria.flatMapLatest { criteria ->
        val (startDate, endDate) = resolveDateRange(criteria)
        repository.searchEvents(
            query = "",
            categoryId = criteria.selectedCategoryId,
            importance = null,
            startDate = startDate,
            endDate = endDate
        )
    }

    val uiState: StateFlow<SearchUiState> = combine(
        _query,
        _criteria,
        _currentPage,
        repository.observeCategories(),
        dbFilteredEventsFlow
    ) { query, criteria, currentPage, categories, dbEvents ->
        val filter = SearchFilterState(
            query = query,
            scope = criteria.scope,
            selectedCategoryId = criteria.selectedCategoryId,
            dateRangePreset = criteria.dateRangePreset,
            customStartDate = criteria.customStartDate,
            customEndDate = criteria.customEndDate
        )
        val filteredResults = VietnameseSearchMatcher.filter(
            items = dbEvents,
            rawQuery = query,
            scope = criteria.scope
        )
        val totalCount = filteredResults.size
        val totalPages = if (totalCount == 0) 0 else (totalCount + PAGE_SIZE - 1) / PAGE_SIZE
        val safePage = if (totalPages == 0) 0 else currentPage.coerceIn(0, totalPages - 1)
        val fromIndex = safePage * PAGE_SIZE
        val toIndex = (fromIndex + PAGE_SIZE).coerceAtMost(totalCount)
        val pagedResults = if (totalCount == 0) {
            emptyList()
        } else {
            filteredResults.subList(fromIndex, toIndex)
        }
        val snippets = if (query.isBlank() || criteria.scope == SearchScope.TITLE) {
            emptyMap()
        } else {
            buildMap {
                pagedResults.forEach { item ->
                    val snippet = VietnameseSearchMatcher.extractContentMatchSnippet(
                        description = item.event.description,
                        rawQuery = query
                    )
                    if (snippet != null) {
                        put(item.event.id, snippet)
                    }
                }
            }
        }
        SearchUiState(
            filter = filter,
            categories = categories,
            results = filteredResults,
            pagedResults = pagedResults,
            totalResultCount = totalCount,
            currentPage = safePage,
            totalPages = totalPages,
            pageSize = PAGE_SIZE,
            snippetsByEventId = snippets
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SearchUiState()
        )

    fun onQueryChange(query: String) {
        _query.value = query
        _currentPage.value = 0
    }

    fun onScopeSelected(scope: SearchScope) {
        _criteria.update { it.copy(scope = scope) }
        _currentPage.value = 0
    }

    fun onCategorySelected(categoryId: Long?) {
        _criteria.update { it.copy(selectedCategoryId = categoryId) }
        _currentPage.value = 0
    }

    fun onDatePresetSelected(preset: DateRangePreset) {
        _criteria.update {
            it.copy(
                dateRangePreset = preset,
                customStartDate = if (preset == DateRangePreset.CUSTOM) it.customStartDate else null,
                customEndDate = if (preset == DateRangePreset.CUSTOM) it.customEndDate else null
            )
        }
        _currentPage.value = 0
    }

    fun onCustomDateRangeSelected(startMillis: Long?, endMillis: Long?) {
        if (startMillis == null && endMillis == null) return
        val start = startMillis ?: endMillis
        val end = endMillis ?: startMillis
        _criteria.update {
            it.copy(
                dateRangePreset = DateRangePreset.CUSTOM,
                customStartDate = start,
                customEndDate = end
            )
        }
        _currentPage.value = 0
    }

    fun prevPage() {
        _currentPage.update { (it - 1).coerceAtLeast(0) }
    }

    fun nextPage() {
        val totalPages = uiState.value.totalPages
        if (totalPages <= 1) return
        _currentPage.update { (it + 1).coerceAtMost(totalPages - 1) }
    }

    fun clearAllFilters() {
        _query.value = ""
        _criteria.value = SearchCriteria()
        _currentPage.value = 0
    }

    private fun resolveDateRange(criteria: SearchCriteria): Pair<Long?, Long?> {
        val today = VietnameseDateTimeUtils.todayUtcMidnightMillis()
        return when (criteria.dateRangePreset) {
            DateRangePreset.ALL -> null to null
            DateRangePreset.THIS_MONTH -> {
                val (year, month, _) = VietnameseDateTimeUtils.getYearMonthDayUtc(today)
                VietnameseDateTimeUtils.monthRangeUtc(year, month)
            }
            DateRangePreset.CUSTOM -> criteria.customStartDate to criteria.customEndDate
        }
    }

    class Factory(private val repository: MementoRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SearchViewModel(repository) as T
        }
    }

    companion object {
        const val PAGE_SIZE = 20
    }
}
