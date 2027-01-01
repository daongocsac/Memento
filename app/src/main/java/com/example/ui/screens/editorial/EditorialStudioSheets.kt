package com.example.ui.screens.editorial

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.editorial.ColumnLayoutMode
import com.example.editorial.CoverTemplate
import com.example.editorial.DesignSelector
import com.example.editorial.EditorialFontPair
import com.example.editorial.EditorialPageFormat
import com.example.editorial.EditorialStyleFamily
import com.example.editorial.EditorialStylePreset
import com.example.editorial.ExportImageFormat
import com.example.editorial.ImagePlacement
import com.example.editorial.MagazinePageSpec
import com.example.editorial.OpeningPresentation
import com.example.editorial.PageArchetype
import com.example.editorial.PageEditOverride
import com.example.editorial.PhotoCropSpec
import com.example.editorial.PhotoSizePreset
import com.example.ui.theme.LoraFontFamily

private enum class ExportScope { ALL, CURRENT, CUSTOM }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StylePickerBottomSheet(
    rankedStyles: List<DesignSelector.StyleRecommendation>,
    selectedStyleId: String,
    onSelectStyle: (EditorialStylePreset) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedFamily by remember { mutableStateOf<EditorialStyleFamily?>(null) }
    val filtered = remember(rankedStyles, selectedFamily) {
        if (selectedFamily == null) rankedStyles
        else rankedStyles.filter { it.preset.family == selectedFamily }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(
                    text = "Chọn phong cách tạp chí (${rankedStyles.size} mẫu)",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = LoraFontFamily),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Mỗi mẫu sở hữu cấu trúc bìa, font chữ và lưới cột riêng lấy cảm hứng từ tạp chí in ấn",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedFamily == null,
                        onClick = { selectedFamily = null },
                        label = { Text("Tất cả") }
                    )
                }
                items(EditorialStyleFamily.entries) { family ->
                    FilterChip(
                        selected = selectedFamily == family,
                        onClick = { selectedFamily = family },
                        label = { Text(family.labelVi) }
                    )
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.preset.id }) { rec ->
                    val preset = rec.preset
                    val isSelected = preset.id == selectedStyleId
                    Surface(
                        onClick = {
                            onSelectStyle(preset)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("style_preset_${preset.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CoverWireframeThumbnail(preset = preset)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = preset.nameVi,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (preset.inspirationLabel.isNotBlank()) {
                                    Text(
                                        text = preset.inspirationLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${preset.defaultColumnLayout.shortLabelVi} • ${preset.fontPair.labelVi}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = preset.descriptionVi,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isSelected) {
                                Icon(Icons.Rounded.Check, contentDescription = "Đang chọn", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Miniature A4 cover skeleton drawn directly with the preset's real palette and CoverTemplate
 * structure so users can visually compare layouts at a glance.
 */
@Composable
private fun CoverWireframeThumbnail(preset: EditorialStylePreset) {
    val bg = Color(preset.palette.backgroundArgb)
    val ink = Color(preset.palette.inkArgb)
    val accent = Color(preset.palette.accentArgb)
    val surface = Color(preset.palette.surfaceArgb)
    val rule = Color(preset.palette.ruleArgb)

    Surface(
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, rule),
        shadowElevation = 1.dp,
        modifier = Modifier.width(56.dp).height(78.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(78.dp)) {
            val w = size.width
            val h = size.height
            drawRect(bg)
            when (preset.coverTemplate) {
                CoverTemplate.BOX_FRAME_SPINE -> {
                    drawLine(rule, Offset(w * 0.14f, 0f), Offset(w * 0.14f, h), strokeWidth = 1f)
                    drawRect(surface, Offset(w * 0.34f, h * 0.08f), Size(w * 0.6f, h * 0.62f))
                    drawRect(bg, Offset(w * 0.19f, h * 0.15f), Size(w * 0.44f, h * 0.4f))
                    drawRect(ink, Offset(w * 0.19f, h * 0.15f), Size(w * 0.44f, h * 0.4f), style = Stroke(width = 2.5f))
                    drawRect(accent, Offset(w * 0.25f, h * 0.23f), Size(w * 0.22f, 3f))
                }
                CoverTemplate.VOGUE_FULLBLEED -> {
                    drawRect(surface.copy(alpha = 0.9f), Offset.Zero, Size(w, h))
                    drawRect(ink.copy(alpha = 0.65f), Offset(0f, 0f), Size(w, h * 0.26f))
                    drawRect(ink.copy(alpha = 0.72f), Offset(0f, h * 0.68f), Size(w, h * 0.32f))
                    drawRect(accent, Offset(w * 0.34f, h * 0.76f), Size(w * 0.32f, 2.5f))
                }
                CoverTemplate.EDITORIAL_ANATOMY_3COL -> {
                    drawRect(ink, Offset(w * 0.08f, h * 0.12f), Size(w * 0.76f, 6f))
                    drawRect(accent, Offset(w * 0.08f, h * 0.23f), Size(w * 0.56f, 3f))
                    drawRect(surface, Offset(w * 0.08f, h * 0.32f), Size(w * 0.54f, h * 0.28f))
                    drawRect(accent, Offset(w * 0.68f, h * 0.34f), Size(w * 0.22f, 2.5f))
                    drawRect(rule, Offset(w * 0.08f, h * 0.68f), Size(w * 0.24f, h * 0.2f))
                    drawRect(rule, Offset(w * 0.38f, h * 0.68f), Size(w * 0.24f, h * 0.2f))
                    drawRect(rule, Offset(w * 0.68f, h * 0.68f), Size(w * 0.24f, h * 0.2f))
                }
                CoverTemplate.SWISS_MODULAR_POSTER -> {
                    drawRect(accent, Offset.Zero, Size(w, h * 0.28f))
                    drawLine(rule, Offset(w * 0.36f, h * 0.28f), Offset(w * 0.36f, h), strokeWidth = 1.5f)
                    drawRect(surface, Offset(w * 0.42f, h * 0.36f), Size(w * 0.5f, h * 0.32f))
                    drawRect(accent, Offset(w * 0.08f, h * 0.36f), Size(w * 0.2f, 10f))
                }
                CoverTemplate.NEWSPAPER_BROADSHEET -> {
                    drawRect(ink, Offset(w * 0.14f, h * 0.08f), Size(w * 0.72f, 5f))
                    drawLine(ink, Offset(w * 0.08f, h * 0.17f), Offset(w * 0.92f, h * 0.17f), strokeWidth = 2f)
                    drawRect(surface, Offset(w * 0.08f, h * 0.32f), Size(w * 0.84f, h * 0.26f))
                    repeat(4) { i ->
                        drawRect(rule, Offset(w * 0.08f + i * w * 0.215f, h * 0.64f), Size(w * 0.18f, h * 0.24f))
                    }
                }
                CoverTemplate.SPLIT_DIAGONAL_FEATURE -> {
                    val p = Path().apply {
                        moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, h * 0.32f); lineTo(0f, h * 0.52f); close()
                    }
                    drawPath(p, surface)
                    val photoP = Path().apply {
                        moveTo(w * 0.46f, 0f); lineTo(w, 0f); lineTo(w, h * 0.56f); lineTo(w * 0.36f, h * 0.44f); close()
                    }
                    drawPath(photoP, accent.copy(alpha = 0.6f))
                    drawRect(ink, Offset(w * 0.08f, h * 0.16f), Size(w * 0.32f, 7f))
                }
                CoverTemplate.NATGEO_FRAME_DARK -> {
                    drawRect(accent, Offset(4f, 4f), Size(w - 8f, h - 8f), style = Stroke(width = 4.5f))
                    drawRect(surface.copy(alpha = 0.9f), Offset(w * 0.16f, h * 0.2f), Size(w * 0.68f, h * 0.42f))
                    drawRect(ink, Offset(w * 0.2f, h * 0.68f), Size(w * 0.6f, 5f))
                }
                CoverTemplate.CEREAL_GALLERY_MAT -> {
                    drawRect(ink, Offset(w * 0.26f, h * 0.1f), Size(w * 0.48f, 3f))
                    drawRect(surface, Offset(w * 0.18f, h * 0.2f), Size(w * 0.64f, h * 0.44f))
                    drawRect(rule, Offset(w * 0.18f, h * 0.2f), Size(w * 0.64f, h * 0.44f), style = Stroke(width = 1f))
                    drawRect(ink, Offset(w * 0.24f, h * 0.72f), Size(w * 0.52f, 4f))
                }
                CoverTemplate.LITERARY_CHAPBOOK -> {
                    drawRect(accent, Offset.Zero, Size(6f, h))
                    drawRect(ink, Offset(w * 0.18f, h * 0.18f), Size(w * 0.4f, 7f))
                    drawRect(surface, Offset(w * 0.62f, h * 0.16f), Size(w * 0.28f, h * 0.26f))
                    drawRect(rule, Offset(w * 0.18f, h * 0.5f), Size(w * 0.72f, h * 0.36f))
                }
                CoverTemplate.FOOD_LIFESTYLE_GRID -> {
                    drawRect(ink, Offset(w * 0.08f, h * 0.16f), Size(w * 0.42f, 6f))
                    drawCircle(accent.copy(alpha = 0.75f), radius = w * 0.18f, center = Offset(w * 0.74f, h * 0.26f))
                    repeat(3) { i ->
                        drawRect(rule, Offset(w * 0.08f + i * w * 0.29f, h * 0.52f), Size(w * 0.24f, h * 0.34f))
                    }
                }
                CoverTemplate.TYPO_MONUMENTAL -> {
                    drawRect(ink, Offset(w * 0.08f, h * 0.12f), Size(w * 0.84f, 12f))
                    drawRect(ink, Offset(w * 0.08f, h * 0.32f), Size(w * 0.66f, 10f))
                    drawRect(accent, Offset(w * 0.08f, h * 0.49f), Size(w * 0.84f, 4f))
                    drawRect(surface, Offset(w * 0.08f, h * 0.58f), Size(w * 0.34f, h * 0.28f))
                }
                CoverTemplate.COLLAGE_SCRAPBOOK -> {
                    drawRect(surface, Offset(w * 0.08f, h * 0.08f), Size(w * 0.84f, h * 0.48f))
                    drawRect(bg, Offset(w * 0.16f, h * 0.42f), Size(w * 0.68f, h * 0.22f))
                    drawRect(ink, Offset(w * 0.16f, h * 0.42f), Size(w * 0.68f, h * 0.22f), style = Stroke(width = 1.5f))
                    drawCircle(accent, radius = 6f, center = Offset(w * 0.8f, h * 0.44f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PageEditorBottomSheet(
    page: MagazinePageSpec,
    currentFontPair: EditorialFontPair,
    currentPageFormat: EditorialPageFormat,
    onUpdatePageFormat: (EditorialPageFormat) -> Unit,
    onUpdateOverride: ((PageEditOverride) -> PageEditOverride) -> Unit,
    onUpdateFontPair: (EditorialFontPair) -> Unit,
    onUpdatePhotoCrop: (photoPath: String, crop: PhotoCropSpec) -> Unit,
    onResetPage: () -> Unit,
    onDismiss: () -> Unit
) {
    val scroll = rememberScrollState()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .verticalScroll(scroll)
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Chỉnh sửa Trang ${page.pageNumber}",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = LoraFontFamily),
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onResetPage) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Mặc định")
                }
            }

            // Page Format (A4 Print vs 4:5 Social)
            Text("Khổ trang (toàn ấn phẩm)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EditorialPageFormat.entries.forEach { fmt ->
                    FilterChip(
                        selected = fmt == currentPageFormat,
                        onClick = { onUpdatePageFormat(fmt) },
                        label = { Text(fmt.labelVi) }
                    )
                }
            }

            // Multi-Column Grid Selector (1, 2, 3, 4 & Split Hybrids!)
            Text("Lưới cột văn bản", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ColumnLayoutMode.entries.forEach { mode ->
                    FilterChip(
                        selected = page.columnLayout == mode,
                        onClick = {
                            onUpdateOverride {
                                it.copy(
                                    columnLayoutOverride = mode,
                                    columnCountOverride = mode.maxColumns
                                )
                            }
                        },
                        label = { Text(mode.labelVi) }
                    )
                }
            }

            // Font pair (9 iconic Vietnamese-complete pairings!)
            Text("Cặp font chữ (toàn ấn phẩm)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EditorialFontPair.entries.forEach { fp ->
                    FilterChip(
                        selected = fp == currentFontPair,
                        onClick = { onUpdateFontPair(fp) },
                        label = { Text(fp.labelVi) }
                    )
                }
            }

            // Opening style for Cover / Opening
            if (page.archetype == PageArchetype.COVER || page.archetype == PageArchetype.OPENING) {
                Text("Kiểu đoạn mở đầu", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OpeningPresentation.entries.forEach { op ->
                        FilterChip(
                            selected = page.openingPresentation == op,
                            onClick = { onUpdateOverride { it.copy(openingStyleOverride = op) } },
                            label = { Text(op.labelVi) }
                        )
                    }
                }
            }

            // Image anchor position, size & focal crop controls
            if (page.photos.isNotEmpty()) {
                HorizontalDivider()
                Text("Vị trí neo ảnh trên trang", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        ImagePlacement.CENTERED,
                        ImagePlacement.CENTER_MIDDLE,
                        ImagePlacement.LEFT_ALIGNED,
                        ImagePlacement.RIGHT_ALIGNED,
                        ImagePlacement.CORNER_TOP_LEFT,
                        ImagePlacement.CORNER_TOP_RIGHT,
                        ImagePlacement.CORNER_BOTTOM_LEFT,
                        ImagePlacement.CORNER_BOTTOM_RIGHT,
                        ImagePlacement.SPAN_TWO_THIRDS,
                        ImagePlacement.CIRCLE_INSET,
                        ImagePlacement.ABOVE_TEXT,
                        ImagePlacement.BELOW_TEXT,
                        ImagePlacement.FULL_WIDTH,
                        ImagePlacement.TEXT_OVERLAY,
                        ImagePlacement.COLLAGE
                    ).forEach { pl ->
                        FilterChip(
                            selected = page.imagePlacement == pl,
                            onClick = {
                                onUpdateOverride {
                                    it.copy(
                                        imagePlacementOverride = pl,
                                        photoOnLeft = when (pl) {
                                            ImagePlacement.LEFT_ALIGNED,
                                            ImagePlacement.CORNER_TOP_LEFT,
                                            ImagePlacement.CORNER_BOTTOM_LEFT -> true
                                            ImagePlacement.RIGHT_ALIGNED,
                                            ImagePlacement.CORNER_TOP_RIGHT,
                                            ImagePlacement.CORNER_BOTTOM_RIGHT -> false
                                            else -> it.photoOnLeft
                                        }
                                    )
                                }
                            },
                            label = { Text(pl.labelVi) }
                        )
                    }
                }

                Text("Kích cỡ khung ảnh", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PhotoSizePreset.entries.forEach { sz ->
                        FilterChip(
                            selected = page.photoSize == sz,
                            onClick = { onUpdateOverride { it.copy(photoSizeOverride = sz) } },
                            label = { Text(sz.labelVi) }
                        )
                    }
                }

                page.photos.forEachIndexed { pIdx, photo ->
                    val crop = page.photoCrops[photo.path] ?: PhotoCropSpec()
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Vùng cắt ảnh ${pIdx + 1}" + if (photo.caption.isNotBlank()) " — ${photo.caption}" else "",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text("Ngang (trái ↔ phải)", style = MaterialTheme.typography.labelSmall)
                            Slider(value = crop.focusX, onValueChange = { onUpdatePhotoCrop(photo.path, crop.copy(focusX = it)) })
                            Text("Dọc (trên ↔ dưới)", style = MaterialTheme.typography.labelSmall)
                            Slider(value = crop.focusY, onValueChange = { onUpdatePhotoCrop(photo.path, crop.copy(focusY = it)) })
                            Text("Phóng to (${String.format("%.1fx", crop.zoom)})", style = MaterialTheme.typography.labelSmall)
                            Slider(value = crop.zoom, valueRange = 1.0f..2.2f, onValueChange = { onUpdatePhotoCrop(photo.path, crop.copy(zoom = it)) })
                        }
                    }
                }
            }

            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Áp dụng")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExportImageBottomSheet(
    totalPages: Int,
    currentPageNumber: Int,
    pageFormat: EditorialPageFormat,
    onExport: (format: ExportImageFormat, selectedPageIndices: List<Int>?, saveToGallery: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var format by remember { mutableStateOf(ExportImageFormat.PNG) }
    var scope by remember { mutableStateOf(ExportScope.ALL) }
    var customSet by remember { mutableStateOf(setOf(currentPageNumber - 1)) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Xuất ảnh tạp chí (${pageFormat.widthPx} × ${pageFormat.heightPx})",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = LoraFontFamily),
                fontWeight = FontWeight.Bold
            )

            Text("Định dạng tệp", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExportImageFormat.entries.forEach { fmt ->
                    FilterChip(selected = format == fmt, onClick = { format = fmt }, label = { Text(fmt.labelVi) })
                }
            }

            Text("Chọn trang xuất", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = scope == ExportScope.ALL, onClick = { scope = ExportScope.ALL }, label = { Text("Tất cả ($totalPages trang)") })
                FilterChip(selected = scope == ExportScope.CURRENT, onClick = { scope = ExportScope.CURRENT }, label = { Text("Chỉ trang $currentPageNumber") })
                FilterChip(selected = scope == ExportScope.CUSTOM, onClick = { scope = ExportScope.CUSTOM }, label = { Text("Chọn từng trang…") })
            }

            if (scope == ExportScope.CUSTOM) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    (0 until totalPages).forEach { idx ->
                        val picked = idx in customSet
                        FilterChip(
                            selected = picked,
                            onClick = {
                                customSet = if (picked && customSet.size > 1) customSet - idx else customSet + idx
                            },
                            label = { Text("Trang ${idx + 1}") }
                        )
                    }
                }
            }

            val resolvedIndices = when (scope) {
                ExportScope.ALL -> null
                ExportScope.CURRENT -> listOf(currentPageNumber - 1)
                ExportScope.CUSTOM -> customSet.sorted()
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { onDismiss(); onExport(format, resolvedIndices, true) },
                    modifier = Modifier.weight(1f).testTag("export_img_save_gallery")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Lưu vào máy")
                }
                Button(
                    onClick = { onDismiss(); onExport(format, resolvedIndices, false) },
                    modifier = Modifier.weight(1f).testTag("export_img_share")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Chia sẻ")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExportPdfBottomSheet(
    totalPages: Int,
    currentPageNumber: Int,
    pageFormat: EditorialPageFormat,
    onSavePdfToDevice: (selectedPageIndices: List<Int>?) -> Unit,
    onSharePdf: (selectedPageIndices: List<Int>?) -> Unit,
    onDismiss: () -> Unit
) {
    var scope by remember { mutableStateOf(ExportScope.ALL) }
    var customSet by remember { mutableStateOf(setOf(currentPageNumber - 1)) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "Xuất ấn phẩm PDF (${pageFormat.shortLabelVi})",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = LoraFontFamily),
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Khổ ${pageFormat.widthPx} × ${pageFormat.heightPx} px • Giữ nguyên thứ tự, font chữ và dấu tiếng Việt hoàn toàn ngoại tuyến.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text("Chọn trang xuất PDF", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = scope == ExportScope.ALL, onClick = { scope = ExportScope.ALL }, label = { Text("Tất cả ($totalPages trang)") })
                FilterChip(selected = scope == ExportScope.CURRENT, onClick = { scope = ExportScope.CURRENT }, label = { Text("Chỉ trang $currentPageNumber") })
                FilterChip(selected = scope == ExportScope.CUSTOM, onClick = { scope = ExportScope.CUSTOM }, label = { Text("Chọn từng trang…") })
            }

            if (scope == ExportScope.CUSTOM) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    (0 until totalPages).forEach { idx ->
                        val picked = idx in customSet
                        FilterChip(
                            selected = picked,
                            onClick = {
                                customSet = if (picked && customSet.size > 1) customSet - idx else customSet + idx
                            },
                            label = { Text("Trang ${idx + 1}") }
                        )
                    }
                }
            }

            val resolvedIndices = when (scope) {
                ExportScope.ALL -> null
                ExportScope.CURRENT -> listOf(currentPageNumber - 1)
                ExportScope.CUSTOM -> customSet.sorted()
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { onDismiss(); onSavePdfToDevice(resolvedIndices) },
                    modifier = Modifier.weight(1f).testTag("export_pdf_save")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Lưu PDF")
                }
                Button(
                    onClick = { onDismiss(); onSharePdf(resolvedIndices) },
                    modifier = Modifier.weight(1f).testTag("export_pdf_share")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Chia sẻ PDF")
                }
            }
        }
    }
}
