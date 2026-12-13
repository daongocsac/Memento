package com.example.ui.screens.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.EventWithCategory
import com.example.data.local.ImportanceLevel
import com.example.data.repository.MementoRepository
import com.example.util.VietnameseDateTimeUtils
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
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

data class JournalUiState(
    val isLoading: Boolean = true,
    val groups: List<JournalDateGroup> = emptyList(),
    val todayInHistory: List<TodayInHistoryEntry> = emptyList(),
    val totalCount: Int = 0,
    val importantCount: Int = 0
)

class JournalViewModel(
    repository: MementoRepository
) : ViewModel() {

    val uiState: StateFlow<JournalUiState> = repository.observeAllEvents()
        .map { events ->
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

            val grouped = events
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

            val importantCount = events.count {
                it.event.importance == ImportanceLevel.IMPORTANT ||
                    it.event.importance == ImportanceLevel.VERY_IMPORTANT
            }

            JournalUiState(
                isLoading = false,
                groups = grouped,
                todayInHistory = historyEntries,
                totalCount = events.size,
                importantCount = importantCount
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = JournalUiState(isLoading = true)
        )

    class Factory(private val repository: MementoRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return JournalViewModel(repository) as T
        }
    }
}
