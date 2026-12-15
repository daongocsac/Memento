package com.example.util

import com.example.data.local.EventWithCategory
import java.text.Normalizer
import java.util.Locale

enum class SearchScope(val labelVi: String) {
    ALL("Tất cả"),
    CONTENT("Nội dung bài viết"),
    TITLE("Tiêu đề")
}

data class ContentMatchSnippet(
    val text: String,
    val highlightRanges: List<IntRange>,
    val startsWithEllipsis: Boolean,
    val endsWithEllipsis: Boolean
)

object VietnameseSearchMatcher {
    private val viLocale: Locale = Locale.Builder().setLanguage("vi").setRegion("VN").build()
    private val combiningMarksRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val whitespaceRegex = Regex("\\s+")

    private data class PreparedToken(
        val lower: String,
        val folded: String,
        val hasDiacritics: Boolean
    )

    private data class PreparedQuery(
        val phraseLower: String,
        val phraseFolded: String,
        val phraseHasDiacritics: Boolean,
        val tokens: List<PreparedToken>
    )

    private data class FoldedText(
        val folded: String,
        val indexMap: IntArray
    )

    fun matches(
        item: EventWithCategory,
        rawQuery: String,
        scope: SearchScope = SearchScope.ALL
    ): Boolean {
        val prepared = prepareQuery(rawQuery) ?: return true
        return scoreMatch(item, prepared, scope) > 0
    }

    fun filter(
        items: List<EventWithCategory>,
        rawQuery: String,
        scope: SearchScope = SearchScope.ALL
    ): List<EventWithCategory> {
        val prepared = prepareQuery(rawQuery) ?: return items
        return items.asSequence()
            .mapNotNull { item ->
                val score = scoreMatch(item, prepared, scope)
                if (score > 0) item to score else null
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .toList()
    }

    fun normalizeDisplayText(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFC)

    fun findHighlightRanges(text: String, rawQuery: String): List<IntRange> {
        if (text.isEmpty()) return emptyList()
        val nfcText = normalizeDisplayText(text)
        val prepared = prepareQuery(rawQuery) ?: return emptyList()

        val rawMatches = mutableListOf<IntRange>()
        // Prefer exact phrase matches first, then individual tokens
        collectMatchesInText(
            text = nfcText,
            termLower = prepared.phraseLower,
            termFolded = prepared.phraseFolded,
            hasDiacritics = prepared.phraseHasDiacritics,
            out = rawMatches
        )
        if (prepared.tokens.size > 1 || rawMatches.isEmpty()) {
            prepared.tokens.forEach { token ->
                collectMatchesInText(
                    text = nfcText,
                    termLower = token.lower,
                    termFolded = token.folded,
                    hasDiacritics = token.hasDiacritics,
                    out = rawMatches
                )
            }
        }
        return mergeRanges(rawMatches)
    }

    fun extractContentMatchSnippet(
        description: String,
        rawQuery: String,
        maxSnippetLength: Int = 180
    ): ContentMatchSnippet? {
        if (description.isBlank()) return null
        val nfcDescription = normalizeDisplayText(description)
        prepareQuery(rawQuery) ?: return null
        val ranges = findHighlightRanges(nfcDescription, rawQuery)
        if (ranges.isEmpty()) return null

        val leadingContext = 52
        val anchorMatch = if (ranges.size == 1) {
            ranges.first()
        } else {
            ranges.take(24).maxByOrNull { candidate ->
                val winStart = (candidate.first - leadingContext).coerceAtLeast(0)
                val winEnd = winStart + maxSnippetLength
                var hitCount = 0
                var hitChars = 0
                for (r in ranges) {
                    if (r.first >= winStart && r.last < winEnd) {
                        hitCount++
                        hitChars += (r.last - r.first + 1)
                    }
                }
                hitCount * 1_000 + hitChars
            } ?: ranges.first()
        }

        var start = (anchorMatch.first - leadingContext).coerceAtLeast(0)
        if (start > 0) {
            val spaceAfter = nfcDescription.indexOf(' ', start)
            if (spaceAfter in start until anchorMatch.first) {
                start = spaceAfter + 1
            }
        }

        var end = (start + maxSnippetLength).coerceAtMost(nfcDescription.length)
        if (end <= anchorMatch.last) {
            end = (anchorMatch.last + 40).coerceAtMost(nfcDescription.length)
        }
        if (end < nfcDescription.length) {
            val lastSpace = nfcDescription.lastIndexOf(' ', end)
            if (lastSpace > anchorMatch.last && lastSpace > start + 24) {
                end = lastSpace
            }
        }

        val rawSlice = nfcDescription.substring(start, end)
        val cleanBuilder = StringBuilder(rawSlice.length)
        val rawToCleanIndex = IntArray(rawSlice.length + 1)
        var prevWasSpace = false
        for (i in rawSlice.indices) {
            rawToCleanIndex[i] = cleanBuilder.length
            val ch = rawSlice[i]
            if (ch == '\n' || ch == '\r' || ch == '\t' || ch == ' ') {
                if (!prevWasSpace && cleanBuilder.isNotEmpty()) {
                    cleanBuilder.append(' ')
                }
                prevWasSpace = true
            } else {
                cleanBuilder.append(ch)
                prevWasSpace = false
            }
        }
        val cleanText = cleanBuilder.toString().trimEnd()
        rawToCleanIndex[rawSlice.length] = cleanText.length

        val adjustedRanges = ranges.mapNotNull { r ->
            val clippedStart = (r.first - start).coerceIn(0, rawSlice.length)
            val clippedEndExclusive = (r.last + 1 - start).coerceIn(0, rawSlice.length)
            if (clippedEndExclusive <= clippedStart) return@mapNotNull null
            val mappedStart = rawToCleanIndex[clippedStart].coerceIn(0, cleanText.length)
            val mappedEndExclusive = rawToCleanIndex[clippedEndExclusive].coerceIn(0, cleanText.length)
            if (mappedEndExclusive > mappedStart) {
                mappedStart until mappedEndExclusive
            } else {
                null
            }
        }

        return ContentMatchSnippet(
            text = cleanText,
            highlightRanges = mergeRanges(adjustedRanges),
            startsWithEllipsis = start > 0,
            endsWithEllipsis = end < nfcDescription.length
        )
    }

    private fun prepareQuery(rawQuery: String): PreparedQuery? {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return null
        val phraseLower = normalizeLower(trimmed)
        val phraseFolded = foldAccents(phraseLower)
        val tokens = trimmed.split(whitespaceRegex)
            .asSequence()
            .filter { it.isNotBlank() }
            .distinct()
            .map { token ->
                val lower = normalizeLower(token)
                val folded = foldAccents(lower)
                PreparedToken(
                    lower = lower,
                    folded = folded,
                    hasDiacritics = lower != folded
                )
            }
            .toList()
        return PreparedQuery(
            phraseLower = phraseLower,
            phraseFolded = phraseFolded,
            phraseHasDiacritics = phraseLower != phraseFolded,
            tokens = tokens
        )
    }

    private fun scoreMatch(
        item: EventWithCategory,
        query: PreparedQuery,
        scope: SearchScope
    ): Int {
        val ev = item.event
        val title = ev.title
        val description = ev.description

        return when (scope) {
            SearchScope.TITLE -> scoreSingleField(title, query, baseWeight = 100)
            SearchScope.CONTENT -> scoreSingleField(description, query, baseWeight = 100)
            SearchScope.ALL -> {
                val titleScore = scoreSingleField(title, query, baseWeight = 300)
                val contentScore = scoreSingleField(description, query, baseWeight = 200)
                if (titleScore > 0 || contentScore > 0) {
                    return maxOf(titleScore, contentScore) + (if (titleScore > 0 && contentScore > 0) 50 else 0)
                }

                val extraFields = listOfNotNull(
                    ev.searchableDate,
                    ev.eventTime,
                    item.category?.name,
                    ev.importance.labelVi
                )
                val extraSingleFieldScore = extraFields.maxOfOrNull { scoreSingleField(it, query, baseWeight = 100) } ?: 0
                if (extraSingleFieldScore > 0) return extraSingleFieldScore

                // Cross-field fallback: all tokens appear somewhere across all fields combined
                val combinedText = (listOf(title, description) + extraFields).joinToString(" ")
                val allTokensAcrossFields = query.tokens.isNotEmpty() && query.tokens.all { token ->
                    containsTerm(combinedText, token.lower, token.folded, token.hasDiacritics)
                }
                if (allTokensAcrossFields) 50 else 0
            }
        }
    }

    private fun scoreSingleField(text: String, query: PreparedQuery, baseWeight: Int): Int {
        if (text.isBlank()) return 0
        if (containsTerm(text, query.phraseLower, query.phraseFolded, query.phraseHasDiacritics)) {
            return baseWeight + 50
        }
        if (query.tokens.size > 1 && query.tokens.all { token ->
                containsTerm(text, token.lower, token.folded, token.hasDiacritics)
            }
        ) {
            return baseWeight
        }
        return 0
    }

    private fun containsTerm(
        text: String,
        termLower: String,
        termFolded: String,
        hasDiacritics: Boolean
    ): Boolean {
        if (termLower.isEmpty()) return false
        return if (hasDiacritics) {
            normalizeLower(text).contains(termLower)
        } else {
            foldAccents(normalizeLower(text)).contains(termFolded)
        }
    }

    private fun collectMatchesInText(
        text: String,
        termLower: String,
        termFolded: String,
        hasDiacritics: Boolean,
        out: MutableList<IntRange>
    ) {
        val needle = if (hasDiacritics) termLower else termFolded
        if (needle.isEmpty()) return

        val mapped = foldWithIndexMapping(text, foldMarks = !hasDiacritics)
        var searchStart = 0
        while (searchStart <= mapped.folded.length - needle.length) {
            val idx = mapped.folded.indexOf(needle, startIndex = searchStart)
            if (idx < 0) break
            val endFolded = idx + needle.length - 1
            val origStart = mapped.indexMap[idx]
            val origEnd = mapped.indexMap[endFolded]
            if (origStart in text.indices && origEnd in text.indices && origEnd >= origStart) {
                out.add(origStart..origEnd)
            }
            searchStart = idx + needle.length
        }
    }

    private fun foldWithIndexMapping(text: String, foldMarks: Boolean): FoldedText {
        val foldedBuilder = StringBuilder(text.length)
        val indexMap = IntArray(text.length * 2 + 8)
        var outLen = 0

        for (i in text.indices) {
            val ch = text[i]
            val chLower = ch.toString().lowercase(viLocale)
            val expanded = if (foldMarks) {
                foldAccents(chLower)
            } else {
                chLower
            }
            for (j in expanded.indices) {
                if (outLen < indexMap.size) {
                    foldedBuilder.append(expanded[j])
                    indexMap[outLen] = i
                    outLen++
                }
            }
        }
        return FoldedText(
            folded = foldedBuilder.toString(),
            indexMap = indexMap.copyOf(outLen)
        )
    }

    private fun mergeRanges(ranges: List<IntRange>): List<IntRange> {
        if (ranges.isEmpty()) return emptyList()
        val sorted = ranges.sortedBy { it.first }
        val merged = mutableListOf<IntRange>()
        var current = sorted.first()
        for (i in 1 until sorted.size) {
            val next = sorted[i]
            if (next.first <= current.last + 1) {
                current = current.first..maxOf(current.last, next.last)
            } else {
                merged.add(current)
                current = next
            }
        }
        merged.add(current)
        return merged
    }

    private fun normalizeLower(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFC).lowercase(viLocale)

    internal fun foldAccents(text: String): String {
        val normalized = Normalizer.normalize(text, Normalizer.Form.NFD)
        return combiningMarksRegex.replace(normalized, "")
            .replace('đ', 'd')
            .replace('Đ', 'D')
    }
}
