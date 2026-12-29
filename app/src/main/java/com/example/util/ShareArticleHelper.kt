package com.example.util

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.text.LineBreaker
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import android.text.style.LeadingMarginSpan
import android.text.style.StyleSpan
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.local.EventWithCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object ShareArticleHelper {

    private const val SHARE_CACHE_DIR = "shared_articles"
    private const val CANVAS_WIDTH = 1080
    private const val MAX_CANVAS_HEIGHT = 12000
    private const val HORIZONTAL_PADDING = 72
    private const val CONTENT_WIDTH = CANVAS_WIDTH - HORIZONTAL_PADDING * 2
    private const val FIRST_LINE_INDENT_PX = 52
    private const val PARAGRAPH_INDENT_PREFIX = "    "

    // 4:5 portrait ratio — optimal multi-page book carousel format for Facebook mobile feed
    internal const val CAROUSEL_WIDTH = 1080
    internal const val CAROUSEL_HEIGHT = 1350
    private const val CAROUSEL_TOP_PAD = 64
    private const val CAROUSEL_RUNNING_HEADER_HEIGHT = 60
    private const val CAROUSEL_FOOTER_HEIGHT = 86
    private const val CAROUSEL_MAX_IMAGE_HEIGHT = 620
    internal const val MAX_CAROUSEL_PAGES = 20

    internal fun buildShortCarouselCaption(item: EventWithCategory): String {
        val ev = item.event
        val cleanTitle = MementoRichText.parseInlineAnnotatedString(ev.title).text.trim()
        val meta = buildString {
            append(VietnameseDateTimeUtils.formatFullDateVi(ev.eventDate))
            if (!ev.eventTime.isNullOrBlank()) append(" • ${ev.eventTime}")
            item.category?.let { append(" • ${it.name}") }
        }
        return if (cleanTitle.isNotEmpty()) "$cleanTitle\n$meta" else meta
    }

    internal fun paginateDrawOpHeights(
        heights: List<Int>,
        isSpacer: List<Boolean>,
        firstPageMaxHeight: Int,
        nextPageMaxHeight: Int,
        maxPages: Int = MAX_CAROUSEL_PAGES
    ): List<IntRange> {
        if (heights.isEmpty() || heights.size != isSpacer.size || maxPages <= 0) {
            return emptyList()
        }
        val pages = mutableListOf<IntRange>()
        var i = 0
        var pageIndex = 0
        while (i < heights.size && pages.size < maxPages) {
            while (i < heights.size && isSpacer[i]) i++
            if (i >= heights.size) break

            val maxHeight = (if (pageIndex == 0) firstPageMaxHeight else nextPageMaxHeight)
                .coerceAtLeast(1)
            val start = i
            var used = 0
            var lastNonSpacer = i

            while (i < heights.size) {
                val h = heights[i].coerceAtLeast(0)
                if (i == start) {
                    used = h
                    lastNonSpacer = i
                    i++
                } else if (used + h <= maxHeight) {
                    used += h
                    if (!isSpacer[i]) {
                        lastNonSpacer = i
                    }
                    i++
                } else {
                    break
                }
            }
            pages.add(start..lastNonSpacer)
            pageIndex++
        }
        return pages
    }

    fun buildFormattedShareText(item: EventWithCategory): String {
        val ev = item.event
        val sb = StringBuilder()
        sb.appendLine(ev.title.trim())
        sb.append(VietnameseDateTimeUtils.formatFullDateVi(ev.eventDate))
        if (!ev.eventTime.isNullOrBlank()) {
            sb.append(" • ${ev.eventTime}")
        }
        item.category?.let { sb.append(" • ${it.name}") }
        sb.appendLine()
        sb.appendLine("──────── ✦ ────────")

        if (ev.description.isNotBlank()) {
            sb.appendLine()
            val blocks = MementoRichText.parseBlocks(ev.description)
            blocks.forEachIndexed { idx, block ->
                if (idx > 0) sb.appendLine()
                when (block) {
                    is RichTextBlock.Heading -> {
                        val text = MementoRichText.parseInlineAnnotatedString(block.text).text.trim()
                        sb.appendLine(text.uppercase())
                    }
                    is RichTextBlock.Quote -> {
                        val text = MementoRichText.parseInlineAnnotatedString(block.text).text.trim()
                        sb.appendLine("❝ $text ❞")
                    }
                    is RichTextBlock.Bullet -> {
                        val text = MementoRichText.parseInlineAnnotatedString(block.text).text.trim()
                        sb.appendLine("• $text")
                    }
                    is RichTextBlock.Divider -> {
                        sb.appendLine("───── ✦ ─────")
                    }
                    is RichTextBlock.InlineImage -> {
                        if (block.caption.isNotBlank()) {
                            sb.appendLine("[Ảnh ${block.oneBasedIndex}: ${block.caption}]")
                        } else {
                            sb.appendLine("[Ảnh ${block.oneBasedIndex}]")
                        }
                    }
                    is RichTextBlock.Paragraph -> {
                        val lines = block.text.split('\n')
                            .map { MementoRichText.parseInlineAnnotatedString(it).text.trim() }
                            .filter { it.isNotEmpty() }
                        lines.forEach { line ->
                            sb.appendLine("$PARAGRAPH_INDENT_PREFIX$line")
                        }
                    }
                }
            }
        }
        sb.appendLine()
        sb.append("— ✦ MEMENTO ✦ —")
        return sb.toString().trim()
    }

    fun copyFormattedTextToClipboard(context: Context, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("MEMENTO", text))
    }

    fun sharePlainTextOnly(
        context: Context,
        item: EventWithCategory,
        onSuppressNextAutoLock: () -> Unit
    ) {
        val text = buildFormattedShareText(item)
        copyFormattedTextToClipboard(context, text)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, item.event.title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        onSuppressNextAutoLock()
        try {
            context.startActivity(Intent.createChooser(intent, "Chia sẻ bài viết"))
        } catch (_: ActivityNotFoundException) {
        }
    }

    suspend fun shareTextAndPhotosForFacebook(
        context: Context,
        item: EventWithCategory,
        onSuppressNextAutoLock: () -> Unit
    ): Boolean {
        val text = buildFormattedShareText(item)
        copyFormattedTextToClipboard(context, text)

        val photoFiles = withContext(Dispatchers.IO) {
            item.event.attachments
                .map { File(it) }
                .filter { it.exists() && it.isFile }
        }

        if (photoFiles.isEmpty()) {
            sharePlainTextOnly(context, item, onSuppressNextAutoLock)
            return false
        }

        val authority = "${context.packageName}.fileprovider"
        val uris = ArrayList<Uri>(photoFiles.size)
        for (file in photoFiles) {
            runCatching {
                FileProvider.getUriForFile(context, authority, file)
            }.getOrNull()?.let { uris.add(it) }
        }

        if (uris.isEmpty()) {
            sharePlainTextOnly(context, item, onSuppressNextAutoLock)
            return false
        }

        val intent = buildImageShareIntent(
            context = context,
            uris = uris,
            title = item.event.title,
            text = text,
            mimeType = "image/*"
        )

        onSuppressNextAutoLock()
        try {
            context.startActivity(Intent.createChooser(intent, "Chia sẻ nội dung & ảnh"))
        } catch (_: ActivityNotFoundException) {
        }
        return true
    }

    suspend fun exportAndShareArticleCarousel(
        context: Context,
        item: EventWithCategory,
        backgroundColor: Int,
        textColor: Int,
        mutedColor: Int,
        primaryColor: Int,
        outlineColor: Int,
        quoteBgColor: Int,
        onSuppressNextAutoLock: () -> Unit
    ): Int {
        val shortCaption = buildShortCarouselCaption(item)
        copyFormattedTextToClipboard(context, shortCaption)

        val pageFiles = withContext(Dispatchers.IO) {
            runCatching {
                renderArticleCarouselImageFiles(
                    context = context,
                    item = item,
                    backgroundColor = backgroundColor,
                    textColor = textColor,
                    mutedColor = mutedColor,
                    primaryColor = primaryColor,
                    outlineColor = outlineColor,
                    quoteBgColor = quoteBgColor
                )
            }.getOrDefault(emptyList())
        }
        if (pageFiles.isEmpty()) return 0

        val authority = "${context.packageName}.fileprovider"
        val uris = ArrayList<Uri>(pageFiles.size)
        for (file in pageFiles) {
            runCatching {
                FileProvider.getUriForFile(context, authority, file)
            }.getOrNull()?.let { uris.add(it) }
        }
        if (uris.isEmpty()) return 0

        val intent = buildImageShareIntent(
            context = context,
            uris = uris,
            title = item.event.title,
            text = shortCaption,
            mimeType = "image/png"
        )

        onSuppressNextAutoLock()
        try {
            val chooserTitle = if (uris.size > 1) {
                "Chia sẻ bộ ảnh (${uris.size} trang)"
            } else {
                "Chia sẻ ảnh bài viết"
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        } catch (_: ActivityNotFoundException) {
            return 0
        }
        return uris.size
    }

    suspend fun exportAndShareArticleImage(
        context: Context,
        item: EventWithCategory,
        backgroundColor: Int,
        textColor: Int,
        mutedColor: Int,
        primaryColor: Int,
        outlineColor: Int,
        quoteBgColor: Int,
        onSuppressNextAutoLock: () -> Unit
    ): Boolean {
        val text = buildFormattedShareText(item)
        copyFormattedTextToClipboard(context, text)

        val imageFile = withContext(Dispatchers.IO) {
            runCatching {
                renderArticleToImageFile(
                    context = context,
                    item = item,
                    backgroundColor = backgroundColor,
                    textColor = textColor,
                    mutedColor = mutedColor,
                    primaryColor = primaryColor,
                    outlineColor = outlineColor,
                    quoteBgColor = quoteBgColor
                )
            }.getOrNull()
        } ?: return false

        val authority = "${context.packageName}.fileprovider"
        val uri = runCatching {
            FileProvider.getUriForFile(context, authority, imageFile)
        }.getOrNull() ?: return false

        val intent = buildImageShareIntent(
            context = context,
            uris = arrayListOf(uri),
            title = item.event.title,
            text = item.event.title,
            mimeType = "image/png"
        )

        onSuppressNextAutoLock()
        try {
            context.startActivity(Intent.createChooser(intent, "Chia sẻ ảnh bài viết"))
        } catch (_: ActivityNotFoundException) {
            return false
        }
        return true
    }

    private fun buildImageShareIntent(
        context: Context,
        uris: ArrayList<Uri>,
        title: String,
        text: String,
        mimeType: String
    ): Intent {
        return if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uris.first())
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, text)
                clipData = ClipData.newUri(context.contentResolver, title, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, text)
                val clip = ClipData.newUri(context.contentResolver, title, uris.first())
                for (i in 1 until uris.size) {
                    clip.addItem(ClipData.Item(uris[i]))
                }
                clipData = clip
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    private sealed class DrawOp(val height: Int) {
        class LayoutOp(
            val layout: StaticLayout,
            val xOffset: Float,
            val drawQuoteBar: Boolean = false,
            val quoteBgColor: Int = 0,
            val quoteBarColor: Int = 0,
            val quotePaddingV: Int = 0,
            val drawBulletDot: Boolean = false,
            val bulletColor: Int = 0,
            height: Int
        ) : DrawOp(height)

        class DividerOp(
            val color: Int,
            val accentColor: Int,
            val textPaint: TextPaint,
            height: Int
        ) : DrawOp(height)

        class ImageOp(
            val bitmap: Bitmap,
            val captionLayout: StaticLayout?,
            val outlineColor: Int,
            height: Int
        ) : DrawOp(height)

        class SpacerOp(height: Int) : DrawOp(height)
    }

    private class TypographyPalette(
        val isDarkBg: Boolean,
        val brandPaint: TextPaint,
        val metaPaint: TextPaint,
        val titlePaint: TextPaint,
        val headingPaint: TextPaint,
        val bodyPaint: TextPaint,
        val quotePaint: TextPaint,
        val captionPaint: TextPaint,
        val ornamentPaint: TextPaint,
        val runningHeaderTitlePaint: TextPaint,
        val footerBrandPaint: TextPaint,
        val footerPagePaint: TextPaint,
        val swipeHintPaint: TextPaint
    )

    private fun createTypographyPalette(
        context: Context,
        backgroundColor: Int,
        textColor: Int,
        mutedColor: Int,
        primaryColor: Int
    ): TypographyPalette {
        val loraBase = runCatching { ResourcesCompat.getFont(context, R.font.lora) }.getOrNull() ?: Typeface.SERIF
        val loraBold = runCatching { ResourcesCompat.getFont(context, R.font.lora_bold) }.getOrNull() ?: Typeface.create(loraBase, Typeface.BOLD)
        val loraItalic = runCatching { ResourcesCompat.getFont(context, R.font.lora_italic) }.getOrNull() ?: Typeface.create(loraBase, Typeface.ITALIC)
        val sansBase = runCatching { ResourcesCompat.getFont(context, R.font.be_vietnam_pro) }.getOrNull() ?: Typeface.SANS_SERIF
        val sansSemi = runCatching { ResourcesCompat.getFont(context, R.font.be_vietnam_pro_bold) }.getOrNull() ?: Typeface.create(sansBase, Typeface.BOLD)
        val isDarkBg = (0.299 * android.graphics.Color.red(backgroundColor) +
            0.587 * android.graphics.Color.green(backgroundColor) +
            0.114 * android.graphics.Color.blue(backgroundColor)) < 128.0

        return TypographyPalette(
            isDarkBg = isDarkBg,
            brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = sansSemi
                textSize = 26f
                color = primaryColor
                letterSpacing = 0.14f
            },
            metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = sansBase
                textSize = 25f
                color = mutedColor
            },
            titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = loraBold
                textSize = 48f
                color = textColor
            },
            headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = loraBold
                textSize = 36f
                color = textColor
            },
            bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = loraBase
                textSize = 32f
                color = textColor
            },
            quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = loraItalic
                textSize = 31f
                color = textColor
            },
            captionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = loraItalic
                textSize = 24f
                color = mutedColor
            },
            ornamentPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = loraBase
                textSize = 26f
                color = primaryColor
                alpha = 180
            },
            runningHeaderTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = sansBase
                textSize = 22f
                color = mutedColor
            },
            footerBrandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = sansSemi
                textSize = 21f
                color = primaryColor
                alpha = 210
                letterSpacing = 0.12f
            },
            footerPagePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = sansSemi
                textSize = 22f
                color = mutedColor
            },
            swipeHintPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = sansBase
                textSize = 22f
                color = primaryColor
            }
        )
    }

    private fun buildHeaderOps(
        item: EventWithCategory,
        palette: TypographyPalette,
        primaryColor: Int,
        outlineColor: Int
    ): List<DrawOp> {
        val headerOps = mutableListOf<DrawOp>()
        val brandLayout = buildStaticLayout("MEMENTO", palette.brandPaint, CONTENT_WIDTH, Layout.Alignment.ALIGN_NORMAL, justify = false)
        headerOps.add(DrawOp.LayoutOp(brandLayout, HORIZONTAL_PADDING.toFloat(), height = brandLayout.height + 10))

        val metaText = buildString {
            append(VietnameseDateTimeUtils.formatFullDateVi(item.event.eventDate))
            if (!item.event.eventTime.isNullOrBlank()) append(" • ${item.event.eventTime}")
            item.category?.let { append(" • ${it.name}") }
        }
        val metaLayout = buildStaticLayout(metaText, palette.metaPaint, CONTENT_WIDTH, Layout.Alignment.ALIGN_NORMAL, justify = false)
        headerOps.add(DrawOp.LayoutOp(metaLayout, HORIZONTAL_PADDING.toFloat(), height = metaLayout.height + 24))

        val cleanTitle = MementoRichText.parseInlineAnnotatedString(item.event.title).text.trim()
        val titleLayout = buildStaticLayout(cleanTitle, palette.titlePaint, CONTENT_WIDTH, Layout.Alignment.ALIGN_NORMAL, justify = false)
        headerOps.add(DrawOp.LayoutOp(titleLayout, HORIZONTAL_PADDING.toFloat(), height = titleLayout.height + 24))

        headerOps.add(DrawOp.DividerOp(outlineColor, primaryColor, palette.ornamentPaint, 40))
        return headerOps
    }

    private fun buildContentOps(
        item: EventWithCategory,
        palette: TypographyPalette,
        primaryColor: Int,
        outlineColor: Int,
        quoteBgColor: Int,
        maxInlineImageHeight: Int,
        maxRemainingImageHeight: Int,
        maxTextChunkHeight: Int?,
        closingExtraBottomPad: Int,
        decodedBitmaps: MutableList<Bitmap>,
        addOp: (DrawOp) -> Unit
    ) {
        val blocks = MementoRichText.parseBlocks(item.event.description)
        val inlineIndices = mutableSetOf<Int>()

        for (block in blocks) {
            when (block) {
                is RichTextBlock.Heading -> {
                    addOp(DrawOp.SpacerOp(16))
                    val spanned = buildStyledSpannable(block.text.trim(), palette.isDarkBg, firstLineIndentPx = 0)
                    val layout = buildStaticLayout(spanned, palette.headingPaint, CONTENT_WIDTH, Layout.Alignment.ALIGN_NORMAL, justify = false)
                    addOp(DrawOp.LayoutOp(layout, HORIZONTAL_PADDING.toFloat(), height = layout.height + 14))
                }
                is RichTextBlock.Quote -> {
                    val quoteWidth = CONTENT_WIDTH - 56
                    val padV = 22
                    val maxInnerHeight = maxTextChunkHeight?.let { (it - padV * 2 - 18).coerceAtLeast(120) }
                    val layouts = buildSplitLayouts(
                        rawText = block.text.trim(),
                        isDarkBg = palette.isDarkBg,
                        firstLineIndentPx = 0,
                        paint = palette.quotePaint,
                        width = quoteWidth,
                        justify = false,
                        maxChunkHeight = maxInnerHeight
                    )
                    layouts.forEach { layout ->
                        addOp(
                            DrawOp.LayoutOp(
                                layout = layout,
                                xOffset = (HORIZONTAL_PADDING + 34).toFloat(),
                                drawQuoteBar = true,
                                quoteBgColor = quoteBgColor,
                                quoteBarColor = primaryColor,
                                quotePaddingV = padV,
                                height = layout.height + padV * 2 + 18
                            )
                        )
                    }
                }
                is RichTextBlock.Bullet -> {
                    val maxInnerHeight = maxTextChunkHeight?.let { (it - 14).coerceAtLeast(120) }
                    val layouts = buildSplitLayouts(
                        rawText = block.text.trim(),
                        isDarkBg = palette.isDarkBg,
                        firstLineIndentPx = 0,
                        paint = palette.bodyPaint,
                        width = CONTENT_WIDTH - 40,
                        justify = true,
                        maxChunkHeight = maxInnerHeight
                    )
                    layouts.forEachIndexed { chunkIdx, layout ->
                        addOp(
                            DrawOp.LayoutOp(
                                layout = layout,
                                xOffset = (HORIZONTAL_PADDING + 34).toFloat(),
                                drawBulletDot = chunkIdx == 0,
                                bulletColor = primaryColor,
                                height = layout.height + 14
                            )
                        )
                    }
                }
                is RichTextBlock.Divider -> {
                    addOp(DrawOp.DividerOp(outlineColor, primaryColor, palette.ornamentPaint, 56))
                }
                is RichTextBlock.InlineImage -> {
                    inlineIndices.add(block.oneBasedIndex)
                    val path = item.event.attachments.getOrNull(block.oneBasedIndex - 1)
                    val bmp = path?.let { decodeSampledBitmap(it, CONTENT_WIDTH, maxInlineImageHeight) }
                    if (bmp != null) {
                        decodedBitmaps.add(bmp)
                        val captionLayout = if (block.caption.isNotBlank()) {
                            buildStaticLayout(block.caption, palette.captionPaint, CONTENT_WIDTH - 40, Layout.Alignment.ALIGN_CENTER, justify = false)
                        } else null
                        val opHeight = bmp.height + (captionLayout?.let { it.height + 14 } ?: 0) + 34
                        addOp(DrawOp.ImageOp(bmp, captionLayout, outlineColor, opHeight))
                    }
                }
                is RichTextBlock.Paragraph -> {
                    val subLines = block.text.split('\n')
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                    val maxInnerHeight = maxTextChunkHeight?.let { (it - 18).coerceAtLeast(140) }
                    subLines.forEach { para ->
                        val layouts = buildSplitLayouts(
                            rawText = para,
                            isDarkBg = palette.isDarkBg,
                            firstLineIndentPx = FIRST_LINE_INDENT_PX,
                            paint = palette.bodyPaint,
                            width = CONTENT_WIDTH,
                            justify = true,
                            maxChunkHeight = maxInnerHeight
                        )
                        layouts.forEach { layout ->
                            addOp(DrawOp.LayoutOp(layout, HORIZONTAL_PADDING.toFloat(), height = layout.height + 18))
                        }
                    }
                    addOp(DrawOp.SpacerOp(8))
                }
            }
        }

        // Render any remaining photos that weren't placed inline
        item.event.attachments.forEachIndexed { idx, path ->
            val oneBased = idx + 1
            if (oneBased !in inlineIndices) {
                val bmp = decodeSampledBitmap(path, CONTENT_WIDTH, maxRemainingImageHeight)
                if (bmp != null) {
                    decodedBitmaps.add(bmp)
                    addOp(DrawOp.ImageOp(bmp, null, outlineColor, bmp.height + 28))
                }
            }
        }

        val footerLayout = buildStaticLayout("—  ✦  —", palette.ornamentPaint, CONTENT_WIDTH, Layout.Alignment.ALIGN_CENTER, justify = false)
        addOp(DrawOp.SpacerOp(12))
        addOp(DrawOp.LayoutOp(footerLayout, HORIZONTAL_PADDING.toFloat(), height = footerLayout.height + closingExtraBottomPad))
    }

    private fun renderArticleCarouselImageFiles(
        context: Context,
        item: EventWithCategory,
        backgroundColor: Int,
        textColor: Int,
        mutedColor: Int,
        primaryColor: Int,
        outlineColor: Int,
        quoteBgColor: Int
    ): List<File> {
        val palette = createTypographyPalette(context, backgroundColor, textColor, mutedColor, primaryColor)
        val headerOps = buildHeaderOps(item, palette, primaryColor, outlineColor)
        val headerHeight = headerOps.sumOf { it.height }

        val nextPageContentMaxHeight = CAROUSEL_HEIGHT - CAROUSEL_TOP_PAD - CAROUSEL_RUNNING_HEADER_HEIGHT - CAROUSEL_FOOTER_HEIGHT
        val firstPageContentMaxHeight = (CAROUSEL_HEIGHT - CAROUSEL_TOP_PAD - headerHeight - CAROUSEL_FOOTER_HEIGHT)

        val decodedBitmaps = mutableListOf<Bitmap>()
        val contentOps = mutableListOf<DrawOp>()

        buildContentOps(
            item = item,
            palette = palette,
            primaryColor = primaryColor,
            outlineColor = outlineColor,
            quoteBgColor = quoteBgColor,
            maxInlineImageHeight = CAROUSEL_MAX_IMAGE_HEIGHT,
            maxRemainingImageHeight = CAROUSEL_MAX_IMAGE_HEIGHT,
            maxTextChunkHeight = nextPageContentMaxHeight - 24,
            closingExtraBottomPad = 24,
            decodedBitmaps = decodedBitmaps,
            addOp = { contentOps.add(it) }
        )

        val pageRanges = if (contentOps.isEmpty()) {
            listOf<IntRange>()
        } else {
            paginateDrawOpHeights(
                heights = contentOps.map { it.height },
                isSpacer = contentOps.map { it is DrawOp.SpacerOp },
                firstPageMaxHeight = if (firstPageContentMaxHeight >= 140) firstPageContentMaxHeight else 1,
                nextPageMaxHeight = nextPageContentMaxHeight,
                maxPages = MAX_CAROUSEL_PAGES
            )
        }

        val totalPages = pageRanges.size.coerceAtLeast(1)
        val dir = cleanAndGetShareDir(context)
        val timestamp = System.currentTimeMillis()
        val outFiles = mutableListOf<File>()
        val rectPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2f }
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = outlineColor
            alpha = 115
        }
        val cleanTitle = MementoRichText.parseInlineAnnotatedString(item.event.title).text.trim()
        val runningTitle = if (cleanTitle.length > 42) cleanTitle.take(40).trimEnd() + "…" else cleanTitle

        try {
            for (pageIdx in 0 until totalPages) {
                val bitmap = Bitmap.createBitmap(CAROUSEL_WIDTH, CAROUSEL_HEIGHT, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                canvas.drawColor(backgroundColor)

                // Subtle hairline stationery frame
                canvas.drawRoundRect(
                    RectF(28f, 28f, (CAROUSEL_WIDTH - 28).toFloat(), (CAROUSEL_HEIGHT - 28).toFloat()),
                    24f,
                    24f,
                    framePaint
                )

                var cursorY = CAROUSEL_TOP_PAD.toFloat()
                if (pageIdx == 0) {
                    for (op in headerOps) {
                        cursorY = drawOpOnCanvas(canvas, op, cursorY, rectPaint, linePaint)
                    }
                } else {
                    // Delicate running header on pages 2..N
                    val headerBaseY = cursorY + 24f
                    canvas.drawText(runningTitle, HORIZONTAL_PADDING.toFloat(), headerBaseY, palette.runningHeaderTitlePaint)
                    val mark = "MEMENTO"
                    val markW = palette.footerBrandPaint.measureText(mark)
                    canvas.drawText(
                        mark,
                        (CAROUSEL_WIDTH - HORIZONTAL_PADDING - markW),
                        headerBaseY,
                        palette.footerBrandPaint
                    )
                    linePaint.color = outlineColor
                    linePaint.alpha = 140
                    canvas.drawLine(
                        HORIZONTAL_PADDING.toFloat(),
                        cursorY + 38f,
                        (CAROUSEL_WIDTH - HORIZONTAL_PADDING).toFloat(),
                        cursorY + 38f,
                        linePaint
                    )
                    linePaint.alpha = 255
                    cursorY += CAROUSEL_RUNNING_HEADER_HEIGHT.toFloat()
                }

                val range = pageRanges.getOrNull(pageIdx)
                if (range != null) {
                    for (opIndex in range) {
                        cursorY = drawOpOnCanvas(canvas, contentOps[opIndex], cursorY, rectPaint, linePaint)
                    }
                }

                // Footer bar
                val footerTopY = (CAROUSEL_HEIGHT - CAROUSEL_FOOTER_HEIGHT).toFloat()
                linePaint.color = outlineColor
                linePaint.alpha = 140
                canvas.drawLine(
                    HORIZONTAL_PADDING.toFloat(),
                    footerTopY + 8f,
                    (CAROUSEL_WIDTH - HORIZONTAL_PADDING).toFloat(),
                    footerTopY + 8f,
                    linePaint
                )
                linePaint.alpha = 255

                val footerTextY = footerTopY + 46f
                canvas.drawText("MEMENTO", HORIZONTAL_PADDING.toFloat(), footerTextY, palette.footerBrandPaint)

                val pageLabel = "Trang ${pageIdx + 1} / $totalPages"
                val pageLabelWidth = palette.footerPagePaint.measureText(pageLabel)
                val rightEdge = (CAROUSEL_WIDTH - HORIZONTAL_PADDING).toFloat()
                canvas.drawText(pageLabel, rightEdge - pageLabelWidth, footerTextY, palette.footerPagePaint)

                if (totalPages > 1 && pageIdx < totalPages - 1) {
                    val hint = "Vuốt tiếp →"
                    val hintWidth = palette.swipeHintPaint.measureText(hint)
                    canvas.drawText(
                        hint,
                        rightEdge - pageLabelWidth - 28f - hintWidth,
                        footerTextY,
                        palette.swipeHintPaint
                    )
                }

                val outFile = File(dir, "memento_carousel_${item.event.id}_${timestamp}_p${pageIdx + 1}.png")
                FileOutputStream(outFile).use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
                }
                bitmap.recycle()
                outFiles.add(outFile)
            }
        } finally {
            decodedBitmaps.forEach { it.recycle() }
        }
        return outFiles
    }

    private fun renderArticleToImageFile(
        context: Context,
        item: EventWithCategory,
        backgroundColor: Int,
        textColor: Int,
        mutedColor: Int,
        primaryColor: Int,
        outlineColor: Int,
        quoteBgColor: Int
    ): File {
        val palette = createTypographyPalette(context, backgroundColor, textColor, mutedColor, primaryColor)
        val ops = mutableListOf<DrawOp>()
        var totalHeight = 68

        fun addOp(op: DrawOp) {
            if (totalHeight + op.height <= MAX_CANVAS_HEIGHT) {
                ops.add(op)
                totalHeight += op.height
            }
        }

        buildHeaderOps(item, palette, primaryColor, outlineColor).forEach(::addOp)

        val decodedBitmaps = mutableListOf<Bitmap>()
        try {
            buildContentOps(
                item = item,
                palette = palette,
                primaryColor = primaryColor,
                outlineColor = outlineColor,
                quoteBgColor = quoteBgColor,
                maxInlineImageHeight = 900,
                maxRemainingImageHeight = 760,
                maxTextChunkHeight = null,
                closingExtraBottomPad = 64,
                decodedBitmaps = decodedBitmaps,
                addOp = ::addOp
            )

            val finalHeight = totalHeight.coerceIn(420, MAX_CANVAS_HEIGHT)
            val bitmap = Bitmap.createBitmap(CANVAS_WIDTH, finalHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(backgroundColor)

            val rectPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2f }
            var cursorY = 68f
            for (op in ops) {
                cursorY = drawOpOnCanvas(canvas, op, cursorY, rectPaint, linePaint)
            }

            val dir = cleanAndGetShareDir(context)
            val outFile = File(dir, "memento_article_${item.event.id}_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
            }
            bitmap.recycle()
            return outFile
        } finally {
            decodedBitmaps.forEach { it.recycle() }
        }
    }

    private fun drawOpOnCanvas(
        canvas: Canvas,
        op: DrawOp,
        cursorY: Float,
        rectPaint: Paint,
        linePaint: Paint
    ): Float {
        when (op) {
            is DrawOp.SpacerOp -> Unit
            is DrawOp.DividerOp -> {
                val midY = cursorY + op.height / 2f
                val centerX = CANVAS_WIDTH / 2f
                linePaint.color = op.color
                canvas.drawLine(HORIZONTAL_PADDING + 70f, midY, centerX - 36f, midY, linePaint)
                canvas.drawLine(centerX + 36f, midY, CANVAS_WIDTH - HORIZONTAL_PADDING - 70f, midY, linePaint)
                val sym = "✦"
                val symWidth = op.textPaint.measureText(sym)
                val symY = midY - (op.textPaint.descent() + op.textPaint.ascent()) / 2f
                canvas.drawText(sym, centerX - symWidth / 2f, symY, op.textPaint)
            }
            is DrawOp.LayoutOp -> {
                if (op.drawQuoteBar) {
                    val rect = RectF(
                        HORIZONTAL_PADDING.toFloat(),
                        cursorY,
                        (CANVAS_WIDTH - HORIZONTAL_PADDING).toFloat(),
                        cursorY + op.layout.height + op.quotePaddingV * 2
                    )
                    rectPaint.color = op.quoteBgColor
                    canvas.drawRoundRect(rect, 18f, 18f, rectPaint)
                    rectPaint.color = op.quoteBarColor
                    canvas.drawRoundRect(
                        RectF(rect.left, rect.top, rect.left + 8f, rect.bottom),
                        4f,
                        4f,
                        rectPaint
                    )
                    canvas.save()
                    canvas.translate(op.xOffset, cursorY + op.quotePaddingV)
                    op.layout.draw(canvas)
                    canvas.restore()
                } else {
                    if (op.drawBulletDot) {
                        rectPaint.color = op.bulletColor
                        canvas.drawCircle(
                            HORIZONTAL_PADDING + 12f,
                            cursorY + 20f,
                            6f,
                            rectPaint
                        )
                    }
                    canvas.save()
                    canvas.translate(op.xOffset, cursorY)
                    op.layout.draw(canvas)
                    canvas.restore()
                }
            }
            is DrawOp.ImageOp -> {
                val left = (CANVAS_WIDTH - op.bitmap.width) / 2f
                val top = cursorY + 8f
                val rect = RectF(left, top, left + op.bitmap.width, top + op.bitmap.height)
                val clipPath = Path().apply { addRoundRect(rect, 22f, 22f, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(clipPath)
                canvas.drawBitmap(op.bitmap, left, top, null)
                canvas.restore()

                rectPaint.style = Paint.Style.STROKE
                rectPaint.strokeWidth = 2f
                rectPaint.color = op.outlineColor
                canvas.drawRoundRect(rect, 22f, 22f, rectPaint)
                rectPaint.style = Paint.Style.FILL

                var imgBottom = top + op.bitmap.height
                if (op.captionLayout != null) {
                    imgBottom += 10f
                    canvas.save()
                    canvas.translate((HORIZONTAL_PADDING + 20).toFloat(), imgBottom)
                    op.captionLayout.draw(canvas)
                    canvas.restore()
                }
            }
        }
        return cursorY + op.height
    }

    private fun cleanAndGetShareDir(context: Context): File {
        val dir = File(context.cacheDir, SHARE_CACHE_DIR).apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        dir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
        return dir
    }

    private fun buildSplitLayouts(
        rawText: String,
        isDarkBg: Boolean,
        firstLineIndentPx: Int,
        paint: TextPaint,
        width: Int,
        justify: Boolean,
        maxChunkHeight: Int?
    ): List<StaticLayout> {
        val fullSpanned = buildStyledSpannable(rawText, isDarkBg, firstLineIndentPx = firstLineIndentPx)
        val fullLayout = buildStaticLayout(fullSpanned, paint, width, Layout.Alignment.ALIGN_NORMAL, justify = justify)
        if (maxChunkHeight == null || fullLayout.height <= maxChunkHeight || fullLayout.lineCount <= 1) {
            return listOf(fullLayout)
        }

        val baseSpanned = buildStyledSpannable(rawText, isDarkBg, firstLineIndentPx = 0)
        val result = mutableListOf<StaticLayout>()
        var lineStart = 0
        var chunkIdx = 0
        while (lineStart < fullLayout.lineCount) {
            val top = fullLayout.getLineTop(lineStart)
            var lineEnd = lineStart
            while (lineEnd + 1 < fullLayout.lineCount &&
                (fullLayout.getLineBottom(lineEnd + 1) - top) <= maxChunkHeight
            ) {
                lineEnd++
            }
            val charStart = fullLayout.getLineStart(lineStart).coerceIn(0, baseSpanned.length)
            val charEnd = fullLayout.getLineEnd(lineEnd).coerceIn(charStart, baseSpanned.length)
            val chunk = SpannableStringBuilder(baseSpanned.subSequence(charStart, charEnd))
            while (chunk.isNotEmpty() && chunk[chunk.length - 1].isWhitespace()) {
                chunk.delete(chunk.length - 1, chunk.length)
            }
            if (chunk.isNotEmpty()) {
                if (chunkIdx == 0 && firstLineIndentPx > 0) {
                    chunk.setSpan(
                        LeadingMarginSpan.Standard(firstLineIndentPx, 0),
                        0,
                        chunk.length,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
                result.add(buildStaticLayout(chunk, paint, width, Layout.Alignment.ALIGN_NORMAL, justify = justify))
                chunkIdx++
            }
            lineStart = lineEnd + 1
        }
        return if (result.isNotEmpty()) result else listOf(fullLayout)
    }

    private fun decodeSampledBitmap(path: String, maxWidth: Int, maxHeight: Int): Bitmap? {
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxWidth && bounds.outHeight / (sample * 2) >= maxHeight) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return null

        val scale = minOf(
            maxWidth.toFloat() / decoded.width.toFloat(),
            maxHeight.toFloat() / decoded.height.toFloat(),
            1.2f
        )
        val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
        val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
        return if (targetW != decoded.width || targetH != decoded.height) {
            val scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
            if (scaled != decoded) decoded.recycle()
            scaled
        } else {
            decoded
        }
    }

    private fun buildStyledSpannable(
        rawText: String,
        isDarkBg: Boolean,
        firstLineIndentPx: Int
    ): SpannableStringBuilder {
        val annotated = MementoRichText.parseInlineAnnotatedString(rawText, isDark = isDarkBg)
        val spanned = SpannableStringBuilder(annotated.text)
        annotated.spanStyles.forEach { range ->
            val start = range.start.coerceIn(0, spanned.length)
            val end = range.end.coerceIn(start, spanned.length)
            if (end <= start) return@forEach
            val style = range.item
            if (style.color != androidx.compose.ui.graphics.Color.Unspecified) {
                spanned.setSpan(
                    ForegroundColorSpan(style.color.toArgb()),
                    start,
                    end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
            val isBold = (style.fontWeight?.weight ?: 400) >= 600
            val isItalic = style.fontStyle == androidx.compose.ui.text.font.FontStyle.Italic
            when {
                isBold && isItalic -> spanned.setSpan(
                    StyleSpan(Typeface.BOLD_ITALIC),
                    start,
                    end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                isBold -> spanned.setSpan(
                    StyleSpan(Typeface.BOLD),
                    start,
                    end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                isItalic -> spanned.setSpan(
                    StyleSpan(Typeface.ITALIC),
                    start,
                    end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        }
        if (firstLineIndentPx > 0 && spanned.isNotEmpty()) {
            spanned.setSpan(
                LeadingMarginSpan.Standard(firstLineIndentPx, 0),
                0,
                spanned.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        return spanned
    }

    private fun buildStaticLayout(
        text: CharSequence,
        paint: TextPaint,
        width: Int,
        alignment: Layout.Alignment,
        justify: Boolean
    ): StaticLayout {
        val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
            .setAlignment(alignment)
            .setLineSpacing(10f, 1.0f)
            .setIncludePad(false)
        if (justify && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setJustificationMode(LineBreaker.JUSTIFICATION_MODE_INTER_WORD)
        }
        return builder.build()
    }
}
