package com.example

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.components.shouldFloatInlineImage
import com.example.ui.components.splitAnnotatedStringAtWordBoundary
import com.example.util.InlineImageAlign
import com.example.util.InlineImageWidth
import com.example.util.MementoRichText
import com.example.util.RichTextBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MementoMagazineWrapUnitTest {

    @Test
    fun legacyInlineImageMarker_parsesAsCenterFullAndFormatsBackToLegacy() {
        val parsed = MementoRichText.parseInlineImageMarkerLine("![Nắng sớm trên đồi](anh:1)")
        assertNotNull(parsed)
        assertEquals(1, parsed?.oneBasedIndex)
        assertEquals("Nắng sớm trên đồi", parsed?.caption)
        assertEquals(InlineImageAlign.CENTER, parsed?.alignment)
        assertEquals(InlineImageWidth.FULL, parsed?.width)
        assertFalse(parsed?.prefersTextWrap ?: true)

        val formatted = MementoRichText.formatInlineImageMarker(
            oneBasedIndex = 1,
            caption = "Nắng sớm trên đồi",
            alignment = InlineImageAlign.CENTER,
            width = InlineImageWidth.FULL
        )
        assertEquals("![Nắng sớm trên đồi](anh:1)", formatted)
    }

    @Test
    fun extendedInlineImageMarkers_roundTripAllLayoutsAndCaptions() {
        val cases = listOf(
            Triple(InlineImageAlign.LEFT, InlineImageWidth.THIRD, "![Góc phố nhỏ](anh:2|left|third)"),
            Triple(InlineImageAlign.LEFT, InlineImageWidth.HALF, "![Cà phê sáng](anh:3|left|half)"),
            Triple(InlineImageAlign.RIGHT, InlineImageWidth.THIRD, "![Bình hoa](anh:4|right|third)"),
            Triple(InlineImageAlign.RIGHT, InlineImageWidth.HALF, "![Trang sách cũ](anh:5|right|half)"),
            Triple(InlineImageAlign.CENTER, InlineImageWidth.TWO_THIRD, "![Chiều thu](anh:6|center|two_third)"),
            Triple(InlineImageAlign.LEFT, InlineImageWidth.FULL, "![Toàn cảnh](anh:7|left|full)")
        )

        cases.forEachIndexed { idx, (align, width, expectedMarker) ->
            val oneBased = idx + 2
            val parsed = MementoRichText.parseInlineImageMarkerLine(expectedMarker)
            assertNotNull("Failed to parse $expectedMarker", parsed)
            assertEquals(oneBased, parsed?.oneBasedIndex)
            assertEquals(align, parsed?.alignment)
            assertEquals(width, parsed?.width)

            val formatted = MementoRichText.formatInlineImageMarker(
                oneBasedIndex = oneBased,
                caption = parsed?.caption.orEmpty(),
                alignment = align,
                width = width
            )
            assertEquals(expectedMarker, formatted)

            val expectedWrap = (align == InlineImageAlign.LEFT || align == InlineImageAlign.RIGHT) &&
                (width == InlineImageWidth.THIRD || width == InlineImageWidth.HALF)
            assertEquals(expectedWrap, parsed?.prefersTextWrap)
        }
    }

    @Test
    fun parseBlocks_keepsLegacyAndExtendedImagesWithSurroundingParagraphs() {
        val raw = """
            Đoạn mở đầu của bài viết.

            ![Kỷ niệm](anh:1|left|half)

            Đây là đoạn văn sẽ chạy bên cạnh bức ảnh bên trái.

            ![Ảnh cũ](anh:2)

            Đoạn kết thúc bài viết.
        """.trimIndent()

        val blocks = MementoRichText.parseBlocks(raw)
        assertEquals(5, blocks.size)
        val firstPhoto = blocks[1] as RichTextBlock.InlineImage
        assertEquals(1, firstPhoto.oneBasedIndex)
        assertEquals(InlineImageAlign.LEFT, firstPhoto.alignment)
        assertEquals(InlineImageWidth.HALF, firstPhoto.width)
        assertTrue(firstPhoto.prefersTextWrap)

        val secondPhoto = blocks[3] as RichTextBlock.InlineImage
        assertEquals(2, secondPhoto.oneBasedIndex)
        assertEquals(InlineImageAlign.CENTER, secondPhoto.alignment)
        assertEquals(InlineImageWidth.FULL, secondPhoto.width)
        assertFalse(secondPhoto.prefersTextWrap)
    }

    @Test
    fun shouldFloatInlineImage_respectsAlignmentWidthScreenAndFontScale() {
        // Standard phone reading container width (328.dp - 368.dp)
        assertTrue(shouldFloatInlineImage(InlineImageAlign.LEFT, InlineImageWidth.HALF, 328f, 1.0f))
        assertTrue(shouldFloatInlineImage(InlineImageAlign.RIGHT, InlineImageWidth.HALF, 368f, 1.0f))
        assertTrue(shouldFloatInlineImage(InlineImageAlign.LEFT, InlineImageWidth.THIRD, 328f, 1.0f))
        assertTrue(shouldFloatInlineImage(InlineImageAlign.RIGHT, InlineImageWidth.THIRD, 328f, 1.4f))

        // Center, 2/3 and Full never float
        assertFalse(shouldFloatInlineImage(InlineImageAlign.CENTER, InlineImageWidth.HALF, 400f, 1.0f))
        assertFalse(shouldFloatInlineImage(InlineImageAlign.CENTER, InlineImageWidth.THIRD, 400f, 1.0f))
        assertFalse(shouldFloatInlineImage(InlineImageAlign.LEFT, InlineImageWidth.TWO_THIRD, 400f, 1.0f))
        assertFalse(shouldFloatInlineImage(InlineImageAlign.RIGHT, InlineImageWidth.FULL, 400f, 1.0f))

        // Narrow screen falls back to full width
        assertFalse(shouldFloatInlineImage(InlineImageAlign.LEFT, InlineImageWidth.HALF, 260f, 1.0f))
        assertFalse(shouldFloatInlineImage(InlineImageAlign.RIGHT, InlineImageWidth.THIRD, 260f, 1.0f))

        // Large system font scale falls back to full width when side column becomes unreadable
        assertFalse(shouldFloatInlineImage(InlineImageAlign.LEFT, InlineImageWidth.HALF, 328f, 1.3f))
        assertFalse(shouldFloatInlineImage(InlineImageAlign.RIGHT, InlineImageWidth.HALF, 368f, 1.5f))
        assertFalse(shouldFloatInlineImage(InlineImageAlign.LEFT, InlineImageWidth.THIRD, 328f, 1.6f))
    }

    @Test
    fun splitAnnotatedStringAtWordBoundary_neverCutsVietnameseWordsAndPreservesStyles() {
        val annotated = MementoRichText.parseInlineAnnotatedString(
            "Buổi sáng **thật yên bình** giữa *con phố nhỏ* đầy nắng ấm."
        )
        // Index inside "bình" (plain text: "Buổi sáng thật yên bình giữa con phố nhỏ đầy nắng ấm.")
        val plain = annotated.text
        val middleOfWord = plain.indexOf("bình") + 2
        val (beside, below) = splitAnnotatedStringAtWordBoundary(annotated, middleOfWord)

        assertEquals("Buổi sáng thật yên", beside.text)
        assertEquals("bình giữa con phố nhỏ đầy nắng ấm.", below.text)

        // Verify bold span survives on both sides of the split
        val boldOnBeside = beside.spanStyles.any {
            it.item.fontWeight == FontWeight.Bold &&
                beside.text.substring(it.start, it.end) == "thật yên"
        }
        val boldOnBelow = below.spanStyles.any {
            it.item.fontWeight == FontWeight.Bold &&
                below.text.substring(it.start, it.end) == "bình"
        }
        val italicOnBelow = below.spanStyles.any {
            it.item.fontStyle == FontStyle.Italic &&
                below.text.substring(it.start, it.end) == "con phố nhỏ"
        }

        assertTrue("Bold span should remain on beside half: ${beside.spanStyles}", boldOnBeside)
        assertTrue("Bold span should remain on below half: ${below.spanStyles}", boldOnBelow)
        assertTrue("Italic span should remain on below half: ${below.spanStyles}", italicOnBelow)
    }

    @Test
    fun splitAnnotatedStringAtWordBoundary_handlesEdgeBoundsSafely() {
        val sample = MementoRichText.parseInlineAnnotatedString("Một câu tiếng Việt ngắn.")
        val (emptyLeft, fullRight) = splitAnnotatedStringAtWordBoundary(sample, 0)
        assertEquals("", emptyLeft.text)
        assertEquals(sample.text, fullRight.text)

        val (fullLeft, emptyRight) = splitAnnotatedStringAtWordBoundary(sample, sample.length + 10)
        assertEquals(sample.text, fullLeft.text)
        assertEquals("", emptyRight.text)
    }
}
