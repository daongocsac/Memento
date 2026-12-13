package com.example.data.local

import androidx.room.TypeConverter
import org.json.JSONArray

class MementoConverters {
    @TypeConverter
    fun fromImportance(importance: ImportanceLevel): String = importance.storageKey

    @TypeConverter
    fun toImportance(value: String?): ImportanceLevel = ImportanceLevel.fromKey(value)

    @TypeConverter
    fun fromAttachments(list: List<String>): String {
        val array = JSONArray()
        list.forEach { array.put(it) }
        return array.toString()
    }

    @TypeConverter
    fun toAttachments(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optString(i)
                    if (item.isNotBlank()) add(item)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
