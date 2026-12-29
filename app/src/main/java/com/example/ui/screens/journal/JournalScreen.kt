package com.example.ui.screens.journal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.preferences.JournalViewMode
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CompactJournalRow
import com.example.ui.components.EventCard
import com.example.ui.components.FullScreenPhotoViewerDialog
import com.example.ui.components.MementoBrandMark
import com.example.ui.theme.LoraFontFamily
import com.example.util.CategoryIconMapper
import com.example.util.VietnameseDateTimeUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun JournalScreen(
    viewModel: JournalViewModel,
    onAddEventClick: () -> Unit,
    onEventClick: (Long) -> Unit,
    onOpenSearchClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val todayFormatted = remember { VietnameseDateTimeUtils.formatTodayHeaderVi() }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var viewerPhotoPaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var viewerInitialIndex by remember { mutableIntStateOf(0) }
    val showScrollToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 4 }
    }
    val isFilterBarPinned by remember {
        derivedStateOf {
            val expectedFilterIndex = if (uiState.todayInHistory.isNotEmpty()) 2 else 1
            listState.firstVisibleItemIndex >= expectedFilterIndex
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(
                    top = 8.dp,
                    bottom = 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "journal_header", contentType = "journal_header") {
                    JournalHeaderSection(
                        todayFormatted = todayFormatted,
                        thisMonthEntryCount = uiState.thisMonthEntryCount,
                        thisMonthWordCount = uiState.thisMonthWordCount,
                        onAddEventClick = onAddEventClick,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                when {
                    uiState.isLoading -> {
                        item(key = "loading", contentType = "loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 64.dp, horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    uiState.totalCount == 0 -> {
                        item(key = "empty_state", contentType = "empty_state") {
                            JournalEmptyState(
                                onAddFirstClick = onAddEventClick,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }

                    else -> {
                        if (uiState.todayInHistory.isNotEmpty()) {
                            item(key = "today_in_history", contentType = "today_in_history") {
                                TodayInHistorySection(
                                    entries = uiState.todayInHistory,
                                    onEventClick = onEventClick,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }

                        stickyHeader(key = "timeline_filter_bar", contentType = "timeline_filter_bar") {
                            Surface(
                                color = MaterialTheme.colorScheme.background,
                                tonalElevation = if (isFilterBarPinned) 1.dp else 0.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    JournalTimelineFilterBar(
                                        totalCount = uiState.totalCount,
                                        categories = uiState.availableCategories,
                                        months = uiState.availableMonths,
                                        years = uiState.availableYears,
                                        selectedCategoryId = uiState.selectedCategoryId,
                                        selectedYear = uiState.selectedYear,
                                        selectedMonth = uiState.selectedMonth,
                                        isFiltered = uiState.isFiltered,
                                        viewMode = uiState.viewMode,
                                        onViewModeChange = viewModel::setViewMode,
                                        onSelectAll = viewModel::selectAll,
                                        onSelectCategory = viewModel::selectCategory,
                                        onSelectYear = viewModel::selectYear,
                                        onSelectMonth = viewModel::selectMonth,
                                        modifier = Modifier.padding(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 4.dp,
                                            bottom = 6.dp
                                        )
                                    )
                                    if (isFilterBarPinned) {
                                        HorizontalDivider(
                                            thickness = 0.75.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant
                                        )
                                    }
                                }
                            }
                        }

                        if (uiState.isFiltered && uiState.groups.isEmpty()) {
                            item(key = "filtered_empty_state", contentType = "filtered_empty_state") {
                                JournalFilteredEmptyCard(
                                    onResetFilters = viewModel::selectAll,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        } else {
                            uiState.groups.forEachIndexed { groupIndex, group ->
                                itemsIndexed(
                                    items = group.events,
                                    key = { _, item -> "event_${item.event.id}" },
                                    contentType = { _, _ -> "timeline_event" }
                                ) { index, item ->
                                    val timestampLabel = remember(
                                        item.event.eventDate,
                                        item.event.eventTime,
                                        item.event.createdAt
                                    ) {
                                        VietnameseDateTimeUtils.formatJournalPostTimestampVi(
                                            eventDateMillis = item.event.eventDate,
                                            eventTime = item.event.eventTime,
                                            createdAtMillis = item.event.createdAt
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                start = 16.dp,
                                                end = 16.dp,
                                                top = if (index == 0 && groupIndex > 0) 6.dp else 2.dp
                                            ),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TimelineEntryTimestampHeader(
                                            timestampLabel = timestampLabel
                                        )
                                        if (uiState.viewMode == JournalViewMode.COMPACT) {
                                            CompactJournalRow(
                                                item = item,
                                                onClick = { onEventClick(item.event.id) }
                                            )
                                        } else {
                                            EventCard(
                                                item = item,
                                                onClick = { onEventClick(item.event.id) },
                                                showTimeBadge = false,
                                                onPhotoClick = { paths, idx ->
                                                    viewerPhotoPaths = paths
                                                    viewerInitialIndex = idx
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!uiState.isFiltered && uiState.isDefaultHomeCapped) {
                            item(key = "home_cap_footer", contentType = "home_cap_footer") {
                                JournalHomeCapFooterCard(
                                    displayedCount = uiState.displayedCount,
                                    totalCount = uiState.totalCount,
                                    onOpenSearchClick = onOpenSearchClick,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }

                        if (uiState.hasMoreGroups) {
                            item(key = "load_more_footer", contentType = "load_more_footer") {
                                val nextBatch = minOf(
                                    uiState.remainingGroupCount,
                                    JournalViewModel.GROUP_PAGE_SIZE
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    OutlinedButton(
                                        onClick = viewModel::loadMoreGroups,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("journal_load_more_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text(
                                            text = "Xem thêm $nextBatch ngày cũ hơn (còn ${uiState.remainingGroupCount} ngày)"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = !uiState.isLoading && uiState.totalCount > 0 && showScrollToTop,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp)
            ) {
                Surface(
                    onClick = {
                        coroutineScope.launch {
                            listState.animateScrollToItem(0)
                        }
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("journal_scroll_to_top")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = "Cuộn về đầu trang",
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Đầu trang",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    if (viewerPhotoPaths.isNotEmpty()) {
        FullScreenPhotoViewerDialog(
            photoPaths = viewerPhotoPaths,
            initialIndex = viewerInitialIndex,
            onDismiss = { viewerPhotoPaths = emptyList() }
        )
    }
}

@Composable
private fun JournalTimelineFilterBar(
    totalCount: Int,
    categories: List<JournalCategoryOption>,
    months: List<JournalMonthOption>,
    years: List<JournalYearOption>,
    selectedCategoryId: Long?,
    selectedYear: Int?,
    selectedMonth: Int?,
    isFiltered: Boolean,
    viewMode: JournalViewMode,
    onViewModeChange: (JournalViewMode) -> Unit,
    onSelectAll: () -> Unit,
    onSelectCategory: (Long?) -> Unit,
    onSelectYear: (Int?) -> Unit,
    onSelectMonth: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    var categoryExpanded by remember { mutableStateOf(false) }
    var yearExpanded by remember { mutableStateOf(false) }
    var monthExpanded by remember { mutableStateOf(false) }

    val selectedCategoryName = categories.firstOrNull { it.categoryId == selectedCategoryId }?.name
    val yearLabel = selectedYear?.let { "Năm $it" } ?: "Năm"
    val monthLabel = selectedMonth?.let { "Tháng $it" } ?: "Tháng"
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Dòng thời gian",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp)
                ) {
                    val isMagazine = viewMode == JournalViewMode.MAGAZINE
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (isMagazine) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                            )
                            .clickable { onViewModeChange(JournalViewMode.MAGAZINE) }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                            .testTag("journal_view_magazine"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Article,
                                contentDescription = "Chế độ Tạp chí",
                                tint = if (isMagazine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Tạp chí",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isMagazine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isMagazine) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (!isMagazine) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                            )
                            .clickable { onViewModeChange(JournalViewMode.COMPACT) }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                            .testTag("journal_view_compact"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ViewList,
                                contentDescription = "Chế độ Mục lục",
                                tint = if (!isMagazine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Mục lục",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (!isMagazine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (!isMagazine) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Tất cả (N)
            item(key = "filter_all") {
                FilterChip(
                    selected = !isFiltered,
                    onClick = onSelectAll,
                    colors = chipColors,
                    label = {
                        Text(
                            text = "Tất cả ($totalCount)",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.testTag("journal_filter_all")
                )
            }

            // 2. Danh mục (Dropdown)
            item(key = "filter_category") {
                Box {
                    FilterChip(
                        selected = selectedCategoryId != null,
                        onClick = { categoryExpanded = true },
                        colors = chipColors,
                        label = {
                            Text(
                                text = selectedCategoryName ?: "Danh mục",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDropDown,
                                contentDescription = "Chọn danh mục",
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("journal_filter_category")
                    )

                    DropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false },
                        modifier = Modifier.heightIn(max = 320.dp)
                    ) {
                        if (selectedCategoryId != null) {
                            DropdownMenuItem(
                                text = { Text("Tất cả danh mục") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.FilterListOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    categoryExpanded = false
                                    onSelectCategory(null)
                                }
                            )
                            HorizontalDivider(thickness = 0.5.dp)
                        }

                        if (categories.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Chưa có danh mục") },
                                enabled = false,
                                onClick = {}
                            )
                        } else {
                            categories.forEach { option ->
                                val isSelected = option.categoryId == selectedCategoryId
                                val tintColor = option.color?.let { raw ->
                                    val c = Color(raw)
                                    if (isDark && c.luminance() < 0.35f) lerp(c, Color.White, 0.45f) else c
                                } ?: MaterialTheme.colorScheme.onSurfaceVariant

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "${option.name} (${option.eventCount})",
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = option.icon?.let { CategoryIconMapper.iconFor(it) }
                                                ?: Icons.Rounded.Label,
                                            contentDescription = null,
                                            tint = tintColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    trailingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Đang chọn",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        categoryExpanded = false
                                        onSelectCategory(option.categoryId)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 3. Năm (Bắt buộc chọn trước Tháng)
            item(key = "filter_year") {
                Box {
                    FilterChip(
                        selected = selectedYear != null,
                        onClick = { yearExpanded = true },
                        colors = chipColors,
                        label = {
                            Text(
                                text = yearLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDropDown,
                                contentDescription = "Chọn năm",
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("journal_filter_year")
                    )

                    DropdownMenu(
                        expanded = yearExpanded,
                        onDismissRequest = { yearExpanded = false },
                        modifier = Modifier.heightIn(max = 320.dp)
                    ) {
                        if (selectedYear != null) {
                            DropdownMenuItem(
                                text = { Text("Tất cả các năm") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.FilterListOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    yearExpanded = false
                                    onSelectYear(null)
                                }
                            )
                            HorizontalDivider(thickness = 0.5.dp)
                        }

                        if (years.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Chưa có dữ liệu năm") },
                                enabled = false,
                                onClick = {}
                            )
                        } else {
                            years.forEach { option ->
                                val isSelected = selectedYear == option.year
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "${option.labelVi} (${option.eventCount})",
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    trailingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Đang chọn",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        yearExpanded = false
                                        onSelectYear(option.year)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 4. Tháng (12 tháng của năm đã chọn)
            item(key = "filter_month") {
                val monthChipColors = if (selectedYear == null) {
                    FilterChipDefaults.filterChipColors(
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        iconColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    )
                } else {
                    chipColors
                }
                Box {
                    FilterChip(
                        selected = selectedMonth != null,
                        onClick = { monthExpanded = true },
                        colors = monthChipColors,
                        label = {
                            Text(
                                text = monthLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDropDown,
                                contentDescription = if (selectedYear == null) {
                                    "Chọn năm trước khi chọn tháng"
                                } else {
                                    "Chọn tháng"
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("journal_filter_month")
                    )

                    DropdownMenu(
                        expanded = monthExpanded,
                        onDismissRequest = { monthExpanded = false },
                        modifier = Modifier.heightIn(max = 360.dp)
                    ) {
                        if (selectedYear == null) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Vui lòng chọn Năm trước khi chọn Tháng",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                enabled = false,
                                onClick = {}
                            )
                            HorizontalDivider(thickness = 0.5.dp)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Chọn Năm ngay →",
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                onClick = {
                                    monthExpanded = false
                                    yearExpanded = true
                                }
                            )
                        } else {
                            if (selectedMonth != null) {
                                DropdownMenuItem(
                                    text = { Text("Tất cả 12 tháng ($selectedYear)") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.FilterListOff,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        monthExpanded = false
                                        onSelectMonth(null)
                                    }
                                )
                                HorizontalDivider(thickness = 0.5.dp)
                            }

                            months.forEach { option ->
                                val isSelected = selectedMonth == option.month
                                val countSuffix = if (option.eventCount > 0) " (${option.eventCount})" else ""
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "${option.labelVi}$countSuffix",
                                            color = if (option.eventCount > 0 || isSelected) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    trailingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Đang chọn",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        monthExpanded = false
                                        onSelectMonth(option.month)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JournalHeaderSection(
    todayFormatted: String,
    thisMonthEntryCount: Int,
    thisMonthWordCount: Int,
    onAddEventClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glowPrimary = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.45f else 0.72f)
    val glowSecondary = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (isDark) 0.38f else 0.68f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Editorial Brand Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MementoBrandMark()
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_brand_title),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 22.sp,
                        lineHeight = 26.sp
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.app_subtitle),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Compact Atmospheric Journal Hero Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = if (isDark) 0.dp else 1.dp
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(glowPrimary, Color.Transparent),
                            center = Offset(size.width * 0.92f, size.height * 0.12f),
                            radius = size.width * 0.75f
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(glowSecondary, Color.Transparent),
                            center = Offset(size.width * 0.15f, size.height * 0.95f),
                            radius = size.width * 0.6f
                        )
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 15.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Hôm nay · $todayFormatted",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.journal_welcome_header),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 18.5.sp,
                            lineHeight = 24.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (thisMonthEntryCount > 0) {
                            Text(
                                text = "Tháng này: $thisMonthEntryCount bài • $thisMonthWordCount từ",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = LoraFontFamily
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                                    .testTag("journal_monthly_pulse")
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onAddEventClick)
                                .testTag("journal_add_fab"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                                ),
                                shadowElevation = 2.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.fab_add_event),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineEntryTimestampHeader(
    timestampLabel: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
            )
        ) {
            Text(
                text = timestampLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 0.75.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@Composable
private fun JournalFilteredEmptyCard(
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.FilterListOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = "Không có sự kiện khớp bộ lọc",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Thử chọn danh mục, tháng hoặc năm khác, hoặc quay lại danh sách tất cả.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            OutlinedButton(
                onClick = onResetFilters,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Xem tất cả sự kiện")
            }
        }
    }
}

@Composable
private fun JournalHomeCapFooterCard(
    displayedCount: Int,
    totalCount: Int,
    onOpenSearchClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .testTag("journal_home_cap_footer"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Đang hiển thị $displayedCount / $totalCount sự kiện gần nhất",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Trang chính giới hạn ${JournalViewModel.DEFAULT_HOME_MAX_EVENTS} sự kiện mới nhất để ứng dụng mở nhanh và mượt mà. Hãy lọc theo Danh mục, Tháng, Năm hoặc tìm theo chủ đề để xem các sự kiện cũ hơn.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Justify
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = onOpenSearchClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("journal_open_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Tìm kiếm theo chủ đề")
                }
            }
        }
    }
}

@Composable
private fun JournalEmptyState(
    onAddFirstClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_journal),
                contentDescription = "Hình minh họa nhật ký trống",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.78f)
                    .height(175.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(18.dp)
                    )
            )

            Text(
                text = stringResource(R.string.journal_empty_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )

            Text(
                text = stringResource(R.string.journal_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onAddFirstClick,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("empty_add_event_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = stringResource(R.string.journal_add_first),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun TodayInHistorySection(
    entries: List<TodayInHistoryEntry>,
    onEventClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("today_in_history_section"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.52f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = "Hôm nay năm trước",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            entries.forEach { entry ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onEventClick(entry.item.event.id) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = entry.yearsAgoLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = entry.item.event.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            entry.item.category?.let { cat ->
                                CategoryBadge(category = cat)
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Xem chi tiết",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
