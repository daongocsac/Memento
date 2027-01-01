package com.example.editorial

import kotlin.math.ceil

/**
 * Module 4: Pagination Engine.
 * Uses real text measurement via [EditorialTextMeasurer] to paginate articles onto
 * exact 4:5 (1080×1350) magazine pages with NO hard page cap, NO clipped text,
 * NO orphan lines, NO separated heading+paragraph, and NO split photo+caption.
 */
object PaginationEngine {

    private const val CONTENT_WIDTH = EditorialConstants.PAGE_WIDTH - EditorialConstants.DEFAULT_PADDING_X * 2 // 952
    private const val INTERIOR_ZONE_HEIGHT =
        EditorialConstants.PAGE_HEIGHT - EditorialConstants.RUNNING_HEADER_HEIGHT - EditorialConstants.FOOTER_ZONE_HEIGHT - 36 // 1156
    private const val COVER_ZONE_HEIGHT = 960

    private var activeContentWidth: Int = CONTENT_WIDTH
    private var activeInteriorHeight: Int = INTERIOR_ZONE_HEIGHT
    private var activeCoverHeight: Int = COVER_ZONE_HEIGHT

    fun paginate(
        article: AnalyzedArticle,
        style: EditorialStylePreset,
        fontPair: EditorialFontPair,
        layoutVariant: Int,
        measurer: EditorialTextMeasurer,
        pageOverrides: Map<Int, PageEditOverride> = emptyMap(),
        pageFormat: EditorialPageFormat = EditorialPageFormat.A4_PRINT
    ): List<MagazinePageSpec> {
        activeContentWidth = pageFormat.widthPx - EditorialConstants.DEFAULT_PADDING_X * 2
        activeInteriorHeight = pageFormat.heightPx - EditorialConstants.RUNNING_HEADER_HEIGHT - EditorialConstants.FOOTER_ZONE_HEIGHT - 36
        activeCoverHeight = (pageFormat.heightPx * 0.72f).toInt().coerceAtLeast(COVER_ZONE_HEIGHT)
        val working = article.elements.filterNot {
            (it is ContentElement.Paragraph && it.rawText.isBlank()) ||
                (it is ContentElement.Heading && it.rawText.isBlank()) ||
                (it is ContentElement.Quote && it.rawText.isBlank()) ||
                (it is ContentElement.Bullet && it.rawText.isBlank())
        }.toMutableList()

        // Strip stray leading/trailing dividers only (never drop text or photos!)
        while (working.isNotEmpty() && working.first() is ContentElement.Divider) working.removeAt(0)
        while (working.isNotEmpty() && working.last() is ContentElement.Divider) working.removeAt(working.lastIndex)

        if (working.isEmpty()) {
            return listOf(
                MagazinePageSpec(
                    pageNumber = 1,
                    archetype = PageArchetype.COVER,
                    imagePlacement = ImagePlacement.CENTERED,
                    openingPresentation = style.defaultOpening,
                    columnCount = 1,
                    photoOnLeft = true,
                    isClosing = true
                )
            )
        }

        // For non-inline articles with photos, showcase the first photo on the cover slide
        // without losing any text or other photos.
        if (!article.hasInlinePhotos && article.photos.isNotEmpty() && layoutVariant % 2 == 0) {
            val firstPhotoIdx = working.indexOfFirst { it is ContentElement.Photo }
            if (firstPhotoIdx > 0) {
                val hero = working.removeAt(firstPhotoIdx)
                working.add(0, hero)
            }
        }

        val queue = ArrayDeque(working)
        val rawPages = mutableListOf<MagazinePageSpec>()
        var splitToggle = (layoutVariant % 2 == 0)
        val openingStyle = rotateOpeningStyle(style.defaultOpening, layoutVariant)

        // 1. Cover / Page 1
        val coverOverride = pageOverrides[0]
        rawPages.add(
            buildCoverPage(
                queue = queue,
                style = style,
                fontPair = fontPair,
                openingStyle = coverOverride?.openingStyleOverride ?: openingStyle,
                layoutVariant = layoutVariant,
                measurer = measurer,
                override = coverOverride
            )
        )

        // 2. Interior Pages — dynamic unlimited count driven purely by measured height
        while (queue.isNotEmpty()) {
            while (queue.isNotEmpty() && queue.first() is ContentElement.Divider) {
                queue.removeFirst()
            }
            if (queue.isEmpty()) break

            val pageIdx = rawPages.size
            val override = pageOverrides[pageIdx]
            val leadingPhotos = countLeadingPhotos(queue)

            val page = when {
                leadingPhotos >= 3 -> buildCollagePage(queue, pageIdx, style, fontPair, measurer, maxPhotos = 4.coerceAtMost(leadingPhotos), override = override)
                leadingPhotos == 2 -> buildCollagePage(queue, pageIdx, style, fontPair, measurer, maxPhotos = 2, override = override)
                leadingPhotos == 1 -> {
                    val photo = (queue.removeFirst() as ContentElement.Photo).photo
                    buildSinglePhotoPage(
                        photo = photo,
                        queue = queue,
                        pageIdx = pageIdx,
                        style = style,
                        fontPair = fontPair,
                        photoOnLeft = override?.photoOnLeft ?: splitToggle,
                        layoutVariant = layoutVariant,
                        measurer = measurer,
                        override = override
                    ).also {
                        if (it.archetype == PageArchetype.SPLIT_PHOTO_TEXT) splitToggle = !splitToggle
                    }
                }
                else -> buildTextOrMixedPage(
                    queue = queue,
                    pageIdx = pageIdx,
                    style = style,
                    fontPair = fontPair,
                    openingStyle = override?.openingStyleOverride ?: style.defaultOpening,
                    photoOnLeft = override?.photoOnLeft ?: splitToggle,
                    layoutVariant = layoutVariant,
                    measurer = measurer,
                    override = override
                )
            }
            rawPages.add(page)
        }

        // 3. Rebalance final page if it ended up with a tiny lonely text snippet
        val rebalanced = rebalanceOrphanClosing(rawPages, style, fontPair, measurer)

        // 4. Finalize page numbers, closing marker, and explicit overrides (supports 1-4 & split-hybrid columns!)
        return rebalanced.mapIndexed { idx, spec ->
            val ov = pageOverrides[idx]
            val finalArchetype = ov?.archetypeOverride ?: spec.archetype
            val finalPlacement = ov?.imagePlacementOverride ?: spec.imagePlacement
            val defaultMode = if (spec.columnCount >= 2 || idx == 0) style.defaultColumnLayout else spec.columnLayout
            val finalColumnLayout = ov?.columnLayoutOverride ?: when {
                ov?.columnCountOverride == 4 -> ColumnLayoutMode.FOUR
                ov?.columnCountOverride == 3 -> ColumnLayoutMode.THREE
                ov?.columnCountOverride == 2 -> ColumnLayoutMode.TWO
                ov?.columnCountOverride == 1 -> ColumnLayoutMode.SINGLE
                ov?.archetypeOverride == PageArchetype.TWO_COLUMN -> ColumnLayoutMode.TWO
                else -> defaultMode
            }
            val finalCols = finalColumnLayout.maxColumns.coerceIn(1, 4)
            val finalOpening = ov?.openingStyleOverride ?: spec.openingPresentation
            val finalPhotoSize = ov?.photoSizeOverride ?: spec.photoSize
            spec.copy(
                pageNumber = idx + 1,
                archetype = finalArchetype,
                imagePlacement = finalPlacement,
                columnCount = finalCols,
                columnLayout = finalColumnLayout,
                photoSize = finalPhotoSize,
                openingPresentation = finalOpening,
                photoOnLeft = ov?.photoOnLeft ?: spec.photoOnLeft,
                photoCrops = ov?.photoCrops ?: spec.photoCrops,
                isClosing = idx == rebalanced.lastIndex
            )
        }
    }

    private fun buildCoverPage(
        queue: ArrayDeque<ContentElement>,
        style: EditorialStylePreset,
        fontPair: EditorialFontPair,
        openingStyle: OpeningPresentation,
        layoutVariant: Int,
        measurer: EditorialTextMeasurer,
        override: PageEditOverride?
    ): MagazinePageSpec {
        val coverPlacement = override?.imagePlacementOverride ?: rotateCoverPlacement(style.preferredCoverPlacement, layoutVariant)
        val first = queue.firstOrNull()
        val coverColMode = override?.columnLayoutOverride ?: style.defaultColumnLayout
        val bodySize = when (coverColMode.maxColumns) {
            4 -> 21.5f
            3 -> 23f
            2 -> 25f
            else -> 27f
        }
        val coverCols = coverColMode.maxColumns
        val effectiveTextBudget = when (style.coverTemplate) {
            CoverTemplate.VOGUE_FULLBLEED -> 220
            CoverTemplate.BOX_FRAME_SPINE -> 280
            CoverTemplate.CEREAL_GALLERY_MAT -> 300
            CoverTemplate.NATGEO_FRAME_DARK -> 280
            CoverTemplate.TYPO_MONUMENTAL -> 380
            else -> (activeCoverHeight - 400).coerceAtLeast(240)
        }

        if (first is ContentElement.Photo) {
            queue.removeFirst()
            val photo = first.photo
            val captionH = measurer.measureCaptionHeight(photo.caption, activeContentWidth, fontPair)
            val heroMinH = if (coverPlacement == ImagePlacement.TEXT_OVERLAY) (activeCoverHeight * 0.68f).toInt() else 420
            val textBudget = if (style.coverTemplate == CoverTemplate.EDITORIAL_ANATOMY_3COL ||
                style.coverTemplate == CoverTemplate.NEWSPAPER_BROADSHEET ||
                style.coverTemplate == CoverTemplate.FOOD_LIFESTYLE_GRID
            ) {
                (effectiveTextBudget * coverCols.coerceAtMost(3) * 0.72f).toInt().coerceAtLeast(220)
            } else {
                (activeCoverHeight - heroMinH - captionH - 28).coerceAtLeast(180).coerceAtMost(effectiveTextBudget + 160)
            }
            val trailing = takeElementsToFit(queue, (activeContentWidth / coverCols.coerceAtLeast(1)).coerceAtLeast(220), textBudget, bodySize, fontPair, measurer, allowOpeningDropCap = true)
            return MagazinePageSpec(
                pageNumber = 1,
                archetype = PageArchetype.COVER,
                imagePlacement = coverPlacement,
                openingPresentation = openingStyle,
                columnCount = coverCols,
                columnLayout = coverColMode,
                photoOnLeft = true,
                photos = listOf(photo),
                trailingElements = trailing,
                bodyFontSizePx = bodySize,
                photoSize = override?.photoSizeOverride ?: PhotoSizePreset.LARGE
            )
        }

        // If a short opening paragraph precedes the first photo, keep exact order on the cover!
        val photoIdx = queue.indexOfFirst { it is ContentElement.Photo }
        if (photoIdx in 1..2) {
            val leadCandidates = (0 until photoIdx).map { queue.elementAt(it) }
                .filterNot { it is ContentElement.Divider }
            val leadH = leadCandidates.sumOf {
                measurer.measureElementHeight(it, activeContentWidth, bodySize, fontPair, isOpeningDropCap = it is ContentElement.Paragraph && it.isOpening)
            }
            if (leadH <= 320) {
                val lead = mutableListOf<ContentElement>()
                repeat(photoIdx) {
                    val el = queue.removeFirst()
                    if (el !is ContentElement.Divider) lead.add(el)
                }
                val photo = (queue.removeFirst() as ContentElement.Photo).photo
                val captionH = measurer.measureCaptionHeight(photo.caption, activeContentWidth, fontPair)
                val remBudget = (activeCoverHeight - leadH - 420 - captionH - 48).coerceAtLeast(0)
                val trailing = if (remBudget >= 140 && queue.firstOrNull() !is ContentElement.Photo) {
                    takeElementsToFit(queue, activeContentWidth, remBudget, bodySize, fontPair, measurer, allowSplit = false)
                } else emptyList()
                return MagazinePageSpec(
                    pageNumber = 1,
                    archetype = PageArchetype.COVER,
                    imagePlacement = if (coverPlacement == ImagePlacement.TEXT_OVERLAY) ImagePlacement.FULL_WIDTH else coverPlacement,
                    openingPresentation = openingStyle,
                    columnCount = coverCols,
                    columnLayout = coverColMode,
                    photoOnLeft = true,
                    leadElements = lead,
                    photos = listOf(photo),
                    trailingElements = trailing,
                    bodyFontSizePx = bodySize,
                    photoSize = override?.photoSizeOverride ?: PhotoSizePreset.LARGE
                )
            }
        }

        // Typography / Multi-column cover — preserves 100% of opening text!
        val colW = (activeContentWidth - (coverCols - 1) * 28) / coverCols.coerceAtLeast(1)
        val totalBudget = (activeCoverHeight * coverCols.coerceAtMost(3) * 0.85f).toInt().coerceAtLeast(activeCoverHeight)
        val items = takeElementsToFit(queue, colW.coerceAtLeast(200), totalBudget, bodySize, fontPair, measurer, allowOpeningDropCap = openingStyle == OpeningPresentation.DROP_CAP)
        return MagazinePageSpec(
            pageNumber = 1,
            archetype = PageArchetype.COVER,
            imagePlacement = coverPlacement,
            openingPresentation = openingStyle,
            columnCount = coverCols,
            columnLayout = coverColMode,
            photoOnLeft = true,
            trailingElements = items,
            bodyFontSizePx = bodySize,
            photoSize = override?.photoSizeOverride ?: PhotoSizePreset.LARGE
        )
    }

    private fun buildCollagePage(
        queue: ArrayDeque<ContentElement>,
        pageIdx: Int,
        style: EditorialStylePreset,
        fontPair: EditorialFontPair,
        measurer: EditorialTextMeasurer,
        maxPhotos: Int,
        override: PageEditOverride?
    ): MagazinePageSpec {
        val photos = List(maxPhotos) { (queue.removeFirst() as ContentElement.Photo).photo }
        val trailBudget = if (maxPhotos >= 3) 200 else 280
        val trailing = if (queue.isNotEmpty() && queue.first() !is ContentElement.Photo) {
            takeElementsToFit(queue, CONTENT_WIDTH, trailBudget, 26f, fontPair, measurer, allowSplit = false)
        } else emptyList()
        return MagazinePageSpec(
            pageNumber = pageIdx + 1,
            archetype = PageArchetype.COLLAGE,
            imagePlacement = override?.imagePlacementOverride ?: ImagePlacement.COLLAGE,
            openingPresentation = style.defaultOpening,
            columnCount = 1,
            photoOnLeft = true,
            photos = photos,
            trailingElements = trailing,
            bodyFontSizePx = 26f
        )
    }

    private fun buildSinglePhotoPage(
        photo: AnalyzedPhoto,
        queue: ArrayDeque<ContentElement>,
        pageIdx: Int,
        style: EditorialStylePreset,
        fontPair: EditorialFontPair,
        photoOnLeft: Boolean,
        layoutVariant: Int,
        measurer: EditorialTextMeasurer,
        override: PageEditOverride?
    ): MagazinePageSpec {
        val nextIsText = queue.firstOrNull() != null && queue.firstOrNull() !is ContentElement.Photo
        val bodySize = 27f
        val colWidth = (CONTENT_WIDTH - 30) / 2

        // Prefer alternating SPLIT spread for portrait/square photos paired with moderate text
        val canSplit = nextIsText &&
            (photo.orientation != PhotoOrientation.LANDSCAPE || layoutVariant % 3 == 2) &&
            queue.firstOrNull() !is ContentElement.Heading

        if (canSplit && (override?.archetypeOverride == null || override.archetypeOverride == PageArchetype.SPLIT_PHOTO_TEXT)) {
            val sideItems = takeElementsToFit(queue, colWidth, INTERIOR_ZONE_HEIGHT - 80, bodySize, fontPair, measurer, allowSplit = true)
            if (sideItems.isNotEmpty()) {
                return MagazinePageSpec(
                    pageNumber = pageIdx + 1,
                    archetype = PageArchetype.SPLIT_PHOTO_TEXT,
                    imagePlacement = override?.imagePlacementOverride ?: if (photoOnLeft) ImagePlacement.LEFT_ALIGNED else ImagePlacement.RIGHT_ALIGNED,
                    openingPresentation = style.defaultOpening,
                    columnCount = 1,
                    photoOnLeft = photoOnLeft,
                    photos = listOf(photo),
                    trailingElements = sideItems,
                    bodyFontSizePx = bodySize
                )
            }
        }

        // Large feature photo + text below (or text wrap!)
        val captionH = measurer.measureCaptionHeight(photo.caption, CONTENT_WIDTH, fontPair)
        val placement = override?.imagePlacementOverride ?: when {
            !nextIsText -> ImagePlacement.FULL_WIDTH
            photo.orientation == PhotoOrientation.SQUARE && layoutVariant % 2 == 1 -> ImagePlacement.TEXT_WRAP
            photo.orientation == PhotoOrientation.LANDSCAPE -> ImagePlacement.ABOVE_TEXT
            else -> ImagePlacement.FULL_WIDTH
        }

        val minPhotoH = if (!nextIsText) 780 else 440
        val textBudget = if (nextIsText) (INTERIOR_ZONE_HEIGHT - minPhotoH - captionH - 32).coerceAtLeast(180) else 0
        val trailing = if (nextIsText && textBudget >= 140) {
            takeElementsToFit(queue, CONTENT_WIDTH, textBudget, bodySize, fontPair, measurer, allowSplit = true)
        } else emptyList()

        return MagazinePageSpec(
            pageNumber = pageIdx + 1,
            archetype = PageArchetype.LARGE_PHOTO,
            imagePlacement = placement,
            openingPresentation = style.defaultOpening,
            columnCount = 1,
            photoOnLeft = photoOnLeft,
            photos = listOf(photo),
            trailingElements = trailing,
            bodyFontSizePx = bodySize
        )
    }

    private fun buildTextOrMixedPage(
        queue: ArrayDeque<ContentElement>,
        pageIdx: Int,
        style: EditorialStylePreset,
        fontPair: EditorialFontPair,
        openingStyle: OpeningPresentation,
        photoOnLeft: Boolean,
        layoutVariant: Int,
        measurer: EditorialTextMeasurer,
        override: PageEditOverride?
    ): MagazinePageSpec {
        // Standalone pull-quote spotlight page when quote is long and stands alone
        val head = queue.first()
        if (head is ContentElement.Quote && head.rawText.length >= 60 && queue.size == 1) {
            queue.removeFirst()
            return MagazinePageSpec(
                pageNumber = pageIdx + 1,
                archetype = PageArchetype.PULL_QUOTE,
                imagePlacement = ImagePlacement.CENTERED,
                openingPresentation = openingStyle,
                columnCount = 1,
                photoOnLeft = true,
                trailingElements = listOf(head),
                bodyFontSizePx = 36f
            )
        }

        val hasPhotoSoon = queue.indexOfFirst { it is ContentElement.Photo }
        val desiredMode = override?.columnLayoutOverride ?: style.defaultColumnLayout
        val wantsMultiCol = desiredMode != ColumnLayoutMode.SINGLE ||
            override?.archetypeOverride == PageArchetype.TWO_COLUMN
        val bodySize = when (desiredMode.maxColumns) {
            4 -> 20.5f
            3 -> 22.5f
            2 -> 24.5f
            else -> 27.5f
        }

        // Pair short leading text with the immediately following photo so the page stays full!
        if (hasPhotoSoon in 1..3 && !wantsMultiCol) {
            val leadList = (0 until hasPhotoSoon).map { queue.elementAt(it) }
                .filterNot { it is ContentElement.Divider }
            val leadH = leadList.sumOf { measurer.measureElementHeight(it, activeContentWidth, bodySize, fontPair) }
            if (leadH in 1..480) {
                val lead = mutableListOf<ContentElement>()
                repeat(hasPhotoSoon) {
                    val el = queue.removeFirst()
                    if (el !is ContentElement.Divider) lead.add(el)
                }
                val photo = (queue.removeFirst() as ContentElement.Photo).photo
                val captionH = measurer.measureCaptionHeight(photo.caption, activeContentWidth, fontPair)
                val remForTrail = (activeInteriorHeight - leadH - 420 - captionH - 56).coerceAtLeast(0)
                val trail = if (remForTrail >= 150 && queue.firstOrNull() != null && queue.firstOrNull() !is ContentElement.Photo) {
                    takeElementsToFit(queue, activeContentWidth, remForTrail, bodySize, fontPair, measurer, allowSplit = false)
                } else emptyList()
                return MagazinePageSpec(
                    pageNumber = pageIdx + 1,
                    archetype = PageArchetype.LARGE_PHOTO,
                    imagePlacement = override?.imagePlacementOverride ?: ImagePlacement.INTERLEAVED,
                    openingPresentation = openingStyle,
                    columnCount = desiredMode.maxColumns,
                    columnLayout = desiredMode,
                    photoOnLeft = photoOnLeft,
                    leadElements = lead,
                    photos = listOf(photo),
                    trailingElements = trail,
                    bodyFontSizePx = bodySize,
                    photoSize = override?.photoSizeOverride ?: PhotoSizePreset.LARGE
                )
            }
        }

        // Multi-column (2/3/4 or split-hybrid) OR 1-column editorial essay
        val estTextRunHeight = measureUpcomingTextHeight(queue, activeContentWidth, bodySize, fontPair, measurer)
        val useMultiCol = wantsMultiCol ||
            (override?.columnLayoutOverride == null && override?.columnCountOverride == null &&
                estTextRunHeight > activeInteriorHeight * 0.85f && layoutVariant % 2 == 0)

        if (useMultiCol) {
            val effectiveMode = if (desiredMode == ColumnLayoutMode.SINGLE) ColumnLayoutMode.TWO else desiredMode
            val maxCols = effectiveMode.maxColumns
            val colW = ((activeContentWidth - (maxCols - 1) * 30) / maxCols).coerceAtLeast(180)
            val totalBudget = ((activeInteriorHeight - 28) * maxCols * 0.88f).toInt()
            val items = takeElementsToFit(queue, colW, totalBudget, bodySize, fontPair, measurer, allowSplit = true)
            val totalActualChars = items.sumOf { elementCharCount(it) }
            val actualMode = if (totalActualChars >= 300 || override?.columnLayoutOverride != null) effectiveMode else ColumnLayoutMode.SINGLE
            return MagazinePageSpec(
                pageNumber = pageIdx + 1,
                archetype = if (actualMode != ColumnLayoutMode.SINGLE) PageArchetype.TWO_COLUMN else PageArchetype.SINGLE_COLUMN,
                imagePlacement = override?.imagePlacementOverride ?: ImagePlacement.CENTERED,
                openingPresentation = openingStyle,
                columnCount = actualMode.maxColumns,
                columnLayout = actualMode,
                photoOnLeft = true,
                trailingElements = items,
                bodyFontSizePx = if (actualMode != ColumnLayoutMode.SINGLE) bodySize else 27.5f
            )
        }

        val items = takeElementsToFit(queue, activeContentWidth, activeInteriorHeight, bodySize, fontPair, measurer, allowSplit = true)
        val hasOnlyQuote = items.isNotEmpty() && items.all { it is ContentElement.Quote || it is ContentElement.Divider }
        return MagazinePageSpec(
            pageNumber = pageIdx + 1,
            archetype = if (hasOnlyQuote) PageArchetype.PULL_QUOTE else PageArchetype.SINGLE_COLUMN,
            imagePlacement = ImagePlacement.CENTERED,
            openingPresentation = openingStyle,
            columnCount = 1,
            columnLayout = ColumnLayoutMode.SINGLE,
            photoOnLeft = true,
            trailingElements = items,
            bodyFontSizePx = if (hasOnlyQuote) 34f else bodySize
        )
    }

    private fun takeElementsToFit(
        queue: ArrayDeque<ContentElement>,
        widthPx: Int,
        budgetHeightPx: Int,
        fontSizePx: Float,
        fontPair: EditorialFontPair,
        measurer: EditorialTextMeasurer,
        allowSplit: Boolean = true,
        allowOpeningDropCap: Boolean = false
    ): List<ContentElement> {
        val taken = mutableListOf<ContentElement>()
        var usedH = 0
        var safeBudget = budgetHeightPx.coerceAtLeast(100)

        while (queue.isNotEmpty()) {
            val head = queue.first()
            if (head is ContentElement.Photo) break

            if (head is ContentElement.Divider) {
                if (taken.isNotEmpty()) {
                    val dh = measurer.measureElementHeight(head, widthPx, fontSizePx, fontPair)
                    if (usedH + dh <= safeBudget) {
                        taken.add(queue.removeFirst())
                        usedH += dh
                    } else break
                } else {
                    queue.removeFirst()
                }
                continue
            }

            // Keep heading together with at least the start of the following element!
            if (head is ContentElement.Heading && queue.size >= 2) {
                val headingH = measurer.measureElementHeight(head, widthPx, fontSizePx, fontPair)
                val nextEl = queue.elementAt(1)
                val minFollowerH = if (nextEl is ContentElement.Photo) 260 else minOf(
                    100,
                    measurer.measureElementHeight(nextEl, widthPx, fontSizePx, fontPair)
                )
                if (taken.isNotEmpty() && usedH + headingH + minFollowerH > safeBudget) {
                    break
                }
            }

            val isDropCap = allowOpeningDropCap && head is ContentElement.Paragraph && head.isOpening && taken.isEmpty()
            val h = measurer.measureElementHeight(head, widthPx, fontSizePx, fontPair, isOpeningDropCap = isDropCap)

            if (usedH + h <= safeBudget) {
                taken.add(queue.removeFirst())
                usedH += h
            } else {
                val remaining = safeBudget - usedH
                if (allowSplit && head is ContentElement.Paragraph && remaining >= 110) {
                    val (left, right) = measurer.splitParagraphToFit(
                        rawText = head.rawText,
                        widthPx = widthPx,
                        maxHeightPx = remaining - 16,
                        fontSizePx = fontSizePx,
                        fontPair = fontPair,
                        isContinuation = head.isContinuation
                    )
                    if (left.isNotBlank() && right.isNotBlank()) {
                        queue.removeFirst()
                        queue.addFirst(head.copy(rawText = right, isOpening = false, isContinuation = true))
                        taken.add(head.copy(rawText = left))
                        break
                    }
                }
                if (taken.isEmpty()) {
                    // Always make forward progress without dropping content!
                    if (head is ContentElement.Paragraph) {
                        val (left, right) = measurer.splitParagraphToFit(
                            rawText = head.rawText,
                            widthPx = widthPx,
                            maxHeightPx = (safeBudget - 20).coerceAtLeast(120),
                            fontSizePx = fontSizePx,
                            fontPair = fontPair,
                            isContinuation = head.isContinuation
                        )
                        if (left.isNotBlank() && right.isNotBlank()) {
                            queue.removeFirst()
                            queue.addFirst(head.copy(rawText = right, isOpening = false, isContinuation = true))
                            taken.add(head.copy(rawText = left))
                            break
                        }
                    }
                    taken.add(queue.removeFirst())
                }
                break
            }
        }

        while (taken.isNotEmpty() && taken.last() is ContentElement.Divider) {
            taken.removeAt(taken.lastIndex)
        }
        return taken
    }

    private fun rebalanceOrphanClosing(
        pages: List<MagazinePageSpec>,
        style: EditorialStylePreset,
        fontPair: EditorialFontPair,
        measurer: EditorialTextMeasurer
    ): List<MagazinePageSpec> {
        if (pages.size < 2) return pages
        val mutable = pages.toMutableList()
        val last = mutable.last()
        val prev = mutable[mutable.lastIndex - 1]

        // Only rebalance consecutive text-only pages; never move or drop photos!
        if (last.photos.isEmpty() && prev.photos.isEmpty()) {
            val lastChars = last.allTextElements().sumOf { elementCharCount(it) }
            val prevChars = prev.allTextElements().sumOf { elementCharCount(it) }
            if (lastChars in 1..190 && prevChars + lastChars <= 1550) {
                val combined = prev.trailingElements + last.trailingElements
                val totalH1Col = combined.sumOf {
                    measurer.measureElementHeight(it, CONTENT_WIDTH, EditorialConstants.MIN_READABLE_BODY_PX + 2f, fontPair)
                }
                val colW = (CONTENT_WIDTH - 44) / 2
                val totalH2Col = combined.sumOf {
                    measurer.measureElementHeight(it, colW, EditorialConstants.MIN_READABLE_TWO_COL_PX + 2f, fontPair)
                }
                val prevBudget = if (prev.archetype == PageArchetype.COVER) COVER_ZONE_HEIGHT else INTERIOR_ZONE_HEIGHT
                when {
                    totalH1Col <= prevBudget -> {
                        mutable[mutable.lastIndex - 1] = prev.copy(
                            trailingElements = combined,
                            bodyFontSizePx = EditorialConstants.MIN_READABLE_BODY_PX + 2f
                        )
                        mutable.removeAt(mutable.lastIndex)
                    }
                    prev.archetype != PageArchetype.COVER && totalH2Col <= (INTERIOR_ZONE_HEIGHT - 24) * 2 -> {
                        mutable[mutable.lastIndex - 1] = prev.copy(
                            archetype = PageArchetype.TWO_COLUMN,
                            columnCount = 2,
                            trailingElements = combined,
                            bodyFontSizePx = EditorialConstants.MIN_READABLE_TWO_COL_PX + 2f
                        )
                        mutable.removeAt(mutable.lastIndex)
                    }
                }
            }
        }
        return mutable
    }

    private fun countLeadingPhotos(queue: ArrayDeque<ContentElement>): Int {
        var c = 0
        for (el in queue) {
            if (el is ContentElement.Photo) c++ else break
        }
        return c
    }

    private fun measureUpcomingTextHeight(
        queue: ArrayDeque<ContentElement>,
        widthPx: Int,
        fontSizePx: Float,
        fontPair: EditorialFontPair,
        measurer: EditorialTextMeasurer
    ): Int {
        var sum = 0
        for (el in queue) {
            if (el is ContentElement.Photo) break
            sum += measurer.measureElementHeight(el, widthPx, fontSizePx, fontPair)
        }
        return sum
    }

    private fun elementCharCount(el: ContentElement): Int = when (el) {
        is ContentElement.Heading -> el.rawText.length
        is ContentElement.Paragraph -> el.rawText.length
        is ContentElement.Quote -> el.rawText.length
        is ContentElement.Bullet -> el.rawText.length
        else -> 0
    }

    private fun rotateOpeningStyle(base: OpeningPresentation, variant: Int): OpeningPresentation {
        if (variant == 0) return base
        val all = OpeningPresentation.entries
        return all[(all.indexOf(base) + variant) % all.size]
    }

    private fun rotateCoverPlacement(base: ImagePlacement, variant: Int): ImagePlacement {
        if (variant == 0) return base
        val options = listOf(
            ImagePlacement.FULL_WIDTH,
            ImagePlacement.TEXT_OVERLAY,
            ImagePlacement.ABOVE_TEXT,
            ImagePlacement.CENTERED
        )
        return options[(options.indexOf(base).coerceAtLeast(0) + variant) % options.size]
    }
}
