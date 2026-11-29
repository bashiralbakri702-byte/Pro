package com.example.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID

data class FileHistorySnapshot(
    val id: String,
    val timestamp: Long,
    val label: String,
    val lineCount: Int,
    val content: String,
)

enum class DiffLineKind { UNCHANGED, ADDED, REMOVED }

data class DiffLine(
    val kind: DiffLineKind,
    val oldLineNumber: Int?,
    val newLineNumber: Int?,
    val text: String,
)

/**
 * Lightweight file-backed persistence for:
 * 1. Local File History snapshots (with automatic deduplication, 25-entry cap, and line diffing).
 * 2. Per-file Line Bookmarks (1-based line numbers).
 *
 * Stored under app-private `filesDir/.studio_meta/` to avoid Room schema migrations while
 * remaining durable across app restarts and crashes.
 */
class LocalHistoryAndBookmarksStore(context: Context) {

    private val metaRoot = File(context.filesDir, ".studio_meta")
    private val historyRoot = File(metaRoot, "history")
    private val bookmarksRoot = File(metaRoot, "bookmarks")

    init {
        historyRoot.mkdirs()
        bookmarksRoot.mkdirs()
    }

    // ─── Local File History ───────────────────────────────────────────────────

    suspend fun recordSnapshot(
        projectId: String,
        relativePath: String,
        content: String,
        label: String = "حفظ تلقائي",
        force: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val file = historyFileFor(projectId, relativePath)
            val existing = readSnapshotsSync(file).toMutableList()
            val latest = existing.firstOrNull()

            // Deduplicate identical consecutive content
            if (latest != null && latest.content == content) return@runCatching

            // Throttle non-forced snapshots to at most one per 20 seconds unless large diff
            val now = System.currentTimeMillis()
            if (!force && latest != null) {
                val elapsed = now - latest.timestamp
                val lineDiff = kotlin.math.abs(countLines(content) - latest.lineCount)
                val charDiff = kotlin.math.abs(content.length - latest.content.length)
                if (elapsed < 20_000L && lineDiff < 4 && charDiff < 45) {
                    return@runCatching
                }
            }

            val snap = FileHistorySnapshot(
                id = UUID.randomUUID().toString(),
                timestamp = now,
                label = label,
                lineCount = countLines(content),
                content = content,
            )
            existing.add(0, snap)
            val trimmed = existing.take(MAX_SNAPSHOTS_PER_FILE)
            writeSnapshotsSync(file, trimmed)
        }
    }

    suspend fun loadSnapshots(projectId: String, relativePath: String): List<FileHistorySnapshot> =
        withContext(Dispatchers.IO) {
            runCatching { readSnapshotsSync(historyFileFor(projectId, relativePath)) }
                .getOrDefault(emptyList())
        }

    suspend fun clearHistory(projectId: String, relativePath: String) = withContext(Dispatchers.IO) {
        runCatching { historyFileFor(projectId, relativePath).delete() }
    }

    // ─── Per-File Bookmarks ───────────────────────────────────────────────────

    suspend fun loadBookmarks(projectId: String, relativePath: String): Set<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val map = readProjectBookmarksMap(projectId)
                map[relativePath]?.toSet() ?: emptySet()
            }.getOrDefault(emptySet())
        }

    suspend fun saveBookmarks(projectId: String, relativePath: String, lines: Set<Int>) =
        withContext(Dispatchers.IO) {
            runCatching {
                val map = readProjectBookmarksMap(projectId).toMutableMap()
                val cleaned = lines.filter { it >= 1 }.sorted()
                if (cleaned.isEmpty()) map.remove(relativePath) else map[relativePath] = cleaned
                writeProjectBookmarksMap(projectId, map)
            }
        }

    suspend fun loadAllProjectBookmarks(projectId: String): Map<String, List<Int>> =
        withContext(Dispatchers.IO) {
            runCatching { readProjectBookmarksMap(projectId) }.getOrDefault(emptyMap())
        }

    suspend fun saveAllProjectBookmarks(projectId: String, map: Map<String, List<Int>>) =
        withContext(Dispatchers.IO) {
            runCatching { writeProjectBookmarksMap(projectId, map) }
        }

    // ─── Internal Helpers ─────────────────────────────────────────────────────

    private fun historyFileFor(projectId: String, relativePath: String): File {
        val key = sha256Short("$projectId::$relativePath")
        return File(historyRoot, "$key.json")
    }

    private fun bookmarksFileFor(projectId: String): File {
        val safeId = projectId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(bookmarksRoot, "$safeId.json")
    }

    private fun readSnapshotsSync(file: File): List<FileHistorySnapshot> {
        if (!file.exists()) return emptyList()
        val arr = JSONArray(file.readText())
        return List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            FileHistorySnapshot(
                id = obj.optString("id", i.toString()),
                timestamp = obj.optLong("timestamp", 0L),
                label = obj.optString("label", "لقطة محفوظة"),
                lineCount = obj.optInt("lineCount", 1),
                content = obj.optString("content", ""),
            )
        }
    }

    private fun writeSnapshotsSync(file: File, snapshots: List<FileHistorySnapshot>) {
        file.parentFile?.mkdirs()
        val arr = JSONArray()
        snapshots.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("timestamp", s.timestamp)
                    put("label", s.label)
                    put("lineCount", s.lineCount)
                    put("content", s.content)
                },
            )
        }
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(arr.toString())
        if (!tmp.renameTo(file)) {
            file.writeText(arr.toString())
            tmp.delete()
        }
    }

    private fun readProjectBookmarksMap(projectId: String): Map<String, List<Int>> {
        val file = bookmarksFileFor(projectId)
        if (!file.exists()) return emptyMap()
        val root = JSONObject(file.readText())
        val out = linkedMapOf<String, List<Int>>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val path = keys.next()
            val arr = root.optJSONArray(path) ?: continue
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val ln = arr.optInt(i, -1)
                    if (ln >= 1) add(ln)
                }
            }.distinct().sorted()
            if (list.isNotEmpty()) out[path] = list
        }
        return out
    }

    private fun writeProjectBookmarksMap(projectId: String, map: Map<String, List<Int>>) {
        val file = bookmarksFileFor(projectId)
        file.parentFile?.mkdirs()
        val root = JSONObject()
        map.forEach { (path, list) ->
            val arr = JSONArray()
            list.distinct().sorted().forEach { arr.put(it) }
            root.put(path, arr)
        }
        file.writeText(root.toString())
    }

    private fun countLines(text: String): Int = if (text.isEmpty()) 1 else text.count { it == '\n' } + 1

    private fun sha256Short(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.take(12).joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val MAX_SNAPSHOTS_PER_FILE = 25

        /**
         * Computes a clean line-by-line diff between [oldText] and [newText] using LCS
         * (with a safe fallback for very large files > 400 lines so UI stays instantaneous).
         */
        fun computeLineDiff(oldText: String, newText: String): List<DiffLine> {
            val oldLines = if (oldText.isEmpty()) emptyList() else oldText.split('\n')
            val newLines = if (newText.isEmpty()) emptyList() else newText.split('\n')

            if (oldLines.size > 400 || newLines.size > 400) {
                return computeLinearFallbackDiff(oldLines, newLines)
            }

            val m = oldLines.size
            val n = newLines.size
            val dp = Array(m + 1) { IntArray(n + 1) }
            for (i in m - 1 downTo 0) {
                for (j in n - 1 downTo 0) {
                    dp[i][j] = if (oldLines[i] == newLines[j]) {
                        dp[i + 1][j + 1] + 1
                    } else {
                        maxOf(dp[i + 1][j], dp[i][j + 1])
                    }
                }
            }

            val result = mutableListOf<DiffLine>()
            var i = 0
            var j = 0
            while (i < m && j < n) {
                when {
                    oldLines[i] == newLines[j] -> {
                        result += DiffLine(DiffLineKind.UNCHANGED, i + 1, j + 1, oldLines[i])
                        i++
                        j++
                    }
                    dp[i + 1][j] >= dp[i][j + 1] -> {
                        result += DiffLine(DiffLineKind.REMOVED, i + 1, null, oldLines[i])
                        i++
                    }
                    else -> {
                        result += DiffLine(DiffLineKind.ADDED, null, j + 1, newLines[j])
                        j++
                    }
                }
            }
            while (i < m) {
                result += DiffLine(DiffLineKind.REMOVED, i + 1, null, oldLines[i])
                i++
            }
            while (j < n) {
                result += DiffLine(DiffLineKind.ADDED, null, j + 1, newLines[j])
                j++
            }
            return result
        }

        private fun computeLinearFallbackDiff(oldLines: List<String>, newLines: List<String>): List<DiffLine> {
            val max = maxOf(oldLines.size, newLines.size)
            val out = mutableListOf<DiffLine>()
            for (i in 0 until max) {
                val o = oldLines.getOrNull(i)
                val n = newLines.getOrNull(i)
                when {
                    o == n && o != null -> out += DiffLine(DiffLineKind.UNCHANGED, i + 1, i + 1, o)
                    else -> {
                        if (o != null) out += DiffLine(DiffLineKind.REMOVED, i + 1, null, o)
                        if (n != null) out += DiffLine(DiffLineKind.ADDED, null, i + 1, n)
                    }
                }
            }
            return out
        }
    }
}
