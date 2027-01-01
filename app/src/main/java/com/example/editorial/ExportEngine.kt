package com.example.editorial

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Module 6: Export Engine.
 * Exports magazine pages one by one as crisp 4:5 (1080×1350) PNG, JPEG, or a
 * single multi-page PDF directly on device (100% offline, memory-safe).
 */
object ExportEngine {

    private const val EXPORT_CACHE_DIR = "shared_articles"
    private const val GALLERY_ALBUM = "MEMENTO Tap chi"

    fun buildSafeBaseName(title: String, eventId: Long): String {
        val cleaned = title.lowercase()
            .replace(Regex("[^a-z0-9\\s-]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(28)
            .ifBlank { "tap_chi_$eventId" }
        return "memento_${cleaned}_${System.currentTimeMillis()}"
    }

    suspend fun exportPagesToCacheImages(
        context: Context,
        article: AnalyzedArticle,
        pages: List<MagazinePageSpec>,
        style: EditorialStylePreset,
        palette: EditorialPalette,
        fontPair: EditorialFontPair,
        format: ExportImageFormat,
        singlePageIndex: Int? = null,
        selectedPageIndices: List<Int>? = null,
        pageFormat: EditorialPageFormat = EditorialPageFormat.A4_PRINT,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): EditorialExportResult = withContext(Dispatchers.IO) {
        val targetPages = when {
            selectedPageIndices != null -> selectedPageIndices.distinct().sorted().mapNotNull { pages.getOrNull(it) }
            singlePageIndex != null && singlePageIndex in pages.indices -> listOf(pages[singlePageIndex])
            else -> pages
        }
        val fonts = BundledEditorialFonts(context)
        val outDir = getCleanCacheDir(context)
        val baseName = buildSafeBaseName(article.title, article.eventId)
        val files = mutableListOf<File>()
        var failed = 0

        try {
            targetPages.forEachIndexed { idx, page ->
                onProgress(idx + 1, targetPages.size)
                var bmp: Bitmap? = null
                try {
                    bmp = EditorialRenderer.renderPage(article, page, pages.size, style, palette, fontPair, fonts, pageFormat)
                    val outFile = File(outDir, "${baseName}_p${page.pageNumber}.${format.extension}")
                    val compressFmt = if (format == ExportImageFormat.PNG) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                    val quality = if (format == ExportImageFormat.PNG) 96 else 92
                    FileOutputStream(outFile).use { stream ->
                        bmp.compress(compressFmt, quality, stream)
                    }
                    files.add(outFile)
                } catch (_: OutOfMemoryError) {
                    failed++
                } catch (_: Exception) {
                    failed++
                } finally {
                    bmp?.recycle()
                }
            }
        } catch (_: OutOfMemoryError) {
            return@withContext EditorialExportResult(files.size, targetPages.size - files.size, "Bộ nhớ máy không đủ để xuất tất cả trang.")
        }

        val msg = when {
            files.isNotEmpty() && failed == 0 -> "Đã xuất ${files.size} trang ${format.extension.uppercase()} (${pageFormat.shortLabelVi})!"
            files.isNotEmpty() -> "Đã xuất ${files.size} trang ($failed trang lỗi)."
            else -> "Không thể xuất ảnh tạp chí. Hãy thử giảm số lượng trang hoặc giải phóng bộ nhớ."
        }
        EditorialExportResult(files.size, failed, msg, files)
    }

    suspend fun saveImagesToGallery(
        context: Context,
        files: List<File>,
        format: ExportImageFormat
    ): EditorialExportResult = withContext(Dispatchers.IO) {
        if (files.isEmpty()) {
            return@withContext EditorialExportResult(0, 0, "Không có ảnh để lưu.")
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return@withContext EditorialExportResult(0, files.size, "Trên Android 9 trở xuống, hãy chọn nút Chia sẻ để lưu ảnh.")
        }
        val resolver = context.contentResolver
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        var saved = 0
        var failed = 0

        files.forEach { file ->
            var uri: Uri? = null
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
                    put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$GALLERY_ALBUM")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                uri = resolver.insert(collection, values) ?: throw IllegalStateException()
                resolver.openOutputStream(uri)?.use { out ->
                    file.inputStream().use { it.copyTo(out) }
                } ?: throw IllegalStateException()
                resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
                saved++
            } catch (_: Exception) {
                uri?.let { runCatching { resolver.delete(it, null, null) } }
                failed++
            }
        }
        EditorialExportResult(
            successCount = saved,
            failedCount = failed,
            messageVi = if (saved > 0) "Đã lưu $saved ảnh vào Thư viện (Pictures/$GALLERY_ALBUM)" else "Không thể lưu ảnh vào Thư viện."
        )
    }

    suspend fun exportPdfToFile(
        context: Context,
        article: AnalyzedArticle,
        pages: List<MagazinePageSpec>,
        style: EditorialStylePreset,
        palette: EditorialPalette,
        fontPair: EditorialFontPair,
        destinationFile: File? = null,
        selectedPageIndices: List<Int>? = null,
        pageFormat: EditorialPageFormat = EditorialPageFormat.A4_PRINT,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): EditorialExportResult = withContext(Dispatchers.IO) {
        val targetPages = if (selectedPageIndices != null) {
            selectedPageIndices.distinct().sorted().mapNotNull { pages.getOrNull(it) }
        } else {
            pages
        }
        if (targetPages.isEmpty()) {
            return@withContext EditorialExportResult(0, 0, "Chưa chọn trang nào để xuất PDF.")
        }
        val fonts = BundledEditorialFonts(context)
        val outDir = getCleanCacheDir(context)
        val outFile = destinationFile ?: File(outDir, "${buildSafeBaseName(article.title, article.eventId)}.pdf")
        val document = PdfDocument()
        var rendered = 0

        try {
            targetPages.forEachIndexed { idx, page ->
                onProgress(idx + 1, targetPages.size)
                val info = PdfDocument.PageInfo.Builder(
                    pageFormat.widthPx,
                    pageFormat.heightPx,
                    idx + 1
                ).create()
                val pdfPage = document.startPage(info)
                var bmp: Bitmap? = null
                try {
                    bmp = EditorialRenderer.renderPage(article, page, pages.size, style, palette, fontPair, fonts, pageFormat)
                    pdfPage.canvas.drawBitmap(bmp, 0f, 0f, null)
                    rendered++
                } finally {
                    bmp?.recycle()
                    document.finishPage(pdfPage)
                }
            }
            outFile.parentFile?.mkdirs()
            FileOutputStream(outFile).use { stream ->
                document.writeTo(stream)
            }
        } catch (_: OutOfMemoryError) {
            return@withContext EditorialExportResult(rendered, targetPages.size - rendered, "Bộ nhớ không đủ để xuất tệp PDF.")
        } catch (_: Exception) {
            return@withContext EditorialExportResult(0, targetPages.size, "Không thể tạo tệp PDF. Hãy thử lại.")
        } finally {
            document.close()
        }

        EditorialExportResult(
            successCount = rendered,
            failedCount = 0,
            messageVi = "Đã xuất ấn phẩm PDF gồm $rendered trang (khổ ${pageFormat.shortLabelVi})!",
            exportedFiles = listOf(outFile)
        )
    }

    suspend fun copyFileToUri(context: Context, source: File, destUri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                source.inputStream().use { it.copyTo(out) }
            } != null
        } catch (_: Exception) {
            false
        }
    }

    fun shareExportedFiles(
        context: Context,
        files: List<File>,
        mimeType: String,
        title: String,
        onSuppressNextAutoLock: () -> Unit
    ): Boolean {
        if (files.isEmpty()) return false
        val authority = "${context.packageName}.fileprovider"
        val uris = ArrayList<Uri>(files.size)
        files.forEach { file ->
            runCatching { FileProvider.getUriForFile(context, authority, file) }
                .getOrNull()?.let { uris.add(it) }
        }
        if (uris.isEmpty()) return false

        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uris.first())
                putExtra(Intent.EXTRA_SUBJECT, title)
                clipData = ClipData.newUri(context.contentResolver, title, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                putExtra(Intent.EXTRA_SUBJECT, title)
                val clip = ClipData.newUri(context.contentResolver, title, uris.first())
                for (i in 1 until uris.size) clip.addItem(ClipData.Item(uris[i]))
                clipData = clip
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        onSuppressNextAutoLock()
        return try {
            context.startActivity(Intent.createChooser(intent, "Chia sẻ ấn phẩm tạp chí"))
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    private fun getCleanCacheDir(context: Context): File {
        val dir = File(context.cacheDir, EXPORT_CACHE_DIR).apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        dir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
        return dir
    }
}
