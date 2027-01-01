package com.example.ui.screens.editorial

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.MementoRepository
import com.example.editorial.AnalyzedArticle
import com.example.editorial.AndroidTextMeasurer
import com.example.editorial.ArticleAnalyzer
import com.example.editorial.BundledEditorialFonts
import com.example.editorial.CustomColorOverrides
import com.example.editorial.DesignSelector
import com.example.editorial.EditorialConstants
import com.example.editorial.EditorialFontPair
import com.example.editorial.EditorialPalette
import com.example.editorial.EditorialRenderer
import com.example.editorial.EditorialStyleLibrary
import com.example.editorial.EditorialStylePreset
import com.example.editorial.ExportEngine
import com.example.editorial.ExportImageFormat
import com.example.editorial.ImagePlacement
import com.example.editorial.LayoutPlanner
import com.example.editorial.MagazinePageSpec
import com.example.editorial.OpeningPresentation
import com.example.editorial.PageArchetype
import com.example.editorial.PageEditOverride
import com.example.editorial.PhotoCropSpec
import com.example.editorial.PublicationManager
import com.example.editorial.PublicationProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EditorialStudioUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val article: AnalyzedArticle? = null,
    val project: PublicationProject? = null,
    val selectedStyle: EditorialStylePreset = EditorialStyleLibrary.allPresets.first(),
    val effectivePalette: EditorialPalette = EditorialStyleLibrary.allPresets.first().palette,
    val effectiveFontPair: EditorialFontPair = EditorialStyleLibrary.allPresets.first().fontPair,
    val pageFormat: com.example.editorial.EditorialPageFormat = com.example.editorial.EditorialPageFormat.A4_PRINT,
    val styleReasonVi: String = "",
    val rankedStyles: List<DesignSelector.StyleRecommendation> = emptyList(),
    val pages: List<MagazinePageSpec> = emptyList(),
    val currentPageIndex: Int = 0,
    val showAllPagesGrid: Boolean = false,
    val isSourceStale: Boolean = false,
    val isRenderingPreview: Boolean = false,
    val isExporting: Boolean = false,
    val exportProgressLabel: String = "",
    val previewRenderVersion: Int = 0,
    val hasUnsavedChanges: Boolean = false
)

class EditorialStudioViewModel(
    private val appContext: Context,
    private val repository: MementoRepository,
    private val publicationManager: PublicationManager,
    private val eventId: Long,
    private val initialProjectId: String?
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditorialStudioUiState())
    val uiState: StateFlow<EditorialStudioUiState> = _uiState.asStateFlow()

    private val fonts: BundledEditorialFonts by lazy { BundledEditorialFonts(appContext) }

    // Bounded preview bitmap cache (max ~64MB) to keep memory safe while swiping pages
    private val previewCache = object : LruCache<String, Bitmap>(16) {
        override fun entryRemoved(evicted: Boolean, key: String, oldValue: Bitmap, newValue: Bitmap?) {
            // Compose might still draw an evicted bitmap briefly; avoid premature recycle crash.
        }
    }

    init {
        loadAndCompose()
    }

    private fun loadAndCompose() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val item = withContext(Dispatchers.IO) { repository.getEventById(eventId) }
            if (item == null) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Không tìm thấy bài viết gốc.") }
                return@launch
            }

            val analyzed = withContext(Dispatchers.IO) { ArticleAnalyzer.analyze(item) }
            val recentStyles = publicationManager.getRecentStyleIds()
            val ranked = DesignSelector.rankStyles(analyzed, recentStyles)

            val loadedProject = initialProjectId?.let { publicationManager.loadProject(it) }
                ?: publicationManager.listProjectsForEvent(eventId).firstOrNull()

            if (loadedProject != null) {
                val style = EditorialStyleLibrary.getById(loadedProject.styleId)
                val stale = publicationManager.isSourceStale(loadedProject, analyzed.sourceHash)
                recomputePlan(
                    article = analyzed,
                    project = loadedProject,
                    style = style,
                    ranked = ranked,
                    reason = ranked.firstOrNull { it.preset.id == style.id }?.reasonVi ?: style.descriptionVi,
                    isStale = stale,
                    unsaved = false
                )
            } else {
                val best = ranked.first()
                val newProject = PublicationProject(
                    projectId = publicationManager.newProjectId(),
                    eventId = analyzed.eventId,
                    eventTitleSnapshot = analyzed.title,
                    sourceHash = analyzed.sourceHash,
                    styleId = best.preset.id,
                    layoutVariant = 0
                )
                recomputePlan(
                    article = analyzed,
                    project = newProject,
                    style = best.preset,
                    ranked = ranked,
                    reason = best.reasonVi,
                    isStale = false,
                    unsaved = true
                )
            }
        }
    }

    fun autoCreateFreshMagazine() {
        val state = _uiState.value
        val article = state.article ?: return
        viewModelScope.launch {
            val recent = publicationManager.getRecentStyleIds()
            val ranked = DesignSelector.rankStyles(article, recent)
            val best = ranked.first()
            val freshProject = (state.project ?: PublicationProject(
                projectId = publicationManager.newProjectId(),
                eventId = article.eventId,
                eventTitleSnapshot = article.title,
                sourceHash = article.sourceHash,
                styleId = best.preset.id
            )).copy(
                sourceHash = article.sourceHash,
                eventTitleSnapshot = article.title,
                styleId = best.preset.id,
                layoutVariant = 0,
                fontPairOverride = null,
                colorOverrides = null,
                pageOverrides = emptyMap()
            )
            recomputePlan(article, freshProject, best.preset, ranked, best.reasonVi, isStale = false, unsaved = true)
            _uiState.update { it.copy(statusMessage = "Đã tự động dàn trang theo phong cách ${best.preset.nameVi}!") }
        }
    }

    fun cycleNextStyle() {
        val state = _uiState.value
        val article = state.article ?: return
        val next = DesignSelector.selectNextStyle(article, state.selectedStyle.id)
        selectStyle(next)
    }

    fun selectStyle(style: EditorialStylePreset) {
        val state = _uiState.value
        val article = state.article ?: return
        val project = state.project ?: return
        val updatedProject = project.copy(styleId = style.id, colorOverrides = null, fontPairOverride = null)
        val reason = state.rankedStyles.firstOrNull { it.preset.id == style.id }?.reasonVi ?: style.descriptionVi
        viewModelScope.launch {
            recomputePlan(article, updatedProject, style, state.rankedStyles, reason, state.isSourceStale, unsaved = true)
        }
    }

    fun cycleLayoutVariant() {
        val state = _uiState.value
        val article = state.article ?: return
        val project = state.project ?: return
        val nextVariant = (project.layoutVariant + 1) % 6
        val updatedProject = project.copy(layoutVariant = nextVariant, pageOverrides = emptyMap())
        viewModelScope.launch {
            recomputePlan(article, updatedProject, state.selectedStyle, state.rankedStyles, state.styleReasonVi, state.isSourceStale, unsaved = true)
            _uiState.update { it.copy(statusMessage = "Đã đổi biến thể bố cục #${nextVariant + 1}.") }
        }
    }

    fun updateFontPairOverride(fontPair: EditorialFontPair) {
        val state = _uiState.value
        val article = state.article ?: return
        val project = state.project ?: return
        val updatedProject = project.copy(fontPairOverride = fontPair)
        viewModelScope.launch {
            recomputePlan(article, updatedProject, state.selectedStyle, state.rankedStyles, state.styleReasonVi, state.isSourceStale, unsaved = true)
        }
    }

    fun updateCurrentPageOverride(transform: (PageEditOverride) -> PageEditOverride) {
        val state = _uiState.value
        val article = state.article ?: return
        val project = state.project ?: return
        val pageIdx = state.currentPageIndex
        val existing = project.pageOverrides[pageIdx] ?: PageEditOverride(pageIndex = pageIdx)
        val nextOverrides = project.pageOverrides.toMutableMap()
        nextOverrides[pageIdx] = transform(existing)
        val updatedProject = project.copy(pageOverrides = nextOverrides)
        viewModelScope.launch {
            recomputePlan(article, updatedProject, state.selectedStyle, state.rankedStyles, state.styleReasonVi, state.isSourceStale, unsaved = true)
        }
    }

    fun updatePhotoCrop(pageIndex: Int, photoPath: String, crop: PhotoCropSpec) {
        val state = _uiState.value
        val article = state.article ?: return
        val project = state.project ?: return
        val existing = project.pageOverrides[pageIndex] ?: PageEditOverride(pageIndex = pageIndex)
        val newCrops = existing.photoCrops.toMutableMap().apply { put(photoPath, crop.clamped()) }
        val nextOverrides = project.pageOverrides.toMutableMap()
        nextOverrides[pageIndex] = existing.copy(photoCrops = newCrops)
        val updatedProject = project.copy(pageOverrides = nextOverrides)
        viewModelScope.launch {
            recomputePlan(article, updatedProject, state.selectedStyle, state.rankedStyles, state.styleReasonVi, state.isSourceStale, unsaved = true)
        }
    }

    fun resetCurrentPageOverrides() {
        val state = _uiState.value
        val article = state.article ?: return
        val project = state.project ?: return
        val nextOverrides = project.pageOverrides.toMutableMap().apply { remove(state.currentPageIndex) }
        val updatedProject = project.copy(pageOverrides = nextOverrides)
        viewModelScope.launch {
            recomputePlan(article, updatedProject, state.selectedStyle, state.rankedStyles, state.styleReasonVi, state.isSourceStale, unsaved = true)
        }
    }

    fun applyColors(colors: CustomColorOverrides?) {
        val state = _uiState.value
        val article = state.article ?: return
        val project = state.project ?: return
        val updated = project.copy(colorOverrides = colors)
        viewModelScope.launch {
            recomputePlan(article, updated, state.selectedStyle, state.rankedStyles, state.styleReasonVi, state.isSourceStale, unsaved = true)
        }
    }

    fun updatePageFormat(format: com.example.editorial.EditorialPageFormat) {
        val state = _uiState.value
        val article = state.article ?: return
        val project = state.project ?: return
        if (state.pageFormat == format) return
        val updated = project.copy(pageFormat = format)
        viewModelScope.launch {
            recomputePlan(article, updated, state.selectedStyle, state.rankedStyles, state.styleReasonVi, state.isSourceStale, unsaved = true)
            _uiState.update { it.copy(statusMessage = "Đã chuyển khổ trang sang ${format.labelVi}.") }
        }
    }

    fun setCurrentPage(index: Int) {
        val maxIdx = (_uiState.value.pages.size - 1).coerceAtLeast(0)
        _uiState.update { it.copy(currentPageIndex = index.coerceIn(0, maxIdx), showAllPagesGrid = false) }
    }

    fun toggleAllPagesGrid() {
        _uiState.update { it.copy(showAllPagesGrid = !it.showAllPagesGrid) }
    }

    fun saveDesignProject() {
        val state = _uiState.value
        val project = state.project ?: return
        val article = state.article ?: return
        viewModelScope.launch {
            val saved = publicationManager.saveProject(
                project.copy(
                    eventTitleSnapshot = article.title,
                    sourceHash = article.sourceHash,
                    totalPagesSnapshot = state.pages.size
                )
            )
            _uiState.update {
                it.copy(
                    project = saved,
                    isSourceStale = false,
                    hasUnsavedChanges = false,
                    statusMessage = "Đã lưu bản thiết kế tạp chí (${state.pages.size} trang)."
                )
            }
        }
    }

    fun refreshFromUpdatedArticle() {
        loadAndCompose()
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    suspend fun getOrRenderPreviewBitmap(pageIndex: Int, thumbnail: Boolean = false): Bitmap? {
        val state = _uiState.value
        val article = state.article ?: return null
        val page = state.pages.getOrNull(pageIndex) ?: return null
        val cacheKey = "${state.previewRenderVersion}_p${pageIndex}_${if (thumbnail) "t" else "f"}"
        previewCache.get(cacheKey)?.let { if (!it.isRecycled) return it }

        return withContext(Dispatchers.IO) {
            runCatching {
                val full = EditorialRenderer.renderPage(
                    article = article,
                    page = page,
                    totalPages = state.pages.size,
                    style = state.selectedStyle,
                    palette = state.effectivePalette,
                    fontPair = state.effectiveFontPair,
                    fonts = fonts,
                    pageFormat = state.pageFormat
                )
                val targetW = if (thumbnail) 360 else 720
                val targetH = (targetW / state.pageFormat.aspectRatio).toInt().coerceAtLeast(360)
                val scaled = Bitmap.createScaledBitmap(full, targetW, targetH, true)
                if (scaled != full) full.recycle()
                previewCache.put(cacheKey, scaled)
                scaled
            }.getOrNull()
        }
    }

    fun exportAndShareImages(
        format: ExportImageFormat,
        singlePageOnly: Boolean,
        saveToGallery: Boolean,
        onSuppressNextAutoLock: () -> Unit,
        selectedPageIndices: List<Int>? = null
    ) {
        val state = _uiState.value
        val article = state.article ?: return
        if (state.pages.isEmpty() || state.isExporting) return

        val indices = selectedPageIndices ?: if (singlePageOnly) listOf(state.currentPageIndex) else null

        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, exportProgressLabel = "Đang chuẩn bị...") }
            val result = ExportEngine.exportPagesToCacheImages(
                context = appContext,
                article = article,
                pages = state.pages,
                style = state.selectedStyle,
                palette = state.effectivePalette,
                fontPair = state.effectiveFontPair,
                format = format,
                selectedPageIndices = indices,
                pageFormat = state.pageFormat,
                onProgress = { cur, total ->
                    _uiState.update { it.copy(exportProgressLabel = "Đang xuất trang $cur / $total...") }
                }
            )
            if (result.exportedFiles.isNotEmpty()) {
                if (saveToGallery) {
                    val saved = ExportEngine.saveImagesToGallery(appContext, result.exportedFiles, format)
                    _uiState.update { it.copy(isExporting = false, exportProgressLabel = "", statusMessage = saved.messageVi) }
                } else {
                    val ok = ExportEngine.shareExportedFiles(
                        context = appContext,
                        files = result.exportedFiles,
                        mimeType = format.mimeType,
                        title = article.title,
                        onSuppressNextAutoLock = onSuppressNextAutoLock
                    )
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            exportProgressLabel = "",
                            statusMessage = if (ok) result.messageVi else "Không tìm thấy ứng dụng để chia sẻ."
                        )
                    }
                }
            } else {
                _uiState.update { it.copy(isExporting = false, exportProgressLabel = "", statusMessage = result.messageVi) }
            }
        }
    }

    fun exportPdfForShareOrSave(
        destinationUri: Uri? = null,
        onSuppressNextAutoLock: () -> Unit = {},
        selectedPageIndices: List<Int>? = null
    ) {
        val state = _uiState.value
        val article = state.article ?: return
        if (state.pages.isEmpty() || state.isExporting) return

        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, exportProgressLabel = "Đang tạo PDF...") }
            val result = ExportEngine.exportPdfToFile(
                context = appContext,
                article = article,
                pages = state.pages,
                style = state.selectedStyle,
                palette = state.effectivePalette,
                fontPair = state.effectiveFontPair,
                selectedPageIndices = selectedPageIndices,
                pageFormat = state.pageFormat,
                onProgress = { cur, total ->
                    _uiState.update { it.copy(exportProgressLabel = "Đang đóng gói PDF trang $cur / $total...") }
                }
            )
            val pdfFile = result.exportedFiles.firstOrNull()
            if (pdfFile != null) {
                if (destinationUri != null) {
                    val copied = ExportEngine.copyFileToUri(appContext, pdfFile, destinationUri)
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            exportProgressLabel = "",
                            statusMessage = if (copied) result.messageVi else "Không thể lưu tệp PDF vào vị trí đã chọn."
                        )
                    }
                } else {
                    val ok = ExportEngine.shareExportedFiles(
                        context = appContext,
                        files = listOf(pdfFile),
                        mimeType = "application/pdf",
                        title = article.title,
                        onSuppressNextAutoLock = onSuppressNextAutoLock
                    )
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            exportProgressLabel = "",
                            statusMessage = if (ok) result.messageVi else "Không tìm thấy ứng dụng để mở/chia sẻ PDF."
                        )
                    }
                }
            } else {
                _uiState.update { it.copy(isExporting = false, exportProgressLabel = "", statusMessage = result.messageVi) }
            }
        }
    }

    private suspend fun recomputePlan(
        article: AnalyzedArticle,
        project: PublicationProject,
        style: EditorialStylePreset,
        ranked: List<DesignSelector.StyleRecommendation>,
        reason: String,
        isStale: Boolean,
        unsaved: Boolean
    ) {
        val palette = LayoutPlanner.applyColorOverrides(style.palette, project.colorOverrides)
        val plan = withContext(Dispatchers.IO) {
            val measurer = AndroidTextMeasurer(fonts, palette.isDark)
            LayoutPlanner.buildPlan(
                article = article,
                style = style,
                measurer = measurer,
                layoutVariant = project.layoutVariant,
                fontPairOverride = project.fontPairOverride,
                pageOverrides = project.pageOverrides,
                styleReasonVi = reason,
                pageFormat = project.pageFormat
            )
        }
        previewCache.evictAll()
        val clampedIdx = _uiState.value.currentPageIndex.coerceIn(0, (plan.pages.size - 1).coerceAtLeast(0))
        _uiState.update {
            it.copy(
                isLoading = false,
                article = article,
                project = project.copy(totalPagesSnapshot = plan.pages.size),
                selectedStyle = style,
                effectivePalette = palette,
                effectiveFontPair = plan.effectiveFontPair,
                pageFormat = project.pageFormat,
                styleReasonVi = reason,
                rankedStyles = ranked,
                pages = plan.pages,
                currentPageIndex = clampedIdx,
                isSourceStale = isStale,
                hasUnsavedChanges = unsaved,
                previewRenderVersion = it.previewRenderVersion + 1
            )
        }
    }

    class Factory(
        private val appContext: Context,
        private val repository: MementoRepository,
        private val publicationManager: PublicationManager,
        private val eventId: Long,
        private val projectId: String?
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return EditorialStudioViewModel(appContext, repository, publicationManager, eventId, projectId) as T
        }
    }
}
