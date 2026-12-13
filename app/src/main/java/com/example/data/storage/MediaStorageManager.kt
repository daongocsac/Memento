package com.example.data.storage

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

interface PhotoStorage {
    suspend fun copyUrisToInternalStorage(uris: List<Uri>): List<String>
    suspend fun deleteFiles(paths: List<String>)
}

class MediaStorageManager(private val context: Context) : PhotoStorage {
    private val photosDir: File
        get() = File(context.filesDir, "event_photos").apply {
            if (!exists()) mkdirs()
        }

    override suspend fun copyUrisToInternalStorage(uris: List<Uri>): List<String> = withContext(Dispatchers.IO) {
        uris.mapNotNull { uri -> copySingleUri(uri) }
    }

    private fun copySingleUri(uri: Uri): String? {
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

    private fun resolveExtension(uri: Uri): String {
        val mime = context.contentResolver.getType(uri)?.lowercase() ?: return "jpg"
        return when {
            mime.contains("png") -> "png"
            mime.contains("webp") -> "webp"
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
        photosDir.listFiles()?.forEach { it.delete() }
    }

    fun getPhotosDirectory(): File = photosDir
}
