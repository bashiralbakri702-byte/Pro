package com.example.data.local

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupExportSummary(
    val projectCount: Int,
    val remoteProfileCount: Int,
    val totalFiles: Int,
)

data class BackupRestoreSummary(
    val restoredProjects: Int,
    val restoredProfiles: Int,
)

/**
 * Zero-permission SAF-based full workspace backup & restore manager.
 * Packages all projects, their files, project metadata, bookmarks, and remote profiles
 * into a single portable `.zip` archive with strict ZIP-Slip protection on restore.
 */
class FullBackupArchiveManager(
    private val context: Context,
    private val storage: ProjectStorageManager,
    private val metaStore: LocalHistoryAndBookmarksStore,
) {

    suspend fun exportAllToUri(
        targetUri: Uri,
        projects: List<PhpProjectEntity>,
        remoteProfiles: List<RemoteServerProfileEntity>,
    ): Result<BackupExportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val outStream = context.contentResolver.openOutputStream(targetUri)
                ?: error("تعذر فتح ملف الوجهة للكتابة")

            var totalFiles = 0
            val manifest = JSONObject().apply {
                put("schemaVersion", 1)
                put("exportedAt", System.currentTimeMillis())
                put("app", "PHP Studio IDE")
            }

            val projectsArr = JSONArray()
            val bookmarksObj = JSONObject()
            for (p in projects) {
                projectsArr.put(
                    JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("entryFile", p.entryFile)
                        put("port", p.port)
                        put("runMode", p.runMode)
                        put("displayErrors", p.displayErrors)
                        put("fileCount", p.fileCount)
                        put("remoteProfileId", p.remoteProfileId ?: JSONObject.NULL)
                    },
                )
                val bmMap = metaStore.loadAllProjectBookmarks(p.id)
                if (bmMap.isNotEmpty()) {
                    val fileBmObj = JSONObject()
                    bmMap.forEach { (rel, lines) ->
                        val lArr = JSONArray()
                        lines.forEach { lArr.put(it) }
                        fileBmObj.put(rel, lArr)
                    }
                    bookmarksObj.put(p.id, fileBmObj)
                }
            }
            manifest.put("projects", projectsArr)
            manifest.put("bookmarks", bookmarksObj)

            val profilesArr = JSONArray()
            for (rp in remoteProfiles) {
                profilesArr.put(
                    JSONObject().apply {
                        put("id", rp.id)
                        put("name", rp.name)
                        put("baseUrl", rp.baseUrl)
                        put("serverType", rp.serverType)
                        put("authHeader", rp.authHeader)
                    },
                )
            }
            manifest.put("remoteProfiles", profilesArr)

            ZipOutputStream(BufferedOutputStream(outStream)).use { zos ->
                // 1. Write manifest JSON
                zos.putNextEntry(ZipEntry(MANIFEST_ENTRY))
                zos.write(manifest.toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                // 2. Write every project's files under projects/<projectId>/...
                for (project in projects) {
                    val rootDir = File(project.rootPath)
                    if (!rootDir.exists() || !rootDir.isDirectory) continue
                    val canonicalRoot = rootDir.canonicalPath
                    rootDir.walkTopDown().forEach { f ->
                        if (f.isFile) {
                            val rel = f.canonicalPath
                                .removePrefix(canonicalRoot)
                                .trimStart(File.separatorChar)
                                .replace(File.separatorChar, '/')
                            if (rel.isNotEmpty() && !rel.contains("..")) {
                                zos.putNextEntry(ZipEntry("projects/${project.id}/$rel"))
                                f.inputStream().use { input -> input.copyTo(zos) }
                                zos.closeEntry()
                                totalFiles++
                            }
                        }
                    }
                }
            }

            BackupExportSummary(
                projectCount = projects.size,
                remoteProfileCount = remoteProfiles.size,
                totalFiles = totalFiles,
            )
        }
    }

    suspend fun restoreFromUri(
        sourceUri: Uri,
        onPersistProject: suspend (PhpProjectEntity) -> Unit,
        onPersistRemoteProfile: suspend (RemoteServerProfileEntity) -> Unit,
    ): Result<BackupRestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val tempExtract = File(context.cacheDir, "backup_restore_${UUID.randomUUID()}")
            tempExtract.mkdirs()
            val canonicalTemp = tempExtract.canonicalPath

            try {
                val inputStream = context.contentResolver.openInputStream(sourceUri)
                    ?: error("تعذر قراءة ملف النسخة الاحتياطية")

                var extractedBytes = 0L
                ZipInputStream(BufferedInputStream(inputStream)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val name = entry.name.replace('\\', '/').trimStart('/')
                        if (name.isNotEmpty() && !name.contains("..")) {
                            val target = File(tempExtract, name)
                            val canonicalTarget = target.canonicalPath
                            // Strict ZIP-Slip check
                            if (canonicalTarget == canonicalTemp || canonicalTarget.startsWith("$canonicalTemp${File.separator}")) {
                                if (entry.isDirectory) {
                                    target.mkdirs()
                                } else {
                                    target.parentFile?.mkdirs()
                                    target.outputStream().use { out ->
                                        val buf = ByteArray(8192)
                                        var n = zis.read(buf)
                                        while (n > 0) {
                                            extractedBytes += n
                                            if (extractedBytes > MAX_RESTORE_BYTES) {
                                                error("حجم ملف النسخة الاحتياطية يتجاوز الحد المسموح (150MB)")
                                            }
                                            out.write(buf, 0, n)
                                            n = zis.read(buf)
                                        }
                                    }
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }

                val manifestFile = File(tempExtract, MANIFEST_ENTRY)
                if (!manifestFile.exists()) {
                    error("ملف ZIP المختار ليس نسخة احتياطية كاملة صالحة (backup_manifest.json مفقود)")
                }

                val manifest = JSONObject(manifestFile.readText(Charsets.UTF_8))
                val profilesArr = manifest.optJSONArray("remoteProfiles") ?: JSONArray()
                var restoredProfiles = 0
                for (i in 0 until profilesArr.length()) {
                    val obj = profilesArr.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    val baseUrl = obj.optString("baseUrl").trim()
                    if (name.isNotEmpty() && baseUrl.isNotEmpty()) {
                        onPersistRemoteProfile(
                            RemoteServerProfileEntity(
                                id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                                name = name,
                                baseUrl = baseUrl,
                                serverType = obj.optString("serverType", RemoteServerType.XAMPP.name),
                                authHeader = obj.optString("authHeader", ""),
                            ),
                        )
                        restoredProfiles++
                    }
                }

                val projectsArr = manifest.optJSONArray("projects") ?: JSONArray()
                val bookmarksRoot = manifest.optJSONObject("bookmarks")
                var restoredProjects = 0

                for (i in 0 until projectsArr.length()) {
                    val obj = projectsArr.optJSONObject(i) ?: continue
                    val oldId = obj.optString("id")
                    val srcDir = File(tempExtract, "projects/$oldId")
                    if (!srcDir.exists() || !srcDir.isDirectory) continue

                    // Create a fresh project ID so existing projects are never overwritten accidentally
                    val newId = UUID.randomUUID().toString()
                    val destDir = storage.createProjectDir(newId)
                    srcDir.copyRecursively(destDir, overwrite = true)
                    val fileCount = destDir.walkTopDown().count { it.isFile }.coerceAtLeast(1)

                    val restored = PhpProjectEntity(
                        id = newId,
                        name = obj.optString("name", "مشروع مستعاد"),
                        rootPath = destDir.absolutePath,
                        entryFile = obj.optString("entryFile", "index.php"),
                        port = obj.optInt("port", 8080).coerceIn(1024, 65535),
                        runMode = obj.optString("runMode", ProjectRunMode.LOCAL_ENGINE.name),
                        remoteProfileId = obj.optString("remoteProfileId").takeIf { it.isNotBlank() && it != "null" },
                        displayErrors = obj.optBoolean("displayErrors", true),
                        fileCount = fileCount,
                    )
                    onPersistProject(restored)

                    // Restore per-file bookmarks for this project
                    val projectBms = bookmarksRoot?.optJSONObject(oldId)
                    if (projectBms != null) {
                        val bmMap = linkedMapOf<String, List<Int>>()
                        val keys = projectBms.keys()
                        while (keys.hasNext()) {
                            val rel = keys.next()
                            val arr = projectBms.optJSONArray(rel) ?: continue
                            val lines = List(arr.length()) { idx -> arr.optInt(idx, -1) }.filter { it >= 1 }
                            if (lines.isNotEmpty()) bmMap[rel] = lines
                        }
                        if (bmMap.isNotEmpty()) {
                            metaStore.saveAllProjectBookmarks(newId, bmMap)
                        }
                    }

                    restoredProjects++
                }

                BackupRestoreSummary(
                    restoredProjects = restoredProjects,
                    restoredProfiles = restoredProfiles,
                )
            } finally {
                tempExtract.deleteRecursively()
            }
        }
    }

    companion object {
        const val MANIFEST_ENTRY = "backup_manifest.json"
        private const val MAX_RESTORE_BYTES = 150L * 1024L * 1024L
    }
}
