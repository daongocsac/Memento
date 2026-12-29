package com.example.util

import kotlin.math.ceil

sealed class MagazineToken {
    data class Photo(
        val path: String,
        val caption: String,
        val aspectRatio: Float // width / height
    ) : MagazineToken()

    data class Heading(val rawText: String) : MagazineToken()
    data class Quote(val rawText: String) : MagazineToken()
    data class Bullet(val rawText: String) : MagazineToken()
    data class Paragraph(val rawText: String, val isContinuation: Boolean = false) : MagazineToken()
    data object Divider : MagazineToken()

    fun approxCharCount(): Int = when (this) {
        is Photo -> caption.length
        is Heading -> rawText.length + 12
        is Quote -> rawText.length + 20
        is Bullet -> rawText.length + 8
        is Paragraph -> rawText.length
        is Divider -> 0
    }

    fun isTextBlock(): Boolean = this !is Photo && this !is Divider
}

enum class MagazinePageTemplate {
    COVER_WITH_HERO,
    COVER_TYPOGRAPHY,
    FEATURE_PHOTO_TEXT,
    SPLIT_PHOTO_LEFT,
    SPLIT_PHOTO_RIGHT,
    PHOTO_DIPTYCH,
    PHOTO_GRID_3,
    NEWSPAPER_TWO_COL,
    EDITORIAL_TEXT
}

data class MagazinePagePlan(
    val pageNumber: Int,
    val template: MagazinePageTemplate,
    val leadItems: List<MagazineToken> = emptyList(),
    val photos: List<MagazineToken.Photo> = emptyList(),
    val trailingItems: List<MagazineToken> = emptyList(),
    val isClosingPage: Boolean = false
) {
    fun allTextChars(): Int =
        leadItems.sumOf { it.approxCharCount() } +
            trailingItems.sumOf { it.approxCharCount() }
}

object MagazineLayoutPlanner {

    const val MAX_PAGES = 20

    private const val COVER_LEAD_MAX_CHARS = 340
    private const val COVER_TRAILING_MAX_CHARS = 480
    private const val COVER_TEXT_ONLY_BUDGET = 920
    private const val FEATURE_TEXT_LEAD_BUDGET = 540
    private const val FEATURE_TEXT_TRAIL_BUDGET = 420
    private const val SPLIT_TEXT_MIN_CHARS = 80
    private const val SPLIT_TEXT_MAX_CHARS = 780
    private const val DIPTYCH_TRAIL_MAX_CHARS = 240
    private const val GRID3_TRAIL_MAX_CHARS = 150
    private const val NEWSPAPER_MIN_CHARS = 460
    private const val NEWSPAPER_PAGE_BUDGET = 1480
    private const val EDITORIAL_PAGE_BUDGET = 980
    private const val ORPHAN_MERGE_CHARS = 220

    /**
     * Arranges editorial tokens into balanced 4:5 magazine/newspaper page plans,
     * pairing photos intelligently (cover hero, diptych, 3-photo grid, split spread)
     * and eliminating sparse orphan pages.
     */
    fun planPages(
        inputTokens: List<MagazineToken>,
        promoteFirstPhotoToCover: Boolean = false,
        maxPages: Int = MAX_PAGES
    ): List<MagazinePagePlan> {
        val cleaned = inputTokens.filterNot {
            (it is MagazineToken.Paragraph && it.rawText.isBlank()) ||
                (it is MagazineToken.Heading && it.rawText.isBlank()) ||
                (it is MagazineToken.Quote && it.rawText.isBlank()) ||
                (it is MagazineToken.Bullet && it.rawText.isBlank())
        }.toMutableList()

        if (cleaned.isEmpty()) {
            return listOf(
                MagazinePagePlan(
                    pageNumber = 1,
                    template = MagazinePageTemplate.COVER_TYPOGRAPHY,
                    isClosingPage = true
                )
            )
        }

        // Remove leading/trailing dividers
        while (cleaned.isNotEmpty() && cleaned.first() is MagazineToken.Divider) cleaned.removeAt(0)
        while (cleaned.isNotEmpty() && cleaned.last() is MagazineToken.Divider) cleaned.removeAt(cleaned.lastIndex)

        // When no photos were placed inline by the author, promote the first attached photo
        // to page 1 so the Facebook cover slide immediately feels like a magazine front page.
        if (promoteFirstPhotoToCover) {
            val firstPhotoIdx = cleaned.indexOfFirst { it is MagazineToken.Photo }
            if (firstPhotoIdx > 0) {
                val hero = cleaned.removeAt(firstPhotoIdx)
                cleaned.add(0, hero)
            }
        }

        val queue = ArrayDeque(cleaned)
        val rawPages = mutableListOf<MagazinePagePlan>()
        var splitLeftNext = true

        // 1. Build Page 1 (Cover)
        val coverPage = buildCoverPage(queue)
        rawPages.add(coverPage)

        // 2. Build Pages 2..N
        while (queue.isNotEmpty() && rawPages.size < maxPages) {
            while (queue.isNotEmpty() && queue.first() is MagazineToken.Divider) {
                queue.removeFirst()
            }
            if (queue.isEmpty()) break

            val leadingPhotoCount = countLeadingPhotos(queue)
            when {
                leadingPhotoCount >= 3 -> {
                    val photos = List(3) { queue.removeFirst() as MagazineToken.Photo }
                    val trailing = takeTextUpTo(queue, GRID3_TRAIL_MAX_CHARS, allowSplit = false)
                    rawPages.add(
                        MagazinePagePlan(
                            pageNumber = rawPages.size + 1,
                            template = MagazinePageTemplate.PHOTO_GRID_3,
                            photos = photos,
                            trailingItems = trailing
                        )
                    )
                }

                leadingPhotoCount == 2 -> {
                    val photos = List(2) { queue.removeFirst() as MagazineToken.Photo }
                    val trailing = takeTextUpTo(queue, DIPTYCH_TRAIL_MAX_CHARS, allowSplit = false)
                    rawPages.add(
                        MagazinePagePlan(
                            pageNumber = rawPages.size + 1,
                            template = MagazinePageTemplate.PHOTO_DIPTYCH,
                            photos = photos,
                            trailingItems = trailing
                        )
                    )
                }

                leadingPhotoCount == 1 -> {
                    val photo = queue.removeFirst() as MagazineToken.Photo
                    val nextRun = peekTextRunChars(queue)
                    val isPortraitOrSquare = photo.aspectRatio <= 1.18f
                    val hasHeadingAhead = queue.firstOrNull() is MagazineToken.Heading
                    if (isPortraitOrSquare &&
                        !hasHeadingAhead &&
                        nextRun in SPLIT_TEXT_MIN_CHARS..SPLIT_TEXT_MAX_CHARS
                    ) {
                        val sideItems = takeTextUpTo(queue, SPLIT_TEXT_MAX_CHARS, allowSplit = false)
                        val template = if (splitLeftNext) {
                            MagazinePageTemplate.SPLIT_PHOTO_LEFT
                        } else {
                            MagazinePageTemplate.SPLIT_PHOTO_RIGHT
                        }
                        splitLeftNext = !splitLeftNext
                        rawPages.add(
                            MagazinePagePlan(
                                pageNumber = rawPages.size + 1,
                                template = template,
                                photos = listOf(photo),
                                trailingItems = sideItems
                            )
                        )
                    } else {
                        val trailing = takeTextUpTo(queue, FEATURE_TEXT_TRAIL_BUDGET, allowSplit = true)
                        rawPages.add(
                            MagazinePagePlan(
                                pageNumber = rawPages.size + 1,
                                template = MagazinePageTemplate.FEATURE_PHOTO_TEXT,
                                photos = listOf(photo),
                                trailingItems = trailing
                            )
                        )
                    }
                }

                else -> {
                    // Starts with text — see if a photo appears shortly so we can pair them into one rich spread
                    val textBeforePhotoChars = peekTextRunChars(queue)
                    val hasPhotoAfterText = hasPhotoSoonAfterText(queue)
                    if (hasPhotoAfterText && textBeforePhotoChars <= FEATURE_TEXT_LEAD_BUDGET) {
                        val lead = takeTextUpTo(queue, FEATURE_TEXT_LEAD_BUDGET, allowSplit = false)
                        while (queue.isNotEmpty() && queue.first() is MagazineToken.Divider) {
                            queue.removeFirst()
                        }
                        val photo = queue.firstOrNull() as? MagazineToken.Photo
                        if (photo != null) {
                            queue.removeFirst()
                            // If a short text chunk follows too, tuck it right under the photo
                            val trailBudget = (FEATURE_TEXT_LEAD_BUDGET + FEATURE_TEXT_TRAIL_BUDGET - lead.sumOf { it.approxCharCount() })
                                .coerceIn(0, 320)
                            val trail = if (trailBudget >= 100 && peekTextRunChars(queue) in 1..trailBudget) {
                                takeTextUpTo(queue, trailBudget, allowSplit = false)
                            } else {
                                emptyList()
                            }
                            rawPages.add(
                                MagazinePagePlan(
                                    pageNumber = rawPages.size + 1,
                                    template = MagazinePageTemplate.FEATURE_PHOTO_TEXT,
                                    leadItems = lead,
                                    photos = listOf(photo),
                                    trailingItems = trail
                                )
                            )
                        } else {
                            rawPages.add(buildTextOnlyPage(rawPages.size + 1, lead))
                        }
                    } else {
                        val budget = if (textBeforePhotoChars >= NEWSPAPER_MIN_CHARS) {
                            NEWSPAPER_PAGE_BUDGET
                        } else {
                            EDITORIAL_PAGE_BUDGET
                        }
                        val items = takeTextUpTo(queue, budget, allowSplit = true)
                        rawPages.add(buildTextOnlyPage(rawPages.size + 1, items))
                    }
                }
            }
        }

        // 3. Anti-orphan rebalancing pass
        val rebalanced = rebalanceTrailingOrphan(rawPages)

        return rebalanced.mapIndexed { idx, page ->
            page.copy(
                pageNumber = idx + 1,
                isClosingPage = idx == rebalanced.lastIndex
            )
        }
    }

    private fun buildCoverPage(queue: ArrayDeque<MagazineToken>): MagazinePagePlan {
        // Case A: Starts with a photo -> classic Magazine Cover with hero photo on top
        val first = queue.firstOrNull()
        if (first is MagazineToken.Photo) {
            queue.removeFirst()
            val trailing = takeTextUpTo(queue, COVER_TRAILING_MAX_CHARS, allowSplit = true)
            return MagazinePagePlan(
                pageNumber = 1,
                template = MagazinePageTemplate.COVER_WITH_HERO,
                photos = listOf(first),
                trailingItems = trailing
            )
        }

        // Case B: Short opening text immediately followed by inline photo -> keep exact order on cover
        val charsBeforePhoto = peekTextRunChars(queue)
        if (hasPhotoSoonAfterText(queue) && charsBeforePhoto <= COVER_LEAD_MAX_CHARS) {
            val lead = takeTextUpTo(queue, COVER_LEAD_MAX_CHARS, allowSplit = false)
            while (queue.isNotEmpty() && queue.first() is MagazineToken.Divider) {
                queue.removeFirst()
            }
            val hero = queue.firstOrNull() as? MagazineToken.Photo
            if (hero != null) {
                queue.removeFirst()
                val remainingTrailBudget = (COVER_TRAILING_MAX_CHARS - lead.sumOf { it.approxCharCount() })
                    .coerceAtLeast(180)
                val trailing = if (peekTextRunChars(queue) <= remainingTrailBudget) {
                    takeTextUpTo(queue, remainingTrailBudget, allowSplit = false)
                } else {
                    emptyList()
                }
                return MagazinePagePlan(
                    pageNumber = 1,
                    template = MagazinePageTemplate.COVER_WITH_HERO,
                    leadItems = lead,
                    photos = listOf(hero),
                    trailingItems = trailing
                )
            }
        }

        // Case C: Pure typography magazine cover
        val items = takeTextUpTo(queue, COVER_TEXT_ONLY_BUDGET, allowSplit = true)
        return MagazinePagePlan(
            pageNumber = 1,
            template = MagazinePageTemplate.COVER_TYPOGRAPHY,
            trailingItems = items
        )
    }

    private fun buildTextOnlyPage(pageNumber: Int, items: List<MagazineToken>): MagazinePagePlan {
        val totalChars = items.sumOf { it.approxCharCount() }
        val hasOnlyQuote = items.all { it is MagazineToken.Quote || it is MagazineToken.Divider }
        val hasHeading = items.any { it is MagazineToken.Heading }
        val useTwoCol = !hasOnlyQuote &&
            !hasHeading &&
            totalChars >= NEWSPAPER_MIN_CHARS &&
            items.count { it is MagazineToken.Paragraph || it is MagazineToken.Bullet } >= 1
        return MagazinePagePlan(
            pageNumber = pageNumber,
            template = if (useTwoCol) MagazinePageTemplate.NEWSPAPER_TWO_COL else MagazinePageTemplate.EDITORIAL_TEXT,
            trailingItems = items
        )
    }

    private fun rebalanceTrailingOrphan(pages: List<MagazinePagePlan>): List<MagazinePagePlan> {
        if (pages.size < 2) return pages
        val result = pages.toMutableList()
        val last = result.last()
        val prev = result[result.lastIndex - 1]

        // Merge tiny trailing text-only page into previous text-only page so no page looks empty
        if (last.photos.isEmpty() &&
            last.allTextChars() in 1..ORPHAN_MERGE_CHARS &&
            prev.photos.isEmpty() &&
            (prev.template == MagazinePageTemplate.EDITORIAL_TEXT ||
                prev.template == MagazinePageTemplate.NEWSPAPER_TWO_COL ||
                prev.template == MagazinePageTemplate.COVER_TYPOGRAPHY)
        ) {
            val combinedChars = prev.allTextChars() + last.allTextChars()
            if (combinedChars <= NEWSPAPER_PAGE_BUDGET + 220) {
                val mergedItems = prev.trailingItems + last.trailingItems
                val upgradedTemplate = when {
                    prev.template == MagazinePageTemplate.COVER_TYPOGRAPHY -> MagazinePageTemplate.COVER_TYPOGRAPHY
                    combinedChars >= NEWSPAPER_MIN_CHARS -> MagazinePageTemplate.NEWSPAPER_TWO_COL
                    else -> MagazinePageTemplate.EDITORIAL_TEXT
                }
                result[result.lastIndex - 1] = prev.copy(
                    template = upgradedTemplate,
                    trailingItems = mergedItems
                )
                result.removeAt(result.lastIndex)
                return result
            }
        }

        // Balance two consecutive text-only pages when the previous is packed and the last is light
        if (last.photos.isEmpty() &&
            prev.photos.isEmpty() &&
            prev.template == MagazinePageTemplate.NEWSPAPER_TWO_COL &&
            last.allTextChars() < 340 &&
            prev.trailingItems.size >= 2
        ) {
            val combined = (prev.trailingItems + last.trailingItems).toMutableList()
            val targetHalf = ceil(combined.sumOf { it.approxCharCount() } / 2.0).toInt()
            val firstHalf = mutableListOf<MagazineToken>()
            var acc = 0
            while (combined.size > 1 && (firstHalf.isEmpty() || acc + combined.first().approxCharCount() <= targetHalf + 140)) {
                val tok = combined.removeAt(0)
                firstHalf.add(tok)
                acc += tok.approxCharCount()
            }
            if (combined.isNotEmpty() && firstHalf.isNotEmpty()) {
                result[result.lastIndex - 1] = buildTextOnlyPage(prev.pageNumber, firstHalf)
                result[result.lastIndex] = buildTextOnlyPage(last.pageNumber, combined)
            }
        }
        return result
    }

    private fun countLeadingPhotos(queue: ArrayDeque<MagazineToken>): Int {
        var count = 0
        for (tok in queue) {
            if (tok is MagazineToken.Photo) count++ else break
        }
        return count
    }

    private fun peekTextRunChars(queue: ArrayDeque<MagazineToken>): Int {
        var sum = 0
        for (tok in queue) {
            if (tok is MagazineToken.Photo) break
            sum += tok.approxCharCount()
        }
        return sum
    }

    private fun hasPhotoSoonAfterText(queue: ArrayDeque<MagazineToken>): Boolean {
        for (tok in queue) {
            if (tok is MagazineToken.Photo) return true
        }
        return false
    }

    private fun takeTextUpTo(
        queue: ArrayDeque<MagazineToken>,
        maxChars: Int,
        allowSplit: Boolean
    ): List<MagazineToken> {
        val taken = mutableListOf<MagazineToken>()
        var used = 0
        while (queue.isNotEmpty()) {
            val head = queue.first()
            if (head is MagazineToken.Photo) break
            if (head is MagazineToken.Divider) {
                if (taken.isNotEmpty()) taken.add(head)
                queue.removeFirst()
                continue
            }

            val cost = head.approxCharCount()
            if (taken.isEmpty()) {
                if (allowSplit && head is MagazineToken.Paragraph && cost > maxChars && maxChars >= 120) {
                    val (left, right) = splitParagraphAtSentence(head.rawText, maxChars)
                    queue.removeFirst()
                    queue.addFirst(MagazineToken.Paragraph(right, isContinuation = true))
                    taken.add(MagazineToken.Paragraph(left, isContinuation = head.isContinuation))
                    break
                } else {
                    taken.add(queue.removeFirst())
                    used += cost
                }
            } else if (used + cost <= maxChars) {
                taken.add(queue.removeFirst())
                used += cost
            } else {
                val remaining = maxChars - used
                if (allowSplit && head is MagazineToken.Paragraph && remaining >= 200) {
                    val (left, right) = splitParagraphAtSentence(head.rawText, remaining)
                    if (left.length >= 120 && right.length >= 60) {
                        queue.removeFirst()
                        queue.addFirst(MagazineToken.Paragraph(right, isContinuation = true))
                        taken.add(MagazineToken.Paragraph(left, isContinuation = head.isContinuation))
                    }
                }
                break
            }
        }
        while (taken.isNotEmpty() && taken.last() is MagazineToken.Divider) {
            taken.removeAt(taken.lastIndex)
        }
        return taken
    }

    /**
     * Splits a long paragraph cleanly at the closest sentence/punctuation boundary before [maxChars],
     * falling back to a word boundary so Vietnamese words are never cut in half.
     * Avoids breaking inside `[mau:...]` tags when possible.
     */
    internal fun splitParagraphAtSentence(text: String, maxChars: Int): Pair<String, String> {
        val trimmed = text.trim()
        if (trimmed.length <= maxChars) return trimmed to ""
        val safeMax = maxChars.coerceIn(40, trimmed.length - 1)

        // Prefer sentence enders between 45% and 100% of safeMax
        val minPreferred = (safeMax * 0.45f).toInt().coerceAtLeast(1)
        var splitAt = -1
        for (idx in safeMax downTo minPreferred) {
            val ch = trimmed[idx - 1]
            if ((ch == '.' || ch == '!' || ch == '?' || ch == '…') &&
                (idx >= trimmed.length || trimmed[idx].isWhitespace()) &&
                !isInsideOpenColorTag(trimmed, idx)
            ) {
                splitAt = idx
                break
            }
        }
        // Fallback: comma/semicolon
        if (splitAt == -1) {
            for (idx in safeMax downTo minPreferred) {
                val ch = trimmed[idx - 1]
                if ((ch == ';' || ch == ':' || ch == ',') &&
                    idx < trimmed.length && trimmed[idx].isWhitespace() &&
                    !isInsideOpenColorTag(trimmed, idx)
                ) {
                    splitAt = idx
                    break
                }
            }
        }
        // Final fallback: whitespace boundary
        if (splitAt == -1) {
            for (idx in safeMax downTo minPreferred) {
                if (trimmed[idx].isWhitespace() && !isInsideOpenColorTag(trimmed, idx)) {
                    splitAt = idx
                    break
                }
            }
        }
        if (splitAt == -1) splitAt = safeMax

        val first = trimmed.substring(0, splitAt).trimEnd()
        val second = trimmed.substring(splitAt).trimStart()
        return first to second
    }

    private fun isInsideOpenColorTag(text: String, index: Int): Boolean {
        val prefix = text.substring(0, index.coerceIn(0, text.length))
        val openCount = Regex("\\[mau:[^\\]]+\\]").findAll(prefix).count()
        val closeCount = Regex("\\[/mau\\]").findAll(prefix).count()
        return openCount > closeCount
    }
}
