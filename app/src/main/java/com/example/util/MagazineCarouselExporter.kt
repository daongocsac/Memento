package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.text.LineBreaker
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
import androidx.compose.ui.text.font.FontStyle
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.local.EventWithCategory
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Renders a journal entry into a set of balanced 4:5 (1080×1350) magazine/newspaper
 * carousel PNG pages optimized for Facebook mobile feeds.
 */
object MagazineCarouselExporter {

    const val PAGE_WIDTH = 1080
    const val PAGE_HEIGHT = 1350
    private const val PADDING_X = 60
    private const val CONTENT_WIDTH = PAGE_WIDTH - PADDING_X * 2 // 960
    private const val FOOTER_TOP_Y = 1274f
    private const val FOOTER_TEXT_Y = 1312f
    private const val RUNNING_HEADER_BOTTOM_Y = 92f
    private const val FRAME_INSET = 22f
    private const val PHOTO_CORNER_RADIUS = 10f
    private const val PHOTO_GUTTER = 18f
    private const val COL_GUTTER = 44f
    private const val SPLIT_GUTTER = 30f
    private const val FIRST_LINE_INDENT_PX = 40
    private const val MAX_DECODED_EDGE = 1400

    private class MagazineFonts(
        val lora: Typeface,
        val loraBold: Typeface,
        val loraItalic: Typeface,
        val sans: Typeface,
        val sansBold: Typeface,
        val isDarkBg: Boolean,
        val bgColor: Int,
        val textColor: Int,
        val mutedColor: Int,
        val primaryColor: Int,
        val outlineColor: Int,
        val quoteBgColor: Int
    )

    private sealed class MeasuredItem(val height: Int) {
        class TextBlock(
            val layout: StaticLayout,
            val kind: MagazineToken,
            val extraTop: Int,
            val extraBottom: Int,
            val quotePadV: Int = 0,
            val dropCapChar: String? = null,
            val dropCapPaint: TextPaint? = null,
            val dropCapWidth: Int = 0
        ) : MeasuredItem(extraTop + layout.height + quotePadV * 2 + extraBottom)

        class RuleBlock(val totalHeight: Int) : MeasuredItem(totalHeight)
    }

    fun renderMagazineCarousel(
        context: Context,
        item: EventWithCategory,
        backgroundColor: Int,
        textColor: Int,
        mutedColor: Int,
        primaryColor: Int,
        outlineColor: Int,
        quoteBgColor: Int,
        outputDir: File
    ): List<File> {
        val fonts = loadFonts(context, backgroundColor, textColor, mutedColor, primaryColor, outlineColor, quoteBgColor)
        val (tokens, hasInlinePhotos) = buildTokens(item)
        val plans = MagazineLayoutPlanner.planPages(
            inputTokens = tokens,
            promoteFirstPhotoToCover = !hasInlinePhotos && item.event.attachments.isNotEmpty()
        )

        val decodedCache = mutableMapOf<String, Bitmap>()
        val outFiles = mutableListOf<File>()
        val timestamp = System.currentTimeMillis()
        val cleanTitle = MementoRichText.parseInlineAnnotatedString(item.event.title).text.trim()
        val runningTitle = if (cleanTitle.length > 44) cleanTitle.take(42).trimEnd() + "…" else cleanTitle
        val dateShort = VietnameseDateTimeUtils.formatDateDdMmYyyy(item.event.eventDate)
        val metaLine = buildString {
            append(VietnameseDateTimeUtils.formatFullDateVi(item.event.eventDate))
            if (!item.event.eventTime.isNullOrBlank()) append("  •  ${item.event.eventTime}")
            item.category?.let { append("  •  ${it.name}") }
        }
        val kicker = item.category?.name?.uppercase() ?: "NHẬT KÝ CÁ NHÂN"

        try {
            // Preload unique photos referenced by plans
            plans.asSequence()
                .flatMap { it.photos.asSequence() }
                .map { it.path }
                .distinct()
                .forEach { path ->
                    decodeBitmapForCover(path, MAX_DECODED_EDGE)?.let { decodedCache[path] = it }
                }

            val totalPages = plans.size
            plans.forEachIndexed { idx, plan ->
                val bmp = Bitmap.createBitmap(PAGE_WIDTH, PAGE_HEIGHT, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                canvas.drawColor(fonts.bgColor)

                drawOuterFrame(canvas, fonts)

                val zoneTop = if (idx == 0) {
                    drawCoverMasthead(canvas, fonts, kicker, cleanTitle, metaLine)
                } else {
                    drawRunningHeader(canvas, fonts, runningTitle)
                }
                val zoneBottom = FOOTER_TOP_Y - 22f
                val zoneH = (zoneBottom - zoneTop).toInt().coerceAtLeast(200)

                when (plan.template) {
                    MagazinePageTemplate.COVER_WITH_HERO -> drawCoverWithHero(canvas, fonts, plan, zoneTop, zoneH, decodedCache)
                    MagazinePageTemplate.COVER_TYPOGRAPHY -> drawEditorialTextPage(canvas, fonts, plan.trailingItems, zoneTop, zoneH, isCover = true, isClosing = plan.isClosingPage)
                    MagazinePageTemplate.PHOTO_GRID_3 -> drawPhotoGrid3(canvas, fonts, plan, zoneTop, zoneH, decodedCache)
                    MagazinePageTemplate.PHOTO_DIPTYCH -> drawPhotoDiptych(canvas, fonts, plan, zoneTop, zoneH, decodedCache)
                    MagazinePageTemplate.SPLIT_PHOTO_LEFT -> drawSplitSpread(canvas, fonts, plan, zoneTop, zoneH, photoOnLeft = true, decodedCache)
                    MagazinePageTemplate.SPLIT_PHOTO_RIGHT -> drawSplitSpread(canvas, fonts, plan, zoneTop, zoneH, photoOnLeft = false, decodedCache)
                    MagazinePageTemplate.FEATURE_PHOTO_TEXT -> drawFeaturePhotoText(canvas, fonts, plan, zoneTop, zoneH, decodedCache)
                    MagazinePageTemplate.NEWSPAPER_TWO_COL -> drawNewspaperTwoColumn(canvas, fonts, plan.trailingItems, zoneTop, zoneH, plan.isClosingPage)
                    MagazinePageTemplate.EDITORIAL_TEXT -> drawEditorialTextPage(canvas, fonts, plan.trailingItems, zoneTop, zoneH, isCover = false, isClosing = plan.isClosingPage)
                }

                drawFooter(canvas, fonts, dateShort, pageNumber = idx + 1, totalPages = totalPages)

                val file = File(outputDir, "memento_carousel_${item.event.id}_${timestamp}_p${idx + 1}.png")
                FileOutputStream(file).use { stream ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, stream)
                }
                bmp.recycle()
                outFiles.add(file)
            }
        } finally {
            decodedCache.values.forEach { it.recycle() }
        }
        return outFiles
    }

    private fun buildTokens(item: EventWithCategory): Pair<List<MagazineToken>, Boolean> {
        val blocks = MementoRichText.parseBlocks(item.event.description)
        val tokens = mutableListOf<MagazineToken>()
        val inlineIndices = mutableSetOf<Int>()

        for (block in blocks) {
            when (block) {
                is RichTextBlock.Heading -> tokens.add(MagazineToken.Heading(block.text.trim()))
                is RichTextBlock.Quote -> tokens.add(MagazineToken.Quote(block.text.trim()))
                is RichTextBlock.Bullet -> tokens.add(MagazineToken.Bullet(block.text.trim()))
                is RichTextBlock.Divider -> tokens.add(MagazineToken.Divider)
                is RichTextBlock.InlineImage -> {
                    inlineIndices.add(block.oneBasedIndex)
                    val path = item.event.attachments.getOrNull(block.oneBasedIndex - 1)
                    if (path != null && File(path).exists()) {
                        tokens.add(MagazineToken.Photo(path, block.caption.trim(), readPhotoAspectRatio(path)))
                    }
                }
                is RichTextBlock.Paragraph -> {
                    block.text.split('\n')
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .forEach { tokens.add(MagazineToken.Paragraph(it)) }
                }
            }
        }

        val hasInlinePhotos = inlineIndices.isNotEmpty() && tokens.any { it is MagazineToken.Photo }
        item.event.attachments.forEachIndexed { idx, path ->
            val oneBased = idx + 1
            if (oneBased !in inlineIndices && File(path).exists()) {
                tokens.add(MagazineToken.Photo(path, "", readPhotoAspectRatio(path)))
            }
        }
        return tokens to hasInlinePhotos
    }

    private fun loadFonts(
        context: Context,
        bgColor: Int,
        textColor: Int,
        mutedColor: Int,
        primaryColor: Int,
        outlineColor: Int,
        quoteBgColor: Int
    ): MagazineFonts {
        val lora = runCatching { ResourcesCompat.getFont(context, R.font.lora) }.getOrNull() ?: Typeface.SERIF
        val loraBold = runCatching { ResourcesCompat.getFont(context, R.font.lora_bold) }.getOrNull() ?: Typeface.create(lora, Typeface.BOLD)
        val loraItalic = runCatching { ResourcesCompat.getFont(context, R.font.lora_italic) }.getOrNull() ?: Typeface.create(lora, Typeface.ITALIC)
        val sans = runCatching { ResourcesCompat.getFont(context, R.font.be_vietnam_pro) }.getOrNull() ?: Typeface.SANS_SERIF
        val sansBold = runCatching { ResourcesCompat.getFont(context, R.font.be_vietnam_pro_bold) }.getOrNull() ?: Typeface.create(sans, Typeface.BOLD)
        val isDark = (0.299 * Color.red(bgColor) + 0.587 * Color.green(bgColor) + 0.114 * Color.blue(bgColor)) < 128.0
        return MagazineFonts(lora, loraBold, loraItalic, sans, sansBold, isDark, bgColor, textColor, mutedColor, primaryColor, outlineColor, quoteBgColor)
    }

    private fun drawOuterFrame(canvas: Canvas, fonts: MagazineFonts) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = fonts.outlineColor
            alpha = 95
        }
        canvas.drawRoundRect(
            RectF(FRAME_INSET, FRAME_INSET, PAGE_WIDTH - FRAME_INSET, PAGE_HEIGHT - FRAME_INSET),
            16f, 16f, p
        )
    }

    private fun drawCoverMasthead(
        canvas: Canvas,
        fonts: MagazineFonts,
        kicker: String,
        title: String,
        metaLine: String
    ): Float {
        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.sansBold
            textSize = 24f
            color = fonts.primaryColor
            letterSpacing = 0.18f
        }
        val kickerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.sansBold
            textSize = 18f
            color = fonts.mutedColor
            letterSpacing = 0.12f
        }
        val left = PADDING_X.toFloat()
        val right = (PAGE_WIDTH - PADDING_X).toFloat()
        canvas.drawText("MEMENTO", left, 64f, brandPaint)
        val kw = kickerPaint.measureText(kicker)
        canvas.drawText(kicker, right - kw, 63f, kickerPaint)

        // Classic newspaper double hairline rule
        val thickRule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fonts.primaryColor; strokeWidth = 3f }
        val thinRule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fonts.outlineColor; strokeWidth = 1.2f }
        canvas.drawLine(left, 80f, right, 80f, thickRule)
        canvas.drawLine(left, 87f, right, 87f, thinRule)

        // Auto-fit headline (max ~3 lines)
        var titleSize = 56f
        var titleLayout: StaticLayout
        do {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = fonts.loraBold
                textSize = titleSize
                color = fonts.textColor
            }
            titleLayout = buildLayout(title.ifBlank { "Nhật ký" }, tp, CONTENT_WIDTH, Layout.Alignment.ALIGN_NORMAL, justify = false, lineSpacingExtra = 6f)
            if (titleLayout.lineCount <= 3 || titleSize <= 38f) break
            titleSize -= 3f
        } while (true)

        var y = 108f
        canvas.save()
        canvas.translate(left, y)
        titleLayout.draw(canvas)
        canvas.restore()
        y += titleLayout.height + 16f

        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.sans
            textSize = 21f
            color = fonts.mutedColor
        }
        canvas.drawText(metaLine, left, y + 20f, metaPaint)
        y += 38f
        canvas.drawLine(left, y, right, y, thinRule)
        return y + 24f
    }

    private fun drawRunningHeader(canvas: Canvas, fonts: MagazineFonts, runningTitle: String): Float {
        val left = PADDING_X.toFloat()
        val right = (PAGE_WIDTH - PADDING_X).toFloat()
        val titleP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.sans
            textSize = 20f
            color = fonts.mutedColor
        }
        val brandP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.sansBold
            textSize = 19f
            color = fonts.primaryColor
            letterSpacing = 0.14f
        }
        canvas.drawText(runningTitle, left, 60f, titleP)
        val bw = brandP.measureText("MEMENTO")
        canvas.drawText("MEMENTO", right - bw, 60f, brandP)
        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fonts.outlineColor; strokeWidth = 1.5f; alpha = 150 }
        canvas.drawLine(left, 74f, right, 74f, rule)
        return RUNNING_HEADER_BOTTOM_Y
    }

    private fun drawFooter(canvas: Canvas, fonts: MagazineFonts, dateShort: String, pageNumber: Int, totalPages: Int) {
        val left = PADDING_X.toFloat()
        val right = (PAGE_WIDTH - PADDING_X).toFloat()
        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fonts.outlineColor; strokeWidth = 1.5f; alpha = 150 }
        canvas.drawLine(left, FOOTER_TOP_Y, right, FOOTER_TOP_Y, rule)

        val leftPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.sans
            textSize = 19f
            color = fonts.mutedColor
            letterSpacing = 0.06f
        }
        val pagePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.sansBold
            textSize = 20f
            color = fonts.mutedColor
        }
        val hintPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.sansBold
            textSize = 20f
            color = fonts.primaryColor
        }

        canvas.drawText("MEMENTO  ·  $dateShort", left, FOOTER_TEXT_Y, leftPaint)
        val pageLabel = "$pageNumber / $totalPages"
        val pw = pagePaint.measureText(pageLabel)
        canvas.drawText(pageLabel, right - pw, FOOTER_TEXT_Y, pagePaint)
        if (totalPages > 1 && pageNumber < totalPages) {
            val hint = "Vuốt tiếp →"
            val hw = hintPaint.measureText(hint)
            canvas.drawText(hint, right - pw - 26f - hw, FOOTER_TEXT_Y, hintPaint)
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Template Renderers
    // ─────────────────────────────────────────────────────────────────────────

    private fun drawCoverWithHero(
        canvas: Canvas,
        fonts: MagazineFonts,
        plan: MagazinePagePlan,
        zoneTop: Float,
        zoneH: Int,
        cache: Map<String, Bitmap>
    ) {
        val hero = plan.photos.firstOrNull()
        if (hero == null) {
            drawEditorialTextPage(canvas, fonts, plan.leadItems + plan.trailingItems, zoneTop, zoneH, isCover = true, isClosing = plan.isClosingPage)
            return
        }
        val captionH = measureCaptionHeight(hero.caption, CONTENT_WIDTH, fonts)
        val hasLead = plan.leadItems.isNotEmpty()
        val hasTrail = plan.trailingItems.isNotEmpty()
        val gap = 22

        val leadMeasured = if (hasLead) {
            fitItemsInBudget(plan.leadItems, CONTENT_WIDTH, (zoneH * 0.30f).toInt(), fonts, 24f, 32f, useDropCapOnFirst = true)
        } else emptyList()
        val leadH = leadMeasured.sumOf { it.height }

        val maxTrailBudget = if (hasLead) (zoneH * 0.28f).toInt() else (zoneH * 0.42f).toInt()
        val trailMeasured = if (hasTrail) {
            fitItemsInBudget(plan.trailingItems, CONTENT_WIDTH, maxTrailBudget, fonts, 24f, 31f, useDropCapOnFirst = !hasLead)
        } else emptyList()
        val trailH = trailMeasured.sumOf { it.height }

        val totalGaps = (if (hasLead) gap else 0) + (if (hasTrail) gap else 0)
        val heroH = (zoneH - leadH - trailH - captionH - totalGaps).coerceIn(360, zoneH - captionH)

        var y = zoneTop
        if (hasLead) {
            y = drawMeasuredItems(canvas, leadMeasured, PADDING_X.toFloat(), y, CONTENT_WIDTH, fonts)
            y += gap
        }
        drawPhotoWithCaption(canvas, hero, cache[hero.path], PADDING_X.toFloat(), y, CONTENT_WIDTH.toFloat(), heroH.toFloat(), fonts)
        y += heroH + captionH
        if (hasTrail) {
            y += gap
            drawMeasuredItems(canvas, trailMeasured, PADDING_X.toFloat(), y, CONTENT_WIDTH, fonts)
        }
    }

    private fun drawFeaturePhotoText(
        canvas: Canvas,
        fonts: MagazineFonts,
        plan: MagazinePagePlan,
        zoneTop: Float,
        zoneH: Int,
        cache: Map<String, Bitmap>
    ) {
        val photo = plan.photos.firstOrNull()
        if (photo == null) {
            drawEditorialTextPage(canvas, fonts, plan.leadItems + plan.trailingItems, zoneTop, zoneH, isCover = false, isClosing = plan.isClosingPage)
            return
        }
        val captionH = measureCaptionHeight(photo.caption, CONTENT_WIDTH, fonts)
        val hasLead = plan.leadItems.isNotEmpty()
        val hasTrail = plan.trailingItems.isNotEmpty()
        val gap = 26

        val leadBudget = if (hasTrail) (zoneH * 0.30f).toInt() else (zoneH * 0.44f).toInt()
        val leadMeasured = if (hasLead) fitItemsInBudget(plan.leadItems, CONTENT_WIDTH, leadBudget, fonts, 24f, 32f) else emptyList()
        val leadH = leadMeasured.sumOf { it.height }

        val trailBudget = if (hasLead) (zoneH * 0.28f).toInt() else (zoneH * 0.46f).toInt()
        val trailMeasured = if (hasTrail) fitItemsInBudget(plan.trailingItems, CONTENT_WIDTH, trailBudget, fonts, 24f, 32f) else emptyList()
        val trailH = trailMeasured.sumOf { it.height }

        val totalGaps = (if (hasLead) gap else 0) + (if (hasTrail) gap else 0)
        // Expand photo boldly to fill remaining page space, capping over-crop on extreme panoramas
        val rawPhotoH = zoneH - leadH - trailH - captionH - totalGaps
        val maxNaturalH = if (photo.aspectRatio > 1.55f) 690 else zoneH - captionH
        val photoH = rawPhotoH.coerceIn(360, max(360, maxNaturalH))
        val usedH = leadH + photoH + captionH + trailH + totalGaps
        val slack = (zoneH - usedH).coerceAtLeast(0)

        var y = zoneTop + slack / 2f
        if (hasLead) {
            y = drawMeasuredItems(canvas, leadMeasured, PADDING_X.toFloat(), y, CONTENT_WIDTH, fonts)
            y += gap
        }
        drawPhotoWithCaption(canvas, photo, cache[photo.path], PADDING_X.toFloat(), y, CONTENT_WIDTH.toFloat(), photoH.toFloat(), fonts)
        y += photoH + captionH
        if (hasTrail) {
            y += gap
            drawMeasuredItems(canvas, trailMeasured, PADDING_X.toFloat(), y, CONTENT_WIDTH, fonts)
        }
    }

    private fun drawSplitSpread(
        canvas: Canvas,
        fonts: MagazineFonts,
        plan: MagazinePagePlan,
        zoneTop: Float,
        zoneH: Int,
        photoOnLeft: Boolean,
        cache: Map<String, Bitmap>
    ) {
        val photo = plan.photos.firstOrNull() ?: return
        val colW = (CONTENT_WIDTH - SPLIT_GUTTER) / 2f
        val photoX = if (photoOnLeft) PADDING_X.toFloat() else PADDING_X + colW + SPLIT_GUTTER
        val textX = if (photoOnLeft) PADDING_X + colW + SPLIT_GUTTER else PADDING_X.toFloat()

        val captionH = measureCaptionHeight(photo.caption, colW.toInt(), fonts)
        val photoH = (zoneH - captionH).toFloat().coerceAtLeast(380f)
        drawPhotoWithCaption(canvas, photo, cache[photo.path], photoX, zoneTop, colW, photoH, fonts)

        val textItems = plan.leadItems + plan.trailingItems
        val measured = fitItemsInBudget(textItems, colW.toInt(), zoneH - 72, fonts, 22f, 31f)
        val textH = measured.sumOf { it.height }
        val textTop = zoneTop + ((zoneH - textH) / 2f).coerceAtLeast(24f)

        val accentRule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fonts.primaryColor; strokeWidth = 2.5f }
        canvas.drawLine(textX, textTop - 20f, textX + 80f, textTop - 20f, accentRule)
        val endY = drawMeasuredItems(canvas, measured, textX, textTop, colW.toInt(), fonts)
        canvas.drawLine(textX, endY + 18f, textX + 80f, endY + 18f, accentRule)
    }

    private fun drawPhotoDiptych(
        canvas: Canvas,
        fonts: MagazineFonts,
        plan: MagazinePagePlan,
        zoneTop: Float,
        zoneH: Int,
        cache: Map<String, Bitmap>
    ) {
        if (plan.photos.size < 2) {
            drawFeaturePhotoText(canvas, fonts, plan, zoneTop, zoneH, cache)
            return
        }
        val p1 = plan.photos[0]
        val p2 = plan.photos[1]
        val trail = plan.trailingItems
        val gap = 24
        val trailMeasured = if (trail.isNotEmpty()) {
            fitItemsInBudget(trail, CONTENT_WIDTH, (zoneH * 0.28f).toInt(), fonts, 24f, 30f)
        } else emptyList()
        val trailH = trailMeasured.sumOf { it.height }
        val photoZoneH = (zoneH - trailH - (if (trail.isNotEmpty()) gap else 0)).coerceAtLeast(420)

        val bothPortraitish = p1.aspectRatio <= 1.18f && p2.aspectRatio <= 1.18f
        if (bothPortraitish) {
            val colW = (CONTENT_WIDTH - PHOTO_GUTTER) / 2f
            val capH = max(measureCaptionHeight(p1.caption, colW.toInt(), fonts), measureCaptionHeight(p2.caption, colW.toInt(), fonts))
            val imgH = (photoZoneH - capH).toFloat()
            drawPhotoWithCaption(canvas, p1, cache[p1.path], PADDING_X.toFloat(), zoneTop, colW, imgH, fonts)
            drawPhotoWithCaption(canvas, p2, cache[p2.path], PADDING_X + colW + PHOTO_GUTTER, zoneTop, colW, imgH, fonts)
        } else {
            val cap1 = measureCaptionHeight(p1.caption, CONTENT_WIDTH, fonts)
            val cap2 = measureCaptionHeight(p2.caption, CONTENT_WIDTH, fonts)
            val availImg = (photoZoneH - cap1 - cap2 - PHOTO_GUTTER).toFloat()
            val h1 = (availImg * 0.5f)
            val h2 = (availImg - h1)
            drawPhotoWithCaption(canvas, p1, cache[p1.path], PADDING_X.toFloat(), zoneTop, CONTENT_WIDTH.toFloat(), h1, fonts)
            drawPhotoWithCaption(canvas, p2, cache[p2.path], PADDING_X.toFloat(), zoneTop + h1 + cap1 + PHOTO_GUTTER, CONTENT_WIDTH.toFloat(), h2, fonts)
        }

        if (trail.isNotEmpty()) {
            drawMeasuredItems(canvas, trailMeasured, PADDING_X.toFloat(), zoneTop + photoZoneH + gap, CONTENT_WIDTH, fonts)
        }
    }

    private fun drawPhotoGrid3(
        canvas: Canvas,
        fonts: MagazineFonts,
        plan: MagazinePagePlan,
        zoneTop: Float,
        zoneH: Int,
        cache: Map<String, Bitmap>
    ) {
        if (plan.photos.size < 3) {
            drawPhotoDiptych(canvas, fonts, plan, zoneTop, zoneH, cache)
            return
        }
        val p1 = plan.photos[0]
        val p2 = plan.photos[1]
        val p3 = plan.photos[2]
        val trail = plan.trailingItems
        val gap = 22
        val trailMeasured = if (trail.isNotEmpty()) {
            fitItemsInBudget(trail, CONTENT_WIDTH, (zoneH * 0.22f).toInt(), fonts, 23f, 28f)
        } else emptyList()
        val trailH = trailMeasured.sumOf { it.height }
        val photoZoneH = (zoneH - trailH - (if (trail.isNotEmpty()) gap else 0)).coerceAtLeast(520)

        val capTop = measureCaptionHeight(p1.caption, CONTENT_WIDTH, fonts)
        val colW = (CONTENT_WIDTH - PHOTO_GUTTER) / 2f
        val capBottom = max(measureCaptionHeight(p2.caption, colW.toInt(), fonts), measureCaptionHeight(p3.caption, colW.toInt(), fonts))
        val avail = (photoZoneH - capTop - capBottom - PHOTO_GUTTER).toFloat()
        val topH = avail * 0.54f
        val botH = avail - topH

        drawPhotoWithCaption(canvas, p1, cache[p1.path], PADDING_X.toFloat(), zoneTop, CONTENT_WIDTH.toFloat(), topH, fonts)
        val row2Y = zoneTop + topH + capTop + PHOTO_GUTTER
        drawPhotoWithCaption(canvas, p2, cache[p2.path], PADDING_X.toFloat(), row2Y, colW, botH, fonts)
        drawPhotoWithCaption(canvas, p3, cache[p3.path], PADDING_X + colW + PHOTO_GUTTER, row2Y, colW, botH, fonts)

        if (trail.isNotEmpty()) {
            drawMeasuredItems(canvas, trailMeasured, PADDING_X.toFloat(), zoneTop + photoZoneH + gap, CONTENT_WIDTH, fonts)
        }
    }

    private fun drawNewspaperTwoColumn(
        canvas: Canvas,
        fonts: MagazineFonts,
        items: List<MagazineToken>,
        zoneTop: Float,
        zoneH: Int,
        isClosing: Boolean
    ) {
        val colW = ((CONTENT_WIDTH - COL_GUTTER) / 2f).toInt()
        val closingReserve = if (isClosing) 58 else 0
        val usableH = (zoneH - closingReserve).coerceAtLeast(240)

        // Build one continuous styled spannable preserving colors/bold/italic and paragraph indents
        val combined = buildNewspaperSpannable(items, fonts)
        if (combined.isBlank()) return

        var fontSize = 27.5f
        var layout: StaticLayout
        var splitLine: Int
        var colHeight: Int
        while (true) {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = fonts.lora
                textSize = fontSize
                color = fonts.textColor
            }
            layout = buildLayout(combined, paint, colW, Layout.Alignment.ALIGN_NORMAL, justify = true, lineSpacingExtra = fontSize * 0.34f)
            splitLine = findBalancedSplitLine(layout)
            val leftH = if (splitLine > 0) layout.getLineBottom(splitLine - 1) else 0
            val rightH = if (splitLine < layout.lineCount) layout.height - layout.getLineTop(splitLine) else 0
            colHeight = max(leftH, rightH)
            if (colHeight <= usableH || fontSize <= 20f) break
            fontSize -= 1.25f
        }

        val topY = zoneTop + ((usableH - colHeight) / 2f).coerceAtLeast(0f)
        val leftX = PADDING_X.toFloat()
        val rightX = PADDING_X + colW + COL_GUTTER
        val dividerX = PADDING_X + colW + COL_GUTTER / 2f

        val leftBottomY = if (splitLine > 0) layout.getLineBottom(splitLine - 1).toFloat() else 0f
        // Draw left column
        if (splitLine > 0) {
            canvas.save()
            canvas.clipRect(leftX - 4f, topY - 2f, leftX + colW + 4f, topY + leftBottomY + 2f)
            canvas.translate(leftX, topY)
            layout.draw(canvas)
            canvas.restore()
        }
        // Center hairline column rule
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fonts.outlineColor; strokeWidth = 1.5f; alpha = 155 }
        canvas.drawLine(dividerX, topY + 6f, dividerX, topY + colHeight - 6f, rulePaint)

        // Draw right column
        if (splitLine < layout.lineCount) {
            val rightOffsetY = layout.getLineTop(splitLine).toFloat()
            val rightHeight = layout.height - rightOffsetY
            canvas.save()
            canvas.clipRect(rightX - 4f, topY - 2f, rightX + colW + 4f, topY + rightHeight + 2f)
            canvas.translate(rightX, topY - rightOffsetY)
            layout.draw(canvas)
            canvas.restore()
        }

        if (isClosing) {
            drawClosingOrnament(canvas, fonts, topY + colHeight + 36f)
        }
    }

    private fun drawEditorialTextPage(
        canvas: Canvas,
        fonts: MagazineFonts,
        items: List<MagazineToken>,
        zoneTop: Float,
        zoneH: Int,
        isCover: Boolean,
        isClosing: Boolean
    ) {
        val closingReserve = if (isClosing) 58 else 0
        val usableH = (zoneH - closingReserve).coerceAtLeast(220)
        val totalChars = items.sumOf { it.approxCharCount() }
        val maxFont = when {
            totalChars < 220 -> 40f
            totalChars < 420 -> 35f
            else -> 32f
        }
        val measured = fitItemsInBudget(
            items = items,
            width = CONTENT_WIDTH,
            budgetH = usableH,
            fonts = fonts,
            minBodySize = 24f,
            maxBodySize = maxFont,
            useDropCapOnFirst = isCover && totalChars >= 220
        )
        val contentH = measured.sumOf { it.height }
        val shouldCenter = contentH < usableH * 0.85f
        val startY = if (shouldCenter) zoneTop + (usableH - contentH) / 2f else zoneTop

        if (shouldCenter && contentH < usableH * 0.65f && !isCover) {
            drawClosingOrnament(canvas, fonts, startY - 36f)
        }
        val endY = drawMeasuredItems(canvas, measured, PADDING_X.toFloat(), startY, CONTENT_WIDTH, fonts)
        if (isClosing) {
            drawClosingOrnament(canvas, fonts, endY + 34f)
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Photo & Typography Primitives
    // ─────────────────────────────────────────────────────────────────────────

    private fun drawPhotoWithCaption(
        canvas: Canvas,
        photo: MagazineToken.Photo,
        bitmap: Bitmap?,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        fonts: MagazineFonts
    ) {
        val dst = RectF(x, y, x + width, y + height)
        if (bitmap != null) {
            val src = computeCenterCropRect(bitmap.width, bitmap.height, width, height)
            val clip = Path().apply { addRoundRect(dst, PHOTO_CORNER_RADIUS, PHOTO_CORNER_RADIUS, Path.Direction.CW) }
            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.save()
            canvas.clipPath(clip)
            canvas.drawBitmap(bitmap, src, dst, imgPaint)
            canvas.restore()
        } else {
            val fallback = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fonts.quoteBgColor }
            canvas.drawRoundRect(dst, PHOTO_CORNER_RADIUS, PHOTO_CORNER_RADIUS, fallback)
        }

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = fonts.outlineColor
            alpha = 140
        }
        canvas.drawRoundRect(dst, PHOTO_CORNER_RADIUS, PHOTO_CORNER_RADIUS, border)

        if (photo.caption.isNotBlank()) {
            val capPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = fonts.loraItalic
                textSize = 21f
                color = fonts.mutedColor
            }
            val layout = buildLayout(photo.caption, capPaint, (width - 18f).toInt().coerceAtLeast(40), Layout.Alignment.ALIGN_NORMAL, justify = false, lineSpacingExtra = 4f)
            val capTop = y + height + 10f
            val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fonts.primaryColor; strokeWidth = 3f }
            canvas.drawLine(x + 2f, capTop + 3f, x + 2f, capTop + layout.height - 2f, accent)
            canvas.save()
            canvas.translate(x + 14f, capTop)
            layout.draw(canvas)
            canvas.restore()
        }
    }

    private fun measureCaptionHeight(caption: String, width: Int, fonts: MagazineFonts): Int {
        if (caption.isBlank()) return 0
        val capPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.loraItalic
            textSize = 21f
            color = fonts.mutedColor
        }
        val layout = buildLayout(caption, capPaint, (width - 18).coerceAtLeast(40), Layout.Alignment.ALIGN_NORMAL, justify = false, lineSpacingExtra = 4f)
        return layout.height + 16
    }

    private fun computeCenterCropRect(srcW: Int, srcH: Int, dstW: Float, dstH: Float): Rect {
        val srcRatio = srcW.toFloat() / srcH.toFloat().coerceAtLeast(1f)
        val dstRatio = dstW / dstH.coerceAtLeast(1f)
        return if (srcRatio > dstRatio) {
            val cropW = (srcH * dstRatio).toInt().coerceIn(1, srcW)
            val left = (srcW - cropW) / 2
            Rect(left, 0, left + cropW, srcH)
        } else {
            val cropH = (srcW / dstRatio).toInt().coerceIn(1, srcH)
            val top = (srcH - cropH) / 2
            Rect(0, top, srcW, top + cropH)
        }
    }

    private fun fitItemsInBudget(
        items: List<MagazineToken>,
        width: Int,
        budgetH: Int,
        fonts: MagazineFonts,
        minBodySize: Float,
        maxBodySize: Float,
        useDropCapOnFirst: Boolean = false
    ): List<MeasuredItem> {
        var size = maxBodySize
        while (true) {
            val measured = measureItems(items, width, fonts, size, useDropCapOnFirst)
            if (measured.sumOf { it.height } <= budgetH || size <= minBodySize) {
                return measured
            }
            size = (size - 1.5f).coerceAtLeast(minBodySize)
        }
    }

    private fun measureItems(
        items: List<MagazineToken>,
        width: Int,
        fonts: MagazineFonts,
        bodySize: Float,
        useDropCapOnFirst: Boolean
    ): List<MeasuredItem> {
        val result = mutableListOf<MeasuredItem>()
        var dropCapApplied = false

        items.forEachIndexed { idx, tok ->
            when (tok) {
                is MagazineToken.Divider -> result.add(MeasuredItem.RuleBlock(38))
                is MagazineToken.Heading -> {
                    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = fonts.loraBold
                        textSize = bodySize + 6f
                        color = fonts.textColor
                    }
                    val sp = buildStyledSpannable(tok.rawText, fonts.isDarkBg, 0)
                    val layout = buildLayout(sp, paint, width, Layout.Alignment.ALIGN_NORMAL, justify = false, lineSpacingExtra = 6f)
                    result.add(MeasuredItem.TextBlock(layout, tok, extraTop = if (idx == 0) 0 else 16, extraBottom = 10))
                }
                is MagazineToken.Quote -> {
                    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = fonts.loraItalic
                        textSize = bodySize + 1f
                        color = fonts.textColor
                    }
                    val sp = buildStyledSpannable(tok.rawText, fonts.isDarkBg, 0)
                    val layout = buildLayout(sp, paint, (width - 56).coerceAtLeast(60), Layout.Alignment.ALIGN_NORMAL, justify = false, lineSpacingExtra = bodySize * 0.34f)
                    result.add(MeasuredItem.TextBlock(layout, tok, extraTop = 10, extraBottom = 14, quotePadV = 22))
                }
                is MagazineToken.Bullet -> {
                    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = fonts.lora
                        textSize = bodySize
                        color = fonts.textColor
                    }
                    val sp = buildStyledSpannable(tok.rawText, fonts.isDarkBg, 0)
                    val layout = buildLayout(sp, paint, (width - 32).coerceAtLeast(60), Layout.Alignment.ALIGN_NORMAL, justify = true, lineSpacingExtra = bodySize * 0.34f)
                    result.add(MeasuredItem.TextBlock(layout, tok, extraTop = 2, extraBottom = 10))
                }
                is MagazineToken.Paragraph -> {
                    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = fonts.lora
                        textSize = bodySize
                        color = fonts.textColor
                    }
                    val trimmedRaw = tok.rawText.trimStart()
                    val canDropCap = useDropCapOnFirst &&
                        !dropCapApplied &&
                        !tok.isContinuation &&
                        trimmedRaw.length >= 60 &&
                        trimmedRaw.firstOrNull()?.isLetter() == true &&
                        !trimmedRaw.startsWith("[mau:")
                    val firstChar = trimmedRaw.firstOrNull()
                    if (canDropCap && firstChar != null) {
                        dropCapApplied = true
                        val capPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            typeface = fonts.loraBold
                            textSize = bodySize * 2.55f
                            color = fonts.primaryColor
                        }
                        val capStr = firstChar.uppercaseChar().toString()
                        val capW = (capPaint.measureText(capStr) + 14f).toInt()
                        val rest = buildStyledSpannable(trimmedRaw.drop(1), fonts.isDarkBg, 0)
                        if (rest.isNotEmpty()) {
                            rest.setSpan(
                                object : LeadingMarginSpan.LeadingMarginSpan2 {
                                    override fun getLeadingMargin(first: Boolean): Int = if (first) capW else 0
                                    override fun getLeadingMarginLineCount(): Int = 2
                                    override fun drawLeadingMargin(
                                        c: Canvas?, p: Paint?, x: Int, dir: Int,
                                        top: Int, baseline: Int, bottom: Int,
                                        text: CharSequence?, start: Int, end: Int, first: Boolean, l: Layout?
                                    ) {}
                                },
                                0, rest.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                        }
                        val layout = buildLayout(rest, paint, width, Layout.Alignment.ALIGN_NORMAL, justify = true, lineSpacingExtra = bodySize * 0.34f)
                        result.add(MeasuredItem.TextBlock(layout, tok, extraTop = 0, extraBottom = 14, dropCapChar = capStr, dropCapPaint = capPaint, dropCapWidth = capW))
                    } else {
                        val indent = if (tok.isContinuation) 0 else FIRST_LINE_INDENT_PX
                        val sp = buildStyledSpannable(tok.rawText, fonts.isDarkBg, indent)
                        val layout = buildLayout(sp, paint, width, Layout.Alignment.ALIGN_NORMAL, justify = true, lineSpacingExtra = bodySize * 0.34f)
                        result.add(MeasuredItem.TextBlock(layout, tok, extraTop = 0, extraBottom = 14))
                    }
                }
                is MagazineToken.Photo -> Unit
            }
        }
        return result
    }

    private fun drawMeasuredItems(
        canvas: Canvas,
        measured: List<MeasuredItem>,
        x: Float,
        startY: Float,
        width: Int,
        fonts: MagazineFonts
    ): Float {
        var y = startY
        val rectPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fonts.outlineColor; strokeWidth = 1.5f }

        for (item in measured) {
            when (item) {
                is MeasuredItem.RuleBlock -> {
                    val midY = y + item.totalHeight / 2f
                    val cx = x + width / 2f
                    canvas.drawLine(x + 60f, midY, cx - 28f, midY, rulePaint)
                    canvas.drawLine(cx + 28f, midY, x + width - 60f, midY, rulePaint)
                    val orn = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = fonts.lora; textSize = 20f; color = fonts.primaryColor; alpha = 190
                    }
                    canvas.drawText("✦", cx - orn.measureText("✦") / 2f, midY + 7f, orn)
                    y += item.totalHeight
                }
                is MeasuredItem.TextBlock -> {
                    y += item.extraTop
                    when (item.kind) {
                        is MagazineToken.Quote -> {
                            val box = RectF(x, y, x + width, y + item.layout.height + item.quotePadV * 2)
                            rectPaint.color = fonts.quoteBgColor
                            canvas.drawRoundRect(box, 12f, 12f, rectPaint)
                            rectPaint.color = fonts.primaryColor
                            canvas.drawRoundRect(RectF(box.left, box.top, box.left + 7f, box.bottom), 3f, 3f, rectPaint)
                            val bigQ = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                typeface = fonts.loraBold; textSize = 84f; color = fonts.primaryColor; alpha = 45
                            }
                            canvas.drawText("“", x + 16f, y + 66f, bigQ)
                            canvas.save()
                            canvas.translate(x + 34f, y + item.quotePadV)
                            item.layout.draw(canvas)
                            canvas.restore()
                            y += item.layout.height + item.quotePadV * 2
                        }
                        is MagazineToken.Bullet -> {
                            rectPaint.color = fonts.primaryColor
                            canvas.drawCircle(x + 10f, y + 17f, 5f, rectPaint)
                            canvas.save()
                            canvas.translate(x + 28f, y)
                            item.layout.draw(canvas)
                            canvas.restore()
                            y += item.layout.height
                        }
                        else -> {
                            if (item.dropCapChar != null && item.dropCapPaint != null) {
                                val baseline = y + item.dropCapPaint.textSize * 0.78f
                                canvas.drawText(item.dropCapChar, x, baseline, item.dropCapPaint)
                            }
                            canvas.save()
                            canvas.translate(x, y)
                            item.layout.draw(canvas)
                            canvas.restore()
                            y += item.layout.height
                        }
                    }
                    y += item.extraBottom
                }
            }
        }
        return y
    }

    private fun drawClosingOrnament(canvas: Canvas, fonts: MagazineFonts, centerY: Float) {
        val cx = PAGE_WIDTH / 2f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fonts.outlineColor; strokeWidth = 1.5f; alpha = 150 }
        canvas.drawLine(cx - 120f, centerY, cx - 26f, centerY, linePaint)
        canvas.drawLine(cx + 26f, centerY, cx + 120f, centerY, linePaint)
        val orn = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.lora; textSize = 22f; color = fonts.primaryColor; alpha = 210
        }
        canvas.drawText("✦", cx - orn.measureText("✦") / 2f, centerY + 8f, orn)
    }

    private fun buildNewspaperSpannable(items: List<MagazineToken>, fonts: MagazineFonts): SpannableStringBuilder {
        val sb = SpannableStringBuilder()
        items.forEachIndexed { idx, tok ->
            if (tok is MagazineToken.Divider) {
                if (sb.isNotEmpty()) sb.append("\n\n✦\n\n")
                return@forEachIndexed
            }
            if (idx > 0 && sb.isNotEmpty()) sb.append("\n\n")
            val chunk = when (tok) {
                is MagazineToken.Heading -> buildStyledSpannable("**${tok.rawText}**", fonts.isDarkBg, 0)
                is MagazineToken.Quote -> buildStyledSpannable("*“${tok.rawText}”*", fonts.isDarkBg, 0)
                is MagazineToken.Bullet -> buildStyledSpannable("• ${tok.rawText}", fonts.isDarkBg, 0)
                is MagazineToken.Paragraph -> buildStyledSpannable(tok.rawText, fonts.isDarkBg, if (tok.isContinuation) 0 else FIRST_LINE_INDENT_PX)
                else -> SpannableStringBuilder()
            }
            sb.append(chunk)
        }
        return sb
    }

    private fun findBalancedSplitLine(layout: StaticLayout): Int {
        val n = layout.lineCount
        if (n <= 1) return n
        val targetMid = layout.height / 2f
        var bestLine = n / 2
        var bestDiff = Float.MAX_VALUE
        for (i in 1 until n) {
            val leftH = layout.getLineBottom(i - 1).toFloat()
            val rightH = layout.height - layout.getLineTop(i).toFloat()
            val diff = abs(leftH - rightH)
            if (diff < bestDiff || (abs(diff - bestDiff) < 8f && abs(leftH - targetMid) < abs(layout.getLineBottom(bestLine - 1) - targetMid))) {
                bestDiff = diff
                bestLine = i
            }
        }
        return bestLine.coerceIn(1, n)
    }

    private fun buildStyledSpannable(rawText: String, isDarkBg: Boolean, firstLineIndentPx: Int): SpannableStringBuilder {
        val annotated = MementoRichText.parseInlineAnnotatedString(rawText, isDark = isDarkBg)
        val spanned = SpannableStringBuilder(annotated.text)
        annotated.spanStyles.forEach { range ->
            val start = range.start.coerceIn(0, spanned.length)
            val end = range.end.coerceIn(start, spanned.length)
            if (end <= start) return@forEach
            val style = range.item
            if (style.color != androidx.compose.ui.graphics.Color.Unspecified) {
                spanned.setSpan(ForegroundColorSpan(style.color.toArgb()), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            val isBold = (style.fontWeight?.weight ?: 400) >= 600
            val isItalic = style.fontStyle == FontStyle.Italic
            when {
                isBold && isItalic -> spanned.setSpan(StyleSpan(Typeface.BOLD_ITALIC), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                isBold -> spanned.setSpan(StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                isItalic -> spanned.setSpan(StyleSpan(Typeface.ITALIC), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        if (firstLineIndentPx > 0 && spanned.isNotEmpty()) {
            spanned.setSpan(LeadingMarginSpan.Standard(firstLineIndentPx, 0), 0, spanned.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return spanned
    }

    private fun buildLayout(
        text: CharSequence,
        paint: TextPaint,
        width: Int,
        alignment: Layout.Alignment,
        justify: Boolean,
        lineSpacingExtra: Float
    ): StaticLayout {
        val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
            .setAlignment(alignment)
            .setLineSpacing(lineSpacingExtra, 1.0f)
            .setIncludePad(false)
        if (justify && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setJustificationMode(LineBreaker.JUSTIFICATION_MODE_INTER_WORD)
        }
        return builder.build()
    }

    private fun readPhotoAspectRatio(path: String): Float {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return 1.33f
        return (bounds.outWidth.toFloat() / bounds.outHeight.toFloat()).coerceIn(0.5f, 2.2f)
    }

    private fun decodeBitmapForCover(path: String, maxEdge: Int): Bitmap? {
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return null

        val longest = max(decoded.width, decoded.height)
        return if (longest > maxEdge) {
            val scale = maxEdge.toFloat() / longest.toFloat()
            val w = (decoded.width * scale).toInt().coerceAtLeast(1)
            val h = (decoded.height * scale).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(decoded, w, h, true)
            if (scaled != decoded) decoded.recycle()
            scaled
        } else {
            decoded
        }
    }
}
