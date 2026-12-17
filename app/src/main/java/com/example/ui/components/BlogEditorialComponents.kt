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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.preferences.ReaderFontStyle
import com.example.data.preferences.ReaderTextSize
import com.example.ui.theme.BeVietnamProFontFamily
import com.example.ui.theme.LoraFontFamily
import com.example.util.MementoRichText
import com.example.util.RichTextBlock
import java.io.File

@Composable
fun EditorialRichArticleBody(
    rawText: String,
    fontStyle: ReaderFontStyle = ReaderFontStyle.MODERN,
    textSize: ReaderTextSize = ReaderTextSize.MEDIUM,
    modifier: Modifier = Modifier
) {
    val blocks = remember(rawText) { MementoRichText.parseBlocks(rawText) }
    if (blocks.isEmpty()) return

    val bodyFontFamily = when (fontStyle) {
        ReaderFontStyle.MODERN -> BeVietnamProFontFamily
        ReaderFontStyle.EDITORIAL -> LoraFontFamily
    }
    val baseBodyStyle = MaterialTheme.typography.bodyLarge.copy(
        fontFamily = bodyFontFamily,
        fontSize = textSize.bodySp.sp,
        lineHeight = textSize.lineHeightSp.sp,
        letterSpacing = if (fontStyle == ReaderFontStyle.EDITORIAL) 0.1.sp else 0.15.sp
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is RichTextBlock.Heading -> {
                    val headingSp = if (block.level == 1) {
                        (textSize.bodySp + 5).sp
                    } else {
                        (textSize.bodySp + 2).sp
                    }
                    val headingLineSp = if (block.level == 1) {
                        (textSize.lineHeightSp + 4).sp
                    } else {
                        (textSize.lineHeightSp + 1).sp
                    }
                    Text(
                        text = MementoRichText.parseInlineAnnotatedString(block.text),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = LoraFontFamily,
                            fontSize = headingSp,
                            lineHeight = headingLineSp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    )
                }

                is RichTextBlock.Quote -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp, topStart = 4.dp, bottomStart = 4.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Text(
                                text = MementoRichText.parseInlineAnnotatedString(block.text),
                                style = baseBodyStyle.copy(
                                    fontFamily = LoraFontFamily,
                                    fontStyle = FontStyle.Italic
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Start,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }

                is RichTextBlock.Bullet -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = (textSize.lineHeightSp / 2 - 3).dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Text(
                            text = MementoRichText.parseInlineAnnotatedString(block.text),
                            style = baseBodyStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Justify,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is RichTextBlock.Paragraph -> {
                    Text(
                        text = MementoRichText.parseInlineAnnotatedString(block.text),
                        style = baseBodyStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Justify,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun FeedPhotoShowcase(
    photoFiles: List<File>,
    modifier: Modifier = Modifier,
    onPhotoClick: ((Int) -> Unit)? = null
) {
    if (photoFiles.isEmpty()) return
    val shape = RoundedCornerShape(14.dp)

    when (photoFiles.size) {
        1 -> {
            FeedPhotoTile(
                file = photoFiles[0],
                contentDescription = "Ảnh bài viết",
                targetWidthPx = 960,
                targetHeightPx = 540,
                modifier = modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(shape)
                    .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                    .let { base ->
                        if (onPhotoClick != null) base.clickable { onPhotoClick(0) } else base
                    }
            )
        }

        2 -> {
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                photoFiles.take(2).forEachIndexed { idx, file ->
                    FeedPhotoTile(
                        file = file,
                        contentDescription = "Ảnh bài viết ${idx + 1}",
                        targetWidthPx = 540,
                        targetHeightPx = 420,
                        modifier = Modifier
                            .weight(1f)
                            .height(142.dp)
                            .clip(shape)
                            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                            .let { base ->
                                if (onPhotoClick != null) base.clickable { onPhotoClick(idx) } else base
                            }
                    )
                }
            }
        }

        else -> {
            val extraCount = photoFiles.size - 3
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .height(168.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FeedPhotoTile(
                    file = photoFiles[0],
                    contentDescription = "Ảnh bài viết 1",
                    targetWidthPx = 640,
                    targetHeightPx = 520,
                    modifier = Modifier
                        .weight(1.35f)
                        .fillMaxHeight()
                        .clip(shape)
                        .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                        .let { base ->
                            if (onPhotoClick != null) base.clickable { onPhotoClick(0) } else base
                        }
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FeedPhotoTile(
                        file = photoFiles[1],
                        contentDescription = "Ảnh bài viết 2",
                        targetWidthPx = 420,
                        targetHeightPx = 300,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(shape)
                            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                            .let { base ->
                                if (onPhotoClick != null) base.clickable { onPhotoClick(1) } else base
                            }
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(shape)
                            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                            .let { base ->
                                if (onPhotoClick != null) base.clickable { onPhotoClick(2) } else base
                            }
                    ) {
                        FeedPhotoTile(
                            file = photoFiles[2],
                            contentDescription = "Ảnh bài viết 3",
                            targetWidthPx = 420,
                            targetHeightPx = 300,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (extraCount > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.52f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+$extraCount",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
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
private fun FeedPhotoTile(
    file: File,
    contentDescription: String,
    targetWidthPx: Int,
    targetHeightPx: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val request = remember(file.path, targetWidthPx, targetHeightPx, context) {
        ImageRequest.Builder(context)
            .data(file)
            .size(targetWidthPx, targetHeightPx)
            .crossfade(true)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReaderTypographyControlsBar(
    fontStyle: ReaderFontStyle,
    textSize: ReaderTextSize,
    onFontStyleChange: (ReaderFontStyle) -> Unit,
    onTextSizeChange: (ReaderTextSize) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FormatSize,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Tùy chỉnh trang đọc",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ReaderFontStyle.entries.forEach { style ->
                    val selected = fontStyle == style
                    FilterChip(
                        selected = selected,
                        onClick = { onFontStyleChange(style) },
                        label = {
                            Text(
                                text = style.labelVi,
                                fontFamily = if (style == ReaderFontStyle.EDITORIAL) {
                                    LoraFontFamily
                                } else {
                                    BeVietnamProFontFamily
                                },
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("reader_font_${style.name.lowercase()}")
                    )
                }

                ReaderTextSize.entries.forEach { size ->
                    val selected = textSize == size
                    FilterChip(
                        selected = selected,
                        onClick = { onTextSizeChange(size) },
                        label = {
                            Text(
                                text = size.labelVi,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("reader_size_${size.name.lowercase()}")
                    )
                }
            }
        }
    }
}
