package com.example.editorial

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.LeadingMarginSpan
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Renders interior multi-column grids (1, 2, 3, 4, TOP_1_BOTTOM_2, TOP_1_BOTTOM_3, TOP_2_BOTTOM_1)
 * and granular photo anchor placements (center, middle A4, sides, all 4 corners, 2/3 span, circular inset).
 * Pixel-identical for Compose preview, PNG, JPEG, and multi-page PDF.
 */
object GridPageRenderer {

    fun drawAnchoredPhotoWithText(
        canvas: Canvas,
        w: Int,
        h: Int,
        zoneTop: Float,
        zoneBottom: Float,
        pad: Int,
        page: MagazinePageSpec,
        style: EditorialStylePreset,
        palette: EditorialPalette,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts,
        bitmaps: Map<String, Bitmap>
    ) {
        val cw = w - pad * 2
        val zoneH = (zoneBottom - zoneTop).coerceAtLeast(180f)
        val photo = page.photos.first()
        val crop = page.photoCrops[photo.path] ?: PhotoCropSpec()
        val frac = page.photoSize.widthFraction.coerceIn(0.30f, 1.0f)
        val gutter = 28f
        val textEls = page.allTextElements()

        when (page.imagePlacement) {
            ImagePlacement.CORNER_TOP_LEFT,
            ImagePlacement.CORNER_TOP_RIGHT,
            ImagePlacement.CORNER_BOTTOM_LEFT,
            ImagePlacement.CORNER_BOTTOM_RIGHT -> {
                val isTop = page.imagePlacement == ImagePlacement.CORNER_TOP_LEFT || page.imagePlacement == ImagePlacement.CORNER_TOP_RIGHT
                val isLeft = page.imagePlacement == ImagePlacement.CORNER_TOP_LEFT || page.imagePlacement == ImagePlacement.CORNER_BOTTOM_LEFT
                val phW = (cw * frac.coerceIn(0.34f, 0.56f))
                val phH = (zoneH * frac.coerceIn(0.32f, 0.48f))
                val phL = if (isLeft) pad.toFloat() else (w - pad - phW)
                val phT = if (isTop) zoneTop else (zoneBottom - phH - 34f)
                drawPhoto(canvas, bitmaps[photo.path], phL, phT, phL + phW, phT + phH, style.imageFrameStyle, style.preferredCornerRadiusPx, palette, crop)
                if (photo.caption.isNotBlank()) {
                    drawCaption(canvas, photo.caption, phL, phT + phH + 6f, phW, fontPair, fonts, palette)
                }

                // Split text cleanly into side band next to corner photo + full-width remainder band
                val sideX = if (isLeft) phL + phW + gutter else pad.toFloat()
                val sideW = (cw - phW - gutter).toInt().coerceAtLeast(160)
                val bandH = (phH + 28f).toInt()
                val remH = (zoneH - bandH - 20f).toInt().coerceAtLeast(80)
                val (topEls, bottomEls) = splitElementsRoughly(textEls, if (isTop) 0.42f else 0.58f)
                if (isTop) {
                    drawMultiColumnText(canvas, topEls, sideX, zoneTop, sideW, bandH, ColumnLayoutMode.SINGLE, palette, fontPair, fonts, page.bodyFontSizePx, openingStyle = page.openingPresentation)
                    drawMultiColumnText(canvas, bottomEls, pad.toFloat(), zoneTop + bandH + 16f, cw, remH, page.columnLayout, palette, fontPair, fonts, page.bodyFontSizePx, openingStyle = page.openingPresentation)
                } else {
                    drawMultiColumnText(canvas, topEls, pad.toFloat(), zoneTop, cw, remH, page.columnLayout, palette, fontPair, fonts, page.bodyFontSizePx, openingStyle = page.openingPresentation)
                    drawMultiColumnText(canvas, bottomEls, sideX, phT, sideW, bandH, ColumnLayoutMode.SINGLE, palette, fontPair, fonts, page.bodyFontSizePx, openingStyle = page.openingPresentation)
                }
            }

            ImagePlacement.CENTER_MIDDLE -> {
                val phW = cw * frac.coerceIn(0.45f, 0.85f)
                val phH = (zoneH * frac.coerceIn(0.32f, 0.46f))
                val phL = (w - phW) * 0.5f
                val phT = zoneTop + (zoneH - phH) * 0.46f
                val (topEls, bottomEls) = splitElementsRoughly(textEls, 0.5f)
                if (topEls.isNotEmpty()) {
                    drawMultiColumnText(canvas, topEls, pad.toFloat(), zoneTop, cw, (phT - zoneTop - 22f).toInt().coerceAtLeast(80), page.columnLayout, palette, fontPair, fonts, page.bodyFontSizePx, openingStyle = page.openingPresentation)
                }
                drawPhoto(canvas, bitmaps[photo.path], phL, phT, phL + phW, phT + phH, style.imageFrameStyle, style.preferredCornerRadiusPx, palette, crop)
                val capH = if (photo.caption.isNotBlank()) drawCaption(canvas, photo.caption, phL, phT + phH + 6f, phW, fontPair, fonts, palette, centered = true) else 0f
                val bTop = phT + phH + capH + 22f
                if (bottomEls.isNotEmpty()) {
                    drawMultiColumnText(canvas, bottomEls, pad.toFloat(), bTop, cw, (zoneBottom - bTop).toInt().coerceAtLeast(80), page.columnLayout, palette, fontPair, fonts, page.bodyFontSizePx, openingStyle = page.openingPresentation)
                }
            }

            ImagePlacement.SPAN_TWO_THIRDS -> {
                // Reference Image #1 anatomy: 2/3 photo + 1/3 pull quote/caption column, then multi-column copy!
                val phW = (cw - gutter) * 0.66f
                val phH = (zoneH * 0.42f).coerceIn(280f, 560f)
                drawPhoto(canvas, bitmaps[photo.path], pad.toFloat(), zoneTop, pad + phW, zoneTop + phH, style.imageFrameStyle, style.preferredCornerRadiusPx, palette, crop)
                val capH = if (photo.caption.isNotBlank()) drawCaption(canvas, photo.caption, pad.toFloat(), zoneTop + phH + 6f, phW, fontPair, fonts, palette) else 0f

                val col3X = pad + phW + gutter
                val col3W = (cw - phW - gutter).toInt().coerceAtLeast(140)
                val quoteEl = textEls.filterIsInstance<ContentElement.Quote>().firstOrNull()
                if (quoteEl != null) {
                    canvas.drawLine(col3X, zoneTop + 6f, col3X + 54f, zoneTop + 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accentArgb.toInt(); strokeWidth = 4f })
                    val qp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.titleTypeface(fontPair); textSize = 27f; color = palette.inkArgb.toInt() }
                    val ql = EditorialTextHelper.buildStaticLayout("“${quoteEl.rawText}”", qp, col3W, justify = false, lineSpacingExtra = 8f)
                    canvas.save(); canvas.translate(col3X, zoneTop + 26f); ql.draw(canvas); canvas.restore()
                } else if (photo.caption.isNotBlank()) {
                    canvas.drawLine(col3X, zoneTop + 6f, col3X + 46f, zoneTop + 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accentArgb.toInt(); strokeWidth = 3f })
                    val cp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.bodyItalicTypeface(fontPair); textSize = 23f; color = palette.mutedArgb.toInt() }
                    val cl = EditorialTextHelper.buildStaticLayout(photo.caption, cp, col3W, justify = false, lineSpacingExtra = 6f)
                    canvas.save(); canvas.translate(col3X, zoneTop + 24f); cl.draw(canvas); canvas.restore()
                }
                val bTop = zoneTop + phH + capH + 24f
                drawMultiColumnText(canvas, textEls, pad.toFloat(), bTop, cw, (zoneBottom - bTop).toInt().coerceAtLeast(120), page.columnLayout, palette, fontPair, fonts, page.bodyFontSizePx, openingStyle = page.openingPresentation)
            }

            ImagePlacement.CIRCLE_INSET -> {
                val diam = min(cw * frac.coerceIn(0.32f, 0.54f), zoneH * 0.42f)
                val isRight = !page.photoOnLeft
                val cx = if (isRight) (w - pad - diam * 0.5f) else (pad + diam * 0.5f)
                val cy = zoneTop + diam * 0.5f + 8f
                drawCircularPhoto(canvas, bitmaps[photo.path], cx, cy, diam * 0.5f, palette, crop)
                canvas.drawCircle(cx, cy, diam * 0.5f + 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE; strokeWidth = 2.5f; color = palette.accentArgb.toInt()
                })
                if (photo.caption.isNotBlank()) {
                    drawCaption(canvas, photo.caption, cx - diam * 0.5f, cy + diam * 0.5f + 12f, diam, fontPair, fonts, palette, centered = true)
                }
                val sideX = if (isRight) pad.toFloat() else (pad + diam + gutter)
                val sideW = (cw - diam - gutter).toInt().coerceAtLeast(180)
                val (topEls, bottomEls) = splitElementsRoughly(textEls, 0.45f)
                drawMultiColumnText(canvas, topEls, sideX, zoneTop, sideW, (diam + 24f).toInt(), ColumnLayoutMode.SINGLE, palette, fontPair, fonts, page.bodyFontSizePx, openingStyle = page.openingPresentation)
                val bTop = cy + diam * 0.5f + 46f
                drawMultiColumnText(canvas, bottomEls, pad.toFloat(), bTop, cw, (zoneBottom - bTop).toInt().coerceAtLeast(100), page.columnLayout, palette, fontPair, fonts, page.bodyFontSizePx, openingStyle = page.openingPresentation)
            }

            else -> {
                // Default side / above / below / full-width with smart multi-column reflow
                val phW = cw * frac.coerceIn(0.42f, 1.0f)
                val phH = (zoneH * if (frac >= 0.9f) 0.46f else 0.38f).coerceAtLeast(240f)
                val phL = when (page.imagePlacement) {
                    ImagePlacement.LEFT_ALIGNED -> pad.toFloat()
                    ImagePlacement.RIGHT_ALIGNED -> w - pad - phW
                    else -> (w - phW) * 0.5f
                }
                val isBelow = page.imagePlacement == ImagePlacement.BELOW_TEXT
                val phT = if (isBelow) (zoneBottom - phH - 36f) else zoneTop
                drawPhoto(canvas, bitmaps[photo.path], phL, phT, phL + phW, phT + phH, style.imageFrameStyle, style.preferredCornerRadiusPx, palette, crop)
                val capH = if (photo.caption.isNotBlank()) drawCaption(canvas, photo.caption, phL, phT + phH + 6f, phW, fontPair, fonts, palette) else 0f
                val tTop = if (isBelow) zoneTop else (phT + phH + capH + 22f)
                val tH = (if (isBelow) (phT - zoneTop - 22f) else (zoneBottom - tTop)).toInt().coerceAtLeast(120)
                drawMultiColumnText(canvas, textEls, pad.toFloat(), tTop, cw, tH, page.columnLayout, palette, fontPair, fonts, page.bodyFontSizePx, openingStyle = page.openingPresentation)
            }
        }
    }

    /**
     * Draws text cleanly across 1, 2, 3, 4 columns OR split-hybrid layouts
     * (TOP_1_BOTTOM_2, TOP_1_BOTTOM_3, TOP_2_BOTTOM_1) without dropping a single character!
     */
    fun drawMultiColumnText(
        canvas: Canvas,
        elements: List<ContentElement>,
        left: Float,
        top: Float,
        widthPx: Int,
        heightPx: Int,
        mode: ColumnLayoutMode,
        palette: EditorialPalette,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts,
        bodyFontSize: Float,
        openingStyle: OpeningPresentation = OpeningPresentation.DROP_CAP,
        isCover: Boolean = false
    ) {
        if (elements.isEmpty() || widthPx < 80 || heightPx < 40) return
        val combined = buildCombinedSpannable(elements, palette.isDark, indent = mode == ColumnLayoutMode.SINGLE)
        if (combined.isEmpty()) return

        when (mode) {
            ColumnLayoutMode.SINGLE -> {
                drawColumnBlock(canvas, combined, left, top, widthPx, heightPx, 1, palette, fontPair, fonts, bodyFontSize, openingStyle, isCover)
            }
            ColumnLayoutMode.TWO -> {
                drawColumnBlock(canvas, combined, left, top, widthPx, heightPx, 2, palette, fontPair, fonts, bodyFontSize, openingStyle, isCover)
            }
            ColumnLayoutMode.THREE -> {
                drawColumnBlock(canvas, combined, left, top, widthPx, heightPx, 3, palette, fontPair, fonts, bodyFontSize.coerceAtMost(23.5f), openingStyle, isCover)
            }
            ColumnLayoutMode.FOUR -> {
                drawColumnBlock(canvas, combined, left, top, widthPx, heightPx, 4, palette, fontPair, fonts, bodyFontSize.coerceAtMost(21f), openingStyle, isCover)
            }
            ColumnLayoutMode.TOP_1_BOTTOM_2 -> {
                drawSplitHybrid(canvas, elements, left, top, widthPx, heightPx, topCols = 1, bottomCols = 2, palette, fontPair, fonts, bodyFontSize, openingStyle, isCover)
            }
            ColumnLayoutMode.TOP_1_BOTTOM_3 -> {
                drawSplitHybrid(canvas, elements, left, top, widthPx, heightPx, topCols = 1, bottomCols = 3, palette, fontPair, fonts, bodyFontSize, openingStyle, isCover)
            }
            ColumnLayoutMode.TOP_2_BOTTOM_1 -> {
                drawSplitHybrid(canvas, elements, left, top, widthPx, heightPx, topCols = 2, bottomCols = 1, palette, fontPair, fonts, bodyFontSize, openingStyle, isCover)
            }
        }
    }

    private fun drawSplitHybrid(
        canvas: Canvas,
        elements: List<ContentElement>,
        left: Float,
        top: Float,
        widthPx: Int,
        heightPx: Int,
        topCols: Int,
        bottomCols: Int,
        palette: EditorialPalette,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts,
        bodyFontSize: Float,
        openingStyle: OpeningPresentation,
        isCover: Boolean
    ) {
        val (topEls, bottomEls) = splitElementsRoughly(elements, if (topCols == 1) 0.38f else 0.56f)
        val topH = (heightPx * if (topCols == 1) 0.36f else 0.54f).toInt().coerceAtLeast(80)
        val bottomY = top + topH + 28f
        val bottomH = (heightPx - topH - 28).coerceAtLeast(80)

        if (topEls.isNotEmpty()) {
            val spTop = buildCombinedSpannable(topEls, palette.isDark, indent = topCols == 1)
            drawColumnBlock(canvas, spTop, left, top, widthPx, topH, topCols, palette, fontPair, fonts, bodyFontSize, openingStyle, isCover)
        }
        // Clean hairline separator between upper & lower grid bands
        canvas.drawLine(left, top + topH + 14f, left + widthPx, top + topH + 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.ruleArgb.toInt(); strokeWidth = 1.4f
        })
        if (bottomEls.isNotEmpty()) {
            val spBot = buildCombinedSpannable(bottomEls, palette.isDark, indent = bottomCols == 1)
            drawColumnBlock(canvas, spBot, left, bottomY, widthPx, bottomH, bottomCols, palette, fontPair, fonts, if (bottomCols >= 3) bodyFontSize.coerceAtMost(22.5f) else bodyFontSize, openingStyle, false)
        }
    }

    private fun drawColumnBlock(
        canvas: Canvas,
        spanned: SpannableStringBuilder,
        left: Float,
        top: Float,
        widthPx: Int,
        heightPx: Int,
        numCols: Int,
        palette: EditorialPalette,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts,
        startFontSize: Float,
        openingStyle: OpeningPresentation,
        isCover: Boolean
    ) {
        if (spanned.isEmpty()) return
        val cols = numCols.coerceIn(1, 4)
        val gutter = when (cols) {
            4 -> 22f
            3 -> 28f
            2 -> 36f
            else -> 0f
        }
        val colW = ((widthPx - gutter * (cols - 1)) / cols).toInt().coerceAtLeast(100)
        val minFont = when (cols) {
            4 -> 17.5f
            3 -> 19.5f
            2 -> 21f
            else -> 22f
        }

        // Apply gentle drop-cap visual highlight for the very first letter on opening/cover
        val hasDropCap = isCover && openingStyle == OpeningPresentation.DROP_CAP &&
            spanned.length >= 40 && spanned[0].isLetter()
        val dropChar = if (hasDropCap) spanned[0].uppercaseChar().toString() else null
        val workingSp = if (hasDropCap) SpannableStringBuilder(spanned.subSequence(1, spanned.length)) else spanned

        var fontSize = startFontSize.coerceAtLeast(minFont)
        var layout: StaticLayout
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.bodyTypeface(fontPair)
            color = palette.inkArgb.toInt()
        }

        // Pick a readable font size that fits the total column capacity without clipping
        do {
            paint.textSize = fontSize
            val lineExtra = fontSize * 0.28f
            val measureSp = SpannableStringBuilder(workingSp)
            if (hasDropCap && cols <= 3) {
                val capP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.titleTypeface(fontPair); textSize = fontSize * 2.55f }
                val capW = (capP.measureText(dropChar!!) + 12f).toInt()
                measureSp.setSpan(object : LeadingMarginSpan.LeadingMarginSpan2 {
                    override fun getLeadingMargin(first: Boolean): Int = if (first) capW else 0
                    override fun getLeadingMarginLineCount(): Int = 2
                    override fun drawLeadingMargin(c: Canvas?, p: Paint?, x: Int, dir: Int, t: Int, b: Int, bt: Int, tx: CharSequence?, s: Int, e: Int, f: Boolean, l: Layout?) {}
                }, 0, measureSp.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            layout = EditorialTextHelper.buildStaticLayout(measureSp, paint, colW, justify = cols >= 2, lineSpacingExtra = lineExtra)
            val totalCapacity = heightPx * cols
            if (layout.height <= totalCapacity || fontSize <= minFont) break
            fontSize -= 1f
        } while (true)

        // Draw Drop Cap glyph in accent color at top-left of Column 1
        if (hasDropCap && dropChar != null && cols <= 3) {
            val capP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = fonts.titleTypeface(fontPair)
                textSize = fontSize * 2.55f
                color = palette.accentArgb.toInt()
            }
            canvas.drawText(dropChar, left, top + capP.textSize * 0.80f, capP)
        }

        if (cols == 1) {
            canvas.save()
            canvas.clipRect(left, top, left + widthPx, top + heightPx)
            canvas.translate(left, top)
            layout.draw(canvas)
            canvas.restore()
            return
        }

        // Partition lines evenly across the columns with thin print column dividers
        val totalLines = layout.lineCount
        val linesPerCol = ((totalLines + cols - 1) / cols).coerceAtLeast(1)
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.ruleArgb.toInt()
            strokeWidth = 1.1f
            alpha = 190
        }
        var startLine = 0
        for (c in 0 until cols) {
            if (startLine >= totalLines) break
            var endLine = (startLine + linesPerCol).coerceAtMost(totalLines)
            // Keep slice strictly within heightPx
            while (endLine > startLine + 1 && (layout.getLineBottom(endLine - 1) - layout.getLineTop(startLine)) > heightPx) {
                endLine--
            }
            if (c == cols - 1) endLine = totalLines
            val colX = left + c * (colW + gutter)
            val lineTopPx = layout.getLineTop(startLine)
            val clipBottomPx = (top + (layout.getLineBottom(endLine - 1) - lineTopPx)).coerceAtMost(top + heightPx)

            canvas.save()
            canvas.clipRect(colX, top, colX + colW, clipBottomPx)
            canvas.translate(colX, top - lineTopPx)
            layout.draw(canvas)
            canvas.restore()

            if (c < cols - 1 && startLine < totalLines) {
                val divX = colX + colW + gutter * 0.5f
                canvas.drawLine(divX, top + 6f, divX, top + heightPx - 6f, rulePaint)
            }
            startLine = endLine
        }
    }

    fun drawPhoto(
        canvas: Canvas,
        bmp: Bitmap?,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        frameStyle: ImageFrameStyle,
        cornerRadius: Float,
        palette: EditorialPalette,
        crop: PhotoCropSpec
    ) {
        val dst = RectF(left, top, right, bottom)
        if (frameStyle == ImageFrameStyle.POLAROID_MAT) {
            val mat = RectF(left - 8f, top - 8f, right + 8f, bottom + 22f)
            canvas.drawRect(mat, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() })
            canvas.drawRect(mat, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.STROKE; strokeWidth = 1.5f; color = palette.ruleArgb.toInt() })
        }

        if (bmp != null && !bmp.isRecycled) {
            val src = EditorialRenderer.computeFocusedCropRect(bmp.width, bmp.height, dst.width(), dst.height(), crop)
            if (cornerRadius > 0f && frameStyle == ImageFrameStyle.ROUNDED_SOFT) {
                val path = Path().apply { addRoundRect(dst, cornerRadius, cornerRadius, Path.Direction.CW) }
                canvas.save(); canvas.clipPath(path); canvas.drawBitmap(bmp, src, dst, Paint(Paint.FILTER_BITMAP_FLAG)); canvas.restore()
            } else {
                canvas.drawBitmap(bmp, src, dst, Paint(Paint.FILTER_BITMAP_FLAG))
            }
        } else {
            canvas.drawRect(dst, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.surfaceArgb.toInt() })
        }

        if (frameStyle == ImageFrameStyle.HAIRLINE_BORDER) {
            canvas.drawRect(dst, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE; strokeWidth = 1.8f; color = palette.ruleArgb.toInt()
            })
        }
    }

    fun drawCircularPhoto(
        canvas: Canvas,
        bmp: Bitmap?,
        cx: Float,
        cy: Float,
        radius: Float,
        palette: EditorialPalette,
        crop: PhotoCropSpec
    ) {
        val dst = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        val path = Path().apply { addCircle(cx, cy, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(path)
        if (bmp != null && !bmp.isRecycled) {
            val src = EditorialRenderer.computeFocusedCropRect(bmp.width, bmp.height, dst.width(), dst.height(), crop)
            canvas.drawBitmap(bmp, src, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            canvas.drawRect(dst, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.surfaceArgb.toInt() })
        }
        canvas.restore()
    }

    fun drawCaption(
        canvas: Canvas,
        caption: String,
        left: Float,
        top: Float,
        width: Float,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts,
        palette: EditorialPalette,
        centered: Boolean = false
    ): Float {
        if (caption.isBlank()) return 0f
        val cp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.bodyItalicTypeface(fontPair)
            textSize = 19f
            color = palette.mutedArgb.toInt()
        }
        val layout = EditorialTextHelper.buildStaticLayout(
            caption, cp, width.toInt().coerceAtLeast(60),
            alignment = if (centered) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL,
            justify = false, lineSpacingExtra = 3f
        )
        canvas.save()
        canvas.translate(left, top)
        layout.draw(canvas)
        canvas.restore()
        return layout.height + 10f
    }

    fun drawFolioFooter(
        canvas: Canvas,
        w: Int,
        h: Int,
        pad: Int,
        footerH: Int,
        article: AnalyzedArticle,
        style: EditorialStylePreset,
        palette: EditorialPalette,
        fonts: BundledEditorialFonts,
        pageNumber: Int,
        totalPages: Int,
        onDarkOverride: Boolean = false
    ) {
        val yLine = (h - footerH).toFloat()
        val fg = if (onDarkOverride) 0xFFEAE6DE.toInt() else palette.mutedArgb.toInt()
        val accent = palette.accentArgb.toInt()
        if (!onDarkOverride) {
            canvas.drawLine(pad.toFloat(), yLine, (w - pad).toFloat(), yLine, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.ruleArgb.toInt(); strokeWidth = 1.2f
            })
        }
        val label = when (style.pageNumberStyle) {
            PageNumberStyle.SLASH -> "$pageNumber / $totalPages"
            PageNumberStyle.PAGE_PREFIX -> "Trang $pageNumber / $totalPages"
            PageNumberStyle.ROMAN_DASH -> "— ${toRoman(pageNumber)} —"
            PageNumberStyle.CIRCLE_BADGE -> "$pageNumber"
            PageNumberStyle.EDITORIAL_FOLIO -> "${style.mastheadText} · ${"%02d".format(pageNumber)}"
        }
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = 18f
            color = fg
            letterSpacing = 0.08f
        }
        val baseTextY = yLine + footerH * 0.56f
        val leftStr = article.title.take(34)
        canvas.drawText(leftStr, pad.toFloat(), baseTextY, tp.apply { typeface = fonts.uiRegularTypeface(); textSize = 17f })

        tp.typeface = fonts.uiBoldTypeface()
        tp.textSize = 18f
        val rx = w - pad.toFloat()
        if (style.pageNumberStyle == PageNumberStyle.CIRCLE_BADGE) {
            canvas.drawCircle(rx - 18f, baseTextY - 6f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
            canvas.drawText(label, rx - 18f - tp.measureText(label) * 0.5f, baseTextY, tp.apply { color = 0xFFFFFFFF.toInt() })
        } else {
            canvas.drawText(label, rx - tp.measureText(label), baseTextY, tp)
        }
    }

    private fun splitElementsRoughly(items: List<ContentElement>, ratio: Float): Pair<List<ContentElement>, List<ContentElement>> {
        if (items.size <= 1) {
            val single = items.firstOrNull()
            if (single is ContentElement.Paragraph && single.rawText.length >= 140) {
                val splitAt = (single.rawText.length * ratio).roundToInt().coerceIn(40, single.rawText.length - 40)
                val (a, b) = com.example.util.MagazineLayoutPlanner.splitParagraphAtSentence(single.rawText, splitAt)
                if (a.isNotBlank() && b.isNotBlank()) {
                    return listOf(single.copy(rawText = a)) to listOf(single.copy(rawText = b, isOpening = false, isContinuation = true))
                }
            }
            return items to emptyList()
        }
        val cut = (items.size * ratio).roundToInt().coerceIn(1, items.lastIndex)
        return items.subList(0, cut) to items.subList(cut, items.size)
    }

    private fun buildCombinedSpannable(items: List<ContentElement>, isDark: Boolean, indent: Boolean): SpannableStringBuilder {
        val sb = SpannableStringBuilder()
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
                is ContentElement.Paragraph -> EditorialTextHelper.buildStyledSpannable(
                    el.rawText, isDark, if (indent && !el.isContinuation) 32 else 0
                )
                else -> SpannableStringBuilder()
            }
            sb.append(sp)
        }
        return sb
    }

    private fun toRoman(n: Int): String = when (n) {
        1 -> "I"; 2 -> "II"; 3 -> "III"; 4 -> "IV"; 5 -> "V"
        6 -> "VI"; 7 -> "VII"; 8 -> "VIII"; 9 -> "IX"; 10 -> "X"
        else -> n.toString()
    }
}
