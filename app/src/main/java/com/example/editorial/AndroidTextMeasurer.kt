package com.example.editorial

import android.content.Context
import android.graphics.Paint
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontStyle
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.util.MementoRichText

/**
 * Bundled font holder shared between [AndroidTextMeasurer] and [EditorialRenderer]
 * to guarantee 100% identical text metrics between pagination, preview, and PNG/JPEG/PDF export.
 */
class BundledEditorialFonts(context: Context) {
    val lora: Typeface = load(context, R.font.lora, Typeface.SERIF)
    val loraMedium: Typeface = load(context, R.font.lora_medium, lora)
    val loraSemiBold: Typeface = load(context, R.font.lora_semibold, lora)
    val loraBold: Typeface = load(context, R.font.lora_bold, Typeface.create(lora, Typeface.BOLD))
    val loraItalic: Typeface = load(context, R.font.lora_italic, Typeface.create(lora, Typeface.ITALIC))
    val loraBoldItalic: Typeface = load(context, R.font.lora_bold_italic, Typeface.create(loraBold, Typeface.ITALIC))

    val sans: Typeface = load(context, R.font.be_vietnam_pro, Typeface.SANS_SERIF)
    val sansMedium: Typeface = load(context, R.font.be_vietnam_pro_medium, sans)
    val sansSemiBold: Typeface = load(context, R.font.be_vietnam_pro_semibold, sans)
    val sansBold: Typeface = load(context, R.font.be_vietnam_pro_bold, Typeface.create(sans, Typeface.BOLD))
    val sansItalic: Typeface = load(context, R.font.be_vietnam_pro_italic, Typeface.create(sans, Typeface.ITALIC))

    val playfair: Typeface = load(context, R.font.playfair_display, loraBold)
    val playfairBold: Typeface = Typeface.create(playfair, Typeface.BOLD)
    val oswald: Typeface = load(context, R.font.oswald, sansBold)
    val oswaldBold: Typeface = Typeface.create(oswald, Typeface.BOLD)
    val merriweather: Typeface = load(context, R.font.merriweather, lora)
    val merriweatherBold: Typeface = Typeface.create(merriweather, Typeface.BOLD)
    val spaceGrotesk: Typeface = load(context, R.font.space_grotesk, sansBold)
    val spaceGroteskBold: Typeface = Typeface.create(spaceGrotesk, Typeface.BOLD)
    val cormorant: Typeface = load(context, R.font.cormorant_garamond, lora)
    val cormorantBold: Typeface = Typeface.create(cormorant, Typeface.BOLD)

    fun titleTypeface(fontPair: EditorialFontPair): Typeface = when (fontPair) {
        EditorialFontPair.PLAYFAIR_SANS -> playfairBold
        EditorialFontPair.CORMORANT_LORA -> cormorantBold
        EditorialFontPair.OSWALD_SANS -> oswaldBold
        EditorialFontPair.SPACE_SANS -> spaceGroteskBold
        EditorialFontPair.MERRIWEATHER_SANS -> merriweatherBold
        EditorialFontPair.LORA_DISPLAY_LORA_BODY,
        EditorialFontPair.LORA_DISPLAY_SANS_BODY -> loraBold
        EditorialFontPair.SANS_DISPLAY_LORA_BODY,
        EditorialFontPair.SANS_CLEAN -> sansBold
    }

    fun mastheadTypeface(fontPair: EditorialFontPair): Typeface = when (fontPair) {
        EditorialFontPair.PLAYFAIR_SANS -> playfairBold
        EditorialFontPair.CORMORANT_LORA -> cormorant
        EditorialFontPair.OSWALD_SANS -> oswaldBold
        EditorialFontPair.SPACE_SANS -> spaceGroteskBold
        EditorialFontPair.MERRIWEATHER_SANS -> merriweatherBold
        else -> titleTypeface(fontPair)
    }

    fun bodyTypeface(fontPair: EditorialFontPair): Typeface = when (fontPair) {
        EditorialFontPair.CORMORANT_LORA,
        EditorialFontPair.LORA_DISPLAY_LORA_BODY,
        EditorialFontPair.SANS_DISPLAY_LORA_BODY -> lora
        EditorialFontPair.PLAYFAIR_SANS,
        EditorialFontPair.OSWALD_SANS,
        EditorialFontPair.SPACE_SANS,
        EditorialFontPair.MERRIWEATHER_SANS,
        EditorialFontPair.LORA_DISPLAY_SANS_BODY,
        EditorialFontPair.SANS_CLEAN -> sans
    }

    fun bodyItalicTypeface(fontPair: EditorialFontPair): Typeface =
        if (fontPair.isSerifBody) loraItalic else sansItalic

    fun uiBoldTypeface(): Typeface = sansBold
    fun uiRegularTypeface(): Typeface = sans

    private fun load(context: Context, resId: Int, fallback: Typeface): Typeface =
        runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() ?: fallback
}

object EditorialTextHelper {
    const val FIRST_LINE_INDENT_PX = 40

    fun buildStyledSpannable(
        rawText: String,
        isDarkBg: Boolean,
        firstLineIndentPx: Int = 0
    ): SpannableStringBuilder {
        val annotated = MementoRichText.parseInlineAnnotatedString(rawText, isDark = isDarkBg)
        val spanned = SpannableStringBuilder(annotated.text)
        annotated.spanStyles.forEach { range ->
            val start = range.start.coerceIn(0, spanned.length)
            val end = range.end.coerceIn(start, spanned.length)
            if (end <= start) return@forEach
            val style = range.item
            if (style.color != Color.Unspecified) {
                spanned.setSpan(
                    ForegroundColorSpan(style.color.toArgb()),
                    start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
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
            spanned.setSpan(
                LeadingMarginSpan.Standard(firstLineIndentPx, 0),
                0, spanned.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        return spanned
    }

    fun buildStaticLayout(
        text: CharSequence,
        paint: TextPaint,
        widthPx: Int,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        justify: Boolean = false,
        lineSpacingExtra: Float = 8f
    ): StaticLayout {
        val builder = StaticLayout.Builder.obtain(
            text, 0, text.length, paint, widthPx.coerceAtLeast(16)
        )
            .setAlignment(alignment)
            .setLineSpacing(lineSpacingExtra, 1.0f)
            .setIncludePad(false)
        if (justify && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setJustificationMode(LineBreaker.JUSTIFICATION_MODE_INTER_WORD)
        }
        return builder.build()
    }
}

/**
 * Exact Android StaticLayout-backed implementation of [EditorialTextMeasurer].
 */
class AndroidTextMeasurer(
    private val fonts: BundledEditorialFonts,
    private val isDarkBg: Boolean = false
) : EditorialTextMeasurer {

    override fun measureElementHeight(
        element: ContentElement,
        widthPx: Int,
        fontSizePx: Float,
        fontPair: EditorialFontPair,
        isOpeningDropCap: Boolean
    ): Int {
        return when (element) {
            is ContentElement.Divider -> 38
            is ContentElement.Photo -> 0 // measured separately with frame geometry
            is ContentElement.Heading -> {
                val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = fonts.titleTypeface(fontPair)
                    textSize = fontSizePx + if (element.level == 1) 8f else 5f
                }
                val sp = EditorialTextHelper.buildStyledSpannable(element.rawText, isDarkBg, 0)
                val layout = EditorialTextHelper.buildStaticLayout(sp, paint, widthPx, justify = false, lineSpacingExtra = 6f)
                layout.height + 28
            }

            is ContentElement.Quote -> {
                val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = fonts.bodyItalicTypeface(fontPair)
                    textSize = fontSizePx + 1f
                }
                val sp = EditorialTextHelper.buildStyledSpannable(element.rawText, isDarkBg, 0)
                val layout = EditorialTextHelper.buildStaticLayout(sp, paint, (widthPx - 60).coerceAtLeast(60), justify = false, lineSpacingExtra = fontSizePx * 0.34f)
                layout.height + 68
            }

            is ContentElement.Bullet -> {
                val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = fonts.bodyTypeface(fontPair)
                    textSize = fontSizePx
                }
                val sp = EditorialTextHelper.buildStyledSpannable(element.rawText, isDarkBg, 0)
                val layout = EditorialTextHelper.buildStaticLayout(sp, paint, (widthPx - 32).coerceAtLeast(60), justify = true, lineSpacingExtra = fontSizePx * 0.34f)
                layout.height + 14
            }

            is ContentElement.Paragraph -> {
                val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = fonts.bodyTypeface(fontPair)
                    textSize = fontSizePx
                }
                val trimmed = element.rawText.trimStart()
                val applyDropCap = isOpeningDropCap && !element.isContinuation && trimmed.length >= 40 &&
                    trimmed.firstOrNull()?.isLetter() == true && !trimmed.startsWith("[mau:")
                if (applyDropCap) {
                    val capPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = fonts.titleTypeface(fontPair)
                        textSize = fontSizePx * 2.55f
                    }
                    val capW = (capPaint.measureText(trimmed.first().uppercaseChar().toString()) + 14f).toInt()
                    val rest = EditorialTextHelper.buildStyledSpannable(trimmed.drop(1), isDarkBg, 0)
                    if (rest.isNotEmpty()) {
                        rest.setSpan(
                            object : LeadingMarginSpan.LeadingMarginSpan2 {
                                override fun getLeadingMargin(first: Boolean): Int = if (first) capW else 0
                                override fun getLeadingMarginLineCount(): Int = 2
                                override fun drawLeadingMargin(
                                    c: android.graphics.Canvas?, p: Paint?, x: Int, dir: Int,
                                    top: Int, baseline: Int, bottom: Int,
                                    text: CharSequence?, start: Int, end: Int, first: Boolean, l: Layout?
                                ) {}
                            },
                            0, rest.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                        )
                    }
                    val layout = EditorialTextHelper.buildStaticLayout(rest, paint, widthPx, justify = true, lineSpacingExtra = fontSizePx * 0.34f)
                    val minCapH = (capPaint.textSize * 0.92f).toInt()
                    maxOf(layout.height, minCapH) + 16
                } else {
                    val indent = if (element.isContinuation) 0 else EditorialTextHelper.FIRST_LINE_INDENT_PX
                    val sp = EditorialTextHelper.buildStyledSpannable(element.rawText, isDarkBg, indent)
                    val layout = EditorialTextHelper.buildStaticLayout(sp, paint, widthPx, justify = true, lineSpacingExtra = fontSizePx * 0.34f)
                    layout.height + 16
                }
            }
        }
    }

    override fun measureHeadlineHeight(
        title: String,
        widthPx: Int,
        fontSizePx: Float,
        fontPair: EditorialFontPair,
        uppercase: Boolean
    ): Int {
        val text = if (uppercase) title.uppercase() else title
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.titleTypeface(fontPair)
            textSize = fontSizePx
        }
        return EditorialTextHelper.buildStaticLayout(text, paint, widthPx, justify = false, lineSpacingExtra = 6f).height
    }

    override fun measureCaptionHeight(caption: String, widthPx: Int, fontPair: EditorialFontPair): Int {
        if (caption.isBlank()) return 0
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.bodyItalicTypeface(fontPair)
            textSize = 20f
        }
        val layout = EditorialTextHelper.buildStaticLayout(caption, paint, (widthPx - 18).coerceAtLeast(40), justify = false, lineSpacingExtra = 4f)
        return layout.height + 16
    }

    override fun estimateLineCount(
        rawText: String,
        widthPx: Int,
        fontSizePx: Float,
        fontPair: EditorialFontPair
    ): Int {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.bodyTypeface(fontPair)
            textSize = fontSizePx
        }
        val sp = EditorialTextHelper.buildStyledSpannable(rawText, isDarkBg, 0)
        return EditorialTextHelper.buildStaticLayout(sp, paint, widthPx, justify = false, lineSpacingExtra = fontSizePx * 0.34f).lineCount
    }

    override fun splitParagraphToFit(
        rawText: String,
        widthPx: Int,
        maxHeightPx: Int,
        fontSizePx: Float,
        fontPair: EditorialFontPair,
        isContinuation: Boolean
    ): Pair<String, String> {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return "" to ""
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.bodyTypeface(fontPair)
            textSize = fontSizePx
        }
        val plainText = MementoRichText.parseInlineAnnotatedString(trimmed, isDarkBg).text
        val layout = EditorialTextHelper.buildStaticLayout(
            plainText, paint, widthPx, justify = true, lineSpacingExtra = fontSizePx * 0.34f
        )
        if (layout.height <= maxHeightPx || layout.lineCount <= 2) {
            return trimmed to ""
        }

        // Find last line that fits while keeping at least 2 lines on each side (avoid orphan lines)
        var lastFittingLine = 0
        for (line in 0 until layout.lineCount) {
            if (layout.getLineBottom(line) <= maxHeightPx) {
                lastFittingLine = line
            } else break
        }
        if (lastFittingLine < 1) return "" to trimmed
        if (layout.lineCount - (lastFittingLine + 1) < 2 && lastFittingLine >= 2) {
            lastFittingLine -= 1
        }

        val approxPlainCharLimit = layout.getLineEnd(lastFittingLine).coerceIn(1, plainText.length - 1)
        return splitRawTextRespectingTags(trimmed, approxPlainCharLimit)
    }

    private fun splitRawTextRespectingTags(raw: String, targetPlainIdx: Int): Pair<String, String> {
        // Map plain character offset back to raw string index safely outside [mau:...] tags
        var plainCount = 0
        var i = 0
        var mappedRaw = raw.length
        while (i < raw.length && plainCount < targetPlainIdx) {
            if (raw.startsWith("[mau:", i)) {
                val close = raw.indexOf(']', i)
                if (close > i) {
                    i = close + 1
                    continue
                }
            }
            if (raw.startsWith("[/mau]", i, ignoreCase = true)) {
                i += 6
                continue
            }
            if (raw.startsWith("**", i)) {
                i += 2
                continue
            }
            if (raw[i] == '*' || raw[i] == '_') {
                i += 1
                continue
            }
            plainCount++
            i++
            mappedRaw = i
        }
        val safeIdx = mappedRaw.coerceIn(1, raw.length - 1)
        return com.example.util.MagazineLayoutPlanner.splitParagraphAtSentence(raw, safeIdx)
    }
}
