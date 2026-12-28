package com.example.ui.screens.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.EventWithCategory
import com.example.data.preferences.JournalViewMode
import com.example.data.preferences.MementoPreferences
import com.example.data.repository.MementoRepository
import com.example.util.MementoRichText
import com.example.util.VietnameseDateTimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class JournalDateGroup(
    val eventDate: Long,
    val headerLabel: String,
    val events: List<EventWithCategory>
)

data class TodayInHistoryEntry(
    val item: EventWithCategory,
    val yearsAgoLabel: String
)

data class JournalCategoryOption(
    val categoryId: Long,
    val name: String,
    val icon: String?,
    val color: Long?,
    val eventCount: Int
)

data class JournalMonthOption(
    val year: Int,
    val month: Int,
    val labelVi: String,
    val eventCount: Int
)

data class JournalYearOption(
    val year: Int,
    val labelVi: String,
    val eventCount: Int
)

data class JournalUiState(
    val isLoading: Boolean = true,
    val groups: List<JournalDateGroup> = emptyList(),
    val todayInHistory: List<TodayInHistoryEntry> = emptyList(),
    val totalCount: Int = 0,
    val displayedCount: Int = 0,
    val availableCategories: List<JournalCategoryOption> = emptyList(),
    val availableMonths: List<JournalMonthOption> = emptyList(),
    val availableYears: List<JournalYearOption> = emptyList(),
    val selectedCategoryId: Long? = null,
    val selectedYear: Int? = null,
    val selectedMonth: Int? = null,
    val isFiltered: Boolean = false,
    val isDefaultHomeCapped: Boolean = false,
    val hasMoreGroups: Boolean = false,
    val remainingGroupCount: Int = 0,
    val viewMode: JournalViewMode = JournalViewMode.MAGAZINE,
    val thisMonthEntryCount: Int = 0,
    val thisMonthWordCount: Int = 0
)

private data class JournalTimelineFilter(
    val selectedCategoryId: Long? = null,
    val selectedYear: Int? = null,
    val selectedMonth: Int? = null,
    val visibleGroupLimit: Int = JournalViewModel.INITIAL_FILTERED_GROUP_LIMIT
)

class JournalViewModel(
    repository: MementoRepository,
    private val preferences: MementoPreferences? = null
) : ViewModel() {

    private val _timelineFilter = MutableStateFlow(JournalTimelineFilter())
    private val prefsFlow = preferences?.settingsFlow ?: flowOf(null)

    val uiState: StateFlow<JournalUiState> = combine(
        repository.observeAllEvents(),
        repository.observeCategories(),
        _timelineFilter,
        prefsFlow
    ) { events, categories, timelineFilter, settings ->
        val todayMillis = VietnameseDateTimeUtils.todayUtcMidnightMillis()
        val (todayYear, todayMonth, _) = VietnameseDateTimeUtils.getYearMonthDayUtc(todayMillis)
        val historyEntries = events
            .filter { VietnameseDateTimeUtils.isSameMonthDayPreviousYear(it.event.eventDate, todayMillis) }
            .sortedByDescending { it.event.eventDate }
            .map { item ->
                TodayInHistoryEntry(
                    item = item,
                    yearsAgoLabel = VietnameseDateTimeUtils.yearsAgoLabelVi(
                        item.event.eventDate,
                        todayMillis
                    )
                )
            }

        val monthCounts = linkedMapOf<Pair<Int, Int>, Int>()
        val yearCounts = linkedMapOf<Int, Int>()
        val categoryCounts = linkedMapOf<Long, Int>()
        var uncategorizedCount = 0
        var thisMonthEntries = 0
        var thisMonthWords = 0

        for (item in events) {
            val (year, month, _) = VietnameseDateTimeUtils.getYearMonthDayUtc(item.event.eventDate)
            val ym = year to month
            monthCounts[ym] = (monthCounts[ym] ?: 0) + 1
            yearCounts[year] = (yearCounts[year] ?: 0) + 1

            if (year == todayYear && month == todayMonth) {
                thisMonthEntries++
                thisMonthWords += MementoRichText.countWords(item.event.description).wordCount
            }

            val catId = item.event.categoryId
            if (catId == null) {
                uncategorizedCount++
            } else {
                categoryCounts[catId] = (categoryCounts[catId] ?: 0) + 1
            }
        }

        val availableCategories = buildList {
            categories.forEach { category ->
                val count = categoryCounts[category.id] ?: 0
                if (count > 0) {
                    add(
                        JournalCategoryOption(
                            categoryId = category.id,
                            name = category.name,
                            icon = category.icon,
                            color = category.color,
                            eventCount = count
                        )
                    )
                }
            }
            if (uncategorizedCount > 0) {
                add(
                    JournalCategoryOption(
                        categoryId = UNCATEGORIZED_CATEGORY_ID,
                        name = "Không phân loại",
                        icon = null,
                        color = null,
                        eventCount = uncategorizedCount
                    )
                )
            }
        }

        val availableYears = yearCounts.entries
            .sortedByDescending { it.key }
            .map { (year, count) ->
                JournalYearOption(
                    year = year,
                    labelVi = "Năm $year",
                    eventCount = count
                )
            }

        val validCategoryIds = availableCategories.map { it.categoryId }.toSet()
        val effectiveCategoryId = timelineFilter.selectedCategoryId?.takeIf { it in validCategoryIds }
        val effectiveYear = timelineFilter.selectedYear?.takeIf { it in yearCounts }
        val effectiveMonth = if (effectiveYear != null) {
            timelineFilter.selectedMonth?.takeIf { it in 1..12 }
        } else {
            null
        }

        // Only populate the 12-month list once a year has been chosen
        val availableMonths = if (effectiveYear == null) {
            emptyList()
        } else {
            (1..12).map { month ->
                JournalMonthOption(
                    year = effectiveYear,
                    month = month,
                    labelVi = "Tháng $month",
                    eventCount = monthCounts[effectiveYear to month] ?: 0
                )
            }
        }

        val isFiltered = effectiveCategoryId != null || effectiveYear != null || effectiveMonth != null

        val eventsToGroup = if (!isFiltered) {
            events.take(DEFAULT_HOME_MAX_EVENTS)
        } else {
            events.filter { item ->
                val matchesCategory = when (effectiveCategoryId) {
                    null -> true
                    UNCATEGORIZED_CATEGORY_ID -> item.event.categoryId == null
                    else -> item.event.categoryId == effectiveCategoryId
                }
                val (year, month, _) = VietnameseDateTimeUtils.getYearMonthDayUtc(item.event.eventDate)
                val matchesYear = effectiveYear == null || effectiveYear == year
                val matchesMonth = effectiveMonth == null || effectiveMonth == month
                matchesCategory && matchesYear && matchesMonth
            }
        }

        val allMatchingGroups = eventsToGroup
            .groupBy { it.event.eventDate }
            .entries
            .sortedByDescending { it.key }
            .map { (dateMillis, dayEvents) ->
                JournalDateGroup(
                    eventDate = dateMillis,
                    headerLabel = VietnameseDateTimeUtils.formatJournalGroupHeader(dateMillis),
                    events = dayEvents
                )
            }

        val visibleLimit = timelineFilter.visibleGroupLimit
        val visibleGroups = if (!isFiltered || allMatchingGroups.size <= visibleLimit) {
            allMatchingGroups
        } else {
            allMatchingGroups.take(visibleLimit)
        }
        val remainingGroups = (allMatchingGroups.size - visibleGroups.size).coerceAtLeast(0)

        JournalUiState(
            isLoading = false,
            groups = visibleGroups,
            todayInHistory = historyEntries,
            totalCount = events.size,
            displayedCount = eventsToGroup.size,
            availableCategories = availableCategories,
            availableMonths = availableMonths,
            availableYears = availableYears,
            selectedCategoryId = effectiveCategoryId,
            selectedMonth = effectiveMonth,
            selectedYear = effectiveYear,
            isFiltered = isFiltered,
            isDefaultHomeCapped = !isFiltered && events.size > DEFAULT_HOME_MAX_EVENTS,
            hasMoreGroups = isFiltered && remainingGroups > 0,
            remainingGroupCount = if (isFiltered) remainingGroups else 0,
            viewMode = settings?.journalViewMode ?: JournalViewMode.MAGAZINE,
            thisMonthEntryCount = thisMonthEntries,
            thisMonthWordCount = thisMonthWords
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = JournalUiState(isLoading = true)
        )

    fun selectAll() {
        _timelineFilter.value = JournalTimelineFilter()
    }

    fun selectCategory(categoryId: Long?) {
        val current = _timelineFilter.value
        val nextCategoryId = if (categoryId == null || current.selectedCategoryId == categoryId) {
            null
        } else {
            categoryId
        }
        _timelineFilter.value = current.copy(
            selectedCategoryId = nextCategoryId,
            visibleGroupLimit = INITIAL_FILTERED_GROUP_LIMIT
        )
    }

    fun selectYear(year: Int?) {
        val current = _timelineFilter.value
        val nextYear = if (year == null || current.selectedYear == year) {
            null
        } else {
            year
        }
        _timelineFilter.value = current.copy(
            selectedYear = nextYear,
            selectedMonth = null,
            visibleGroupLimit = INITIAL_FILTERED_GROUP_LIMIT
        )
    }

    fun selectMonth(month: Int?) {
        val current = _timelineFilter.value
        if (current.selectedYear == null) {
            if (current.selectedMonth != null) {
                _timelineFilter.value = current.copy(selectedMonth = null)
            }
            return
        }
        val normalizedMonth = month?.takeIf { it in 1..12 }
        val nextMonth = if (normalizedMonth == null || current.selectedMonth == normalizedMonth) {
            null
        } else {
            normalizedMonth
        }
        _timelineFilter.value = current.copy(
            selectedMonth = nextMonth,
            visibleGroupLimit = INITIAL_FILTERED_GROUP_LIMIT
        )
    }

    fun setViewMode(mode: JournalViewMode) {
        viewModelScope.launch {
            preferences?.setJournalViewMode(mode)
        }
    }

    fun loadMoreGroups() {
        val current = _timelineFilter.value
        _timelineFilter.value = current.copy(
            visibleGroupLimit = current.visibleGroupLimit + GROUP_PAGE_SIZE
        )
    }

    companion object {
        const val DEFAULT_HOME_MAX_EVENTS = 25
        const val INITIAL_FILTERED_GROUP_LIMIT = 45
        const val GROUP_PAGE_SIZE = 45
        const val UNCATEGORIZED_CATEGORY_ID = -1L
    }

    class Factory(
        private val repository: MementoRepository,
        private val preferences: MementoPreferences? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return JournalViewModel(repository, preferences) as T
        }
    }
}
