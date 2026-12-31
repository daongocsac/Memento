package com.example.editorial

import android.graphics.BitmapFactory
import com.example.data.local.EventWithCategory
import com.example.util.MementoRichText
import com.example.util.RichTextBlock
import com.example.util.VietnameseDateTimeUtils
import java.io.File
import java.security.MessageDigest
import kotlin.math.ceil

/**
 * Module 1: Article Analyzer.
 * Faithfully parses an entry into ordered [ContentElement]s without altering,
 * dropping, rewriting, or reordering a single word or caption.
 */
object ArticleAnalyzer {

    data class PhotoDimension(val widthPx: Int, val heightPx: Int)

    fun analyze(
        item: EventWithCategory,
        dimensionProvider: (String) -> PhotoDimension = ::readPhotoDimensionFromDisk
    ): AnalyzedArticle {
        val ev = item.event
        val title = ev.title.trim()
        val blocks = MementoRichText.parseBlocks(ev.description)

        val elements = mutableListOf<ContentElement>()
        val analyzedPhotos = mutableListOf<AnalyzedPhoto>()
        val inlineIndices = mutableSetOf<Int>()
        var orderCounter = 0
        var markedOpening = false

        for (block in blocks) {
            when (block) {
                is RichTextBlock.Heading -> {
                    val raw = block.text.trim()
                    if (raw.isNotEmpty()) {
                        elements.add(ContentElement.Heading(orderCounter++, block.level, raw))
                    }
                }

                is RichTextBlock.Quote -> {
                    val raw = block.text.trim()
                    if (raw.isNotEmpty()) {
                        elements.add(ContentElement.Quote(orderCounter++, raw))
                    }
                }

                is RichTextBlock.Bullet -> {
                    val raw = block.text.trim()
                    if (raw.isNotEmpty()) {
                        elements.add(ContentElement.Bullet(orderCounter++, raw))
                    }
                }

                is RichTextBlock.Divider -> {
                    elements.add(ContentElement.Divider(orderCounter++))
                }

                is RichTextBlock.InlineImage -> {
                    val path = ev.attachments.getOrNull(block.oneBasedIndex - 1)
                    if (path != null && File(path).let { it.exists() && it.isFile }) {
                        // Avoid unintended duplicate image if referenced twice; keep caption intact if unique
                        if (inlineIndices.add(block.oneBasedIndex)) {
                            val dim = dimensionProvider(path)
                            val ratio = safeRatio(dim.widthPx, dim.heightPx)
                            val photo = AnalyzedPhoto(
                                oneBasedIndex = block.oneBasedIndex,
                                path = path,
                                caption = block.caption.trim(),
                                widthPx = dim.widthPx,
                                heightPx = dim.heightPx,
                                aspectRatio = ratio,
                                orientation = classifyOrientation(ratio),
                                isInline = true
                            )
                            analyzedPhotos.add(photo)
                            elements.add(ContentElement.Photo(orderCounter++, photo))
                        }
                    }
                }

                is RichTextBlock.Paragraph -> {
                    val subLines = block.text.split('\n')
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                    for (line in subLines) {
                        val isOpening = !markedOpening
                        if (isOpening) markedOpening = true
                        elements.add(
                            ContentElement.Paragraph(
                                orderIndex = orderCounter++,
                                rawText = line,
                                isOpening = isOpening
                            )
                        )
                    }
                }
            }
        }

        val hasInlinePhotos = inlineIndices.isNotEmpty()

        // Append remaining unplaced attachments in exact original order
        ev.attachments.forEachIndexed { idx, path ->
            val oneBased = idx + 1
            if (oneBased !in inlineIndices && File(path).let { it.exists() && it.isFile }) {
                val dim = dimensionProvider(path)
                val ratio = safeRatio(dim.widthPx, dim.heightPx)
                val photo = AnalyzedPhoto(
                    oneBasedIndex = oneBased,
                    path = path,
                    caption = "",
                    widthPx = dim.widthPx,
                    heightPx = dim.heightPx,
                    aspectRatio = ratio,
                    orientation = classifyOrientation(ratio),
                    isInline = false
                )
                analyzedPhotos.add(photo)
                elements.add(ContentElement.Photo(orderCounter++, photo))
            }
        }

        val openingParagraph = elements.filterIsInstance<ContentElement.Paragraph>().firstOrNull()
        val openingPlain = openingParagraph?.let {
            MementoRichText.parseInlineAnnotatedString(it.rawText).text
        }.orEmpty()
        val openingChars = openingPlain.length
        val openingLines = ceil(openingChars / 46.0).toInt().coerceAtLeast(if (openingChars > 0) 1 else 0)

        val wordCount = MementoRichText.countWords(
            elements.joinToString(" ") { el ->
                when (el) {
                    is ContentElement.Heading -> el.rawText
                    is ContentElement.Paragraph -> el.rawText
                    is ContentElement.Quote -> el.rawText
                    is ContentElement.Bullet -> el.rawText
                    else -> ""
                }
            }
        ).wordCount

        val paragraphCount = elements.count { it is ContentElement.Paragraph }
        val landscapeCount = analyzedPhotos.count { it.orientation == PhotoOrientation.LANDSCAPE }
        val portraitCount = analyzedPhotos.count { it.orientation == PhotoOrientation.PORTRAIT }
        val squareCount = analyzedPhotos.count { it.orientation == PhotoOrientation.SQUARE }
        val captionedCount = analyzedPhotos.count { it.caption.isNotBlank() }

        val estPages = (1 + ceil(wordCount / 220.0).toInt() + ceil(analyzedPhotos.size / 2.0).toInt() - 1)
            .coerceAtLeast(1)

        val sourceHash = computeSourceHash(item)

        return AnalyzedArticle(
            eventId = ev.id,
            title = title,
            dateFormattedFull = VietnameseDateTimeUtils.formatFullDateVi(ev.eventDate),
            dateShort = VietnameseDateTimeUtils.formatDateDdMmYyyy(ev.eventDate),
            timeText = ev.eventTime?.takeIf { it.isNotBlank() },
            categoryName = item.category?.name?.takeIf { it.isNotBlank() },
            sourceHash = sourceHash,
            elements = elements,
            photos = analyzedPhotos,
            wordCount = wordCount,
            paragraphCount = paragraphCount,
            openingCharCount = openingChars,
            openingEstimatedLines = openingLines,
            captionedPhotoCount = captionedCount,
            landscapeCount = landscapeCount,
            portraitCount = portraitCount,
            squareCount = squareCount,
            hasInlinePhotos = hasInlinePhotos,
            estimatedPages = estPages,
            rawTitleLength = title.length
        )
    }

    /**
     * Pure helper allowing unit tests to verify content preservation across arbitrary photo lists
     * without requiring real files on disk.
     */
    fun analyzeRaw(
        eventId: Long,
        title: String,
        description: String,
        dateFormattedFull: String,
        dateShort: String,
        timeText: String? = null,
        categoryName: String? = null,
        photos: List<AnalyzedPhoto> = emptyList()
    ): AnalyzedArticle {
        val blocks = MementoRichText.parseBlocks(description)
        val elements = mutableListOf<ContentElement>()
        val usedPhotoIndices = mutableSetOf<Int>()
        var orderCounter = 0
        var markedOpening = false

        val byIndex = photos.associateBy { it.oneBasedIndex }

        for (block in blocks) {
            when (block) {
                is RichTextBlock.Heading -> elements.add(ContentElement.Heading(orderCounter++, block.level, block.text.trim()))
                is RichTextBlock.Quote -> elements.add(ContentElement.Quote(orderCounter++, block.text.trim()))
                is RichTextBlock.Bullet -> elements.add(ContentElement.Bullet(orderCounter++, block.text.trim()))
                is RichTextBlock.Divider -> elements.add(ContentElement.Divider(orderCounter++))
                is RichTextBlock.InlineImage -> {
                    val photo = byIndex[block.oneBasedIndex]
                    if (photo != null && usedPhotoIndices.add(block.oneBasedIndex)) {
                        val updated = photo.copy(caption = block.caption.trim(), isInline = true)
                        elements.add(ContentElement.Photo(orderCounter++, updated))
                    }
                }
                is RichTextBlock.Paragraph -> {
                    block.text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
                        val isOpening = !markedOpening
                        if (isOpening) markedOpening = true
                        elements.add(ContentElement.Paragraph(orderCounter++, line, isOpening = isOpening))
                    }
                }
            }
        }

        val hasInline = usedPhotoIndices.isNotEmpty()
        photos.forEach { p ->
            if (p.oneBasedIndex !in usedPhotoIndices) {
                elements.add(ContentElement.Photo(orderCounter++, p.copy(isInline = false)))
            }
        }

        val finalPhotos = elements.filterIsInstance<ContentElement.Photo>().map { it.photo }
        val openingParagraph = elements.filterIsInstance<ContentElement.Paragraph>().firstOrNull()
        val openingChars = openingParagraph?.let { MementoRichText.parseInlineAnnotatedString(it.rawText).text.length } ?: 0
        val openingLines = ceil(openingChars / 46.0).toInt().coerceAtLeast(if (openingChars > 0) 1 else 0)
        val wordCount = MementoRichText.countWords(
            elements.joinToString(" ") {
                when (it) {
                    is ContentElement.Heading -> it.rawText
                    is ContentElement.Paragraph -> it.rawText
                    is ContentElement.Quote -> it.rawText
                    is ContentElement.Bullet -> it.rawText
                    else -> ""
                }
            }
        ).wordCount

        val hashInput = "$eventId|$title|$description|$dateShort|${timeText.orEmpty()}|${categoryName.orEmpty()}|${finalPhotos.joinToString(",") { it.path }}"
        return AnalyzedArticle(
            eventId = eventId,
            title = title.trim(),
            dateFormattedFull = dateFormattedFull,
            dateShort = dateShort,
            timeText = timeText,
            categoryName = categoryName,
            sourceHash = sha256Hex(hashInput),
            elements = elements,
            photos = finalPhotos,
            wordCount = wordCount,
            paragraphCount = elements.count { it is ContentElement.Paragraph },
            openingCharCount = openingChars,
            openingEstimatedLines = openingLines,
            captionedPhotoCount = finalPhotos.count { it.caption.isNotBlank() },
            landscapeCount = finalPhotos.count { it.orientation == PhotoOrientation.LANDSCAPE },
            portraitCount = finalPhotos.count { it.orientation == PhotoOrientation.PORTRAIT },
            squareCount = finalPhotos.count { it.orientation == PhotoOrientation.SQUARE },
            hasInlinePhotos = hasInline,
            estimatedPages = (1 + ceil(wordCount / 220.0).toInt() + ceil(finalPhotos.size / 2.0).toInt() - 1).coerceAtLeast(1),
            rawTitleLength = title.trim().length
        )
    }

    fun computeSourceHash(item: EventWithCategory): String {
        val ev = item.event
        val raw = buildString {
            append(ev.id).append('|')
            append(ev.title).append('|')
            append(ev.description).append('|')
            append(ev.eventDate).append('|')
            append(ev.eventTime.orEmpty()).append('|')
            append(item.category?.name.orEmpty()).append('|')
            append(ev.attachments.joinToString("|"))
        }
        return sha256Hex(raw)
    }

    fun classifyOrientation(aspectRatio: Float): PhotoOrientation = when {
        aspectRatio >= 1.15f -> PhotoOrientation.LANDSCAPE
        aspectRatio <= 0.87f -> PhotoOrientation.PORTRAIT
        else -> PhotoOrientation.SQUARE
    }

    private fun safeRatio(width: Int, height: Int): Float {
        if (width <= 0 || height <= 0) return 1.33f
        return (width.toFloat() / height.toFloat()).coerceIn(0.45f, 2.4f)
    }

    private fun readPhotoDimensionFromDisk(path: String): PhotoDimension {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, opts)
            PhotoDimension(opts.outWidth.coerceAtLeast(800), opts.outHeight.coerceAtLeast(600))
        } catch (_: Exception) {
            PhotoDimension(1200, 900)
        }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
