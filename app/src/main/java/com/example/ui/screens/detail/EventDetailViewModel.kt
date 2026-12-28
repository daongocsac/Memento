package com.example.ui.screens.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.EventWithCategory
import com.example.data.preferences.MementoPreferences
import com.example.data.preferences.ReaderFontStyle
import com.example.data.preferences.ReaderTextSize
import com.example.data.repository.MementoRepository
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EventDetailUiState(
    val isLoading: Boolean = true,
    val eventWithCategory: EventWithCategory? = null,
    val readerFontStyle: ReaderFontStyle = ReaderFontStyle.EDITORIAL,
    val readerTextSize: ReaderTextSize = ReaderTextSize.MEDIUM,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)

class EventDetailViewModel(
    private val repository: MementoRepository,
    eventId: Long,
    private val preferences: MementoPreferences? = null
) : ViewModel() {

    private val readerPrefsFlow = preferences?.settingsFlow ?: flowOf(null)

    val uiState: StateFlow<EventDetailUiState> = combine(
        repository.observeEventById(eventId),
        readerPrefsFlow
    ) { item, settings ->
        EventDetailUiState(
            isLoading = false,
            eventWithCategory = item,
            readerFontStyle = settings?.readerFontStyle ?: ReaderFontStyle.EDITORIAL,
            readerTextSize = settings?.readerTextSize ?: ReaderTextSize.MEDIUM,
            themeMode = settings?.themeMode ?: ThemeMode.SYSTEM
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = EventDetailUiState(isLoading = true)
    )

    fun setReaderFontStyle(style: ReaderFontStyle) {
        viewModelScope.launch {
            preferences?.setReaderFontStyle(style)
        }
    }

    fun setReaderTextSize(size: ReaderTextSize) {
        viewModelScope.launch {
            preferences?.setReaderTextSize(size)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferences?.setThemeMode(mode)
        }
    }

    fun toggleCompleted(completed: Boolean) {
        val event = uiState.value.eventWithCategory?.event ?: return
        viewModelScope.launch {
            val timestamp = if (completed) System.currentTimeMillis() else null
            repository.setEventCompletion(event, timestamp)
        }
    }

    fun deleteEvent(onDeleted: () -> Unit) {
        val event = uiState.value.eventWithCategory?.event ?: return
        viewModelScope.launch {
            repository.deleteEvent(event)
            onDeleted()
        }
    }

    class Factory(
        private val repository: MementoRepository,
        private val eventId: Long,
        private val preferences: MementoPreferences? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return EventDetailViewModel(
                repository = repository,
                preferences = preferences,
                eventId = eventId
            ) as T
        }
    }
}
