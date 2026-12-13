package com.example.util

import com.example.data.local.EventWithCategory
import java.text.Normalizer
import java.util.Locale

object VietnameseSearchMatcher {
    private val viLocale: Locale = Locale.Builder().setLanguage("vi").setRegion("VN").build()
    private val combiningMarksRegex = Regex("\\p{InCombiningDiacriticalMarks}+")

    fun matches(item: EventWithCategory, rawQuery: String): Boolean {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return true

        val queryLower = Normalizer.normalize(trimmed, Normalizer.Form.NFC).lowercase(viLocale)
        val queryFolded = foldAccents(queryLower)
        val queryHasDiacritics = queryLower != queryFolded

        val ev = item.event
        val searchableFields = listOfNotNull(
            ev.title,
            ev.description,
            ev.searchableDate,
            ev.eventTime,
            item.category?.name,
            ev.importance.labelVi
        )

        return searchableFields.any { field ->
            val fieldLower = Normalizer.normalize(field, Normalizer.Form.NFC).lowercase(viLocale)
            if (queryHasDiacritics) {
                fieldLower.contains(queryLower)
            } else {
                foldAccents(fieldLower).contains(queryFolded)
            }
        }
    }

    fun filter(items: List<EventWithCategory>, rawQuery: String): List<EventWithCategory> {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return items
        return items.filter { matches(it, trimmed) }
    }

    internal fun foldAccents(text: String): String {
        val normalized = Normalizer.normalize(text, Normalizer.Form.NFD)
        return combiningMarksRegex.replace(normalized, "")
            .replace('đ', 'd')
            .replace('Đ', 'D')
    }
}
