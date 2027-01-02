package com.example.ui.components

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.R
import com.example.data.local.CategoryEntity
import com.example.data.local.EventWithCategory
import com.example.data.local.ImportanceLevel
import com.example.data.storage.BackupArchiveNaming
import com.example.data.storage.PhotoExportHelper
import com.example.data.storage.PhotoFileMetadata
import com.example.data.preferences.ReaderFontStyle
import com.example.data.preferences.ReaderTextSize
import com.example.ui.theme.ImportanceImportantBgDark
import com.example.ui.theme.ImportanceImportantBgLight
import com.example.ui.theme.ImportanceImportantDark
import com.example.ui.theme.ImportanceImportantLight
import com.example.ui.theme.ImportanceNormalBgDark
import com.example.ui.theme.ImportanceNormalBgLight
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.ImportanceNormalDark
import com.example.ui.theme.ImportanceNormalLight
import com.example.ui.theme.ImportanceVeryImportantBgDark
import com.example.ui.theme.ImportanceVeryImportantBgLight
import com.example.ui.theme.ImportanceVeryImportantDark
import com.example.ui.theme.ImportanceVeryImportantLight
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SkySecondary
import com.example.util.CategoryIconMapper
import com.example.util.MementoRichText
import java.io.File

@Composable
fun MementoBrandMark(
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .size(46.dp)
            .clip(shape)
            .border(
                width = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Image(
            painter = painterResource(id = R.drawable.ic_memento_logo),
            contentDescription = "Biểu tượng DANSARY",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun ImportanceBadge(
    importance: ImportanceLevel,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val (bgColor, fgColor) = when (importance) {
        ImportanceLevel.NORMAL -> if (isDark) {
            ImportanceNormalBgDark to ImportanceNormalDark
        } else {
            ImportanceNormalBgLight to ImportanceNormalLight
        }
        ImportanceLevel.IMPORTANT -> if (isDark) {
            ImportanceImportantBgDark to ImportanceImportantDark
        } else {
            ImportanceImportantBgLight to ImportanceImportantLight
        }
        ImportanceLevel.VERY_IMPORTANT -> if (isDark) {
            ImportanceVeryImportantBgDark to ImportanceVeryImportantDark
        } else {
            ImportanceVeryImportantBgLight to ImportanceVeryImportantLight
        }
    }
    val borderColor = if (importance == ImportanceLevel.NORMAL) {
        fgColor.copy(alpha = 0.16f)
    } else {
        fgColor.copy(alpha = 0.30f)
    }

    Surface(
        modifier = modifier,
        color = bgColor,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(0.5.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Flag,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = importance.labelVi,
                style = MaterialTheme.typography.labelSmall,
                color = fgColor,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun CategoryBadge(
    category: CategoryEntity,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val rawAccent = Color(category.color)
    val readableAccent = if (isDark && rawAccent.luminance() < 0.35f) {
        lerp(rawAccent, Color.White, 0.45f)
    } else {
        rawAccent
    }
    val bgColor = if (isDark) {
        rawAccent.copy(alpha = 0.22f)
    } else {
        rawAccent.copy(alpha = 0.10f)
    }

    Surface(
        modifier = modifier,
        color = bgColor,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(0.5.dp, readableAccent.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = CategoryIconMapper.iconFor(category.icon),
                contentDescription = null,
                tint = readableAccent,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = category.name,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EventCard(
    item: EventWithCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlightedTitle: AnnotatedString? = null,
    highlightedDescription: AnnotatedString? = null,
    contentMatchLabel: String? = null,
    showTimeBadge: Boolean = true,
    onPhotoClick: ((List<String>, Int) -> Unit)? = null
) {
    val event = item.event
    val category = item.category
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val accentColor = when (event.importance) {
        ImportanceLevel.VERY_IMPORTANT -> if (isDark) ImportanceVeryImportantDark else ImportanceVeryImportantLight
        ImportanceLevel.IMPORTANT -> if (isDark) ImportanceImportantDark else ImportanceImportantLight
        ImportanceLevel.NORMAL -> MaterialTheme.colorScheme.outlineVariant
    }

    val cardBorderColor = when (event.importance) {
        ImportanceLevel.VERY_IMPORTANT -> accentColor.copy(alpha = 0.35f)
        ImportanceLevel.IMPORTANT -> accentColor.copy(alpha = 0.26f)
        ImportanceLevel.NORMAL -> MaterialTheme.colorScheme.outlineVariant
    }

    val availablePhotos by produceState<List<File>>(
        initialValue = emptyList(),
        key1 = event.attachments
    ) {
        value = if (event.attachments.isEmpty()) {
            emptyList()
        } else {
            withContext(Dispatchers.IO) {
                event.attachments
                    .asSequence()
                    .map { File(it) }
                    .filter { it.exists() && it.isFile }
                    .toList()
            }
        }
    }
    var isExpanded by remember(event.id) { mutableStateOf(false) }
    var hasOverflowingText by remember(event.id, event.description) { mutableStateOf(false) }
    val plainPreview = remember(event.description) {
        MementoRichText.toPlainPreviewText(event.description)
    }
    val feedWordMeta = remember(event.description) {
        MementoRichText.formatFeedWordMeta(event.description)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .minimumInteractiveComponentSize()
            .testTag("event_card_${event.id}")
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isDark) 0.dp else 1.dp
        ),
        border = BorderStroke(1.dp, cardBorderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Subtle vertical accent bar scaling cleanly with text height
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .padding(vertical = 2.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    if (highlightedTitle != null) {
                        Text(
                            text = highlightedTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = LoraFontFamily,
                                fontSize = 17.5.sp,
                                lineHeight = 23.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Text(
                            text = event.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = LoraFontFamily,
                                fontSize = 17.5.sp,
                                lineHeight = 23.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (showTimeBadge && !event.eventTime.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = event.eventTime,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                val showPhotos = availablePhotos.isNotEmpty()
                val hasBadges = category != null ||
                    event.importance != ImportanceLevel.NORMAL ||
                    event.completedAt != null ||
                    feedWordMeta != null ||
                    (event.attachments.isNotEmpty() && !showPhotos)

                if (highlightedDescription != null) {
                    if (!contentMatchLabel.isNullOrBlank()) {
                        Text(
                            text = contentMatchLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = highlightedDescription,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Justify,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else if (plainPreview.isNotBlank()) {
                    val actionNavyColor = if (isDark) MaterialTheme.colorScheme.primary else NavyPrimary
                    if (isExpanded) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            EditorialRichArticleBody(
                                rawText = event.description,
                                fontStyle = ReaderFontStyle.MODERN,
                                textSize = ReaderTextSize.COMPACT,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { isExpanded = false }
                                        .padding(top = 2.dp, end = 10.dp)
                                        .testTag("event_card_expand_${event.id}"),
                                    contentAlignment = Alignment.TopStart
                                ) {
                                    Text(
                                        text = "Thu gọn",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        color = actionNavyColor,
                                        fontStyle = FontStyle.Italic,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "Mở trang đọc →",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    } else {
                        val previewStyle = MaterialTheme.typography.bodyMedium.copy(
                            lineHeight = 21.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            JustifiedPreviewWithLeftLastLine(
                                text = plainPreview,
                                maxLines = 4,
                                style = previewStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                onHasOverflow = { overflow ->
                                    if (overflow != hasOverflowingText) {
                                        hasOverflowingText = overflow
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (hasOverflowingText) {
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { isExpanded = true }
                                        .padding(top = 2.dp, end = 12.dp, bottom = 2.dp)
                                        .testTag("event_card_expand_${event.id}"),
                                    contentAlignment = Alignment.TopStart
                                ) {
                                    Text(
                                        text = "Xem thêm",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        color = actionNavyColor,
                                        fontStyle = FontStyle.Italic,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                if (showPhotos) {
                    val photoPaths = remember(availablePhotos) {
                        availablePhotos.map { it.absolutePath }
                    }
                    FeedPhotoShowcase(
                        photoFiles = availablePhotos,
                        onPhotoClick = if (onPhotoClick != null) {
                            { index -> onPhotoClick(photoPaths, index) }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    )
                }

                if (hasBadges) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (category != null) {
                            CategoryBadge(category = category)
                        }
                        if (event.importance != ImportanceLevel.NORMAL) {
                            ImportanceBadge(importance = event.importance)
                        }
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
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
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
                        if (feedWordMeta != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(
                                    text = feedWordMeta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (event.attachments.isNotEmpty() && !showPhotos) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoLibrary,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "${event.attachments.size} ảnh",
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
}

@Composable
private fun JustifiedPreviewWithLeftLastLine(
    text: String,
    maxLines: Int,
    style: TextStyle,
    color: Color,
    onHasOverflow: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    var availableWidthPx by remember { mutableIntStateOf(0) }

    val measureResult = remember(text, style, availableWidthPx, maxLines) {
        if (availableWidthPx <= 0 || text.isEmpty() || maxLines <= 0) {
            null
        } else {
            runCatching {
                textMeasurer.measure(
                    text = AnnotatedString(text),
                    style = style,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = maxLines,
                    constraints = Constraints(maxWidth = availableWidthPx)
                )
            }.getOrNull()
        }
    }

    LaunchedEffect(measureResult?.hasVisualOverflow) {
        if (measureResult != null) {
            onHasOverflow(measureResult.hasVisualOverflow)
        }
    }

    Column(
        modifier = modifier.onSizeChanged { size ->
            if (size.width > 0 && size.width != availableWidthPx) {
                availableWidthPx = size.width
            }
        }
    ) {
        if (measureResult == null || measureResult.lineCount <= 1) {
            Text(
                text = text,
                style = style,
                color = color,
                textAlign = TextAlign.Start,
                maxLines = maxLines.coerceAtLeast(1),
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { layoutResult ->
                    if (measureResult == null) {
                        onHasOverflow(layoutResult.hasVisualOverflow)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            val lineEntries = remember(measureResult, text) {
                val lastIdx = (measureResult.lineCount - 1).coerceAtLeast(0)
                (0 until lastIdx).map { lineIdx ->
                    val start = measureResult.getLineStart(lineIdx).coerceIn(0, text.length)
                    val endVisible = measureResult.getLineEnd(lineIdx, visibleEnd = true).coerceIn(start, text.length)
                    val endFull = measureResult.getLineEnd(lineIdx, visibleEnd = false).coerceIn(start, text.length)
                    val lineSlice = text.substring(start, endVisible).trim()
                    val isHardBreak = endFull > start && text.getOrNull(endFull - 1) == '\n'
                    val words = if (isHardBreak) {
                        emptyList()
                    } else {
                        lineSlice.split(Regex("\\s+")).filter { it.isNotEmpty() }
                    }
                    Triple(lineSlice, isHardBreak, words)
                }
            }
            val lastIdx = (measureResult.lineCount - 1).coerceAtLeast(0)
            val lastStart = measureResult.getLineStart(lastIdx).coerceIn(0, text.length)
            val remaining = text.substring(lastStart).trimStart().replace('\n', ' ')

            lineEntries.forEach { (lineSlice, isHardBreak, words) ->
                if (!isHardBreak && words.size >= 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        words.forEach { word ->
                            Text(
                                text = word,
                                style = style,
                                color = color,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                } else {
                    Text(
                        text = lineSlice,
                        style = style,
                        color = color,
                        textAlign = TextAlign.Start,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Text(
                text = remaining,
                style = style,
                color = color,
                textAlign = TextAlign.Start,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun CompactJournalRow(
    item: EventWithCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlightedTitle: AnnotatedString? = null,
    highlightedDescription: AnnotatedString? = null,
    dateLabel: String? = null,
    contentMatchLabel: String? = null
) {
    val event = item.event
    val category = item.category
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val accentColor = when (event.importance) {
        ImportanceLevel.VERY_IMPORTANT -> if (isDark) ImportanceVeryImportantDark else ImportanceVeryImportantLight
        ImportanceLevel.IMPORTANT -> if (isDark) ImportanceImportantDark else ImportanceImportantLight
        ImportanceLevel.NORMAL -> MaterialTheme.colorScheme.outlineVariant
    }

    val plainPreview = remember(event.description) {
        MementoRichText.toPlainPreviewText(event.description).replace('\n', ' ').trim()
    }
    val wordCount = remember(event.description) {
        MementoRichText.countWords(event.description).wordCount
    }
    val thumbnailFile by produceState<File?>(
        initialValue = null,
        key1 = event.attachments.firstOrNull()
    ) {
        val firstPath = event.attachments.firstOrNull()
        value = if (firstPath != null) {
            withContext(Dispatchers.IO) {
                File(firstPath).takeIf { it.exists() && it.isFile }
            }
        } else {
            null
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .minimumInteractiveComponentSize()
            .testTag("compact_event_card_${event.id}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isDark) 0.dp else 0.5.dp
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .padding(vertical = 2.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (!dateLabel.isNullOrBlank()) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (highlightedTitle != null) {
                    Text(
                        text = highlightedTitle,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = LoraFontFamily,
                            fontSize = 15.5.sp,
                            lineHeight = 20.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = LoraFontFamily,
                            fontSize = 15.5.sp,
                            lineHeight = 20.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (highlightedDescription != null) {
                    Text(
                        text = highlightedDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (plainPreview.isNotBlank()) {
                    Text(
                        text = plainPreview,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (category != null) {
                        Text(
                            text = category.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!contentMatchLabel.isNullOrBlank()) {
                        Text(
                            text = if (category != null) "• $contentMatchLabel" else contentMatchLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (wordCount > 0) {
                        Text(
                            text = if (category != null) "• $wordCount từ" else "$wordCount từ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (event.attachments.size > 1) {
                        Text(
                            text = "• ${event.attachments.size} ảnh",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            val thumb = thumbnailFile
            if (thumb != null) {
                val request = remember(thumb.path, context) {
                    ImageRequest.Builder(context)
                        .data(thumb)
                        .size(192, 192)
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = "Ảnh bài viết",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                )
            }
        }
    }
}

@Composable
fun FullScreenPhotoViewerDialog(
    photoPaths: List<String>,
    initialIndex: Int = 0,
    onSuppressNextAutoLock: () -> Unit = {},
    onDismiss: () -> Unit
) {
    if (photoPaths.isEmpty()) return
    val safeInitial = initialIndex.coerceIn(0, photoPaths.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitial) { photoPaths.size }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val currentPath = photoPaths.getOrNull(pagerState.currentPage).orEmpty()
    val currentMetadata by produceState<PhotoFileMetadata?>(
        initialValue = null,
        key1 = currentPath
    ) {
        value = if (currentPath.isBlank()) null else PhotoExportHelper.inspectPhotoFile(currentPath)
    }

    var isSaving by remember { mutableStateOf(false) }
    var saveStatusMessage by remember(pagerState.currentPage) { mutableStateOf<String?>(null) }
    var pendingSafFile by remember { mutableStateOf<File?>(null) }

    val safSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/*")
    ) { destUri ->
        val source = pendingSafFile
        pendingSafFile = null
        if (destUri != null && source != null) {
            isSaving = true
            coroutineScope.launch {
                val ok = PhotoExportHelper.copyPhotoToUri(context, source, destUri)
                isSaving = false
                val msg = if (ok) {
                    "Đã lưu ảnh về thiết bị."
                } else {
                    "Không thể lưu ảnh vào vị trí đã chọn."
                }
                saveStatusMessage = msg
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun triggerSaveCurrentPhoto(file: File) {
        if (isSaving) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            isSaving = true
            coroutineScope.launch {
                val result = PhotoExportHelper.savePhotosToDeviceGallery(context, listOf(file))
                isSaving = false
                saveStatusMessage = result.messageVi
                Toast.makeText(context, result.messageVi, Toast.LENGTH_SHORT).show()
            }
        } else {
            pendingSafFile = file
            onSuppressNextAutoLock()
            safSaveLauncher.launch(PhotoExportHelper.buildExportFileName(file))
        }
    }

    var activePageZoomed by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage) {
        activePageZoomed = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !activePageZoomed,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                var scale by remember(page) { mutableFloatStateOf(1f) }
                var offset by remember(page) { mutableStateOf(Offset.Zero) }
                var containerSize by remember(page) { mutableStateOf(IntSize.Zero) }

                LaunchedEffect(pagerState.currentPage) {
                    if (pagerState.currentPage != page) {
                        scale = 1f
                        offset = Offset.Zero
                    }
                }

                LaunchedEffect(scale, pagerState.currentPage) {
                    if (pagerState.currentPage == page) {
                        activePageZoomed = scale > 1.02f
                    }
                }

                fun clampOffset(raw: Offset, targetScale: Float): Offset {
                    if (targetScale <= 1.02f || containerSize.width == 0 || containerSize.height == 0) {
                        return Offset.Zero
                    }
                    val maxX = (containerSize.width * (targetScale - 1f)) / 2f
                    val maxY = (containerSize.height * (targetScale - 1f)) / 2f
                    return Offset(
                        x = raw.x.coerceIn(-maxX, maxX),
                        y = raw.y.coerceIn(-maxY, maxY)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { containerSize = it }
                        .pointerInput(page) {
                            detectTapGestures(
                                onDoubleTap = { tapOffset ->
                                    if (scale > 1.05f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        val targetScale = 2.5f
                                        val center = Offset(size.width / 2f, size.height / 2f)
                                        val rawOffset = (center - tapOffset) * (targetScale - 1f)
                                        scale = targetScale
                                        offset = clampOffset(rawOffset, targetScale)
                                    }
                                },
                                onTap = {
                                    if (scale <= 1.05f) {
                                        onDismiss()
                                    }
                                }
                            )
                        }
                        .pointerInput(page) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val event = awaitPointerEvent()
                                    val pointerCount = event.changes.count { it.pressed }
                                    if (pointerCount >= 2 || scale > 1.02f) {
                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        if (zoomChange != 1f || (scale > 1.02f && panChange != Offset.Zero)) {
                                            val newScale = (scale * zoomChange).coerceIn(1f, 4f)
                                            val newOffset = if (newScale <= 1.02f) {
                                                Offset.Zero
                                            } else {
                                                clampOffset(offset + panChange, newScale)
                                            }
                                            scale = newScale
                                            offset = newOffset
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val photoFile by produceState<File?>(
                        initialValue = null,
                        key1 = photoPaths[page]
                    ) {
                        value = withContext(Dispatchers.IO) {
                            File(photoPaths[page]).takeIf { it.exists() && it.isFile }
                        }
                    }
                    val existing = photoFile
                    if (existing != null) {
                        AsyncImage(
                            model = existing,
                            contentDescription = "Ảnh sự kiện phóng to ${page + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 72.dp)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offset.x
                                    translationY = offset.y
                                }
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BrokenImage,
                                contentDescription = "Ảnh không tồn tại",
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "Không thể hiển thị ảnh vì tệp không còn trên thiết bị.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            // Top Action Bar: page indicator on left, Save & Close on right
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (photoPaths.size > 1) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.62f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "${pagerState.currentPage + 1} / ${photoPaths.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val activeMeta = currentMetadata
                    if (activeMeta != null) {
                        Surface(
                            onClick = { triggerSaveCurrentPhoto(activeMeta.file) },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.64f),
                            contentColor = Color.White,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("photo_viewer_save_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isSaving) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = "Lưu ảnh về máy",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = if (isSaving) "Đang lưu..." else "Lưu ảnh",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color.Black.copy(alpha = 0.62f), CircleShape)
                            .testTag("photo_viewer_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Đóng xem ảnh",
                            tint = Color.White
                        )
                    }
                }
            }

            // Bottom photo info / save feedback pill
            val activeMeta = currentMetadata
            val bottomText = saveStatusMessage ?: activeMeta?.let { meta ->
                val sizeLabel = BackupArchiveNaming.formatFileSizeVi(meta.sizeBytes)
                if (meta.widthPx != null && meta.heightPx != null) {
                    "Tệp trong nhật ký • $sizeLabel • ${meta.widthPx}×${meta.heightPx}"
                } else {
                    "Tệp trong nhật ký • $sizeLabel"
                }
            }
            if (!bottomText.isNullOrBlank()) {
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.2f)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 24.dp)
                ) {
                    Text(
                        text = bottomText,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.92f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FullScreenPhotoViewerDialog(
    photoPath: String,
    onDismiss: () -> Unit
) {
    FullScreenPhotoViewerDialog(
        photoPaths = listOf(photoPath),
        initialIndex = 0,
        onSuppressNextAutoLock = {},
        onDismiss = onDismiss
    )
}

@Composable
fun DeleteEventConfirmDialog(
    eventTitle: String,
    eventDateLabel: String?,
    photoCount: Int,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = "Bạn có chắc muốn xóa sự kiện này?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (eventTitle.isNotBlank() || !eventDateLabel.isNullOrBlank() || photoCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (eventTitle.isNotBlank()) {
                                Text(
                                    text = eventTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!eventDateLabel.isNullOrBlank()) {
                                Text(
                                    text = "Ngày diễn ra: $eventDateLabel",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (photoCount > 0) {
                                Text(
                                    text = "• Bao gồm $photoCount ảnh đính kèm sẽ bị xóa khỏi nhật ký",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Cảnh báo: Thao tác này sẽ xóa vĩnh viễn sự kiện và ảnh đính kèm khỏi thiết bị, không thể hoàn tác nếu bạn chưa sao lưu trước đó. Bạn có thực sự muốn xóa không?",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_delete_event_button")
            ) {
                Text(
                    text = "Đúng, xóa vĩnh viễn",
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("cancel_delete_event_button")
            ) {
                Text("Giữ lại")
            }
        }
    )
}
