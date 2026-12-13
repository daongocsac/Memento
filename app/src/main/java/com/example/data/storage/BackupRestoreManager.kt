package com.example.data.storage

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.MementoDatabase
import com.example.data.preferences.BackupHistoryStatus
import com.example.data.preferences.MementoPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FilterOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Arrays
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class BackupProgressStep(val messageVi: String) {
    CREATING_SNAPSHOT("Đang tạo bản chụp cơ sở dữ liệu nhất quán..."),
    COLLECTING_DATA("Đang thu thập ảnh đính kèm và danh mục..."),
    PACKAGING_ARCHIVE("Đang đóng gói bản sao lưu và mã kiểm tra..."),
    ENCRYPTING_AND_UPLOADING("Đang mã hóa AES-256-GCM và lưu lên Google Drive...")
}

enum class RestoreProgressStep(val messageVi: String) {
    DECRYPTING("Đang giải mã và xác thực chữ ký AES-256-GCM..."),
    VERIFYING_ARCHIVE("Đang giải nén và kiểm tra toàn vẹn dữ liệu..."),
    VALIDATING_MANIFEST("Đang kiểm tra thông tin phiên bản và manifest..."),
    VALIDATING_DATABASE("Đang kiểm tra cơ sở dữ liệu SQLite..."),
    VERIFYING_ATTACHMENTS("Đang kiểm tra toàn bộ ảnh đính kèm..."),
    CREATING_SAFETY_BACKUP("Đang tạo bản dự phòng an toàn trước khi thay thế..."),
    REPLACING_DATA("Đang khôi phục cơ sở dữ liệu và ảnh..."),
    REOPENING_DATABASE("Đang mở lại cơ sở dữ liệu và kiểm tra kết quả...")
}

data class BackupSummary(
    val eventCount: Int,
    val categoryCount: Int,
    val photoCount: Int,
    val fileName: String? = null,
    val encryptedSizeBytes: Long = 0L
)

data class BackupFileInspection(
    val sourceUri: Uri,
    val fileName: String,
    val fileSizeBytes: Long?,
    val formatVersion: Int,
    val kdfIterations: Int
)

data class RestorePreviewSummary(
    val fileName: String,
    val fileSizeBytes: Long?,
    val backupCreatedAt: Long,
    val archiveVersion: Int,
    val dbSchemaVersion: Int,
    val eventCount: Int,
    val categoryCount: Int,
    val photoCount: Int
)

data class PreparedRestore(
    val stagingDir: File,
    val stagedDbFile: File,
    val stagedPhotosDir: File,
    val verifiedPhotoNames: Set<String>,
    val summary: RestorePreviewSummary
)

object BackupArchiveNaming {
    const val MIME_TYPE_BACKUP = "application/vnd.memento.backup"
    val RESTORE_MIME_TYPES = arrayOf(
        MIME_TYPE_BACKUP,
        "application/octet-stream",
        "*/*"
    )
    const val SUGGESTED_DRIVE_FOLDER = "MEMENTO Backups"

    fun suggestBackupFileName(timestampMillis: Long = System.currentTimeMillis()): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US)
        return "MEMENTO_${formatter.format(Date(timestampMillis))}.memento"
    }

    fun formatFileSizeVi(bytes: Long?): String {
        if (bytes == null || bytes < 0L) return "Không rõ dung lượng"
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale("vi", "VN"), "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale("vi", "VN"), "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }

    fun resolveSafeZipEntryFile(destDir: File, entryName: String): File {
        val target = File(destDir, entryName)
        val destCanonical = destDir.canonicalPath
        val targetCanonical = target.canonicalPath
        if (targetCanonical != destCanonical && !targetCanonical.startsWith(destCanonical + File.separator)) {
            throw SecurityException("Đường dẫn tệp nén không hợp lệ: $entryName")
        }
        return target
    }
}

private class CountingOutputStream(out: OutputStream) : FilterOutputStream(out) {
    var bytesWritten: Long = 0L
        private set

    override fun write(b: Int) {
        out.write(b)
        bytesWritten++
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        out.write(b, off, len)
        bytesWritten += len
    }
}

class BackupRestoreManager(
    private val context: Context,
    private val databaseProvider: () -> MementoDatabase,
    private val mediaStorageManager: MediaStorageManager,
    private val preferences: MementoPreferences,
    private val onDatabaseReplaced: suspend () -> Unit
) {
    companion object {
        private const val ARCHIVE_FORMAT_ID = "MEMENTO_ARCHIVE"
        private const val ARCHIVE_VERSION = 2
        private const val ENTRY_MANIFEST = "manifest.json"
        private const val ENTRY_DATABASE = "database/${MementoDatabase.DATABASE_NAME}"
        private const val ENTRY_CATEGORIES = "metadata/categories.json"
        private const val ENTRY_ATTACHMENTS = "metadata/attachments.json"
        private const val PHOTOS_FOLDER = "photos"
    }

    suspend fun exportEncryptedBackup(
        destUri: Uri,
        password: CharArray,
        onProgress: (BackupProgressStep) -> Unit = {}
    ): Result<BackupSummary> = withContext(Dispatchers.IO) {
        val stagingDir = File(context.cacheDir, "backup_staging_${UUID.randomUUID()}").apply {
            mkdirs()
        }
        val resolvedFileName = queryDisplayName(destUri) ?: BackupArchiveNaming.suggestBackupFileName()
        try {
            if (password.size < 6) {
                throw IllegalArgumentException("Mật khẩu sao lưu phải có ít nhất 6 ký tự.")
            }

            onProgress(BackupProgressStep.CREATING_SNAPSHOT)
            val stagedDbFile = File(stagingDir, MementoDatabase.DATABASE_NAME)
            MementoDatabase.createConsistentSnapshot(context, stagedDbFile)
            val (snapshotEventCount, snapshotCategoryCount) =
                MementoDatabase.validateSqliteDatabaseFile(stagedDbFile)

            onProgress(BackupProgressStep.COLLECTING_DATA)
            val db = databaseProvider()
            val categories = db.categoryDao().getAllCategoriesOnce()
            val events = db.eventDao().getAllEventsOnce()

            val categoriesJsonBytes = buildCategoriesJson(categories).toByteArray(Charsets.UTF_8)
            val attachmentsMetaJson = JSONArray()
            val uniquePhotos = linkedMapOf<String, PhotoArchiveMeta>()

            events.forEach { event ->
                event.attachments.forEach { path ->
                    val file = File(path)
                    if (!file.exists() || !file.isFile) {
                        attachmentsMetaJson.put(
                            JSONObject().apply {
                                put("eventId", event.id)
                                put("fileName", file.name)
                                put("present", false)
                            }
                        )
                    } else {
                        val meta = uniquePhotos.getOrPut(file.name) {
                            val sha = file.inputStream().use { MementoCrypto.sha256Hex(it) }
                            PhotoArchiveMeta(
                                fileName = file.name,
                                sourceFile = file,
                                entryPath = "$PHOTOS_FOLDER/${file.name}",
                                sha256 = sha,
                                sizeBytes = file.length()
                            )
                        }
                        attachmentsMetaJson.put(
                            JSONObject().apply {
                                put("eventId", event.id)
                                put("fileName", meta.fileName)
                                put("entryPath", meta.entryPath)
                                put("sha256", meta.sha256)
                                put("sizeBytes", meta.sizeBytes)
                                put("present", true)
                            }
                        )
                    }
                }
            }

            val attachmentsJsonBytes = JSONObject().apply {
                put("count", attachmentsMetaJson.length())
                put("items", attachmentsMetaJson)
            }.toString(2).toByteArray(Charsets.UTF_8)

            val dbSha256 = stagedDbFile.inputStream().use { MementoCrypto.sha256Hex(it) }
            val categoriesSha256 = MementoCrypto.sha256Hex(categoriesJsonBytes)
            val attachmentsSha256 = MementoCrypto.sha256Hex(attachmentsJsonBytes)
            val now = System.currentTimeMillis()

            val manifestJson = JSONObject().apply {
                put("archiveFormat", ARCHIVE_FORMAT_ID)
                put("archiveVersion", ARCHIVE_VERSION)
                put("app", "MEMENTO")
                put("dbSchemaVersion", MementoDatabase.SCHEMA_VERSION)
                put("createdAt", now)
                put("eventCount", snapshotEventCount)
                put("categoryCount", snapshotCategoryCount)
                put("attachmentCount", uniquePhotos.size)
                put("databaseEntry", ENTRY_DATABASE)
                put("databaseSha256", dbSha256)
                put("databaseSizeBytes", stagedDbFile.length())
                put("categoriesEntry", ENTRY_CATEGORIES)
                put("categoriesSha256", categoriesSha256)
                put("attachmentsEntry", ENTRY_ATTACHMENTS)
                put("attachmentsSha256", attachmentsSha256)
                val photosArray = JSONArray()
                uniquePhotos.values.forEach { photo ->
                    photosArray.put(
                        JSONObject().apply {
                            put("fileName", photo.fileName)
                            put("entryPath", photo.entryPath)
                            put("sha256", photo.sha256)
                            put("sizeBytes", photo.sizeBytes)
                        }
                    )
                }
                put("photos", photosArray)
            }.toString(2).toByteArray(Charsets.UTF_8)

            onProgress(BackupProgressStep.PACKAGING_ARCHIVE)
            val payloadZip = File(stagingDir, "payload.zip")
            payloadZip.outputStream().use { zipOut ->
                ZipOutputStream(zipOut).use { zip ->
                    writeBytesToZip(zip, ENTRY_MANIFEST, manifestJson)
                    writeFileToZip(zip, ENTRY_DATABASE, stagedDbFile)
                    writeBytesToZip(zip, ENTRY_CATEGORIES, categoriesJsonBytes)
                    writeBytesToZip(zip, ENTRY_ATTACHMENTS, attachmentsJsonBytes)
                    uniquePhotos.values.forEach { photo ->
                        writeFileToZip(zip, photo.entryPath, photo.sourceFile)
                    }
                }
            }

            onProgress(BackupProgressStep.ENCRYPTING_AND_UPLOADING)
            var encryptedBytesWritten = 0L
            context.contentResolver.openOutputStream(destUri, "wt")?.use { rawOut ->
                val countingOut = CountingOutputStream(rawOut)
                payloadZip.inputStream().use { plainIn ->
                    MementoCrypto.encryptStream(
                        plaintextInput = plainIn,
                        encryptedOutput = countingOut,
                        password = password
                    )
                }
                encryptedBytesWritten = countingOut.bytesWritten
            } ?: throw IllegalStateException("Không thể mở luồng ghi tệp tại vị trí đã chọn.")

            val finalSize = queryFileSize(destUri) ?: encryptedBytesWritten
            val summary = BackupSummary(
                eventCount = events.size,
                categoryCount = categories.size,
                photoCount = uniquePhotos.size,
                fileName = resolvedFileName,
                encryptedSizeBytes = finalSize
            )
            preferences.recordBackupHistory(
                timestamp = now,
                fileName = resolvedFileName,
                fileSizeBytes = finalSize,
                status = BackupHistoryStatus.SUCCESS,
                message = "${summary.eventCount} sự kiện • ${summary.categoryCount} danh mục • ${summary.photoCount} ảnh"
            )
            Result.success(summary)
        } catch (e: Exception) {
            preferences.recordBackupHistory(
                timestamp = System.currentTimeMillis(),
                fileName = resolvedFileName,
                fileSizeBytes = null,
                status = BackupHistoryStatus.FAILURE,
                message = e.localizedMessage ?: "Sao lưu thất bại"
            )
            Result.failure(e)
        } finally {
            Arrays.fill(password, '\u0000')
            stagingDir.deleteRecursively()
        }
    }

    suspend fun inspectBackupFile(sourceUri: Uri): Result<BackupFileInspection> = withContext(Dispatchers.IO) {
        try {
            val fileName = queryDisplayName(sourceUri) ?: "ban_sao_luu.memento"
            val fileSize = queryFileSize(sourceUri)
            val header = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                MementoCrypto.parseHeader(input)
            } ?: throw IllegalStateException("Không thể đọc tệp sao lưu đã chọn.")

            Result.success(
                BackupFileInspection(
                    sourceUri = sourceUri,
                    fileName = fileName,
                    fileSizeBytes = fileSize,
                    formatVersion = header.formatVersion,
                    kdfIterations = header.kdfIterations
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun decryptAndPrepareRestore(
        inspection: BackupFileInspection,
        password: CharArray,
        onProgress: (RestoreProgressStep) -> Unit = {}
    ): Result<PreparedRestore> = withContext(Dispatchers.IO) {
        val stagingDir = File(context.cacheDir, "restore_staging_${UUID.randomUUID()}").apply {
            mkdirs()
        }
        try {
            if (password.isEmpty()) {
                throw IllegalArgumentException("Vui lòng nhập mật khẩu sao lưu.")
            }

            onProgress(RestoreProgressStep.DECRYPTING)
            val payloadZip = File(stagingDir, "payload.zip")
            context.contentResolver.openInputStream(inspection.sourceUri)?.use { encryptedIn ->
                payloadZip.outputStream().use { plainOut ->
                    MementoCrypto.decryptStream(encryptedIn, plainOut, password)
                }
            } ?: throw IllegalStateException("Không thể mở tệp sao lưu để giải mã.")

            onProgress(RestoreProgressStep.VERIFYING_ARCHIVE)
            val extractedDir = File(stagingDir, "extracted").apply { mkdirs() }
            unzipSafely(payloadZip, extractedDir)
            payloadZip.delete()

            onProgress(RestoreProgressStep.VALIDATING_MANIFEST)
            val manifestFile = File(extractedDir, ENTRY_MANIFEST)
            if (!manifestFile.exists()) {
                throw MementoBackupFormatException("Thiếu tệp manifest.json trong bản sao lưu.")
            }
            val manifest = JSONObject(manifestFile.readText(Charsets.UTF_8))
            if (manifest.optString("archiveFormat") != ARCHIVE_FORMAT_ID) {
                throw MementoBackupFormatException("Cấu trúc lưu trữ không phải của MEMENTO.")
            }
            val archiveVersion = manifest.optInt("archiveVersion", -1)
            if (archiveVersion != ARCHIVE_VERSION) {
                throw MementoBackupFormatException(
                    "Phiên bản gói sao lưu ($archiveVersion) không tương thích."
                )
            }
            val schemaVersion = manifest.optInt("dbSchemaVersion", -1)
            if (schemaVersion !in 1..MementoDatabase.SCHEMA_VERSION) {
                throw MementoBackupFormatException(
                    "Phiên bản lược đồ dữ liệu ($schemaVersion) mới hơn ứng dụng hiện tại."
                )
            }

            val stagedDbFile = BackupArchiveNaming.resolveSafeZipEntryFile(
                extractedDir,
                manifest.optString("databaseEntry", ENTRY_DATABASE)
            )
            val categoriesMetaFile = BackupArchiveNaming.resolveSafeZipEntryFile(
                extractedDir,
                manifest.optString("categoriesEntry", ENTRY_CATEGORIES)
            )
            val attachmentsMetaFile = BackupArchiveNaming.resolveSafeZipEntryFile(
                extractedDir,
                manifest.optString("attachmentsEntry", ENTRY_ATTACHMENTS)
            )

            if (!stagedDbFile.exists() || !categoriesMetaFile.exists() || !attachmentsMetaFile.exists()) {
                throw MementoBackupFormatException("Bản sao lưu thiếu tệp dữ liệu hoặc siêu dữ liệu bắt buộc.")
            }

            verifySha256(stagedDbFile, manifest.optString("databaseSha256"), "cơ sở dữ liệu SQLite")
            verifySha256(categoriesMetaFile, manifest.optString("categoriesSha256"), "siêu dữ liệu danh mục")
            verifySha256(attachmentsMetaFile, manifest.optString("attachmentsSha256"), "siêu dữ liệu ảnh đính kèm")

            val stagedPhotosDir = File(extractedDir, PHOTOS_FOLDER).apply { mkdirs() }
            val manifestPhotos = manifest.optJSONArray("photos") ?: JSONArray()
            val verifiedPhotoNames = mutableSetOf<String>()
            for (i in 0 until manifestPhotos.length()) {
                val p = manifestPhotos.getJSONObject(i)
                val fileName = p.getString("fileName")
                val entryPath = p.optString("entryPath", "$PHOTOS_FOLDER/$fileName")
                val expectedSha = p.getString("sha256")
                val photoFile = BackupArchiveNaming.resolveSafeZipEntryFile(extractedDir, entryPath)
                if (!photoFile.exists() || !photoFile.isFile) {
                    throw IllegalStateException("Thiếu ảnh đính kèm \"$fileName\" trong bản sao lưu.")
                }
                verifySha256(photoFile, expectedSha, "ảnh $fileName")
                verifiedPhotoNames.add(fileName)
            }

            onProgress(RestoreProgressStep.VALIDATING_DATABASE)
            val (dbEventCount, dbCategoryCount) = MementoDatabase.validateSqliteDatabaseFile(stagedDbFile)
            val expectedEvents = manifest.optInt("eventCount", -1)
            val expectedCategories = manifest.optInt("categoryCount", -1)
            if (dbEventCount != expectedEvents || dbCategoryCount != expectedCategories) {
                throw IllegalStateException(
                    "Số lượng bản ghi trong cơ sở dữ liệu ($dbEventCount sự kiện, $dbCategoryCount danh mục) không khớp manifest."
                )
            }

            onProgress(RestoreProgressStep.VERIFYING_ATTACHMENTS)
            val missingDeclaredNames = extractMissingPhotoNames(attachmentsMetaFile)
            verifyDatabaseAttachmentsPresent(
                stagedDbFile = stagedDbFile,
                stagedPhotosDir = stagedPhotosDir,
                verifiedPhotoNames = verifiedPhotoNames,
                toleratedMissingNames = missingDeclaredNames
            )

            val summary = RestorePreviewSummary(
                fileName = inspection.fileName,
                fileSizeBytes = inspection.fileSizeBytes,
                backupCreatedAt = manifest.optLong("createdAt", System.currentTimeMillis()),
                archiveVersion = archiveVersion,
                dbSchemaVersion = schemaVersion,
                eventCount = dbEventCount,
                categoryCount = dbCategoryCount,
                photoCount = manifestPhotos.length()
            )
            Result.success(
                PreparedRestore(
                    stagingDir = stagingDir,
                    stagedDbFile = stagedDbFile,
                    stagedPhotosDir = stagedPhotosDir,
                    verifiedPhotoNames = verifiedPhotoNames,
                    summary = summary
                )
            )
        } catch (e: Exception) {
            stagingDir.deleteRecursively()
            Result.failure(e)
        } finally {
            Arrays.fill(password, '\u0000')
        }
    }

    suspend fun commitPreparedRestore(
        prepared: PreparedRestore,
        onProgress: (RestoreProgressStep) -> Unit = {}
    ): Result<BackupSummary> = withContext(Dispatchers.IO) {
        val safetyDir = File(context.cacheDir, "restore_safety_${UUID.randomUUID()}").apply {
            mkdirs()
        }
        val safetyDbFile = File(safetyDir, MementoDatabase.DATABASE_NAME)
        val safetyPhotosDir = File(safetyDir, "event_photos").apply { mkdirs() }
        val liveDbFile = context.getDatabasePath(MementoDatabase.DATABASE_NAME)
        val livePhotosDir = mediaStorageManager.getPhotosDirectory()
        var hadExistingDb = false

        try {
            onProgress(RestoreProgressStep.CREATING_SAFETY_BACKUP)
            if (liveDbFile.exists() && liveDbFile.length() > 0L) {
                MementoDatabase.createConsistentSnapshot(context, safetyDbFile)
                hadExistingDb = true
            }
            livePhotosDir.listFiles()?.forEach { photo ->
                if (photo.isFile) {
                    photo.copyTo(File(safetyPhotosDir, photo.name), overwrite = true)
                }
            }

            onProgress(RestoreProgressStep.REPLACING_DATA)
            MementoDatabase.closeInstance()
            deleteDatabaseFiles(liveDbFile)
            liveDbFile.parentFile?.mkdirs()
            prepared.stagedDbFile.copyTo(liveDbFile, overwrite = true)

            mediaStorageManager.clearAllPhotos()
            prepared.stagedPhotosDir.listFiles()?.forEach { photo ->
                if (photo.isFile) {
                    photo.copyTo(File(livePhotosDir, photo.name), overwrite = true)
                }
            }

            remapAttachmentPathsInRestoredDb(liveDbFile, livePhotosDir)

            onProgress(RestoreProgressStep.REOPENING_DATABASE)
            val reopened = MementoDatabase.reopen(context)
            val verifiedEvents = reopened.eventDao().getAllEventsOnce()
            val verifiedCategories = reopened.categoryDao().getAllCategoriesOnce()

            if (verifiedEvents.size != prepared.summary.eventCount ||
                verifiedCategories.size != prepared.summary.categoryCount
            ) {
                throw IllegalStateException("Kiểm tra sau phục hồi thất bại: dữ liệu không khớp bản xem trước.")
            }

            prepared.verifiedPhotoNames.forEach { fileName ->
                val f = File(livePhotosDir, fileName)
                if (!f.exists() || !f.isFile) {
                    throw IllegalStateException("Ảnh đính kèm \"$fileName\" không tồn tại sau khi phục hồi.")
                }
            }

            onDatabaseReplaced()

            Result.success(
                BackupSummary(
                    eventCount = verifiedEvents.size,
                    categoryCount = verifiedCategories.size,
                    photoCount = prepared.summary.photoCount,
                    fileName = prepared.summary.fileName,
                    encryptedSizeBytes = prepared.summary.fileSizeBytes ?: 0L
                )
            )
        } catch (e: Exception) {
            // Rollback safely to preserve existing user data
            try {
                MementoDatabase.closeInstance()
                deleteDatabaseFiles(liveDbFile)
                if (hadExistingDb && safetyDbFile.exists()) {
                    safetyDbFile.copyTo(liveDbFile, overwrite = true)
                }
                mediaStorageManager.clearAllPhotos()
                safetyPhotosDir.listFiles()?.forEach { photo ->
                    if (photo.isFile) {
                        photo.copyTo(File(livePhotosDir, photo.name), overwrite = true)
                    }
                }
                MementoDatabase.reopen(context)
                onDatabaseReplaced()
            } catch (_: Exception) {
            }
            Result.failure(e)
        } finally {
            safetyDir.deleteRecursively()
            prepared.stagingDir.deleteRecursively()
        }
    }

    fun discardPreparedRestore(prepared: PreparedRestore?) {
        prepared?.stagingDir?.deleteRecursively()
    }

    private fun buildCategoriesJson(categories: List<com.example.data.local.CategoryEntity>): String {
        val arr = JSONArray()
        categories.forEach { cat ->
            arr.put(
                JSONObject().apply {
                    put("id", cat.id)
                    put("name", cat.name)
                    put("icon", cat.icon)
                    put("color", cat.color)
                    put("isDefault", cat.isDefault)
                    put("createdAt", cat.createdAt)
                }
            )
        }
        return JSONObject().apply {
            put("count", categories.size)
            put("items", arr)
        }.toString(2)
    }

    private fun writeBytesToZip(zip: ZipOutputStream, entryName: String, data: ByteArray) {
        zip.putNextEntry(ZipEntry(entryName))
        zip.write(data)
        zip.closeEntry()
    }

    private fun writeFileToZip(zip: ZipOutputStream, entryName: String, file: File) {
        zip.putNextEntry(ZipEntry(entryName))
        file.inputStream().use { it.copyTo(zip) }
        zip.closeEntry()
    }

    private fun unzipSafely(zipFile: File, destDir: File) {
        zipFile.inputStream().use { inStream ->
            ZipInputStream(inStream).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val resolved = BackupArchiveNaming.resolveSafeZipEntryFile(destDir, entry.name)
                    if (entry.isDirectory) {
                        resolved.mkdirs()
                    } else {
                        resolved.parentFile?.mkdirs()
                        resolved.outputStream().use { out -> zip.copyTo(out) }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
    }

    private fun verifySha256(file: File, expectedHex: String, label: String) {
        if (expectedHex.isBlank()) {
            throw MementoBackupFormatException("Thiếu mã kiểm tra SHA-256 cho $label.")
        }
        val actualHex = file.inputStream().use { MementoCrypto.sha256Hex(it) }
        if (!actualHex.equals(expectedHex, ignoreCase = true)) {
            throw IllegalStateException("Kiểm tra toàn vẹn SHA-256 thất bại cho $label.")
        }
    }

    private fun extractMissingPhotoNames(attachmentsMetaFile: File): Set<String> {
        val metaObj = JSONObject(attachmentsMetaFile.readText(Charsets.UTF_8))
        val items = metaObj.optJSONArray("items") ?: return emptySet()
        return buildSet {
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                if (!item.optBoolean("present", true)) {
                    val name = item.optString("fileName")
                    if (name.isNotBlank()) add(name)
                }
            }
        }
    }

    private fun verifyDatabaseAttachmentsPresent(
        stagedDbFile: File,
        stagedPhotosDir: File,
        verifiedPhotoNames: Set<String>,
        toleratedMissingNames: Set<String>
    ) {
        val db = SQLiteDatabase.openDatabase(
            stagedDbFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY
        )
        db.use { sqlite ->
            sqlite.rawQuery("SELECT attachments FROM events", null).use { cursor ->
                while (cursor.moveToNext()) {
                    val rawJson = cursor.getString(0) ?: continue
                    if (rawJson.isBlank()) continue
                    val arr = JSONArray(rawJson)
                    for (i in 0 until arr.length()) {
                        val path = arr.optString(i)
                        if (path.isBlank()) continue
                        val fileName = File(path).name
                        if (fileName in toleratedMissingNames && fileName !in verifiedPhotoNames) {
                            continue
                        }
                        val file = File(stagedPhotosDir, fileName)
                        if (!file.exists() || !file.isFile || fileName !in verifiedPhotoNames) {
                            throw IllegalStateException(
                                "Ảnh đính kèm \"$fileName\" được tham chiếu trong dữ liệu nhưng không tồn tại hoặc chưa được xác thực."
                            )
                        }
                    }
                }
            }
        }
    }

    private fun remapAttachmentPathsInRestoredDb(liveDbFile: File, livePhotosDir: File) {
        val db = SQLiteDatabase.openDatabase(
            liveDbFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READWRITE
        )
        db.use { sqlite ->
            sqlite.beginTransaction()
            try {
                val updates = mutableListOf<Pair<Long, String>>()
                sqlite.rawQuery("SELECT id, attachments FROM events", null).use { cursor ->
                    while (cursor.moveToNext()) {
                        val eventId = cursor.getLong(0)
                        val rawJson = cursor.getString(1) ?: "[]"
                        val arr = if (rawJson.isBlank()) JSONArray() else JSONArray(rawJson)
                        val remapped = JSONArray()
                        for (i in 0 until arr.length()) {
                            val oldPath = arr.optString(i)
                            if (oldPath.isNotBlank()) {
                                val fileName = File(oldPath).name
                                remapped.put(File(livePhotosDir, fileName).absolutePath)
                            }
                        }
                        val remappedStr = remapped.toString()
                        if (remappedStr != rawJson) {
                            updates.add(eventId to remappedStr)
                        }
                    }
                }
                updates.forEach { (eventId, newAttachmentsJson) ->
                    sqlite.execSQL(
                        "UPDATE events SET attachments = ? WHERE id = ?",
                        arrayOf<Any>(newAttachmentsJson, eventId)
                    )
                }
                sqlite.setTransactionSuccessful()
            } finally {
                sqlite.endTransaction()
            }
        }
    }

    private fun deleteDatabaseFiles(liveDbFile: File) {
        listOf(
            liveDbFile,
            File("${liveDbFile.absolutePath}-wal"),
            File("${liveDbFile.absolutePath}-shm"),
            File("${liveDbFile.absolutePath}-journal")
        ).forEach { file ->
            if (file.exists()) {
                file.delete()
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun queryFileSize(uri: Uri): Long? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private data class PhotoArchiveMeta(
        val fileName: String,
        val sourceFile: File,
        val entryPath: String,
        val sha256: String,
        val sizeBytes: Long
    )
}
