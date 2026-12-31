package com.example.editorial

/**
 * Module 2: Design Selector.
 * Content-aware deterministic scoring engine that chooses the best-fitting magazine
 * style preset based on photo count, aspect ratios, article length, opening length,
 * captions, and category — while penalizing recently used styles to keep publications fresh.
 */
object DesignSelector {

    data class StyleRecommendation(
        val preset: EditorialStylePreset,
        val score: Int,
        val reasonVi: String
    )

    fun rankStyles(
        article: AnalyzedArticle,
        recentStyleIds: List<String> = emptyList()
    ): List<StyleRecommendation> {
        val categoryLower = article.categoryName?.lowercase().orEmpty()

        return EditorialStyleLibrary.allPresets.map { preset ->
            var score = 50
            val reasons = mutableListOf<String>()

            // 1. Photo count suitability
            val photoCount = article.photos.size
            if (photoCount in preset.idealMinPhotos..preset.idealMaxPhotos) {
                score += 14
            } else if (photoCount == 0 && preset.idealMinPhotos > 0) {
                score -= 35
            } else if (photoCount > preset.idealMaxPhotos) {
                score -= 12
            }

            if (photoCount == 0 && preset.family == EditorialStyleFamily.TYPOGRAPHY_MAGAZINE) {
                score += 24
                reasons.add("tôn vinh bài thuần chữ")
            }
            if (photoCount >= 4 && preset.family == EditorialStyleFamily.PHOTO_COLLAGE) {
                score += 26
                reasons.add("ghép nhiều ảnh hài hòa")
            }
            if (photoCount in 2..4 && preset.family == EditorialStyleFamily.PHOTO_STORY) {
                score += 20
                reasons.add("kể chuyện bằng chuỗi ảnh")
            }
            if (photoCount == 1 && preset.family == EditorialStyleFamily.FULL_BLEED_PHOTOGRAPHY) {
                score += 18
                reasons.add("làm nổi bật bức ảnh duy nhất")
            }

            // 2. Orientation compatibility
            if (preset.favorsLandscape && article.landscapeCount > article.portraitCount) {
                score += 16
                reasons.add("hợp ảnh ngang toàn cảnh")
            }
            if (preset.favorsPortrait && article.portraitCount >= article.landscapeCount && photoCount > 0) {
                score += 16
                reasons.add("hợp khung ảnh dọc")
            }

            // 3. Article length & prose density
            val isLongArticle = article.wordCount >= 320 || article.paragraphCount >= 6
            val isShortArticle = article.wordCount in 1..110 && article.paragraphCount <= 3
            if (isLongArticle && preset.favorsLongText) {
                score += 20
                reasons.add("tối ưu đọc bài dài")
            }
            if (isLongArticle && preset.preferredColumns == 2) {
                score += 12
                reasons.add("chia 2 cột báo cân đối")
            }
            if (isShortArticle && (preset.family == EditorialStyleFamily.MINIMAL_LUXURY ||
                    preset.family == EditorialStyleFamily.ARTISTIC_POSTER ||
                    preset.family == EditorialStyleFamily.TYPOGRAPHY_MAGAZINE)
            ) {
                score += 18
                reasons.add("tôn bố cục gọn đẹp cho bài ngắn")
            }

            // 4. Opening paragraph prominence & captions
            if (article.openingEstimatedLines >= 5 && preset.defaultOpening == OpeningPresentation.DROP_CAP) {
                score += 10
            }
            if (article.captionedPhotoCount >= 2 && preset.family == EditorialStyleFamily.PHOTO_STORY) {
                score += 12
                reasons.add("nổi bật chú thích ảnh")
            }

            // 5. Category affinity (soft semantic hint, zero cloud/AI)
            if (categoryLower.isNotEmpty() && preset.categoryHints.any { categoryLower.contains(it) }) {
                score += 22
                reasons.add("phù hợp chủ đề ${article.categoryName}")
            }

            // 6. Anti-repetition penalty for recently used presets (most recent penalized strongest)
            val recentIdx = recentStyleIds.indexOf(preset.id)
            if (recentIdx >= 0) {
                val penalty = (26 - recentIdx * 5).coerceAtLeast(6)
                score -= penalty
            }

            // Light penalty for repeating the same family as the very last publication
            if (recentStyleIds.isNotEmpty()) {
                val lastFamily = EditorialStyleLibrary.getById(recentStyleIds.first()).family
                if (preset.family == lastFamily) {
                    score -= 10
                }
            }

            val reason = if (reasons.isNotEmpty()) {
                reasons.take(2).joinToString(" • ").replaceFirstChar { it.uppercase() }
            } else {
                preset.descriptionVi
            }
            StyleRecommendation(preset = preset, score = score, reasonVi = reason)
        }.sortedByDescending { it.score }
    }

    fun selectBestStyle(
        article: AnalyzedArticle,
        recentStyleIds: List<String> = emptyList()
    ): StyleRecommendation = rankStyles(article, recentStyleIds).first()

    fun selectNextStyle(
        article: AnalyzedArticle,
        currentStyleId: String,
        recentStyleIds: List<String> = emptyList()
    ): EditorialStylePreset {
        val ranked = rankStyles(article, recentStyleIds).map { it.preset }
        val idx = ranked.indexOfFirst { it.id == currentStyleId }
        return if (idx < 0 || idx == ranked.lastIndex) {
            ranked.first()
        } else {
            ranked[idx + 1]
        }
    }
}
