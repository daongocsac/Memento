package com.example.ui.screens.detail

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.R
import com.example.data.local.EventWithCategory
import com.example.data.storage.PhotoExportHelper
import com.example.ui.components.CategoryBadge
import com.example.ui.components.DeleteEventConfirmDialog
import com.example.ui.components.EditorialRichArticleBody
import com.example.ui.components.FullScreenPhotoViewerDialog
import com.example.ui.components.ImportanceBadge
import com.example.ui.components.ReaderTypographyControlsBar
import androidx.compose.ui.graphics.toArgb
import com.example.ui.theme.LoraFontFamily
import com.example.util.MementoRichText
import com.example.util.ShareArticleHelper
import com.example.util.VietnameseDateTimeUtils
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventDetailScreen(
    viewModel: EventDetailViewModel,
    onSuppressNextAutoLock: () -> Unit = {},
    onNavigateBack: () -> Unit,
    onEditClick: (Long) -> Unit,
    onPublishMagazineClick: (Long) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showReaderSettings by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var exportingShareMode by remember { mutableIntStateOf(0) } // 0 = idle, 1 = carousel, 2 = single image
    val isExportingShareImage = exportingShareMode != 0
    var previewPhotoIndex by remember { mutableIntStateOf(-1) }
    var isSavingPhotos by remember { mutableStateOf(false) }
    var pendingSinglePhoto by remember { mutableStateOf<File?>(null) }
    var pendingMultiPhotos by remember { mutableStateOf<List<File>>(emptyList()) }

    val singlePhotoSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/*")
    ) { destUri ->
        val source = pendingSinglePhoto
        pendingSinglePhoto = null
        if (destUri != null && source != null) {
            isSavingPhotos = true
            coroutineScope.launch {
                val ok = PhotoExportHelper.copyPhotoToUri(context, source, destUri)
                isSavingPhotos = false
                snackbarHostState.showSnackbar(
                    if (ok) "Đã lưu ảnh về thiết bị." else "Không thể lưu ảnh vào vị trí đã chọn."
                )
            }
        }
    }

    val multiPhotoTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        val files = pendingMultiPhotos
        pendingMultiPhotos = emptyList()
        if (treeUri != null && files.isNotEmpty()) {
            isSavingPhotos = true
            coroutineScope.launch {
                val res = PhotoExportHelper.copyPhotosToTreeUri(context, files, treeUri)
                isSavingPhotos = false
                snackbarHostState.showSnackbar(res.messageVi)
            }
        }
    }

    fun exportAttachedPhotos(paths: List<String>) {
        if (isSavingPhotos || paths.isEmpty()) return
        coroutineScope.launch {
            val files = withContext(Dispatchers.IO) {
                paths.map { File(it) }.filter { it.exists() && it.isFile }
            }
            if (files.isEmpty()) {
                snackbarHostState.showSnackbar("Không tìm thấy tệp ảnh trên thiết bị.")
                return@launch
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                isSavingPhotos = true
                val res = PhotoExportHelper.savePhotosToDeviceGallery(context, files)
                isSavingPhotos = false
                snackbarHostState.showSnackbar(res.messageVi)
            } else if (files.size == 1) {
                pendingSinglePhoto = files.first()
                onSuppressNextAutoLock()
                singlePhotoSaveLauncher.launch(PhotoExportHelper.buildExportFileName(files.first()))
            } else {
                pendingMultiPhotos = files
                onSuppressNextAutoLock()
                multiPhotoTreeLauncher.launch(null)
            }
        }
    }

    fun openShareSheet() {
        showShareSheet = true
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.detail_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    uiState.eventWithCategory?.let { item ->
                        IconButton(
                            onClick = { showReaderSettings = !showReaderSettings },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("detail_reader_settings_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FormatSize,
                                contentDescription = "Tùy chỉnh cỡ chữ và kiểu chữ",
                                tint = if (showReaderSettings) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        IconButton(
                            onClick = { onPublishMagazineClick(item.event.id) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("detail_publish_magazine_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MenuBook,
                                contentDescription = "Xuất bản tạp chí",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { openShareSheet() },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("detail_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Chia sẻ sự kiện",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { onEditClick(item.event.id) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("detail_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.action_edit),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("detail_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            uiState.eventWithCategory == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Không tìm thấy sự kiện",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            else -> {
                val item = uiState.eventWithCategory!!
                val event = item.event
                val category = item.category

                val inlineImageIndices = remember(event.description) {
                    MementoRichText.extractInlineImageIndices(event.description)
                }
                val wordStats = remember(event.description) {
                    MementoRichText.countWords(event.description)
                }
                val heroPhotoFile by produceState<File?>(
                    initialValue = null,
                    key1 = event.attachments.firstOrNull(),
                    key2 = inlineImageIndices
                ) {
                    val firstPath = event.attachments.firstOrNull()
                    value = if (firstPath != null && 1 !in inlineImageIndices) {
                        withContext(Dispatchers.IO) {
                            File(firstPath).takeIf { it.exists() && it.isFile }
                        }
                    } else {
                        null
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        AnimatedVisibility(visible = showReaderSettings) {
                            ReaderTypographyControlsBar(
                                fontStyle = uiState.readerFontStyle,
                                textSize = uiState.readerTextSize,
                                onFontStyleChange = viewModel::setReaderFontStyle,
                                onTextSizeChange = viewModel::setReaderTextSize,
                                currentThemeMode = uiState.themeMode,
                                onThemeModeChange = viewModel::setThemeMode
                            )
                        }

                        // Magazine Editorial Header (borderless open canvas)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (category != null) {
                                    CategoryBadge(category = category)
                                }
                                ImportanceBadge(importance = event.importance)
                                if (event.completedAt != null) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(
                                            0.5.dp,
                                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "Hoàn thành",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                                if (wordStats.wordCount > 0) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        val label = if (wordStats.wordCount >= 180) {
                                            "${wordStats.wordCount} từ • ${wordStats.estimatedMinutes} phút đọc"
                                        } else {
                                            "${wordStats.wordCount} từ"
                                        }
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            SelectionContainer {
                                Text(
                                    text = event.title,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = LoraFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = VietnameseDateTimeUtils.formatFullDateVi(event.eventDate),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                if (!event.eventTime.isNullOrBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = event.eventTime,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        // Hero Cover Photo
                        val coverFile = heroPhotoFile
                        if (coverFile != null) {
                            val heroRequest = remember(coverFile.path, context) {
                                ImageRequest.Builder(context)
                                    .data(coverFile)
                                    .size(1200, 750)
                                    .crossfade(true)
                                    .build()
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                                    .aspectRatio(16f / 10f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant,
                                        RoundedCornerShape(18.dp)
                                    )
                                    .clickable { previewPhotoIndex = 0 }
                            ) {
                                AsyncImage(
                                    model = heroRequest,
                                    contentDescription = "Ảnh bìa bài viết",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (event.attachments.size > 1) {
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.62f),
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PhotoLibrary,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "1/${event.attachments.size} ảnh",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Borderless Editorial Article Canvas
                        if (event.description.isNotBlank()) {
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            SelectionContainer {
                                EditorialRichArticleBody(
                                    rawText = event.description,
                                    fontStyle = uiState.readerFontStyle,
                                    textSize = uiState.readerTextSize,
                                    attachments = event.attachments,
                                    onInlinePhotoClick = { idx -> previewPhotoIndex = idx },
                                    showEndOrnament = true,
                                    enableLiteraryOpening = true,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }
                        }

                        // Attached Photos Gallery
                        if (event.attachments.isNotEmpty()) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Tất cả ảnh (${event.attachments.size})",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "Chạm vào ảnh để phóng to hoặc lưu từng ảnh",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        TextButton(
                                            onClick = { exportAttachedPhotos(event.attachments) },
                                            enabled = !isSavingPhotos,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("detail_save_photos_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Download,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = when {
                                                    isSavingPhotos -> "Đang lưu..."
                                                    event.attachments.size > 1 -> "Lưu tất cả"
                                                    else -> "Lưu ảnh"
                                                }
                                            )
                                        }
                                    }
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        itemsIndexed(event.attachments, key = { idx, path -> "${idx}_$path" }) { index, path ->
                                            val photoFile by produceState<File?>(
                                                initialValue = null,
                                                key1 = path
                                            ) {
                                                value = withContext(Dispatchers.IO) {
                                                    File(path).takeIf { it.exists() && it.isFile }
                                                }
                                            }
                                            val existingFile = photoFile
                                            if (existingFile != null) {
                                                val tileRequest = remember(existingFile.path, context) {
                                                    ImageRequest.Builder(context)
                                                        .data(existingFile)
                                                        .size(432, 432)
                                                        .crossfade(true)
                                                        .build()
                                                }
                                                AsyncImage(
                                                    model = tileRequest,
                                                    contentDescription = "Ảnh kỷ niệm ${index + 1}",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(144.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .border(
                                                            1.dp,
                                                            MaterialTheme.colorScheme.outlineVariant,
                                                            RoundedCornerShape(14.dp)
                                                        )
                                                        .clickable { previewPhotoIndex = index }
                                                )
                                            } else {
                                                Surface(
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                    modifier = Modifier.size(144.dp)
                                                ) {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .padding(10.dp),
                                                        verticalArrangement = Arrangement.Center,
                                                        horizontalAlignment = Alignment.CenterHorizontally
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.BrokenImage,
                                                            contentDescription = "Ảnh bị thiếu",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(28.dp)
                                                        )
                                                        Spacer(modifier = Modifier.height(6.dp))
                                                        Text(
                                                            text = "Ảnh không còn trên máy",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Timestamp Metadata Card (eventDate vs createdAt vs updatedAt)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Tiến trình thời gian",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                MetadataRow(
                                    label = stringResource(R.string.detail_event_date),
                                    value = buildString {
                                        append(VietnameseDateTimeUtils.formatDateDdMmYyyy(event.eventDate))
                                        if (!event.eventTime.isNullOrBlank()) {
                                            append(" • ${event.eventTime}")
                                        }
                                    }
                                )
                                MetadataRow(
                                    label = stringResource(R.string.detail_recorded_at),
                                    value = VietnameseDateTimeUtils.formatInstantDateTime(event.createdAt)
                                )
                                MetadataRow(
                                    label = stringResource(R.string.detail_updated_at),
                                    value = VietnameseDateTimeUtils.formatInstantDateTime(event.updatedAt)
                                )

                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )

                                val isCompleted = event.completedAt != null
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { viewModel.toggleCompleted(!isCompleted) }
                                        .padding(vertical = 2.dp, horizontal = 2.dp)
                                        .testTag("detail_completed_checkbox_row"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isCompleted,
                                        onCheckedChange = { checked -> viewModel.toggleCompleted(checked) },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = MaterialTheme.colorScheme.tertiary,
                                            checkmarkColor = MaterialTheme.colorScheme.onTertiary,
                                            uncheckedColor = MaterialTheme.colorScheme.outline
                                        ),
                                        modifier = Modifier.testTag("detail_completed_checkbox")
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.detail_completed_at),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = event.completedAt?.let {
                                            VietnameseDateTimeUtils.formatInstantDateTime(it)
                                        } ?: "Chưa hoàn thành",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isCompleted) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        fontWeight = if (isCompleted) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                        }

                        // Bottom Quick Actions Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { openShareSheet() },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Chia sẻ")
                            }
                            Button(
                                onClick = { onEditClick(event.id) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_edit))
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        val targetEvent = uiState.eventWithCategory?.event
        DeleteEventConfirmDialog(
            eventTitle = targetEvent?.title.orEmpty(),
            eventDateLabel = targetEvent?.let { VietnameseDateTimeUtils.formatDateDdMmYyyy(it.eventDate) },
            photoCount = targetEvent?.attachments?.size ?: 0,
            onConfirmDelete = {
                showDeleteConfirm = false
                viewModel.deleteEvent(onNavigateBack)
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    val currentAttachments = uiState.eventWithCategory?.event?.attachments.orEmpty()
    if (previewPhotoIndex >= 0 && previewPhotoIndex < currentAttachments.size) {
        FullScreenPhotoViewerDialog(
            photoPaths = currentAttachments,
            initialIndex = previewPhotoIndex,
            onSuppressNextAutoLock = onSuppressNextAutoLock,
            onDismiss = { previewPhotoIndex = -1 }
        )
    }

    val shareItem = uiState.eventWithCategory
    if (showShareSheet && shareItem != null) {
        val bgArgb = MaterialTheme.colorScheme.background.toArgb()
        val textArgb = MaterialTheme.colorScheme.onSurface.toArgb()
        val mutedArgb = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
        val primaryArgb = MaterialTheme.colorScheme.primary.toArgb()
        val outlineArgb = MaterialTheme.colorScheme.outlineVariant.toArgb()
        val quoteBgArgb = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f).toArgb()

        ModalBottomSheet(
            onDismissRequest = { if (!isExportingShareImage) showShareSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Chia sẻ bài viết",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = LoraFontFamily),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Xuất bộ ảnh tạp chí 4:5 tự động bố trí ảnh lớn, chia cột báo và cân đối chữ tràn đều trên từng trang khi đăng Facebook. Ứng dụng tự chép sẵn tiêu đề để bạn dán nhanh.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ShareOptionTile(
                    icon = Icons.Rounded.MenuBook,
                    title = "Xuất bản tạp chí (Studio 24 phong cách)",
                    subtitle = "Dàn trang ngoại tuyến, tùy chỉnh bố cục, cắt ảnh & xuất PNG / JPEG / PDF",
                    enabled = !isExportingShareImage,
                    testTag = "share_option_editorial_studio",
                    onClick = {
                        showShareSheet = false
                        onPublishMagazineClick(shareItem.event.id)
                    }
                )

                ShareOptionTile(
                    icon = Icons.Rounded.AutoStories,
                    title = if (exportingShareMode == 1) {
                        "Đang dàn trang tạp chí..."
                    } else {
                        "Xuất bộ ảnh tạp chí 4:5 (tối ưu Facebook)"
                    },
                    subtitle = "Tự bố trí ảnh lớn, ghép ảnh đôi/bộ 3, chia 2 cột báo & cân đều từng trang",
                    enabled = !isExportingShareImage,
                    testTag = "share_option_article_carousel",
                    onClick = {
                        exportingShareMode = 1
                        coroutineScope.launch {
                            val pageCount = ShareArticleHelper.exportAndShareArticleCarousel(
                                context = context,
                                item = shareItem,
                                backgroundColor = bgArgb,
                                textColor = textArgb,
                                mutedColor = mutedArgb,
                                primaryColor = primaryArgb,
                                outlineColor = outlineArgb,
                                quoteBgColor = quoteBgArgb,
                                onSuppressNextAutoLock = onSuppressNextAutoLock
                            )
                            exportingShareMode = 0
                            showShareSheet = false
                            if (pageCount > 0) {
                                snackbarHostState.showSnackbar(
                                    "Đã dàn xong $pageCount trang tạp chí (4:5). Đã chép sẵn tiêu đề để dán lên Facebook!"
                                )
                            } else {
                                snackbarHostState.showSnackbar("Không thể xuất bộ ảnh bài viết. Hãy thử lại.")
                            }
                        }
                    }
                )

                ShareOptionTile(
                    icon = Icons.Rounded.ContentCopy,
                    title = if (shareItem.event.attachments.isNotEmpty()) {
                        "Chép nội dung & gửi kèm ảnh (${shareItem.event.attachments.size})"
                    } else {
                        "Chép nội dung giữ bố cục"
                    },
                    subtitle = "Tốt nhất cho Facebook, Zalo, Messenger (giữ xuống dòng & thụt đầu dòng)",
                    enabled = !isExportingShareImage,
                    testTag = "share_option_text_and_photos",
                    onClick = {
                        showShareSheet = false
                        coroutineScope.launch {
                            val hadPhotos = ShareArticleHelper.shareTextAndPhotosForFacebook(
                                context = context,
                                item = shareItem,
                                onSuppressNextAutoLock = onSuppressNextAutoLock
                            )
                            snackbarHostState.showSnackbar(
                                if (hadPhotos) {
                                    "Đã chép nội dung! Khi mở Facebook bạn chỉ cần bấm Dán."
                                } else {
                                    "Đã chép nội dung bài viết giữ nguyên định dạng."
                                }
                            )
                        }
                    }
                )

                ShareOptionTile(
                    icon = Icons.Rounded.Image,
                    title = if (exportingShareMode == 2) "Đang xuất ảnh dài..." else "Xuất nguyên bài thành 1 ảnh dài",
                    subtitle = "Giữ y nguyên tiêu đề, thụt đầu dòng, trích dẫn và ảnh chèn giữa các đoạn",
                    enabled = !isExportingShareImage,
                    testTag = "share_option_article_image",
                    onClick = {
                        exportingShareMode = 2
                        coroutineScope.launch {
                            val ok = ShareArticleHelper.exportAndShareArticleImage(
                                context = context,
                                item = shareItem,
                                backgroundColor = bgArgb,
                                textColor = textArgb,
                                mutedColor = mutedArgb,
                                primaryColor = primaryArgb,
                                outlineColor = outlineArgb,
                                quoteBgColor = quoteBgArgb,
                                onSuppressNextAutoLock = onSuppressNextAutoLock
                            )
                            exportingShareMode = 0
                            showShareSheet = false
                            if (!ok) {
                                snackbarHostState.showSnackbar("Không thể xuất ảnh bài viết. Hãy thử chia sẻ dạng văn bản.")
                            }
                        }
                    }
                )

                ShareOptionTile(
                    icon = Icons.Rounded.TextSnippet,
                    title = "Chỉ chia sẻ văn bản",
                    subtitle = "Nhẹ gọn, gửi nhanh qua tin nhắn hoặc ghi chú khác",
                    enabled = !isExportingShareImage,
                    testTag = "share_option_text_only",
                    onClick = {
                        showShareSheet = false
                        ShareArticleHelper.sharePlainTextOnly(
                            context = context,
                            item = shareItem,
                            onSuppressNextAutoLock = onSuppressNextAutoLock
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun ShareOptionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetadataRow(
    label: String,
    value: String
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium
        )
    }
}
