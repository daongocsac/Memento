package com.example.ui.screens.editorial

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.editorial.ExportEngine
import com.example.ui.theme.LoraFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorialStudioScreen(
    viewModel: EditorialStudioViewModel,
    onSuppressNextAutoLock: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showStyleSheet by remember { mutableStateOf(false) }
    var showPageEditor by remember { mutableStateOf(false) }
    var showExportImageSheet by remember { mutableStateOf(false) }
    var showExportPdfSheet by remember { mutableStateOf(false) }
    var pendingPdfIndices by remember { mutableStateOf<List<Int>?>(null) }

    val pdfSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.exportPdfForShareOrSave(destinationUri = uri, selectedPageIndices = pendingPdfIndices)
        }
        pendingPdfIndices = null
    }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Xuất bản tạp chí",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = LoraFontFamily),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${uiState.selectedStyle.nameVi} • ${uiState.pages.size} trang (${uiState.pageFormat.shortLabelVi})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.size(48.dp).testTag("editorial_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.toggleAllPagesGrid() },
                        modifier = Modifier.size(48.dp).testTag("editorial_btn_all_pages")
                    ) {
                        Icon(
                            imageVector = if (uiState.showAllPagesGrid) Icons.Rounded.ViewCarousel else Icons.Rounded.GridView,
                            contentDescription = "Xem toàn bộ trang",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { viewModel.saveDesignProject() },
                        modifier = Modifier.size(48.dp).testTag("editorial_btn_save_design")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = "Lưu bản thiết kế",
                            tint = if (uiState.hasUnsavedChanges) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                uiState.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                uiState.errorMessage != null -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(uiState.errorMessage!!, style = MaterialTheme.typography.bodyLarge)
                        Button(onClick = onNavigateBack) { Text("Quay lại") }
                    }
                }
                else -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Stale source warning banner when original journal article changed
                        if (uiState.isSourceStale) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Bài viết gốc đã thay đổi. Bản thiết kế có thể cần cập nhật.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { viewModel.refreshFromUpdatedArticle() }) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(" Cập nhật")
                                    }
                                }
                            }
                        }

                        // Preview area (Single-Page HorizontalPager OR All-Pages Overview Grid)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        ) {
                            if (uiState.showAllPagesGrid) {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 148.dp),
                                    contentPadding = PaddingValues(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxSize().testTag("editorial_all_pages_grid")
                                ) {
                                    itemsIndexed(uiState.pages) { index, page ->
                                        val isCurrent = index == uiState.currentPageIndex
                                        Surface(
                                            onClick = { viewModel.setCurrentPage(index) },
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(
                                                width = if (isCurrent) 2.5.dp else 1.dp,
                                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                RenderedPagePreview(
                                                    viewModel = viewModel,
                                                    pageIndex = index,
                                                    renderVersion = uiState.previewRenderVersion,
                                                    thumbnail = true,
                                                    modifier = Modifier.fillMaxWidth().aspectRatio(uiState.pageFormat.aspectRatio)
                                                )
                                                Text(
                                                    text = "Trang ${page.pageNumber} • ${page.archetype.labelVi}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (uiState.pages.isNotEmpty()) {
                                val pagerState = rememberPagerState(
                                    initialPage = uiState.currentPageIndex.coerceIn(0, uiState.pages.lastIndex),
                                    pageCount = { uiState.pages.size }
                                )
                                LaunchedEffect(pagerState.currentPage) {
                                    if (pagerState.currentPage != uiState.currentPageIndex) {
                                        viewModel.setCurrentPage(pagerState.currentPage)
                                    }
                                }
                                LaunchedEffect(uiState.currentPageIndex) {
                                    if (pagerState.currentPage != uiState.currentPageIndex && uiState.currentPageIndex in uiState.pages.indices) {
                                        pagerState.animateScrollToPage(uiState.currentPageIndex)
                                    }
                                }

                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    HorizontalPager(
                                        state = pagerState,
                                        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
                                        pageSpacing = 14.dp,
                                        modifier = Modifier.weight(1f).fillMaxWidth().testTag("editorial_page_pager")
                                    ) { pageIdx ->
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            RenderedPagePreview(
                                                viewModel = viewModel,
                                                pageIndex = pageIdx,
                                                renderVersion = uiState.previewRenderVersion,
                                                thumbnail = false,
                                                modifier = Modifier
                                                    .aspectRatio(uiState.pageFormat.aspectRatio)
                                                    .shadow(6.dp, RoundedCornerShape(8.dp))
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { showPageEditor = true }
                                            )
                                        }
                                    }
                                    val curPage = uiState.pages.getOrNull(uiState.currentPageIndex)
                                    if (curPage != null) {
                                        Text(
                                            text = "Trang ${curPage.pageNumber}/${uiState.pages.size} • ${curPage.columnLayout.shortLabelVi} • ${curPage.imagePlacement.labelVi}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Action Controls Bar (all required buttons accessible in one clean dock)
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    item {
                                        StudioToolChip(
                                            icon = Icons.Rounded.AutoAwesome,
                                            label = "Tạo tự động",
                                            testTag = "editorial_btn_auto_create",
                                            onClick = { viewModel.autoCreateFreshMagazine() }
                                        )
                                    }
                                    item {
                                        StudioToolChip(
                                            icon = Icons.Rounded.Palette,
                                            label = "Đổi phong cách",
                                            testTag = "editorial_btn_style_picker",
                                            onClick = { showStyleSheet = true }
                                        )
                                    }
                                    item {
                                        StudioToolChip(
                                            icon = Icons.Rounded.DashboardCustomize,
                                            label = "Bố cục khác",
                                            testTag = "editorial_btn_layout_variant",
                                            onClick = { viewModel.cycleLayoutVariant() }
                                        )
                                    }
                                    item {
                                        StudioToolChip(
                                            icon = Icons.Rounded.Tune,
                                            label = "Chỉnh sửa trang",
                                            testTag = "editorial_btn_edit_page",
                                            onClick = { showPageEditor = true }
                                        )
                                    }
                                    item {
                                        val nextFormat = if (uiState.pageFormat == com.example.editorial.EditorialPageFormat.A4_PRINT) {
                                            com.example.editorial.EditorialPageFormat.SOCIAL_4_5
                                        } else {
                                            com.example.editorial.EditorialPageFormat.A4_PRINT
                                        }
                                        StudioToolChip(
                                            icon = Icons.Rounded.ViewCarousel,
                                            label = "Khổ ${uiState.pageFormat.shortLabelVi}",
                                            testTag = "editorial_btn_toggle_format",
                                            onClick = { viewModel.updatePageFormat(nextFormat) }
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showExportImageSheet = true },
                                        enabled = !uiState.isExporting,
                                        modifier = Modifier.weight(1f).testTag("editorial_btn_export_image")
                                    ) {
                                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Text(" Xuất ảnh", maxLines = 1)
                                    }
                                    Button(
                                        onClick = { showExportPdfSheet = true },
                                        enabled = !uiState.isExporting,
                                        modifier = Modifier.weight(1f).testTag("editorial_btn_export_pdf")
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Text(" Xuất PDF", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Export Progress Overlay
            if (uiState.isExporting) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 6.dp) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(uiState.exportProgressLabel, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }

    if (showStyleSheet) {
        StylePickerBottomSheet(
            rankedStyles = uiState.rankedStyles,
            selectedStyleId = uiState.selectedStyle.id,
            onSelectStyle = { viewModel.selectStyle(it) },
            onDismiss = { showStyleSheet = false }
        )
    }

    val activePage = uiState.pages.getOrNull(uiState.currentPageIndex)
    if (showPageEditor && activePage != null) {
        PageEditorBottomSheet(
            page = activePage,
            currentFontPair = uiState.effectiveFontPair,
            currentPageFormat = uiState.pageFormat,
            onUpdatePageFormat = { viewModel.updatePageFormat(it) },
            onUpdateOverride = { viewModel.updateCurrentPageOverride(it) },
            onUpdateFontPair = { viewModel.updateFontPairOverride(it) },
            onUpdatePhotoCrop = { path, crop -> viewModel.updatePhotoCrop(uiState.currentPageIndex, path, crop) },
            onResetPage = { viewModel.resetCurrentPageOverrides() },
            onDismiss = { showPageEditor = false }
        )
    }

    if (showExportImageSheet) {
        ExportImageBottomSheet(
            totalPages = uiState.pages.size,
            currentPageNumber = uiState.currentPageIndex + 1,
            pageFormat = uiState.pageFormat,
            onExport = { fmt, selectedIndices, saveToGallery ->
                viewModel.exportAndShareImages(
                    format = fmt,
                    singlePageOnly = selectedIndices?.size == 1,
                    saveToGallery = saveToGallery,
                    onSuppressNextAutoLock = onSuppressNextAutoLock,
                    selectedPageIndices = selectedIndices
                )
            },
            onDismiss = { showExportImageSheet = false }
        )
    }

    if (showExportPdfSheet) {
        ExportPdfBottomSheet(
            totalPages = uiState.pages.size,
            currentPageNumber = uiState.currentPageIndex + 1,
            pageFormat = uiState.pageFormat,
            onSavePdfToDevice = { selectedIndices ->
                pendingPdfIndices = selectedIndices
                val article = uiState.article
                val defaultName = if (article != null) {
                    "${ExportEngine.buildSafeBaseName(article.title, article.eventId)}.pdf"
                } else "memento_magazine.pdf"
                pdfSaveLauncher.launch(defaultName)
            },
            onSharePdf = { selectedIndices ->
                viewModel.exportPdfForShareOrSave(
                    destinationUri = null,
                    onSuppressNextAutoLock = onSuppressNextAutoLock,
                    selectedPageIndices = selectedIndices
                )
            },
            onDismiss = { showExportPdfSheet = false }
        )
    }
}

@Composable
private fun RenderedPagePreview(
    viewModel: EditorialStudioViewModel,
    pageIndex: Int,
    renderVersion: Int,
    thumbnail: Boolean,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = pageIndex, key2 = renderVersion, key3 = thumbnail) {
        value = viewModel.getOrRenderPreviewBitmap(pageIndex, thumbnail)
    }
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        val current = bitmap
        if (current != null && !current.isRecycled) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = "Xem trước trang ${pageIndex + 1}",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
        }
    }
}

@Composable
private fun StudioToolChip(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
        modifier = Modifier.testTag(testTag)
    )
}
