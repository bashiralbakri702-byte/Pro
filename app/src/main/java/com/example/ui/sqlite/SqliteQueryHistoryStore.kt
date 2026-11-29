package com.example.ui.sqlite

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/**
 * File-backed per-database SQL/PDO query history store.
 * Persists recent queries (with pin state, execution status, duration, and timestamps)
 * under app-private `filesDir/.studio_meta/sqlite_history/`.
 */
class SqliteQueryHistoryStore(context: Context) {

    private val historyRoot = File(File(context.filesDir, ".studio_meta"), "sqlite_history")

    init {
        historyRoot.mkdirs()
    }

    suspend fun loadHistory(
        projectId: String,
        dbRelPath: String,
    ): List<SqliteQueryHistoryEntry> = withContext(Dispatchers.IO) {
        val file = historyFileFor(projectId, dbRelPath)
        sortEntries(readEntriesSync(file))
    }

    suspend fun recordQuery(
        projectId: String,
        dbRelPath: String,
        entry: SqliteQueryHistoryEntry,
    ): List<SqliteQueryHistoryEntry> = withContext(Dispatchers.IO) {
        val cleanQuery = entry.query.trim()
        if (cleanQuery.isEmpty()) return@withContext loadHistory(projectId, dbRelPath)

        val file = historyFileFor(projectId, dbRelPath)
        val existing = readEntriesSync(file).toMutableList()
        val matchIdx = existing.indexOfFirst { it.query == cleanQuery && it.isPdo == entry.isPdo }
        val wasPinned = if (matchIdx >= 0) {
            val prev = existing.removeAt(matchIdx)
            prev.isPinned
        } else {
            entry.isPinned
        }
        val normalized = entry.copy(
            query = cleanQuery,
            dbFile = dbRelPath,
            isPinned = wasPinned,
        )
        existing.add(0, normalized)
        val trimmed = capEntries(existing)
        writeEntriesSync(file, trimmed)
        sortEntries(trimmed)
    }

    suspend fun togglePin(
        projectId: String,
        dbRelPath: String,
        entryId: String,
    ): List<SqliteQueryHistoryEntry> = withContext(Dispatchers.IO) {
        val file = historyFileFor(projectId, dbRelPath)
        val updated = readEntriesSync(file).map { item ->
            if (item.id == entryId) item.copy(isPinned = !item.isPinned) else item
        }
        writeEntriesSync(file, updated)
        sortEntries(updated)
    }

    suspend fun deleteEntry(
        projectId: String,
        dbRelPath: String,
        entryId: String,
    ): List<SqliteQueryHistoryEntry> = withContext(Dispatchers.IO) {
        val file = historyFileFor(projectId, dbRelPath)
        val updated = readEntriesSync(file).filterNot { it.id == entryId }
        writeEntriesSync(file, updated)
        sortEntries(updated)
    }

    suspend fun clearHistory(
        projectId: String,
        dbRelPath: String,
        keepPinned: Boolean = false,
    ): List<SqliteQueryHistoryEntry> = withContext(Dispatchers.IO) {
        val file = historyFileFor(projectId, dbRelPath)
        val remaining = if (keepPinned) {
            readEntriesSync(file).filter { it.isPinned }
        } else {
            emptyList()
        }
        if (remaining.isEmpty()) {
            runCatching { file.delete() }
        } else {
            writeEntriesSync(file, remaining)
        }
        sortEntries(remaining)
    }

    private fun capEntries(list: List<SqliteQueryHistoryEntry>): List<SqliteQueryHistoryEntry> {
        if (list.size <= MAX_HISTORY_ENTRIES) return list
        val pinned = list.filter { it.isPinned }
        val unpinned = list.filterNot { it.isPinned }
        val remainingSlots = (MAX_HISTORY_ENTRIES - pinned.size).coerceAtLeast(0)
        return (pinned + unpinned.take(remainingSlots)).take(MAX_HISTORY_ENTRIES)
    }

    private fun sortEntries(list: List<SqliteQueryHistoryEntry>): List<SqliteQueryHistoryEntry> =
        list.sortedWith(
            compareByDescending<SqliteQueryHistoryEntry> { it.isPinned }
                .thenByDescending { it.timestampMs },
        )

    private fun historyFileFor(projectId: String, dbRelPath: String): File {
        historyRoot.mkdirs()
        val key = sha256("$projectId::${dbRelPath.trim()}")
        return File(historyRoot, "$key.json")
    }

    private fun readEntriesSync(file: File): List<SqliteQueryHistoryEntry> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val raw = file.readText()
            if (raw.isBlank()) return emptyList()
            val arr = JSONArray(raw)
            val result = ArrayList<SqliteQueryHistoryEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val query = obj.optString("query", "").trim()
                if (query.isEmpty()) continue
                result += SqliteQueryHistoryEntry(
                    id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() },
                    query = query,
                    isPdo = obj.optBoolean("isPdo", false),
                    isError = obj.optBoolean("isError", false),
                    durationMs = obj.optLong("durationMs", 0L),
                    summary = obj.optString("summary", ""),
                    timestampMs = obj.optLong("timestampMs", System.currentTimeMillis()),
                    dbFile = obj.optString("dbFile", ""),
                    isPinned = obj.optBoolean("isPinned", false),
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    private fun writeEntriesSync(file: File, entries: List<SqliteQueryHistoryEntry>) {
        runCatching {
            file.parentFile?.mkdirs()
            val arr = JSONArray()
            entries.forEach { entry ->
                arr.put(
                    JSONObject().apply {
                        put("id", entry.id)
                        put("query", entry.query)
                        put("isPdo", entry.isPdo)
                        put("isError", entry.isError)
                        put("durationMs", entry.durationMs)
                        put("summary", entry.summary)
                        put("timestampMs", entry.timestampMs)
                        put("dbFile", entry.dbFile)
                        put("isPinned", entry.isPinned)
                    },
                )
            }
            file.writeText(arr.toString())
        }
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    companion object {
        const val MAX_HISTORY_ENTRIES = 50
    }
}
