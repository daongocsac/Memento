package com.example.editorial

/**
 * Core domain models for the MEMENTO Editorial Engine.
 * Zero dependency on Room entities or UI screens so every module stays decoupled.
 */
object EditorialConstants {
    const val ENGINE_VERSION = 1
    const val PAGE_WIDTH = 1080
    const val PAGE_HEIGHT = 1350
    const val MIN_READABLE_BODY_PX = 23f
    const val MIN_READABLE_TWO_COL_PX = 21f
    const val DEFAULT_PADDING_X = 64
    const val FOOTER_ZONE_HEIGHT = 82
    const val RUNNING_HEADER_HEIGHT = 76
}

enum class EditorialStyleFamily(val labelVi: String) {
    CLASSIC_EDITORIAL("Cổ điển"),
    LITERARY_MAGAZINE("Văn học"),
    MODERN_EDITORIAL("Hiện đại"),
    MINIMAL_LUXURY("Tối giản"),
    FULL_BLEED_PHOTOGRAPHY("Ảnh tràn viền"),
    PHOTO_STORY("Phóng sự ảnh"),
    PHOTO_COLLAGE("Ghép ảnh"),
    MODERN_NEWSPAPER("Nhật báo"),
    TYPOGRAPHY_MAGAZINE("Nghệ thuật chữ"),
    TRAVEL_JOURNAL("Du lịch"),
    FAMILY_CHRONICLE("Gia đình"),
    ARTISTIC_POSTER("Áp phích")
}

enum class EditorialFontPair(
    val labelVi: String,
    val isSerifTitle: Boolean,
    val isSerifBody: Boolean
) {
    LORA_DISPLAY_LORA_BODY("Lora cổ điển", true, true),
    LORA_DISPLAY_SANS_BODY("Lora + Be Vietnam Pro", true, false),
    SANS_DISPLAY_LORA_BODY("Be Vietnam Pro + Lora", false, true),
    SANS_CLEAN("Be Vietnam Pro hiện đại", false, false)
}

enum class TitlePresentation {
    LEFT_BOLD,
    CENTER_CLASSIC,
    UPPERCASE_TRACKED,
    BOTTOM_OVERLAY,
    SIDE_ACCENT_BAR
}

enum class OpeningPresentation(val labelVi: String) {
    DROP_CAP("Chữ cái đầu lớn"),
    LEAD_LARGE("Đoạn dẫn cỡ lớn"),
    RULED_INTRO("Khung kẻ đường"),
    IMAGE_WITH_LEAD("Ảnh kèm đoạn dẫn"),
    MAGAZINE_DECK("Lời dẫn tạp chí")
}

enum class PageNumberStyle {
    SLASH,           // 1 / 5
    PAGE_PREFIX,     // Trang 1 / 5
    ROMAN_DASH,      // — I —
    CIRCLE_BADGE,    // ( 1 )
    EDITORIAL_FOLIO  // MEMENTO · 01
}

enum class ImageFrameStyle {
    CLEAN_RECT,
    ROUNDED_SOFT,
    HAIRLINE_BORDER,
    POLAROID_MAT,
    FULL_BLEED
}

enum class ImagePlacement(val labelVi: String) {
    CENTERED("Căn giữa"),
    LEFT_ALIGNED("Căn trái"),
    RIGHT_ALIGNED("Căn phải"),
    ABOVE_TEXT("Phía trên văn bản"),
    BELOW_TEXT("Phía dưới văn bản"),
    INTERLEAVED("Xen giữa đoạn"),
    FULL_WIDTH("Toàn chiều rộng"),
    COLLAGE("Ghép nhiều ảnh"),
    TEXT_OVERLAY("Chữ lồng trên ảnh"),
    TEXT_WRAP("Chữ bao quanh ảnh")
}

enum class PageArchetype(val labelVi: String) {
    COVER("Trang bìa"),
    OPENING("Trang mở đầu"),
    SINGLE_COLUMN("Một cột"),
    TWO_COLUMN("Hai cột báo"),
    LARGE_PHOTO("Ảnh lớn"),
    SPLIT_PHOTO_TEXT("Ảnh & chữ song song"),
    PULL_QUOTE("Trích dẫn nổi bật"),
    COLLAGE("Ghép nhiều ảnh"),
    CLOSING("Trang kết thúc")
}

enum class PhotoOrientation {
    LANDSCAPE,
    PORTRAIT,
    SQUARE
}

data class EditorialPalette(
    val backgroundArgb: Long,
    val surfaceArgb: Long,
    val inkArgb: Long,
    val mutedArgb: Long,
    val accentArgb: Long,
    val ruleArgb: Long,
    val quoteBgArgb: Long,
    val overlayScrimArgb: Long
) {
    val isDark: Boolean
        get() {
            val r = (backgroundArgb shr 16) and 0xFF
            val g = (backgroundArgb shr 8) and 0xFF
            val b = backgroundArgb and 0xFF
            return (0.299 * r + 0.587 * g + 0.114 * b) < 128.0
        }
}

data class EditorialStylePreset(
    val id: String,
    val nameVi: String,
    val descriptionVi: String,
    val family: EditorialStyleFamily,
    val palette: EditorialPalette,
    val fontPair: EditorialFontPair,
    val titlePresentation: TitlePresentation,
    val defaultOpening: OpeningPresentation,
    val preferredColumns: Int, // 1 or 2
    val imageFrameStyle: ImageFrameStyle,
    val preferredCoverPlacement: ImagePlacement,
    val pageNumberStyle: PageNumberStyle,
    val preferredCornerRadiusPx: Float = 10f,
    val mastheadText: String = "MEMENTO",
    val idealMinPhotos: Int = 0,
    val idealMaxPhotos: Int = 20,
    val favorsLongText: Boolean = false,
    val favorsLandscape: Boolean = false,
    val favorsPortrait: Boolean = false,
    val categoryHints: List<String> = emptyList()
)

data class PhotoCropSpec(
    val focusX: Float = 0.5f, // 0..1
    val focusY: Float = 0.5f, // 0..1
    val zoom: Float = 1.0f    // 1.0..2.2
) {
    fun clamped(): PhotoCropSpec = copy(
        focusX = focusX.coerceIn(0f, 1f),
        focusY = focusY.coerceIn(0f, 1f),
        zoom = zoom.coerceIn(1.0f, 2.2f)
    )
}

data class AnalyzedPhoto(
    val oneBasedIndex: Int,
    val path: String,
    val caption: String,
    val widthPx: Int,
    val heightPx: Int,
    val aspectRatio: Float,
    val orientation: PhotoOrientation,
    val isInline: Boolean
)

sealed class ContentElement {
    abstract val orderIndex: Int

    data class Heading(
        override val orderIndex: Int,
        val level: Int,
        val rawText: String
    ) : ContentElement()

    data class Paragraph(
        override val orderIndex: Int,
        val rawText: String,
        val isOpening: Boolean = false,
        val isContinuation: Boolean = false
    ) : ContentElement()

    data class Quote(
        override val orderIndex: Int,
        val rawText: String
    ) : ContentElement()

    data class Bullet(
        override val orderIndex: Int,
        val rawText: String
    ) : ContentElement()

    data class Photo(
        override val orderIndex: Int,
        val photo: AnalyzedPhoto
    ) : ContentElement()

    data class Divider(
        override val orderIndex: Int
    ) : ContentElement()
}

data class AnalyzedArticle(
    val eventId: Long,
    val title: String,
    val dateFormattedFull: String,
    val dateShort: String,
    val timeText: String?,
    val categoryName: String?,
    val sourceHash: String,
    val elements: List<ContentElement>,
    val photos: List<AnalyzedPhoto>,
    val wordCount: Int,
    val paragraphCount: Int,
    val openingCharCount: Int,
    val openingEstimatedLines: Int,
    val captionedPhotoCount: Int,
    val landscapeCount: Int,
    val portraitCount: Int,
    val squareCount: Int,
    val hasInlinePhotos: Boolean,
    val estimatedPages: Int,
    val rawTitleLength: Int
)

data class PageEditOverride(
    val pageIndex: Int, // 0-based
    val archetypeOverride: PageArchetype? = null,
    val imagePlacementOverride: ImagePlacement? = null,
    val openingStyleOverride: OpeningPresentation? = null,
    val columnCountOverride: Int? = null,
    val photoCrops: Map<String, PhotoCropSpec> = emptyMap(),
    val photoOnLeft: Boolean? = null
)

data class MagazinePageSpec(
    val pageNumber: Int, // 1-based
    val archetype: PageArchetype,
    val imagePlacement: ImagePlacement,
    val openingPresentation: OpeningPresentation,
    val columnCount: Int,
    val photoOnLeft: Boolean,
    val leadElements: List<ContentElement> = emptyList(),
    val photos: List<AnalyzedPhoto> = emptyList(),
    val trailingElements: List<ContentElement> = emptyList(),
    val photoCrops: Map<String, PhotoCropSpec> = emptyMap(),
    val bodyFontSizePx: Float = 28f,
    val isClosing: Boolean = false
) {
    fun allTextElements(): List<ContentElement> = leadElements + trailingElements
}

data class CustomColorOverrides(
    val backgroundArgb: Long? = null,
    val inkArgb: Long? = null,
    val accentArgb: Long? = null
)

data class PublicationProject(
    val projectId: String,
    val eventId: Long,
    val eventTitleSnapshot: String,
    val sourceHash: String,
    val engineVersion: Int = EditorialConstants.ENGINE_VERSION,
    val styleId: String,
    val layoutVariant: Int = 0,
    val fontPairOverride: EditorialFontPair? = null,
    val colorOverrides: CustomColorOverrides? = null,
    val pageOverrides: Map<Int, PageEditOverride> = emptyMap(),
    val totalPagesSnapshot: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class ExportImageFormat(val extension: String, val mimeType: String, val labelVi: String) {
    PNG("png", "image/png", "PNG (sắc nét nhất)"),
    JPEG("jpg", "image/jpeg", "JPEG (nhẹ dung lượng)")
}

data class EditorialExportResult(
    val successCount: Int,
    val failedCount: Int,
    val messageVi: String,
    val exportedFiles: List<java.io.File> = emptyList()
)

/**
 * Pure text measurement contract enabling exact pagination with Android StaticLayout
 * in production and deterministic JVM measurement inside unit tests.
 */
interface EditorialTextMeasurer {
    fun measureElementHeight(
        element: ContentElement,
        widthPx: Int,
        fontSizePx: Float,
        fontPair: EditorialFontPair,
        isOpeningDropCap: Boolean = false
    ): Int

    fun measureHeadlineHeight(
        title: String,
        widthPx: Int,
        fontSizePx: Float,
        fontPair: EditorialFontPair,
        uppercase: Boolean
    ): Int

    fun measureCaptionHeight(
        caption: String,
        widthPx: Int,
        fontPair: EditorialFontPair
    ): Int

    fun estimateLineCount(
        rawText: String,
        widthPx: Int,
        fontSizePx: Float,
        fontPair: EditorialFontPair
    ): Int

    fun splitParagraphToFit(
        rawText: String,
        widthPx: Int,
        maxHeightPx: Int,
        fontSizePx: Float,
        fontPair: EditorialFontPair,
        isContinuation: Boolean
    ): Pair<String, String>
}
