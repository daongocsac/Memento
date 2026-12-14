package com.example.ui.screens.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.EventWithCategory
import com.example.data.repository.MementoRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EventDetailUiState(
    val isLoading: Boolean = true,
    val eventWithCategory: EventWithCategory? = null
)

class EventDetailViewModel(
    private val repository: MementoRepository,
    eventId: Long
) : ViewModel() {

    val uiState: StateFlow<EventDetailUiState> = repository.observeEventById(eventId)
        .map { item ->
            EventDetailUiState(
                isLoading = false,
                eventWithCategory = item
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = EventDetailUiState(isLoading = true)
        )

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
        private val eventId: Long
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return EventDetailViewModel(repository, eventId) as T
        }
    }
}
