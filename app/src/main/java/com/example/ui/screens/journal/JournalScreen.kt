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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.EventWithCategory
import com.example.data.local.ImportanceLevel
import com.example.ui.components.CategoryBadge
import com.example.ui.components.EventCard
import com.example.ui.components.MementoBrandMark
import com.example.ui.theme.ImportanceImportantDark
import com.example.ui.theme.ImportanceImportantLight
import com.example.ui.theme.ImportanceVeryImportantDark
import com.example.ui.theme.ImportanceVeryImportantLight
import com.example.util.CategoryIconMapper
import com.example.util.TearOffDateParts
import com.example.util.VietnameseDateTimeUtils
import com.example.util.formatTearOffDateParts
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
    val todayMillis = remember { VietnameseDateTimeUtils.todayUtcMidnightMillis() }
    val todayFormatted = remember { VietnameseDateTimeUtils.formatTodayHeaderVi() }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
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
                    top = 12.dp,
                    bottom = 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "journal_header", contentType = "journal_header") {
                    JournalHeaderSection(
                        todayFormatted = todayFormatted,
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
                                        selectedMonth = uiState.selectedMonth,
                                        selectedYear = uiState.selectedYear,
                                        isFiltered = uiState.isFiltered,
                                        onSelectAll = viewModel::selectAll,
                                        onSelectCategory = viewModel::selectCategory,
                                        onSelectMonth = viewModel::selectMonth,
                                        onSelectYear = viewModel::selectYear,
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
                                val dateParts = VietnameseDateTimeUtils.formatTearOffDateParts(
                                    utcMidnightMillis = group.eventDate,
                                    referenceTodayMillis = todayMillis
                                )
                                val isToday = group.eventDate == todayMillis

                                itemsIndexed(
                                    items = group.events,
                                    key = { _, item -> "event_${item.event.id}" },
                                    contentType = { _, _ -> "timeline_event" }
                                ) { index, item ->
                                    TimelineEventRow(
                                        item = item,
                                        dateParts = dateParts,
                                        fullDateLabel = group.headerLabel,
                                        isToday = isToday,
                                        isFirstInGroup = index == 0,
                                        isLastInGroup = index == group.events.lastIndex,
                                        onClick = { onEventClick(item.event.id) },
                                        modifier = Modifier.padding(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = if (index == 0 && groupIndex > 0) 6.dp else 0.dp
                                        )
                                    )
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
}

@Composable
private fun JournalTimelineFilterBar(
    totalCount: Int,
    categories: List<JournalCategoryOption>,
    months: List<JournalMonthOption>,
    years: List<JournalYearOption>,
    selectedCategoryId: Long?,
    selectedMonth: Pair<Int, Int>?,
    selectedYear: Int?,
    isFiltered: Boolean,
    onSelectAll: () -> Unit,
    onSelectCategory: (Long?) -> Unit,
    onSelectMonth: (Pair<Int, Int>?) -> Unit,
    onSelectYear: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    var categoryExpanded by remember { mutableStateOf(false) }
    var monthExpanded by remember { mutableStateOf(false) }
    var yearExpanded by remember { mutableStateOf(false) }

    val selectedCategoryName = categories.firstOrNull { it.categoryId == selectedCategoryId }?.name
    val monthLabel = selectedMonth?.let { (year, month) -> "Thg $month/$year" } ?: "Tháng"
    val yearLabel = selectedYear?.let { "Năm $it" } ?: "Năm"
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = "Dòng thời gian",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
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

            // 3. Tháng (Dropdown)
            item(key = "filter_month") {
                Box {
                    FilterChip(
                        selected = selectedMonth != null,
                        onClick = { monthExpanded = true },
                        colors = chipColors,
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
                                contentDescription = "Chọn tháng",
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("journal_filter_month")
                    )

                    DropdownMenu(
                        expanded = monthExpanded,
                        onDismissRequest = { monthExpanded = false },
                        modifier = Modifier.heightIn(max = 320.dp)
                    ) {
                        if (selectedMonth != null) {
                            DropdownMenuItem(
                                text = { Text("Tất cả các tháng") },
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

                        if (months.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Chưa có dữ liệu tháng") },
                                enabled = false,
                                onClick = {}
                            )
                        } else {
                            months.forEach { option ->
                                val ym = option.year to option.month
                                val isSelected = selectedMonth == ym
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
                                        monthExpanded = false
                                        onSelectMonth(ym)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 4. Năm (Dropdown)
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
        }
    }
}

@Composable
private fun JournalHeaderSection(
    todayFormatted: String,
    onAddEventClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glowPrimary = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.45f else 0.72f)
    val glowSecondary = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (isDark) 0.38f else 0.68f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                    style = MaterialTheme.typography.headlineMedium,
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

        // Atmospheric Journal Hero Card with Today's Date, Slogan & Right-Aligned Add Button
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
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
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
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
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Surface(
                            onClick = onAddEventClick,
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                            ),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("journal_add_fab")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiaryContainer,
                                    modifier = Modifier.size(17.dp)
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

@Composable
private fun TearOffCalendarBadge(
    parts: TearOffDateParts,
    fullDateLabel: String,
    isToday: Boolean
) {
    val accentTop = if (isToday) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }
    val containerColor = if (isToday) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.68f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (isToday) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .width(48.dp)
            .semantics { contentDescription = fullDateLabel }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(accentTop)
            )
            Column(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = parts.monthText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 11.sp),
                    color = accentTop,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = parts.dayText,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 20.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = parts.weekdayShortText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
                if (parts.yearText != null) {
                    Text(
                        text = parts.yearText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 11.sp),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineEventRow(
    item: EventWithCategory,
    dateParts: TearOffDateParts,
    fullDateLabel: String,
    isToday: Boolean,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val nodeColor = when (item.event.importance) {
        ImportanceLevel.VERY_IMPORTANT -> if (isDark) ImportanceVeryImportantDark else ImportanceVeryImportantLight
        ImportanceLevel.IMPORTANT -> if (isDark) ImportanceImportantDark else ImportanceImportantLight
        ImportanceLevel.NORMAL -> MaterialTheme.colorScheme.outline
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Left tear-off calendar block & chronological rail
        Column(
            modifier = Modifier
                .width(48.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isFirstInGroup) {
                TearOffCalendarBadge(
                    parts = dateParts,
                    fullDateLabel = fullDateLabel,
                    isToday = isToday
                )
                if (!isLastInGroup) {
                    Box(
                        modifier = Modifier
                            .width(1.5.dp)
                            .weight(1f)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .height(22.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(nodeColor)
                )
                if (!isLastInGroup) {
                    Box(
                        modifier = Modifier
                            .width(1.5.dp)
                            .weight(1f)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                }
            }
        }

        EventCard(
            item = item,
            onClick = onClick,
            modifier = Modifier.weight(1f)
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
