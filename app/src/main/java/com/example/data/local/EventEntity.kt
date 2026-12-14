package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "events",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["categoryId"]),
        Index(value = ["eventDate"]),
        Index(value = ["importance"])
    ]
)
data class EventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val description: String = "",
    /** UTC midnight timestamp (millis) representing the calendar date when the event happened. */
    val eventDate: Long,
    /** Optional 24-hour time formatted as "HH:mm", or null if unspecified. */
    val eventTime: String? = null,
    /** Local epoch timestamp when the user first recorded this entry. Immutable on edits. */
    val createdAt: Long,
    /** Local epoch timestamp when the user last updated this entry. */
    val updatedAt: Long,
    val categoryId: Long? = null,
    val importance: ImportanceLevel = ImportanceLevel.NORMAL,
    /** List of local app-storage file paths for attached photos. */
    val attachments: List<String> = emptyList(),
    /** Formatted dd/MM/yyyy string for direct full-text search across metadata. */
    val searchableDate: String = "",
    /** Local epoch timestamp when the user marked this event as completed, or null if incomplete. */
    val completedAt: Long? = null
)
