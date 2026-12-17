package com.example.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

class MediaStorageManager(private val context: Context) : PhotoStorage {
    private val photosDir: File
        get() = File(context.filesDir, "event_photos").apply {
            if (!exists()) mkdirs()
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
        return copyOptimizedOrFallback(uri)
    }

    private fun copyOptimizedOrFallback(uri: Uri): String? {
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

            val sourceSizeBytes = queryUriByteSize(uri)
            val maxEdge = max(srcWidth, srcHeight)
            // Already reasonably compact: copy raw to avoid double re-encoding
            if (maxEdge <= MAX_PHOTO_DIMENSION_PX &&
                sourceSizeBytes != null &&
                sourceSizeBytes in 1L..REENCODE_THRESHOLD_BYTES
            ) {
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

            var transformed: Bitmap = decoded
            try {
                val oriented = applyExifAndScale(decoded, exifOrientation, MAX_PHOTO_DIMENSION_PX)
                transformed = oriented

                val keepPng = rawMime.contains("png") && transformed.hasAlpha()
                val extension = if (keepPng) "png" else "jpg"
                val format = if (keepPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                val quality = if (keepPng) 100 else JPEG_QUALITY

                val destFile = File(photosDir, "memento_${UUID.randomUUID()}.$extension")
                destFile.outputStream().use { out ->
                    if (!transformed.compress(format, quality, out)) {
                        throw IllegalStateException("Bitmap compression failed")
                    }
                }
                if (destFile.exists() && destFile.length() > 0L) {
                    destFile.absolutePath
                } else {
                    destFile.delete()
                    copyRawUri(uri)
                }
            } finally {
                if (transformed !== decoded && !transformed.isRecycled) {
                    transformed.recycle()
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
            val destFile = File(photosDir, "memento_${UUID.randomUUID()}.$extension")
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

    private fun queryUriByteSize(uri: Uri): Long? {
        return try {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                afd.length.takeIf { it > 0L }
            }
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

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        while ((width / inSampleSize) > maxDim * 2 || (height / inSampleSize) > maxDim * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun applyExifAndScale(bitmap: Bitmap, orientation: Int, maxDim: Int): Bitmap {
        val matrix = Matrix()
        var needsMatrix = false

        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> {
                matrix.postRotate(90f)
                needsMatrix = true
            }
            ExifInterface.ORIENTATION_ROTATE_180 -> {
                matrix.postRotate(180f)
                needsMatrix = true
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> {
                matrix.postRotate(270f)
                needsMatrix = true
            }
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> {
                matrix.postScale(-1f, 1f)
                needsMatrix = true
            }
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.postScale(1f, -1f)
                needsMatrix = true
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
                needsMatrix = true
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
                needsMatrix = true
            }
        }

        val currentMax = max(bitmap.width, bitmap.height)
        if (currentMax > maxDim) {
            val scale = maxDim.toFloat() / currentMax.toFloat()
            matrix.postScale(scale, scale)
            needsMatrix = true
        }

        if (!needsMatrix) return bitmap

        return if (currentMax > maxDim && orientation == ExifInterface.ORIENTATION_NORMAL) {
            val scale = maxDim.toFloat() / currentMax.toFloat()
            val targetW = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        } else {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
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
        private const val MAX_PHOTO_DIMENSION_PX = 2048
        private const val REENCODE_THRESHOLD_BYTES = 900_000L
        private const val JPEG_QUALITY = 88
    }
}
