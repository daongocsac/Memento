package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.data.local.CategoryEntity
import com.example.data.local.EventWithCategory
import com.example.data.local.ImportanceLevel
import com.example.ui.theme.ImportanceImportantBgDark
import com.example.ui.theme.ImportanceImportantBgLight
import com.example.ui.theme.ImportanceImportantDark
import com.example.ui.theme.ImportanceImportantLight
import com.example.ui.theme.ImportanceNormalBgDark
import com.example.ui.theme.ImportanceNormalBgLight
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
import java.io.File

@Composable
fun MementoBrandMark(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(SkySecondary, NavyPrimary, NavyDeep)
                )
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.18f),
                shape = RoundedCornerShape(14.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoStories,
            contentDescription = "Biểu tượng MEMENTO",
            tint = Color.White,
            modifier = Modifier.size(23.dp)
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
    contentMatchLabel: String? = null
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

    val firstAvailablePhoto by produceState<File?>(
        initialValue = null,
        key1 = event.attachments
    ) {
        value = if (event.attachments.isEmpty()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                event.attachments
                    .asSequence()
                    .map { File(it) }
                    .firstOrNull { it.exists() && it.isFile }
            }
        }
    }
    var thumbnailLoadError by remember(firstAvailablePhoto?.path) { mutableStateOf(false) }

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
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Text(
                            text = event.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (!event.eventTime.isNullOrBlank()) {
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

                // Lower content row: justified description + metadata badges on the left,
                // right-aligned thumbnail positioned lower to balance cleanly with event content
                val photoFile = firstAvailablePhoto
                val showThumbnail = photoFile != null && !thumbnailLoadError
                val hasBadges = category != null ||
                    event.importance != ImportanceLevel.NORMAL ||
                    event.completedAt != null ||
                    (event.attachments.isNotEmpty() && !showThumbnail)

                if (event.description.isNotBlank() || hasBadges || showThumbnail) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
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
                            } else if (event.description.isNotBlank()) {
                                Text(
                                    text = event.description,
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Justify,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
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
                                    if (event.attachments.isNotEmpty() && !showThumbnail) {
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

                        if (showThumbnail && photoFile != null) {
                            val context = LocalContext.current
                            val thumbnailRequest = remember(photoFile.path, context) {
                                ImageRequest.Builder(context)
                                    .data(photoFile)
                                    .size(216, 216)
                                    .crossfade(true)
                                    .build()
                            }
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant,
                                        RoundedCornerShape(14.dp)
                                    )
                            ) {
                                AsyncImage(
                                    model = thumbnailRequest,
                                    contentDescription = "Ảnh thu nhỏ sự kiện",
                                    contentScale = ContentScale.Crop,
                                    onError = { thumbnailLoadError = true },
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (event.attachments.size > 1) {
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(4.dp)
                                    ) {
                                        Text(
                                            text = "+${event.attachments.size - 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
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
}

@Composable
fun FullScreenPhotoViewerDialog(
    photoPaths: List<String>,
    initialIndex: Int = 0,
    onDismiss: () -> Unit
) {
    if (photoPaths.isEmpty()) return
    val safeInitial = initialIndex.coerceIn(0, photoPaths.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitial) { photoPaths.size }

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
                modifier = Modifier.fillMaxSize()
            ) { page ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    val photoFile = File(photoPaths[page])
                    if (photoFile.exists() && photoFile.isFile) {
                        AsyncImage(
                            model = photoFile,
                            contentDescription = "Ảnh sự kiện phóng to ${page + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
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

            if (photoPaths.size > 1) {
                Surface(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(20.dp)
                ) {
                    Text(
                        text = "${pagerState.currentPage + 1} / ${photoPaths.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(20.dp)
                    .size(48.dp)
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Đóng xem ảnh",
                    tint = Color.White
                )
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
        onDismiss = onDismiss
    )
}
