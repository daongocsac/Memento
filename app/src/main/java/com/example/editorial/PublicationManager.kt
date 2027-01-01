package com.example.editorial

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Module 7: Publication Manager.
 * Persists independent [PublicationProject] JSON files inside app private storage
 * (`filesDir/editorial_publications/`) without modifying Room database schema or
 * original journal entries. Tracks recent style IDs to avoid repetitive designs.
 */
class PublicationManager(
    private val storageDir: File
) {
    constructor(context: Context) : this(File(context.filesDir, "editorial_publications"))

    private val historyFile: File get() = File(storageDir, "_recent_styles.json")

    suspend fun saveProject(project: PublicationProject): PublicationProject = withContext(Dispatchers.IO) {
        storageDir.mkdirs()
        val updated = project.copy(updatedAt = System.currentTimeMillis())
        val target = projectFile(updated.projectId)
        val tmp = File(storageDir, "${updated.projectId}.tmp")
        tmp.writeText(encodeProject(updated).toString(2), Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        recordRecentStyle(updated.styleId)
        updated
    }

    suspend fun loadProject(projectId: String): PublicationProject? = withContext(Dispatchers.IO) {
        val file = projectFile(projectId)
        if (!file.exists() || !file.isFile) return@withContext null
        runCatching { decodeProject(JSONObject(file.readText(Charsets.UTF_8))) }.getOrNull()
    }

    suspend fun listProjectsForEvent(eventId: Long): List<PublicationProject> = withContext(Dispatchers.IO) {
        listAllProjects().filter { it.eventId == eventId }
    }

    suspend fun listAllProjects(): List<PublicationProject> = withContext(Dispatchers.IO) {
        if (!storageDir.exists()) return@withContext emptyList()
        storageDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".json") && !it.name.startsWith("_") }
            ?.mapNotNull { file ->
                runCatching { decodeProject(JSONObject(file.readText(Charsets.UTF_8))) }.getOrNull()
            }
            ?.sortedByDescending { it.updatedAt }
            .orEmpty()
    }

    suspend fun deleteProject(projectId: String): Boolean = withContext(Dispatchers.IO) {
        val file = projectFile(projectId)
        if (file.exists()) file.delete() else false
    }

    suspend fun getRecentStyleIds(): List<String> = withContext(Dispatchers.IO) {
        if (!historyFile.exists()) return@withContext emptyList()
        runCatching {
            val arr = JSONArray(historyFile.readText(Charsets.UTF_8))
            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun recordRecentStyle(styleId: String) {
        storageDir.mkdirs()
        val existing = runCatching {
            if (historyFile.exists()) {
                val arr = JSONArray(historyFile.readText(Charsets.UTF_8))
                List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
            } else emptyList()
        }.getOrDefault(emptyList())
        val next = (listOf(styleId) + existing.filterNot { it == styleId }).take(6)
        historyFile.writeText(JSONArray(next).toString(), Charsets.UTF_8)
    }

    fun isSourceStale(project: PublicationProject, currentSourceHash: String): Boolean =
        project.sourceHash != currentSourceHash

    fun newProjectId(): String = "pub_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    private fun projectFile(projectId: String): File {
        val safeId = projectId.replace(Regex("[^a-zA-Z0-9_-]"), "")
        return File(storageDir, "$safeId.json")
    }

    internal fun encodeProject(p: PublicationProject): JSONObject {
        val root = JSONObject().apply {
            put("projectId", p.projectId)
            put("eventId", p.eventId)
            put("eventTitleSnapshot", p.eventTitleSnapshot)
            put("sourceHash", p.sourceHash)
            put("engineVersion", p.engineVersion)
            put("styleId", p.styleId)
            put("layoutVariant", p.layoutVariant)
            put("pageFormat", p.pageFormat.name)
            put("totalPagesSnapshot", p.totalPagesSnapshot)
            put("createdAt", p.createdAt)
            put("updatedAt", p.updatedAt)
            p.fontPairOverride?.let { put("fontPairOverride", it.name) }
            p.colorOverrides?.let { c ->
                put("colorOverrides", JSONObject().apply {
                    c.backgroundArgb?.let { put("backgroundArgb", it) }
                    c.inkArgb?.let { put("inkArgb", it) }
                    c.accentArgb?.let { put("accentArgb", it) }
                })
            }
            val overridesArr = JSONArray()
            p.pageOverrides.values.sortedBy { it.pageIndex }.forEach { ov ->
                val oJson = JSONObject().apply {
                    put("pageIndex", ov.pageIndex)
                    ov.archetypeOverride?.let { put("archetypeOverride", it.name) }
                    ov.imagePlacementOverride?.let { put("imagePlacementOverride", it.name) }
                    ov.openingStyleOverride?.let { put("openingStyleOverride", it.name) }
                    ov.columnCountOverride?.let { put("columnCountOverride", it) }
                    ov.columnLayoutOverride?.let { put("columnLayoutOverride", it.name) }
                    ov.photoSizeOverride?.let { put("photoSizeOverride", it.name) }
                    ov.photoOnLeft?.let { put("photoOnLeft", it) }
                    if (ov.photoCrops.isNotEmpty()) {
                        val cropsJson = JSONObject()
                        ov.photoCrops.forEach { (path, crop) ->
                            cropsJson.put(path, JSONObject().apply {
                                put("focusX", crop.focusX.toDouble())
                                put("focusY", crop.focusY.toDouble())
                                put("zoom", crop.zoom.toDouble())
                            })
                        }
                        put("photoCrops", cropsJson)
                    }
                }
                overridesArr.put(oJson)
            }
            put("pageOverrides", overridesArr)
        }
        return root
    }

    internal fun decodeProject(json: JSONObject): PublicationProject {
        val colorObj = json.optJSONObject("colorOverrides")?.let { c ->
            CustomColorOverrides(
                backgroundArgb = if (c.has("backgroundArgb")) c.optLong("backgroundArgb") else null,
                inkArgb = if (c.has("inkArgb")) c.optLong("inkArgb") else null,
                accentArgb = if (c.has("accentArgb")) c.optLong("accentArgb") else null
            )
        }
        val overrides = mutableMapOf<Int, PageEditOverride>()
        val arr = json.optJSONArray("pageOverrides")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val pageIdx = o.optInt("pageIndex", -1)
                if (pageIdx < 0) continue
                val cropsMap = mutableMapOf<String, PhotoCropSpec>()
                val cObj = o.optJSONObject("photoCrops")
                if (cObj != null) {
                    cObj.keys().forEach { key ->
                        val cj = cObj.optJSONObject(key)
                        if (cj != null) {
                            cropsMap[key] = PhotoCropSpec(
                                focusX = cj.optDouble("focusX", 0.5).toFloat(),
                                focusY = cj.optDouble("focusY", 0.5).toFloat(),
                                zoom = cj.optDouble("zoom", 1.0).toFloat()
                            ).clamped()
                        }
                    }
                }
                overrides[pageIdx] = PageEditOverride(
                    pageIndex = pageIdx,
                    archetypeOverride = o.optString("archetypeOverride").takeIf { it.isNotBlank() }?.let { runCatching { PageArchetype.valueOf(it) }.getOrNull() },
                    imagePlacementOverride = o.optString("imagePlacementOverride").takeIf { it.isNotBlank() }?.let { runCatching { ImagePlacement.valueOf(it) }.getOrNull() },
                    openingStyleOverride = o.optString("openingStyleOverride").takeIf { it.isNotBlank() }?.let { runCatching { OpeningPresentation.valueOf(it) }.getOrNull() },
                    columnCountOverride = if (o.has("columnCountOverride")) o.optInt("columnCountOverride") else null,
                    columnLayoutOverride = o.optString("columnLayoutOverride").takeIf { it.isNotBlank() }?.let { runCatching { ColumnLayoutMode.valueOf(it) }.getOrNull() },
                    photoSizeOverride = o.optString("photoSizeOverride").takeIf { it.isNotBlank() }?.let { runCatching { PhotoSizePreset.valueOf(it) }.getOrNull() },
                    photoCrops = cropsMap,
                    photoOnLeft = if (o.has("photoOnLeft")) o.optBoolean("photoOnLeft") else null
                )
            }
        }
        return PublicationProject(
            projectId = json.getString("projectId"),
            eventId = json.getLong("eventId"),
            eventTitleSnapshot = json.optString("eventTitleSnapshot", ""),
            sourceHash = json.optString("sourceHash", ""),
            engineVersion = json.optInt("engineVersion", EditorialConstants.ENGINE_VERSION),
            styleId = json.optString("styleId", EditorialStyleLibrary.allPresets.first().id),
            layoutVariant = json.optInt("layoutVariant", 0),
            pageFormat = json.optString("pageFormat").takeIf { it.isNotBlank() }?.let { runCatching { EditorialPageFormat.valueOf(it) }.getOrNull() } ?: EditorialPageFormat.A4_PRINT,
            fontPairOverride = json.optString("fontPairOverride").takeIf { it.isNotBlank() }?.let { runCatching { EditorialFontPair.valueOf(it) }.getOrNull() },
            colorOverrides = colorObj,
            pageOverrides = overrides,
            totalPagesSnapshot = json.optInt("totalPagesSnapshot", 1),
            createdAt = json.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = json.optLong("updatedAt", System.currentTimeMillis())
        )
    }
}
