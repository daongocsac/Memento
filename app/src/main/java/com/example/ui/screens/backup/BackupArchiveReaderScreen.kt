package com.example.ui.screens.backup

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.EventWithCategory
import com.example.data.preferences.ReaderFontStyle
import com.example.data.preferences.ReaderTextSize
import com.example.data.storage.BackupArchiveNaming
import com.example.ui.components.EditorialRichArticleBody
import com.example.ui.components.ReaderTypographyControlsBar
import com.example.ui.theme.LoraFontFamily
import com.example.util.MementoRichText
import com.example.data.storage.PhotoExportHelper
import com.example.data.storage.ReadOnlyBackupArchive
import com.example.ui.components.CategoryBadge
import com.example.ui.components.EventCard
import com.example.ui.components.FullScreenPhotoViewerDialog
import com.example.ui.components.ImportanceBadge
import com.example.util.ContentMatchSnippet
import com.example.util.SearchScope
import com.example.util.VietnameseDateTimeUtils
import com.example.util.VietnameseSearchMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BackupArchiveReaderScreen(
    archive: ReadOnlyBackupArchive,
    onSuppressNextAutoLock: () -> Unit = {},
    onCloseArchive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val keyboardController = LocalSoftwareKeyboardController.current

    var selectedEventId by rememberSaveable(archive.fileName) { mutableStateOf<Long?>(null) }
    var searchQuery by rememberSaveable(archive.fileName) { mutableStateOf("") }
    var selectedCategoryId by rememberSaveable(archive.fileName) { mutableStateOf<Long?>(null) }
    var selectedYear by rememberSaveable(archive.fileName) { mutableStateOf<Int?>(null) }
    var selectedMonth by rememberSaveable(archive.fileName) { mutableStateOf<Int?>(null) }

    var showCategoryMenu by remember { mutableStateOf(false) }
    var showYearMenu by remember { mutableStateOf(false) }
    var showMonthMenu by remember { mutableStateOf(false) }

    val selectedEvent = remember(archive.events, selectedEventId) {
        selectedEventId?.let { id -> archive.events.firstOrNull { it.event.id == id } }
    }

    BackHandler {
        if (selectedEvent != null) {
            selectedEventId = null
        } else {
            onCloseArchive()
        }
    }

    val totalPhotoCount = remember(archive.events) {
        archive.events.flatMap { it.event.attachments }.distinct().size
    }

    val availableYears = remember(archive.events) {
        archive.events
            .map { VietnameseDateTimeUtils.getYearMonthDayUtc(it.event.eventDate).first }
            .distinct()
            .sortedDescending()
    }

    val availableMonths = remember(archive.events, selectedYear) {
        archive.events
            .map { VietnameseDateTimeUtils.getYearMonthDayUtc(it.event.eventDate) }
            .filter { (yr, _, _) -> selectedYear == null || yr == selectedYear }
            .map { (yr, mo, _) -> yr to mo }
            .distinct()
            .sortedWith(compareByDescending<Pair<Int, Int>> { it.first }.thenByDescending { it.second })
    }

    val filteredEvents = remember(
        archive.events,
        searchQuery,
        selectedCategoryId,
        selectedYear,
        selectedMonth
    ) {
        val preFiltered = archive.events.filter { item ->
            val (yr, mo, _) = VietnameseDateTimeUtils.getYearMonthDayUtc(item.event.eventDate)
            val catOk = selectedCategoryId == null || item.event.categoryId == selectedCategoryId
            val yearOk = selectedYear == null || yr == selectedYear
            val monthOk = selectedMonth == null || mo == selectedMonth
            catOk && yearOk && monthOk
        }
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            preFiltered
        } else {
            VietnameseSearchMatcher.filter(preFiltered, trimmed, SearchScope.ALL)
        }
    }

    val activeQuery = searchQuery.trim()
    val isFiltered = activeQuery.isNotEmpty() ||
        selectedCategoryId != null ||
        selectedYear != null ||
        selectedMonth != null

    val snippetsByEventId = remember(filteredEvents, activeQuery) {
        if (activeQuery.isEmpty()) {
            emptyMap()
        } else {
            buildMap {
                filteredEvents.forEach { item ->
                    VietnameseSearchMatcher.extractContentMatchSnippet(
                        description = item.event.description,
                        rawQuery = activeQuery
                    )?.let { snippet ->
                        put(item.event.id, snippet)
                    }
                }
            }
        }
    }

    val highlightBg = MaterialTheme.colorScheme.primaryContainer
    val highlightFg = MaterialTheme.colorScheme.primary

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (selectedEvent != null) {
                                "Chi tiết (Chỉ đọc)"
                            } else {
                                archive.fileName
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Chế độ chỉ đọc • Không ghi đè dữ liệu máy",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (selectedEvent != null) {
                                selectedEventId = null
                            } else {
                                onCloseArchive()
                            }
                        },
                        modifier = Modifier.testTag("archive_reader_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    if (selectedEvent != null) {
                        TextButton(
                            onClick = { selectedEventId = null },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Danh sách")
                        }
                    } else {
                        TextButton(
                            onClick = onCloseArchive,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("archive_reader_close_button")
                        ) {
                            Text("Đóng")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        if (selectedEvent != null) {
            ArchiveEventDetailContent(
                item = selectedEvent,
                onSuppressNextAutoLock = onSuppressNextAutoLock,
                onShowSnackbar = { msg ->
                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Read-Only Status Banner
                    item(key = "readonly_banner") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("archive_readonly_banner"),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.LockOpen,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Đang đọc từ bản sao lưu (Không ghi đè)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Dữ liệu nhật ký hiện tại trên thiết bị vẫn được giữ nguyên. Bạn có thể đọc lại nội dung, tìm kiếm và lưu ảnh về máy.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${archive.events.size} sự kiện • ${archive.categories.size} danh mục • $totalPhotoCount ảnh • Lưu lúc ${
                                            VietnameseDateTimeUtils.formatInstantDateTime(archive.backupCreatedAt)
                                        }",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    // Search inside archive
                    item(key = "archive_search") {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Tìm tiêu đề hoặc nội dung trong bản sao lưu...") },
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Xóa từ khóa"
                                        )
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { keyboardController?.hide() }
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("archive_search_input")
                        )
                    }

                    // Filter Chips Row
                    item(key = "archive_filters") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item(key = "filter_all") {
                                FilterChip(
                                    selected = !isFiltered,
                                    onClick = {
                                        searchQuery = ""
                                        selectedCategoryId = null
                                        selectedYear = null
                                        selectedMonth = null
                                    },
                                    label = { Text("Tất cả (${archive.events.size})") }
                                )
                            }

                            if (archive.categories.isNotEmpty()) {
                                item(key = "filter_category") {
                                    val activeCatName = archive.categories
                                        .firstOrNull { it.id == selectedCategoryId }
                                        ?.name
                                    Box {
                                        FilterChip(
                                            selected = selectedCategoryId != null,
                                            onClick = { showCategoryMenu = true },
                                            label = { Text(activeCatName ?: "Danh mục") },
                                            trailingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.ArrowDropDown,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        )
                                        DropdownMenu(
                                            expanded = showCategoryMenu,
                                            onDismissRequest = { showCategoryMenu = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Tất cả danh mục") },
                                                leadingIcon = if (selectedCategoryId == null) {
                                                    { Icon(Icons.Rounded.Check, contentDescription = null) }
                                                } else null,
                                                onClick = {
                                                    selectedCategoryId = null
                                                    showCategoryMenu = false
                                                }
                                            )
                                            archive.categories.forEach { cat ->
                                                DropdownMenuItem(
                                                    text = { Text(cat.name) },
                                                    leadingIcon = if (selectedCategoryId == cat.id) {
                                                        { Icon(Icons.Rounded.Check, contentDescription = null) }
                                                    } else null,
                                                    onClick = {
                                                        selectedCategoryId = cat.id
                                                        showCategoryMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (availableYears.size > 1 || selectedYear != null) {
                                item(key = "filter_year") {
                                    Box {
                                        FilterChip(
                                            selected = selectedYear != null,
                                            onClick = { showYearMenu = true },
                                            label = {
                                                Text(selectedYear?.let { "Năm $it" } ?: "Năm")
                                            },
                                            trailingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.ArrowDropDown,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        )
                                        DropdownMenu(
                                            expanded = showYearMenu,
                                            onDismissRequest = { showYearMenu = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Tất cả các năm") },
                                                leadingIcon = if (selectedYear == null) {
                                                    { Icon(Icons.Rounded.Check, contentDescription = null) }
                                                } else null,
                                                onClick = {
                                                    selectedYear = null
                                                    showYearMenu = false
                                                }
                                            )
                                            availableYears.forEach { yr ->
                                                DropdownMenuItem(
                                                    text = { Text("Năm $yr") },
                                                    leadingIcon = if (selectedYear == yr) {
                                                        { Icon(Icons.Rounded.Check, contentDescription = null) }
                                                    } else null,
                                                    onClick = {
                                                        selectedYear = yr
                                                        showYearMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (availableMonths.isNotEmpty()) {
                                item(key = "filter_month") {
                                    val monthLabel = selectedMonth?.let { "Tháng $it" } ?: "Tháng"
                                    Box {
                                        FilterChip(
                                            selected = selectedMonth != null,
                                            onClick = { showMonthMenu = true },
                                            label = { Text(monthLabel) },
                                            trailingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.ArrowDropDown,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        )
                                        DropdownMenu(
                                            expanded = showMonthMenu,
                                            onDismissRequest = { showMonthMenu = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Tất cả các tháng") },
                                                leadingIcon = if (selectedMonth == null) {
                                                    { Icon(Icons.Rounded.Check, contentDescription = null) }
                                                } else null,
                                                onClick = {
                                                    selectedMonth = null
                                                    showMonthMenu = false
                                                }
                                            )
                                            availableMonths.forEach { (yr, mo) ->
                                                DropdownMenuItem(
                                                    text = { Text("Tháng $mo/$yr") },
                                                    leadingIcon = if (selectedMonth == mo && (selectedYear == null || selectedYear == yr)) {
                                                        { Icon(Icons.Rounded.Check, contentDescription = null) }
                                                    } else null,
                                                    onClick = {
                                                        selectedYear = yr
                                                        selectedMonth = mo
                                                        showMonthMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (filteredEvents.isEmpty()) {
                        item(key = "archive_empty") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isFiltered) {
                                            Icons.Rounded.FilterListOff
                                        } else {
                                            Icons.Rounded.AutoStories
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Text(
                                        text = if (isFiltered) {
                                            "Không tìm thấy sự kiện phù hợp"
                                        } else {
                                            "Bản sao lưu chưa có sự kiện nào"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center
                                    )
                                    if (isFiltered) {
                                        TextButton(
                                            onClick = {
                                                searchQuery = ""
                                                selectedCategoryId = null
                                                selectedYear = null
                                                selectedMonth = null
                                            }
                                        ) {
                                            Text("Xóa bộ lọc")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(
                            items = filteredEvents,
                            key = { "archive_event_${it.event.id}" }
                        ) { item ->
                            val highlightedTitle = remember(item.event.title, activeQuery, highlightBg, highlightFg) {
                                if (activeQuery.isEmpty()) {
                                    null
                                } else {
                                    val normalized = VietnameseSearchMatcher.normalizeDisplayText(item.event.title)
                                    val ranges = VietnameseSearchMatcher.findHighlightRanges(normalized, activeQuery)
                                    if (ranges.isEmpty()) {
                                        null
                                    } else {
                                        buildArchiveHighlightedString(normalized, ranges, highlightBg, highlightFg)
                                    }
                                }
                            }
                            val snippet = snippetsByEventId[item.event.id]
                            val highlightedSnippet = remember(snippet, highlightBg, highlightFg) {
                                snippet?.let {
                                    buildArchiveSnippetString(it, highlightBg, highlightFg)
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = VietnameseDateTimeUtils.formatFullDateVi(item.event.eventDate),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                                EventCard(
                                    item = item,
                                    onClick = { selectedEventId = item.event.id },
                                    highlightedTitle = highlightedTitle,
                                    highlightedDescription = highlightedSnippet,
                                    contentMatchLabel = if (highlightedSnippet != null) "Khớp trong nội dung" else null
                                )
                            }
                        }
                    }

                    item(key = "archive_bottom_spacer") {
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArchiveEventDetailContent(
    item: EventWithCategory,
    onSuppressNextAutoLock: () -> Unit,
    onShowSnackbar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val event = item.event
    val category = item.category
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var previewPhotoIndex by rememberSaveable(event.id) { mutableIntStateOf(-1) }
    var isExportingPhotos by remember { mutableStateOf(false) }
    var pendingSinglePhotoFile by remember { mutableStateOf<File?>(null) }
    var pendingBatchPhotoFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var showReaderSettings by rememberSaveable { mutableStateOf(false) }
    var readerFontStyle by rememberSaveable { mutableStateOf(ReaderFontStyle.MODERN) }
    var readerTextSize by rememberSaveable { mutableStateOf(ReaderTextSize.MEDIUM) }
    val wordStats = remember(event.description) { MementoRichText.countWords(event.description) }

    val availablePhotoFiles by produceState<List<File>>(
        initialValue = emptyList(),
        key1 = event.attachments
    ) {
        value = withContext(Dispatchers.IO) {
            event.attachments
                .map { File(it) }
                .filter { it.exists() && it.isFile }
        }
    }

    val legacySingleSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/*")
    ) { destUri ->
        val source = pendingSinglePhotoFile
        pendingSinglePhotoFile = null
        if (destUri != null && source != null) {
            isExportingPhotos = true
            coroutineScope.launch {
                val ok = PhotoExportHelper.copyPhotoToUri(context, source, destUri)
                isExportingPhotos = false
                onShowSnackbar(
                    if (ok) "Đã lưu ảnh về thiết bị." else "Không thể lưu ảnh vào vị trí đã chọn."
                )
            }
        }
    }

    val legacyFolderSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        val files = pendingBatchPhotoFiles
        pendingBatchPhotoFiles = emptyList()
        if (treeUri != null && files.isNotEmpty()) {
            isExportingPhotos = true
            coroutineScope.launch {
                val result = PhotoExportHelper.copyPhotosToTreeUri(context, files, treeUri)
                isExportingPhotos = false
                onShowSnackbar(result.messageVi)
            }
        }
    }

    fun saveAllEventPhotos() {
        val files = availablePhotoFiles
        if (isExportingPhotos || files.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            isExportingPhotos = true
            coroutineScope.launch {
                val result = PhotoExportHelper.savePhotosToDeviceGallery(context, files)
                isExportingPhotos = false
                onShowSnackbar(result.messageVi)
            }
        } else if (files.size == 1) {
            pendingSinglePhotoFile = files.first()
            onSuppressNextAutoLock()
            legacySingleSaveLauncher.launch(PhotoExportHelper.buildExportFileName(files.first()))
        } else {
            pendingBatchPhotoFiles = files
            onSuppressNextAutoLock()
            legacyFolderSaveLauncher.launch(null)
        }
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                FilterChip(
                    selected = showReaderSettings,
                    onClick = { showReaderSettings = !showReaderSettings },
                    label = { Text("Cỡ chữ & Kiểu chữ") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.FormatSize,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }

            AnimatedVisibility(visible = showReaderSettings) {
                ReaderTypographyControlsBar(
                    fontStyle = readerFontStyle,
                    textSize = readerTextSize,
                    onFontStyleChange = { readerFontStyle = it },
                    onTextSizeChange = { readerTextSize = it }
                )
            }

            // Borderless Editorial Header
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = VietnameseDateTimeUtils.formatFullDateVi(event.eventDate),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (!event.eventTime.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = event.eventTime,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Hero Cover Photo
            val coverFile = availablePhotoFiles.firstOrNull()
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
                        contentDescription = "Ảnh bìa bản sao lưu",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Borderless Editorial Article Body
            if (event.description.isNotBlank()) {
                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                SelectionContainer {
                    EditorialRichArticleBody(
                        rawText = event.description,
                        fontStyle = readerFontStyle,
                        textSize = readerTextSize,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }

            // Photos Gallery with Save to Device
            if (event.attachments.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Hình ảnh (${event.attachments.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            if (availablePhotoFiles.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { saveAllEventPhotos() },
                                    enabled = !isExportingPhotos,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("archive_save_all_photos_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isExportingPhotos) {
                                            "Đang lưu..."
                                        } else if (availablePhotoFiles.size == 1) {
                                            "Lưu ảnh"
                                        } else {
                                            "Lưu tất cả"
                                        },
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsIndexed(
                                items = event.attachments,
                                key = { idx, path -> "${idx}_$path" }
                            ) { index, path ->
                                val photoFile by produceState<File?>(
                                    initialValue = null,
                                    key1 = path
                                ) {
                                    value = withContext(Dispatchers.IO) {
                                        val candidate = File(path)
                                        if (candidate.exists() && candidate.isFile) candidate else null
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
                                        contentDescription = "Ảnh bản sao lưu ${index + 1}",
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
                                                text = "Không có ảnh trong gói sao lưu",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Timestamp Metadata Card (read-only)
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
                            text = "Tiến trình thời gian (Chỉ đọc)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    ArchiveMetadataRow(
                        label = stringResource(R.string.detail_event_date),
                        value = buildString {
                            append(VietnameseDateTimeUtils.formatDateDdMmYyyy(event.eventDate))
                            if (!event.eventTime.isNullOrBlank()) {
                                append(" • ${event.eventTime}")
                            }
                        }
                    )
                    ArchiveMetadataRow(
                        label = stringResource(R.string.detail_recorded_at),
                        value = VietnameseDateTimeUtils.formatInstantDateTime(event.createdAt)
                    )
                    ArchiveMetadataRow(
                        label = stringResource(R.string.detail_updated_at),
                        value = VietnameseDateTimeUtils.formatInstantDateTime(event.updatedAt)
                    )
                    ArchiveMetadataRow(
                        label = stringResource(R.string.detail_completed_at),
                        value = event.completedAt?.let {
                            VietnameseDateTimeUtils.formatInstantDateTime(it)
                        } ?: "Chưa hoàn thành"
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (previewPhotoIndex >= 0 && previewPhotoIndex < event.attachments.size) {
        FullScreenPhotoViewerDialog(
            photoPaths = event.attachments,
            initialIndex = previewPhotoIndex,
            onSuppressNextAutoLock = onSuppressNextAutoLock,
            onDismiss = { previewPhotoIndex = -1 }
        )
    }
}

@Composable
private fun ArchiveMetadataRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun buildArchiveHighlightedString(
    text: String,
    ranges: List<IntRange>,
    highlightBackground: Color,
    highlightForeground: Color
): AnnotatedString = buildAnnotatedString {
    append(text)
    ranges.forEach { range ->
        val start = range.first.coerceIn(0, text.length)
        val endExclusive = (range.last + 1).coerceIn(start, text.length)
        if (endExclusive > start) {
            addStyle(
                style = SpanStyle(
                    color = highlightForeground,
                    background = highlightBackground,
                    fontWeight = FontWeight.Bold
                ),
                start = start,
                end = endExclusive
            )
        }
    }
}

private fun buildArchiveSnippetString(
    snippet: ContentMatchSnippet,
    highlightBackground: Color,
    highlightForeground: Color
): AnnotatedString = buildAnnotatedString {
    val prefix = if (snippet.startsWithEllipsis) "..." else ""
    append(prefix)
    val offset = prefix.length
    append(snippet.text)
    snippet.highlightRanges.forEach { range ->
        val start = offset + range.first.coerceIn(0, snippet.text.length)
        val endExclusive = offset + (range.last + 1).coerceIn(0, snippet.text.length)
        if (endExclusive > start) {
            addStyle(
                style = SpanStyle(
                    color = highlightForeground,
                    background = highlightBackground,
                    fontWeight = FontWeight.Bold
                ),
                start = start,
                end = endExclusive
            )
        }
    }
    if (snippet.endsWithEllipsis) {
        append("...")
    }
}
