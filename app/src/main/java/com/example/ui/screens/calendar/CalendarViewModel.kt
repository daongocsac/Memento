package com.example.ui.screens.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.EventWithCategory
import com.example.data.repository.MementoRepository
import com.example.util.CalendarDayCell
import com.example.util.VietnameseDateTimeUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class CalendarUiState(
    val displayedYear: Int,
    val displayedMonth: Int,
    val selectedDateMillis: Long,
    val todayMillis: Long,
    val gridCells: List<CalendarDayCell?>,
    val eventsByDateInMonth: Map<Long, List<EventWithCategory>>,
    val selectedDateEvents: List<EventWithCategory>
)

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(
    private val repository: MementoRepository
) : ViewModel() {

    private val todayMillis = VietnameseDateTimeUtils.todayUtcMidnightMillis()
    private val initialYmd = VietnameseDateTimeUtils.getYearMonthDayUtc(todayMillis)

    private val _displayedYearMonth = MutableStateFlow(initialYmd.first to initialYmd.second)
    private val _selectedDateMillis = MutableStateFlow(todayMillis)

    private val monthEventsFlow = _displayedYearMonth.flatMapLatest { (year, month) ->
        val (start, end) = VietnameseDateTimeUtils.monthRangeUtc(year, month)
        repository.observeEventsInRange(start, end)
    }

    private val selectedDayEventsFlow = _selectedDateMillis.flatMapLatest { dateMillis ->
        repository.observeEventsByDate(dateMillis)
    }

    val uiState: StateFlow<CalendarUiState> = combine(
        _displayedYearMonth,
        _selectedDateMillis,
        monthEventsFlow,
        selectedDayEventsFlow
    ) { (year, month), selectedDate, monthEvents, selectedDayEvents ->
        CalendarUiState(
            displayedYear = year,
            displayedMonth = month,
            selectedDateMillis = selectedDate,
            todayMillis = todayMillis,
            gridCells = VietnameseDateTimeUtils.buildMonthGridDays(year, month),
            eventsByDateInMonth = monthEvents.groupBy { it.event.eventDate },
            selectedDateEvents = selectedDayEvents
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalendarUiState(
            displayedYear = initialYmd.first,
            displayedMonth = initialYmd.second,
            selectedDateMillis = todayMillis,
            todayMillis = todayMillis,
            gridCells = VietnameseDateTimeUtils.buildMonthGridDays(initialYmd.first, initialYmd.second),
            eventsByDateInMonth = emptyMap(),
            selectedDateEvents = emptyList()
        )
    )

    fun selectDate(dateMillis: Long) {
        _selectedDateMillis.value = dateMillis
    }

    fun previousMonth() {
        val (year, month) = _displayedYearMonth.value
        _displayedYearMonth.value = if (month == 1) (year - 1) to 12 else year to (month - 1)
    }

    fun nextMonth() {
        val (year, month) = _displayedYearMonth.value
        _displayedYearMonth.value = if (month == 12) (year + 1) to 1 else year to (month + 1)
    }

    fun setMonthYear(year: Int, month1Based: Int) {
        _displayedYearMonth.value = year to month1Based
        val (_, _, currentDay) = VietnameseDateTimeUtils.getYearMonthDayUtc(_selectedDateMillis.value)
        val (_, monthEnd) = VietnameseDateTimeUtils.monthRangeUtc(year, month1Based)
        val (_, _, maxDay) = VietnameseDateTimeUtils.getYearMonthDayUtc(monthEnd)
        _selectedDateMillis.value = VietnameseDateTimeUtils.dateToUtcMidnightMillis(
            year = year,
            month1Based = month1Based,
            dayOfMonth = currentDay.coerceAtMost(maxDay)
        )
    }

    fun jumpToToday() {
        val ymd = VietnameseDateTimeUtils.getYearMonthDayUtc(todayMillis)
        _displayedYearMonth.value = ymd.first to ymd.second
        _selectedDateMillis.value = todayMillis
    }

    class Factory(private val repository: MementoRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CalendarViewModel(repository) as T
        }
    }
}
