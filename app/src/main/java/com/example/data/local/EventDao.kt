package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {
    @Transaction
    @Query(
        """
        SELECT * FROM events
        ORDER BY eventDate DESC,
                 CASE WHEN eventTime IS NULL THEN 1 ELSE 0 END ASC,
                 eventTime DESC,
                 createdAt DESC
        """
    )
    fun observeAllEventsWithCategory(): Flow<List<EventWithCategory>>

    @Transaction
    @Query(
        """
        SELECT * FROM events
        WHERE eventDate = :eventDate
        ORDER BY CASE WHEN eventTime IS NULL THEN 1 ELSE 0 END ASC,
                 eventTime ASC,
                 createdAt DESC
        """
    )
    fun observeEventsByDate(eventDate: Long): Flow<List<EventWithCategory>>

    @Transaction
    @Query(
        """
        SELECT * FROM events
        WHERE eventDate BETWEEN :startDate AND :endDate
        ORDER BY eventDate DESC,
                 CASE WHEN eventTime IS NULL THEN 1 ELSE 0 END ASC,
                 eventTime DESC,
                 createdAt DESC
        """
    )
    fun observeEventsInRange(startDate: Long, endDate: Long): Flow<List<EventWithCategory>>

    @Transaction
    @Query("SELECT * FROM events WHERE id = :eventId LIMIT 1")
    fun observeEventById(eventId: Long): Flow<EventWithCategory?>

    @Transaction
    @Query("SELECT * FROM events WHERE id = :eventId LIMIT 1")
    suspend fun getEventById(eventId: Long): EventWithCategory?

    @Query("SELECT * FROM events")
    suspend fun getAllEventsOnce(): List<EventEntity>

    @Transaction
    @Query(
        """
        SELECT events.* FROM events
        LEFT JOIN categories ON events.categoryId = categories.id
        WHERE (
            :query = ''
            OR events.title LIKE '%' || :query || '%' COLLATE NOCASE
            OR events.description LIKE '%' || :query || '%' COLLATE NOCASE
            OR events.searchableDate LIKE '%' || :query || '%' COLLATE NOCASE
            OR IFNULL(events.eventTime, '') LIKE '%' || :query || '%' COLLATE NOCASE
            OR IFNULL(categories.name, '') LIKE '%' || :query || '%' COLLATE NOCASE
            OR (
                CASE events.importance
                    WHEN 'NORMAL' THEN 'Thông thường'
                    WHEN 'IMPORTANT' THEN 'Quan trọng'
                    WHEN 'VERY_IMPORTANT' THEN 'Rất quan trọng'
                    ELSE ''
                END
            ) LIKE '%' || :query || '%' COLLATE NOCASE
        )
        AND (:categoryId IS NULL OR events.categoryId = :categoryId)
        AND (:importance IS NULL OR events.importance = :importance)
        AND (:startDate IS NULL OR events.eventDate >= :startDate)
        AND (:endDate IS NULL OR events.eventDate <= :endDate)
        ORDER BY events.eventDate DESC,
                 CASE WHEN events.eventTime IS NULL THEN 1 ELSE 0 END ASC,
                 events.eventTime DESC,
                 events.createdAt DESC
        """
    )
    fun searchEvents(
        query: String,
        categoryId: Long?,
        importance: String?,
        startDate: Long?,
        endDate: Long?
    ): Flow<List<EventWithCategory>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: EventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<EventEntity>)

    @Update
    suspend fun updateEvent(event: EventEntity)

    @Query("DELETE FROM events WHERE id = :eventId")
    suspend fun deleteEventById(eventId: Long)

    @Query("DELETE FROM events")
    suspend fun deleteAllEvents()
}
