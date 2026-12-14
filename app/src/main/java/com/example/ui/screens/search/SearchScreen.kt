package com.example.ui.screens.search

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.ImportanceLevel
import com.example.ui.components.EventCard
import com.example.util.CategoryIconMapper
import com.example.util.VietnameseDateTimeUtils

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
    var queryField by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(filter.query))
    }
    val keyboardController = LocalSoftwareKeyboardController.current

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
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tìm kiếm sự kiện",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tra cứu theo tiêu đề, mô tả, danh mục hoặc ngày",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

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
                        Text("Nhập từ khóa (tiêu đề, mô tả, 13/12/2026...)")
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
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_query_input")
                )
            }

            LazyColumn(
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                // Date Range Filter Chips
                item(key = "filter_date_range", contentType = "filter_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Khoảng thời gian",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(DateRangePreset.entries, key = { it.name }) { preset ->
                                val label = if (preset == DateRangePreset.CUSTOM &&
                                    filter.dateRangePreset == DateRangePreset.CUSTOM &&
                                    filter.customStartDate != null
                                ) {
                                    val startStr = VietnameseDateTimeUtils.formatDateDdMmYyyy(filter.customStartDate)
                                    val endStr = VietnameseDateTimeUtils.formatDateDdMmYyyy(
                                        filter.customEndDate ?: filter.customStartDate
                                    )
                                    "$startStr – $endStr"
                                } else {
                                    preset.labelVi
                                }

                                FilterChip(
                                    selected = filter.dateRangePreset == preset,
                                    onClick = {
                                        if (preset == DateRangePreset.CUSTOM) {
                                            showDateRangePicker = true
                                        } else {
                                            viewModel.onDatePresetSelected(preset)
                                        }
                                    },
                                    leadingIcon = if (preset == DateRangePreset.CUSTOM) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.CalendarMonth,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }

                // Importance Filter Chips
                item(key = "filter_importance", contentType = "filter_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Mức độ quan trọng",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item(key = "imp_all") {
                                FilterChip(
                                    selected = filter.selectedImportance == null,
                                    onClick = { viewModel.onImportanceSelected(null) },
                                    label = { Text("Tất cả") }
                                )
                            }
                            items(ImportanceLevel.entries, key = { it.storageKey }) { level ->
                                FilterChip(
                                    selected = filter.selectedImportance == level,
                                    onClick = {
                                        viewModel.onImportanceSelected(
                                            if (filter.selectedImportance == level) null else level
                                        )
                                    },
                                    label = { Text(level.labelVi) }
                                )
                            }
                        }
                    }
                }

                // Category Filter Chips
                item(key = "filter_category", contentType = "filter_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Danh mục",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item(key = "cat_all") {
                                FilterChip(
                                    selected = filter.selectedCategoryId == null,
                                    onClick = { viewModel.onCategorySelected(null) },
                                    label = { Text("Tất cả") }
                                )
                            }
                            items(uiState.categories, key = { it.id }) { cat ->
                                FilterChip(
                                    selected = filter.selectedCategoryId == cat.id,
                                    onClick = {
                                        viewModel.onCategorySelected(
                                            if (filter.selectedCategoryId == cat.id) null else cat.id
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = CategoryIconMapper.iconFor(cat.icon),
                                            contentDescription = null,
                                            tint = Color(cat.color),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text(cat.name) }
                                )
                            }
                        }
                    }
                }

                // Result Count Header
                item(key = "results_count", contentType = "results_count") {
                    Text(
                        text = "${uiState.results.size} kết quả phù hợp",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (uiState.results.isEmpty()) {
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
                                    text = "Không tìm thấy sự kiện nào phù hợp",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Hãy thử từ khóa khác hoặc điều chỉnh bộ lọc thời gian, danh mục.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = uiState.results,
                        key = { "search_event_${it.event.id}" },
                        contentType = { "search_event" }
                    ) { item ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = VietnameseDateTimeUtils.formatFullDateVi(item.event.eventDate),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                            EventCard(
                                item = item,
                                onClick = { onEventClick(item.event.id) }
                            )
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
