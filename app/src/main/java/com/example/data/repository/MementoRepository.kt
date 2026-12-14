package com.example.data.repository

import android.net.Uri
import com.example.data.local.CategoryDao
import com.example.data.local.CategoryEntity
import com.example.data.local.EventDao
import com.example.data.local.EventEntity
import com.example.data.local.EventWithCategory
import com.example.data.local.ImportanceLevel
import com.example.data.local.MementoDatabase
import com.example.data.storage.PhotoStorage
import com.example.util.VietnameseDateTimeUtils
import com.example.util.VietnameseSearchMatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalCoroutinesApi::class)
class MementoRepository(
    private val eventDaoProvider: () -> EventDao,
    private val categoryDaoProvider: () -> CategoryDao,
    private val mediaStorageManager: PhotoStorage,
    private val transactionRunner: suspend (suspend () -> Unit) -> Unit = { it() }
) {
    constructor(
        eventDao: EventDao,
        categoryDao: CategoryDao,
        mediaStorageManager: PhotoStorage
    ) : this({ eventDao }, { categoryDao }, mediaStorageManager, { it() })

    private val databaseRevision = MutableStateFlow(0L)

    fun notifyDatabaseReplaced() {
        databaseRevision.value = databaseRevision.value + 1L
    }

    fun observeAllEvents(): Flow<List<EventWithCategory>> =
        databaseRevision.flatMapLatest { eventDaoProvider().observeAllEventsWithCategory() }

    fun observeEventsByDate(eventDate: Long): Flow<List<EventWithCategory>> =
        databaseRevision.flatMapLatest { eventDaoProvider().observeEventsByDate(eventDate) }

    fun observeEventsInRange(startDate: Long, endDate: Long): Flow<List<EventWithCategory>> =
        databaseRevision.flatMapLatest { eventDaoProvider().observeEventsInRange(startDate, endDate) }

    fun observeEventById(eventId: Long): Flow<EventWithCategory?> =
        databaseRevision.flatMapLatest { eventDaoProvider().observeEventById(eventId) }

    suspend fun getEventById(eventId: Long): EventWithCategory? = eventDaoProvider().getEventById(eventId)

    fun searchEvents(
        query: String,
        categoryId: Long?,
        importance: ImportanceLevel?,
        startDate: Long?,
        endDate: Long?
    ): Flow<List<EventWithCategory>> = databaseRevision.flatMapLatest {
        eventDaoProvider().searchEvents(
            query = "",
            categoryId = categoryId,
            importance = importance?.storageKey,
            startDate = startDate,
            endDate = endDate
        ).map { items ->
            VietnameseSearchMatcher.filter(items, query)
        }
    }

    fun observeCategories(): Flow<List<CategoryEntity>> =
        databaseRevision.flatMapLatest { categoryDaoProvider().observeAllCategories() }

    suspend fun ensureDefaultCategories() {
        transactionRunner {
            val dao = categoryDaoProvider()
            if (dao.countCategories() == 0) {
                dao.insertCategories(MementoDatabase.defaultCategories)
            }
        }
    }

    suspend fun saveNewEvent(
        title: String,
        description: String,
        eventDate: Long,
        eventTime: String?,
        categoryId: Long?,
        importance: ImportanceLevel,
        attachments: List<String>
    ): Long {
        var insertedId = 0L
        transactionRunner {
            val now = System.currentTimeMillis()
            val entity = EventEntity(
                title = title.trim(),
                description = description.trim(),
                eventDate = eventDate,
                eventTime = eventTime?.takeIf { it.isNotBlank() },
                createdAt = now,
                updatedAt = now,
                categoryId = categoryId,
                importance = importance,
                attachments = attachments,
                searchableDate = VietnameseDateTimeUtils.formatDateDdMmYyyy(eventDate)
            )
            insertedId = eventDaoProvider().insertEvent(entity)
        }
        return insertedId
    }

    suspend fun updateExistingEvent(
        existing: EventEntity,
        title: String,
        description: String,
        eventDate: Long,
        eventTime: String?,
        categoryId: Long?,
        importance: ImportanceLevel,
        attachments: List<String>
    ) {
        val removedPhotos = existing.attachments.filterNot { it in attachments }
        transactionRunner {
            val updated = existing.copy(
                title = title.trim(),
                description = description.trim(),
                eventDate = eventDate,
                eventTime = eventTime?.takeIf { it.isNotBlank() },
                // Preserve createdAt; only update updatedAt
                updatedAt = System.currentTimeMillis(),
                categoryId = categoryId,
                importance = importance,
                attachments = attachments,
                searchableDate = VietnameseDateTimeUtils.formatDateDdMmYyyy(eventDate),
                completedAt = existing.completedAt
            )
            eventDaoProvider().updateEvent(updated)
        }
        if (removedPhotos.isNotEmpty()) {
            mediaStorageManager.deleteFiles(removedPhotos)
        }
    }

    suspend fun setEventCompletion(event: EventEntity, completedAt: Long?) {
        transactionRunner {
            eventDaoProvider().updateEvent(
                event.copy(completedAt = completedAt)
            )
        }
    }

    suspend fun deleteEvent(event: EventEntity) {
        transactionRunner {
            eventDaoProvider().deleteEventById(event.id)
        }
        mediaStorageManager.deleteFiles(event.attachments)
    }

    suspend fun copyPickedPhotos(uris: List<Uri>, optimize: Boolean = true): List<String> {
        return mediaStorageManager.copyUrisToInternalStorage(uris, optimize = optimize)
    }

    suspend fun deleteUnusedTempPhotos(paths: List<String>) {
        mediaStorageManager.deleteFiles(paths)
    }

    suspend fun addCategory(name: String, icon: String, color: Long): Long {
        var id = 0L
        transactionRunner {
            id = categoryDaoProvider().insertCategory(
                CategoryEntity(
                    name = name.trim(),
                    icon = icon,
                    color = color,
                    isDefault = false,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
        return id
    }

    suspend fun updateCategory(category: CategoryEntity) {
        transactionRunner {
            categoryDaoProvider().updateCategory(category.copy(name = category.name.trim()))
        }
    }

    suspend fun deleteCategory(categoryId: Long) {
        transactionRunner {
            categoryDaoProvider().deleteCategoryById(categoryId)
        }
    }
}
