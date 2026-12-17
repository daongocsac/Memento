package com.example.data.storage

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PhotoExportResult(
    val exportedCount: Int,
    val failedCount: Int,
    val messageVi: String
)

data class PhotoFileMetadata(
    val file: File,
    val sizeBytes: Long,
    val widthPx: Int?,
    val heightPx: Int?
)

object PhotoExportHelper {
    private const val GALLERY_ALBUM_NAME = "MEMENTO"

    fun resolveMimeAndExtension(file: File): Pair<String, String> {
        return when (file.extension.lowercase(Locale.US)) {
            "png" -> "image/png" to "png"
            "webp" -> "image/webp" to "webp"
            "gif" -> "image/gif" to "gif"
            else -> "image/jpeg" to "jpg"
        }
    }

    fun buildExportFileName(
        sourceFile: File,
        timestampMillis: Long = System.currentTimeMillis(),
        index: Int? = null
    ): String {
        val (_, ext) = resolveMimeAndExtension(sourceFile)
        val formatter = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        val stamp = formatter.format(Date(timestampMillis))
        val suffix = if (index != null && index > 0) "_$index" else ""
        return "MEMENTO_${stamp}${suffix}.$ext"
    }

    suspend fun inspectPhotoFile(path: String): PhotoFileMetadata? = withContext(Dispatchers.IO) {
        val file = File(path)
        if (!file.exists() || !file.isFile) return@withContext null
        val sizeBytes = file.length()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        try {
            BitmapFactory.decodeFile(file.absolutePath, bounds)
        } catch (_: Exception) {
        }
        PhotoFileMetadata(
            file = file,
            sizeBytes = sizeBytes,
            widthPx = bounds.outWidth.takeIf { it > 0 },
            heightPx = bounds.outHeight.takeIf { it > 0 }
        )
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    suspend fun savePhotosToDeviceGallery(
        context: Context,
        files: List<File>
    ): PhotoExportResult = withContext(Dispatchers.IO) {
        val existing = files.filter { it.exists() && it.isFile }
        if (existing.isEmpty()) {
            return@withContext PhotoExportResult(
                exportedCount = 0,
                failedCount = files.size,
                messageVi = "Không tìm thấy tệp ảnh hợp lệ để lưu."
            )
        }

        val resolver = context.contentResolver
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val baseTime = System.currentTimeMillis()
        var exported = 0
        var failed = 0

        existing.forEachIndexed { idx, file ->
            val (mimeType, _) = resolveMimeAndExtension(file)
            val displayName = buildExportFileName(
                sourceFile = file,
                timestampMillis = baseTime,
                index = if (existing.size > 1) idx + 1 else null
            )
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/$GALLERY_ALBUM_NAME"
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }

            var insertedUri: Uri? = null
            try {
                val uri = resolver.insert(collection, values)
                    ?: throw IllegalStateException("Không tạo được mục MediaStore")
                insertedUri = uri
                resolver.openOutputStream(uri)?.use { out ->
                    file.inputStream().use { input ->
                        input.copyTo(out)
                    }
                } ?: throw IllegalStateException("Không mở được luồng ghi ảnh")

                val publishValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, publishValues, null, null)
                exported++
            } catch (_: Exception) {
                insertedUri?.let { uri ->
                    runCatching { resolver.delete(uri, null, null) }
                }
                failed++
            }
        }

        val message = when {
            exported > 0 && failed == 0 -> if (exported == 1) {
                "Đã lưu ảnh vào Thư viện (Pictures/$GALLERY_ALBUM_NAME)"
            } else {
                "Đã lưu $exported ảnh vào Thư viện (Pictures/$GALLERY_ALBUM_NAME)"
            }
            exported > 0 -> "Đã lưu $exported ảnh ($failed ảnh lỗi) vào Pictures/$GALLERY_ALBUM_NAME"
            else -> "Không thể lưu ảnh vào Thư viện thiết bị."
        }

        PhotoExportResult(
            exportedCount = exported,
            failedCount = failed,
            messageVi = message
        )
    }

    suspend fun copyPhotoToUri(
        context: Context,
        sourceFile: File,
        destinationUri: Uri
    ): Boolean = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || !sourceFile.isFile) return@withContext false
        try {
            context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            } != null
        } catch (_: Exception) {
            false
        }
    }

    suspend fun copyPhotosToTreeUri(
        context: Context,
        files: List<File>,
        treeUri: Uri
    ): PhotoExportResult = withContext(Dispatchers.IO) {
        val existing = files.filter { it.exists() && it.isFile }
        val rootDir = DocumentFile.fromTreeUri(context, treeUri)
        if (rootDir == null || !rootDir.canWrite()) {
            return@withContext PhotoExportResult(
                exportedCount = 0,
                failedCount = existing.size,
                messageVi = "Không có quyền ghi vào thư mục đã chọn."
            )
        }

        val baseTime = System.currentTimeMillis()
        var exported = 0
        var failed = 0

        existing.forEachIndexed { idx, file ->
            val (mimeType, _) = resolveMimeAndExtension(file)
            val displayName = buildExportFileName(
                sourceFile = file,
                timestampMillis = baseTime,
                index = if (existing.size > 1) idx + 1 else null
            )
            val created = rootDir.createFile(mimeType, displayName)
            if (created == null) {
                failed++
                return@forEachIndexed
            }
            val copied = copyPhotoToUri(context, file, created.uri)
            if (copied) {
                exported++
            } else {
                runCatching { created.delete() }
                failed++
            }
        }

        val message = when {
            exported > 0 && failed == 0 -> if (exported == 1) {
                "Đã lưu ảnh vào thư mục đã chọn."
            } else {
                "Đã lưu $exported ảnh vào thư mục đã chọn."
            }
            exported > 0 -> "Đã lưu $exported ảnh ($failed ảnh lỗi)."
            else -> "Không thể lưu ảnh vào thư mục đã chọn."
        }

        PhotoExportResult(
            exportedCount = exported,
            failedCount = failed,
            messageVi = message
        )
    }
}
