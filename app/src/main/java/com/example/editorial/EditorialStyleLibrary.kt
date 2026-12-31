package com.example.editorial

/**
 * Curated library of 24 distinct magazine/editorial style presets spanning all 12 families.
 * Every preset uses exclusively bundled Vietnamese-complete static TTFs (Lora & Be Vietnam Pro).
 */
object EditorialStyleLibrary {

    val allPresets: List<EditorialStylePreset> = listOf(
        // 1. Classic Editorial (2)
        EditorialStylePreset(
            id = "classic_cream",
            nameVi = "Báo Cổ Điển Kem",
            descriptionVi = "Giấy kem ấm, đường kẻ đôi cổ điển và chữ Lora trang trọng",
            family = EditorialStyleFamily.CLASSIC_EDITORIAL,
            palette = EditorialPalette(0xFFFAF6EF, 0xFFF2ECE0, 0xFF1F1B16, 0xFF6B6257, 0xFF8B2635, 0xFFD9CEBE, 0xFFF1E8D8, 0xCC1A1510),
            fontPair = EditorialFontPair.LORA_DISPLAY_LORA_BODY,
            titlePresentation = TitlePresentation.CENTER_CLASSIC,
            defaultOpening = OpeningPresentation.DROP_CAP,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.HAIRLINE_BORDER,
            preferredCoverPlacement = ImagePlacement.ABOVE_TEXT,
            pageNumberStyle = PageNumberStyle.ROMAN_DASH,
            preferredCornerRadiusPx = 4f,
            favorsLongText = true
        ),
        EditorialStylePreset(
            id = "classic_academic",
            nameVi = "Tạp Chí Học Thuật",
            descriptionVi = "Trắng ngà tinh tế, điểm nhấn xanh navy uy nghi",
            family = EditorialStyleFamily.CLASSIC_EDITORIAL,
            palette = EditorialPalette(0xFFFDFCF9, 0xFFF3F4F6, 0xFF162033, 0xFF5A6578, 0xFF1D4E89, 0xFFCBD5E1, 0xFFEEF2F7, 0xCC0F172A),
            fontPair = EditorialFontPair.LORA_DISPLAY_SANS_BODY,
            titlePresentation = TitlePresentation.SIDE_ACCENT_BAR,
            defaultOpening = OpeningPresentation.RULED_INTRO,
            preferredColumns = 2,
            imageFrameStyle = ImageFrameStyle.HAIRLINE_BORDER,
            preferredCoverPlacement = ImagePlacement.FULL_WIDTH,
            pageNumberStyle = PageNumberStyle.PAGE_PREFIX,
            preferredCornerRadiusPx = 4f,
            favorsLongText = true,
            categoryHints = listOf("học tập", "công việc")
        ),

        // 2. Literary Magazine (2)
        EditorialStylePreset(
            id = "literary_do_paper",
            nameVi = "Văn Học Giấy Dó",
            descriptionVi = "Sắc giấy dó trầm lắng, nhịp chữ thả lỏng như tuyển tập truyện ngắn",
            family = EditorialStyleFamily.LITERARY_MAGAZINE,
            palette = EditorialPalette(0xFFF6F1E7, 0xFFEDE5D6, 0xFF2B241E, 0xFF74685B, 0xFF6E5239, 0xFFD5C8B3, 0xFFECE2D0, 0xCC241C16),
            fontPair = EditorialFontPair.LORA_DISPLAY_LORA_BODY,
            titlePresentation = TitlePresentation.CENTER_CLASSIC,
            defaultOpening = OpeningPresentation.DROP_CAP,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.HAIRLINE_BORDER,
            preferredCoverPlacement = ImagePlacement.CENTERED,
            pageNumberStyle = PageNumberStyle.ROMAN_DASH,
            preferredCornerRadiusPx = 6f,
            favorsLongText = true,
            categoryHints = listOf("cá nhân", "nhật ký", "sách")
        ),
        EditorialStylePreset(
            id = "literary_nocturne",
            nameVi = "Tiểu Luận Đêm Khuya",
            descriptionVi = "Nền mực đêm sâu, chữ ngà ấm và sắc vàng đồng dịu mắt",
            family = EditorialStyleFamily.LITERARY_MAGAZINE,
            palette = EditorialPalette(0xFF171A21, 0xFF1F242E, 0xFFEDE7DC, 0xFFA4A8B3, 0xFFD6A85C, 0xFF343B4A, 0xFF232833, 0xCC0D0F14),
            fontPair = EditorialFontPair.LORA_DISPLAY_LORA_BODY,
            titlePresentation = TitlePresentation.LEFT_BOLD,
            defaultOpening = OpeningPresentation.MAGAZINE_DECK,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.CLEAN_RECT,
            preferredCoverPlacement = ImagePlacement.FULL_WIDTH,
            pageNumberStyle = PageNumberStyle.EDITORIAL_FOLIO,
            preferredCornerRadiusPx = 8f,
            favorsLongText = true
        ),

        // 3. Modern Editorial (2)
        EditorialStylePreset(
            id = "modern_monocle",
            nameVi = "Biên Tập Hiện Đại",
            descriptionVi = "Nền trắng thoáng, tương phản rõ nét phong cách tạp chí quốc tế",
            family = EditorialStyleFamily.MODERN_EDITORIAL,
            palette = EditorialPalette(0xFFFFFFFF, 0xFFF5F5F7, 0xFF111318, 0xFF5F6673, 0xFF0F4C81, 0xFFE2E6EC, 0xFFF1F5FA, 0xCC0B0E14),
            fontPair = EditorialFontPair.LORA_DISPLAY_SANS_BODY,
            titlePresentation = TitlePresentation.LEFT_BOLD,
            defaultOpening = OpeningPresentation.LEAD_LARGE,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.ROUNDED_SOFT,
            preferredCoverPlacement = ImagePlacement.FULL_WIDTH,
            pageNumberStyle = PageNumberStyle.SLASH,
            preferredCornerRadiusPx = 12f
        ),
        EditorialStylePreset(
            id = "modern_cobalt",
            nameVi = "Xanh Biển Sạch",
            descriptionVi = "Trắng sáng kết hợp xanh cobalt năng động, rõ ràng và chuyên nghiệp",
            family = EditorialStyleFamily.MODERN_EDITORIAL,
            palette = EditorialPalette(0xFFF8FAFC, 0xFFEEF2F6, 0xFF0F172A, 0xFF475569, 0xFF2563EB, 0xFFCBD5E1, 0xFFE6EEFE, 0xCC0F172A),
            fontPair = EditorialFontPair.SANS_CLEAN,
            titlePresentation = TitlePresentation.SIDE_ACCENT_BAR,
            defaultOpening = OpeningPresentation.MAGAZINE_DECK,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.ROUNDED_SOFT,
            preferredCoverPlacement = ImagePlacement.ABOVE_TEXT,
            pageNumberStyle = PageNumberStyle.CIRCLE_BADGE,
            preferredCornerRadiusPx = 14f,
            categoryHints = listOf("công việc", "công tác")
        ),

        // 4. Minimal Luxury (2)
        EditorialStylePreset(
            id = "luxury_ivory",
            nameVi = "Tối Giản Thanh Lịch",
            descriptionVi = "Khoảng trắng rộng, sắc đồng sâm-panh thanh thoát và khung ảnh tinh tế",
            family = EditorialStyleFamily.MINIMAL_LUXURY,
            palette = EditorialPalette(0xFFFBF9F5, 0xFFF4F0E8, 0xFF22201D, 0xFF7D756A, 0xFFA68652, 0xFFE2DACB, 0xFFF4EFE5, 0xCC1B1814),
            fontPair = EditorialFontPair.LORA_DISPLAY_SANS_BODY,
            titlePresentation = TitlePresentation.UPPERCASE_TRACKED,
            defaultOpening = OpeningPresentation.RULED_INTRO,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.CLEAN_RECT,
            preferredCoverPlacement = ImagePlacement.CENTERED,
            pageNumberStyle = PageNumberStyle.EDITORIAL_FOLIO,
            preferredCornerRadiusPx = 2f
        ),
        EditorialStylePreset(
            id = "luxury_obsidian",
            nameVi = "Ngọc Trai Đen",
            descriptionVi = "Nền đen than sang trọng kết hợp vàng nhạt như catalogue thời trang",
            family = EditorialStyleFamily.MINIMAL_LUXURY,
            palette = EditorialPalette(0xFF141414, 0xFF1E1E1E, 0xFFF5F2EC, 0xFF9F9A90, 0xFFCDB380, 0xFF33312E, 0xFF211F1B, 0xCC000000),
            fontPair = EditorialFontPair.LORA_DISPLAY_SANS_BODY,
            titlePresentation = TitlePresentation.UPPERCASE_TRACKED,
            defaultOpening = OpeningPresentation.MAGAZINE_DECK,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.CLEAN_RECT,
            preferredCoverPlacement = ImagePlacement.TEXT_OVERLAY,
            pageNumberStyle = PageNumberStyle.EDITORIAL_FOLIO,
            preferredCornerRadiusPx = 0f
        ),

        // 5. Full Bleed Photography (2)
        EditorialStylePreset(
            id = "full_bleed_night",
            nameVi = "Ảnh Tràn Viền Đêm",
            descriptionVi = "Ảnh bìa phủ kín chiều ngang kèm chữ trắng nổi bật trên nền chuyển sắc",
            family = EditorialStyleFamily.FULL_BLEED_PHOTOGRAPHY,
            palette = EditorialPalette(0xFF111417, 0xFF1B2026, 0xFFF4F6F8, 0xFFA2ABB5, 0xFFE5A93C, 0xFF2E3640, 0xFF1D232A, 0xD90A0C10),
            fontPair = EditorialFontPair.LORA_DISPLAY_SANS_BODY,
            titlePresentation = TitlePresentation.BOTTOM_OVERLAY,
            defaultOpening = OpeningPresentation.IMAGE_WITH_LEAD,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.FULL_BLEED,
            preferredCoverPlacement = ImagePlacement.TEXT_OVERLAY,
            pageNumberStyle = PageNumberStyle.SLASH,
            preferredCornerRadiusPx = 0f,
            idealMinPhotos = 1,
            favorsLandscape = true
        ),
        EditorialStylePreset(
            id = "full_bleed_gallery",
            nameVi = "Toàn Cảnh Trắng",
            descriptionVi = "Không gian gallery trắng tinh để tôn trọn vẹn màu sắc bức ảnh",
            family = EditorialStyleFamily.FULL_BLEED_PHOTOGRAPHY,
            palette = EditorialPalette(0xFFFFFFFF, 0xFFF8F8F8, 0xFF161616, 0xFF6B6B6B, 0xFF161616, 0xFFE5E5E5, 0xFFF3F3F3, 0xD10E0E0E),
            fontPair = EditorialFontPair.SANS_DISPLAY_LORA_BODY,
            titlePresentation = TitlePresentation.BOTTOM_OVERLAY,
            defaultOpening = OpeningPresentation.LEAD_LARGE,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.FULL_BLEED,
            preferredCoverPlacement = ImagePlacement.TEXT_OVERLAY,
            pageNumberStyle = PageNumberStyle.PAGE_PREFIX,
            preferredCornerRadiusPx = 0f,
            idealMinPhotos = 2
        ),

        // 6. Photo Story (2)
        EditorialStylePreset(
            id = "photo_story_warm",
            nameVi = "Phóng Sự Ảnh Nóng",
            descriptionVi = "Dàn trang kể chuyện bằng ảnh với chú thích có thanh màu nổi bật",
            family = EditorialStyleFamily.PHOTO_STORY,
            palette = EditorialPalette(0xFFFAF8F5, 0xFFF2EDE6, 0xFF1E1B18, 0xFF6C635A, 0xFFC2410C, 0xFFE0D7CC, 0xFFF5ECE3, 0xCC1C1410),
            fontPair = EditorialFontPair.LORA_DISPLAY_SANS_BODY,
            titlePresentation = TitlePresentation.LEFT_BOLD,
            defaultOpening = OpeningPresentation.IMAGE_WITH_LEAD,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.ROUNDED_SOFT,
            preferredCoverPlacement = ImagePlacement.FULL_WIDTH,
            pageNumberStyle = PageNumberStyle.PAGE_PREFIX,
            preferredCornerRadiusPx = 10f,
            idealMinPhotos = 2
        ),
        EditorialStylePreset(
            id = "photo_story_film",
            nameVi = "Ký Sự Phim Nhựa",
            descriptionVi = "Sắc xám than hoài niệm như thước phim tài liệu 35mm",
            family = EditorialStyleFamily.PHOTO_STORY,
            palette = EditorialPalette(0xFF1E1F22, 0xFF282A2E, 0xFFF1EFEA, 0xFFA5A39D, 0xFFE07A5F, 0xFF3D4046, 0xFF2A2C30, 0xD4141414),
            fontPair = EditorialFontPair.SANS_DISPLAY_LORA_BODY,
            titlePresentation = TitlePresentation.UPPERCASE_TRACKED,
            defaultOpening = OpeningPresentation.IMAGE_WITH_LEAD,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.CLEAN_RECT,
            preferredCoverPlacement = ImagePlacement.FULL_WIDTH,
            pageNumberStyle = PageNumberStyle.EDITORIAL_FOLIO,
            preferredCornerRadiusPx = 2f,
            idealMinPhotos = 2
        ),

        // 7. Photo Collage (2)
        EditorialStylePreset(
            id = "collage_polaroid",
            nameVi = "Sổ Ảnh Polaroid",
            descriptionVi = "Khung viền trắng kiểu ảnh chụp lấy liền, vui tươi cho bộ nhiều ảnh",
            family = EditorialStyleFamily.PHOTO_COLLAGE,
            palette = EditorialPalette(0xFFF3EFEA, 0xFFFFFFFF, 0xFF26231F, 0xFF6F6A62, 0xFF0F766E, 0xFFD9D1C7, 0xFFECE6DF, 0xCC1E1C1A),
            fontPair = EditorialFontPair.SANS_DISPLAY_LORA_BODY,
            titlePresentation = TitlePresentation.CENTER_CLASSIC,
            defaultOpening = OpeningPresentation.MAGAZINE_DECK,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.POLAROID_MAT,
            preferredCoverPlacement = ImagePlacement.COLLAGE,
            pageNumberStyle = PageNumberStyle.CIRCLE_BADGE,
            preferredCornerRadiusPx = 6f,
            idealMinPhotos = 3
        ),
        EditorialStylePreset(
            id = "collage_multi_frame",
            nameVi = "Album Đa Khung",
            descriptionVi = "Sắp xếp lưới ảnh đa kích thước sắc nét trên nền sáng tối giản",
            family = EditorialStyleFamily.PHOTO_COLLAGE,
            palette = EditorialPalette(0xFFFAFAFA, 0xFFF0F2F5, 0xFF181A1F, 0xFF606670, 0xFF334155, 0xFFD8DDE6, 0xFFECEFF4, 0xCC111317),
            fontPair = EditorialFontPair.SANS_CLEAN,
            titlePresentation = TitlePresentation.LEFT_BOLD,
            defaultOpening = OpeningPresentation.LEAD_LARGE,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.ROUNDED_SOFT,
            preferredCoverPlacement = ImagePlacement.COLLAGE,
            pageNumberStyle = PageNumberStyle.SLASH,
            preferredCornerRadiusPx = 12f,
            idealMinPhotos = 3
        ),

        // 8. Modern Newspaper (2)
        EditorialStylePreset(
            id = "newspaper_daily",
            nameVi = "Nhật Báo Thời Đại",
            descriptionVi = "Bố cục 2 cột báo sắc sảo với đường phân cột mảnh chuẩn báo in",
            family = EditorialStyleFamily.MODERN_NEWSPAPER,
            palette = EditorialPalette(0xFFF6F4EE, 0xFFECE9E0, 0xFF141414, 0xFF59564E, 0xFF141414, 0xFFC8C2B5, 0xFFEBE7DD, 0xCC111111),
            fontPair = EditorialFontPair.LORA_DISPLAY_LORA_BODY,
            titlePresentation = TitlePresentation.LEFT_BOLD,
            defaultOpening = OpeningPresentation.DROP_CAP,
            preferredColumns = 2,
            imageFrameStyle = ImageFrameStyle.HAIRLINE_BORDER,
            preferredCoverPlacement = ImagePlacement.FULL_WIDTH,
            pageNumberStyle = PageNumberStyle.PAGE_PREFIX,
            preferredCornerRadiusPx = 0f,
            favorsLongText = true
        ),
        EditorialStylePreset(
            id = "newspaper_weekend",
            nameVi = "Tuần Báo Cuối Tuần",
            descriptionVi = "Đậm chất báo cuối tuần với sắc xanh rêu cổ điển và chữ báo cân đối",
            family = EditorialStyleFamily.MODERN_NEWSPAPER,
            palette = EditorialPalette(0xFFFAF9F4, 0xFFF0EEE4, 0xFF19221C, 0xFF57635B, 0xFF1B5E3C, 0xFFCFD6CE, 0xFFE9F0EB, 0xCC121A14),
            fontPair = EditorialFontPair.LORA_DISPLAY_LORA_BODY,
            titlePresentation = TitlePresentation.UPPERCASE_TRACKED,
            defaultOpening = OpeningPresentation.RULED_INTRO,
            preferredColumns = 2,
            imageFrameStyle = ImageFrameStyle.HAIRLINE_BORDER,
            preferredCoverPlacement = ImagePlacement.ABOVE_TEXT,
            pageNumberStyle = PageNumberStyle.EDITORIAL_FOLIO,
            preferredCornerRadiusPx = 2f,
            favorsLongText = true
        ),

        // 9. Typography Magazine (2)
        EditorialStylePreset(
            id = "typo_crimson",
            nameVi = "Nghệ Thuật Chữ Đỏ",
            descriptionVi = "Tôn vinh sức mạnh con chữ với tiêu đề lớn và sắc đỏ son ấn tượng",
            family = EditorialStyleFamily.TYPOGRAPHY_MAGAZINE,
            palette = EditorialPalette(0xFFFFFDF9, 0xFFF7F2EC, 0xFF151515, 0xFF615C57, 0xFFB91C1C, 0xFFE3D8CE, 0xFFFBEEEC, 0xCC150C0C),
            fontPair = EditorialFontPair.LORA_DISPLAY_SANS_BODY,
            titlePresentation = TitlePresentation.LEFT_BOLD,
            defaultOpening = OpeningPresentation.LEAD_LARGE,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.CLEAN_RECT,
            preferredCoverPlacement = ImagePlacement.CENTERED,
            pageNumberStyle = PageNumberStyle.CIRCLE_BADGE,
            preferredCornerRadiusPx = 0f,
            idealMaxPhotos = 2
        ),
        EditorialStylePreset(
            id = "typo_bold_ink",
            nameVi = "Áp Phích Chữ Đậm",
            descriptionVi = "Kiểu chữ hình học sắc cạnh, tương phản đen trắng mạnh mẽ",
            family = EditorialStyleFamily.TYPOGRAPHY_MAGAZINE,
            palette = EditorialPalette(0xFFF3F3F0, 0xFFE8E8E3, 0xFF0E0E0E, 0xFF565652, 0xFF4338CA, 0xFFCDCDC6, 0xFFE8E7F6, 0xCC0E0E14),
            fontPair = EditorialFontPair.SANS_CLEAN,
            titlePresentation = TitlePresentation.UPPERCASE_TRACKED,
            defaultOpening = OpeningPresentation.RULED_INTRO,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.HAIRLINE_BORDER,
            preferredCoverPlacement = ImagePlacement.RIGHT_ALIGNED,
            pageNumberStyle = PageNumberStyle.SLASH,
            preferredCornerRadiusPx = 0f,
            idealMaxPhotos = 2
        ),

        // 10. Travel Journal (2)
        EditorialStylePreset(
            id = "travel_atlas",
            nameVi = "Sổ Tay Du Lịch",
            descriptionVi = "Tông cát ấm và xanh ngọc bích gợi cảm hứng những chuyến đi xa",
            family = EditorialStyleFamily.TRAVEL_JOURNAL,
            palette = EditorialPalette(0xFFFBF6EE, 0xFFF2E9DA, 0xFF23201B, 0xFF6B6254, 0xFF0F766E, 0xFFDDD1BD, 0xFFE6F2F0, 0xCC132220),
            fontPair = EditorialFontPair.LORA_DISPLAY_SANS_BODY,
            titlePresentation = TitlePresentation.SIDE_ACCENT_BAR,
            defaultOpening = OpeningPresentation.IMAGE_WITH_LEAD,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.ROUNDED_SOFT,
            preferredCoverPlacement = ImagePlacement.FULL_WIDTH,
            pageNumberStyle = PageNumberStyle.EDITORIAL_FOLIO,
            preferredCornerRadiusPx = 12f,
            idealMinPhotos = 1,
            favorsLandscape = true,
            categoryHints = listOf("du lịch", "công tác", "chuyến đi")
        ),
        EditorialStylePreset(
            id = "travel_mediterranean",
            nameVi = "Gió Biển Địa Trung Hải",
            descriptionVi = "Sắc trắng vôi và xanh đại dương trong trẻo, ảnh mở rộng tràn khung",
            family = EditorialStyleFamily.TRAVEL_JOURNAL,
            palette = EditorialPalette(0xFFF7FAFC, 0xFFEDF3F8, 0xFF0E2439, 0xFF536B82, 0xFF0284C7, 0xFFCBD9E6, 0xFFE5F2FA, 0xCC0C1D2E),
            fontPair = EditorialFontPair.SANS_DISPLAY_LORA_BODY,
            titlePresentation = TitlePresentation.BOTTOM_OVERLAY,
            defaultOpening = OpeningPresentation.MAGAZINE_DECK,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.FULL_BLEED,
            preferredCoverPlacement = ImagePlacement.TEXT_OVERLAY,
            pageNumberStyle = PageNumberStyle.SLASH,
            preferredCornerRadiusPx = 8f,
            favorsLandscape = true,
            categoryHints = listOf("du lịch", "biển")
        ),

        // 11. Family Chronicle (2)
        EditorialStylePreset(
            id = "family_chronicle",
            nameVi = "Biên Niên Gia Đình",
            descriptionVi = "Ấm áp, thân tình với khung ảnh mềm mại và sắc nâu hạt dẻ",
            family = EditorialStyleFamily.FAMILY_CHRONICLE,
            palette = EditorialPalette(0xFFFDF8F3, 0xFFF5ECE2, 0xFF2E221A, 0xFF766253, 0xFFB45309, 0xFFE3D3C3, 0xFFF6E9DB, 0xCC241911),
            fontPair = EditorialFontPair.LORA_DISPLAY_SANS_BODY,
            titlePresentation = TitlePresentation.CENTER_CLASSIC,
            defaultOpening = OpeningPresentation.DROP_CAP,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.POLAROID_MAT,
            preferredCoverPlacement = ImagePlacement.ABOVE_TEXT,
            pageNumberStyle = PageNumberStyle.PAGE_PREFIX,
            preferredCornerRadiusPx = 12f,
            categoryHints = listOf("gia đình", "bạn bè")
        ),
        EditorialStylePreset(
            id = "family_keepsake",
            nameVi = "Kỷ Yếu Ấm Áp",
            descriptionVi = "Màu hồng đất dịu nhẹ lưu giữ những dịp sum họp đáng nhớ",
            family = EditorialStyleFamily.FAMILY_CHRONICLE,
            palette = EditorialPalette(0xFFFDF7F6, 0xFFF5EBEA, 0xFF2B1F1E, 0xFF735D5B, 0xFF9F1239, 0xFFE6D0CE, 0xFFF7E7E6, 0xCC241517),
            fontPair = EditorialFontPair.LORA_DISPLAY_LORA_BODY,
            titlePresentation = TitlePresentation.CENTER_CLASSIC,
            defaultOpening = OpeningPresentation.RULED_INTRO,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.ROUNDED_SOFT,
            preferredCoverPlacement = ImagePlacement.CENTERED,
            pageNumberStyle = PageNumberStyle.ROMAN_DASH,
            preferredCornerRadiusPx = 16f,
            categoryHints = listOf("gia đình", "bạn bè", "sức khỏe")
        ),

        // 12. Artistic Poster (2)
        EditorialStylePreset(
            id = "poster_sunset",
            nameVi = "Nghệ Thuật Hoàng Hôn",
            descriptionVi = "Sắc cam đất và nền kem đào rực rỡ mang tinh thần triển lãm nghệ thuật",
            family = EditorialStyleFamily.ARTISTIC_POSTER,
            palette = EditorialPalette(0xFFFAF0E6, 0xFFF2E2D2, 0xFF2D1912, 0xFF755246, 0xFFD9480F, 0xFFE2CBB8, 0xFFF6E2D4, 0xCC24120B),
            fontPair = EditorialFontPair.LORA_DISPLAY_SANS_BODY,
            titlePresentation = TitlePresentation.SIDE_ACCENT_BAR,
            defaultOpening = OpeningPresentation.LEAD_LARGE,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.CLEAN_RECT,
            preferredCoverPlacement = ImagePlacement.LEFT_ALIGNED,
            pageNumberStyle = PageNumberStyle.CIRCLE_BADGE,
            preferredCornerRadiusPx = 8f,
            favorsPortrait = true
        ),
        EditorialStylePreset(
            id = "poster_cobalt_gallery",
            nameVi = "Triển Lãm Mực Xanh",
            descriptionVi = "Nền xanh thẫm sâu lắng tôn nổi ảnh và chữ trắng tinh khôi",
            family = EditorialStyleFamily.ARTISTIC_POSTER,
            palette = EditorialPalette(0xFF0F223D, 0xFF173054, 0xFFF4F7FB, 0xFF9EB3CC, 0xFFF5B041, 0xFF2B4A73, 0xFF1A355C, 0xD4081426),
            fontPair = EditorialFontPair.LORA_DISPLAY_SANS_BODY,
            titlePresentation = TitlePresentation.UPPERCASE_TRACKED,
            defaultOpening = OpeningPresentation.MAGAZINE_DECK,
            preferredColumns = 1,
            imageFrameStyle = ImageFrameStyle.HAIRLINE_BORDER,
            preferredCoverPlacement = ImagePlacement.RIGHT_ALIGNED,
            pageNumberStyle = PageNumberStyle.EDITORIAL_FOLIO,
            preferredCornerRadiusPx = 6f,
            favorsPortrait = true
        )
    )

    private val byId = allPresets.associateBy { it.id }

    fun getById(id: String): EditorialStylePreset = byId[id] ?: allPresets.first()

    fun getByFamily(family: EditorialStyleFamily): List<EditorialStylePreset> =
        allPresets.filter { it.family == family }

    fun count(): Int = allPresets.size
}
