package com.example.editorial

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlin.math.min

/**
 * Renders all 12 genuinely distinct iconic print-magazine cover architectures.
 * Inspired by Ngõ Lặng (ColorME), Kinfolk, Vogue, Monocle, National Geographic,
 * The New Yorker, New York Times, Cereal, Bon Appétit, i-D, and Indie Zines.
 */
object CoverTemplateRenderer {

    fun drawCover(
        canvas: Canvas,
        w: Int,
        h: Int,
        article: AnalyzedArticle,
        page: MagazinePageSpec,
        totalPages: Int,
        style: EditorialStylePreset,
        palette: EditorialPalette,
        fontPair: EditorialFontPair,
        fonts: BundledEditorialFonts,
        bitmaps: Map<String, Bitmap>
    ) {
        val pad = (w * 0.056f).toInt().coerceAtLeast(52)
        val footerH = (h * 0.062f).toInt().coerceAtLeast(72)
        when (style.coverTemplate) {
            CoverTemplate.BOX_FRAME_SPINE -> drawBoxFrameSpine(canvas, w, h, pad, footerH, article, page, style, palette, fontPair, fonts, bitmaps)
            CoverTemplate.VOGUE_FULLBLEED -> drawVogueFullBleed(canvas, w, h, pad, footerH, article, page, style, palette, fontPair, fonts, bitmaps)
            CoverTemplate.EDITORIAL_ANATOMY_3COL -> drawEditorialAnatomy3Col(canvas, w, h, pad, footerH, article, page, style, palette, fontPair, fonts, bitmaps)
            CoverTemplate.SWISS_MODULAR_POSTER -> drawSwissModularPoster(canvas, w, h, pad, footerH, article, page, style, palette, fontPair, fonts, bitmaps)
            CoverTemplate.NEWSPAPER_BROADSHEET -> drawNewspaperBroadsheet(canvas, w, h, pad, footerH, article, page, style, palette, fontPair, fonts, bitmaps)
            CoverTemplate.SPLIT_DIAGONAL_FEATURE -> drawSplitDiagonalFeature(canvas, w, h, pad, footerH, article, page, style, palette, fontPair, fonts, bitmaps)
            CoverTemplate.NATGEO_FRAME_DARK -> drawNatGeoFrameDark(canvas, w, h, pad, footerH, article, page, style, palette, fontPair, fonts, bitmaps)
            CoverTemplate.CEREAL_GALLERY_MAT -> drawCerealGalleryMat(canvas, w, h, pad, footerH, article, page, style, palette, fontPair, fonts, bitmaps)
            CoverTemplate.LITERARY_CHAPBOOK -> drawLiteraryChapbook(canvas, w, h, pad, footerH, article, page, style, palette, fontPair, fonts, bitmaps)
            CoverTemplate.FOOD_LIFESTYLE_GRID -> drawFoodLifestyleGrid(canvas, w, h, pad, footerH, article, page, style, palette, fontPair, fonts, bitmaps)
            CoverTemplate.TYPO_MONUMENTAL -> drawTypoMonumental(canvas, w, h, pad, footerH, article, page, style, palette, fontPair, fonts, bitmaps)
            CoverTemplate.COLLAGE_SCRAPBOOK -> drawCollageScrapbook(canvas, w, h, pad, footerH, article, page, style, palette, fontPair, fonts, bitmaps)
        }
        GridPageRenderer.drawFolioFooter(
            canvas, w, h, pad, footerH, article, style, palette, fonts, page.pageNumber, totalPages,
            onDarkOverride = style.coverTemplate == CoverTemplate.VOGUE_FULLBLEED && page.photos.isNotEmpty()
        )
    }

    // 1. Kinfolk / Minimalist A4 Box-Frame + Vertical Left Spine Rail (Reference #2!)
    private fun drawBoxFrameSpine(
        canvas: Canvas, w: Int, h: Int, pad: Int, footerH: Int,
        article: AnalyzedArticle, page: MagazinePageSpec, style: EditorialStylePreset,
        palette: EditorialPalette, fontPair: EditorialFontPair, fonts: BundledEditorialFonts,
        bitmaps: Map<String, Bitmap>
    ) {
        val spineW = (w * 0.115f)
        val ink = palette.inkArgb.toInt()
        val muted = palette.mutedArgb.toInt()
        val accent = palette.accentArgb.toInt()
        val hero = page.photos.firstOrNull()

        // Left vertical spine divider rule
        canvas.drawLine(spineW, 0f, spineW, (h - footerH).toFloat(), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.ruleArgb.toInt(); strokeWidth = 2f
        })

        // Rotated vertical issue metadata & section labels along left spine
        val spinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = (w * 0.017f).coerceAtLeast(16f)
            color = ink
            letterSpacing = 0.18f
        }
        val spineMuted = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiRegularTypeface()
            textSize = (w * 0.014f).coerceAtLeast(14f)
            color = muted
            letterSpacing = 0.1f
        }
        canvas.save()
        canvas.rotate(-90f, spineW * 0.5f, h * 0.52f)
        val spineLabel = "${style.mastheadText}  ·  ${article.categoryName?.uppercase() ?: "NHẬT KÝ"}  ·  ${article.dateShort}"
        canvas.drawText(spineLabel, spineW * 0.5f - spinePaint.measureText(spineLabel) * 0.5f, h * 0.52f - 4f, spinePaint)
        canvas.restore()

        canvas.save()
        canvas.rotate(-90f, spineW * 0.5f, h * 0.18f)
        val topTag = "ẤN PHẨM CÁ NHÂN"
        canvas.drawText(topTag, spineW * 0.5f - spineMuted.measureText(topTag) * 0.5f, h * 0.18f + 4f, spineMuted)
        canvas.restore()

        // Photo bleeding off the right side
        val photoLeft = (w * 0.34f)
        val photoBottom = (h * 0.72f)
        if (hero != null) {
            GridPageRenderer.drawPhoto(
                canvas, bitmaps[hero.path], photoLeft, pad * 0.85f, (w - pad * 0.5f), photoBottom,
                ImageFrameStyle.CLEAN_RECT, 0f, palette, page.photoCrops[hero.path] ?: PhotoCropSpec()
            )
            if (hero.caption.isNotBlank()) {
                GridPageRenderer.drawCaption(canvas, hero.caption, photoLeft, photoBottom + 8f, (w - pad * 0.5f) - photoLeft, fontPair, fonts, palette)
            }
        } else {
            val blockP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.surfaceArgb.toInt() }
            canvas.drawRect(photoLeft, pad * 0.85f, (w - pad * 0.5f), photoBottom, blockP)
        }

        // Sharp rectangular bordered white title box overlapping the photo edge (exact Ref #2 cover!)
        val boxL = spineW + w * 0.06f
        val boxT = h * 0.12f
        val boxR = w * 0.62f
        val boxB = h * 0.56f
        canvas.drawRect(boxL, boxT, boxR, boxB, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.backgroundArgb.toInt()
        })
        canvas.drawRect(boxL, boxT, boxR, boxB, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = 5f
            color = ink
        })

        val boxPad = (boxR - boxL) * 0.09f
        val innerW = ((boxR - boxL) - boxPad * 2).toInt().coerceAtLeast(120)
        val mastP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.mastheadTypeface(fontPair)
            textSize = (w * 0.032f).coerceAtLeast(28f)
            color = accent
            letterSpacing = 0.22f
        }
        canvas.drawText(style.mastheadText, boxL + boxPad, boxT + boxPad + mastP.textSize, mastP)
        canvas.drawLine(boxL + boxPad, boxT + boxPad + mastP.textSize + 18f, boxL + boxPad + 64f, boxT + boxPad + mastP.textSize + 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent; strokeWidth = 3f
        })

        val titleLayout = fitTitleLayout(
            title = article.title,
            widthPx = innerW,
            maxHeightPx = ((boxB - boxT) * 0.56f).toInt(),
            startSize = w * 0.062f,
            minSize = 30f,
            typeface = fonts.titleTypeface(fontPair),
            color = ink,
            uppercase = style.titlePresentation == TitlePresentation.UPPERCASE_TRACKED
        )
        canvas.save()
        canvas.translate(boxL + boxPad, boxT + boxPad + mastP.textSize + 40f)
        titleLayout.draw(canvas)
        canvas.restore()

        val metaP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = (w * 0.019f).coerceAtLeast(18f)
            color = muted
            letterSpacing = 0.08f
        }
        canvas.drawText(article.dateShort, boxL + boxPad, boxB - boxPad - 22f, metaP)
        val catLabel = (article.categoryName ?: "KỶ NIỆM").uppercase()
        canvas.drawText("SỐ · $catLabel", boxL + boxPad, boxB - boxPad + 4f, metaP)

        // Bottom content area preserves opening text cleanly!
        val textTop = photoBottom + (if (hero?.caption.isNullOrBlank()) 32f else 56f)
        val textH = (h - footerH - 22f - textTop).toInt().coerceAtLeast(120)
        GridPageRenderer.drawMultiColumnText(
            canvas, page.allTextElements(), spineW + w * 0.04f, textTop,
            (w - pad - (spineW + w * 0.04f)).toInt(), textH,
            page.columnLayout, palette, fontPair, fonts, page.bodyFontSizePx,
            openingStyle = page.openingPresentation, isCover = true
        )
    }

    // 2. Vogue / Elle / Harper's Bazaar Full-Bleed Fashion Cover
    private fun drawVogueFullBleed(
        canvas: Canvas, w: Int, h: Int, pad: Int, footerH: Int,
        article: AnalyzedArticle, page: MagazinePageSpec, style: EditorialStylePreset,
        palette: EditorialPalette, fontPair: EditorialFontPair, fonts: BundledEditorialFonts,
        bitmaps: Map<String, Bitmap>
    ) {
        val hero = page.photos.firstOrNull()
        val hasText = page.allTextElements().isNotEmpty()
        val heroBottom = if (hasText) h * 0.78f else h.toFloat()

        if (hero != null) {
            GridPageRenderer.drawPhoto(
                canvas, bitmaps[hero.path], 0f, 0f, w.toFloat(), heroBottom,
                ImageFrameStyle.FULL_BLEED, 0f, palette, page.photoCrops[hero.path] ?: PhotoCropSpec()
            )
            // Dramatic top and bottom gradients for ultra-crisp magazine masthead
            canvas.drawRect(0f, 0f, w.toFloat(), h * 0.25f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, 0f, h * 0.25f, 0xB8000000.toInt(), 0x00000000, Shader.TileMode.CLAMP)
            })
            canvas.drawRect(0f, heroBottom - h * 0.32f, w.toFloat(), heroBottom, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, heroBottom - h * 0.32f, 0f, heroBottom, 0x00000000, 0xDD08080A.toInt(), Shader.TileMode.CLAMP)
            })
        } else {
            canvas.drawColor(palette.inkArgb.toInt())
        }

        // Monumental Vogue-style masthead spanning full top width
        val mastText = style.mastheadText.uppercase()
        var mastSize = w * 0.165f
        val mastPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.mastheadTypeface(fontPair)
            color = 0xFFFFFFFF.toInt()
            letterSpacing = 0.08f
        }
        while (mastSize > 48f) {
            mastPaint.textSize = mastSize
            if (mastPaint.measureText(mastText) <= w - pad * 1.4f) break
            mastSize -= 6f
        }
        canvas.drawText(mastText, (w - mastPaint.measureText(mastText)) * 0.5f, pad * 0.7f + mastSize * 0.85f, mastPaint)

        // Subtle issue line below masthead
        val issueP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = 20f
            color = 0xFFE8E2D6.toInt()
            letterSpacing = 0.18f
        }
        val issueStr = "${article.categoryName?.uppercase() ?: "PERSONAL JOURNAL"}  •  ${article.dateShort}"
        canvas.drawText(issueStr, (w - issueP.measureText(issueStr)) * 0.5f, pad * 0.7f + mastSize * 0.85f + 32f, issueP)

        // Accent bar + large lower headline sitting on photo
        val titleLayout = fitTitleLayout(
            title = article.title,
            widthPx = (w - pad * 2.2f).toInt(),
            maxHeightPx = (h * 0.19f).toInt(),
            startSize = w * 0.068f,
            minSize = 36f,
            typeface = fonts.titleTypeface(fontPair),
            color = 0xFFFFFFFF.toInt(),
            uppercase = style.titlePresentation == TitlePresentation.UPPERCASE_TRACKED,
            align = Layout.Alignment.ALIGN_CENTER
        )
        val titleY = heroBottom - footerH * 0.55f - titleLayout.height - 28f
        canvas.drawLine(w * 0.5f - 54f, titleY - 18f, w * 0.5f + 54f, titleY - 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentArgb.toInt(); strokeWidth = 4f
        })
        canvas.save()
        canvas.translate((w - titleLayout.width) * 0.5f, titleY)
        titleLayout.draw(canvas)
        canvas.restore()

        val bylineP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.bodyItalicTypeface(fontPair)
            textSize = 23f
            color = 0xFFEBE7DE.toInt()
        }
        val byline = article.dateFormattedFull
        canvas.drawText(byline, (w - bylineP.measureText(byline)) * 0.5f, heroBottom - 26f, bylineP)

        if (hasText) {
            val textTop = heroBottom + 18f
            val textH = (h - footerH - 14f - textTop).toInt().coerceAtLeast(100)
            GridPageRenderer.drawMultiColumnText(
                canvas, page.allTextElements(), pad.toFloat(), textTop, w - pad * 2, textH,
                if (page.columnLayout.maxColumns >= 2) page.columnLayout else ColumnLayoutMode.TWO,
                palette, fontPair, fonts, page.bodyFontSizePx, openingStyle = page.openingPresentation, isCover = true
            )
        }
    }

    // 3. Ngõ Lặng / ColorME 3-Column Editorial Anatomy (EXACT Reference Image #1!)
    private fun drawEditorialAnatomy3Col(
        canvas: Canvas, w: Int, h: Int, pad: Int, footerH: Int,
        article: AnalyzedArticle, page: MagazinePageSpec, style: EditorialStylePreset,
        palette: EditorialPalette, fontPair: EditorialFontPair, fonts: BundledEditorialFonts,
        bitmaps: Map<String, Bitmap>
    ) {
        val ink = palette.inkArgb.toInt()
        val accent = palette.accentArgb.toInt()
        val muted = palette.mutedArgb.toInt()
        val rule = palette.ruleArgb.toInt()
        val cw = w - pad * 2

        // (A) Running header
        val rhP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = 19f
            color = muted
            letterSpacing = 0.22f
        }
        val leftHdr = "${style.mastheadText}  ·  ${article.categoryName?.uppercase() ?: "DU LỊCH & KÝ ỨC"}"
        val rightHdr = article.dateShort
        canvas.drawText(leftHdr, pad.toFloat(), pad * 0.9f, rhP)
        canvas.drawText(rightHdr, w - pad - rhP.measureText(rightHdr), pad * 0.9f, rhP)
        canvas.drawLine(pad.toFloat(), pad * 0.9f + 16f, (w - pad).toFloat(), pad * 0.9f + 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = rule; strokeWidth = 1.6f
        })

        // (B) Huge contrasting display headline
        var curY = pad * 0.9f + 36f
        val titleLayout = fitTitleLayout(
            title = article.title,
            widthPx = cw,
            maxHeightPx = (h * 0.16f).toInt(),
            startSize = w * 0.088f,
            minSize = 44f,
            typeface = fonts.titleTypeface(fontPair),
            color = ink,
            uppercase = style.titlePresentation == TitlePresentation.UPPERCASE_TRACKED
        )
        canvas.save()
        canvas.translate(pad.toFloat(), curY)
        titleLayout.draw(canvas)
        canvas.restore()
        curY += titleLayout.height + 16f

        // (C) Italic Sapo deck pulled from the first sentence (visual preview without removing text!)
        val sapoText = buildSapoPreview(page, article)
        if (sapoText.isNotBlank()) {
            val sapoP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = fonts.bodyItalicTypeface(fontPair)
                textSize = (w * 0.025f).coerceAtLeast(24f)
                color = accent
            }
            val sapoLayout = EditorialTextHelper.buildStaticLayout(sapoText, sapoP, (cw * 0.88f).toInt(), justify = false, lineSpacingExtra = 6f)
            canvas.save()
            canvas.translate(pad.toFloat(), curY)
            sapoLayout.draw(canvas)
            canvas.restore()
            curY += sapoLayout.height + 18f
            canvas.drawLine(pad.toFloat(), curY, pad + 110f, curY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent; strokeWidth = 3f
            })
            curY += 22f
        }

        // (D + F) Signature 2/3 Photo + 1/3 Pull Quote row if photo exists!
        val hero = page.photos.firstOrNull()
        val pullQuote = page.allTextElements().filterIsInstance<ContentElement.Quote>().firstOrNull()
        if (hero != null) {
            val rowH = ((h - footerH - curY) * 0.44f).coerceIn(280f, h * 0.36f)
            val gutter = 28f
            val showQuoteCol = pullQuote != null || cw >= 900
            val photoW = if (showQuoteCol) (cw - gutter) * 0.66f else cw.toFloat()
            GridPageRenderer.drawPhoto(
                canvas, bitmaps[hero.path], pad.toFloat(), curY, pad + photoW, curY + rowH,
                style.imageFrameStyle, style.preferredCornerRadiusPx, palette, page.photoCrops[hero.path] ?: PhotoCropSpec()
            )
            // (E) Crisp caption directly below photo
            val capH = if (hero.caption.isNotBlank()) {
                GridPageRenderer.drawCaption(canvas, hero.caption, pad.toFloat(), curY + rowH + 6f, photoW, fontPair, fonts, palette)
            } else 0f

            // (F) Column 3 Pull Quote / Story Meta block right next to the 2/3 photo!
            if (showQuoteCol) {
                val qx = pad + photoW + gutter
                val qw = (cw - photoW - gutter).toInt().coerceAtLeast(120)
                canvas.drawLine(qx, curY + 8f, qx + 56f, curY + 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accent; strokeWidth = 4f
                })
                val qStr = pullQuote?.rawText ?: "“${article.dateFormattedFull}”"
                val qP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = fonts.titleTypeface(fontPair)
                    textSize = (w * 0.029f).coerceAtLeast(26f)
                    color = if (pullQuote != null) ink else muted
                }
                val qLayout = EditorialTextHelper.buildStaticLayout(
                    if (pullQuote != null) "“${qStr}”" else qStr,
                    qP, qw, justify = false, lineSpacingExtra = 8f
                )
                canvas.save()
                canvas.translate(qx, curY + 28f)
                qLayout.draw(canvas)
                canvas.restore()

                val metaP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = fonts.uiBoldTypeface()
                    textSize = 17f
                    color = muted
                    letterSpacing = 0.08f
                }
                val wordInfo = "${article.wordCount} từ · ${article.photos.size} ảnh"
                canvas.drawText(wordInfo.uppercase(), qx, curY + rowH - 12f, metaP)
            }
            curY += rowH + capH + 22f
        }

        // (J) True 3-column (or user-overridden!) body copy with bold Drop Cap
        val remH = (h - footerH - 18f - curY).toInt().coerceAtLeast(140)
        GridPageRenderer.drawMultiColumnText(
            canvas, page.allTextElements(), pad.toFloat(), curY, cw, remH,
            page.columnLayout, palette, fontPair, fonts, page.bodyFontSizePx,
            openingStyle = page.openingPresentation, isCover = true
        )
    }

    // 4. Swiss Modular Grid / Monocle / Bauhaus Poster Cover
    private fun drawSwissModularPoster(
        canvas: Canvas, w: Int, h: Int, pad: Int, footerH: Int,
        article: AnalyzedArticle, page: MagazinePageSpec, style: EditorialStylePreset,
        palette: EditorialPalette, fontPair: EditorialFontPair, fonts: BundledEditorialFonts,
        bitmaps: Map<String, Bitmap>
    ) {
        val accent = palette.accentArgb.toInt()
        val ink = palette.inkArgb.toInt()
        val rule = palette.ruleArgb.toInt()
        val bandH = h * 0.24f

        // Strong solid color block at top
        canvas.drawRect(0f, 0f, w.toFloat(), bandH, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })

        val mastP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = 24f
            color = 0xFFFFFFFF.toInt()
            letterSpacing = 0.25f
        }
        canvas.drawText(style.mastheadText, pad.toFloat(), pad * 0.85f, mastP)
        val issue = "${article.categoryName?.uppercase() ?: "ISSUE"} / ${article.dateShort}"
        canvas.drawText(issue, w - pad - mastP.measureText(issue), pad * 0.85f, mastP)

        val titleLayout = fitTitleLayout(
            title = article.title,
            widthPx = w - pad * 2,
            maxHeightPx = (bandH - pad * 1.15f).toInt(),
            startSize = w * 0.082f,
            minSize = 38f,
            typeface = fonts.titleTypeface(fontPair),
            color = 0xFFFFFFFF.toInt(),
            uppercase = true
        )
        canvas.save()
        canvas.translate(pad.toFloat(), bandH - 28f - titleLayout.height)
        titleLayout.draw(canvas)
        canvas.restore()

        // Vertical modular grid rule splitting left index column & right photo/body
        val splitX = w * 0.36f
        canvas.drawLine(splitX, bandH, splitX, (h - footerH).toFloat(), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = rule; strokeWidth = 2f
        })

        // Left modular metadata column
        val bigNumP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.titleTypeface(fontPair)
            textSize = w * 0.11f
            color = accent
        }
        val numStr = article.dateShort.take(2).ifBlank { "01" }
        canvas.drawText(numStr, pad.toFloat(), bandH + bigNumP.textSize + 18f, bigNumP)

        val idxP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = 20f
            color = ink
            letterSpacing = 0.06f
        }
        val metaY = bandH + bigNumP.textSize + 64f
        canvas.drawText(article.dateFormattedFull, pad.toFloat(), metaY, idxP.apply { textSize = 18f; typeface = fonts.uiRegularTypeface() })
        canvas.drawLine(pad.toFloat(), metaY + 24f, splitX - 24f, metaY + 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink; strokeWidth = 3f
        })
        val statP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = 18f
            color = palette.mutedArgb.toInt()
        }
        canvas.drawText("${article.wordCount} TỪ", pad.toFloat(), metaY + 58f, statP)
        canvas.drawText("${article.photos.size} ẢNH", pad.toFloat(), metaY + 86f, statP)
        canvas.drawText(article.categoryName?.uppercase() ?: "NHẬT KÝ", pad.toFloat(), metaY + 114f, statP)

        // Right column photo
        val hero = page.photos.firstOrNull()
        var contentTop = bandH + 34f
        val rightX = splitX + 28f
        val rightW = (w - pad - rightX).toInt()
        if (hero != null) {
            val phH = h * 0.34f
            GridPageRenderer.drawPhoto(
                canvas, bitmaps[hero.path], rightX, contentTop, (w - pad).toFloat(), contentTop + phH,
                ImageFrameStyle.CLEAN_RECT, 0f, palette, page.photoCrops[hero.path] ?: PhotoCropSpec()
            )
            val capH = if (hero.caption.isNotBlank()) {
                GridPageRenderer.drawCaption(canvas, hero.caption, rightX, contentTop + phH + 6f, rightW.toFloat(), fontPair, fonts, palette)
            } else 0f
            contentTop += phH + capH + 26f
        }

        // Body text spans cleanly under the grid!
        val bodyH = (h - footerH - 22f - contentTop).toInt().coerceAtLeast(160)
        GridPageRenderer.drawMultiColumnText(
            canvas, page.allTextElements(), rightX, contentTop, rightW, bodyH,
            page.columnLayout.let { if (it.maxColumns > 2) ColumnLayoutMode.TWO else it },
            palette, fontPair, fonts, page.bodyFontSizePx, openingStyle = page.openingPresentation, isCover = true
        )
    }

    // 5. Classic Broadsheet Newspaper Cover (NYT / Financial Times Weekend)
    private fun drawNewspaperBroadsheet(
        canvas: Canvas, w: Int, h: Int, pad: Int, footerH: Int,
        article: AnalyzedArticle, page: MagazinePageSpec, style: EditorialStylePreset,
        palette: EditorialPalette, fontPair: EditorialFontPair, fonts: BundledEditorialFonts,
        bitmaps: Map<String, Bitmap>
    ) {
        val ink = palette.inkArgb.toInt()
        val accent = palette.accentArgb.toInt()
        val rule = palette.ruleArgb.toInt()
        val cw = w - pad * 2

        // Broadsheet nameplate masthead
        val mastP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.mastheadTypeface(fontPair)
            textSize = w * 0.068f
            color = ink
            letterSpacing = 0.14f
        }
        val mastStr = "${style.mastheadText} DAILY"
        var curY = pad * 0.65f + mastP.textSize
        canvas.drawText(mastStr, (w - mastP.measureText(mastStr)) * 0.5f, curY, mastP)

        // Double hairline rule + edition date strip
        curY += 18f
        canvas.drawLine(pad.toFloat(), curY, (w - pad).toFloat(), curY, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; strokeWidth = 4f })
        canvas.drawLine(pad.toFloat(), curY + 7f, (w - pad).toFloat(), curY + 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; strokeWidth = 1.2f })
        curY += 32f
        val barP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = 16f
            color = palette.mutedArgb.toInt()
            letterSpacing = 0.1f
        }
        canvas.drawText(article.dateFormattedFull.uppercase(), pad.toFloat(), curY, barP)
        val ed = "SỐ ĐẶC BIỆT · ${article.categoryName?.uppercase() ?: "NHẬT KÝ"}"
        canvas.drawText(ed, w - pad - barP.measureText(ed), curY, barP)
        curY += 14f
        canvas.drawLine(pad.toFloat(), curY, (w - pad).toFloat(), curY, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = rule; strokeWidth = 1.6f })
        curY += 26f

        // Broadsheet headline
        val titleLayout = fitTitleLayout(
            title = article.title,
            widthPx = cw,
            maxHeightPx = (h * 0.14f).toInt(),
            startSize = w * 0.072f,
            minSize = 36f,
            typeface = fonts.titleTypeface(fontPair),
            color = ink,
            uppercase = false,
            align = Layout.Alignment.ALIGN_CENTER
        )
        canvas.save()
        canvas.translate(pad.toFloat(), curY)
        titleLayout.draw(canvas)
        canvas.restore()
        curY += titleLayout.height + 16f

        // Thin colored divider under headline
        canvas.drawLine(w * 0.5f - 100f, curY, w * 0.5f + 100f, curY, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; strokeWidth = 2.5f })
        curY += 22f

        // Lead photo spanning center width
        val hero = page.photos.firstOrNull()
        if (hero != null) {
            val phH = (h * 0.30f)
            GridPageRenderer.drawPhoto(
                canvas, bitmaps[hero.path], pad.toFloat(), curY, (w - pad).toFloat(), curY + phH,
                ImageFrameStyle.HAIRLINE_BORDER, 0f, palette, page.photoCrops[hero.path] ?: PhotoCropSpec()
            )
            val capH = if (hero.caption.isNotBlank()) {
                GridPageRenderer.drawCaption(canvas, hero.caption, pad.toFloat(), curY + phH + 6f, cw.toFloat(), fontPair, fonts, palette)
            } else 0f
            curY += phH + capH + 22f
        }

        // True 2/3/4 column broadsheet copy!
        val bodyH = (h - footerH - 18f - curY).toInt().coerceAtLeast(180)
        GridPageRenderer.drawMultiColumnText(
            canvas, page.allTextElements(), pad.toFloat(), curY, cw, bodyH,
            page.columnLayout, palette, fontPair, fonts, page.bodyFontSizePx,
            openingStyle = page.openingPresentation, isCover = true
        )
    }

    // 6. Diagonal Split Feature (EXACT Reference #2 bottom-left "Some people give and forgive"!)
    private fun drawSplitDiagonalFeature(
        canvas: Canvas, w: Int, h: Int, pad: Int, footerH: Int,
        article: AnalyzedArticle, page: MagazinePageSpec, style: EditorialStylePreset,
        palette: EditorialPalette, fontPair: EditorialFontPair, fonts: BundledEditorialFonts,
        bitmaps: Map<String, Bitmap>
    ) {
        val ink = palette.inkArgb.toInt()
        val accent = palette.accentArgb.toInt()
        val hero = page.photos.firstOrNull()

        // Tinted pastel diagonal upper band
        val diagPath = Path().apply {
            moveTo(0f, 0f)
            lineTo(w.toFloat(), 0f)
            lineTo(w.toFloat(), h * 0.28f)
            lineTo(0f, h * 0.49f)
            close()
        }
        canvas.drawPath(diagPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.surfaceArgb.toInt() })

        // Right-side diagonal clipped photograph
        if (hero != null) {
            val photoPath = Path().apply {
                moveTo(w * 0.46f, 0f)
                lineTo(w.toFloat(), 0f)
                lineTo(w.toFloat(), h * 0.56f)
                lineTo(w * 0.36f, h * 0.44f)
                close()
            }
            canvas.save()
            canvas.clipPath(photoPath)
            GridPageRenderer.drawPhoto(
                canvas, bitmaps[hero.path], w * 0.34f, 0f, w.toFloat(), h * 0.58f,
                ImageFrameStyle.FULL_BLEED, 0f, palette, page.photoCrops[hero.path] ?: PhotoCropSpec()
            )
            canvas.restore()
            canvas.drawLine(w * 0.46f, 0f, w * 0.36f, h * 0.44f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent; strokeWidth = 4f
            })
        }

        // Masthead & headline anchored on upper-left pastel triangle
        val mastP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = 22f
            color = accent
            letterSpacing = 0.2f
        }
        canvas.drawText(style.mastheadText, pad.toFloat(), pad * 0.9f, mastP)

        val titleLayout = fitTitleLayout(
            title = article.title,
            widthPx = (w * 0.46f).toInt(),
            maxHeightPx = (h * 0.30f).toInt(),
            startSize = w * 0.068f,
            minSize = 34f,
            typeface = fonts.titleTypeface(fontPair),
            color = ink,
            uppercase = false
        )
        canvas.save()
        canvas.translate(pad.toFloat(), h * 0.13f)
        titleLayout.draw(canvas)
        canvas.restore()

        val metaP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.bodyItalicTypeface(fontPair)
            textSize = 22f
            color = palette.mutedArgb.toInt()
        }
        canvas.drawText(article.dateFormattedFull, pad.toFloat(), h * 0.44f, metaP)

        if (hero != null && hero.caption.isNotBlank()) {
            GridPageRenderer.drawCaption(canvas, hero.caption, w * 0.40f, h * 0.56f + 6f, w * 0.54f, fontPair, fonts, palette)
        }

        // Body text in crisp columns below diagonal split
        val textTop = h * 0.61f
        val textH = (h - footerH - 18f - textTop).toInt().coerceAtLeast(160)
        GridPageRenderer.drawMultiColumnText(
            canvas, page.allTextElements(), pad.toFloat(), textTop, w - pad * 2, textH,
            page.columnLayout, palette, fontPair, fonts, page.bodyFontSizePx,
            openingStyle = page.openingPresentation, isCover = true
        )
    }

    // 7. National Geographic / Magnum Signature Framed Darkroom Cover
    private fun drawNatGeoFrameDark(
        canvas: Canvas, w: Int, h: Int, pad: Int, footerH: Int,
        article: AnalyzedArticle, page: MagazinePageSpec, style: EditorialStylePreset,
        palette: EditorialPalette, fontPair: EditorialFontPair, fonts: BundledEditorialFonts,
        bitmaps: Map<String, Bitmap>
    ) {
        val accent = palette.accentArgb.toInt()
        val ink = palette.inkArgb.toInt()
        val frameT = (w * 0.026f).coerceAtLeast(22f)

        // Iconic solid outer frame border (NatGeo yellow / antique gold!)
        canvas.drawRect(frameT, frameT, w - frameT, h - frameT, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = frameT * 0.72f
            color = accent
        })

        val innerL = frameT * 2.2f
        val innerR = w - frameT * 2.2f
        val innerW = (innerR - innerL).toInt()

        // Masthead
        val mastP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.mastheadTypeface(fontPair)
            textSize = 26f
            color = accent
            letterSpacing = 0.24f
        }
        canvas.drawText(style.mastheadText, innerL, frameT * 3.1f, mastP)
        val cat = (article.categoryName ?: "DOCUMENTARY").uppercase()
        canvas.drawText(cat, innerR - mastP.measureText(cat), frameT * 3.1f, mastP.apply { textSize = 18f; color = ink })

        // Dramatic centered photograph
        val hero = page.photos.firstOrNull()
        var curY = frameT * 3.6f
        if (hero != null) {
            val phH = h * 0.44f
            GridPageRenderer.drawPhoto(
                canvas, bitmaps[hero.path], innerL, curY, innerR, curY + phH,
                ImageFrameStyle.CLEAN_RECT, 0f, palette, page.photoCrops[hero.path] ?: PhotoCropSpec()
            )
            curY += phH + 14f
            if (hero.caption.isNotBlank()) {
                curY += GridPageRenderer.drawCaption(canvas, hero.caption, innerL, curY, innerW.toFloat(), fontPair, fonts, palette) + 8f
            }
        }

        // Bold display title & subtitle below photo
        val titleLayout = fitTitleLayout(
            title = article.title,
            widthPx = innerW,
            maxHeightPx = (h * 0.16f).toInt(),
            startSize = w * 0.068f,
            minSize = 34f,
            typeface = fonts.titleTypeface(fontPair),
            color = ink,
            uppercase = style.titlePresentation == TitlePresentation.UPPERCASE_TRACKED,
            align = Layout.Alignment.ALIGN_CENTER
        )
        canvas.save()
        canvas.translate(innerL, curY + 6f)
        titleLayout.draw(canvas)
        canvas.restore()
        curY += titleLayout.height + 26f

        val textH = (h - footerH - frameT * 1.4f - curY).toInt().coerceAtLeast(120)
        GridPageRenderer.drawMultiColumnText(
            canvas, page.allTextElements(), innerL, curY, innerW, textH,
            page.columnLayout, palette, fontPair, fonts, page.bodyFontSizePx,
            openingStyle = page.openingPresentation, isCover = true
        )
    }

    // 8. Cereal / Aperture Minimalist Museum Mat Cover
    private fun drawCerealGalleryMat(
        canvas: Canvas, w: Int, h: Int, pad: Int, footerH: Int,
        article: AnalyzedArticle, page: MagazinePageSpec, style: EditorialStylePreset,
        palette: EditorialPalette, fontPair: EditorialFontPair, fonts: BundledEditorialFonts,
        bitmaps: Map<String, Bitmap>
    ) {
        val ink = palette.inkArgb.toInt()
        val muted = palette.mutedArgb.toInt()
        val mastP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.mastheadTypeface(fontPair)
            textSize = w * 0.042f
            color = ink
            letterSpacing = 0.42f
        }
        val mast = style.mastheadText.uppercase()
        canvas.drawText(mast, (w - mastP.measureText(mast)) * 0.5f, h * 0.085f, mastP)
        val sub = "${article.categoryName?.uppercase() ?: "VOLUME I"}  ·  ${article.dateShort}"
        val subP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiRegularTypeface()
            textSize = 18f
            color = muted
            letterSpacing = 0.16f
        }
        canvas.drawText(sub, (w - subP.measureText(sub)) * 0.5f, h * 0.085f + 34f, subP)

        // Centered gallery photograph with generous white museum margins
        val hero = page.photos.firstOrNull()
        val matX = w * 0.15f
        val matW = w - matX * 2
        var curY = h * 0.16f
        if (hero != null) {
            val phH = h * 0.46f
            GridPageRenderer.drawPhoto(
                canvas, bitmaps[hero.path], matX, curY, w - matX, curY + phH,
                ImageFrameStyle.HAIRLINE_BORDER, 0f, palette, page.photoCrops[hero.path] ?: PhotoCropSpec()
            )
            curY += phH + 14f
            if (hero.caption.isNotBlank()) {
                curY += GridPageRenderer.drawCaption(canvas, hero.caption, matX, curY, matW, fontPair, fonts, palette, centered = true) + 12f
            }
        }

        // Quiet centered title below framed artwork
        val titleLayout = fitTitleLayout(
            title = article.title,
            widthPx = matW.toInt(),
            maxHeightPx = (h * 0.12f).toInt(),
            startSize = w * 0.056f,
            minSize = 32f,
            typeface = fonts.titleTypeface(fontPair),
            color = ink,
            uppercase = false,
            align = Layout.Alignment.ALIGN_CENTER
        )
        canvas.save()
        canvas.translate(matX, curY + 18f)
        titleLayout.draw(canvas)
        canvas.restore()
        curY += titleLayout.height + 34f

        val textH = (h - footerH - 22f - curY).toInt().coerceAtLeast(100)
        GridPageRenderer.drawMultiColumnText(
            canvas, page.allTextElements(), matX, curY, matW.toInt(), textH,
            page.columnLayout, palette, fontPair, fonts, page.bodyFontSizePx,
            openingStyle = page.openingPresentation, isCover = true
        )
    }

    // 9. Literary Chapbook / The New Yorker Inspired Cover
    private fun drawLiteraryChapbook(
        canvas: Canvas, w: Int, h: Int, pad: Int, footerH: Int,
        article: AnalyzedArticle, page: MagazinePageSpec, style: EditorialStylePreset,
        palette: EditorialPalette, fontPair: EditorialFontPair, fonts: BundledEditorialFonts,
        bitmaps: Map<String, Bitmap>
    ) {
        val accent = palette.accentArgb.toInt()
        val ink = palette.inkArgb.toInt()
        // Tall colored spine bar on the left edge
        canvas.drawRect(0f, 0f, 26f, h.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })

        val left = pad + 26f
        val right = w - pad.toFloat()
        val cw = (right - left).toInt()
        val mastP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.mastheadTypeface(fontPair)
            textSize = 30f
            color = accent
            letterSpacing = 0.24f
        }
        canvas.drawText(style.mastheadText, left, pad * 0.9f, mastP)
        canvas.drawLine(left, pad * 0.9f + 16f, right, pad * 0.9f + 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.ruleArgb.toInt(); strokeWidth = 1.6f
        })

        // Asymmetric header: Title on left + small corner vignette photo on right
        val hero = page.photos.firstOrNull()
        val headerY = pad * 0.9f + 44f
        val titleW = if (hero != null) (cw * 0.62f).toInt() else cw
        val titleLayout = fitTitleLayout(
            title = article.title,
            widthPx = titleW,
            maxHeightPx = (h * 0.24f).toInt(),
            startSize = w * 0.072f,
            minSize = 36f,
            typeface = fonts.titleTypeface(fontPair),
            color = ink,
            uppercase = false
        )
        canvas.save()
        canvas.translate(left, headerY)
        titleLayout.draw(canvas)
        canvas.restore()

        var bodyTop = headerY + titleLayout.height + 34f
        if (hero != null) {
            val vx = left + cw * 0.66f
            val vw = right - vx
            val vh = vw * 1.18f
            GridPageRenderer.drawPhoto(
                canvas, bitmaps[hero.path], vx, headerY, right, headerY + vh,
                ImageFrameStyle.HAIRLINE_BORDER, 0f, palette, page.photoCrops[hero.path] ?: PhotoCropSpec()
            )
            if (hero.caption.isNotBlank()) {
                GridPageRenderer.drawCaption(canvas, hero.caption, vx, headerY + vh + 6f, vw, fontPair, fonts, palette)
            }
            bodyTop = maxOf(bodyTop, headerY + vh + 48f)
        }

        val dateP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.bodyItalicTypeface(fontPair)
            textSize = 22f
            color = palette.mutedArgb.toInt()
        }
        canvas.drawText(article.dateFormattedFull, left, headerY + titleLayout.height + 26f, dateP)
        canvas.drawLine(left, bodyTop - 16f, right, bodyTop - 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.ruleArgb.toInt(); strokeWidth = 1.4f
        })

        val textH = (h - footerH - 22f - bodyTop).toInt().coerceAtLeast(180)
        GridPageRenderer.drawMultiColumnText(
            canvas, page.allTextElements(), left, bodyTop, cw, textH,
            page.columnLayout, palette, fontPair, fonts, page.bodyFontSizePx,
            openingStyle = page.openingPresentation, isCover = true
        )
    }

    // 10. Food & Lifestyle Grid with Circular Hero Inset (Reference #2 middle-right "My food is my l'amour"!)
    private fun drawFoodLifestyleGrid(
        canvas: Canvas, w: Int, h: Int, pad: Int, footerH: Int,
        article: AnalyzedArticle, page: MagazinePageSpec, style: EditorialStylePreset,
        palette: EditorialPalette, fontPair: EditorialFontPair, fonts: BundledEditorialFonts,
        bitmaps: Map<String, Bitmap>
    ) {
        val ink = palette.inkArgb.toInt()
        val accent = palette.accentArgb.toInt()
        val muted = palette.mutedArgb.toInt()
        val cw = w - pad * 2

        val rhP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = 18f
            color = muted
            letterSpacing = 0.2f
        }
        canvas.drawText(style.mastheadText, pad.toFloat(), pad * 0.8f, rhP)
        canvas.drawText(article.dateShort, w - pad - rhP.measureText(article.dateShort), pad * 0.8f, rhP)
        canvas.drawLine(pad.toFloat(), pad * 0.8f + 14f, (w - pad).toFloat(), pad * 0.8f + 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.ruleArgb.toInt(); strokeWidth = 1.5f
        })

        val hero = page.photos.firstOrNull()
        val headerY = pad * 0.8f + 36f
        val leftW = if (hero != null) (cw * 0.54f).toInt() else cw
        val titleLayout = fitTitleLayout(
            title = article.title,
            widthPx = leftW,
            maxHeightPx = (h * 0.22f).toInt(),
            startSize = w * 0.068f,
            minSize = 34f,
            typeface = fonts.titleTypeface(fontPair),
            color = ink,
            uppercase = false
        )
        canvas.save()
        canvas.translate(pad.toFloat(), headerY)
        titleLayout.draw(canvas)
        canvas.restore()

        val sapo = buildSapoPreview(page, article)
        var leftBottom = headerY + titleLayout.height + 24f
        if (sapo.isNotBlank()) {
            val sp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = fonts.bodyItalicTypeface(fontPair)
                textSize = 23f
                color = accent
            }
            val sl = EditorialTextHelper.buildStaticLayout(sapo, sp, leftW, justify = false, lineSpacingExtra = 5f)
            canvas.save()
            canvas.translate(pad.toFloat(), leftBottom)
            sl.draw(canvas)
            canvas.restore()
            leftBottom += sl.height + 20f
        }

        var gridTop = leftBottom + 20f
        if (hero != null) {
            val diam = min(cw * 0.41f, h * 0.28f)
            val cx = w - pad - diam * 0.5f
            val cy = headerY + diam * 0.5f
            GridPageRenderer.drawCircularPhoto(
                canvas, bitmaps[hero.path], cx, cy, diam * 0.5f,
                palette, page.photoCrops[hero.path] ?: PhotoCropSpec()
            )
            // Subtle accent ring
            canvas.drawCircle(cx, cy, diam * 0.5f + 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE; strokeWidth = 2.5f; color = accent
            })
            if (hero.caption.isNotBlank()) {
                GridPageRenderer.drawCaption(canvas, hero.caption, cx - diam * 0.5f, cy + diam * 0.5f + 14f, diam, fontPair, fonts, palette, centered = true)
            }
            gridTop = maxOf(gridTop, cy + diam * 0.5f + 56f)
        }

        canvas.drawLine(pad.toFloat(), gridTop - 16f, (w - pad).toFloat(), gridTop - 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.ruleArgb.toInt(); strokeWidth = 1.4f
        })
        val textH = (h - footerH - 20f - gridTop).toInt().coerceAtLeast(180)
        GridPageRenderer.drawMultiColumnText(
            canvas, page.allTextElements(), pad.toFloat(), gridTop, cw, textH,
            page.columnLayout, palette, fontPair, fonts, page.bodyFontSizePx,
            openingStyle = page.openingPresentation, isCover = true
        )
    }

    // 11. Monumental Typography Poster Cover (i-D / Dazed / Bold Brutalist)
    private fun drawTypoMonumental(
        canvas: Canvas, w: Int, h: Int, pad: Int, footerH: Int,
        article: AnalyzedArticle, page: MagazinePageSpec, style: EditorialStylePreset,
        palette: EditorialPalette, fontPair: EditorialFontPair, fonts: BundledEditorialFonts,
        bitmaps: Map<String, Bitmap>
    ) {
        val ink = palette.inkArgb.toInt()
        val accent = palette.accentArgb.toInt()
        val cw = w - pad * 2

        val mastP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = 22f
            color = accent
            letterSpacing = 0.28f
        }
        canvas.drawText(style.mastheadText, pad.toFloat(), pad * 0.9f, mastP)
        val dt = article.dateShort
        canvas.drawText(dt, w - pad - mastP.measureText(dt), pad * 0.9f, mastP.apply { color = ink })

        val titleLayout = fitTitleLayout(
            title = article.title,
            widthPx = cw,
            maxHeightPx = (h * 0.40f).toInt(),
            startSize = w * 0.135f,
            minSize = 52f,
            typeface = fonts.titleTypeface(fontPair),
            color = ink,
            uppercase = true
        )
        var curY = pad * 0.9f + 42f
        canvas.save()
        canvas.translate(pad.toFloat(), curY)
        titleLayout.draw(canvas)
        canvas.restore()
        curY += titleLayout.height + 24f

        canvas.drawLine(pad.toFloat(), curY, (w - pad).toFloat(), curY, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; strokeWidth = 10f })
        curY += 32f

        val hero = page.photos.firstOrNull()
        val bodyH = (h - footerH - 22f - curY).toInt().coerceAtLeast(180)
        if (hero != null) {
            val phW = cw * 0.38f
            val phH = (bodyH * 0.85f).coerceAtMost(phW * 1.3f)
            val isRight = page.imagePlacement == ImagePlacement.CORNER_BOTTOM_RIGHT || page.imagePlacement == ImagePlacement.RIGHT_ALIGNED
            val phX = if (isRight) (w - pad - phW) else pad.toFloat()
            val txX = if (isRight) pad.toFloat() else (pad + phW + 30f)
            val txW = (cw - phW - 30f).toInt().coerceAtLeast(220)
            GridPageRenderer.drawPhoto(
                canvas, bitmaps[hero.path], phX, curY, phX + phW, curY + phH,
                ImageFrameStyle.CLEAN_RECT, 0f, palette, page.photoCrops[hero.path] ?: PhotoCropSpec()
            )
            if (hero.caption.isNotBlank()) {
                GridPageRenderer.drawCaption(canvas, hero.caption, phX, curY + phH + 6f, phW, fontPair, fonts, palette)
            }
            GridPageRenderer.drawMultiColumnText(
                canvas, page.allTextElements(), txX, curY, txW, bodyH,
                if (page.columnLayout.maxColumns > 2) ColumnLayoutMode.TWO else page.columnLayout,
                palette, fontPair, fonts, page.bodyFontSizePx, openingStyle = page.openingPresentation, isCover = true
            )
        } else {
            GridPageRenderer.drawMultiColumnText(
                canvas, page.allTextElements(), pad.toFloat(), curY, cw, bodyH,
                page.columnLayout, palette, fontPair, fonts, page.bodyFontSizePx,
                openingStyle = page.openingPresentation, isCover = true
            )
        }
    }

    // 12. Indie Zine Collage Scrapbook Cover
    private fun drawCollageScrapbook(
        canvas: Canvas, w: Int, h: Int, pad: Int, footerH: Int,
        article: AnalyzedArticle, page: MagazinePageSpec, style: EditorialStylePreset,
        palette: EditorialPalette, fontPair: EditorialFontPair, fonts: BundledEditorialFonts,
        bitmaps: Map<String, Bitmap>
    ) {
        val accent = palette.accentArgb.toInt()
        val ink = palette.inkArgb.toInt()
        val cw = w - pad * 2
        val topAreaH = h * 0.56f

        val hero = page.photos.firstOrNull()
        if (hero != null) {
            GridPageRenderer.drawPhoto(
                canvas, bitmaps[hero.path], pad.toFloat(), pad * 0.7f, (w - pad).toFloat(), topAreaH,
                ImageFrameStyle.POLAROID_MAT, 4f, palette, page.photoCrops[hero.path] ?: PhotoCropSpec()
            )
        } else {
            canvas.drawRect(pad.toFloat(), pad * 0.7f, (w - pad).toFloat(), topAreaH, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.surfaceArgb.toInt()
            })
        }

        // Overlapping rotated sticker/title card
        val cardL = pad + cw * 0.08f
        val cardR = w - pad - cw * 0.08f
        val cardT = topAreaH - h * 0.14f
        val cardB = topAreaH + h * 0.08f
        canvas.drawRect(cardL + 8f, cardT + 8f, cardR + 8f, cardB + 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x24000000 })
        canvas.drawRect(cardL, cardT, cardR, cardB, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.backgroundArgb.toInt() })
        canvas.drawRect(cardL, cardT, cardR, cardB, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE; strokeWidth = 3f; color = ink
        })

        // Circular issue stamp in top-right corner of card
        val stampR = 46f
        canvas.drawCircle(cardR - 20f, cardT + 18f, stampR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
        val stP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.uiBoldTypeface()
            textSize = 18f
            color = 0xFFFFFFFF.toInt()
        }
        val stLabel = "SỐ 01"
        canvas.drawText(stLabel, cardR - 20f - stP.measureText(stLabel) * 0.5f, cardT + 24f, stP)

        val titleLayout = fitTitleLayout(
            title = article.title,
            widthPx = (cardR - cardL - 80f).toInt(),
            maxHeightPx = (cardB - cardT - 48f).toInt(),
            startSize = w * 0.058f,
            minSize = 30f,
            typeface = fonts.titleTypeface(fontPair),
            color = ink,
            uppercase = false,
            align = Layout.Alignment.ALIGN_CENTER
        )
        canvas.save()
        canvas.translate(cardL + 40f, cardT + ((cardB - cardT - titleLayout.height) * 0.5f))
        titleLayout.draw(canvas)
        canvas.restore()

        val textTop = cardB + 28f
        val textH = (h - footerH - 18f - textTop).toInt().coerceAtLeast(160)
        GridPageRenderer.drawMultiColumnText(
            canvas, page.allTextElements(), pad.toFloat(), textTop, cw, textH,
            page.columnLayout, palette, fontPair, fonts, page.bodyFontSizePx,
            openingStyle = page.openingPresentation, isCover = true
        )
    }

    private fun buildSapoPreview(page: MagazinePageSpec, article: AnalyzedArticle): String {
        val firstPara = page.allTextElements().filterIsInstance<ContentElement.Paragraph>().firstOrNull()
            ?: return article.dateFormattedFull
        val plain = com.example.util.MementoRichText.parseInlineAnnotatedString(firstPara.rawText).text.trim()
        val endIdx = plain.indexOfAny(charArrayOf('.', '!', '?')).let { if (it in 20..160) it + 1 else plain.length.coerceAtMost(130) }
        val snippet = plain.take(endIdx).trim()
        return if (snippet.length < plain.length && !snippet.endsWith('.')) "$snippet…" else snippet
    }

    private fun fitTitleLayout(
        title: String,
        widthPx: Int,
        maxHeightPx: Int,
        startSize: Float,
        minSize: Float,
        typeface: android.graphics.Typeface,
        color: Int,
        uppercase: Boolean,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): StaticLayout {
        val text = (if (uppercase) title.uppercase() else title).ifBlank { "Nhật ký" }
        var size = startSize
        var layout: StaticLayout
        do {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textSize = size
                this.color = color
            }
            layout = EditorialTextHelper.buildStaticLayout(text, tp, widthPx.coerceAtLeast(100), alignment = align, justify = false, lineSpacingExtra = size * 0.08f)
            if (layout.height <= maxHeightPx || size <= minSize) break
            size -= 3f
        } while (true)
        return layout
    }
}
