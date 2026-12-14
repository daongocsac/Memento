package com.example.ui.screens.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.EventWithCategory
import com.example.data.local.ImportanceLevel
import com.example.data.repository.MementoRepository
import com.example.util.VietnameseDateTimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

data class JournalDateGroup(
    val eventDate: Long,
    val headerLabel: String,
    val events: List<EventWithCategory>
)

data class TodayInHistoryEntry(
    val item: EventWithCategory,
    val yearsAgoLabel: String
)

data class JournalMonthOption(
    val year: Int,
    val month: Int,
    val labelVi: String,
    val eventCount: Int
)

data class JournalUiState(
    val isLoading: Boolean = true,
    val groups: List<JournalDateGroup> = emptyList(),
    val todayInHistory: List<TodayInHistoryEntry> = emptyList(),
    val totalCount: Int = 0,
    val importantCount: Int = 0,
    val availableMonths: List<JournalMonthOption> = emptyList(),
    val selectedMonth: Pair<Int, Int>? = null,
    val hasMoreGroups: Boolean = false,
    val remainingGroupCount: Int = 0
)

private data class JournalTimelineFilter(
    val selectedMonth: Pair<Int, Int>? = null,
    val visibleGroupLimit: Int = JournalViewModel.INITIAL_GROUP_LIMIT
)

class JournalViewModel(
    repository: MementoRepository
) : ViewModel() {

    private val _timelineFilter = MutableStateFlow(JournalTimelineFilter())

    val uiState: StateFlow<JournalUiState> = combine(
        repository.observeAllEvents(),
        _timelineFilter
    ) { events, timelineFilter ->
        val selectedMonth = timelineFilter.selectedMonth
        val visibleLimit = timelineFilter.visibleGroupLimit
        val todayMillis = VietnameseDateTimeUtils.todayUtcMidnightMillis()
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
        val filteredEvents = ArrayList<EventWithCategory>(events.size)

        for (item in events) {
            val (year, month, _) = VietnameseDateTimeUtils.getYearMonthDayUtc(item.event.eventDate)
            val ym = year to month
            monthCounts[ym] = (monthCounts[ym] ?: 0) + 1
            if (selectedMonth == null || selectedMonth == ym) {
                filteredEvents.add(item)
            }
        }

        val availableMonths = monthCounts.entries
            .sortedWith(
                compareByDescending<Map.Entry<Pair<Int, Int>, Int>> { it.key.first }
                    .thenByDescending { it.key.second }
            )
            .map { (ym, count) ->
                JournalMonthOption(
                    year = ym.first,
                    month = ym.second,
                    labelVi = "Thg ${ym.second}/${ym.first}",
                    eventCount = count
                )
            }

        val effectiveSelectedMonth = selectedMonth?.takeIf { it in monthCounts }

        val allMatchingGroups = filteredEvents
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

        val visibleGroups = if (effectiveSelectedMonth != null || allMatchingGroups.size <= visibleLimit) {
            allMatchingGroups
        } else {
            allMatchingGroups.take(visibleLimit)
        }
        val remaining = (allMatchingGroups.size - visibleGroups.size).coerceAtLeast(0)

        val importantCount = events.count {
            it.event.importance == ImportanceLevel.IMPORTANT ||
                it.event.importance == ImportanceLevel.VERY_IMPORTANT
        }

        JournalUiState(
            isLoading = false,
            groups = visibleGroups,
            todayInHistory = historyEntries,
            totalCount = events.size,
            importantCount = importantCount,
            availableMonths = availableMonths,
            selectedMonth = effectiveSelectedMonth,
            hasMoreGroups = remaining > 0,
            remainingGroupCount = remaining
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = JournalUiState(isLoading = true)
        )

    fun selectMonth(yearMonth: Pair<Int, Int>?) {
        val current = _timelineFilter.value
        val nextMonth = if (current.selectedMonth == yearMonth) null else yearMonth
        _timelineFilter.value = JournalTimelineFilter(
            selectedMonth = nextMonth,
            visibleGroupLimit = if (nextMonth == null) INITIAL_GROUP_LIMIT else current.visibleGroupLimit
        )
    }

    fun loadMoreGroups() {
        val current = _timelineFilter.value
        _timelineFilter.value = current.copy(
            visibleGroupLimit = current.visibleGroupLimit + GROUP_PAGE_SIZE
        )
    }

    companion object {
        const val INITIAL_GROUP_LIMIT = 45
        const val GROUP_PAGE_SIZE = 45
    }

    class Factory(private val repository: MementoRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return JournalViewModel(repository) as T
        }
    }
}
