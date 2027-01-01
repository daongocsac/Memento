package com.example.editorial

/**
 * Module 3: Layout Planner.
 * Coordinates [DesignSelector] and [PaginationEngine] to produce a complete,
 * validated list of [MagazinePageSpec]s for an [AnalyzedArticle].
 */
object LayoutPlanner {

    data class LayoutPlanResult(
        val article: AnalyzedArticle,
        val style: EditorialStylePreset,
        val effectiveFontPair: EditorialFontPair,
        val pages: List<MagazinePageSpec>,
        val styleReasonVi: String
    )

    fun buildPlan(
        article: AnalyzedArticle,
        style: EditorialStylePreset,
        measurer: EditorialTextMeasurer,
        layoutVariant: Int = 0,
        fontPairOverride: EditorialFontPair? = null,
        pageOverrides: Map<Int, PageEditOverride> = emptyMap(),
        styleReasonVi: String = style.descriptionVi,
        pageFormat: EditorialPageFormat = EditorialPageFormat.A4_PRINT
    ): LayoutPlanResult {
        val effectiveFontPair = fontPairOverride ?: style.fontPair
        val pages = PaginationEngine.paginate(
            article = article,
            style = style,
            fontPair = effectiveFontPair,
            layoutVariant = layoutVariant,
            measurer = measurer,
            pageOverrides = pageOverrides,
            pageFormat = pageFormat
        )
        return LayoutPlanResult(
            article = article,
            style = style,
            effectiveFontPair = effectiveFontPair,
            pages = pages,
            styleReasonVi = styleReasonVi
        )
    }

    fun applyColorOverrides(
        base: EditorialPalette,
        overrides: CustomColorOverrides?
    ): EditorialPalette {
        if (overrides == null) return base
        return base.copy(
            backgroundArgb = overrides.backgroundArgb ?: base.backgroundArgb,
            inkArgb = overrides.inkArgb ?: base.inkArgb,
            accentArgb = overrides.accentArgb ?: base.accentArgb
        )
    }
}
