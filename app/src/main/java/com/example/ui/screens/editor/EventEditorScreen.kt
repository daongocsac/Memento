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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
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
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatColorText
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.key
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.CategoryEntity
import com.example.data.local.ImportanceLevel
import com.example.data.preferences.ReaderFontStyle
import com.example.ui.components.ArticlePhotoShape
import com.example.ui.components.DeleteEventConfirmDialog
import com.example.ui.components.EditorialRichArticleBody
import com.example.ui.components.FullScreenPhotoViewerDialog
import com.example.ui.components.NaturalAspectPhotoImage
import com.example.ui.components.articlePhotoBorderColor
import com.example.ui.components.articlePhotoShadowElevation
import com.example.ui.components.rememberArticlePhotoInfo
import com.example.ui.theme.BeVietnamProFontFamily
import com.example.ui.theme.LoraFontFamily
import com.example.util.CategoryIconMapper
import com.example.util.InlineImageAlign
import com.example.util.InlineImageWidth
import com.example.util.MementoRichText
import com.example.util.RichTextColor
import com.example.util.VietnameseDateTimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private sealed class EditorSegment {
    abstract val id: Long

    data class TextBlock(
        override val id: Long,
        val value: TextFieldValue
    ) : EditorSegment()

    data class PhotoBlock(
        override val id: Long,
        val oneBasedIndex: Int,
        val caption: String,
        val alignment: InlineImageAlign = InlineImageAlign.CENTER,
        val width: InlineImageWidth = InlineImageWidth.FULL
    ) : EditorSegment() {
        val prefersTextWrap: Boolean
            get() = (alignment == InlineImageAlign.LEFT || alignment == InlineImageAlign.RIGHT) &&
                (width == InlineImageWidth.THIRD || width == InlineImageWidth.HALF)
    }
}

private fun parseDescriptionToSegments(
    rawText: String,
    nextId: () -> Long
): List<EditorSegment> {
    val result = mutableListOf<EditorSegment>()
    val lines = rawText.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val buffer = mutableListOf<String>()

    fun flushText(force: Boolean = false) {
        val text = buffer.joinToString("\n").trim('\n')
        buffer.clear()
        if (text.isNotEmpty() || force) {
            result.add(EditorSegment.TextBlock(id = nextId(), value = TextFieldValue(text)))
        }
    }

    for (line in lines) {
        val inlineImage = MementoRichText.parseInlineImageMarkerLine(line)
        if (inlineImage != null) {
            flushText(force = true)
            result.add(
                EditorSegment.PhotoBlock(
                    id = nextId(),
                    oneBasedIndex = inlineImage.oneBasedIndex,
                    caption = inlineImage.caption,
                    alignment = inlineImage.alignment,
                    width = inlineImage.width
                )
            )
            continue
        }
        buffer.add(line)
    }

    flushText(force = result.isEmpty() || result.last() is EditorSegment.PhotoBlock)
    if (result.isEmpty()) {
        result.add(EditorSegment.TextBlock(id = nextId(), value = TextFieldValue("")))
    }
    return result
}

private fun serializeSegments(segments: List<EditorSegment>): String {
    return buildList {
        segments.forEach { seg ->
            when (seg) {
                is EditorSegment.TextBlock -> {
                    val trimmed = seg.value.text.trim('\n')
                    if (trimmed.isNotBlank()) add(trimmed)
                }
                is EditorSegment.PhotoBlock -> {
                    add(
                        MementoRichText.formatInlineImageMarker(
                            oneBasedIndex = seg.oneBasedIndex,
                            caption = seg.caption,
                            alignment = seg.alignment,
                            width = seg.width
                        )
                    )
                }
            }
        }
    }.joinToString("\n\n")
}

private fun normalizeTextSlots(
    input: List<EditorSegment>,
    nextId: () -> Long
): List<EditorSegment> {
    if (input.isEmpty()) return listOf(EditorSegment.TextBlock(nextId(), TextFieldValue("")))
    val out = mutableListOf<EditorSegment>()
    for (seg in input) {
        if (seg is EditorSegment.PhotoBlock && (out.isEmpty() || out.last() is EditorSegment.PhotoBlock)) {
            out.add(EditorSegment.TextBlock(nextId(), TextFieldValue("")))
        }
        if (seg is EditorSegment.TextBlock && out.lastOrNull() is EditorSegment.TextBlock) {
            val prev = out.removeAt(out.lastIndex) as EditorSegment.TextBlock
            val combined = listOf(prev.value.text.trimEnd('\n'), seg.value.text.trimStart('\n'))
                .filter { it.isNotEmpty() }
                .joinToString("\n\n")
            out.add(prev.copy(value = TextFieldValue(combined, TextRange(combined.length))))
        } else {
            out.add(seg)
        }
    }
    if (out.last() is EditorSegment.PhotoBlock) {
        out.add(EditorSegment.TextBlock(nextId(), TextFieldValue("")))
    }
    return out
}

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
    var showColorPalette by remember { mutableStateOf(false) }
    var selectedTextColor by remember { mutableStateOf(RichTextColor.DEFAULT) }
    var selectedPhotoSegmentId by remember { mutableStateOf<Long?>(null) }

    var nextSegId by remember { mutableLongStateOf(1L) }
    fun allocateId(): Long = nextSegId++

    var segments by remember {
        mutableStateOf(parseDescriptionToSegments(uiState.description, ::allocateId))
    }
    var lastSyncedSerialized by remember { mutableStateOf(serializeSegments(segments)) }
    var activeTextSegmentId by remember {
        mutableLongStateOf(
            segments.filterIsInstance<EditorSegment.TextBlock>().firstOrNull()?.id ?: 0L
        )
    }
    var undoStack by remember { mutableStateOf<List<String>>(emptyList()) }

    fun pushUndo(serialized: String = lastSyncedSerialized) {
        if (undoStack.lastOrNull() == serialized) return
        undoStack = (undoStack + serialized).takeLast(25)
    }

    fun commitSegments(updated: List<EditorSegment>, recordUndo: Boolean = false) {
        if (recordUndo) {
            pushUndo(lastSyncedSerialized)
        }
        val normalized = normalizeTextSlots(updated, ::allocateId)
        val serialized = serializeSegments(normalized)
        segments = normalized
        lastSyncedSerialized = serialized
        if (normalized.none { it.id == activeTextSegmentId && it is EditorSegment.TextBlock }) {
            activeTextSegmentId = normalized.filterIsInstance<EditorSegment.TextBlock>().lastOrNull()?.id ?: 0L
        }
        viewModel.onDescriptionChange(serialized)
    }

    // Re-sync segments only when ViewModel description changes externally (e.g., initial DB load)
    LaunchedEffect(uiState.isLoaded, uiState.description) {
        if (uiState.description != lastSyncedSerialized) {
            val reparsed = parseDescriptionToSegments(uiState.description, ::allocateId)
            segments = reparsed
            lastSyncedSerialized = serializeSegments(reparsed)
            activeTextSegmentId = reparsed.filterIsInstance<EditorSegment.TextBlock>().firstOrNull()?.id ?: 0L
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
        val targetId = segments.firstOrNull {
            it.id == activeTextSegmentId && it is EditorSegment.TextBlock
        }?.id ?: segments.filterIsInstance<EditorSegment.TextBlock>().lastOrNull()?.id ?: return

        pushUndo(lastSyncedSerialized)
        val updated = segments.map { seg ->
            if (seg is EditorSegment.TextBlock && seg.id == targetId) {
                seg.copy(value = transform(seg.value))
            } else {
                seg
            }
        }
        commitSegments(updated, recordUndo = false)
    }

    fun insertPhotosInline(
        items: List<Pair<Int, String>>,
        alignment: InlineImageAlign = InlineImageAlign.CENTER,
        width: InlineImageWidth = InlineImageWidth.FULL
    ) {
        if (items.isEmpty()) return
        pushUndo(lastSyncedSerialized)
        val targetIdx = segments.indexOfFirst {
            it.id == activeTextSegmentId && it is EditorSegment.TextBlock
        }.takeIf { it >= 0 } ?: segments.indexOfLast { it is EditorSegment.TextBlock }

        val photoBlocks = items.map { (oneBasedIndex, caption) ->
            EditorSegment.PhotoBlock(
                id = allocateId(),
                oneBasedIndex = oneBasedIndex,
                caption = caption.trim(),
                alignment = alignment,
                width = width
            )
        }

        if (targetIdx < 0) {
            selectedPhotoSegmentId = photoBlocks.first().id
            commitSegments(segments + photoBlocks, recordUndo = false)
            return
        }

        val target = segments[targetIdx] as EditorSegment.TextBlock
        val text = target.value.text
        val cursor = target.value.selection.end.coerceIn(0, text.length)
        val before = text.substring(0, cursor).trimEnd('\n')
        val after = text.substring(cursor).trimStart('\n')
        val afterBlock = EditorSegment.TextBlock(allocateId(), TextFieldValue(after, TextRange(0)))

        val newList = buildList {
            addAll(segments.subList(0, targetIdx))
            add(target.copy(value = TextFieldValue(before, TextRange(before.length))))
            photoBlocks.forEachIndexed { idx, p ->
                add(p)
                if (idx < photoBlocks.lastIndex) {
                    add(EditorSegment.TextBlock(allocateId(), TextFieldValue("", TextRange(0))))
                }
            }
            add(afterBlock)
            addAll(segments.subList(targetIdx + 1, segments.size))
        }
        activeTextSegmentId = afterBlock.id
        selectedPhotoSegmentId = photoBlocks.first().id
        commitSegments(newList, recordUndo = false)
    }

    fun insertPhotoInline(
        oneBasedIndex: Int,
        caption: String,
        alignment: InlineImageAlign = InlineImageAlign.CENTER,
        width: InlineImageWidth = InlineImageWidth.FULL
    ) {
        insertPhotosInline(listOf(oneBasedIndex to caption), alignment = alignment, width = width)
    }

    fun removeAttachedPhotoAndSyncInline(path: String) {
        val removedIdx = uiState.attachments.indexOf(path)
        viewModel.onRemovePhoto(path)
        if (removedIdx >= 0) {
            val removedOneBased = removedIdx + 1
            val updated = segments.mapNotNull { seg ->
                when (seg) {
                    is EditorSegment.PhotoBlock -> when {
                        seg.oneBasedIndex == removedOneBased -> null
                        seg.oneBasedIndex > removedOneBased -> seg.copy(oneBasedIndex = seg.oneBasedIndex - 1)
                        else -> seg
                    }
                    is EditorSegment.TextBlock -> seg
                }
            }
            if (updated.size != segments.size || updated != segments) {
                commitSegments(updated, recordUndo = true)
            }
        }
    }

    fun canMovePhotoSegment(segIndex: Int, moveUp: Boolean): Boolean {
        return if (moveUp) {
            val prevText = segments.getOrNull(segIndex - 1) as? EditorSegment.TextBlock
            segIndex > 1 || (prevText != null && prevText.value.text.isNotBlank())
        } else {
            val nextText = segments.getOrNull(segIndex + 1) as? EditorSegment.TextBlock
            segIndex < segments.lastIndex - 1 || (nextText != null && nextText.value.text.isNotBlank())
        }
    }

    fun movePhotoSegment(photoId: Long, moveUp: Boolean) {
        val idx = segments.indexOfFirst { it.id == photoId }
        if (idx < 0) return
        val mutable = segments.toMutableList()
        val photo = mutable[idx]

        if (moveUp) {
            val prevText = mutable.getOrNull(idx - 1) as? EditorSegment.TextBlock
            val prevParas = prevText?.value?.text?.split(Regex("\\n\\s*\\n"))
                ?.map { it.trim('\n') }
                ?.filter { it.isNotBlank() }
                .orEmpty()
            if (prevText != null && prevParas.isNotEmpty()) {
                val stayBefore = prevParas.dropLast(1).joinToString("\n\n")
                val movedBelow = prevParas.last()
                mutable[idx - 1] = prevText.copy(value = TextFieldValue(stayBefore, TextRange(stayBefore.length)))
                val nextText = mutable.getOrNull(idx + 1) as? EditorSegment.TextBlock
                if (nextText != null) {
                    val combinedBelow = listOf(movedBelow, nextText.value.text.trimStart('\n'))
                        .filter { it.isNotBlank() }
                        .joinToString("\n\n")
                    mutable[idx + 1] = nextText.copy(value = TextFieldValue(combinedBelow, TextRange(0)))
                } else {
                    mutable.add(idx + 1, EditorSegment.TextBlock(allocateId(), TextFieldValue(movedBelow, TextRange(0))))
                }
                commitSegments(mutable, recordUndo = true)
            } else if (idx > 1) {
                mutable.removeAt(idx)
                mutable.add((idx - 2).coerceAtLeast(0), photo)
                commitSegments(mutable, recordUndo = true)
            }
        } else {
            val nextText = mutable.getOrNull(idx + 1) as? EditorSegment.TextBlock
            val nextParas = nextText?.value?.text?.split(Regex("\\n\\s*\\n"))
                ?.map { it.trim('\n') }
                ?.filter { it.isNotBlank() }
                .orEmpty()
            if (nextText != null && nextParas.isNotEmpty()) {
                val movedAbove = nextParas.first()
                val stayBelow = nextParas.drop(1).joinToString("\n\n")
                mutable[idx + 1] = nextText.copy(value = TextFieldValue(stayBelow, TextRange(0)))
                val prevText = mutable.getOrNull(idx - 1) as? EditorSegment.TextBlock
                if (prevText != null) {
                    val combinedAbove = listOf(prevText.value.text.trimEnd('\n'), movedAbove)
                        .filter { it.isNotBlank() }
                        .joinToString("\n\n")
                    mutable[idx - 1] = prevText.copy(value = TextFieldValue(combinedAbove, TextRange(combinedAbove.length)))
                } else {
                    mutable.add(idx, EditorSegment.TextBlock(allocateId(), TextFieldValue(movedAbove, TextRange(movedAbove.length))))
                }
                commitSegments(mutable, recordUndo = true)
            } else if (idx < mutable.lastIndex - 1) {
                mutable.removeAt(idx)
                mutable.add((idx + 1).coerceIn(0, mutable.size), photo)
                commitSegments(mutable, recordUndo = true)
            }
        }
    }

    fun performUndo() {
        val previous = undoStack.lastOrNull() ?: return
        undoStack = undoStack.dropLast(1)
        val reparsed = parseDescriptionToSegments(previous, ::allocateId)
        segments = reparsed
        lastSyncedSerialized = previous
        activeTextSegmentId = reparsed.filterIsInstance<EditorSegment.TextBlock>().firstOrNull()?.id ?: 0L
        viewModel.onDescriptionChange(previous)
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
        viewModel.onPhotosPicked(uris) { addedIndexed ->
            // Insert newly picked photo(s) directly at the user's current cursor position
            insertPhotosInline(addedIndexed.map { (oneBasedIdx, _) -> oneBasedIdx to "" })
        }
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

    val transparentFieldColors = TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
        errorContainerColor = Color.Transparent,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        errorIndicatorColor = Color.Transparent
    )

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
                            enabled = !uiState.isSaving && !uiState.isProcessingPhotos,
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
                        AnimatedVisibility(visible = showColorPalette) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.surfaceContainer
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RichTextColor.entries.forEach { richColor ->
                                            val isSelected = selectedTextColor == richColor
                                            val swatchColor = if (richColor == RichTextColor.DEFAULT) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                richColor.colorFor(isDark)
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        selectedTextColor = richColor
                                                        applyEditorTransform {
                                                            MementoRichText.applyTextColor(it, richColor)
                                                        }
                                                        showColorPalette = false
                                                    }
                                                    .testTag("editor_color_${richColor.key}"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(swatchColor)
                                                        .border(
                                                            width = if (isSelected) 2.5.dp else 1.dp,
                                                            color = if (isSelected) {
                                                                MaterialTheme.colorScheme.primary
                                                            } else {
                                                                MaterialTheme.colorScheme.outlineVariant
                                                            },
                                                            shape = CircleShape
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (richColor == RichTextColor.DEFAULT) {
                                                        Text(
                                                            text = "A",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.surface,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    } else if (isSelected) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = richColor.labelVi,
                                                            tint = if (isDark) Color.Black else Color.White,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant
                                    )
                                }
                            }
                        }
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
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { showColorPalette = !showColorPalette }
                                    .testTag("editor_fmt_color"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Rounded.FormatColorText,
                                        contentDescription = "Tô màu chữ",
                                        tint = if (showColorPalette || selectedTextColor != RichTextColor.DEFAULT) {
                                            if (selectedTextColor == RichTextColor.DEFAULT) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                selectedTextColor.colorFor(isDark)
                                            }
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(21.dp)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(16.dp)
                                            .height(2.5.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selectedTextColor == RichTextColor.DEFAULT) {
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                                } else {
                                                    selectedTextColor.colorFor(isDark)
                                                }
                                            )
                                    )
                                }
                            }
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
                                contentDescription = "Thêm hoặc chèn ảnh",
                                enabled = !uiState.isProcessingPhotos,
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

                // Body: Interleaved Text + Inline Photo Preview Cards OR Literary Reader Preview
                if (!isPreviewMode) {
                    val textBlockIds = segments.filterIsInstance<EditorSegment.TextBlock>()
                    segments.forEachIndexed { segIndex, segment ->
                        key(segment.id) {
                            when (segment) {
                                is EditorSegment.TextBlock -> {
                                    val isFirstText = segment.id == textBlockIds.firstOrNull()?.id
                                    val isSingleEmptyCanvas = segments.size == 1
                                    TextField(
                                        value = segment.value,
                                        onValueChange = { updatedValue ->
                                            if (updatedValue.text != segment.value.text &&
                                                kotlin.math.abs(updatedValue.text.length - segment.value.text.length) > 12
                                            ) {
                                                pushUndo(lastSyncedSerialized)
                                            }
                                            activeTextSegmentId = segment.id
                                            val updatedList = segments.toMutableList()
                                            updatedList[segIndex] = segment.copy(value = updatedValue)
                                            val serialized = serializeSegments(updatedList)
                                            segments = updatedList
                                            lastSyncedSerialized = serialized
                                            viewModel.onDescriptionChange(serialized)
                                        },
                                        placeholder = {
                                            Text(
                                                text = if (isSingleEmptyCanvas) {
                                                    "Bắt đầu viết những dòng suy ngẫm của bạn..."
                                                } else if (isFirstText) {
                                                    "Viết đoạn mở đầu..."
                                                } else {
                                                    "Viết tiếp đoạn văn bên dưới ảnh..."
                                                },
                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                    fontFamily = BeVietnamProFontFamily,
                                                    fontSize = 16.5.sp,
                                                    lineHeight = 26.sp
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.54f)
                                            )
                                        },
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                                            fontFamily = BeVietnamProFontFamily,
                                            fontSize = 16.5.sp,
                                            lineHeight = 26.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Start
                                        ),
                                        visualTransformation = remember(isDark) {
                                            buildEditorColorVisualTransformation(isDark)
                                        },
                                        singleLine = false,
                                        minLines = if (isSingleEmptyCanvas) 9 else 2,
                                        maxLines = Int.MAX_VALUE,
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.Sentences,
                                            keyboardType = KeyboardType.Text,
                                            imeAction = ImeAction.Default
                                        ),
                                        colors = transparentFieldColors,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { focusState ->
                                                if (focusState.isFocused) {
                                                    activeTextSegmentId = segment.id
                                                }
                                            }
                                            .let { base ->
                                                if (isFirstText) base.focusRequester(descriptionFocusRequester) else base
                                            }
                                            .let { base ->
                                                if (isFirstText) base.testTag("editor_description_input") else base
                                            }
                                    )
                                }

                                is EditorSegment.PhotoBlock -> {
                                    val photoIndexZero = segment.oneBasedIndex - 1
                                    val photoPath = uiState.attachments.getOrNull(photoIndexZero)
                                    val isSelected = selectedPhotoSegmentId == segment.id
                                    InlineEditorPhotoCard(
                                        photoPath = photoPath,
                                        oneBasedIndex = segment.oneBasedIndex,
                                        caption = segment.caption,
                                        alignment = segment.alignment,
                                        width = segment.width,
                                        isToolbarExpanded = isSelected,
                                        canMoveUp = canMovePhotoSegment(segIndex, moveUp = true),
                                        canMoveDown = canMovePhotoSegment(segIndex, moveUp = false),
                                        onToggleToolbar = {
                                            selectedPhotoSegmentId = if (isSelected) null else segment.id
                                        },
                                        onAlignmentChange = { newAlign ->
                                            val updatedList = segments.toMutableList()
                                            updatedList[segIndex] = segment.copy(alignment = newAlign)
                                            commitSegments(updatedList, recordUndo = true)
                                        },
                                        onWidthChange = { newWidth ->
                                            val updatedList = segments.toMutableList()
                                            updatedList[segIndex] = segment.copy(width = newWidth)
                                            commitSegments(updatedList, recordUndo = true)
                                        },
                                        onCaptionChange = { newCaption ->
                                            val updatedList = segments.toMutableList()
                                            updatedList[segIndex] = segment.copy(caption = newCaption)
                                            commitSegments(updatedList, recordUndo = false)
                                        },
                                        onZoomClick = {
                                            if (photoPath != null && photoIndexZero in uiState.attachments.indices) {
                                                previewPhotoIndex = photoIndexZero
                                            }
                                        },
                                        onMoveUp = { movePhotoSegment(segment.id, moveUp = true) },
                                        onMoveDown = { movePhotoSegment(segment.id, moveUp = false) },
                                        onRemoveFromInline = {
                                            if (selectedPhotoSegmentId == segment.id) {
                                                selectedPhotoSegmentId = null
                                            }
                                            val updatedList = segments.filterNot { it.id == segment.id }
                                            commitSegments(updatedList, recordUndo = true)
                                        }
                                    )
                                }
                            }
                        }
                    }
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
                                showEndOrnament = true
                            )
                        }
                    }
                }

                // Attachment Strip (only shown once photos are added via toolbar button)
                AnimatedVisibility(visible = !isFocusMode && uiState.attachments.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${stringResource(R.string.editor_field_photos)} (${uiState.attachments.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                            if (!isPreviewMode) {
                                Text(
                                    text = "Chạm \"Chèn giữa bài\" để đặt ảnh trực tiếp vào vị trí con trỏ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                )
                            }
                        }

                        if (uiState.attachments.isNotEmpty()) {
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
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Surface(
                                            onClick = { if (photoFile != null) previewPhotoIndex = index },
                                            enabled = photoFile != null,
                                            shape = ArticlePhotoShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            border = BorderStroke(
                                                if (isPlacedInline) 1.5.dp else 1.dp,
                                                if (isPlacedInline) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    articlePhotoBorderColor()
                                                }
                                            ),
                                            shadowElevation = articlePhotoShadowElevation(),
                                            modifier = Modifier.size(96.dp)
                                        ) {
                                            Box(modifier = Modifier.fillMaxSize()) {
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
                                                    .clickable { removeAttachedPhotoAndSyncInline(path) },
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
                                                    text = if (isPlacedInline) "Đã chèn #${index + 1}" else "Chèn giữa bài",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isPlacedInline) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }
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
                    text = "Chèn ảnh #$photoNumber giữa các đoạn",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = LoraFontFamily),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Ảnh sẽ hiện trực tiếp tại vị trí con trỏ giữa hai đoạn văn.",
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
                        insertPhotoInline(photoNumber, caption)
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

    if (uiState.isProcessingPhotos) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            )
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 6.dp,
                modifier = Modifier.testTag("editor_photo_processing_dialog")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(32.dp),
                        strokeWidth = 3.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Đang xử lý ảnh...",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val count = uiState.processingPhotoCount
                        Text(
                            text = if (count > 1) {
                                "Đang tối ưu $count ảnh và đóng dấu Dansary"
                            } else {
                                "Đang tối ưu dung lượng và đóng dấu Dansary"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InlineEditorPhotoCard(
    photoPath: String?,
    oneBasedIndex: Int,
    caption: String,
    alignment: InlineImageAlign,
    width: InlineImageWidth,
    isToolbarExpanded: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleToolbar: () -> Unit,
    onAlignmentChange: (InlineImageAlign) -> Unit,
    onWidthChange: (InlineImageWidth) -> Unit,
    onCaptionChange: (String) -> Unit,
    onZoomClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemoveFromInline: () -> Unit
) {
    val photoInfo = rememberArticlePhotoInfo(photoPath)
    val prefersWrap = (alignment == InlineImageAlign.LEFT || alignment == InlineImageAlign.RIGHT) &&
        (width == InlineImageWidth.THIRD || width == InlineImageWidth.HALF)
    val horizontalPreviewAlign = when (alignment) {
        InlineImageAlign.LEFT -> Alignment.Start
        InlineImageAlign.RIGHT -> Alignment.End
        InlineImageAlign.CENTER -> Alignment.CenterHorizontally
    }
    val layoutSummary = buildString {
        append(alignment.labelVi)
        append(" · ")
        append(width.labelVi)
        if (prefersWrap) append(" · Chữ chạy quanh")
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            if (isToolbarExpanded) 1.5.dp else 1.dp,
            if (isToolbarExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = "Ảnh minh họa #$oneBasedIndex",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "$layoutSummary (chạm ảnh để chỉnh)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onMoveUp,
                        enabled = canMoveUp,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = "Chuyển ảnh lên trên",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onMoveDown,
                        enabled = canMoveDown,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDownward,
                            contentDescription = "Chuyển ảnh xuống dưới",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onRemoveFromInline,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Xóa ảnh khỏi bài",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = horizontalPreviewAlign
            ) {
                val info = photoInfo
                if (info != null) {
                    NaturalAspectPhotoImage(
                        info = info,
                        contentDescription = caption.ifBlank { "Ảnh minh họa $oneBasedIndex" },
                        targetMaxPx = 1280,
                        fallbackAspectRatio = 4f / 3f,
                        maxPortraitHeight = 360.dp,
                        onClick = onToggleToolbar,
                        modifier = Modifier.fillMaxWidth(width.fraction)
                    )
                } else {
                    Surface(
                        onClick = onToggleToolbar,
                        shape = ArticlePhotoShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, articlePhotoBorderColor()),
                        shadowElevation = articlePhotoShadowElevation(),
                        modifier = Modifier
                            .fillMaxWidth(width.fraction)
                            .height(100.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BrokenImage,
                                contentDescription = "Ảnh không còn trên thiết bị",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = "Không tìm thấy tệp ảnh #$oneBasedIndex",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = isToolbarExpanded) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_photo_toolbar_$oneBasedIndex")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Căn lề",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            InlineImageAlign.entries.forEach { option ->
                                val selected = alignment == option
                                val icon = when (option) {
                                    InlineImageAlign.LEFT -> Icons.Rounded.FormatAlignLeft
                                    InlineImageAlign.CENTER -> Icons.Rounded.FormatAlignCenter
                                    InlineImageAlign.RIGHT -> Icons.Rounded.FormatAlignRight
                                }
                                Surface(
                                    onClick = { onAlignmentChange(option) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("editor_photo_align_${option.key}_$oneBasedIndex")
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = option.labelVi,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Kích thước (theo chiều rộng bài viết)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            InlineImageWidth.entries.forEach { option ->
                                val selected = width == option
                                Surface(
                                    onClick = { onWidthChange(option) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("editor_photo_size_${option.key}_$oneBasedIndex")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = option.labelVi,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = if (prefersWrap) {
                                "Chữ ở đoạn kế tiếp sẽ tự chạy bao quanh ảnh. Bấm nút con mắt (Xem trước) để xem đúng bố cục đăng bài."
                            } else {
                                "Ảnh nằm riêng một hàng, chữ hiển thị ở trên và dưới."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (photoInfo != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = onZoomClick,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ZoomIn,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Xem phóng to")
                                }
                            }
                        }
                    }
                }
            }

            TextField(
                value = caption,
                onValueChange = onCaptionChange,
                placeholder = {
                    Text(
                        text = "Thêm chú thích dưới ảnh (tùy chọn)...",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = LoraFontFamily,
                            fontStyle = FontStyle.Italic
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                },
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = LoraFontFamily,
                    fontStyle = FontStyle.Italic,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = MaterialTheme.colorScheme.outlineVariant,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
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

private val editorColorSpanRegex = Regex("\\[mau:([a-zA-Z]+)](.*?)\\[/mau]", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

private fun buildEditorColorVisualTransformation(isDark: Boolean): VisualTransformation {
    val mutedTagColor = if (isDark) Color(0x66BFC7D5) else Color(0x666B7280)
    return VisualTransformation { text ->
        val raw = text.text
        val styled = buildAnnotatedString {
            append(raw)
            editorColorSpanRegex.findAll(raw).forEach { match ->
                val colorKey = match.groupValues[1]
                val openTagLen = "[mau:$colorKey]".length
                val closeTagLen = "[/mau]".length
                val fullStart = match.range.first
                val fullEnd = match.range.last + 1
                val innerStart = fullStart + openTagLen
                val innerEnd = fullEnd - closeTagLen
                val richColor = RichTextColor.fromKey(colorKey)

                addStyle(
                    style = SpanStyle(color = mutedTagColor, fontSize = 11.sp),
                    start = fullStart,
                    end = innerStart
                )
                if (richColor != null && innerEnd > innerStart) {
                    addStyle(
                        style = SpanStyle(color = richColor.colorFor(isDark)),
                        start = innerStart,
                        end = innerEnd
                    )
                }
                addStyle(
                    style = SpanStyle(color = mutedTagColor, fontSize = 11.sp),
                    start = innerEnd,
                    end = fullEnd
                )
            }
        }
        TransformedText(styled, OffsetMapping.Identity)
    }
}
