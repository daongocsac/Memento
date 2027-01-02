package com.example.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.res.ResourcesCompat
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

interface PhotoStorage {
    suspend fun copyUrisToInternalStorage(uris: List<Uri>): List<String>
    suspend fun copyUrisToInternalStorage(uris: List<Uri>, optimize: Boolean): List<String> =
        copyUrisToInternalStorage(uris)
    suspend fun deleteFiles(paths: List<String>)
}

internal data class EncodedPhotoResult(
    val bytes: ByteArray,
    val widthPx: Int,
    val heightPx: Int,
    val qualityUsed: Int,
    val downscaledToFallback: Boolean
)

class MediaStorageManager(private val context: Context) : PhotoStorage {
    private val photosDir: File
        get() = File(context.filesDir, "event_photos").apply {
            if (!exists()) mkdirs()
        }

    private val watermarkTypeface: Typeface by lazy {
        try {
            val loaded = ResourcesCompat.getFont(context, R.font.lora_bold_italic)
            if (loaded != null) {
                Typeface.create(loaded, Typeface.BOLD_ITALIC)
            } else {
                Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
            }
        } catch (_: Exception) {
            Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
        }
    }

    override suspend fun copyUrisToInternalStorage(uris: List<Uri>): List<String> =
        copyUrisToInternalStorage(uris, optimize = true)

    override suspend fun copyUrisToInternalStorage(
        uris: List<Uri>,
        optimize: Boolean
    ): List<String> = withContext(Dispatchers.IO) {
        uris.mapNotNull { uri -> copySingleUri(uri, optimize) }
    }

    private fun copySingleUri(uri: Uri, optimize: Boolean): String? {
        if (!optimize) {
            return copyRawUri(uri)
        }
        return copyOptimizedWatermarkedJpeg(uri)
    }

    /**
     * Imports a newly picked image strictly read-only from [uri], never modifying or deleting
     * the original file in the user's gallery. Pipeline:
     * 1. Decode with safe inSampleSize (target max edge 1600 px)
     * 2. Apply EXIF orientation (rotate/flip upright)
     * 3. Flatten transparency onto white (if any) for clean JPEG output
     * 4. High-quality progressive downscale to max 1600 px (no upscaling)
     * 5. Draw "Dansary" watermark at bottom-right (navy #000080, bold italic, ~4% width, 3% inset, light outline)
     * 6. Compress JPEG starting at quality 85, stepping down to min 70 while > 400 KB
     * 7. If still > 400 KB and max edge > 1280 px, downscale unwatermarked source to 1280 px,
     *    re-apply watermark at exact proportional size, and re-compress JPEG 85..70
     * 8. Save JPEG once inside internal app storage (never re-processed on article edit)
     */
    private fun copyOptimizedWatermarkedJpeg(uri: Uri): String? {
        val rawMime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
        // Keep animated GIFs raw to preserve animation frames
        if (rawMime.contains("gif")) {
            return copyRawUri(uri)
        }

        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            }
            val srcWidth = bounds.outWidth
            val srcHeight = bounds.outHeight
            if (srcWidth <= 0 || srcHeight <= 0) {
                return copyRawUri(uri)
            }

            val exifOrientation = readExifOrientation(uri)
            val sampleSize = calculateInSampleSize(srcWidth, srcHeight, MAX_PHOTO_DIMENSION_PX)
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            val decoded = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOptions)
            } ?: return copyRawUri(uri)

            var oriented: Bitmap = decoded
            var flattened: Bitmap = decoded
            var primaryScaled: Bitmap = decoded
            try {
                oriented = applyExifOrientation(decoded, exifOrientation)
                flattened = flattenAlphaToWhiteIfNeeded(oriented)
                primaryScaled = downscaleHighQuality(flattened, MAX_PHOTO_DIMENSION_PX)

                val encoded = compressWithWatermarkAndBudget(
                    baseBitmap = primaryScaled,
                    typeface = watermarkTypeface
                )

                val destFile = File(photosDir, "dansary_${UUID.randomUUID()}.jpg")
                destFile.outputStream().use { out ->
                    out.write(encoded.bytes)
                    out.flush()
                }
                if (destFile.exists() && destFile.length() > 0L) {
                    destFile.absolutePath
                } else {
                    destFile.delete()
                    copyRawUri(uri)
                }
            } finally {
                if (primaryScaled !== flattened && primaryScaled !== oriented && primaryScaled !== decoded && !primaryScaled.isRecycled) {
                    primaryScaled.recycle()
                }
                if (flattened !== oriented && flattened !== decoded && !flattened.isRecycled) {
                    flattened.recycle()
                }
                if (oriented !== decoded && !oriented.isRecycled) {
                    oriented.recycle()
                }
                if (!decoded.isRecycled) {
                    decoded.recycle()
                }
            }
        } catch (_: OutOfMemoryError) {
            copyRawUri(uri)
        } catch (_: Exception) {
            copyRawUri(uri)
        }
    }

    private fun copyRawUri(uri: Uri): String? {
        return try {
            val extension = resolveExtension(uri)
            val destFile = File(photosDir, "dansary_${UUID.randomUUID()}.$extension")
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (destFile.exists() && destFile.length() > 0L) destFile.absolutePath else null
        } catch (_: Exception) {
            null
        }
    }

    private fun readExifOrientation(uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    private fun resolveExtension(uri: Uri): String {
        val mime = context.contentResolver.getType(uri)?.lowercase() ?: return "jpg"
        return when {
            mime.contains("png") -> "png"
            mime.contains("webp") -> "webp"
            mime.contains("gif") -> "gif"
            else -> "jpg"
        }
    }

    override suspend fun deleteFiles(paths: List<String>) = withContext(Dispatchers.IO) {
        paths.forEach { path ->
            try {
                val file = File(path)
                if (file.exists() && file.parentFile?.absolutePath == photosDir.absolutePath) {
                    file.delete()
                }
            } catch (_: Exception) {
            }
        }
    }

    suspend fun clearAllPhotos() = withContext(Dispatchers.IO) {
        clearAllPhotosBlocking()
    }

    fun clearAllPhotosBlocking() {
        photosDir.listFiles()?.forEach { it.delete() }
    }

    fun getPhotosDirectory(): File = photosDir

    companion object {
        const val MAX_PHOTO_DIMENSION_PX = 1600
        const val FALLBACK_PHOTO_DIMENSION_PX = 1280
        const val MAX_JPEG_BYTES = 400L * 1024L
        const val INITIAL_JPEG_QUALITY = 85
        const val MIN_JPEG_QUALITY = 70
        const val QUALITY_STEP = 5

        const val WATERMARK_TEXT = "Dansary"
        const val WATERMARK_NAVY_COLOR = 0xFF000080.toInt()
        const val WATERMARK_STROKE_COLOR = 0xE6FFFFFF.toInt()
        const val WATERMARK_MARGIN_FRACTION = 0.03f
        const val WATERMARK_TEXT_SIZE_FRACTION = 0.04f

        internal fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
            var inSampleSize = 1
            // Keep at least 2x headroom before final high-quality progressive downscale
            while ((width / inSampleSize) > maxDim * 2 || (height / inSampleSize) > maxDim * 2) {
                inSampleSize *= 2
            }
            return inSampleSize
        }

        internal fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    matrix.postRotate(90f)
                    matrix.postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    matrix.postRotate(270f)
                    matrix.postScale(-1f, 1f)
                }
                else -> return bitmap
            }
            return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }

        internal fun flattenAlphaToWhiteIfNeeded(bitmap: Bitmap): Bitmap {
            if (!bitmap.hasAlpha()) return bitmap
            val flattened = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(flattened)
            canvas.drawColor(Color.WHITE)
            canvas.drawBitmap(bitmap, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            return flattened
        }

        /**
         * Downscales [bitmap] so its longest edge is at most [maxLongEdge] pixels while preserving
         * exact aspect ratio. Never upscales smaller images. Uses progressive half-step filtering
         * when shrinking by more than 2x to keep fine details crisp and free of aliasing.
         */
        internal fun downscaleHighQuality(bitmap: Bitmap, maxLongEdge: Int): Bitmap {
            val srcW = bitmap.width
            val srcH = bitmap.height
            val currentMax = max(srcW, srcH)
            if (currentMax <= maxLongEdge) return bitmap

            val scale = maxLongEdge.toFloat() / currentMax.toFloat()
            val targetW = (srcW * scale).roundToInt().coerceAtLeast(1)
            val targetH = (srcH * scale).roundToInt().coerceAtLeast(1)

            val filterPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
            var current = bitmap
            while (current.width / 2 >= targetW && current.height / 2 >= targetH) {
                val halfW = (current.width / 2).coerceAtLeast(1)
                val halfH = (current.height / 2).coerceAtLeast(1)
                val step = Bitmap.createBitmap(halfW, halfH, Bitmap.Config.ARGB_8888)
                Canvas(step).drawBitmap(
                    current,
                    android.graphics.Rect(0, 0, current.width, current.height),
                    android.graphics.Rect(0, 0, halfW, halfH),
                    filterPaint
                )
                if (current !== bitmap && !current.isRecycled) {
                    current.recycle()
                }
                current = step
            }

            if (current.width == targetW && current.height == targetH) {
                return current
            }

            val result = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            Canvas(result).drawBitmap(
                current,
                android.graphics.Rect(0, 0, current.width, current.height),
                android.graphics.Rect(0, 0, targetW, targetH),
                filterPaint
            )
            if (current !== bitmap && !current.isRecycled) {
                current.recycle()
            }
            return result
        }

        /**
         * Returns a fresh mutable copy of [source] with the "Dansary" watermark drawn in the
         * bottom-right corner: navy #000080, bold italic, ~4% image width, ~3% margin from
         * edges, and a thin light stroke so it remains crisp over dark backgrounds.
         */
        internal fun renderWatermarkCopy(
            source: Bitmap,
            typeface: Typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
        ): Bitmap {
            val copy = source.copy(Bitmap.Config.ARGB_8888, true)
            drawDansaryWatermark(Canvas(copy), copy.width, copy.height, typeface)
            return copy
        }

        internal fun drawDansaryWatermark(
            canvas: Canvas,
            imageWidth: Int,
            imageHeight: Int,
            typeface: Typeface
        ) {
            if (imageWidth <= 0 || imageHeight <= 0) return

            val textSizePx = (imageWidth * WATERMARK_TEXT_SIZE_FRACTION).coerceAtLeast(12f)
            val marginPx = imageWidth * WATERMARK_MARGIN_FRACTION
            val strokeWidthPx = (textSizePx * 0.14f).coerceAtLeast(1.6f)

            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textSize = textSizePx
                isFakeBoldText = true
                style = Paint.Style.STROKE
                strokeWidth = strokeWidthPx
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                color = WATERMARK_STROKE_COLOR
                textAlign = Paint.Align.RIGHT
            }

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textSize = textSizePx
                isFakeBoldText = true
                style = Paint.Style.FILL
                color = WATERMARK_NAVY_COLOR
                textAlign = Paint.Align.RIGHT
            }

            val metrics = fillPaint.fontMetrics
            // Right edge sits at 3% inset; descender bottom sits safely at 3% inset (inside 16dp rounded arc)
            val x = (imageWidth - marginPx - strokeWidthPx * 0.5f).coerceAtLeast(0f)
            val baselineY = (imageHeight - marginPx - strokeWidthPx * 0.5f - metrics.descent)
                .coerceIn(-metrics.ascent, imageHeight.toFloat())

            canvas.drawText(WATERMARK_TEXT, x, baselineY, strokePaint)
            canvas.drawText(WATERMARK_TEXT, x, baselineY, fillPaint)
        }

        internal fun compressWithWatermarkAndBudget(
            baseBitmap: Bitmap,
            typeface: Typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC),
            maxLongEdgeFallback: Int = FALLBACK_PHOTO_DIMENSION_PX,
            maxBytes: Long = MAX_JPEG_BYTES,
            initialQuality: Int = INITIAL_JPEG_QUALITY,
            minQuality: Int = MIN_JPEG_QUALITY,
            qualityStep: Int = QUALITY_STEP
        ): EncodedPhotoResult {
            val primaryWatermarked = renderWatermarkCopy(baseBitmap, typeface)
            val primaryAttempt = try {
                compressJpegInBudget(primaryWatermarked, maxBytes, initialQuality, minQuality, qualityStep)
            } finally {
                if (!primaryWatermarked.isRecycled) primaryWatermarked.recycle()
            }

            val currentMax = max(baseBitmap.width, baseBitmap.height)
            if (primaryAttempt.first.size.toLong() <= maxBytes || currentMax <= maxLongEdgeFallback) {
                return EncodedPhotoResult(
                    bytes = primaryAttempt.first,
                    widthPx = baseBitmap.width,
                    heightPx = baseBitmap.height,
                    qualityUsed = primaryAttempt.second,
                    downscaledToFallback = false
                )
            }

            // Still over 400 KB at quality 70 -> reduce longest edge to 1280 px, re-watermark cleanly
            val fallbackBase = downscaleHighQuality(baseBitmap, maxLongEdgeFallback)
            val fallbackWatermarked = renderWatermarkCopy(fallbackBase, typeface)
            try {
                val fallbackAttempt = compressJpegInBudget(
                    fallbackWatermarked,
                    maxBytes,
                    initialQuality,
                    minQuality,
                    qualityStep
                )
                return EncodedPhotoResult(
                    bytes = fallbackAttempt.first,
                    widthPx = fallbackBase.width,
                    heightPx = fallbackBase.height,
                    qualityUsed = fallbackAttempt.second,
                    downscaledToFallback = true
                )
            } finally {
                if (!fallbackWatermarked.isRecycled) fallbackWatermarked.recycle()
                if (fallbackBase !== baseBitmap && !fallbackBase.isRecycled) fallbackBase.recycle()
            }
        }

        private fun compressJpegInBudget(
            bitmap: Bitmap,
            maxBytes: Long,
            initialQuality: Int,
            minQuality: Int,
            qualityStep: Int
        ): Pair<ByteArray, Int> {
            val safeStep = qualityStep.coerceAtLeast(1)
            var quality = initialQuality.coerceIn(minQuality, 100)
            var bestBytes = ByteArray(0)
            var usedQuality = quality
            val stream = ByteArrayOutputStream()

            while (true) {
                stream.reset()
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)) {
                    throw IllegalStateException("JPEG compression failed at quality $quality")
                }
                bestBytes = stream.toByteArray()
                usedQuality = quality
                if (bestBytes.size.toLong() <= maxBytes || quality <= minQuality) {
                    break
                }
                quality = (quality - safeStep).coerceAtLeast(minQuality)
            }
            return bestBytes to usedQuality
        }
    }
}
