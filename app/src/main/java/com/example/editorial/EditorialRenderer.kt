package com.example.editorial

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.text.Layout
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.LeadingMarginSpan
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Module 5: Magazine Renderer.
 * Renders a single [MagazinePageSpec] at exact 1080×1350 (4:5) resolution using
 * bundled Lora & Be Vietnam Pro TTFs.
 * The EXACT SAME output powers Preview, PNG, JPEG, and PDF export.
 */
object EditorialRenderer {

    private const val W = EditorialConstants.PAGE_WIDTH
    private const val H = EditorialConstants.PAGE_HEIGHT
    private const val PAD_X = EditorialConstants.DEFAULT_PADDING_X // 64
    private const val CONTENT_W = W - PAD_X * 2 // 952
    private const val FOOTER_Y = H - EditorialConstants.FOOTER_ZONE_HEIGHT // 1268
    private const val HEADER_BOTTOM_Y = EditorialConstants.RUNNING_HEADER_HEIGHT + 16f // 92
    private const val PHOTO_GUTTER = 18f
    private const val COL_GUTTER = 44f
    private const val SPLIT_GUTTER = 30f
    private const val MAX_DECODE_EDGE = 1440

    fun renderPage(
        article: AnalyzedArticle,
        page: MagazinePageSpec,
        totalPages: Int,
        style: EditorialStylePreset,
        palette: EditorialPalette,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts,
        pageFormat: EditorialPageFormat = EditorialPageFormat.SOCIAL_4_5
    ): Bitmap {
        val targetW = pageFormat.widthPx
        val targetH = pageFormat.heightPx
        val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bg = palette.backgroundArgb.toInt()
        val rule = palette.ruleArgb.toInt()
        val isDark = palette.isDark

        canvas.drawColor(bg)

        // Subtle outer print frame for non-full-bleed & non-dark-frame covers
        if (style.imageFrameStyle != ImageFrameStyle.FULL_BLEED &&
            !(page.archetype == PageArchetype.COVER && (style.coverTemplate == CoverTemplate.NATGEO_FRAME_DARK || style.coverTemplate == CoverTemplate.VOGUE_FULLBLEED))
        ) {
            val frameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                strokeWidth = 1.5f
                color = rule
                alpha = if (isDark) 130 else 160
            }
            canvas.drawRoundRect(RectF(20f, 20f, targetW - 20f, targetH - 20f), 8f, 8f, frameP)
        }

        // Decode only the photos required by this single page (memory-safe!)
        val pageBitmaps = mutableMapOf<String, Bitmap>()
        try {
            page.photos.distinctBy { it.path }.forEach { photo ->
                decodeSampled(photo.path, MAX_DECODE_EDGE)?.let { pageBitmaps[photo.path] = it }
            }

            // 1. ALL 12 iconic magazine covers route through CoverTemplateRenderer at exact A4/4:5 size!
            if (page.archetype == PageArchetype.COVER) {
                CoverTemplateRenderer.drawCover(
                    canvas = canvas,
                    w = targetW,
                    h = targetH,
                    article = article,
                    page = page,
                    totalPages = totalPages,
                    style = style,
                    palette = palette,
                    fontPair = fontPair,
                    fonts = fonts,
                    bitmaps = pageBitmaps
                )
                return bitmap
            }

            val pad = (targetW * 0.056f).toInt().coerceAtLeast(52)
            val footerH = (targetH * 0.062f).toInt().coerceAtLeast(72)
            val zoneTop = drawScaledRunningHeader(canvas, targetW, pad, article, style, palette, fonts)
            val zoneBottom = (targetH - footerH - 20).toFloat()

            // 2. Interior pages with granular photo anchor placements (corners, center middle, 2/3 span, circle inset, sides)
            val hasCustomAnchor = page.photos.isNotEmpty() && (
                page.imagePlacement == ImagePlacement.CORNER_TOP_LEFT ||
                    page.imagePlacement == ImagePlacement.CORNER_TOP_RIGHT ||
                    page.imagePlacement == ImagePlacement.CORNER_BOTTOM_LEFT ||
                    page.imagePlacement == ImagePlacement.CORNER_BOTTOM_RIGHT ||
                    page.imagePlacement == ImagePlacement.CENTER_MIDDLE ||
                    page.imagePlacement == ImagePlacement.SPAN_TWO_THIRDS ||
                    page.imagePlacement == ImagePlacement.CIRCLE_INSET ||
                    page.imagePlacement == ImagePlacement.LEFT_ALIGNED ||
                    page.imagePlacement == ImagePlacement.RIGHT_ALIGNED
                )
            if (hasCustomAnchor && page.photos.size == 1) {
                GridPageRenderer.drawAnchoredPhotoWithText(
                    canvas = canvas,
                    w = targetW,
                    h = targetH,
                    zoneTop = zoneTop,
                    zoneBottom = zoneBottom,
                    pad = pad,
                    page = page,
                    style = style,
                    palette = palette,
                    fontPair = fontPair,
                    fonts = fonts,
                    bitmaps = pageBitmaps
                )
                GridPageRenderer.drawFolioFooter(canvas, targetW, targetH, pad, footerH, article, style, palette, fonts, page.pageNumber, totalPages)
                return bitmap
            }

            // 3. Interior pages with 3-col, 4-col, or split-hybrid (1->2, 1->3, 2->1) grids
            val hasAdvancedColumns = page.photos.isEmpty() && page.columnLayout != ColumnLayoutMode.SINGLE
            if (hasAdvancedColumns) {
                GridPageRenderer.drawMultiColumnText(
                    canvas = canvas,
                    elements = page.allTextElements(),
                    left = pad.toFloat(),
                    top = zoneTop,
                    widthPx = targetW - pad * 2,
                    heightPx = (zoneBottom - zoneTop).toInt().coerceAtLeast(180),
                    mode = page.columnLayout,
                    palette = palette,
                    fontPair = fontPair,
                    fonts = fonts,
                    bodyFontSize = page.bodyFontSizePx,
                    openingStyle = page.openingPresentation,
                    isCover = false
                )
                GridPageRenderer.drawFolioFooter(canvas, targetW, targetH, pad, footerH, article, style, palette, fonts, page.pageNumber, totalPages)
                return bitmap
            }

            // 4. Existing specialized interior archetypes (Collage, Split Photo/Text, Large Photo, Pull Quote)
            //    rendered onto virtual 1080×1350 frame cleanly scaled to fill targetW × targetH.
            canvas.save()
            val scaleX = targetW.toFloat() / W.toFloat()
            val scaleY = targetH.toFloat() / H.toFloat()
            val scale = minOf(scaleX, scaleY)
            val tx = (targetW - W * scale) * 0.5f
            val ty = (targetH - H * scale) * 0.5f
            canvas.translate(tx, ty)
            canvas.scale(scale, scale)

            val legacyTop = 88f
            val legacyH = (FOOTER_Y - 22f - legacyTop).toInt().coerceAtLeast(180)
            when (page.archetype) {
                PageArchetype.COLLAGE -> drawCollagePage(canvas, page, style, palette, fontPair, fonts, legacyTop, legacyH, pageBitmaps)
                PageArchetype.SPLIT_PHOTO_TEXT -> drawSplitPhotoText(canvas, page, style, palette, fontPair, fonts, legacyTop, legacyH, pageBitmaps)
                PageArchetype.LARGE_PHOTO -> drawLargePhotoPage(canvas, page, style, palette, fontPair, fonts, legacyTop, legacyH, pageBitmaps)
                PageArchetype.TWO_COLUMN -> drawTwoColumnPage(canvas, page, palette, fontPair, fonts, legacyTop, legacyH)
                PageArchetype.PULL_QUOTE -> drawPullQuotePage(canvas, page, palette, fontPair, fonts, legacyTop, legacyH)
                else -> drawSingleColumnPage(canvas, page, palette, fontPair, fonts, legacyTop, legacyH)
            }
            canvas.restore()
            GridPageRenderer.drawFolioFooter(canvas, targetW, targetH, pad, footerH, article, style, palette, fonts, page.pageNumber, totalPages)
        } finally {
            pageBitmaps.values.forEach { it.recycle() }
        }
        return bitmap
    }

    private fun drawScaledRunningHeader(
        canvas: Canvas,
        w: Int,
        pad: Int,
        article: AnalyzedArticle,
        style: EditorialStylePreset,
        palette: EditorialPalette,
        fonts: BundledEditorialFonts
    ): Float {
        val y = pad * 0.85f
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = 18f
            color = palette.mutedArgb.toInt()
            letterSpacing = 0.18f
        }
        val leftTxt = "${style.mastheadText}  ·  ${article.categoryName?.uppercase() ?: "NHẬT KÝ"}"
        val rightTxt = article.title.uppercase().take(32)
        canvas.drawText(leftTxt, pad.toFloat(), y, p)
        canvas.drawText(rightTxt, w - pad - p.measureText(rightTxt), y, p.apply { typeface = fonts.uiRegularTypeface() })
        canvas.drawLine(pad.toFloat(), y + 14f, (w - pad).toFloat(), y + 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.ruleArgb.toInt(); strokeWidth = 1.4f
        })
        return y + 38f
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Cover & Chrome
    // ─────────────────────────────────────────────────────────────────────────

    private fun drawCoverOverlayPage(
        canvas: Canvas,
        article: AnalyzedArticle,
        page: MagazinePageSpec,
        style: EditorialStylePreset,
        palette: EditorialPalette,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts,
        bitmaps: Map<String, Bitmap>,
        totalPages: Int
    ) {
        val hero = page.photos.first()
        val hasTrailing = page.trailingElements.isNotEmpty()
        val heroBottom = if (hasTrailing) (H * 0.68f) else (H.toFloat() - 88f)
        val crop = page.photoCrops[hero.path] ?: PhotoCropSpec()
        drawImageFramed(
            canvas, bitmaps[hero.path], 0f, 0f, W.toFloat(), heroBottom,
            style.copy(imageFrameStyle = ImageFrameStyle.FULL_BLEED), palette, crop
        )

        // Top subtle scrim for masthead legibility
        val topScrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, 180f, 0xAA000000.toInt(), 0x00000000, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, W.toFloat(), 180f, topScrim)

        // Bottom rich scrim for crisp headline readability
        val bottomScrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, heroBottom - 430f, 0f, heroBottom, 0x00000000, palette.overlayScrimArgb.toInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, heroBottom - 430f, W.toFloat(), heroBottom, bottomScrim)

        // Masthead on top of hero
        val brandP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = 24f
            color = 0xFFFFFFFF.toInt()
            letterSpacing = 0.2f
        }
        val kicker = article.categoryName?.uppercase() ?: "NHẬT KÝ CÁ NHÂN"
        val kickP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = 18f
            color = 0xFFEAEAEA.toInt()
            letterSpacing = 0.14f
        }
        canvas.drawText(style.mastheadText, PAD_X.toFloat(), 66f, brandP)
        canvas.drawText(kicker, W - PAD_X - kickP.measureText(kicker), 65f, kickP)

        // Headline sitting over scrim
        val displayTitle = if (style.titlePresentation == TitlePresentation.UPPERCASE_TRACKED) {
            article.title.uppercase()
        } else article.title
        var titleSize = 58f
        var titleLayout: StaticLayout
        do {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = fonts.titleTypeface(fontPair)
                textSize = titleSize
                color = 0xFFFFFFFF.toInt()
            }
            titleLayout = EditorialTextHelper.buildStaticLayout(
                displayTitle.ifBlank { "Nhật ký" }, tp, CONTENT_W,
                justify = false, lineSpacingExtra = 6f
            )
            if (titleLayout.lineCount <= 3 || titleSize <= 38f) break
            titleSize -= 3f
        } while (true)

        val metaP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiRegularTypeface()
            textSize = 21f
            color = 0xFFE2E6EC.toInt()
        }
        val metaLine = buildMetaLine(article)
        val metaY = heroBottom - 36f
        val titleY = metaY - 28f - titleLayout.height
        canvas.drawLine(PAD_X.toFloat(), titleY - 18f, PAD_X + 76f, titleY - 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentArgb.toInt(); strokeWidth = 4f
        })
        canvas.save()
        canvas.translate(PAD_X.toFloat(), titleY)
        titleLayout.draw(canvas)
        canvas.restore()
        canvas.drawText(metaLine, PAD_X.toFloat(), metaY, metaP)

        if (hasTrailing) {
            val capH = if (hero.caption.isNotBlank()) {
                drawCaption(canvas, hero.caption, PAD_X.toFloat(), heroBottom + 10f, CONTENT_W.toFloat(), fontPair, fonts, palette)
            } else 0f
            val textTop = heroBottom + 20f + capH
            val textH = (FOOTER_Y - 18f - textTop).toInt().coerceAtLeast(120)
            drawElementStack(
                canvas, page.trailingElements, PAD_X.toFloat(), textTop, CONTENT_W, textH,
                palette, fontPair, fonts, openingStyle = page.openingPresentation, isCoverOpening = true, maxFont = page.bodyFontSizePx.coerceAtLeast(24f)
            )
        } else if (hero.caption.isNotBlank()) {
            drawCaption(canvas, hero.caption, PAD_X.toFloat(), heroBottom + 10f, CONTENT_W.toFloat(), fontPair, fonts, palette)
        }

        drawFooter(canvas, article, style, palette, fonts, page.pageNumber, totalPages)
    }

    private fun drawCoverMasthead(
        canvas: Canvas,
        article: AnalyzedArticle,
        style: EditorialStylePreset,
        palette: EditorialPalette,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts
    ): Float {
        val left = PAD_X.toFloat()
        val right = (W - PAD_X).toFloat()
        val accent = palette.accentArgb.toInt()
        val rule = palette.ruleArgb.toInt()
        val ink = palette.inkArgb.toInt()
        val muted = palette.mutedArgb.toInt()

        val brandP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = 24f
            color = accent
            letterSpacing = 0.2f
        }
        val kicker = article.categoryName?.uppercase() ?: "NHẬT KÝ CÁ NHÂN"
        val kickP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = 18f
            color = muted
            letterSpacing = 0.12f
        }

        canvas.drawText(style.mastheadText, left, 66f, brandP)
        canvas.drawText(kicker, right - kickP.measureText(kicker), 65f, kickP)

        val thickRule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; strokeWidth = 3f }
        val thinRule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = rule; strokeWidth = 1.2f }
        canvas.drawLine(left, 82f, right, 82f, thickRule)
        canvas.drawLine(left, 89f, right, 89f, thinRule)

        val isUpper = style.titlePresentation == TitlePresentation.UPPERCASE_TRACKED
        val isCentered = style.titlePresentation == TitlePresentation.CENTER_CLASSIC
        val hasSideBar = style.titlePresentation == TitlePresentation.SIDE_ACCENT_BAR
        val displayTitle = if (isUpper) article.title.uppercase() else article.title
        val titleWidth = if (hasSideBar) CONTENT_W - 22 else CONTENT_W
        var titleSize = if (isUpper) 48f else 56f
        var titleLayout: StaticLayout
        do {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = fonts.titleTypeface(fontPair)
                textSize = titleSize
                color = ink
                if (isUpper) letterSpacing = 0.04f
            }
            titleLayout = EditorialTextHelper.buildStaticLayout(
                displayTitle.ifBlank { "Nhật ký" },
                tp,
                titleWidth,
                alignment = if (isCentered) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL,
                justify = false,
                lineSpacingExtra = 6f
            )
            if (titleLayout.lineCount <= 3 || titleSize <= 36f) break
            titleSize -= 3f
        } while (true)

        var y = 110f
        if (hasSideBar) {
            val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; strokeWidth = 6f }
            canvas.drawLine(left + 3f, y + 6f, left + 3f, y + titleLayout.height - 4f, bar)
        }
        canvas.save()
        canvas.translate(if (hasSideBar) left + 22f else left, y)
        titleLayout.draw(canvas)
        canvas.restore()
        y += titleLayout.height + 16f

        val metaP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiRegularTypeface()
            textSize = 21f
            color = muted
        }
        val metaLine = buildMetaLine(article)
        val metaX = if (isCentered) (W - metaP.measureText(metaLine)) / 2f else left
        canvas.drawText(metaLine, metaX, y + 20f, metaP)
        y += 38f
        canvas.drawLine(left, y, right, y, thinRule)
        return y + 24f
    }

    private fun drawRunningHeader(
        canvas: Canvas,
        article: AnalyzedArticle,
        style: EditorialStylePreset,
        palette: EditorialPalette,
        fonts: BundledEditorialFonts
    ): Float {
        val left = PAD_X.toFloat()
        val right = (W - PAD_X).toFloat()
        val truncated = if (article.title.length > 42) article.title.take(40).trimEnd() + "…" else article.title
        val titleP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiRegularTypeface()
            textSize = 20f
            color = palette.mutedArgb.toInt()
        }
        val brandP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = 19f
            color = palette.accentArgb.toInt()
            letterSpacing = 0.16f
        }
        canvas.drawText(truncated, left, 58f, titleP)
        canvas.drawText(style.mastheadText, right - brandP.measureText(style.mastheadText), 58f, brandP)
        val ruleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.ruleArgb.toInt(); strokeWidth = 1.5f }
        canvas.drawLine(left, 72f, right, 72f, ruleP)
        return HEADER_BOTTOM_Y
    }

    private fun drawFooter(
        canvas: Canvas,
        article: AnalyzedArticle,
        style: EditorialStylePreset,
        palette: EditorialPalette,
        fonts: BundledEditorialFonts,
        pageNumber: Int,
        totalPages: Int
    ) {
        val left = PAD_X.toFloat()
        val right = (W - PAD_X).toFloat()
        val ruleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.ruleArgb.toInt(); strokeWidth = 1.5f }
        canvas.drawLine(left, FOOTER_Y.toFloat(), right, FOOTER_Y.toFloat(), ruleP)

        val textY = FOOTER_Y + 42f
        val leftP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiRegularTypeface()
            textSize = 19f
            color = palette.mutedArgb.toInt()
        }
        val rightP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = 20f
            color = palette.mutedArgb.toInt()
        }
        val hintP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = 20f
            color = palette.accentArgb.toInt()
        }

        canvas.drawText("${style.mastheadText}  ·  ${article.dateShort}", left, textY, leftP)

        val pageLabel = formatPageNumber(pageNumber, totalPages, style.pageNumberStyle)
        val labelW = rightP.measureText(pageLabel)
        if (style.pageNumberStyle == PageNumberStyle.CIRCLE_BADGE) {
            val cx = right - 22f
            val cy = textY - 7f
            val circleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accentArgb.toInt() }
            canvas.drawCircle(cx, cy, 20f, circleP)
            val badgeText = "$pageNumber"
            val bw = rightP.measureText(badgeText)
            rightP.color = if (palette.isDark) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()
            canvas.drawText(badgeText, cx - bw / 2f, textY, rightP)
            if (totalPages > 1 && pageNumber < totalPages) {
                val hint = "Vuốt tiếp →"
                canvas.drawText(hint, cx - 36f - hintP.measureText(hint), textY, hintP)
            }
        } else {
            canvas.drawText(pageLabel, right - labelW, textY, rightP)
            if (totalPages > 1 && pageNumber < totalPages) {
                val hint = "Vuốt tiếp →"
                canvas.drawText(hint, right - labelW - 28f - hintP.measureText(hint), textY, hintP)
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Page Archetype Renderers
    // ─────────────────────────────────────────────────────────────────────────

    private fun drawCoverContent(
        canvas: Canvas,
        page: MagazinePageSpec,
        style: EditorialStylePreset,
        palette: EditorialPalette,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts,
        zoneTop: Float,
        zoneH: Int,
        bitmaps: Map<String, Bitmap>
    ) {
        val hero = page.photos.firstOrNull()
        if (hero == null) {
            drawSingleColumnPage(canvas, page, palette, fontPair, fonts, zoneTop, zoneH, isCover = true)
            return
        }
        val capH = measureCaptionHeight(hero.caption, CONTENT_W, fontPair, fonts)
        val hasLead = page.leadElements.isNotEmpty()
        val hasTrail = page.trailingElements.isNotEmpty()
        val gap = 22

        val leadH = if (hasLead) estimateStackHeight(page.leadElements, CONTENT_W, page.bodyFontSizePx, fontPair, fonts, palette.isDark, page.openingPresentation, true) else 0
        val trailH = if (hasTrail) estimateStackHeight(page.trailingElements, CONTENT_W, page.bodyFontSizePx, fontPair, fonts, palette.isDark, page.openingPresentation, !hasLead) else 0
        val totalGaps = (if (hasLead) gap else 0) + (if (hasTrail) gap else 0)
        val heroH = (zoneH - leadH - trailH - capH - totalGaps).coerceIn(340, zoneH - capH)

        var y = zoneTop
        if (hasLead) {
            y = drawElementStack(canvas, page.leadElements, PAD_X.toFloat(), y, CONTENT_W, leadH + 16, palette, fontPair, fonts, page.openingPresentation, true, page.bodyFontSizePx)
            y += gap
        }
        val imgW = if (page.imagePlacement == ImagePlacement.CENTERED) (CONTENT_W * 0.88f) else CONTENT_W.toFloat()
        val imgX = PAD_X + (CONTENT_W - imgW) / 2f
        val crop = page.photoCrops[hero.path] ?: PhotoCropSpec()
        drawImageFramed(canvas, bitmaps[hero.path], imgX, y, imgW, heroH.toFloat(), style, palette, crop)
        y += heroH
        if (hero.caption.isNotBlank()) {
            y += drawCaption(canvas, hero.caption, imgX, y + 8f, imgW, fontPair, fonts, palette) + 8f
        }
        if (hasTrail) {
            y += gap
            val remH = (zoneTop + zoneH - y).toInt().coerceAtLeast(100)
            drawElementStack(canvas, page.trailingElements, PAD_X.toFloat(), y, CONTENT_W, remH, palette, fontPair, fonts, page.openingPresentation, !hasLead, page.bodyFontSizePx)
        }
    }

    private fun drawLargePhotoPage(
        canvas: Canvas,
        page: MagazinePageSpec,
        style: EditorialStylePreset,
        palette: EditorialPalette,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts,
        zoneTop: Float,
        zoneH: Int,
        bitmaps: Map<String, Bitmap>
    ) {
        val photo = page.photos.firstOrNull() ?: run {
            drawSingleColumnPage(canvas, page, palette, fontPair, fonts, zoneTop, zoneH)
            return
        }
        val crop = page.photoCrops[photo.path] ?: PhotoCropSpec()

        // Text-Wrap layout (real LeadingMarginSpan2 wrapping prose beside photo!)
        if (page.imagePlacement == ImagePlacement.TEXT_WRAP && page.trailingElements.isNotEmpty() && page.leadElements.isEmpty()) {
            drawTextWrapPage(canvas, photo, page.trailingElements, page.photoOnLeft, style, palette, fontPair, fonts, zoneTop, zoneH, bitmaps, crop)
            return
        }

        // Photo with subtle overlay caption bar at bottom
        if (page.imagePlacement == ImagePlacement.TEXT_OVERLAY) {
            val imgH = if (page.trailingElements.isEmpty()) zoneH.toFloat() else (zoneH * 0.66f)
            drawImageFramed(canvas, bitmaps[photo.path], 0f, zoneTop, W.toFloat(), imgH, style.copy(imageFrameStyle = ImageFrameStyle.FULL_BLEED), palette, crop)
            if (photo.caption.isNotBlank()) {
                val scrimP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, zoneTop + imgH - 130f, 0f, zoneTop + imgH, 0x00000000, 0xCC000000.toInt(), Shader.TileMode.CLAMP)
                }
                canvas.drawRect(0f, zoneTop + imgH - 130f, W.toFloat(), zoneTop + imgH, scrimP)
                val cp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bodyItalicTypeface(fontPair); textSize = 23f; color = 0xFFF5F5F5.toInt() }
                val cl = EditorialTextHelper.buildStaticLayout(photo.caption, cp, CONTENT_W, justify = false, lineSpacingExtra = 4f)
                canvas.save(); canvas.translate(PAD_X.toFloat(), zoneTop + imgH - cl.height - 22f); cl.draw(canvas); canvas.restore()
            }
            if (page.trailingElements.isNotEmpty()) {
                drawElementStack(canvas, page.trailingElements, PAD_X.toFloat(), zoneTop + imgH + 26f, CONTENT_W, (zoneH - imgH - 26f).toInt().coerceAtLeast(100), palette, fontPair, fonts, page.openingPresentation, false, page.bodyFontSizePx)
            }
            return
        }

        val hasLead = page.leadElements.isNotEmpty()
        val hasTrail = page.trailingElements.isNotEmpty()
        val gap = 24
        val imgW = when (page.imagePlacement) {
            ImagePlacement.CENTERED -> CONTENT_W * 0.86f
            ImagePlacement.LEFT_ALIGNED, ImagePlacement.RIGHT_ALIGNED -> CONTENT_W * 0.78f
            else -> CONTENT_W.toFloat()
        }
        val imgX = when (page.imagePlacement) {
            ImagePlacement.LEFT_ALIGNED -> PAD_X.toFloat()
            ImagePlacement.RIGHT_ALIGNED -> (W - PAD_X - imgW)
            else -> PAD_X + (CONTENT_W - imgW) / 2f
        }
        val capH = measureCaptionHeight(photo.caption, imgW.toInt(), fontPair, fonts)
        val leadH = if (hasLead) estimateStackHeight(page.leadElements, CONTENT_W, page.bodyFontSizePx, fontPair, fonts, palette.isDark, page.openingPresentation, false) else 0
        val trailH = if (hasTrail) estimateStackHeight(page.trailingElements, CONTENT_W, page.bodyFontSizePx, fontPair, fonts, palette.isDark, page.openingPresentation, false) else 0
        val totalGaps = (if (hasLead) gap else 0) + (if (hasTrail) gap else 0)
        val photoBelow = page.imagePlacement == ImagePlacement.BELOW_TEXT

        val rawPhotoH = zoneH - leadH - trailH - capH - totalGaps
        val maxNaturalH = if (photo.orientation == PhotoOrientation.LANDSCAPE && hasLead || hasTrail) 720 else zoneH - capH
        val photoH = rawPhotoH.coerceIn(340, max(340, maxNaturalH))
        val usedTotal = leadH + trailH + photoH + capH + totalGaps
        var y = zoneTop + ((zoneH - usedTotal) / 2f).coerceAtLeast(0f)

        if (photoBelow && hasTrail) {
            y = drawElementStack(canvas, page.trailingElements, PAD_X.toFloat(), y, CONTENT_W, trailH + 16, palette, fontPair, fonts, page.openingPresentation, false, page.bodyFontSizePx)
            y += gap
            drawImageFramed(canvas, bitmaps[photo.path], imgX, y, imgW, photoH.toFloat(), style, palette, crop)
            if (photo.caption.isNotBlank()) drawCaption(canvas, photo.caption, imgX, y + photoH + 8f, imgW, fontPair, fonts, palette)
            return
        }

        if (hasLead) {
            y = drawElementStack(canvas, page.leadElements, PAD_X.toFloat(), y, CONTENT_W, leadH + 16, palette, fontPair, fonts, page.openingPresentation, false, page.bodyFontSizePx)
            y += gap
        }
        drawImageFramed(canvas, bitmaps[photo.path], imgX, y, imgW, photoH.toFloat(), style, palette, crop)
        y += photoH
        if (photo.caption.isNotBlank()) {
            y += drawCaption(canvas, photo.caption, imgX, y + 8f, imgW, fontPair, fonts, palette) + 8f
        }
        if (hasTrail) {
            y += gap
            drawElementStack(canvas, page.trailingElements, PAD_X.toFloat(), y, CONTENT_W, (zoneTop + zoneH - y).toInt().coerceAtLeast(100), palette, fontPair, fonts, page.openingPresentation, false, page.bodyFontSizePx)
        }
    }

    private fun drawTextWrapPage(
        canvas: Canvas,
        photo: AnalyzedPhoto,
        items: List<ContentElement>,
        photoOnLeft: Boolean,
        style: EditorialStylePreset,
        palette: EditorialPalette,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts,
        zoneTop: Float,
        zoneH: Int,
        bitmaps: Map<String, Bitmap>,
        crop: PhotoCropSpec
    ) {
        val imgW = (CONTENT_W * 0.46f)
        val imgH = minOf(520f, zoneH * 0.52f)
        val imgX = if (photoOnLeft) PAD_X.toFloat() else (W - PAD_X - imgW)
        drawImageFramed(canvas, bitmaps[photo.path], imgX, zoneTop, imgW, imgH, style, palette, crop)
        val capH = if (photo.caption.isNotBlank()) {
            drawCaption(canvas, photo.caption, imgX, zoneTop + imgH + 8f, imgW, fontPair, fonts, palette) + 12f
        } else 0f

        val wrapHeight = imgH + capH + 16f
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.bodyTypeface(fontPair)
            textSize = 27f
            color = palette.inkArgb.toInt()
        }
        val combined = buildCombinedSpannable(items, palette.isDark, indentParagraphs = false)
        val wrapLines = ((wrapHeight / (27f * 1.38f)).roundToInt()).coerceIn(6, 16)
        val marginPx = (imgW + 26f).toInt()
        if (photoOnLeft) {
            combined.setSpan(
                object : LeadingMarginSpan.LeadingMarginSpan2 {
                    override fun getLeadingMargin(first: Boolean): Int = if (first) marginPx else 0
                    override fun getLeadingMarginLineCount(): Int = wrapLines
                    override fun drawLeadingMargin(
                        c: Canvas?, p: Paint?, x: Int, dir: Int, top: Int, baseline: Int, bottom: Int,
                        text: CharSequence?, start: Int, end: Int, first: Boolean, l: Layout?
                    ) {}
                },
                0, combined.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            val layout = EditorialTextHelper.buildStaticLayout(combined, bodyPaint, CONTENT_W, justify = true, lineSpacingExtra = 9f)
            canvas.save(); canvas.translate(PAD_X.toFloat(), zoneTop); layout.draw(canvas); canvas.restore()
        } else {
            // Mirror clean side column + full-width continuation below photo
            val besideW = CONTENT_W - marginPx
            val lFull = EditorialTextHelper.buildStaticLayout(combined, bodyPaint, besideW, justify = true, lineSpacingExtra = 9f)
            val besideBottom = lFull.height.coerceAtMost(wrapHeight.toInt())
            canvas.save()
            canvas.clipRect(PAD_X.toFloat(), zoneTop, PAD_X + besideW.toFloat(), zoneTop + besideBottom)
            canvas.translate(PAD_X.toFloat(), zoneTop)
            lFull.draw(canvas)
            canvas.restore()

            var lastLine = 0
            for (li in 0 until lFull.lineCount) {
                if (lFull.getLineBottom(li) <= besideBottom) lastLine = li else break
            }
            val splitPos = lFull.getLineEnd(lastLine).coerceIn(0, combined.length)
            if (splitPos < combined.length) {
                val rest = combined.subSequence(splitPos, combined.length)
                val lRest = EditorialTextHelper.buildStaticLayout(rest, bodyPaint, CONTENT_W, justify = true, lineSpacingExtra = 9f)
                canvas.save(); canvas.translate(PAD_X.toFloat(), zoneTop + wrapHeight); lRest.draw(canvas); canvas.restore()
            }
        }
    }

    private fun drawSplitPhotoText(
        canvas: Canvas,
        page: MagazinePageSpec,
        style: EditorialStylePreset,
        palette: EditorialPalette,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts,
        zoneTop: Float,
        zoneH: Int,
        bitmaps: Map<String, Bitmap>
    ) {
        val photo = page.photos.firstOrNull() ?: return
        val colW = (CONTENT_WIDTH_F - SPLIT_GUTTER) / 2f
        val photoX = if (page.photoOnLeft) PAD_X.toFloat() else PAD_X + colW + SPLIT_GUTTER
        val textX = if (page.photoOnLeft) PAD_X + colW + SPLIT_GUTTER else PAD_X.toFloat()
        val capH = measureCaptionHeight(photo.caption, colW.toInt(), fontPair, fonts)
        val imgH = (zoneH - capH).toFloat().coerceAtLeast(360f)
        val crop = page.photoCrops[photo.path] ?: PhotoCropSpec()

        drawImageFramed(canvas, bitmaps[photo.path], photoX, zoneTop, colW, imgH, style, palette, crop)
        if (photo.caption.isNotBlank()) {
            drawCaption(canvas, photo.caption, photoX, zoneTop + imgH + 8f, colW, fontPair, fonts, palette)
        }

        val items = page.leadElements + page.trailingElements
        val estH = estimateStackHeight(items, colW.toInt(), page.bodyFontSizePx, fontPair, fonts, palette.isDark, page.openingPresentation, false)
        val startY = zoneTop + ((zoneH - estH) / 2f).coerceAtLeast(24f)
        val accentP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accentArgb.toInt(); strokeWidth = 2.5f }
        canvas.drawLine(textX, startY - 18f, textX + 76f, startY - 18f, accentP)
        val endY = drawElementStack(canvas, items, textX, startY, colW.toInt(), zoneH - 48, palette, fontPair, fonts, page.openingPresentation, false, page.bodyFontSizePx)
        canvas.drawLine(textX, endY + 16f, textX + 76f, endY + 16f, accentP)
    }

    private fun drawCollagePage(
        canvas: Canvas,
        page: MagazinePageSpec,
        style: EditorialStylePreset,
        palette: EditorialPalette,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts,
        zoneTop: Float,
        zoneH: Int,
        bitmaps: Map<String, Bitmap>
    ) {
        val photos = page.photos
        if (photos.isEmpty()) return
        val hasTrail = page.trailingElements.isNotEmpty()
        val gap = 22
        val trailH = if (hasTrail) estimateStackHeight(page.trailingElements, CONTENT_W, page.bodyFontSizePx, fontPair, fonts, palette.isDark, page.openingPresentation, false).coerceAtMost((zoneH * 0.25f).toInt()) else 0
        val photoZoneH = (zoneH - trailH - (if (hasTrail) gap else 0)).coerceAtLeast(480)
        val halfW = (CONTENT_W - PHOTO_GUTTER) / 2f

        when (photos.size) {
            1 -> {
                val p = photos[0]
                drawImageFramed(canvas, bitmaps[p.path], PAD_X.toFloat(), zoneTop, CONTENT_W.toFloat(), photoZoneH.toFloat(), style, palette, page.photoCrops[p.path] ?: PhotoCropSpec())
            }
            2 -> {
                val bothPortrait = photos[0].orientation != PhotoOrientation.LANDSCAPE && photos[1].orientation != PhotoOrientation.LANDSCAPE
                if (bothPortrait) {
                    val capH = max(measureCaptionHeight(photos[0].caption, halfW.toInt(), fontPair, fonts), measureCaptionHeight(photos[1].caption, halfW.toInt(), fontPair, fonts))
                    val imgH = (photoZoneH - capH).toFloat()
                    drawImageFramed(canvas, bitmaps[photos[0].path], PAD_X.toFloat(), zoneTop, halfW, imgH, style, palette, page.photoCrops[photos[0].path] ?: PhotoCropSpec())
                    drawImageFramed(canvas, bitmaps[photos[1].path], PAD_X + halfW + PHOTO_GUTTER, zoneTop, halfW, imgH, style, palette, page.photoCrops[photos[1].path] ?: PhotoCropSpec())
                    if (photos[0].caption.isNotBlank()) drawCaption(canvas, photos[0].caption, PAD_X.toFloat(), zoneTop + imgH + 8f, halfW, fontPair, fonts, palette)
                    if (photos[1].caption.isNotBlank()) drawCaption(canvas, photos[1].caption, PAD_X + halfW + PHOTO_GUTTER, zoneTop + imgH + 8f, halfW, fontPair, fonts, palette)
                } else {
                    val c1 = measureCaptionHeight(photos[0].caption, CONTENT_W, fontPair, fonts)
                    val c2 = measureCaptionHeight(photos[1].caption, CONTENT_W, fontPair, fonts)
                    val eachH = (photoZoneH - c1 - c2 - PHOTO_GUTTER) / 2f
                    drawImageFramed(canvas, bitmaps[photos[0].path], PAD_X.toFloat(), zoneTop, CONTENT_W.toFloat(), eachH, style, palette, page.photoCrops[photos[0].path] ?: PhotoCropSpec())
                    if (photos[0].caption.isNotBlank()) drawCaption(canvas, photos[0].caption, PAD_X.toFloat(), zoneTop + eachH + 8f, CONTENT_W.toFloat(), fontPair, fonts, palette)
                    val y2 = zoneTop + eachH + c1 + PHOTO_GUTTER
                    drawImageFramed(canvas, bitmaps[photos[1].path], PAD_X.toFloat(), y2, CONTENT_W.toFloat(), eachH, style, palette, page.photoCrops[photos[1].path] ?: PhotoCropSpec())
                    if (photos[1].caption.isNotBlank()) drawCaption(canvas, photos[1].caption, PAD_X.toFloat(), y2 + eachH + 8f, CONTENT_W.toFloat(), fontPair, fonts, palette)
                }
            }
            3 -> {
                val cTop = measureCaptionHeight(photos[0].caption, CONTENT_W, fontPair, fonts)
                val cBot = max(measureCaptionHeight(photos[1].caption, halfW.toInt(), fontPair, fonts), measureCaptionHeight(photos[2].caption, halfW.toInt(), fontPair, fonts))
                val avail = (photoZoneH - cTop - cBot - PHOTO_GUTTER).toFloat()
                val topH = avail * 0.54f
                val botH = avail - topH
                drawImageFramed(canvas, bitmaps[photos[0].path], PAD_X.toFloat(), zoneTop, CONTENT_W.toFloat(), topH, style, palette, page.photoCrops[photos[0].path] ?: PhotoCropSpec())
                if (photos[0].caption.isNotBlank()) drawCaption(canvas, photos[0].caption, PAD_X.toFloat(), zoneTop + topH + 8f, CONTENT_W.toFloat(), fontPair, fonts, palette)
                val r2 = zoneTop + topH + cTop + PHOTO_GUTTER
                drawImageFramed(canvas, bitmaps[photos[1].path], PAD_X.toFloat(), r2, halfW, botH, style, palette, page.photoCrops[photos[1].path] ?: PhotoCropSpec())
                drawImageFramed(canvas, bitmaps[photos[2].path], PAD_X + halfW + PHOTO_GUTTER, r2, halfW, botH, style, palette, page.photoCrops[photos[2].path] ?: PhotoCropSpec())
                if (photos[1].caption.isNotBlank()) drawCaption(canvas, photos[1].caption, PAD_X.toFloat(), r2 + botH + 8f, halfW, fontPair, fonts, palette)
                if (photos[2].caption.isNotBlank()) drawCaption(canvas, photos[2].caption, PAD_X + halfW + PHOTO_GUTTER, r2 + botH + 8f, halfW, fontPair, fonts, palette)
            }
            else -> {
                val c1 = max(measureCaptionHeight(photos[0].caption, halfW.toInt(), fontPair, fonts), measureCaptionHeight(photos[1].caption, halfW.toInt(), fontPair, fonts))
                val c2 = max(measureCaptionHeight(photos[2].caption, halfW.toInt(), fontPair, fonts), measureCaptionHeight(photos[3].caption, halfW.toInt(), fontPair, fonts))
                val rowH = (photoZoneH - c1 - c2 - PHOTO_GUTTER) / 2f
                drawImageFramed(canvas, bitmaps[photos[0].path], PAD_X.toFloat(), zoneTop, halfW, rowH, style, palette, page.photoCrops[photos[0].path] ?: PhotoCropSpec())
                drawImageFramed(canvas, bitmaps[photos[1].path], PAD_X + halfW + PHOTO_GUTTER, zoneTop, halfW, rowH, style, palette, page.photoCrops[photos[1].path] ?: PhotoCropSpec())
                val r2 = zoneTop + rowH + c1 + PHOTO_GUTTER
                drawImageFramed(canvas, bitmaps[photos[2].path], PAD_X.toFloat(), r2, halfW, rowH, style, palette, page.photoCrops[photos[2].path] ?: PhotoCropSpec())
                drawImageFramed(canvas, bitmaps[photos[3].path], PAD_X + halfW + PHOTO_GUTTER, r2, halfW, rowH, style, palette, page.photoCrops[photos[3].path] ?: PhotoCropSpec())
            }
        }

        if (hasTrail) {
            drawElementStack(canvas, page.trailingElements, PAD_X.toFloat(), zoneTop + photoZoneH + gap, CONTENT_W, trailH + 16, palette, fontPair, fonts, page.openingPresentation, false, page.bodyFontSizePx)
        }
    }

    private fun drawTwoColumnPage(
        canvas: Canvas,
        page: MagazinePageSpec,
        palette: EditorialPalette,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts,
        zoneTop: Float,
        zoneH: Int
    ) {
        val items = page.allTextElements()
        if (items.isEmpty()) return
        val colW = ((CONTENT_W - COL_GUTTER) / 2f).toInt()
        val combined = buildCombinedSpannable(items, palette.isDark, indentParagraphs = true)
        if (combined.isBlank()) return

        var fontSize = page.bodyFontSizePx.coerceIn(EditorialConstants.MIN_READABLE_TWO_COL_PX, 27f)
        val closingReserve = if (page.isClosing) 58 else 0
        val usableH = (zoneH - closingReserve).coerceAtLeast(240)
        var layout: StaticLayout
        var splitLine: Int
        var colH: Int
        while (true) {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = fonts.bodyTypeface(fontPair)
                textSize = fontSize
                color = palette.inkArgb.toInt()
            }
            layout = EditorialTextHelper.buildStaticLayout(combined, paint, colW, justify = true, lineSpacingExtra = fontSize * 0.34f)
            splitLine = findBalancedSplitLine(layout)
            val lH = if (splitLine > 0) layout.getLineBottom(splitLine - 1) else 0
            val rH = if (splitLine < layout.lineCount) layout.height - layout.getLineTop(splitLine) else 0
            colH = max(lH, rH)
            if (colH <= usableH || fontSize <= EditorialConstants.MIN_READABLE_TWO_COL_PX) break
            fontSize -= 1f
        }

        val topY = zoneTop + ((usableH - colH) / 2f).coerceAtLeast(0f)
        val leftX = PAD_X.toFloat()
        val rightX = PAD_X + colW + COL_GUTTER
        val midX = PAD_X + colW + COL_GUTTER / 2f

        if (splitLine > 0) {
            val lBot = layout.getLineBottom(splitLine - 1).toFloat()
            canvas.save()
            canvas.clipRect(leftX - 4f, topY - 2f, leftX + colW + 4f, topY + lBot + 2f)
            canvas.translate(leftX, topY)
            layout.draw(canvas)
            canvas.restore()
        }
        canvas.drawLine(midX, topY + 6f, midX, topY + colH - 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.ruleArgb.toInt(); strokeWidth = 1.5f
        })
        if (splitLine < layout.lineCount) {
            val rOff = layout.getLineTop(splitLine).toFloat()
            val rH = layout.height - rOff
            canvas.save()
            canvas.clipRect(rightX - 4f, topY - 2f, rightX + colW + 4f, topY + rH + 2f)
            canvas.translate(rightX, topY - rOff)
            layout.draw(canvas)
            canvas.restore()
        }
        if (page.isClosing) drawClosingOrnament(canvas, palette, fonts, topY + colH + 34f)
    }

    private fun drawPullQuotePage(
        canvas: Canvas,
        page: MagazinePageSpec,
        palette: EditorialPalette,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts,
        zoneTop: Float,
        zoneH: Int
    ) {
        val quoteText = page.allTextElements().joinToString("\n\n") {
            when (it) {
                is ContentElement.Quote -> it.rawText
                is ContentElement.Paragraph -> it.rawText
                else -> ""
            }
        }.trim()
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.bodyItalicTypeface(fontPair)
            textSize = 38f
            color = palette.inkArgb.toInt()
        }
        val sp = EditorialTextHelper.buildStyledSpannable(quoteText, palette.isDark, 0)
        val layout = EditorialTextHelper.buildStaticLayout(sp, paint, CONTENT_W - 120, Layout.Alignment.ALIGN_CENTER, justify = false, lineSpacingExtra = 16f)
        val cy = zoneTop + (zoneH - layout.height) / 2f
        val markP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.titleTypeface(fontPair); textSize = 140f; color = palette.accentArgb.toInt(); alpha = 70
        }
        canvas.drawText("“", W / 2f - markP.measureText("“") / 2f, cy - 16f, markP)
        canvas.save(); canvas.translate(PAD_X + 60f, cy); layout.draw(canvas); canvas.restore()
        drawClosingOrnament(canvas, palette, fonts, cy + layout.height + 52f)
    }

    private fun drawSingleColumnPage(
        canvas: Canvas,
        page: MagazinePageSpec,
        palette: EditorialPalette,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts,
        zoneTop: Float,
        zoneH: Int,
        isCover: Boolean = false
    ) {
        val items = page.allTextElements()
        if (items.isEmpty()) return
        val closingReserve = if (page.isClosing) 58 else 0
        val usableH = (zoneH - closingReserve).coerceAtLeast(180)
        val maxFont = if (page.isClosing && items.sumOf { elCharLen(it) } < 260) 38f else page.bodyFontSizePx.coerceIn(25f, 32f)
        val estH = estimateStackHeight(items, CONTENT_W, maxFont, fontPair, fonts, palette.isDark, page.openingPresentation, isCover)
        val startY = if (estH < usableH * 0.85f) zoneTop + (usableH - estH) / 2f else zoneTop
        if (!isCover && estH < usableH * 0.62f) {
            drawClosingOrnament(canvas, palette, fonts, startY - 34f)
        }
        val endY = drawElementStack(
            canvas, items, PAD_X.toFloat(), startY, CONTENT_W, usableH,
            palette, fontPair, fonts, page.openingPresentation, isCover, maxFont
        )
        if (page.isClosing) {
            drawClosingOrnament(canvas, palette, fonts, (endY + 34f).coerceAtMost(FOOTER_Y - 24f))
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Element Stack & Drawing Primitives
    // ─────────────────────────────────────────────────────────────────────────

    private fun drawElementStack(
        canvas: Canvas,
        items: List<ContentElement>,
        x: Float,
        startY: Float,
        width: Int,
        maxH: Int,
        palette: EditorialPalette,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts,
        openingStyle: OpeningPresentation,
        isCoverOpening: Boolean,
        maxFont: Float
    ): Float {
        var fontSize = maxFont
        while (fontSize > EditorialConstants.MIN_READABLE_BODY_PX) {
            val h = estimateStackHeight(items, width, fontSize, fontPair, fonts, palette.isDark, openingStyle, isCoverOpening)
            if (h <= maxH) break
            fontSize -= 1.5f
        }
        var y = startY
        val accent = palette.accentArgb.toInt()
        val ink = palette.inkArgb.toInt()
        val rule = palette.ruleArgb.toInt()
        val quoteBg = palette.quoteBgArgb.toInt()
        var openingStyled = false

        items.forEachIndexed { idx, el ->
            when (el) {
                is ContentElement.Divider -> {
                    drawClosingOrnament(canvas, palette, fonts, y + 18f)
                    y += 38f
                }
                is ContentElement.Heading -> {
                    if (idx > 0) y += 14f
                    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = fonts.titleTypeface(fontPair)
                        textSize = fontSize + if (el.level == 1) 8f else 5f
                        color = ink
                    }
                    val sp = EditorialTextHelper.buildStyledSpannable(el.rawText, palette.isDark, 0)
                    val layout = EditorialTextHelper.buildStaticLayout(sp, paint, width, justify = false, lineSpacingExtra = 6f)
                    canvas.save(); canvas.translate(x, y); layout.draw(canvas); canvas.restore()
                    y += layout.height + 14f
                }
                is ContentElement.Quote -> {
                    y += 8f
                    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = fonts.bodyItalicTypeface(fontPair)
                        textSize = fontSize + 1f
                        color = ink
                    }
                    val sp = EditorialTextHelper.buildStyledSpannable(el.rawText, palette.isDark, 0)
                    val layout = EditorialTextHelper.buildStaticLayout(sp, paint, (width - 60).coerceAtLeast(60), justify = false, lineSpacingExtra = fontSize * 0.34f)
                    val box = RectF(x, y, x + width, y + layout.height + 44f)
                    canvas.drawRoundRect(box, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = quoteBg })
                    canvas.drawRoundRect(RectF(box.left, box.top, box.left + 7f, box.bottom), 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
                    canvas.save(); canvas.translate(x + 34f, y + 22f); layout.draw(canvas); canvas.restore()
                    y += layout.height + 58f
                }
                is ContentElement.Bullet -> {
                    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = fonts.bodyTypeface(fontPair)
                        textSize = fontSize
                        color = ink
                    }
                    val sp = EditorialTextHelper.buildStyledSpannable(el.rawText, palette.isDark, 0)
                    val layout = EditorialTextHelper.buildStaticLayout(sp, paint, (width - 32).coerceAtLeast(60), justify = true, lineSpacingExtra = fontSize * 0.34f)
                    canvas.drawCircle(x + 10f, y + 17f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
                    canvas.save(); canvas.translate(x + 28f, y); layout.draw(canvas); canvas.restore()
                    y += layout.height + 14f
                }
                is ContentElement.Paragraph -> {
                    val isOpeningNow = isCoverOpening && !openingStyled && el.isOpening && !el.isContinuation
                    if (isOpeningNow) openingStyled = true
                    val trimmed = el.rawText.trimStart()
                    val effectiveSize = if (isOpeningNow && (openingStyle == OpeningPresentation.LEAD_LARGE || openingStyle == OpeningPresentation.MAGAZINE_DECK)) fontSize + 4f else fontSize
                    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = if (isOpeningNow && openingStyle == OpeningPresentation.MAGAZINE_DECK) fonts.bodyItalicTypeface(fontPair) else fonts.bodyTypeface(fontPair)
                        textSize = effectiveSize
                        color = ink
                    }

                    if (isOpeningNow && openingStyle == OpeningPresentation.RULED_INTRO) {
                        canvas.drawLine(x, y, x + width, y, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; strokeWidth = 2f })
                        y += 14f
                    }
                    val useDropCap = isOpeningNow && openingStyle == OpeningPresentation.DROP_CAP &&
                        trimmed.length >= 40 && trimmed.firstOrNull()?.isLetter() == true && !trimmed.startsWith("[mau:")
                    if (useDropCap) {
                        val capPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            typeface = fonts.titleTypeface(fontPair); textSize = effectiveSize * 2.55f; color = accent
                        }
                        val capStr = trimmed.first().uppercaseChar().toString()
                        val capW = (capPaint.measureText(capStr) + 14f).toInt()
                        val rest = EditorialTextHelper.buildStyledSpannable(trimmed.drop(1), palette.isDark, 0)
                        if (rest.isNotEmpty()) {
                            rest.setSpan(
                                object : LeadingMarginSpan.LeadingMarginSpan2 {
                                    override fun getLeadingMargin(first: Boolean): Int = if (first) capW else 0
                                    override fun getLeadingMarginLineCount(): Int = 2
                                    override fun drawLeadingMargin(c: Canvas?, p: Paint?, x: Int, dir: Int, top: Int, baseline: Int, bottom: Int, text: CharSequence?, start: Int, end: Int, first: Boolean, l: Layout?) {}
                                }, 0, rest.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                        }
                        val layout = EditorialTextHelper.buildStaticLayout(rest, paint, width, justify = true, lineSpacingExtra = effectiveSize * 0.34f)
                        canvas.drawText(capStr, x, y + capPaint.textSize * 0.78f, capPaint)
                        canvas.save(); canvas.translate(x, y); layout.draw(canvas); canvas.restore()
                        y += maxOf(layout.height, (capPaint.textSize * 0.9f).toInt()) + 16f
                    } else {
                        val indent = if (el.isContinuation || isOpeningNow) 0 else EditorialTextHelper.FIRST_LINE_INDENT_PX
                        val sp = EditorialTextHelper.buildStyledSpannable(el.rawText, palette.isDark, indent)
                        val layout = EditorialTextHelper.buildStaticLayout(sp, paint, width, justify = true, lineSpacingExtra = effectiveSize * 0.34f)
                        canvas.save(); canvas.translate(x, y); layout.draw(canvas); canvas.restore()
                        y += layout.height + 16f
                    }
                    if (isOpeningNow && openingStyle == OpeningPresentation.RULED_INTRO) {
                        canvas.drawLine(x, y - 4f, x + width, y - 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = rule; strokeWidth = 1.5f })
                        y += 12f
                    }
                }
                is ContentElement.Photo -> Unit
            }
        }
        return y
    }

    private fun estimateStackHeight(
        items: List<ContentElement>,
        width: Int,
        fontSize: Float,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts,
        isDark: Boolean,
        openingStyle: OpeningPresentation,
        isCoverOpening: Boolean
    ): Int {
        val measurer = AndroidTextMeasurer(fonts, isDark)
        var sum = 0
        var usedOpening = false
        items.forEachIndexed { idx, el ->
            val isOp = isCoverOpening && !usedOpening && el is ContentElement.Paragraph && el.isOpening && !el.isContinuation
            if (isOp) usedOpening = true
            sum += measurer.measureElementHeight(
                element = el,
                widthPx = width,
                fontSizePx = if (isOp && (openingStyle == OpeningPresentation.LEAD_LARGE || openingStyle == OpeningPresentation.MAGAZINE_DECK)) fontSize + 4f else fontSize,
                fontPair = fontPair,
                isOpeningDropCap = isOp && openingStyle == OpeningPresentation.DROP_CAP
            )
            if (isOp && openingStyle == OpeningPresentation.RULED_INTRO) sum += 26
            if (el is ContentElement.Heading && idx > 0) sum += 14
        }
        return sum
    }

    private fun drawImageFramed(
        canvas: Canvas,
        bitmap: Bitmap?,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        style: EditorialStylePreset,
        palette: EditorialPalette,
        crop: PhotoCropSpec
    ) {
        val frameStyle = style.imageFrameStyle
        val pad = if (frameStyle == ImageFrameStyle.POLAROID_MAT) 14f else 0f
        val bottomPad = if (frameStyle == ImageFrameStyle.POLAROID_MAT) 26f else 0f
        val outer = RectF(x, y, x + width, y + height)

        if (frameStyle == ImageFrameStyle.POLAROID_MAT) {
            val matP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
            val shadowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x22000000 }
            canvas.drawRoundRect(RectF(outer.left + 4f, outer.top + 6f, outer.right + 4f, outer.bottom + 6f), 6f, 6f, shadowP)
            canvas.drawRoundRect(outer, 6f, 6f, matP)
        }

        val dst = RectF(x + pad, y + pad, x + width - pad, y + height - bottomPad)
        val radius = if (frameStyle == ImageFrameStyle.FULL_BLEED) 0f else style.preferredCornerRadiusPx

        if (bitmap != null) {
            val src = computeFocusedCropRect(bitmap.width, bitmap.height, dst.width(), dst.height(), crop.clamped())
            val clip = Path().apply { addRoundRect(dst, radius, radius, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clip)
            canvas.drawBitmap(bitmap, src, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        } else {
            canvas.drawRoundRect(dst, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.quoteBgArgb.toInt() })
        }

        if (frameStyle == ImageFrameStyle.HAIRLINE_BORDER || frameStyle == ImageFrameStyle.POLAROID_MAT) {
            val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                strokeWidth = 1.5f
                color = palette.ruleArgb.toInt()
            }
            canvas.drawRoundRect(if (frameStyle == ImageFrameStyle.POLAROID_MAT) outer else dst, radius, radius, border)
        }
    }

    private fun drawCaption(
        canvas: Canvas,
        caption: String,
        x: Float,
        y: Float,
        width: Float,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts,
        palette: EditorialPalette
    ): Float {
        if (caption.isBlank()) return 0f
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.bodyItalicTypeface(fontPair)
            textSize = 20f
            color = palette.mutedArgb.toInt()
        }
        val layout = EditorialTextHelper.buildStaticLayout(caption, p, (width - 18f).toInt().coerceAtLeast(40), justify = false, lineSpacingExtra = 4f)
        canvas.drawLine(x + 2f, y + 3f, x + 2f, y + layout.height - 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentArgb.toInt(); strokeWidth = 3f
        })
        canvas.save(); canvas.translate(x + 14f, y); layout.draw(canvas); canvas.restore()
        return layout.height.toFloat()
    }

    private fun measureCaptionHeight(caption: String, width: Int, fontPair: EditorialFontPair, fonts: BundledEditorialFonts): Int {
        if (caption.isBlank()) return 0
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bodyItalicTypeface(fontPair); textSize = 20f }
        return EditorialTextHelper.buildStaticLayout(caption, p, (width - 18).coerceAtLeast(40), justify = false, lineSpacingExtra = 4f).height + 16
    }

    private fun drawClosingOrnament(canvas: Canvas, palette: EditorialPalette, fonts: BundledEditorialFonts, centerY: Float) {
        val cx = W / 2f
        val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.ruleArgb.toInt(); strokeWidth = 1.5f }
        canvas.drawLine(cx - 110f, centerY, cx - 24f, centerY, lp)
        canvas.drawLine(cx + 24f, centerY, cx + 110f, centerY, lp)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.lora; textSize = 20f; color = palette.accentArgb.toInt() }
        canvas.drawText("✦", cx - tp.measureText("✦") / 2f, centerY + 7f, tp)
    }

    internal fun computeFocusedCropRect(
        srcW: Int,
        srcH: Int,
        dstW: Float,
        dstH: Float,
        crop: PhotoCropSpec
    ): Rect {
        val srcRatio = srcW.toFloat() / srcH.toFloat().coerceAtLeast(1f)
        val dstRatio = dstW / dstH.coerceAtLeast(1f)
        val baseW: Float
        val baseH: Float
        if (srcRatio > dstRatio) {
            baseH = srcH.toFloat()
            baseW = baseH * dstRatio
        } else {
            baseW = srcW.toFloat()
            baseH = baseW / dstRatio
        }
        val zoomedW = (baseW / crop.zoom).coerceIn(1f, srcW.toFloat())
        val zoomedH = (baseH / crop.zoom).coerceIn(1f, srcH.toFloat())
        val maxLeft = (srcW - zoomedW).coerceAtLeast(0f)
        val maxTop = (srcH - zoomedH).coerceAtLeast(0f)
        val left = (maxLeft * crop.focusX).roundToInt()
        val top = (maxTop * crop.focusY).roundToInt()
        val right = (left + zoomedW.roundToInt()).coerceIn(left + 1, srcW)
        val bottom = (top + zoomedH.roundToInt()).coerceIn(top + 1, srcH)
        return Rect(left, top, right, bottom)
    }

    private fun buildCombinedSpannable(items: List<ContentElement>, isDark: Boolean, indentParagraphs: Boolean): android.text.SpannableStringBuilder {
        val sb = android.text.SpannableStringBuilder()
        items.forEachIndexed { idx, el ->
            if (el is ContentElement.Divider) {
                if (sb.isNotEmpty()) sb.append("\n\n✦\n\n")
                return@forEachIndexed
            }
            if (idx > 0 && sb.isNotEmpty()) sb.append("\n\n")
            val sp = when (el) {
                is ContentElement.Heading -> EditorialTextHelper.buildStyledSpannable("**${el.rawText}**", isDark, 0)
                is ContentElement.Quote -> EditorialTextHelper.buildStyledSpannable("*“${el.rawText}”*", isDark, 0)
                is ContentElement.Bullet -> EditorialTextHelper.buildStyledSpannable("• ${el.rawText}", isDark, 0)
                is ContentElement.Paragraph -> EditorialTextHelper.buildStyledSpannable(el.rawText, isDark, if (indentParagraphs && !el.isContinuation) EditorialTextHelper.FIRST_LINE_INDENT_PX else 0)
                else -> android.text.SpannableStringBuilder()
            }
            sb.append(sp)
        }
        return sb
    }

    private fun findBalancedSplitLine(layout: StaticLayout): Int {
        val n = layout.lineCount
        if (n <= 1) return n
        var best = n / 2
        var bestDiff = Float.MAX_VALUE
        for (i in 1 until n) {
            val lH = layout.getLineBottom(i - 1).toFloat()
            val rH = layout.height - layout.getLineTop(i).toFloat()
            val diff = abs(lH - rH)
            if (diff < bestDiff) { bestDiff = diff; best = i }
        }
        return best.coerceIn(1, n)
    }

    private fun buildMetaLine(article: AnalyzedArticle): String = buildString {
        append(article.dateFormattedFull)
        article.timeText?.let { append("  •  $it") }
        article.categoryName?.let { append("  •  $it") }
    }

    private fun formatPageNumber(page: Int, total: Int, style: PageNumberStyle): String = when (style) {
        PageNumberStyle.SLASH -> "$page / $total"
        PageNumberStyle.PAGE_PREFIX -> "Trang $page / $total"
        PageNumberStyle.ROMAN_DASH -> "— ${toRoman(page)} —"
        PageNumberStyle.CIRCLE_BADGE -> "$page"
        PageNumberStyle.EDITORIAL_FOLIO -> "${page.toString().padStart(2, '0')} / ${total.toString().padStart(2, '0')}"
    }

    private fun toRoman(n: Int): String {
        val pairs = listOf(100 to "C", 90 to "XC", 50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")
        var rem = n.coerceAtLeast(1)
        return buildString {
            for ((v, s) in pairs) {
                while (rem >= v) { append(s); rem -= v }
            }
        }
    }

    private fun elCharLen(el: ContentElement): Int = when (el) {
        is ContentElement.Heading -> el.rawText.length
        is ContentElement.Paragraph -> el.rawText.length
        is ContentElement.Quote -> el.rawText.length
        is ContentElement.Bullet -> el.rawText.length
        else -> 0
    }

    private fun decodeSampled(path: String, maxEdge: Int): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, opts)
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
            var sample = 1
            while (max(opts.outWidth, opts.outHeight) / (sample * 2) >= maxEdge) sample *= 2
            val bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
            val longest = max(bmp.width, bmp.height)
            if (longest > maxEdge) {
                val scale = maxEdge.toFloat() / longest
                val scaled = Bitmap.createScaledBitmap(bmp, (bmp.width * scale).roundToInt().coerceAtLeast(1), (bmp.height * scale).roundToInt().coerceAtLeast(1), true)
                if (scaled != bmp) bmp.recycle()
                scaled
            } else bmp
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private const val CONTENT_WIDTH_F = CONTENT_W.toFloat()
}
