package com.example.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import java.text.Normalizer
import kotlin.math.ceil

enum class RichTextColor(
    val key: String,
    val labelVi: String,
    val lightArgb: Long,
    val darkArgb: Long
) {
    DEFAULT("ink", "Mặc định", 0xFF1F2937, 0xFFE5E7EB),
    CRIMSON("red", "Đỏ trầm", 0xFFB3261E, 0xFFFF897D),
    BLUE("blue", "Xanh dương", 0xFF155E95, 0xFF8CC8FF),
    GREEN("green", "Xanh lá", 0xFF1F6E43, 0xFF80D9A3),
    AMBER("amber", "Hổ phách", 0xFF9A5B00, 0xFFFFC978),
    PURPLE("purple", "Tím mận", 0xFF6B3FA0, 0xFFD0B2FF),
    GRAY("gray", "Xám ghi", 0xFF5F6368, 0xFFBDC1C6);

    fun colorFor(isDark: Boolean): Color = Color(if (isDark) darkArgb else lightArgb)

    companion object {
        fun fromKey(rawKey: String?): RichTextColor? {
            if (rawKey.isNullOrBlank()) return null
            val key = rawKey.trim().lowercase()
            return entries.firstOrNull { it != DEFAULT && it.key == key }
        }
    }
}

enum class InlineImageAlign(
    val key: String,
    val labelVi: String
) {
    LEFT("left", "Trái"),
    CENTER("center", "Giữa"),
    RIGHT("right", "Phải");

    companion object {
        fun fromKey(raw: String?): InlineImageAlign {
            return when (raw?.trim()?.lowercase()) {
                "left", "trai", "l" -> LEFT
                "right", "phai", "r" -> RIGHT
                else -> CENTER
            }
        }
    }
}

enum class InlineImageWidth(
    val key: String,
    val labelVi: String,
    val fraction: Float
) {
    THIRD("third", "1/3", 1f / 3f),
    HALF("half", "1/2", 0.5f),
    TWO_THIRD("two_third", "2/3", 2f / 3f),
    FULL("full", "Toàn khổ", 1f);

    companion object {
        fun fromKey(raw: String?): InlineImageWidth {
            return when (raw?.trim()?.lowercase()) {
                "third", "1/3", "1_3" -> THIRD
                "half", "1/2", "1_2" -> HALF
                "two_third", "two-third", "2/3", "2_3" -> TWO_THIRD
                else -> FULL
            }
        }
    }
}

sealed class RichTextBlock {
    data class Heading(val level: Int, val text: String) : RichTextBlock()
    data class Quote(val text: String) : RichTextBlock()
    data class Bullet(val text: String) : RichTextBlock()
    data class Paragraph(val text: String) : RichTextBlock()
    data object Divider : RichTextBlock()
    data class InlineImage(
        val oneBasedIndex: Int,
        val caption: String,
        val alignment: InlineImageAlign = InlineImageAlign.CENTER,
        val width: InlineImageWidth = InlineImageWidth.FULL
    ) : RichTextBlock() {
        val prefersTextWrap: Boolean
            get() = (alignment == InlineImageAlign.LEFT || alignment == InlineImageAlign.RIGHT) &&
                (width == InlineImageWidth.THIRD || width == InlineImageWidth.HALF)
    }
}

data class WritingTemplate(
    val id: String,
    val label: String,
    val body: String
)

data class WordCountStats(
    val wordCount: Int,
    val estimatedMinutes: Int
)

object MementoRichText {
    private val whitespaceRegex = Regex("\\s+")
    private val colorOpenTagRegex = Regex("^\\[mau:([a-zA-Z]+)]")
    private const val COLOR_CLOSE_TAG = "[/mau]"

    fun parseBlocks(rawText: String): List<RichTextBlock> {
        if (rawText.isBlank()) return emptyList()
        val normalized = Normalizer.normalize(rawText, Normalizer.Form.NFC)
            .replace("\r\n", "\n")
            .replace('\r', '\n')

        val lines = normalized.split('\n')
        val blocks = mutableListOf<RichTextBlock>()
        val paragraphLines = mutableListOf<String>()
        val quoteLines = mutableListOf<String>()

        fun flushParagraph() {
            if (paragraphLines.isNotEmpty()) {
                val joined = paragraphLines.joinToString("\n").trim()
                if (joined.isNotEmpty()) {
                    blocks.add(RichTextBlock.Paragraph(joined))
                }
                paragraphLines.clear()
            }
        }

        fun flushQuote() {
            if (quoteLines.isNotEmpty()) {
                val joined = quoteLines.joinToString("\n").trim()
                if (joined.isNotEmpty()) {
                    blocks.add(RichTextBlock.Quote(joined))
                }
                quoteLines.clear()
            }
        }

        val dividerRegex = Regex("^([-*_]\\s*){3,}$")

        for (rawLine in lines) {
            val trimmedStart = rawLine.trimStart()
            val trimmed = trimmedStart.trimEnd()
            val inlineImage = parseInlineImageMarkerLine(trimmed)
            when {
                trimmedStart.isBlank() -> {
                    flushQuote()
                    flushParagraph()
                }
                inlineImage != null -> {
                    flushQuote()
                    flushParagraph()
                    blocks.add(inlineImage)
                }
                dividerRegex.matches(trimmed) -> {
                    flushQuote()
                    flushParagraph()
                    blocks.add(RichTextBlock.Divider)
                }
                trimmedStart.startsWith("## ") -> {
                    flushQuote()
                    flushParagraph()
                    val content = trimmedStart.removePrefix("## ").trim()
                    if (content.isNotEmpty()) {
                        blocks.add(RichTextBlock.Heading(level = 2, text = content))
                    }
                }
                trimmedStart.startsWith("# ") -> {
                    flushQuote()
                    flushParagraph()
                    val content = trimmedStart.removePrefix("# ").trim()
                    if (content.isNotEmpty()) {
                        blocks.add(RichTextBlock.Heading(level = 1, text = content))
                    }
                }
                trimmedStart.startsWith(">") && (trimmedStart.length == 1 || trimmedStart[1] == ' ') -> {
                    flushParagraph()
                    val content = if (trimmedStart.startsWith("> ")) {
                        trimmedStart.removePrefix("> ")
                    } else {
                        trimmedStart.removePrefix(">")
                    }
                    quoteLines.add(content)
                }
                trimmedStart.startsWith("- ") || trimmedStart.startsWith("* ") -> {
                    flushQuote()
                    flushParagraph()
                    val content = trimmedStart.substring(2).trim()
                    if (content.isNotEmpty()) {
                        blocks.add(RichTextBlock.Bullet(content))
                    }
                }
                else -> {
                    flushQuote()
                    paragraphLines.add(rawLine.trimEnd())
                }
            }
        }

        flushQuote()
        flushParagraph()
        return blocks
    }

    fun parseInlineAnnotatedString(rawText: String, isDark: Boolean = false): AnnotatedString {
        if (rawText.isEmpty()) return AnnotatedString("")
        val text = Normalizer.normalize(rawText, Normalizer.Form.NFC)
        return buildAnnotatedString {
            var i = 0
            while (i < text.length) {
                if (text.startsWith("[mau:", startIndex = i)) {
                    val match = colorOpenTagRegex.find(text.substring(i))
                    if (match != null) {
                        val openTag = match.value
                        val colorKey = match.groupValues[1]
                        val richColor = RichTextColor.fromKey(colorKey)
                        val innerStart = i + openTag.length
                        val closeIdx = text.indexOf(COLOR_CLOSE_TAG, startIndex = innerStart, ignoreCase = true)
                        if (closeIdx >= innerStart) {
                            val inner = text.substring(innerStart, closeIdx)
                            val spanStart = length
                            append(parseInlineAnnotatedString(inner, isDark = isDark))
                            if (richColor != null && length > spanStart) {
                                addStyle(
                                    style = SpanStyle(color = richColor.colorFor(isDark)),
                                    start = spanStart,
                                    end = length
                                )
                            }
                            i = closeIdx + COLOR_CLOSE_TAG.length
                            continue
                        }
                    }
                }
                if (i + 1 < text.length && text[i] == '*' && text[i + 1] == '*') {
                    val closeIdx = text.indexOf("**", startIndex = i + 2)
                    if (closeIdx > i + 2) {
                        val inner = text.substring(i + 2, closeIdx)
                        val startPos = length
                        append(parseInlineAnnotatedString(inner, isDark = isDark))
                        addStyle(
                            style = SpanStyle(fontWeight = FontWeight.Bold),
                            start = startPos,
                            end = length
                        )
                        i = closeIdx + 2
                        continue
                    }
                }
                if (text[i] == '*') {
                    val closeIdx = findClosingSingleAsterisk(text, startIndex = i + 1)
                    if (closeIdx > i + 1) {
                        val inner = text.substring(i + 1, closeIdx)
                        val startPos = length
                        append(parseInlineAnnotatedString(inner, isDark = isDark))
                        addStyle(
                            style = SpanStyle(fontStyle = FontStyle.Italic),
                            start = startPos,
                            end = length
                        )
                        i = closeIdx + 1
                        continue
                    }
                }
                append(text[i])
                i++
            }
        }
    }

    fun applyTextColor(value: TextFieldValue, richColor: RichTextColor): TextFieldValue {
        val text = value.text
        val selStart = minOf(value.selection.start, value.selection.end).coerceIn(0, text.length)
        val selEnd = maxOf(value.selection.start, value.selection.end).coerceIn(0, text.length)
        val stripRegex = Regex("\\[mau:[a-zA-Z]+]|\\[/mau]", RegexOption.IGNORE_CASE)

        if (richColor == RichTextColor.DEFAULT) {
            if (selStart == selEnd) return value
            val selected = text.substring(selStart, selEnd)
            val cleaned = stripRegex.replace(selected, "")
            val newText = text.substring(0, selStart) + cleaned + text.substring(selEnd)
            return TextFieldValue(
                text = newText,
                selection = TextRange(selStart, selStart + cleaned.length)
            )
        }

        val openTag = "[mau:${richColor.key}]"
        if (selStart == selEnd) {
            val inserted = "$openTag$COLOR_CLOSE_TAG"
            val newText = text.substring(0, selStart) + inserted + text.substring(selEnd)
            return TextFieldValue(
                text = newText,
                selection = TextRange(selStart + openTag.length)
            )
        }

        val selected = text.substring(selStart, selEnd)
        val cleanedSelected = stripRegex.replace(selected, "")
        val wrapped = "$openTag$cleanedSelected$COLOR_CLOSE_TAG"
        val newText = text.substring(0, selStart) + wrapped + text.substring(selEnd)
        return TextFieldValue(
            text = newText,
            selection = TextRange(selStart + openTag.length, selStart + openTag.length + cleanedSelected.length)
        )
    }

    private fun findClosingSingleAsterisk(text: String, startIndex: Int): Int {
        var idx = startIndex
        while (idx < text.length) {
            if (text[idx] == '*') {
                val nextIsStar = idx + 1 < text.length && text[idx + 1] == '*'
                val prevIsStar = idx > 0 && text[idx - 1] == '*'
                if (!nextIsStar && !prevIsStar) {
                    return idx
                }
                if (nextIsStar) {
                    idx += 2
                    continue
                }
            }
            if (text[idx] == '\n') return -1
            idx++
        }
        return -1
    }

    fun extractInlineImageIndices(rawText: String): Set<Int> {
        if (rawText.isBlank()) return emptySet()
        return parseBlocks(rawText)
            .filterIsInstance<RichTextBlock.InlineImage>()
            .map { it.oneBasedIndex }
            .toSet()
    }

    fun toPlainPreviewText(rawText: String): String {
        if (rawText.isBlank()) return ""
        val blocks = parseBlocks(rawText)
        if (blocks.isEmpty()) return rawText.trim()
        return blocks.mapNotNull { block ->
            when (block) {
                is RichTextBlock.Heading -> parseInlineAnnotatedString(block.text).text
                is RichTextBlock.Quote -> "“${parseInlineAnnotatedString(block.text).text}”"
                is RichTextBlock.Bullet -> "• ${parseInlineAnnotatedString(block.text).text}"
                is RichTextBlock.Paragraph -> parseInlineAnnotatedString(block.text).text
                is RichTextBlock.Divider -> null
                is RichTextBlock.InlineImage -> null
            }
        }.joinToString("\n")
    }

    fun countWords(rawText: String): WordCountStats {
        val plain = toPlainPreviewText(rawText)
        if (plain.isBlank()) return WordCountStats(wordCount = 0, estimatedMinutes = 0)
        val count = plain
            .split(whitespaceRegex)
            .count { token -> token.any { it.isLetterOrDigit() } }
        val minutes = if (count == 0) 0 else ceil(count / 200.0).toInt().coerceAtLeast(1)
        return WordCountStats(wordCount = count, estimatedMinutes = minutes)
    }

    fun formatFeedWordMeta(rawText: String): String? {
        val stats = countWords(rawText)
        if (stats.wordCount < 25) return null
        return if (stats.wordCount >= 180) {
            "${stats.wordCount} từ • ${stats.estimatedMinutes} phút đọc"
        } else {
            "${stats.wordCount} từ"
        }
    }

    fun applyInlineWrap(value: TextFieldValue, marker: String): TextFieldValue {
        val text = value.text
        val selStart = minOf(value.selection.start, value.selection.end).coerceIn(0, text.length)
        val selEnd = maxOf(value.selection.start, value.selection.end).coerceIn(0, text.length)

        if (selStart == selEnd) {
            val inserted = "$marker$marker"
            val newText = text.substring(0, selStart) + inserted + text.substring(selEnd)
            val cursor = selStart + marker.length
            return TextFieldValue(
                text = newText,
                selection = TextRange(cursor)
            )
        }

        val selected = text.substring(selStart, selEnd)
        val canUnwrapInner = selected.length > marker.length * 2 &&
            selected.startsWith(marker) &&
            selected.endsWith(marker)
        if (canUnwrapInner) {
            val unwrapped = selected.substring(marker.length, selected.length - marker.length)
            val newText = text.substring(0, selStart) + unwrapped + text.substring(selEnd)
            return TextFieldValue(
                text = newText,
                selection = TextRange(selStart, selStart + unwrapped.length)
            )
        }

        val hasOuterPrefix = selStart >= marker.length &&
            text.substring(selStart - marker.length, selStart) == marker
        val hasOuterSuffix = selEnd + marker.length <= text.length &&
            text.substring(selEnd, selEnd + marker.length) == marker
        if (hasOuterPrefix && hasOuterSuffix) {
            val newText = text.substring(0, selStart - marker.length) +
                selected +
                text.substring(selEnd + marker.length)
            val newStart = selStart - marker.length
            return TextFieldValue(
                text = newText,
                selection = TextRange(newStart, newStart + selected.length)
            )
        }

        val newText = text.substring(0, selStart) + marker + selected + marker + text.substring(selEnd)
        return TextFieldValue(
            text = newText,
            selection = TextRange(selStart + marker.length, selEnd + marker.length)
        )
    }

    fun toggleLinePrefix(value: TextFieldValue, prefix: String): TextFieldValue {
        val text = value.text
        val selStart = minOf(value.selection.start, value.selection.end).coerceIn(0, text.length)
        val selEnd = maxOf(value.selection.start, value.selection.end).coerceIn(0, text.length)

        val lineStart = text.lastIndexOf('\n', (selStart - 1).coerceAtLeast(0)).let { idx ->
            if (selStart == 0 || idx < 0) 0 else idx + 1
        }
        val lineEnd = text.indexOf('\n', selEnd).let { idx ->
            if (idx < 0) text.length else idx
        }

        val blockSlice = text.substring(lineStart, lineEnd)
        val lines = blockSlice.split('\n')
        val knownPrefixes = listOf("## ", "# ", "> ", "- ")
        val allHaveTargetPrefix = lines.all { it.startsWith(prefix) }

        val updatedLines = lines.map { line ->
            if (allHaveTargetPrefix) {
                line.removePrefix(prefix)
            } else {
                val stripped = knownPrefixes.firstOrNull { line.startsWith(it) }
                    ?.let { line.removePrefix(it) }
                    ?: line
                prefix + stripped
            }
        }

        val replaced = updatedLines.joinToString("\n")
        val newText = text.substring(0, lineStart) + replaced + text.substring(lineEnd)
        val delta = replaced.length - blockSlice.length
        val newCursor = (selEnd + delta).coerceIn(lineStart, lineStart + replaced.length)
        return TextFieldValue(
            text = newText,
            selection = TextRange(newCursor)
        )
    }

    fun insertBlockSnippet(value: TextFieldValue, snippet: String): TextFieldValue {
        val text = value.text
        val cursor = value.selection.end.coerceIn(0, text.length)
        val before = text.substring(0, cursor)
        val after = text.substring(cursor)
        val leadingNewlines = when {
            before.isEmpty() -> ""
            before.endsWith("\n\n") -> ""
            before.endsWith("\n") -> "\n"
            else -> "\n\n"
        }
        val trailingNewlines = when {
            after.isEmpty() -> "\n\n"
            after.startsWith("\n\n") -> ""
            after.startsWith("\n") -> "\n"
            else -> "\n\n"
        }
        val inserted = leadingNewlines + snippet + trailingNewlines
        val newText = before + inserted + after
        val newCursor = (before.length + inserted.length).coerceIn(0, newText.length)
        return TextFieldValue(
            text = newText,
            selection = TextRange(newCursor)
        )
    }

    private val inlineImageMarkerRegex = Regex(
        "^!\\[([^\\]]*)\\]\\(anh:(\\d+)(?:\\|([a-zA-Z_\\-/0-9]+))?(?:\\|([a-zA-Z_\\-/0-9]+))?\\)$",
        RegexOption.IGNORE_CASE
    )

    fun parseInlineImageMarkerLine(line: String): RichTextBlock.InlineImage? {
        val match = inlineImageMarkerRegex.matchEntire(line.trim()) ?: return null
        val index = match.groupValues[2].toIntOrNull() ?: return null
        if (index < 1) return null
        val caption = match.groupValues[1].trim()
        val alignKey = match.groupValues.getOrNull(3)?.takeIf { it.isNotBlank() }
        val widthKey = match.groupValues.getOrNull(4)?.takeIf { it.isNotBlank() }
        return RichTextBlock.InlineImage(
            oneBasedIndex = index,
            caption = caption,
            alignment = InlineImageAlign.fromKey(alignKey),
            width = InlineImageWidth.fromKey(widthKey)
        )
    }

    fun formatInlineImageMarker(
        oneBasedIndex: Int,
        caption: String,
        alignment: InlineImageAlign = InlineImageAlign.CENTER,
        width: InlineImageWidth = InlineImageWidth.FULL
    ): String {
        val safeCaption = caption.replace('[', '(').replace(']', ')').trim()
        return if (alignment == InlineImageAlign.CENTER && width == InlineImageWidth.FULL) {
            "![$safeCaption](anh:$oneBasedIndex)"
        } else {
            "![$safeCaption](anh:$oneBasedIndex|${alignment.key}|${width.key})"
        }
    }

    fun insertInlineImageMarker(
        value: TextFieldValue,
        oneBasedIndex: Int,
        caption: String = "Chú thích ảnh",
        alignment: InlineImageAlign = InlineImageAlign.CENTER,
        width: InlineImageWidth = InlineImageWidth.FULL
    ): TextFieldValue {
        return insertBlockSnippet(
            value,
            formatInlineImageMarker(oneBasedIndex, caption, alignment, width)
        )
    }

    val writingTemplates: List<WritingTemplate> = listOf(
        WritingTemplate(
            id = "essay",
            label = "Tản văn",
            body = "> Một câu mở đầu hoặc dòng suy ngẫm...\n\nHôm nay,\n\n---\n\nĐiều đọng lại sau cùng là"
        ),
        WritingTemplate(
            id = "daily",
            label = "Nhật ký ngày",
            body = "## Chuyện hôm nay\n\n\n## Điều đáng nhớ\n- \n- \n\n## Một dòng gửi ngày mai\n> "
        ),
        WritingTemplate(
            id = "travel",
            label = "Chuyến đi",
            body = "## Khởi hành\n\n\n## Khoảnh khắc đẹp nhất\n\n\n---\n\n## Ghi chú nhỏ\n- Địa điểm: \n- Cảm xúc: "
        ),
        WritingTemplate(
            id = "book",
            label = "Đọc sách",
            body = "## Đoạn trích tâm đắc\n> \n\n## Suy nghĩ cá nhân\n\n"
        )
    )
}
