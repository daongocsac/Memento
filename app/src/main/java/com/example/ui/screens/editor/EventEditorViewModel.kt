package com.example.ui.screens.editor

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.data.local.CategoryEntity
import com.example.data.local.EventEntity
import com.example.data.local.ImportanceLevel
import com.example.data.preferences.MementoPreferences
import com.example.data.repository.MementoRepository
import com.example.util.VietnameseDateTimeUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private data class EditorSnapshot(
    val title: String,
    val description: String,
    val eventDate: Long,
    val eventTime: String?,
    val categoryId: Long?,
    val importance: ImportanceLevel,
    val attachments: List<String>
)

data class EventEditorUiState(
    val isEditMode: Boolean = false,
    val isLoaded: Boolean = false,
    val isSaving: Boolean = false,
    val isProcessingPhotos: Boolean = false,
    val processingPhotoCount: Int = 0,
    val title: String = "",
    val titleError: String? = null,
    val description: String = "",
    val eventDate: Long = VietnameseDateTimeUtils.todayUtcMidnightMillis(),
    val eventTime: String? = null,
    val selectedCategoryId: Long? = null,
    val importance: ImportanceLevel = ImportanceLevel.NORMAL,
    val attachments: List<String> = emptyList(),
    val existingEvent: EventEntity? = null,
    val hasUnsavedChanges: Boolean = false
)

class EventEditorViewModel(
    private val repository: MementoRepository,
    private val savedStateHandle: SavedStateHandle,
    private val eventId: Long?,
    initialDateMillis: Long?,
    private val preferences: MementoPreferences? = null
) : ViewModel() {

    private val defaultDateMillis = initialDateMillis ?: VietnameseDateTimeUtils.todayUtcMidnightMillis()

    private var baselineSnapshot = EditorSnapshot(
        title = "",
        description = "",
        eventDate = defaultDateMillis,
        eventTime = null,
        categoryId = null,
        importance = ImportanceLevel.NORMAL,
        attachments = emptyList()
    )

    private val _uiState = MutableStateFlow(
        EventEditorUiState(
            isEditMode = eventId != null && eventId > 0L,
            eventDate = defaultDateMillis
        )
    )
    val uiState: StateFlow<EventEditorUiState> = _uiState.asStateFlow()

    val categories: StateFlow<List<CategoryEntity>> = repository.observeCategories()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val newlyCopiedTempPaths: MutableList<String> =
        savedStateHandle.get<ArrayList<String>>(KEY_TEMP_PATHS)?.toMutableList() ?: mutableListOf()

    init {
        val hasDraft = savedStateHandle.get<Boolean>(KEY_DRAFT_INITIALIZED) == true
        if (eventId != null && eventId > 0L) {
            viewModelScope.launch {
                val loaded = repository.getEventById(eventId)
                if (loaded != null) {
                    val event = loaded.event
                    baselineSnapshot = EditorSnapshot(
                        title = event.title,
                        description = event.description,
                        eventDate = event.eventDate,
                        eventTime = event.eventTime,
                        categoryId = event.categoryId,
                        importance = event.importance,
                        attachments = event.attachments
                    )
                    if (hasDraft) {
                        restoreFromSavedState(existingEvent = event, isEditMode = true)
                    } else {
                        _uiState.update {
                            it.copy(
                                isEditMode = true,
                                isLoaded = true,
                                title = event.title,
                                description = event.description,
                                eventDate = event.eventDate,
                                eventTime = event.eventTime,
                                selectedCategoryId = event.categoryId,
                                importance = event.importance,
                                attachments = event.attachments,
                                existingEvent = event,
                                hasUnsavedChanges = false
                            )
                        }
                        persistToSavedState()
                    }
                } else {
                    _uiState.update { it.copy(isLoaded = true) }
                }
            }
        } else {
            if (hasDraft) {
                restoreFromSavedState(existingEvent = null, isEditMode = false)
            } else {
                _uiState.update { it.copy(isLoaded = true, hasUnsavedChanges = false) }
                persistToSavedState()
            }
        }
    }

    private fun restoreFromSavedState(existingEvent: EventEntity?, isEditMode: Boolean) {
        val title = savedStateHandle.get<String>(KEY_TITLE) ?: ""
        val description = savedStateHandle.get<String>(KEY_DESCRIPTION) ?: ""
        val eventDate = savedStateHandle.get<Long>(KEY_DATE) ?: defaultDateMillis
        val eventTime = savedStateHandle.get<String?>(KEY_TIME)
        val rawCategoryId = savedStateHandle.get<Long>(KEY_CATEGORY_ID) ?: -1L
        val categoryId = rawCategoryId.takeIf { it > 0L }
        val importance = ImportanceLevel.fromKey(savedStateHandle.get<String>(KEY_IMPORTANCE))
        val attachments = savedStateHandle.get<ArrayList<String>>(KEY_ATTACHMENTS)?.toList() ?: emptyList()

        _uiState.update {
            it.copy(
                isEditMode = isEditMode,
                isLoaded = true,
                title = title,
                description = description,
                eventDate = eventDate,
                eventTime = eventTime,
                selectedCategoryId = categoryId,
                importance = importance,
                attachments = attachments,
                existingEvent = existingEvent,
                hasUnsavedChanges = computeDirty(
                    title = title,
                    description = description,
                    eventDate = eventDate,
                    eventTime = eventTime,
                    categoryId = categoryId,
                    importance = importance,
                    attachments = attachments
                )
            )
        }
    }

    private fun persistToSavedState() {
        val state = _uiState.value
        savedStateHandle[KEY_DRAFT_INITIALIZED] = true
        savedStateHandle[KEY_TITLE] = state.title
        if (state.description.length <= MAX_BUNDLE_DESCRIPTION_CHARS) {
            savedStateHandle[KEY_DESCRIPTION] = state.description
        } else {
            savedStateHandle.remove<String>(KEY_DESCRIPTION)
        }
        savedStateHandle[KEY_DATE] = state.eventDate
        savedStateHandle[KEY_TIME] = state.eventTime
        savedStateHandle[KEY_CATEGORY_ID] = state.selectedCategoryId ?: -1L
        savedStateHandle[KEY_IMPORTANCE] = state.importance.storageKey
        savedStateHandle[KEY_ATTACHMENTS] = ArrayList(state.attachments)
        savedStateHandle[KEY_TEMP_PATHS] = ArrayList(newlyCopiedTempPaths)
    }

    private fun computeDirty(
        title: String,
        description: String,
        eventDate: Long,
        eventTime: String?,
        categoryId: Long?,
        importance: ImportanceLevel,
        attachments: List<String>
    ): Boolean {
        return title != baselineSnapshot.title ||
            description != baselineSnapshot.description ||
            eventDate != baselineSnapshot.eventDate ||
            eventTime != baselineSnapshot.eventTime ||
            categoryId != baselineSnapshot.categoryId ||
            importance != baselineSnapshot.importance ||
            attachments != baselineSnapshot.attachments
    }

    private fun updateDraft(transform: (EventEditorUiState) -> EventEditorUiState) {
        _uiState.update { current ->
            val next = transform(current)
            next.copy(
                hasUnsavedChanges = computeDirty(
                    title = next.title,
                    description = next.description,
                    eventDate = next.eventDate,
                    eventTime = next.eventTime,
                    categoryId = next.selectedCategoryId,
                    importance = next.importance,
                    attachments = next.attachments
                )
            )
        }
        persistToSavedState()
    }

    fun onTitleChange(value: String) {
        updateDraft {
            it.copy(
                title = value,
                titleError = if (value.isNotBlank()) null else it.titleError
            )
        }
    }

    fun onDescriptionChange(value: String) {
        updateDraft { it.copy(description = value) }
    }

    fun onDateSelected(utcMidnightMillis: Long) {
        updateDraft { it.copy(eventDate = utcMidnightMillis) }
    }

    fun onTimeSelected(hour: Int, minute: Int) {
        updateDraft {
            it.copy(eventTime = VietnameseDateTimeUtils.formatTime24h(hour, minute))
        }
    }

    fun onClearTime() {
        updateDraft { it.copy(eventTime = null) }
    }

    fun onCategorySelected(categoryId: Long?) {
        updateDraft { it.copy(selectedCategoryId = categoryId) }
    }

    fun createAndSelectCategory(name: String, icon: String, color: Long) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val newId = repository.addCategory(name = name, icon = icon, color = color)
            onCategorySelected(newId)
        }
    }

    fun onImportanceSelected(importance: ImportanceLevel) {
        updateDraft { it.copy(importance = importance) }
    }

    fun onPhotosPicked(
        uris: List<Uri>,
        onPhotosSaved: ((List<Pair<Int, String>>) -> Unit)? = null
    ) {
        if (uris.isEmpty() || _uiState.value.isProcessingPhotos) return
        _uiState.update {
            it.copy(
                isProcessingPhotos = true,
                processingPhotoCount = uris.size
            )
        }
        viewModelScope.launch {
            try {
                val optimize = preferences?.settingsFlow?.first()?.isPhotoOptimizationEnabled ?: true
                val savedPaths = repository.copyPickedPhotos(uris, optimize = optimize)
                if (savedPaths.isNotEmpty()) {
                    newlyCopiedTempPaths.addAll(savedPaths)
                    var mergedList: List<String> = emptyList()
                    updateDraft { state ->
                        mergedList = (state.attachments + savedPaths).distinct()
                        state.copy(attachments = mergedList)
                    }
                    if (onPhotosSaved != null) {
                        val addedIndexed = savedPaths.distinct().mapNotNull { path ->
                            val idx = mergedList.indexOf(path)
                            if (idx >= 0) (idx + 1) to path else null
                        }
                        if (addedIndexed.isNotEmpty()) {
                            onPhotosSaved(addedIndexed)
                        }
                    }
                }
            } finally {
                _uiState.update {
                    it.copy(
                        isProcessingPhotos = false,
                        processingPhotoCount = 0
                    )
                }
            }
        }
    }

    fun onRemovePhoto(path: String) {
        updateDraft { state ->
            state.copy(attachments = state.attachments.filterNot { it == path })
        }
    }

    fun discardDraftAndCleanup(onDone: () -> Unit) {
        viewModelScope.launch {
            if (newlyCopiedTempPaths.isNotEmpty()) {
                repository.deleteUnusedTempPhotos(newlyCopiedTempPaths.toList())
                newlyCopiedTempPaths.clear()
            }
            savedStateHandle[KEY_DRAFT_INITIALIZED] = false
            onDone()
        }
    }

    fun saveEvent(onSaved: (Long) -> Unit) {
        val current = _uiState.value
        if (current.isSaving || current.isProcessingPhotos) return

        if (current.title.isBlank()) {
            _uiState.update { it.copy(titleError = "Vui lòng nhập tiêu đề sự kiện") }
            return
        }

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val savedId = if (current.isEditMode && current.existingEvent != null) {
                repository.updateExistingEvent(
                    existing = current.existingEvent,
                    title = current.title,
                    description = current.description,
                    eventDate = current.eventDate,
                    eventTime = current.eventTime,
                    categoryId = current.selectedCategoryId,
                    importance = current.importance,
                    attachments = current.attachments
                )
                val unused = newlyCopiedTempPaths.filterNot { it in current.attachments }
                if (unused.isNotEmpty()) repository.deleteUnusedTempPhotos(unused)
                current.existingEvent.id
            } else {
                val id = repository.saveNewEvent(
                    title = current.title,
                    description = current.description,
                    eventDate = current.eventDate,
                    eventTime = current.eventTime,
                    categoryId = current.selectedCategoryId,
                    importance = current.importance,
                    attachments = current.attachments
                )
                val unused = newlyCopiedTempPaths.filterNot { it in current.attachments }
                if (unused.isNotEmpty()) repository.deleteUnusedTempPhotos(unused)
                id
            }
            savedStateHandle[KEY_DRAFT_INITIALIZED] = false
            _uiState.update { it.copy(isSaving = false, hasUnsavedChanges = false) }
            onSaved(savedId)
        }
    }

    fun deleteEvent(onDeleted: () -> Unit) {
        val existing = _uiState.value.existingEvent ?: return
        viewModelScope.launch {
            if (newlyCopiedTempPaths.isNotEmpty()) {
                repository.deleteUnusedTempPhotos(newlyCopiedTempPaths.toList())
            }
            repository.deleteEvent(existing)
            savedStateHandle[KEY_DRAFT_INITIALIZED] = false
            onDeleted()
        }
    }

    override fun onCleared() {
        super.onCleared()
        val isDraftStillOpen = savedStateHandle.get<Boolean>(KEY_DRAFT_INITIALIZED) == true
        if (isDraftStillOpen && newlyCopiedTempPaths.isNotEmpty()) {
            val orphanPaths = newlyCopiedTempPaths.filterNot { it in baselineSnapshot.attachments }
            if (orphanPaths.isNotEmpty()) {
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                    repository.deleteUnusedTempPhotos(orphanPaths)
                }
            }
        }
    }

    companion object {
        private const val KEY_DRAFT_INITIALIZED = "draft_initialized"
        private const val KEY_TITLE = "draft_title"
        private const val KEY_DESCRIPTION = "draft_description"
        private const val KEY_DATE = "draft_event_date"
        private const val KEY_TIME = "draft_event_time"
        private const val KEY_CATEGORY_ID = "draft_category_id"
        private const val KEY_IMPORTANCE = "draft_importance"
        private const val KEY_ATTACHMENTS = "draft_attachments"
        private const val KEY_TEMP_PATHS = "draft_temp_paths"
        private const val MAX_BUNDLE_DESCRIPTION_CHARS = 100_000
    }

    class Factory(
        private val repository: MementoRepository,
        private val eventId: Long?,
        private val initialDateMillis: Long?,
        private val preferences: MementoPreferences? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            val handle = extras.createSavedStateHandle()
            return EventEditorViewModel(repository, handle, eventId, initialDateMillis, preferences) as T
        }
    }
}
