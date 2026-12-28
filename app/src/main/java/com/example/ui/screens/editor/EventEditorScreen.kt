package com.example.ui.screens.editor

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CenterFocusWeak
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.CategoryEntity
import com.example.data.local.ImportanceLevel
import com.example.data.preferences.ReaderFontStyle
import com.example.ui.components.DeleteEventConfirmDialog
import com.example.ui.components.EditorialRichArticleBody
import com.example.ui.components.FullScreenPhotoViewerDialog
import com.example.ui.theme.LoraFontFamily
import com.example.util.CategoryIconMapper
import com.example.util.MementoRichText
import com.example.util.VietnameseDateTimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventEditorScreen(
    viewModel: EventEditorViewModel,
    onSuppressNextAutoLock: () -> Unit = {},
    onNavigateBack: () -> Unit,
    onSaved: (Long) -> Unit,
    onDeleted: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showCreateCategoryDialog by remember { mutableStateOf(false) }
    var showImportanceMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDiscardWarning by remember { mutableStateOf(false) }
    var previewPhotoIndex by remember { mutableIntStateOf(-1) }
    var insertPhotoCaptionIndex by remember { mutableIntStateOf(-1) }
    var isPreviewMode by remember { mutableStateOf(false) }
    var isFocusMode by remember { mutableStateOf(false) }

    var descriptionFieldValue by remember { mutableStateOf(TextFieldValue(uiState.description)) }
    var undoStack by remember { mutableStateOf<List<TextFieldValue>>(emptyList()) }

    fun pushUndoSnapshot(snapshot: TextFieldValue) {
        if (undoStack.lastOrNull()?.text == snapshot.text) return
        val next = (undoStack + snapshot).takeLast(25)
        undoStack = next
    }

    LaunchedEffect(uiState.description) {
        if (descriptionFieldValue.text != uiState.description) {
            val clampedStart = descriptionFieldValue.selection.start.coerceIn(0, uiState.description.length)
            val clampedEnd = descriptionFieldValue.selection.end.coerceIn(0, uiState.description.length)
            descriptionFieldValue = TextFieldValue(
                text = uiState.description,
                selection = TextRange(clampedStart, clampedEnd)
            )
        }
    }

    val titleFocusRequester = remember { FocusRequester() }
    val descriptionFocusRequester = remember { FocusRequester() }
    var hasAutoFocusedTitle by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.isLoaded, uiState.isEditMode) {
        if (uiState.isLoaded && !uiState.isEditMode && !hasAutoFocusedTitle) {
            hasAutoFocusedTitle = true
            try {
                titleFocusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

    fun applyEditorTransform(transform: (TextFieldValue) -> TextFieldValue) {
        pushUndoSnapshot(descriptionFieldValue)
        val next = transform(descriptionFieldValue)
        descriptionFieldValue = next
        viewModel.onDescriptionChange(next.text)
        try {
            descriptionFocusRequester.requestFocus()
        } catch (_: Exception) {
        }
    }

    fun performUndo() {
        val previous = undoStack.lastOrNull() ?: return
        undoStack = undoStack.dropLast(1)
        descriptionFieldValue = previous
        viewModel.onDescriptionChange(previous.text)
    }

    fun attemptBack() {
        if (uiState.hasUnsavedChanges) {
            showDiscardWarning = true
        } else {
            viewModel.discardDraftAndCleanup(onNavigateBack)
        }
    }

    BackHandler(enabled = uiState.hasUnsavedChanges) {
        showDiscardWarning = true
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        viewModel.onPhotosPicked(uris)
    }

    fun launchPhotoPicker() {
        onSuppressNextAutoLock()
        try {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } catch (_: ActivityNotFoundException) {
        }
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val selectedCategory = categories.firstOrNull { it.id == uiState.selectedCategoryId }
    val todayMillis = remember { VietnameseDateTimeUtils.todayUtcMidnightMillis() }
    val yesterdayMillis = remember { VietnameseDateTimeUtils.addDaysUtc(todayMillis, -1) }
    val wordStats = remember(uiState.description) { MementoRichText.countWords(uiState.description) }
    val inlineIndices = remember(uiState.description) { MementoRichText.extractInlineImageIndices(uiState.description) }

    val dateChipLabel = when (uiState.eventDate) {
        todayMillis -> "Hôm nay"
        yesterdayMillis -> "Hôm qua"
        else -> VietnameseDateTimeUtils.formatDateDdMmYyyy(uiState.eventDate)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = if (uiState.isEditMode) {
                                stringResource(R.string.editor_title_edit)
                            } else {
                                "Trang viết mới"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = LoraFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                wordStats.wordCount == 0 -> "Sẵn sàng ghi chép"
                                wordStats.wordCount >= 180 -> "${wordStats.wordCount} từ • ~${wordStats.estimatedMinutes} phút đọc"
                                else -> "${wordStats.wordCount} từ"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { attemptBack() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("editor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { isFocusMode = !isFocusMode },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("editor_focus_toggle")
                    ) {
                        Icon(
                            imageVector = if (isFocusMode) {
                                Icons.Rounded.CenterFocusWeak
                            } else {
                                Icons.Rounded.CenterFocusStrong
                            },
                            contentDescription = if (isFocusMode) "Hiện thông tin bài viết" else "Chế độ tập trung viết",
                            tint = if (isFocusMode) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    IconButton(
                        onClick = { isPreviewMode = !isPreviewMode },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("editor_preview_toggle")
                    ) {
                        Icon(
                            imageVector = if (isPreviewMode) {
                                Icons.Rounded.EditNote
                            } else {
                                Icons.Rounded.Visibility
                            },
                            contentDescription = if (isPreviewMode) "Quay lại viết" else "Xem trước trang đọc",
                            tint = if (isPreviewMode) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    if (uiState.isEditMode && !isFocusMode) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("editor_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.editor_delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .minimumInteractiveComponentSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Button(
                            onClick = { viewModel.saveEvent(onSaved) },
                            enabled = !uiState.isSaving,
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .testTag("editor_save_button")
                        ) {
                            Text(
                                text = "Lưu",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            if (!isPreviewMode) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 1.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EditorToolbarIconButton(
                                icon = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = "Hoàn tác",
                                enabled = undoStack.isNotEmpty(),
                                testTag = "editor_fmt_undo",
                                onClick = { performUndo() }
                            )
                            VerticalToolbarDivider()
                            EditorToolbarIconButton(
                                icon = Icons.Rounded.FormatBold,
                                contentDescription = "Chữ đậm",
                                testTag = "editor_fmt_bold",
                                onClick = { applyEditorTransform { MementoRichText.applyInlineWrap(it, "**") } }
                            )
                            EditorToolbarIconButton(
                                icon = Icons.Rounded.FormatItalic,
                                contentDescription = "Chữ nghiêng",
                                testTag = "editor_fmt_italic",
                                onClick = { applyEditorTransform { MementoRichText.applyInlineWrap(it, "*") } }
                            )
                            EditorToolbarIconButton(
                                icon = Icons.Rounded.Title,
                                contentDescription = "Tiêu đề mục",
                                testTag = "editor_fmt_heading",
                                onClick = { applyEditorTransform { MementoRichText.toggleLinePrefix(it, "## ") } }
                            )
                            EditorToolbarIconButton(
                                icon = Icons.Rounded.FormatQuote,
                                contentDescription = "Khối trích dẫn",
                                testTag = "editor_fmt_quote",
                                onClick = { applyEditorTransform { MementoRichText.toggleLinePrefix(it, "> ") } }
                            )
                            EditorToolbarIconButton(
                                icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                                contentDescription = "Danh sách gạch đầu dòng",
                                testTag = "editor_fmt_bullet",
                                onClick = { applyEditorTransform { MementoRichText.toggleLinePrefix(it, "- ") } }
                            )
                            EditorToolbarIconButton(
                                icon = Icons.Rounded.HorizontalRule,
                                contentDescription = "Chèn dấu ngắt đoạn hoa văn",
                                testTag = "editor_fmt_divider",
                                onClick = { applyEditorTransform { MementoRichText.insertBlockSnippet(it, "---") } }
                            )
                            VerticalToolbarDivider()
                            EditorToolbarIconButton(
                                icon = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = "Thêm hoặc chèn ảnh vào bài",
                                testTag = "editor_add_photo_button",
                                onClick = { launchPhotoPicker() }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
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
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Compact Metadata Strip (hidden in Focus Mode)
                AnimatedVisibility(visible = !isFocusMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PaperMetaChip(
                            icon = Icons.Rounded.CalendarMonth,
                            label = dateChipLabel,
                            highlighted = true,
                            testTag = "editor_date_picker_button",
                            onClick = { showDatePicker = true }
                        )
                        PaperMetaChip(
                            icon = Icons.Rounded.Schedule,
                            label = uiState.eventTime ?: "Giờ",
                            highlighted = uiState.eventTime != null,
                            testTag = "editor_time_picker_button",
                            onClick = { showTimePicker = true }
                        )
                        val rawCatColor = selectedCategory?.let { Color(it.color) }
                        val catTint = when {
                            rawCatColor == null -> null
                            isDark && rawCatColor.luminance() < 0.35f -> lerp(rawCatColor, Color.White, 0.45f)
                            else -> rawCatColor
                        }
                        PaperMetaChip(
                            icon = selectedCategory?.let { CategoryIconMapper.iconFor(it.icon) }
                                ?: Icons.Rounded.Category,
                            label = selectedCategory?.name ?: "Danh mục",
                            accentTint = catTint,
                            highlighted = selectedCategory != null,
                            testTag = "editor_category_selector",
                            onClick = { showCategoryDialog = true }
                        )
                        Box {
                            PaperMetaChip(
                                icon = Icons.Rounded.Flag,
                                label = uiState.importance.labelVi,
                                highlighted = uiState.importance != ImportanceLevel.NORMAL,
                                testTag = "editor_importance_selector",
                                onClick = { showImportanceMenu = true }
                            )
                            DropdownMenu(
                                expanded = showImportanceMenu,
                                onDismissRequest = { showImportanceMenu = false }
                            ) {
                                ImportanceLevel.entries.forEach { level ->
                                    val selected = uiState.importance == level
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = level.labelVi,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                        },
                                        trailingIcon = if (selected) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = "Đã chọn",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        } else null,
                                        onClick = {
                                            showImportanceMenu = false
                                            viewModel.onImportanceSelected(level)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Borderless Literary Title on Open Paper
                val transparentFieldColors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    errorContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    errorIndicatorColor = Color.Transparent
                )

                TextField(
                    value = uiState.title,
                    onValueChange = viewModel::onTitleChange,
                    placeholder = {
                        Text(
                            text = "Tiêu đề bài viết...",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = LoraFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                lineHeight = 32.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f)
                        )
                    },
                    textStyle = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = LoraFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        lineHeight = 32.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    isError = uiState.titleError != null,
                    singleLine = false,
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = {
                            try {
                                descriptionFocusRequester.requestFocus()
                            } catch (_: Exception) {
                            }
                        }
                    ),
                    colors = transparentFieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(titleFocusRequester)
                        .testTag("editor_title_input")
                )

                if (uiState.titleError != null) {
                    Text(
                        text = uiState.titleError.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // Delicate chapter rule under title
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                    )
                    Text(
                        text = "✦",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    )
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }

                // Gentle Template Starter Chips for fresh blank entries
                AnimatedVisibility(
                    visible = !uiState.isEditMode && uiState.description.isBlank() && !isFocusMode && !isPreviewMode
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Gợi ý khung viết",
                            style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MementoRichText.writingTemplates.forEach { template ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable {
                                            pushUndoSnapshot(descriptionFieldValue)
                                            val next = TextFieldValue(
                                                text = template.body,
                                                selection = TextRange(template.body.length)
                                            )
                                            descriptionFieldValue = next
                                            viewModel.onDescriptionChange(next.text)
                                            try {
                                                descriptionFocusRequester.requestFocus()
                                            } catch (_: Exception) {
                                            }
                                        }
                                        .testTag("editor_template_${template.id}")
                                ) {
                                    Text(
                                        text = template.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = LoraFontFamily
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Body: Open Writing Canvas OR Literary Reader Preview
                if (!isPreviewMode) {
                    TextField(
                        value = descriptionFieldValue,
                        onValueChange = { updated ->
                            if (updated.text != descriptionFieldValue.text &&
                                kotlin.math.abs(updated.text.length - descriptionFieldValue.text.length) > 12
                            ) {
                                pushUndoSnapshot(descriptionFieldValue)
                            }
                            descriptionFieldValue = updated
                            viewModel.onDescriptionChange(updated.text)
                        },
                        placeholder = {
                            Text(
                                text = "Bắt đầu viết những dòng suy ngẫm của bạn...\n\nMẹo: Dùng thanh công cụ bên dưới để in đậm, trích dẫn, ngắt đoạn hoặc chèn ảnh minh họa kèm chú thích.",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = LoraFontFamily,
                                    fontSize = 17.sp,
                                    lineHeight = 27.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.56f)
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = LoraFontFamily,
                            fontSize = 17.sp,
                            lineHeight = 27.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Start
                        ),
                        singleLine = false,
                        minLines = 12,
                        maxLines = Int.MAX_VALUE,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Default
                        ),
                        colors = transparentFieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(descriptionFocusRequester)
                            .testTag("editor_description_input")
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 240.dp)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("editor_preview_surface")
                    ) {
                        if (uiState.description.isBlank()) {
                            Text(
                                text = "Chưa có nội dung để xem trước. Chạm biểu tượng bút ở góc trên để tiếp tục viết.",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = LoraFontFamily,
                                    fontStyle = FontStyle.Italic
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp)
                            )
                        } else {
                            EditorialRichArticleBody(
                                rawText = uiState.description,
                                fontStyle = ReaderFontStyle.EDITORIAL,
                                attachments = uiState.attachments,
                                onInlinePhotoClick = { idx -> previewPhotoIndex = idx },
                                showEndOrnament = true,
                                enableLiteraryOpening = true
                            )
                        }
                    }
                }

                // Attached Photos Strip (with "Chèn" inline button!)
                AnimatedVisibility(visible = uiState.attachments.isNotEmpty() && !isFocusMode) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Ảnh đính kèm (${uiState.attachments.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Chạm \"Chèn\" để đặt ảnh kèm chú thích vào bài",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsIndexed(uiState.attachments, key = { idx, path -> "${idx}_$path" }) { index, path ->
                                val context = LocalContext.current
                                val existingFile by produceState<File?>(
                                    initialValue = null,
                                    key1 = path
                                ) {
                                    value = withContext(Dispatchers.IO) {
                                        File(path).takeIf { it.exists() && it.isFile }
                                    }
                                }
                                val photoFile = existingFile
                                val isPlacedInline = (index + 1) in inlineIndices

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(96.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(
                                                if (isPlacedInline) 1.5.dp else 1.dp,
                                                if (isPlacedInline) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant
                                                },
                                                RoundedCornerShape(14.dp)
                                            )
                                            .clickable(enabled = photoFile != null) { previewPhotoIndex = index }
                                    ) {
                                        if (photoFile != null) {
                                            val tileRequest = remember(photoFile.path, context) {
                                                ImageRequest.Builder(context)
                                                    .data(photoFile)
                                                    .size(288, 288)
                                                    .crossfade(true)
                                                    .build()
                                            }
                                            AsyncImage(
                                                model = tileRequest,
                                                contentDescription = "Ảnh đính kèm ${index + 1}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.BrokenImage,
                                                        contentDescription = "Ảnh bị thiếu",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(3.dp)
                                                .minimumInteractiveComponentSize()
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.65f))
                                                .clickable { viewModel.onRemovePhoto(path) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Gỡ ảnh",
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }

                                    if (!isPreviewMode) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (isPlacedInline) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable { insertPhotoCaptionIndex = index + 1 }
                                                .testTag("editor_insert_photo_${index + 1}")
                                        ) {
                                            Text(
                                                text = if (isPlacedInline) "Đã chèn #${index + 1}" else "Chèn ảnh #${index + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isPlacedInline) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (isPreviewMode) 32.dp else 20.dp))
                if (isPreviewMode) {
                    Spacer(modifier = Modifier.navigationBarsPadding())
                }
            }
        }
    }

    if (insertPhotoCaptionIndex > 0) {
        var caption by remember { mutableStateOf("") }
        val photoNumber = insertPhotoCaptionIndex
        AlertDialog(
            onDismissRequest = { insertPhotoCaptionIndex = -1 },
            title = {
                Text(
                    text = "Chèn ảnh #$photoNumber vào bài",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = LoraFontFamily),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Ảnh sẽ được đặt tại vị trí con trỏ trong bài viết.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it },
                        label = { Text("Chú thích dưới ảnh (tùy chọn)") },
                        placeholder = { Text("Ví dụ: Chiều muộn bên hồ...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        insertPhotoCaptionIndex = -1
                        applyEditorTransform {
                            MementoRichText.insertInlineImageMarker(
                                value = it,
                                oneBasedIndex = photoNumber,
                                caption = caption
                            )
                        }
                    }
                ) {
                    Text("Chèn vào bài")
                }
            },
            dismissButton = {
                TextButton(onClick = { insertPhotoCaptionIndex = -1 }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showCategoryDialog) {
        CategorySelectionDialog(
            categories = categories,
            selectedCategoryId = uiState.selectedCategoryId,
            onSelectCategory = { catId ->
                viewModel.onCategorySelected(catId)
                showCategoryDialog = false
            },
            onCreateNewClick = {
                showCategoryDialog = false
                showCreateCategoryDialog = true
            },
            onDismiss = { showCategoryDialog = false }
        )
    }

    if (showCreateCategoryDialog) {
        EditorCreateCategoryDialog(
            onDismiss = { showCreateCategoryDialog = false },
            onCreate = { name, icon, color ->
                viewModel.createAndSelectCategory(name, icon, color)
                showCreateCategoryDialog = false
            }
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = uiState.eventDate
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { picked ->
                            viewModel.onDateSelected(picked)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val parsed = VietnameseDateTimeUtils.parseTime24h(uiState.eventTime)
        val timePickerState = rememberTimePickerState(
            initialHour = parsed?.first ?: 9,
            initialMinute = parsed?.second ?: 0,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = {
                Text(
                    text = "Chọn giờ diễn ra (24h)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimePicker(state = timePickerState)
                    if (uiState.eventTime != null) {
                        TextButton(
                            onClick = {
                                viewModel.onClearTime()
                                showTimePicker = false
                            }
                        ) {
                            Text(
                                text = "Bỏ đặt giờ",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.onTimeSelected(timePickerState.hour, timePickerState.minute)
                        showTimePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showDeleteConfirm) {
        DeleteEventConfirmDialog(
            eventTitle = uiState.existingEvent?.title ?: uiState.title,
            eventDateLabel = VietnameseDateTimeUtils.formatDateDdMmYyyy(uiState.eventDate),
            photoCount = uiState.existingEvent?.attachments?.size ?: uiState.attachments.size,
            onConfirmDelete = {
                showDeleteConfirm = false
                viewModel.deleteEvent(onDeleted)
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    if (showDiscardWarning) {
        AlertDialog(
            onDismissRequest = { showDiscardWarning = false },
            title = {
                Text(
                    text = "Bỏ thay đổi chưa lưu?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text("Bạn có nội dung chưa được lưu. Nếu rời khỏi bây giờ, các thay đổi vừa nhập sẽ bị hủy bỏ.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardWarning = false
                        viewModel.discardDraftAndCleanup(onNavigateBack)
                    }
                ) {
                    Text(
                        text = "Bỏ thay đổi",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardWarning = false }) {
                    Text("Tiếp tục sửa")
                }
            }
        )
    }

    if (previewPhotoIndex >= 0 && previewPhotoIndex < uiState.attachments.size) {
        FullScreenPhotoViewerDialog(
            photoPaths = uiState.attachments,
            initialIndex = previewPhotoIndex,
            onDismiss = { previewPhotoIndex = -1 }
        )
    }
}

@Composable
private fun PaperMetaChip(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    testTag: String,
    accentTint: Color? = null,
    onClick: () -> Unit
) {
    val containerColor = if (highlighted) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = when {
        accentTint != null -> accentTint
        highlighted -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        border = BorderStroke(
            0.75.dp,
            if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (highlighted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VerticalToolbarDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .width(1.dp)
            .height(22.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

@Composable
private fun EditorToolbarIconButton(
    icon: ImageVector,
    contentDescription: String,
    testTag: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            },
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
private fun CategorySelectionDialog(
    categories: List<CategoryEntity>,
    selectedCategoryId: Long?,
    onSelectCategory: (Long?) -> Unit,
    onCreateNewClick: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Chọn danh mục",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item(key = "none") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectCategory(null) }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Category,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.editor_field_category_none),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                            if (selectedCategoryId == null) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Đã chọn",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    items(categories, key = { it.id }) { category ->
                        val accent = Color(category.color)
                        val isSelected = selectedCategoryId == category.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .clickable { onSelectCategory(category.id) }
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                .testTag("category_dialog_item_${category.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = accent.copy(alpha = 0.16f),
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = CategoryIconMapper.iconFor(category.icon),
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = category.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Đã chọn",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                OutlinedButton(
                    onClick = onCreateNewClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_create_category_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tạo danh mục mới")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorCreateCategoryDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedIcon by remember { mutableStateOf("star") }
    var selectedColor by remember { mutableLongStateOf(CategoryIconMapper.colorSwatches.first()) }
    var nameError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Tạo danh mục mới",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (it.isNotBlank()) nameError = null
                    },
                    label = { Text("Tên danh mục *") },
                    isError = nameError != null,
                    supportingText = nameError?.let { err -> { Text(err) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Biểu tượng",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryIconMapper.options.forEach { option ->
                        val isSelected = selectedIcon == option.key
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedIcon = option.key },
                            color = if (isSelected) {
                                Color(selectedColor).copy(alpha = 0.2f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = if (isSelected) {
                                BorderStroke(2.dp, Color(selectedColor))
                            } else null,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = option.icon,
                                    contentDescription = option.labelVi,
                                    tint = if (isSelected) Color(selectedColor) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Màu sắc",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryIconMapper.colorSwatches.forEach { swatch ->
                        val isSelected = selectedColor == swatch
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(swatch))
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { selectedColor = swatch },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isBlank()) {
                        nameError = "Vui lòng nhập tên danh mục"
                    } else {
                        onCreate(name.trim(), selectedIcon, selectedColor)
                    }
                }
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
