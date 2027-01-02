package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.Constraints
import android.graphics.BitmapFactory
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.preferences.ReaderFontStyle
import com.example.data.preferences.ReaderTextSize
import com.example.ui.theme.BeVietnamProFontFamily
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.ThemeMode
import com.example.util.InlineImageAlign
import com.example.util.InlineImageWidth
import com.example.util.MementoRichText
import com.example.util.RichTextBlock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

val ArticlePhotoCornerRadius: Dp = 16.dp
val ArticlePhotoShape = RoundedCornerShape(ArticlePhotoCornerRadius)
val ArticlePhotoVerticalSpacing: Dp = 12.dp
val ArticlePhotoTextGapDp: Dp = 12.dp

/**
 * Determines whether an inline image can genuinely float with wrapping text on the side,
 * or must fall back to full width on narrow screens / large system font scales to keep
 * the adjacent Vietnamese text column comfortably readable.
 */
internal fun shouldFloatInlineImage(
    alignment: InlineImageAlign,
    width: InlineImageWidth,
    containerWidthDp: Float,
    fontScale: Float
): Boolean {
    val wantsWrap = (alignment == InlineImageAlign.LEFT || alignment == InlineImageAlign.RIGHT) &&
        (width == InlineImageWidth.THIRD || width == InlineImageWidth.HALF)
    if (!wantsWrap) return false
    if (containerWidthDp < 280f) return false
    val imageWidthDp = containerWidthDp * width.fraction
    val remainingTextWidthDp = containerWidthDp - imageWidthDp - ArticlePhotoTextGapDp.value
    val minReadableColumnDp = 136f * fontScale.coerceAtLeast(1f)
    return remainingTextWidthDp >= minReadableColumnDp
}

/**
 * Splits [annotated] cleanly at a word boundary near [desiredEndIndex] so Vietnamese words
 * and inline bold/italic/color spans are never cut in half.
 */
internal fun splitAnnotatedStringAtWordBoundary(
    annotated: AnnotatedString,
    desiredEndIndex: Int
): Pair<AnnotatedString, AnnotatedString> {
    val text = annotated.text
    if (text.isEmpty()) return AnnotatedString("") to AnnotatedString("")
    val clamped = desiredEndIndex.coerceIn(0, text.length)
    if (clamped >= text.length) return annotated to AnnotatedString("")
    if (clamped <= 0) return AnnotatedString("") to annotated

    var splitAt = clamped
    // Safety guard: never split between two non-whitespace characters
    if (!text[splitAt - 1].isWhitespace() && !text[splitAt].isWhitespace()) {
        var back = splitAt - 1
        while (back > 0 && !text[back].isWhitespace()) {
            back--
        }
        if (back > 0) {
            splitAt = back + 1
        }
    }

    var besideEnd = splitAt
    while (besideEnd > 0 && text[besideEnd - 1].isWhitespace()) {
        besideEnd--
    }
    var overflowStart = splitAt
    while (overflowStart < text.length && text[overflowStart].isWhitespace()) {
        overflowStart++
    }

    val besidePart = if (besideEnd > 0) annotated.subSequence(0, besideEnd) else AnnotatedString("")
    val overflowPart = if (overflowStart < text.length) annotated.subSequence(overflowStart, text.length) else AnnotatedString("")
    return besidePart to overflowPart
}

private data class WrappedTextLine(
    val text: AnnotatedString,
    val isContinuation: Boolean
)

data class ArticlePhotoInfo(
    val file: File,
    val widthPx: Int?,
    val heightPx: Int?
) {
    val aspectRatio: Float?
        get() {
            val w = widthPx ?: return null
            val h = heightPx ?: return null
            if (w <= 0 || h <= 0) return null
            return w.toFloat() / h.toFloat()
        }
}

@Composable
fun articlePhotoBorderColor(): Color {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (isDark) {
        Color(0xFF394B66)
    } else {
        Color(0xFFD5DAE2)
    }
}

@Composable
fun articlePhotoShadowElevation(): Dp {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (isDark) 2.dp else 3.dp
}

suspend fun readArticlePhotoInfo(path: String?): ArticlePhotoInfo? {
    if (path.isNullOrBlank()) return null
    return withContext(Dispatchers.IO) {
        val file = File(path).takeIf { it.exists() && it.isFile } ?: return@withContext null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        try {
            BitmapFactory.decodeFile(file.absolutePath, bounds)
        } catch (_: Exception) {
        }
        ArticlePhotoInfo(
            file = file,
            widthPx = bounds.outWidth.takeIf { it > 0 },
            heightPx = bounds.outHeight.takeIf { it > 0 }
        )
    }
}

@Composable
fun rememberArticlePhotoInfo(path: String?): ArticlePhotoInfo? {
    val info by produceState<ArticlePhotoInfo?>(
        initialValue = null,
        key1 = path
    ) {
        value = readArticlePhotoInfo(path)
    }
    return info
}

@Composable
fun RoundedArticlePhotoFrame(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val borderColor = articlePhotoBorderColor()
    val elevation = articlePhotoShadowElevation()
    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = ArticlePhotoShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = elevation,
            modifier = modifier
        ) {
            content()
        }
    } else {
        Surface(
            shape = ArticlePhotoShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = elevation,
            modifier = modifier
        ) {
            content()
        }
    }
}

@Composable
fun NaturalAspectPhotoImage(
    info: ArticlePhotoInfo,
    contentDescription: String,
    targetMaxPx: Int = 1600,
    fallbackAspectRatio: Float = 4f / 3f,
    maxPortraitHeight: Dp = 520.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    overlayContent: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {}
) {
    val context = LocalContext.current
    val ratio = info.aspectRatio ?: fallbackAspectRatio
    val isUltraTall = ratio < 0.6f
    val targetW = info.widthPx?.coerceAtMost(targetMaxPx) ?: targetMaxPx
    val targetH = info.heightPx?.coerceAtMost(targetMaxPx) ?: (targetMaxPx * 3 / 4)
    val request = remember(info.file.path, targetW, targetH, context) {
        ImageRequest.Builder(context)
            .data(info.file)
            .size(targetW, targetH)
            .crossfade(true)
            .build()
    }
    val frameModifier = if (isUltraTall) {
        modifier
            .fillMaxWidth()
            .heightIn(max = maxPortraitHeight)
    } else {
        modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
    }
    RoundedArticlePhotoFrame(
        modifier = frameModifier,
        onClick = onClick
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                contentScale = if (isUltraTall) ContentScale.Fit else ContentScale.Crop,
                modifier = if (isUltraTall) {
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxPortraitHeight)
                } else {
                    Modifier.fillMaxSize()
                }
            )
            overlayContent()
        }
    }
}

@Composable
fun EditorialRichArticleBody(
    rawText: String,
    fontStyle: ReaderFontStyle = ReaderFontStyle.EDITORIAL,
    textSize: ReaderTextSize = ReaderTextSize.MEDIUM,
    attachments: List<String> = emptyList(),
    onInlinePhotoClick: ((Int) -> Unit)? = null,
    showEndOrnament: Boolean = false,
    enableLiteraryOpening: Boolean = false,
    modifier: Modifier = Modifier
) {
    val blocks = remember(rawText) { MementoRichText.parseBlocks(rawText) }
    if (blocks.isEmpty()) return
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val bodyFontFamily = when (fontStyle) {
        ReaderFontStyle.MODERN -> BeVietnamProFontFamily
        ReaderFontStyle.EDITORIAL -> LoraFontFamily
    }
    val baseBodyStyle = MaterialTheme.typography.bodyLarge.copy(
        fontFamily = bodyFontFamily,
        fontSize = textSize.bodySp.sp,
        lineHeight = textSize.lineHeightSp.sp,
        letterSpacing = if (fontStyle == ReaderFontStyle.EDITORIAL) 0.1.sp else 0.15.sp
    )
    val indentedBodyStyle = baseBodyStyle.copy(
        textIndent = TextIndent(firstLine = 24.sp, restLine = 0.sp)
    )

    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val containerWidthDp = maxWidth
        val fontScale = density.fontScale

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            var blockIdx = 0
            while (blockIdx < blocks.size) {
                val block = blocks[blockIdx]
                when (block) {
                    is RichTextBlock.Heading -> {
                        val headingSp = if (block.level == 1) {
                            (textSize.bodySp + 6).sp
                        } else {
                            (textSize.bodySp + 3).sp
                        }
                        val headingLineSp = if (block.level == 1) {
                            (textSize.lineHeightSp + 5).sp
                        } else {
                            (textSize.lineHeightSp + 2).sp
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = if (blockIdx == 0) 0.dp else 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = MementoRichText.parseInlineAnnotatedString(block.text, isDark = isDark),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = LoraFontFamily,
                                    fontSize = headingSp,
                                    lineHeight = headingLineSp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Box(
                                modifier = Modifier
                                    .width(28.dp)
                                    .height(2.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                            )
                        }
                        blockIdx++
                    }

                    is RichTextBlock.Quote -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp, topStart = 4.dp, bottomStart = 4.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.5.dp)
                                        .fillMaxHeight()
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Text(
                                    text = MementoRichText.parseInlineAnnotatedString(block.text, isDark = isDark),
                                    style = baseBodyStyle.copy(
                                        fontFamily = LoraFontFamily,
                                        fontStyle = FontStyle.Italic
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                )
                            }
                        }
                        blockIdx++
                    }

                    is RichTextBlock.Bullet -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = (textSize.lineHeightSp / 2 - 3).dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Text(
                                text = MementoRichText.parseInlineAnnotatedString(block.text, isDark = isDark),
                                style = baseBodyStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Justify,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        blockIdx++
                    }

                    is RichTextBlock.Divider -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp, horizontal = 24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                thickness = 0.75.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            Text(
                                text = "✦",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                            )
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                thickness = 0.75.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                        blockIdx++
                    }

                    is RichTextBlock.InlineImage -> {
                        val zeroIndex = block.oneBasedIndex - 1
                        val imagePath = attachments.getOrNull(zeroIndex)
                        val photoClick: (() -> Unit)? = if (imagePath != null && onInlinePhotoClick != null) {
                            { onInlinePhotoClick(zeroIndex) }
                        } else {
                            null
                        }

                        val canFloat = shouldFloatInlineImage(
                            alignment = block.alignment,
                            width = block.width,
                            containerWidthDp = containerWidthDp.value,
                            fontScale = fontScale
                        )

                        if (canFloat) {
                            // Collect consecutive paragraphs immediately following the floated image
                            val followingParagraphLines = mutableListOf<String>()
                            var scanIdx = blockIdx + 1
                            while (scanIdx < blocks.size && blocks[scanIdx] is RichTextBlock.Paragraph) {
                                val pBlock = blocks[scanIdx] as RichTextBlock.Paragraph
                                pBlock.text.split('\n')
                                    .map { it.trimEnd() }
                                    .filter { it.isNotBlank() }
                                    .forEach { followingParagraphLines.add(it) }
                                scanIdx++
                            }

                            if (followingParagraphLines.isNotEmpty()) {
                                MagazineWrappedPhotoSection(
                                    path = imagePath,
                                    imageBlock = block,
                                    paragraphLines = followingParagraphLines,
                                    containerWidthDp = containerWidthDp,
                                    baseBodyStyle = baseBodyStyle,
                                    indentedBodyStyle = indentedBodyStyle,
                                    isDark = isDark,
                                    textMeasurer = textMeasurer,
                                    onClick = photoClick
                                )
                                blockIdx = scanIdx
                            } else {
                                // Floated image with no paragraph after it: align left/right cleanly at requested fraction
                                InlineArticlePhotoBlock(
                                    path = imagePath,
                                    oneBasedIndex = block.oneBasedIndex,
                                    caption = block.caption,
                                    alignment = block.alignment,
                                    widthFraction = block.width.fraction,
                                    onClick = photoClick
                                )
                                blockIdx++
                            }
                        } else {
                            // Auto-fallback to full width when screen is too narrow or system font is too large
                            val fallbackToFull = block.prefersTextWrap
                            val effectiveFraction = if (fallbackToFull) 1f else block.width.fraction
                            val effectiveAlign = if (fallbackToFull) InlineImageAlign.CENTER else block.alignment
                            InlineArticlePhotoBlock(
                                path = imagePath,
                                oneBasedIndex = block.oneBasedIndex,
                                caption = block.caption,
                                alignment = effectiveAlign,
                                widthFraction = effectiveFraction,
                                onClick = photoClick
                            )
                            blockIdx++
                        }
                    }

                    is RichTextBlock.Paragraph -> {
                        val subParagraphs = remember(block.text) {
                            block.text.split('\n')
                                .map { it.trimEnd() }
                                .filter { it.isNotBlank() }
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            subParagraphs.forEach { paraLine ->
                                val parsedLine = remember(paraLine, isDark) {
                                    MementoRichText.parseInlineAnnotatedString(paraLine, isDark = isDark)
                                }
                                Text(
                                    text = parsedLine,
                                    style = indentedBodyStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Justify,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        blockIdx++
                    }
                }
            }

            if (showEndOrnament) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "—  ✦  —",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = LoraFontFamily,
                            letterSpacing = 2.sp
                        ),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun MagazineWrappedPhotoSection(
    path: String?,
    imageBlock: RichTextBlock.InlineImage,
    paragraphLines: List<String>,
    containerWidthDp: Dp,
    baseBodyStyle: TextStyle,
    indentedBodyStyle: TextStyle,
    isDark: Boolean,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    onClick: (() -> Unit)?
) {
    val density = LocalDensity.current
    val photoInfo = rememberArticlePhotoInfo(path)
    val imageWidthDp = containerWidthDp * imageBlock.width.fraction
    val besideTextWidthDp = (containerWidthDp - imageWidthDp - ArticlePhotoTextGapDp).coerceAtLeast(80.dp)
    val captionStyle = MaterialTheme.typography.bodySmall.copy(
        fontFamily = LoraFontFamily,
        fontStyle = FontStyle.Italic,
        fontSize = 11.5.sp,
        lineHeight = 16.sp
    )

    val imageWidthPx = with(density) { imageWidthDp.toPx() }.roundToInt().coerceAtLeast(1)
    val besideTextWidthPx = with(density) { besideTextWidthDp.toPx() }.roundToInt().coerceAtLeast(1)
    val paragraphGapPx = with(density) { 6.dp.toPx() }.roundToInt()
    val captionGapPx = with(density) { 6.dp.toPx() }.roundToInt()

    val naturalRatio = photoInfo?.aspectRatio ?: (4f / 3f)
    val isUltraTall = naturalRatio < 0.6f
    val imageHeightPx = if (photoInfo != null) {
        if (isUltraTall) {
            minOf((imageWidthPx / naturalRatio).roundToInt(), with(density) { 360.dp.toPx() }.roundToInt())
        } else {
            (imageWidthPx / naturalRatio).roundToInt()
        }
    } else {
        with(density) { 110.dp.toPx() }.roundToInt()
    }

    val captionHeightPx = if (imageBlock.caption.isNotBlank()) {
        val measuredCaption = remember(imageBlock.caption, imageWidthPx, captionStyle) {
            textMeasurer.measure(
                text = AnnotatedString(imageBlock.caption),
                style = captionStyle,
                constraints = Constraints(maxWidth = imageWidthPx)
            )
        }
        captionGapPx + measuredCaption.size.height
    } else {
        0
    }

    // Total vertical span occupied by photo + caption (text flows beside until passing this height)
    val totalFloatHeightPx = imageHeightPx + captionHeightPx

    val parsedParagraphs = remember(paragraphLines, isDark) {
        paragraphLines.map { MementoRichText.parseInlineAnnotatedString(it, isDark = isDark) }
    }

    val (besideItems, belowItems) = remember(
        parsedParagraphs,
        besideTextWidthPx,
        totalFloatHeightPx,
        paragraphGapPx,
        indentedBodyStyle,
        baseBodyStyle
    ) {
        val beside = mutableListOf<WrappedTextLine>()
        val below = mutableListOf<WrappedTextLine>()
        var remainingHeight = totalFloatHeightPx.toFloat()
        var overflowStarted = false

        for (annotated in parsedParagraphs) {
            if (overflowStarted || remainingHeight <= 0f) {
                overflowStarted = true
                below.add(WrappedTextLine(annotated, isContinuation = false))
                continue
            }

            val measured = textMeasurer.measure(
                text = annotated,
                style = indentedBodyStyle.copy(textAlign = TextAlign.Justify),
                constraints = Constraints(maxWidth = besideTextWidthPx)
            )

            if (measured.size.height <= remainingHeight) {
                beside.add(WrappedTextLine(annotated, isContinuation = false))
                remainingHeight -= (measured.size.height + paragraphGapPx)
                continue
            }

            // Pick the last line whose bottom fits along the photo's height (slight tolerance avoids dead whitespace)
            var lastFitLine = -1
            for (line in 0 until measured.lineCount) {
                val lineBottom = measured.getLineBottom(line)
                val lineHeight = (lineBottom - measured.getLineTop(line)).coerceAtLeast(1f)
                if (lineBottom <= remainingHeight + lineHeight * 0.25f) {
                    lastFitLine = line
                } else {
                    break
                }
            }

            if (lastFitLine < 0) {
                if (beside.isEmpty()) {
                    // Place at least the first line beside the image so there's never an awkward empty column
                    lastFitLine = 0
                } else {
                    overflowStarted = true
                    below.add(WrappedTextLine(annotated, isContinuation = false))
                    continue
                }
            }

            if (lastFitLine >= measured.lineCount - 1) {
                beside.add(WrappedTextLine(annotated, isContinuation = false))
                remainingHeight = 0f
                overflowStarted = true
            } else {
                val rawEnd = measured.getLineEnd(lastFitLine, visibleEnd = false)
                val (besidePart, overflowPart) = splitAnnotatedStringAtWordBoundary(annotated, rawEnd)
                if (besidePart.text.isNotEmpty()) {
                    beside.add(WrappedTextLine(besidePart, isContinuation = false))
                }
                if (overflowPart.text.isNotEmpty()) {
                    below.add(WrappedTextLine(overflowPart, isContinuation = true))
                }
                remainingHeight = 0f
                overflowStarted = true
            }
        }
        beside to below
    }

    val photoColumn: @Composable () -> Unit = {
        Column(
            modifier = Modifier.width(imageWidthDp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (photoInfo != null) {
                NaturalAspectPhotoImage(
                    info = photoInfo,
                    contentDescription = imageBlock.caption.ifBlank { "Ảnh minh họa ${imageBlock.oneBasedIndex}" },
                    targetMaxPx = 1280,
                    fallbackAspectRatio = 4f / 3f,
                    maxPortraitHeight = 360.dp,
                    onClick = onClick,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                MissingArticlePhotoPlaceholder(path = path, oneBasedIndex = imageBlock.oneBasedIndex)
            }
            if (imageBlock.caption.isNotBlank()) {
                Text(
                    text = imageBlock.caption,
                    style = captionStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    val besideTextColumn: @Composable (Modifier) -> Unit = { colMod ->
        Column(
            modifier = colMod,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            besideItems.forEach { item ->
                Text(
                    text = item.text,
                    style = if (item.isContinuation) baseBodyStyle else indentedBodyStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Justify,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (belowItems.isNotEmpty()) 12.dp else 0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ArticlePhotoTextGapDp),
            verticalAlignment = Alignment.Top
        ) {
            if (imageBlock.alignment == InlineImageAlign.RIGHT) {
                besideTextColumn(Modifier.weight(1f))
                photoColumn()
            } else {
                photoColumn()
                besideTextColumn(Modifier.weight(1f))
            }
        }

        if (belowItems.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                belowItems.forEach { item ->
                    Text(
                        text = item.text,
                        style = if (item.isContinuation) baseBodyStyle else indentedBodyStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Justify,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineArticlePhotoBlock(
    path: String?,
    oneBasedIndex: Int,
    caption: String,
    alignment: InlineImageAlign = InlineImageAlign.CENTER,
    widthFraction: Float = 1f,
    onClick: (() -> Unit)?
) {
    val photoInfo = rememberArticlePhotoInfo(path)
    val horizontalAlign = when (alignment) {
        InlineImageAlign.LEFT -> Alignment.Start
        InlineImageAlign.RIGHT -> Alignment.End
        InlineImageAlign.CENTER -> Alignment.CenterHorizontally
    }
    val safeFraction = widthFraction.coerceIn(0.25f, 1f)

    // Parent EditorialRichArticleBody already applies 12.dp verticalArrangement spacing,
    // so no extra vertical padding is added here.
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = horizontalAlign
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(safeFraction),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val info = photoInfo
            if (info != null) {
                NaturalAspectPhotoImage(
                    info = info,
                    contentDescription = caption.ifBlank { "Ảnh minh họa $oneBasedIndex" },
                    targetMaxPx = 1600,
                    fallbackAspectRatio = 4f / 3f,
                    onClick = onClick,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                MissingArticlePhotoPlaceholder(path = path, oneBasedIndex = oneBasedIndex)
            }

            if (caption.isNotBlank()) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = LoraFontFamily,
                        fontStyle = FontStyle.Italic,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun MissingArticlePhotoPlaceholder(
    path: String?,
    oneBasedIndex: Int
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp),
        shape = ArticlePhotoShape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, articlePhotoBorderColor()),
        shadowElevation = articlePhotoShadowElevation()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.BrokenImage,
                contentDescription = "Chưa có ảnh số $oneBasedIndex",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (path == null) {
                    "Chưa có ảnh số $oneBasedIndex trong bài"
                } else {
                    "Tệp ảnh số $oneBasedIndex không còn trên thiết bị"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun FeedPhotoShowcase(
    photoFiles: List<File>,
    modifier: Modifier = Modifier,
    onPhotoClick: ((Int) -> Unit)? = null
) {
    if (photoFiles.isEmpty()) return

    when (photoFiles.size) {
        1 -> {
            val singleInfo = rememberArticlePhotoInfo(photoFiles[0].absolutePath)
            val displayInfo = singleInfo ?: ArticlePhotoInfo(photoFiles[0], null, null)
            NaturalAspectPhotoImage(
                info = displayInfo,
                contentDescription = "Ảnh bài viết",
                targetMaxPx = 1280,
                fallbackAspectRatio = 16f / 9f,
                maxPortraitHeight = 420.dp,
                onClick = if (onPhotoClick != null) {
                    { onPhotoClick(0) }
                } else {
                    null
                },
                modifier = modifier.fillMaxWidth()
            )
        }

        2 -> {
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                photoFiles.take(2).forEachIndexed { idx, file ->
                    RoundedArticlePhotoFrame(
                        onClick = if (onPhotoClick != null) {
                            { onPhotoClick(idx) }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(148.dp)
                    ) {
                        FeedPhotoTile(
                            file = file,
                            contentDescription = "Ảnh bài viết ${idx + 1}",
                            targetWidthPx = 640,
                            targetHeightPx = 480,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        else -> {
            val extraCount = photoFiles.size - 3
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .height(176.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RoundedArticlePhotoFrame(
                    onClick = if (onPhotoClick != null) {
                        { onPhotoClick(0) }
                    } else {
                        null
                    },
                    modifier = Modifier
                        .weight(1.35f)
                        .fillMaxHeight()
                ) {
                    FeedPhotoTile(
                        file = photoFiles[0],
                        contentDescription = "Ảnh bài viết 1",
                        targetWidthPx = 720,
                        targetHeightPx = 560,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RoundedArticlePhotoFrame(
                        onClick = if (onPhotoClick != null) {
                            { onPhotoClick(1) }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        FeedPhotoTile(
                            file = photoFiles[1],
                            contentDescription = "Ảnh bài viết 2",
                            targetWidthPx = 480,
                            targetHeightPx = 360,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    RoundedArticlePhotoFrame(
                        onClick = if (onPhotoClick != null) {
                            { onPhotoClick(2) }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            FeedPhotoTile(
                                file = photoFiles[2],
                                contentDescription = "Ảnh bài viết 3",
                                targetWidthPx = 480,
                                targetHeightPx = 360,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (extraCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.52f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "+$extraCount",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedPhotoTile(
    file: File,
    contentDescription: String,
    targetWidthPx: Int,
    targetHeightPx: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val request = remember(file.path, targetWidthPx, targetHeightPx, context) {
        ImageRequest.Builder(context)
            .data(file)
            .size(targetWidthPx, targetHeightPx)
            .crossfade(true)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReaderTypographyControlsBar(
    fontStyle: ReaderFontStyle,
    textSize: ReaderTextSize,
    onFontStyleChange: (ReaderFontStyle) -> Unit,
    onTextSizeChange: (ReaderTextSize) -> Unit,
    currentThemeMode: ThemeMode? = null,
    onThemeModeChange: ((ThemeMode) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FormatSize,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Tùy chỉnh trang đọc",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ReaderFontStyle.entries.forEach { style ->
                    val selected = fontStyle == style
                    FilterChip(
                        selected = selected,
                        onClick = { onFontStyleChange(style) },
                        label = {
                            Text(
                                text = style.labelVi,
                                fontFamily = if (style == ReaderFontStyle.EDITORIAL) {
                                    LoraFontFamily
                                } else {
                                    BeVietnamProFontFamily
                                },
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("reader_font_${style.name.lowercase()}")
                    )
                }

                ReaderTextSize.entries.forEach { size ->
                    val selected = textSize == size
                    FilterChip(
                        selected = selected,
                        onClick = { onTextSizeChange(size) },
                        label = {
                            Text(
                                text = size.labelVi,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("reader_size_${size.name.lowercase()}")
                    )
                }
            }

            if (currentThemeMode != null && onThemeModeChange != null) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Màu nền giấy",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                }
                val paperOptions = listOf(
                    ThemeMode.LIGHT to "Sáng",
                    ThemeMode.SEPIA to "Giấy kem",
                    ThemeMode.DARK to "Tối"
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    paperOptions.forEach { (mode, shortLabel) ->
                        val selected = currentThemeMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onThemeModeChange(mode) },
                            label = {
                                Text(
                                    text = shortLabel,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("reader_paper_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }
    }
}
