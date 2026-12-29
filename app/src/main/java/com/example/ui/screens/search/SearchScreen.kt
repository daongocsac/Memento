package com.example.ui.screens.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.CompactJournalRow
import com.example.util.CategoryIconMapper
import com.example.util.ContentMatchSnippet
import com.example.util.SearchScope
import com.example.util.VietnameseDateTimeUtils
import com.example.util.VietnameseSearchMatcher

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onEventClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val filter = uiState.filter
    var showDateRangePicker by remember { mutableStateOf(false) }
    var showScopeMenu by remember { mutableStateOf(false) }
    var showDateMenu by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var queryField by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(filter.query))
    }
    val listState = rememberLazyListState()
    val keyboardController = LocalSoftwareKeyboardController.current
    val highlightBg = MaterialTheme.colorScheme.primaryContainer
    val highlightFg = MaterialTheme.colorScheme.primary

    LaunchedEffect(uiState.currentPage) {
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
            listState.scrollToItem(0)
        }
    }

    val selectedCategory = remember(uiState.categories, filter.selectedCategoryId) {
        uiState.categories.firstOrNull { it.id == filter.selectedCategoryId }
    }
    val dateDropdownLabel = remember(filter.dateRangePreset, filter.customStartDate, filter.customEndDate) {
        if (filter.dateRangePreset == DateRangePreset.CUSTOM && filter.customStartDate != null) {
            val startStr = VietnameseDateTimeUtils.formatDateDdMmYyyy(filter.customStartDate)
            val endStr = VietnameseDateTimeUtils.formatDateDdMmYyyy(
                filter.customEndDate ?: filter.customStartDate
            )
            if (startStr == endStr) startStr.substringBeforeLast('/') else "${startStr.substringBeforeLast('/')}–${endStr.substringBeforeLast('/')}"
        } else {
            filter.dateRangePreset.labelVi
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tìm kiếm",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )

                    if (filter.hasActiveFilters || queryField.text.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                queryField = TextFieldValue("")
                                viewModel.clearAllFilters()
                            },
                            modifier = Modifier.testTag("search_clear_filters")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FilterListOff,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Xóa lọc")
                        }
                    }
                }

                OutlinedTextField(
                    value = queryField,
                    onValueChange = { newValue ->
                        queryField = newValue
                        if (newValue.text != filter.query) {
                            viewModel.onQueryChange(newValue.text)
                        }
                    },
                    placeholder = {
                        Text(
                            text = "Nhập từ khóa, tiêu đề hoặc ngày...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        if (queryField.text.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    queryField = TextFieldValue("")
                                    viewModel.onQueryChange("")
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "Xóa từ khóa"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Search
                    ),
                    keyboardActions = KeyboardActions(
                        onSearch = { keyboardController?.hide() }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_query_input")
                )

                // Modern Single-Row Dropdown Filters
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 1. Scope Dropdown (Default: Tất cả)
                    Box(modifier = Modifier.weight(1f)) {
                        SearchDropdownField(
                            label = "Phạm vi",
                            value = filter.scope.labelVi,
                            active = filter.scope != SearchScope.ALL,
                            onClick = { showScopeMenu = true },
                            testTag = "search_scope_dropdown"
                        )
                        DropdownMenu(
                            expanded = showScopeMenu,
                            onDismissRequest = { showScopeMenu = false }
                        ) {
                            SearchScope.entries.forEach { scope ->
                                val selected = filter.scope == scope
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = scope.labelVi,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    trailingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        viewModel.onScopeSelected(scope)
                                        showScopeMenu = false
                                    },
                                    modifier = Modifier.testTag("search_scope_${scope.name.lowercase()}")
                                )
                            }
                        }
                    }

                    // 2. Date Range Dropdown (Default: Mọi thời gian)
                    Box(modifier = Modifier.weight(1.18f)) {
                        SearchDropdownField(
                            label = "Thời gian",
                            value = dateDropdownLabel,
                            active = filter.dateRangePreset != DateRangePreset.ALL,
                            onClick = { showDateMenu = true },
                            testTag = "search_date_dropdown"
                        )
                        DropdownMenu(
                            expanded = showDateMenu,
                            onDismissRequest = { showDateMenu = false }
                        ) {
                            DateRangePreset.entries.forEach { preset ->
                                val selected = filter.dateRangePreset == preset
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (preset == DateRangePreset.CUSTOM) "Tùy chọn..." else preset.labelVi,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    leadingIcon = if (preset == DateRangePreset.CUSTOM) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.CalendarMonth,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    trailingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        showDateMenu = false
                                        if (preset == DateRangePreset.CUSTOM) {
                                            showDateRangePicker = true
                                        } else {
                                            viewModel.onDatePresetSelected(preset)
                                        }
                                    },
                                    modifier = Modifier.testTag("search_date_${preset.name.lowercase()}")
                                )
                            }
                        }
                    }

                    // 3. Category Dropdown (Default: Tất cả)
                    Box(modifier = Modifier.weight(1f)) {
                        SearchDropdownField(
                            label = "Danh mục",
                            value = selectedCategory?.name ?: "Tất cả",
                            active = selectedCategory != null,
                            onClick = { showCategoryMenu = true },
                            testTag = "search_cat_dropdown"
                        )
                        DropdownMenu(
                            expanded = showCategoryMenu,
                            onDismissRequest = { showCategoryMenu = false }
                        ) {
                            val isAllSelected = filter.selectedCategoryId == null
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Tất cả",
                                        fontWeight = if (isAllSelected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                },
                                trailingIcon = if (isAllSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else {
                                    null
                                },
                                onClick = {
                                    viewModel.onCategorySelected(null)
                                    showCategoryMenu = false
                                },
                                modifier = Modifier.testTag("search_cat_all")
                            )
                            uiState.categories.forEach { cat ->
                                val isSelected = filter.selectedCategoryId == cat.id
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = cat.name,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = CategoryIconMapper.iconFor(cat.icon),
                                            contentDescription = null,
                                            tint = Color(cat.color),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    trailingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        viewModel.onCategorySelected(cat.id)
                                        showCategoryMenu = false
                                    },
                                    modifier = Modifier.testTag("search_cat_option_${cat.id}")
                                )
                            }
                        }
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = 100.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Result Count & Page Header
                item(key = "results_count", contentType = "results_count") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Mục lục • ${uiState.totalResultCount} kết quả",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (uiState.totalPages > 1) {
                            Text(
                                text = "Trang ${uiState.currentPage + 1}/${uiState.totalPages}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (uiState.pagedResults.isEmpty()) {
                    item(key = "search_empty", contentType = "empty_state") {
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
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SearchOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "Không tìm thấy bài viết nào phù hợp",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Hãy thử từ khóa khác hoặc điều chỉnh bộ lọc ở trên.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = uiState.pagedResults,
                        key = { "search_event_${it.event.id}" },
                        contentType = { "search_toc_row" }
                    ) { item ->
                        val activeQuery = filter.query.trim()
                        val highlightedTitle = remember(item.event.title, activeQuery, filter.scope, highlightBg, highlightFg) {
                            if (activeQuery.isEmpty() || filter.scope == SearchScope.CONTENT) {
                                null
                            } else {
                                val normalizedTitle = VietnameseSearchMatcher.normalizeDisplayText(item.event.title)
                                val ranges = VietnameseSearchMatcher.findHighlightRanges(normalizedTitle, activeQuery)
                                if (ranges.isEmpty()) {
                                    null
                                } else {
                                    buildHighlightedAnnotatedString(
                                        text = normalizedTitle,
                                        ranges = ranges,
                                        highlightBackground = highlightBg,
                                        highlightForeground = highlightFg
                                    )
                                }
                            }
                        }
                        val snippet = uiState.snippetsByEventId[item.event.id]
                        val highlightedSnippet = remember(snippet, highlightBg, highlightFg) {
                            snippet?.let {
                                buildSnippetAnnotatedString(
                                    snippet = it,
                                    highlightBackground = highlightBg,
                                    highlightForeground = highlightFg
                                )
                            }
                        }
                        val dateLabel = remember(item.event.eventDate) {
                            VietnameseDateTimeUtils.formatDateDdMmYyyy(item.event.eventDate)
                        }

                        CompactJournalRow(
                            item = item,
                            onClick = { onEventClick(item.event.id) },
                            highlightedTitle = highlightedTitle,
                            highlightedDescription = highlightedSnippet,
                            dateLabel = dateLabel,
                            contentMatchLabel = if (highlightedSnippet != null) "Khớp nội dung" else null
                        )
                    }

                    if (uiState.totalPages > 1) {
                        item(key = "pagination_bar", contentType = "pagination") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { viewModel.prevPage() },
                                    enabled = uiState.currentPage > 0,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("search_prev_page")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Trước")
                                }

                                Text(
                                    text = "Trang ${uiState.currentPage + 1} / ${uiState.totalPages}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium
                                )

                                OutlinedButton(
                                    onClick = { viewModel.nextPage() },
                                    enabled = uiState.currentPage < uiState.totalPages - 1,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("search_next_page")
                                ) {
                                    Text("Sau")
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDateRangePicker) {
        val rangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = filter.customStartDate,
            initialSelectedEndDateMillis = filter.customEndDate
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.onCustomDateRangeSelected(
                            rangeState.selectedStartDateMillis,
                            rangeState.selectedEndDateMillis
                        )
                        showDateRangePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DateRangePicker(
                state = rangeState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
            )
        }
    }
}

@Composable
private fun SearchDropdownField(
    label: String,
    value: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = shape,
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (active) 1.dp else 0.75.dp,
            color = if (active) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (active) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.ArrowDropDown,
                contentDescription = "Chọn $label",
                tint = if (active) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun buildHighlightedAnnotatedString(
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

private fun buildSnippetAnnotatedString(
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
