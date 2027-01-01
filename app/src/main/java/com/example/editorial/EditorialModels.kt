package com.example.editorial

/**
 * Core domain models for the MEMENTO Editorial Engine.
 * Supports authentic print-magazine grids (A4 & 4:5), 12 iconic cover architectures,
 * 1–4 & split-hybrid columns, granular photo anchors (sides/corners/center/circle/span),
 * and zero-loss offline rendering.
 */
object EditorialConstants {
    const val ENGINE_VERSION = 2
    const val PAGE_WIDTH = 1080
    const val PAGE_HEIGHT = 1350
    const val A4_WIDTH = 1240
    const val A4_HEIGHT = 1754
    const val MIN_READABLE_BODY_PX = 22f
    const val MIN_READABLE_TWO_COL_PX = 20f
    const val DEFAULT_PADDING_X = 64
    const val FOOTER_ZONE_HEIGHT = 82
    const val RUNNING_HEADER_HEIGHT = 76
}

enum class EditorialPageFormat(
    val widthPx: Int,
    val heightPx: Int,
    val labelVi: String,
    val shortLabelVi: String,
    val aspectRatio: Float
) {
    A4_PRINT(
        widthPx = EditorialConstants.A4_WIDTH,
        heightPx = EditorialConstants.A4_HEIGHT,
        labelVi = "A4 in ấn (1240 × 1754)",
        shortLabelVi = "A4",
        aspectRatio = 210f / 297f
    ),
    SOCIAL_4_5(
        widthPx = EditorialConstants.PAGE_WIDTH,
        heightPx = EditorialConstants.PAGE_HEIGHT,
        labelVi = "4:5 mạng xã hội (1080 × 1350)",
        shortLabelVi = "4:5",
        aspectRatio = 4f / 5f
    )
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

/**
 * 12 genuinely distinct structural cover & page-1 architectures inspired by iconic print magazines.
 */
enum class CoverTemplate(val labelVi: String) {
    BOX_FRAME_SPINE("Khung hộp + Gáy chữ dọc"),       // Kinfolk / Minimalist A4
    VOGUE_FULLBLEED("Bìa tạp chí thời trang tràn viền"), // Vogue / Elle / Harper's Bazaar
    EDITORIAL_ANATOMY_3COL("Cặp trang 3 cột + Sapo"),  // Ngõ Lặng / ColorME Ref #1
    SWISS_MODULAR_POSTER("Lưới Thụy Sĩ khối màu"),    // Monocle / Wallpaper*
    NEWSPAPER_BROADSHEET("Trang nhất nhật báo A4"),    // NYT / The Guardian
    SPLIT_DIAGONAL_FEATURE("Cắt chéo hiện đại"),       // Lifestyle A4 Ref #2
    NATGEO_FRAME_DARK("Khung viền tối điện ảnh"),      // National Geographic / Magnum
    CEREAL_GALLERY_MAT("Khung bảo tàng trắng rộng"),   // Cereal / Aperture
    LITERARY_CHAPBOOK("Sách văn học + Thanh màu"),     // The New Yorker / Literary
    FOOD_LIFESTYLE_GRID("Tạp chí đời sống + Ảnh tròn"),// Bon Appétit Ref #2
    TYPO_MONUMENTAL("Chữ khổng lồ áp phích"),          // i-D / Dazed / Poster
    COLLAGE_SCRAPBOOK("Ghép ảnh tạp chí Zine")         // Indie Zine / Polaroid
}

/**
 * Multi-column body grid modes including hybrid top/bottom split layouts.
 */
enum class ColumnLayoutMode(
    val labelVi: String,
    val shortLabelVi: String,
    val maxColumns: Int
) {
    SINGLE("1 cột", "1 cột", 1),
    TWO("2 cột", "2 cột", 2),
    THREE("3 cột", "3 cột", 3),
    FOUR("4 cột", "4 cột", 4),
    TOP_1_BOTTOM_2("Trên 1 / Dưới 2 cột", "1→2 cột", 2),
    TOP_1_BOTTOM_3("Trên 1 / Dưới 3 cột", "1→3 cột", 3),
    TOP_2_BOTTOM_1("Trên 2 / Dưới 1 cột", "2→1 cột", 2)
}

enum class PhotoSizePreset(val labelVi: String, val widthFraction: Float) {
    SMALL("Nhỏ", 0.34f),
    MEDIUM("Vừa", 0.48f),
    LARGE("Lớn", 0.66f),
    FULL("Rộng nhất", 1.0f)
}

enum class EditorialFontPair(
    val labelVi: String,
    val isSerifTitle: Boolean,
    val isSerifBody: Boolean
) {
    PLAYFAIR_SANS("Playfair + Be Vietnam Pro", true, false),
    CORMORANT_LORA("Cormorant + Lora", true, true),
    OSWALD_SANS("Oswald + Be Vietnam Pro", false, false),
    SPACE_SANS("Space Grotesk + Be Vietnam Pro", false, false),
    MERRIWEATHER_SANS("Merriweather + Be Vietnam Pro", true, false),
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

/**
 * Rich photo placement & anchor system supporting center, side, corner, 2/3 span,
 * circular inset, interleaved, full-width, overlay, collage, and text wrap.
 */
enum class ImagePlacement(val labelVi: String) {
    CENTERED("Giữa trang"),
    CENTER_MIDDLE("Chính giữa A4"),
    LEFT_ALIGNED("Sát lề trái"),
    RIGHT_ALIGNED("Sát lề phải"),
    CORNER_TOP_LEFT("Góc trên trái"),
    CORNER_TOP_RIGHT("Góc trên phải"),
    CORNER_BOTTOM_LEFT("Góc dưới trái"),
    CORNER_BOTTOM_RIGHT("Góc dưới phải"),
    SPAN_TWO_THIRDS("Trải 2/3 cột"),
    CIRCLE_INSET("Khung tròn"),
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
    val preferredColumns: Int, // 1..4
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
    val categoryHints: List<String> = emptyList(),
    val coverTemplate: CoverTemplate = CoverTemplate.EDITORIAL_ANATOMY_3COL,
    val defaultColumnLayout: ColumnLayoutMode = when (preferredColumns) {
        4 -> ColumnLayoutMode.FOUR
        3 -> ColumnLayoutMode.THREE
        2 -> ColumnLayoutMode.TWO
        else -> ColumnLayoutMode.SINGLE
    },
    val inspirationLabel: String = ""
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
    val columnLayoutOverride: ColumnLayoutMode? = null,
    val photoSizeOverride: PhotoSizePreset? = null,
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
    val bodyFontSizePx: Float = 27f,
    val isClosing: Boolean = false,
    val columnLayout: ColumnLayoutMode = when (columnCount) {
        4 -> ColumnLayoutMode.FOUR
        3 -> ColumnLayoutMode.THREE
        2 -> ColumnLayoutMode.TWO
        else -> ColumnLayoutMode.SINGLE
    },
    val photoSize: PhotoSizePreset = PhotoSizePreset.LARGE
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
    val pageFormat: EditorialPageFormat = EditorialPageFormat.A4_PRINT,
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
