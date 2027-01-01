package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CategoryEntity
import com.example.data.local.EventEntity
import com.example.data.local.EventWithCategory
import com.example.editorial.AndroidTextMeasurer
import com.example.editorial.AnalyzedArticle
import com.example.editorial.AnalyzedPhoto
import com.example.editorial.ArticleAnalyzer
import com.example.editorial.BundledEditorialFonts
import com.example.editorial.ContentElement
import com.example.editorial.CustomColorOverrides
import com.example.editorial.DesignSelector
import com.example.editorial.EditorialConstants
import com.example.editorial.EditorialFontPair
import com.example.editorial.EditorialRenderer
import com.example.editorial.EditorialStyleFamily
import com.example.editorial.EditorialStyleLibrary
import com.example.editorial.ExportEngine
import com.example.editorial.ExportImageFormat
import com.example.editorial.ImagePlacement
import com.example.editorial.LayoutPlanner
import com.example.editorial.MagazinePageSpec
import com.example.editorial.OpeningPresentation
import com.example.editorial.PageArchetype
import com.example.editorial.PageEditOverride
import com.example.editorial.PhotoCropSpec
import com.example.editorial.PhotoOrientation
import com.example.editorial.PublicationManager
import com.example.editorial.PublicationProject
import com.example.util.MementoRichText
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EditorialEngineTest {

    private lateinit var context: Context
    private lateinit var fonts: BundledEditorialFonts
    private lateinit var measurer: AndroidTextMeasurer
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        fonts = BundledEditorialFonts(context)
        measurer = AndroidTextMeasurer(fonts, isDarkBg = false)
        tempDir = File(context.cacheDir, "editorial_test_${System.nanoTime()}").apply { mkdirs() }
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    private fun createTempPhoto(name: String, width: Int, height: Int, color: Int): File {
        val file = File(tempDir, name)
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawColor(color)
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
        }
        bmp.recycle()
        return file
    }

    private fun fakePhoto(
        index: Int,
        width: Int = 1200,
        height: Int = 900,
        caption: String = "",
        isInline: Boolean = false
    ): AnalyzedPhoto {
        val ratio = width.toFloat() / height.toFloat()
        return AnalyzedPhoto(
            oneBasedIndex = index,
            path = File(tempDir, "photo_$index.jpg").absolutePath,
            caption = caption,
            widthPx = width,
            heightPx = height,
            aspectRatio = ratio,
            orientation = ArticleAnalyzer.classifyOrientation(ratio),
            isInline = isInline
        )
    }

    private fun normalizeForContentCheck(raw: String): String {
        val plain = MementoRichText.parseInlineAnnotatedString(raw, isDark = false).text
        return plain.replace(Regex("\\s+"), " ").trim()
    }

    private fun assertZeroContentLossAndExactOrder(
        article: AnalyzedArticle,
        pages: List<MagazinePageSpec>
    ) {
        assertTrue("Phải có ít nhất 1 trang", pages.isNotEmpty())

        // Sequential page numbers 1..N
        pages.forEachIndexed { idx, page ->
            assertEquals("Số trang phải liên tiếp", idx + 1, page.pageNumber)
            assertTrue(
                "Cỡ chữ phải đạt chuẩn dễ đọc (>= ${EditorialConstants.MIN_READABLE_TWO_COL_PX}px), thực tế: ${page.bodyFontSizePx}",
                page.bodyFontSizePx >= EditorialConstants.MIN_READABLE_TWO_COL_PX
            )
        }

        // Verify all original text tokens appear in exact order without loss
        val originalTokens = article.elements
            .filter {
                it is ContentElement.Heading ||
                    it is ContentElement.Paragraph ||
                    it is ContentElement.Quote ||
                    it is ContentElement.Bullet
            }
            .flatMap { el ->
                val text = when (el) {
                    is ContentElement.Heading -> el.rawText
                    is ContentElement.Paragraph -> el.rawText
                    is ContentElement.Quote -> el.rawText
                    is ContentElement.Bullet -> el.rawText
                    else -> ""
                }
                normalizeForContentCheck(text).split(' ').filter { it.isNotBlank() }
            }

        val paginatedTokens = pages.flatMap { page ->
            page.allTextElements().flatMap { el ->
                val text = when (el) {
                    is ContentElement.Heading -> el.rawText
                    is ContentElement.Paragraph -> el.rawText
                    is ContentElement.Quote -> el.rawText
                    is ContentElement.Bullet -> el.rawText
                    else -> ""
                }
                normalizeForContentCheck(text).split(' ').filter { it.isNotBlank() }
            }
        }

        assertEquals(
            "Nội dung gốc phải được bảo toàn tuyệt đối (số từ & thứ tự y nguyên). Original=${originalTokens.size}, Paginated=${paginatedTokens.size}",
            originalTokens,
            paginatedTokens
        )

        // Verify all photos present exactly once with original captions preserved
        val originalPhotos = article.photos.map { it.path to it.caption }
        val paginatedPhotos = pages.flatMap { it.photos }.map { it.path to it.caption }
        assertEquals("Không được mất hoặc nhân đôi ảnh", originalPhotos.size, paginatedPhotos.size)
        assertEquals("Tập ảnh và chú thích phải khớp hoàn toàn", originalPhotos.toSet(), paginatedPhotos.toSet())
        assertEquals(
            "Không được có ảnh trùng lặp ngoài ý muốn",
            paginatedPhotos.map { it.first }.distinct().size,
            paginatedPhotos.size
        )
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Style Library & Fonts Verification
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    fun styleLibrary_has24DistinctPresetsAcrossAll12Families() {
        val presets = EditorialStyleLibrary.allPresets
        assertEquals("Phải có đúng 24 mẫu phong cách", 24, presets.size)
        assertEquals("Tất cả ID mẫu phải duy nhất", 24, presets.map { it.id }.distinct().size)

        val coveredFamilies = presets.map { it.family }.toSet()
        assertEquals(
            "Phải bao phủ đủ 12 nhóm phong cách tạp chí",
            EditorialStyleFamily.entries.toSet(),
            coveredFamilies
        )
        assertNotNull(fonts.lora)
        assertNotNull(fonts.sans)
        assertNotNull(fonts.loraBold)
        assertNotNull(fonts.sansItalic)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Mandatory Section XIV Test Suite: 8 Datasets
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Deterministic JVM measurer using realistic Lora/Be Vietnam Pro glyph metrics
     * (avg char width ~0.52em, line height ~1.34em) to verify true multi-page pagination
     * independent of Robolectric's stubbed StaticLayout font metrics.
     */
    private class RealisticMetricsMeasurer : com.example.editorial.EditorialTextMeasurer {
        private fun linesFor(text: String, widthPx: Int, fontSizePx: Float): Int {
            val plain = MementoRichText.parseInlineAnnotatedString(text, false).text.trim()
            if (plain.isEmpty()) return 0
            val charsPerLine = (widthPx / (fontSizePx * 0.52f)).toInt().coerceAtLeast(12)
            return kotlin.math.ceil(plain.length.toDouble() / charsPerLine).toInt().coerceAtLeast(1)
        }

        override fun measureElementHeight(
            element: ContentElement,
            widthPx: Int,
            fontSizePx: Float,
            fontPair: EditorialFontPair,
            isOpeningDropCap: Boolean
        ): Int = when (element) {
            is ContentElement.Divider -> 38
            is ContentElement.Photo -> 0
            is ContentElement.Heading -> (linesFor(element.rawText, widthPx, fontSizePx + 6f) * (fontSizePx + 14f)).toInt() + 28
            is ContentElement.Quote -> (linesFor(element.rawText, (widthPx - 60).coerceAtLeast(60), fontSizePx + 1f) * (fontSizePx * 1.4f)).toInt() + 68
            is ContentElement.Bullet -> (linesFor(element.rawText, (widthPx - 32).coerceAtLeast(60), fontSizePx) * (fontSizePx * 1.38f)).toInt() + 14
            is ContentElement.Paragraph -> (linesFor(element.rawText, widthPx, fontSizePx) * (fontSizePx * 1.38f)).toInt() + 16
        }

        override fun measureHeadlineHeight(title: String, widthPx: Int, fontSizePx: Float, fontPair: EditorialFontPair, uppercase: Boolean): Int =
            (linesFor(if (uppercase) title.uppercase() else title, widthPx, fontSizePx) * (fontSizePx * 1.18f)).toInt()

        override fun measureCaptionHeight(caption: String, widthPx: Int, fontPair: EditorialFontPair): Int =
            if (caption.isBlank()) 0 else (linesFor(caption, (widthPx - 18).coerceAtLeast(40), 20f) * 26f).toInt() + 16

        override fun estimateLineCount(rawText: String, widthPx: Int, fontSizePx: Float, fontPair: EditorialFontPair): Int =
            linesFor(rawText, widthPx, fontSizePx)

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
            val lineH = fontSizePx * 1.38f
            val maxLines = (maxHeightPx / lineH).toInt()
            val totalLines = linesFor(trimmed, widthPx, fontSizePx)
            if (totalLines <= maxLines || totalLines <= 2) return trimmed to ""
            if (maxLines < 2) return "" to trimmed
            val usableLines = if (totalLines - maxLines < 2 && maxLines >= 3) maxLines - 1 else maxLines
            val charsPerLine = (widthPx / (fontSizePx * 0.52f)).toInt().coerceAtLeast(12)
            val approxIdx = (usableLines * charsPerLine).coerceIn(1, trimmed.length - 1)
            return com.example.util.MagazineLayoutPlanner.splitParagraphAtSentence(trimmed, approxIdx)
        }
    }

    @Test
    fun dataset1_shortArticle_onePhoto() {
        val desc = """
            Buổi sáng ở Đà Lạt thật yên bình. Sương còn vương trên những tán thông và ly cà phê phin bốc khói nhẹ bên hiên gỗ.
            ![Sương sớm trên đồi thông](anh:1)
        """.trimIndent()
        val article = ArticleAnalyzer.analyzeRaw(
            eventId = 101L,
            title = "Sáng Đà Lạt",
            description = desc,
            dateFormattedFull = "Thứ Bảy, 20/12/2026",
            dateShort = "20/12/2026",
            categoryName = "Du lịch",
            photos = listOf(fakePhoto(1, 1600, 1066, "Sương sớm trên đồi thông", isInline = true))
        )
        assertTrue("Ảnh nội tuyến phải được nhận diện", article.hasInlinePhotos)
        assertEquals("Chú thích ảnh phải giữ nguyên", "Sương sớm trên đồi thông", article.photos.first().caption)
        val style = DesignSelector.selectBestStyle(article).preset
        val plan = LayoutPlanner.buildPlan(article, style, measurer)

        assertZeroContentLossAndExactOrder(article, plan.pages)
        assertEquals(PageArchetype.COVER, plan.pages.first().archetype)
    }

    @Test
    fun dataset2_longArticle_onePhoto() {
        val paragraphs = (1..14).map { idx ->
            "Đoạn văn số $idx ghi lại hành trình dài đi qua những con đường ven biển lộng gió, nơi ánh nắng chiều chiếu nghiêng qua từng mái ngói cũ kỹ và tiếng sóng vỗ đều đặn vào ghềnh đá như nhịp thở chậm rãi của mùa hè."
        }
        val desc = buildString {
            append("## Hành trình phương Nam\n\n")
            paragraphs.forEachIndexed { idx, p ->
                append(p).append("\n\n")
                if (idx == 4) append("![Bờ biển lúc hoàng hôn buông xuống](anh:1)\n\n")
            }
        }
        val article = ArticleAnalyzer.analyzeRaw(
            eventId = 102L,
            title = "Hành trình dài qua miền cát trắng",
            description = desc,
            dateFormattedFull = "Chủ Nhật, 21/12/2026",
            dateShort = "21/12/2026",
            photos = listOf(fakePhoto(1, 1600, 900, "Bờ biển lúc hoàng hôn buông xuống", isInline = true))
        )
        assertTrue(article.hasInlinePhotos)
        assertEquals("Bờ biển lúc hoàng hôn buông xuống", article.photos.first().caption)
        val style = DesignSelector.selectBestStyle(article).preset

        // Check both AndroidTextMeasurer (zero loss) and realistic glyph metrics (multi-page split)
        val androidPlan = LayoutPlanner.buildPlan(article, style, measurer)
        assertZeroContentLossAndExactOrder(article, androidPlan.pages)

        val realisticPlan = LayoutPlanner.buildPlan(article, style, RealisticMetricsMeasurer())
        assertZeroContentLossAndExactOrder(article, realisticPlan.pages)
        assertTrue("Bài dài phải tự động phân thành nhiều trang (>=3), thực tế: ${realisticPlan.pages.size}", realisticPlan.pages.size >= 3)
    }

    @Test
    fun dataset3_shortArticle_manyPhotos() {
        val desc = buildString {
            append("Chiều cuối tuần cả nhà quây quần bên bàn trà nhỏ và chụp lại vài tấm ảnh kỷ niệm.\n\n")
            append("![Góc sân ngập nắng](anh:1)\n")
            append("![Ấm trà hoa cúc](anh:2)\n")
            append("![Bánh nướng tự làm](anh:3)\n")
            append("![Cả nhà cười vui](anh:4)")
        }
        val photos = listOf(
            fakePhoto(1, 1200, 900, "Góc sân ngập nắng", isInline = true),
            fakePhoto(2, 900, 1200, "Ấm trà hoa cúc", isInline = true),
            fakePhoto(3, 1000, 1000, "Bánh nướng tự làm", isInline = true),
            fakePhoto(4, 1600, 1000, "Cả nhà cười vui", isInline = true)
        )
        val article = ArticleAnalyzer.analyzeRaw(
            eventId = 103L,
            title = "Trà chiều cùng gia đình",
            description = desc,
            dateFormattedFull = "Thứ Bảy, 22/12/2026",
            dateShort = "22/12/2026",
            categoryName = "Gia đình",
            photos = photos
        )
        val style = DesignSelector.selectBestStyle(article).preset
        val plan = LayoutPlanner.buildPlan(article, style, measurer)

        assertZeroContentLossAndExactOrder(article, plan.pages)
        assertTrue(
            "Bài nhiều ảnh liền nhau phải sinh trang ghép ảnh (COLLAGE) hoặc bố trí đầy đủ ảnh",
            plan.pages.any { it.archetype == PageArchetype.COLLAGE } || plan.pages.flatMap { it.photos }.size == 4
        )
    }

    @Test
    fun dataset4_longArticle_manyPhotos() {
        val desc = buildString {
            append("# Nhật ký chuyến đi bảy ngày\n\n")
            for (day in 1..6) {
                append("## Ngày thứ $day\n\n")
                append("Trong ngày thứ $day, chúng tôi dậy từ rất sớm để đón bình minh trên triền núi cao. Không khí lạnh trong vắt khiến mọi mệt mỏi của chặng đường dài tan biến hoàn toàn. Từng khoảnh khắc trôi qua chậm rãi, từ tiếng chim hót ríu rít đến mùi cỏ ẩm sau đêm mưa.\n\n")
                append("Buổi chiều cả nhóm ghé một quán nhỏ bên đường, trò chuyện với người dân địa phương và ghi chép lại những câu chuyện mộc mạc về cuộc sống nơi đây.\n\n")
                append("![Khoảnh khắc đáng nhớ ngày $day](anh:$day)\n\n")
            }
        }
        val photos = (1..6).map { i ->
            when (i % 3) {
                0 -> fakePhoto(i, 1000, 1000, "Khoảnh khắc đáng nhớ ngày $i", isInline = true)
                1 -> fakePhoto(i, 1600, 1000, "Khoảnh khắc đáng nhớ ngày $i", isInline = true)
                else -> fakePhoto(i, 900, 1350, "Khoảnh khắc đáng nhớ ngày $i", isInline = true)
            }
        }
        val article = ArticleAnalyzer.analyzeRaw(
            eventId = 104L,
            title = "Bảy ngày lang thang vùng cao",
            description = desc,
            dateFormattedFull = "Thứ Ba, 23/12/2026",
            dateShort = "23/12/2026",
            categoryName = "Du lịch",
            photos = photos
        )
        val style = DesignSelector.selectBestStyle(article).preset
        val plan = LayoutPlanner.buildPlan(article, style, measurer)

        assertZeroContentLossAndExactOrder(article, plan.pages)
        assertTrue("Bài dài nhiều ảnh phải có từ 4 trang trở lên", plan.pages.size >= 4)
    }

    @Test
    fun dataset5_longOpeningParagraph_neverTruncated() {
        val longOpening = "Đó là một buổi chiều mùa thu rất khác mà có lẽ nhiều năm sau nữa tôi vẫn còn nhớ rõ từng chi tiết nhỏ bé nhất: từ mùi hoa sữa thoang thoảng đầu ngõ, tiếng rao khẽ khàng phía cuối phố, ánh đèn vàng vừa bật sáng trên những ô cửa sổ nhỏ, cho đến cảm giác bình yên hiếm hoi khi cầm trên tay cuốn sổ tay đã sờn gáy và chậm rãi viết xuống những dòng suy nghĩ đầu tiên của tháng Mười. Không vội vã, không ồn ào, mọi ký ức cứ thế ùa về rõ nét và ấm áp đến lạ kỳ trong căn phòng nhỏ đầy nắng xiên qua rèm vải mỏng."
        val desc = "$longOpening\n\nVà rồi đêm xuống, thành phố trở nên tĩnh lặng hơn bao giờ hết."
        val article = ArticleAnalyzer.analyzeRaw(
            eventId = 105L,
            title = "Chiều thu đáng nhớ",
            description = desc,
            dateFormattedFull = "Thứ Tư, 24/12/2026",
            dateShort = "24/12/2026",
            photos = listOf(fakePhoto(1, 1400, 950, "Nắng chiều qua rèm cửa"))
        )
        assertTrue("Đoạn mở đầu dài phải được ước tính >= 5 dòng", article.openingEstimatedLines >= 5)

        // Test every OpeningPresentation keeps 100% of opening text
        OpeningPresentation.entries.forEach { opening ->
            val style = EditorialStyleLibrary.allPresets.first()
            val plan = LayoutPlanner.buildPlan(
                article = article,
                style = style,
                measurer = measurer,
                pageOverrides = mapOf(0 to PageEditOverride(pageIndex = 0, openingStyleOverride = opening))
            )
            assertZeroContentLossAndExactOrder(article, plan.pages)
        }
    }

    @Test
    fun dataset6_manyShortParagraphs_preservesHeadingsAndOrder() {
        val desc = buildString {
            for (i in 1..22) {
                if (i % 5 == 1) append("## Chương ${(i / 5) + 1}\n")
                append("Ghi chú ngắn số $i trong ngày bận rộn nhưng tràn đầy năng lượng tích cực.\n\n")
            }
        }
        val article = ArticleAnalyzer.analyzeRaw(
            eventId = 106L,
            title = "Những mảnh ghi chú nhỏ",
            description = desc,
            dateFormattedFull = "Thứ Năm, 25/12/2026",
            dateShort = "25/12/2026"
        )
        val style = EditorialStyleLibrary.allPresets.first { it.preferredColumns == 2 }
        val plan = LayoutPlanner.buildPlan(article, style, measurer)

        assertZeroContentLossAndExactOrder(article, plan.pages)
        // Verify no page ends with an orphaned Heading alone at the very tail
        plan.pages.forEachIndexed { idx, page ->
            if (idx < plan.pages.lastIndex) {
                val tail = page.allTextElements().lastOrNull()
                assertFalse(
                    "Tiêu đề ở trang ${page.pageNumber} không được tách rời khỏi đoạn văn kế tiếp",
                    tail is ContentElement.Heading
                )
            }
        }
    }

    @Test
    fun dataset7_mixedOrientations_andFocusedCropPreservesAspect() {
        val landscape = fakePhoto(1, 1920, 1080, "Toàn cảnh đồi chè", isInline = true)
        val portrait = fakePhoto(2, 1080, 1620, "Con dốc nhỏ", isInline = true)
        val square = fakePhoto(3, 1200, 1200, "Tách trà xanh", isInline = true)

        assertEquals(PhotoOrientation.LANDSCAPE, landscape.orientation)
        assertEquals(PhotoOrientation.PORTRAIT, portrait.orientation)
        assertEquals(PhotoOrientation.SQUARE, square.orientation)

        val desc = "Mỗi khung hình mang một góc nhìn khác.\n\n![Toàn cảnh đồi chè](anh:1)\n\n![Con dốc nhỏ](anh:2)\n\n![Tách trà xanh](anh:3)"
        val article = ArticleAnalyzer.analyzeRaw(
            eventId = 107L,
            title = "Ba góc máy",
            description = desc,
            dateFormattedFull = "Thứ Sáu, 26/12/2026",
            dateShort = "26/12/2026",
            photos = listOf(landscape, portrait, square)
        )
        assertEquals(1, article.landscapeCount)
        assertEquals(1, article.portraitCount)
        assertEquals(1, article.squareCount)

        val plan = LayoutPlanner.buildPlan(article, EditorialStyleLibrary.allPresets.first(), measurer)
        assertZeroContentLossAndExactOrder(article, plan.pages)

        // Verify computeFocusedCropRect preserves destination aspect ratio & clamps cleanly
        val dstW = 800f
        val dstH = 500f
        val cropRect = EditorialRenderer.computeFocusedCropRect(
            srcW = 1920,
            srcH = 1080,
            dstW = dstW,
            dstH = dstH,
            crop = PhotoCropSpec(focusX = 0.25f, focusY = 0.75f, zoom = 1.4f)
        )
        assertTrue(cropRect.left >= 0 && cropRect.top >= 0)
        assertTrue(cropRect.right <= 1920 && cropRect.bottom <= 1080)
        val cropRatio = cropRect.width().toFloat() / cropRect.height().toFloat()
        val targetRatio = dstW / dstH
        assertTrue("Crop phải giữ đúng tỷ lệ khung (sai số < 0.03): $cropRatio vs $targetRatio", abs(cropRatio - targetRatio) < 0.03f)
    }

    @Test
    fun dataset8_vietnameseFullDiacritics_punctuation_colors_quotes_bullets() {
        val desc = """
            # Chuyện cũ ở Hà Nội: "Nắng ấm & mưa phùn"
            Sáng sớm bước ra phố cổ, nghe rõ từng thanh âm rất đỗi thân thương: ă, â, đ, ê, ô, ơ, ư, sắc, huyền, hỏi, ngã, nặng!
            [mau:red]Mùa thu năm ấy[/mau] thật đặc biệt — không quá lạnh, chỉ vừa đủ để **chậm lại** và *lắng nghe* chính mình.
            > Ký ức là chiếc hộp nhỏ giữ lại những khoảnh khắc tưởng chừng đã trôi xa mãi.
            - Một tách cà phê trứng nóng hổi ở phố Nguyễn Hữu Huân
            - Tiếng chuông Nhà thờ Lớn ngân vang lúc bảy giờ sáng
            - Dòng người thong dong quanh hồ Hoàn Kiếm (100% yên bình!)
            ---
            ![Hồ Gươm sáng sớm — sương bảng lảng trên mặt nước](anh:1)
            Nếu có dịp quay lại, tôi vẫn muốn ngồi đúng chiếc ghế đá cũ bên hàng liễu rủ ấy.
        """.trimIndent()
        val article = ArticleAnalyzer.analyzeRaw(
            eventId = 108L,
            title = "Ký ức Hà Nội: Đẹp & Dịu Dàng!",
            description = desc,
            dateFormattedFull = "Thứ Bảy, 27/12/2026",
            dateShort = "27/12/2026",
            photos = listOf(fakePhoto(1, 1600, 1200, "Hồ Gươm sáng sớm — sương bảng lảng trên mặt nước", isInline = true))
        )
        assertEquals(1, article.captionedPhotoCount)
        assertEquals("Hồ Gươm sáng sớm — sương bảng lảng trên mặt nước", article.photos.first().caption)
        val style = EditorialStyleLibrary.allPresets.first { it.family == EditorialStyleFamily.LITERARY_MAGAZINE }
        val plan = LayoutPlanner.buildPlan(article, style, measurer)

        assertZeroContentLossAndExactOrder(article, plan.pages)
        assertTrue(plan.pages.flatMap { it.allTextElements() }.any { it is ContentElement.Quote })
        assertTrue(plan.pages.flatMap { it.allTextElements() }.any { it is ContentElement.Bullet })
    }

    // ─────────────────────────────────────────────────────────────────────────
    // DesignSelector Anti-Repetition & Scoring
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    fun designSelector_adaptsToContentAndPenalizesRecentStyles() {
        val textOnly = ArticleAnalyzer.analyzeRaw(
            eventId = 201L,
            title = "Suy ngẫm đêm khuya",
            description = "Một đoạn văn ngắn đầy suy tư nhưng không có bất kỳ bức ảnh nào đi kèm.",
            dateFormattedFull = "Chủ Nhật, 28/12/2026",
            dateShort = "28/12/2026"
        )
        val manyPhotos = ArticleAnalyzer.analyzeRaw(
            eventId = 202L,
            title = "Album cuối năm",
            description = "Những tấm ảnh đẹp nhất.\n\n![Ảnh 1](anh:1)\n![Ảnh 2](anh:2)\n![Ảnh 3](anh:3)\n![Ảnh 4](anh:4)\n![Ảnh 5](anh:5)",
            dateFormattedFull = "Chủ Nhật, 28/12/2026",
            dateShort = "28/12/2026",
            photos = (1..5).map { fakePhoto(it, 1200, 900, "Ảnh $it", isInline = true) }
        )

        val firstTextPick = DesignSelector.selectBestStyle(textOnly)
        val firstPhotoPick = DesignSelector.selectBestStyle(manyPhotos)
        assertEquals(EditorialStyleFamily.TYPOGRAPHY_MAGAZINE, firstTextPick.preset.family)
        assertEquals(EditorialStyleFamily.PHOTO_COLLAGE, firstPhotoPick.preset.family)

        // Penalize recently used style so the selector rotates to a fresh preset
        val secondPick = DesignSelector.selectBestStyle(manyPhotos, recentStyleIds = listOf(firstPhotoPick.preset.id))
        assertNotEquals("Phải tránh lặp lại ngay mẫu vừa sử dụng", firstPhotoPick.preset.id, secondPick.preset.id)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PublicationManager Offline Persistence & Stale Source Detection
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    fun publicationManager_roundTripPersistence_andStaleDetection() = runBlocking {
        val storageDir = File(tempDir, "publications")
        val manager = PublicationManager(storageDir)

        val project = PublicationProject(
            projectId = manager.newProjectId(),
            eventId = 99L,
            eventTitleSnapshot = "Chuyến đi Mộc Châu",
            sourceHash = "hash_v1_abc",
            styleId = EditorialStyleLibrary.allPresets[3].id,
            layoutVariant = 2,
            fontPairOverride = EditorialFontPair.LORA_DISPLAY_SANS_BODY,
            colorOverrides = CustomColorOverrides(
                backgroundArgb = 0xFFFAF6F0,
                inkArgb = 0xFF1F1D1A,
                accentArgb = 0xFFB85D3B
            ),
            pageOverrides = mapOf(
                0 to PageEditOverride(
                    pageIndex = 0,
                    archetypeOverride = PageArchetype.COVER,
                    imagePlacementOverride = ImagePlacement.TEXT_OVERLAY,
                    openingStyleOverride = OpeningPresentation.DROP_CAP,
                    photoCrops = mapOf("/tmp/a.jpg" to PhotoCropSpec(0.3f, 0.7f, 1.5f))
                )
            ),
            totalPagesSnapshot = 4
        )

        manager.saveProject(project)
        val loaded = manager.loadProject(project.projectId)
        assertNotNull(loaded)
        assertEquals(project.eventId, loaded!!.eventId)
        assertEquals(project.styleId, loaded.styleId)
        assertEquals(project.layoutVariant, loaded.layoutVariant)
        assertEquals(project.fontPairOverride, loaded.fontPairOverride)
        assertEquals(project.colorOverrides, loaded.colorOverrides)
        assertEquals(ImagePlacement.TEXT_OVERLAY, loaded.pageOverrides[0]?.imagePlacementOverride)
        assertEquals(1.5f, loaded.pageOverrides[0]?.photoCrops?.get("/tmp/a.jpg")?.zoom ?: 0f, 0.001f)

        assertFalse(manager.isSourceStale(loaded, "hash_v1_abc"))
        assertTrue(manager.isSourceStale(loaded, "hash_v2_modified"))

        assertEquals(1, manager.listProjectsForEvent(99L).size)
        assertTrue(manager.getRecentStyleIds().contains(project.styleId))

        assertTrue(manager.deleteProject(project.projectId))
        assertNull(manager.loadProject(project.projectId))
    }

    // ─────────────────────────────────────────────────────────────────────────
    // ArticleAnalyzer + EditorialRenderer + ExportEngine (PNG / JPEG / PDF)
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    fun rendererAndExportEngine_produceReal1080x1350ImagesAndValidPdf() = runBlocking {
        val photo1 = createTempPhoto("real_1.jpg", 1200, 800, Color.rgb(70, 120, 150))
        val photo2 = createTempPhoto("real_2.jpg", 800, 1200, Color.rgb(160, 110, 80))

        val event = EventEntity(
            id = 555L,
            title = "Mùa hoa bên hồ",
            description = "Những cánh hoa đầu mùa rơi nhẹ trên mặt nước phẳng lặng.\n\n![Mặt hồ buổi sáng](anh:1)\n\nChúng tôi ngồi rất lâu để tận hưởng trọn vẹn sự tĩnh lặng hiếm có ấy.\n\n![Con đường lát đá](anh:2)",
            eventDate = 1766000000000L,
            eventTime = "08:30",
            createdAt = 1766000000000L,
            updatedAt = 1766000000000L,
            categoryId = 1L,
            attachments = listOf(photo1.absolutePath, photo2.absolutePath)
        )
        val item = EventWithCategory(
            event = event,
            category = CategoryEntity(id = 1L, name = "Du lịch", icon = "flight", color = 0xFF4A7C59L)
        )

        val article = ArticleAnalyzer.analyze(item)
        assertEquals(2, article.photos.size)
        assertTrue(article.hasInlinePhotos)
        assertEquals(1, article.landscapeCount)
        assertEquals(1, article.portraitCount)
        assertEquals("Mặt hồ buổi sáng", article.photos[0].caption)
        assertEquals("Con đường lát đá", article.photos[1].caption)

        val style = DesignSelector.selectBestStyle(article).preset
        val plan = LayoutPlanner.buildPlan(article, style, measurer)
        assertZeroContentLossAndExactOrder(article, plan.pages)

        // Render every page at exact 1080x1350
        plan.pages.forEach { page ->
            val bmp = EditorialRenderer.renderPage(
                article = article,
                page = page,
                totalPages = plan.pages.size,
                style = style,
                palette = style.palette,
                fontPair = plan.effectiveFontPair,
                fonts = fonts
            )
            assertEquals(EditorialConstants.PAGE_WIDTH, bmp.width)
            assertEquals(EditorialConstants.PAGE_HEIGHT, bmp.height)
            bmp.recycle()
        }

        // Export PNG
        val pngRes = ExportEngine.exportPagesToCacheImages(
            context = context,
            article = article,
            pages = plan.pages,
            style = style,
            palette = style.palette,
            fontPair = plan.effectiveFontPair,
            format = ExportImageFormat.PNG
        )
        assertEquals(plan.pages.size, pngRes.successCount)
        assertEquals(0, pngRes.failedCount)
        pngRes.exportedFiles.forEach { f ->
            assertTrue("PNG phải tồn tại và khác 0 byte", f.exists() && f.length() > 1000L)
        }

        // Export JPEG (single page)
        val jpgRes = ExportEngine.exportPagesToCacheImages(
            context = context,
            article = article,
            pages = plan.pages,
            style = style,
            palette = style.palette,
            fontPair = plan.effectiveFontPair,
            format = ExportImageFormat.JPEG,
            singlePageIndex = 0
        )
        assertEquals(1, jpgRes.successCount)
        assertTrue(jpgRes.exportedFiles.first().exists() && jpgRes.exportedFiles.first().length() > 1000L)

        // Export PDF — Robolectric JVM stubs native PdfDocument so writeTo may fail gracefully on JVM;
        // verify either a real %PDF- file is produced OR ExportEngine returns a safe non-crashing error result.
        val pdfFile = File(tempDir, "test_magazine.pdf")
        val pdfRes = ExportEngine.exportPdfToFile(
            context = context,
            article = article,
            pages = plan.pages,
            style = style,
            palette = style.palette,
            fontPair = plan.effectiveFontPair,
            destinationFile = pdfFile
        )
        if (pdfRes.successCount > 0) {
            assertEquals(plan.pages.size, pdfRes.successCount)
            assertTrue("PDF phải tồn tại và có nội dung", pdfFile.exists() && pdfFile.length() > 1000L)
            val header = pdfFile.inputStream().use { ins ->
                val buf = ByteArray(5)
                ins.read(buf)
                String(buf, Charsets.US_ASCII)
            }
            assertEquals("Tệp PDF phải có chữ ký %PDF-", "%PDF-", header)
        } else {
            assertEquals("Lỗi PDF phải được bắt gọn không crash", plan.pages.size, pdfRes.failedCount)
            assertTrue(pdfRes.messageVi.isNotBlank())
        }
    }

    @Test
    fun v2_all12CoverTemplates_5NewFonts_A4ColumnsAndAnchors_renderWithoutCrash() = runBlocking {
        // 1. All 12 distinct cover templates must be covered by the 24 presets
        val templates = EditorialStyleLibrary.allPresets.map { it.coverTemplate }.toSet()
        assertEquals(
            "24 mẫu phải sử dụng đủ 12 kiến trúc bìa tạp chí khác biệt",
            com.example.editorial.CoverTemplate.entries.toSet(),
            templates
        )

        // 2. All 5 newly installed Vietnamese display fonts load cleanly
        assertNotNull(fonts.playfair)
        assertNotNull(fonts.oswald)
        assertNotNull(fonts.merriweather)
        assertNotNull(fonts.spaceGrotesk)
        assertNotNull(fonts.cormorant)

        val photo = createTempPhoto("v2_photo.jpg", 1200, 900, Color.rgb(90, 130, 110))
        val article = ArticleAnalyzer.analyzeRaw(
            eventId = 777L,
            title = "Kiến trúc tạp chí A4",
            description = "Một buổi sáng mùa thu tuyệt đẹp trên cao nguyên.\n\n![Sương sớm](anh:1)\n\n> Tạp chí đẹp nằm ở nhịp điệu giữa khoảng trắng, chữ và ảnh.\n\nTừng dòng chữ nối tiếp nhau qua nhiều cột báo cân đối, giữ trọn cảm xúc mộc mạc của người viết và tôn vinh trọn vẹn bức ảnh tư liệu.",
            dateFormattedFull = "Thứ Năm, 31/12/2026",
            dateShort = "31/12/2026",
            categoryName = "Du lịch",
            photos = listOf(
                AnalyzedPhoto(1, photo.absolutePath, "Sương sớm", 1200, 900, 1.33f, PhotoOrientation.LANDSCAPE, true)
            )
        )

        // 3. Every single one of the 12 CoverTemplates renders exact A4 (1240x1754) cleanly
        com.example.editorial.CoverTemplate.entries.forEach { tpl ->
            val preset = EditorialStyleLibrary.allPresets.first { it.coverTemplate == tpl }
            val plan = LayoutPlanner.buildPlan(article, preset, measurer, pageFormat = com.example.editorial.EditorialPageFormat.A4_PRINT)
            val coverBmp = EditorialRenderer.renderPage(
                article, plan.pages.first(), plan.pages.size, preset, preset.palette, plan.effectiveFontPair, fonts,
                pageFormat = com.example.editorial.EditorialPageFormat.A4_PRINT
            )
            assertEquals(com.example.editorial.EditorialPageFormat.A4_PRINT.widthPx, coverBmp.width)
            assertEquals(com.example.editorial.EditorialPageFormat.A4_PRINT.heightPx, coverBmp.height)
            coverBmp.recycle()
        }

        // 4. Verify new corner/center/2-3 span/circle anchors + 3/4/hybrid columns render cleanly
        val testStyle = EditorialStyleLibrary.allPresets.first()
        val basePlan = LayoutPlanner.buildPlan(article, testStyle, measurer, pageFormat = com.example.editorial.EditorialPageFormat.A4_PRINT)
        val anchorSamples = listOf(
            ImagePlacement.CORNER_TOP_LEFT,
            ImagePlacement.CORNER_TOP_RIGHT,
            ImagePlacement.CORNER_BOTTOM_LEFT,
            ImagePlacement.CORNER_BOTTOM_RIGHT,
            ImagePlacement.CENTER_MIDDLE,
            ImagePlacement.SPAN_TWO_THIRDS,
            ImagePlacement.CIRCLE_INSET
        )
        anchorSamples.forEach { pl ->
            val samplePage = basePlan.pages.first().copy(
                pageNumber = 2,
                archetype = PageArchetype.LARGE_PHOTO,
                imagePlacement = pl,
                columnLayout = com.example.editorial.ColumnLayoutMode.TOP_1_BOTTOM_3,
                photos = article.photos,
                trailingElements = article.elements.filterNot { it is ContentElement.Photo }
            )
            val bmp = EditorialRenderer.renderPage(
                article, samplePage, 3, testStyle, testStyle.palette, testStyle.fontPair, fonts,
                pageFormat = com.example.editorial.EditorialPageFormat.A4_PRINT
            )
            assertEquals(1240, bmp.width)
            assertEquals(1754, bmp.height)
            bmp.recycle()
        }

        // 5. Verify PublicationManager round-trips A4, columnLayoutOverride, and photoSizeOverride
        val manager = PublicationManager(File(tempDir, "pub_v2"))
        val p = PublicationProject(
            projectId = manager.newProjectId(),
            eventId = 777L,
            eventTitleSnapshot = article.title,
            sourceHash = article.sourceHash,
            styleId = testStyle.id,
            pageFormat = com.example.editorial.EditorialPageFormat.A4_PRINT,
            pageOverrides = mapOf(
                0 to PageEditOverride(
                    pageIndex = 0,
                    columnLayoutOverride = com.example.editorial.ColumnLayoutMode.FOUR,
                    photoSizeOverride = com.example.editorial.PhotoSizePreset.MEDIUM,
                    imagePlacementOverride = ImagePlacement.CORNER_TOP_RIGHT
                )
            )
        )
        manager.saveProject(p)
        val restored = manager.loadProject(p.projectId)!!
        assertEquals(com.example.editorial.EditorialPageFormat.A4_PRINT, restored.pageFormat)
        assertEquals(com.example.editorial.ColumnLayoutMode.FOUR, restored.pageOverrides[0]?.columnLayoutOverride)
        assertEquals(com.example.editorial.PhotoSizePreset.MEDIUM, restored.pageOverrides[0]?.photoSizeOverride)

        // 6. Verify ExportEngine exports selected single/subset pages in A4
        val twoPages = listOf(basePlan.pages.first(), basePlan.pages.first().copy(pageNumber = 2))
        val subsetRes = ExportEngine.exportPagesToCacheImages(
            context = context,
            article = article,
            pages = twoPages,
            style = testStyle,
            palette = testStyle.palette,
            fontPair = testStyle.fontPair,
            format = ExportImageFormat.JPEG,
            selectedPageIndices = listOf(1),
            pageFormat = com.example.editorial.EditorialPageFormat.A4_PRINT
        )
        assertEquals(1, subsetRes.successCount)
        assertTrue(subsetRes.exportedFiles.first().name.contains("_p2.jpg"))
    }
}
