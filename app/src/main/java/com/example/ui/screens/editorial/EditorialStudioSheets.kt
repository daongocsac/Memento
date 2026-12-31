package com.example.ui.screens.editorial

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.editorial.DesignSelector
import com.example.editorial.EditorialFontPair
import com.example.editorial.EditorialStyleFamily
import com.example.editorial.EditorialStylePreset
import com.example.editorial.ExportImageFormat
import com.example.editorial.ImagePlacement
import com.example.editorial.MagazinePageSpec
import com.example.editorial.OpeningPresentation
import com.example.editorial.PageArchetype
import com.example.editorial.PageEditOverride
import com.example.editorial.PhotoCropSpec
import com.example.ui.theme.LoraFontFamily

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
                .heightIn(max = 580.dp)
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
                    text = "Sắp xếp theo mức độ phù hợp với nội dung và ảnh bài viết",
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
                            // Palette swatch preview
                            Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                                Box(Modifier.size(28.dp).clip(CircleShape).background(Color(preset.palette.backgroundArgb)))
                                Box(Modifier.size(28.dp).clip(CircleShape).background(Color(preset.palette.accentArgb)))
                                Box(Modifier.size(28.dp).clip(CircleShape).background(Color(preset.palette.inkArgb)))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${preset.nameVi} • ${preset.family.labelVi}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = rec.reasonVi,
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PageEditorBottomSheet(
    page: MagazinePageSpec,
    currentFontPair: EditorialFontPair,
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
                .heightIn(max = 600.dp)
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

            // Font pair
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

            // Page archetype
            if (page.archetype != PageArchetype.COVER) {
                Text("Bố cục trang", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        PageArchetype.SINGLE_COLUMN,
                        PageArchetype.TWO_COLUMN,
                        PageArchetype.LARGE_PHOTO,
                        PageArchetype.SPLIT_PHOTO_TEXT,
                        PageArchetype.COLLAGE
                    ).forEach { arch ->
                        FilterChip(
                            selected = page.archetype == arch,
                            onClick = {
                                onUpdateOverride { it.copy(archetypeOverride = arch, columnCountOverride = if (arch == PageArchetype.TWO_COLUMN) 2 else 1) }
                            },
                            label = { Text(arch.labelVi) }
                        )
                    }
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

            // Image placement & focal crop controls
            if (page.photos.isNotEmpty()) {
                HorizontalDivider()
                Text("Vị trí ảnh trên trang", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ImagePlacement.entries.forEach { pl ->
                        FilterChip(
                            selected = page.imagePlacement == pl,
                            onClick = {
                                onUpdateOverride {
                                    it.copy(
                                        imagePlacementOverride = pl,
                                        photoOnLeft = when (pl) {
                                            ImagePlacement.LEFT_ALIGNED -> true
                                            ImagePlacement.RIGHT_ALIGNED -> false
                                            else -> it.photoOnLeft
                                        }
                                    )
                                }
                            },
                            label = { Text(pl.labelVi) }
                        )
                    }
                }

                // Photo crop sliders (focus X/Y & zoom)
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
                            Slider(
                                value = crop.focusX,
                                onValueChange = { onUpdatePhotoCrop(photo.path, crop.copy(focusX = it)) }
                            )
                            Text("Dọc (trên ↔ dưới)", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = crop.focusY,
                                onValueChange = { onUpdatePhotoCrop(photo.path, crop.copy(focusY = it)) }
                            )
                            Text("Phóng to (${String.format("%.1fx", crop.zoom)})", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = crop.zoom,
                                valueRange = 1.0f..2.2f,
                                onValueChange = { onUpdatePhotoCrop(photo.path, crop.copy(zoom = it)) }
                            )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportImageBottomSheet(
    totalPages: Int,
    currentPageNumber: Int,
    onExport: (format: ExportImageFormat, singlePageOnly: Boolean, saveToGallery: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var format by remember { mutableStateOf(ExportImageFormat.PNG) }
    var singleOnly by remember { mutableStateOf(false) }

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
                text = "Xuất ảnh tạp chí (1080 × 1350)",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = LoraFontFamily),
                fontWeight = FontWeight.Bold
            )

            Text("Định dạng tệp", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExportImageFormat.entries.forEach { fmt ->
                    FilterChip(
                        selected = format == fmt,
                        onClick = { format = fmt },
                        label = { Text(fmt.labelVi) }
                    )
                }
            }

            Text("Phạm vi trang", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !singleOnly,
                    onClick = { singleOnly = false },
                    label = { Text("Tất cả ($totalPages trang)") }
                )
                FilterChip(
                    selected = singleOnly,
                    onClick = { singleOnly = true },
                    label = { Text("Chỉ trang $currentPageNumber") }
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onExport(format, singleOnly, true)
                    },
                    modifier = Modifier.weight(1f).testTag("export_img_save_gallery")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Lưu vào máy")
                }
                Button(
                    onClick = {
                        onDismiss()
                        onExport(format, singleOnly, false)
                    },
                    modifier = Modifier.weight(1f).testTag("export_img_share")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Chia sẻ")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportPdfBottomSheet(
    totalPages: Int,
    onSavePdfToDevice: () -> Unit,
    onSharePdf: () -> Unit,
    onDismiss: () -> Unit
) {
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
                    text = "Xuất ấn phẩm PDF ($totalPages trang)",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = LoraFontFamily),
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Toàn bộ trang được đóng gói ngoại tuyến thành một tệp PDF sắc nét tỷ lệ 4:5 (1080 × 1350 px), giữ nguyên thứ tự và đầy đủ dấu tiếng Việt.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onSavePdfToDevice()
                    },
                    modifier = Modifier.weight(1f).testTag("export_pdf_save")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Lưu PDF")
                }
                Button(
                    onClick = {
                        onDismiss()
                        onSharePdf()
                    },
                    modifier = Modifier.weight(1f).testTag("export_pdf_share")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Chia sẻ PDF")
                }
            }
        }
    }
}
