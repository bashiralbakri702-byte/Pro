package com.example.ui.sqlite

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.example.php.engine.PhpHttpRequest
import com.example.php.engine.PhpInterpreter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class SqliteColumnInfo(
    val name: String,
    val type: String,
    val notNull: Boolean,
    val isPrimaryKey: Boolean,
    val defaultValue: String? = null,
)

data class SqliteTableInfo(
    val name: String,
    val rowCount: Long,
    val columns: List<SqliteColumnInfo> = emptyList(),
    val createSql: String = "",
    val indexNames: List<String> = emptyList(),
)

data class SqliteQueryResult(
    val columns: List<String>,
    val rows: List<List<String>>,
    val message: String,
    val isError: Boolean = false,
    val durationMs: Long = 0L,
    val rawPdoOutput: String? = null,
)

enum class PdoQueryTemplate(val label: String) {
    SELECT("SELECT (جلب)"),
    INSERT("INSERT (إضافة)"),
    UPDATE("UPDATE (تعديل)"),
    DELETE("DELETE (حذف)"),
    CREATE_TABLE("CREATE TABLE"),
}

object SqliteInspectorHelper {

    private val identifierRegex = Regex("^[a-zA-Z_][a-zA-Z0-9_]*$")
    private val allowedColumnTypes = setOf("INTEGER", "TEXT", "REAL", "BLOB", "NUMERIC")

    fun isValidIdentifier(name: String): Boolean = identifierRegex.matches(name.trim())

    fun quoteIdentifier(name: String): String = "\"" + name.replace("\"", "\"\"") + "\""

    fun sanitizeColumnType(type: String): String {
        val upper = type.trim().uppercase()
        return if (upper in allowedColumnTypes) upper else "TEXT"
    }

    suspend fun createDatabase(dbFile: File): Result<File> =
        createDatabaseWithPreset(dbFile, SqliteStarterPreset.EMPTY)

    suspend fun createDatabaseWithPreset(
        dbFile: File,
        preset: SqliteStarterPreset,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            dbFile.parentFile?.mkdirs()
            SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                null,
                SQLiteDatabase.CREATE_IF_NECESSARY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
            ).use { db ->
                db.execSQL("PRAGMA foreign_keys = ON;")
                db.execSQL("PRAGMA user_version = 1;")
                preset.starterSqlStatements.forEach { stmt ->
                    db.execSQL(stmt)
                }
            }
            dbFile
        }
    }

    suspend fun inspectDatabaseSummary(
        dbFile: File,
        relativePath: String,
    ): SqliteDatabaseSummary = withContext(Dispatchers.IO) {
        if (!dbFile.exists()) {
            return@withContext SqliteDatabaseSummary(
                relativePath = relativePath,
                fileSizeBytes = 0L,
                tableCount = 0,
                viewCount = 0,
                indexCount = 0,
            )
        }
        runCatching {
            SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                val tableCount = scalarInt(db, "SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name != 'android_metadata'")
                val viewCount = scalarInt(db, "SELECT COUNT(*) FROM sqlite_master WHERE type='view'")
                val indexCount = scalarInt(db, "SELECT COUNT(*) FROM sqlite_master WHERE type='index' AND name NOT LIKE 'sqlite_%'")
                val sqliteVer = scalarString(db, "SELECT sqlite_version()").ifBlank { "3.x" }
                val pageSize = scalarInt(db, "PRAGMA page_size").takeIf { it > 0 } ?: 4096
                SqliteDatabaseSummary(
                    relativePath = relativePath,
                    fileSizeBytes = dbFile.length(),
                    tableCount = tableCount,
                    viewCount = viewCount,
                    indexCount = indexCount,
                    sqliteVersion = sqliteVer,
                    pageSize = pageSize,
                )
            }
        }.getOrElse {
            SqliteDatabaseSummary(
                relativePath = relativePath,
                fileSizeBytes = dbFile.length(),
                tableCount = 0,
                viewCount = 0,
                indexCount = 0,
            )
        }
    }

    suspend fun listTables(dbFile: File): List<SqliteTableInfo> = withContext(Dispatchers.IO) {
        if (!dbFile.exists()) return@withContext emptyList()
        runCatching {
            SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                val tables = mutableListOf<SqliteTableInfo>()
                db.rawQuery(
                    "SELECT name, sql FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name != 'android_metadata' ORDER BY name",
                    null,
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        val tableName = cursor.getString(0)
                        val createSql = cursor.getString(1) ?: ""
                        val quotedTable = quoteIdentifier(tableName)
                        val count = runCatching {
                            db.rawQuery("SELECT COUNT(*) FROM $quotedTable", null).use { c2 ->
                                if (c2.moveToFirst()) c2.getLong(0) else 0L
                            }
                        }.getOrDefault(0L)
                        val cols = readTableColumns(db, tableName)
                        val indexes = readTableIndexes(db, tableName)
                        tables += SqliteTableInfo(
                            name = tableName,
                            rowCount = count,
                            columns = cols,
                            createSql = createSql,
                            indexNames = indexes,
                        )
                    }
                }
                tables
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Loads a paginated, filterable, sortable slice of a table for the Visual Table Browser.
     * Uses parameterized LIKE filtering and strict column validation to prevent SQL injection.
     */
    suspend fun browseTablePage(
        dbFile: File,
        tableName: String,
        page: Int = 0,
        pageSize: Int = 25,
        sortColumn: String? = null,
        sortAsc: Boolean = true,
        filterQuery: String = "",
    ): SqliteTablePage = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        if (!dbFile.exists() || tableName.isBlank()) {
            return@withContext SqliteTablePage(
                tableName = tableName,
                columns = emptyList(),
                rows = emptyList(),
                totalRows = 0L,
                page = 0,
                pageSize = pageSize,
                errorMessage = "قاعدة البيانات غير متوفرة.",
            )
        }
        try {
            SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                val cols = readTableColumns(db, tableName)
                val quotedTable = quoteIdentifier(tableName)
                val safePageSize = pageSize.coerceIn(1, 200)
                val cleanFilter = filterQuery.trim()

                val whereClause: String
                val whereArgs: Array<String>?
                if (cleanFilter.isNotEmpty() && cols.isNotEmpty()) {
                    whereClause = " WHERE " + cols.joinToString(" OR ") { col ->
                        "CAST(${quoteIdentifier(col.name)} AS TEXT) LIKE ?"
                    }
                    val pattern = "%$cleanFilter%"
                    whereArgs = Array(cols.size) { pattern }
                } else {
                    whereClause = ""
                    whereArgs = null
                }

                val totalRows = db.rawQuery("SELECT COUNT(*) FROM $quotedTable$whereClause", whereArgs).use { c ->
                    if (c.moveToFirst()) c.getLong(0) else 0L
                }

                val totalPages = if (totalRows <= 0L) 1 else (((totalRows - 1L) / safePageSize) + 1L).toInt()
                val safePage = page.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
                val offset = safePage * safePageSize

                val validSortCol = sortColumn?.takeIf { sc -> cols.any { it.name == sc } }
                val orderByClause = if (validSortCol != null) {
                    " ORDER BY ${quoteIdentifier(validSortCol)} ${if (sortAsc) "ASC" else "DESC"}"
                } else {
                    ""
                }

                val colProjection = if (cols.isNotEmpty()) {
                    cols.joinToString(", ") { quoteIdentifier(it.name) }
                } else {
                    "*"
                }

                val rows = mutableListOf<SqliteTableRow>()
                var hasRowId = true
                val queryWithRowId = "SELECT rowid AS __studio_rowid__, $colProjection FROM $quotedTable$whereClause$orderByClause LIMIT $safePageSize OFFSET $offset"
                val cursorResult = runCatching { db.rawQuery(queryWithRowId, whereArgs) }

                val cursor = if (cursorResult.isSuccess) {
                    cursorResult.getOrThrow()
                } else {
                    hasRowId = false
                    val fallbackQuery = "SELECT $colProjection FROM $quotedTable$whereClause$orderByClause LIMIT $safePageSize OFFSET $offset"
                    db.rawQuery(fallbackQuery, whereArgs)
                }

                cursor.use { c ->
                    val startColIdx = if (hasRowId) 1 else 0
                    val valueColCount = (c.columnCount - startColIdx).coerceAtLeast(0)
                    while (c.moveToNext()) {
                        val rowId = if (hasRowId && !c.isNull(0)) c.getLong(0) else null
                        val values = ArrayList<String>(valueColCount)
                        val nullMask = ArrayList<Boolean>(valueColCount)
                        for (i in 0 until valueColCount) {
                            val ci = i + startColIdx
                            val type = c.getType(ci)
                            if (type == Cursor.FIELD_TYPE_NULL) {
                                values += "NULL"
                                nullMask += true
                            } else {
                                nullMask += false
                                values += when (type) {
                                    Cursor.FIELD_TYPE_INTEGER -> c.getLong(ci).toString()
                                    Cursor.FIELD_TYPE_FLOAT -> c.getDouble(ci).toString()
                                    Cursor.FIELD_TYPE_BLOB -> "[BLOB ${c.getBlob(ci)?.size ?: 0}B]"
                                    else -> c.getString(ci) ?: ""
                                }
                            }
                        }
                        rows += SqliteTableRow(rowId = rowId, values = values, nullMask = nullMask)
                    }
                }

                SqliteTablePage(
                    tableName = tableName,
                    columns = cols,
                    rows = rows,
                    totalRows = totalRows,
                    page = safePage,
                    pageSize = safePageSize,
                    sortColumn = validSortCol,
                    sortAsc = sortAsc,
                    filterQuery = cleanFilter,
                    durationMs = System.currentTimeMillis() - start,
                    hasRowId = hasRowId,
                )
            }
        } catch (e: Exception) {
            SqliteTablePage(
                tableName = tableName,
                columns = emptyList(),
                rows = emptyList(),
                totalRows = 0L,
                page = 0,
                pageSize = pageSize,
                filterQuery = filterQuery,
                durationMs = System.currentTimeMillis() - start,
                errorMessage = "تعذر تصفح الجدول: ${e.message}",
            )
        }
    }

    private fun readTableColumns(db: SQLiteDatabase, tableName: String): List<SqliteColumnInfo> {
        val cols = mutableListOf<SqliteColumnInfo>()
        val quotedTable = quoteIdentifier(tableName)
        runCatching {
            db.rawQuery("PRAGMA table_info($quotedTable)", null).use { c ->
                while (c.moveToNext()) {
                    cols += SqliteColumnInfo(
                        name = c.getString(1) ?: "",
                        type = (c.getString(2) ?: "TEXT").ifBlank { "TEXT" },
                        notNull = c.getInt(3) == 1,
                        defaultValue = c.getString(4),
                        isPrimaryKey = c.getInt(5) > 0,
                    )
                }
            }
        }
        return cols
    }

    private fun readTableIndexes(db: SQLiteDatabase, tableName: String): List<String> {
        val idx = mutableListOf<String>()
        runCatching {
            db.rawQuery("PRAGMA index_list(${quoteIdentifier(tableName)})", null).use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(1)
                    if (!name.isNullOrBlank()) idx += name
                }
            }
        }
        return idx
    }

    private fun scalarInt(db: SQLiteDatabase, sql: String): Int = runCatching {
        db.rawQuery(sql, null).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
    }.getOrDefault(0)

    private fun scalarString(db: SQLiteDatabase, sql: String): String = runCatching {
        db.rawQuery(sql, null).use { c -> if (c.moveToFirst()) c.getString(0) ?: "" else "" }
    }.getOrDefault("")

    suspend fun createTable(
        dbFile: File,
        tableName: String,
        columns: List<SqliteColumnInfo>,
    ): SqliteQueryResult = withContext(Dispatchers.IO) {
        val cleanTable = tableName.trim()
        if (!isValidIdentifier(cleanTable)) {
            return@withContext SqliteQueryResult(emptyList(), emptyList(), "اسم الجدول غير صالح (استخدم أحرف إنجليزية وأرقام و _ فقط).", isError = true)
        }
        val validCols = columns.filter { isValidIdentifier(it.name) }
        if (validCols.isEmpty()) {
            return@withContext SqliteQueryResult(emptyList(), emptyList(), "أضف عموداً واحداً صالحاً على الأقل.", isError = true)
        }
        val colDefs = validCols.joinToString(", ") { col ->
            val safeType = sanitizeColumnType(col.type)
            buildString {
                append("${quoteIdentifier(col.name.trim())} $safeType")
                if (col.isPrimaryKey) {
                    append(" PRIMARY KEY")
                    if (safeType == "INTEGER") append(" AUTOINCREMENT")
                }
                if (col.notNull && !col.isPrimaryKey) append(" NOT NULL")
                val defVal = col.defaultValue?.trim()
                if (!defVal.isNullOrEmpty() && !col.isPrimaryKey) {
                    append(" DEFAULT ${formatSqlDefaultLiteral(defVal, safeType)}")
                }
            }
        }
        val sql = "CREATE TABLE IF NOT EXISTS ${quoteIdentifier(cleanTable)} ($colDefs);"
        executeQuery(dbFile, sql)
    }

    suspend fun addColumn(
        dbFile: File,
        tableName: String,
        column: SqliteColumnInfo,
    ): SqliteQueryResult = withContext(Dispatchers.IO) {
        val cleanTable = tableName.trim()
        val cleanCol = column.name.trim()
        if (!isValidIdentifier(cleanTable) || !isValidIdentifier(cleanCol)) {
            return@withContext SqliteQueryResult(emptyList(), emptyList(), "اسم الجدول أو العمود غير صالح.", isError = true)
        }
        val safeType = sanitizeColumnType(column.type)
        val defVal = column.defaultValue?.trim()
        val sql = buildString {
            append("ALTER TABLE ${quoteIdentifier(cleanTable)} ADD COLUMN ${quoteIdentifier(cleanCol)} $safeType")
            if (column.notNull) {
                val effectiveDefault = if (!defVal.isNullOrEmpty()) {
                    formatSqlDefaultLiteral(defVal, safeType)
                } else if (safeType == "INTEGER" || safeType == "REAL" || safeType == "NUMERIC") {
                    "0"
                } else {
                    "''"
                }
                append(" NOT NULL DEFAULT $effectiveDefault")
            } else if (!defVal.isNullOrEmpty()) {
                append(" DEFAULT ${formatSqlDefaultLiteral(defVal, safeType)}")
            }
            append(";")
        }
        executeQuery(dbFile, sql)
    }

    suspend fun renameTable(
        dbFile: File,
        oldName: String,
        newName: String,
    ): SqliteQueryResult {
        if (!isValidIdentifier(oldName) || !isValidIdentifier(newName)) {
            return SqliteQueryResult(emptyList(), emptyList(), "اسم الجدول غير صالح (أحرف إنجليزية وأرقام و _ فقط).", isError = true)
        }
        return executeQuery(
            dbFile,
            "ALTER TABLE ${quoteIdentifier(oldName.trim())} RENAME TO ${quoteIdentifier(newName.trim())};",
        )
    }

    suspend fun truncateTable(dbFile: File, tableName: String): SqliteQueryResult {
        if (!isValidIdentifier(tableName)) {
            return SqliteQueryResult(emptyList(), emptyList(), "اسم الجدول غير صالح.", isError = true)
        }
        return executeQuery(dbFile, "DELETE FROM ${quoteIdentifier(tableName.trim())};")
    }

    suspend fun dropTable(dbFile: File, tableName: String): SqliteQueryResult {
        if (!isValidIdentifier(tableName)) {
            return SqliteQueryResult(emptyList(), emptyList(), "اسم الجدول غير صالح.", isError = true)
        }
        return executeQuery(dbFile, "DROP TABLE IF EXISTS ${quoteIdentifier(tableName.trim())};")
    }

    suspend fun insertRow(
        dbFile: File,
        tableName: String,
        values: Map<String, String>,
        nullColumns: Set<String> = emptySet(),
    ): SqliteQueryResult = withContext(Dispatchers.IO) {
        if (!dbFile.exists() || !isValidIdentifier(tableName)) {
            return@withContext SqliteQueryResult(emptyList(), emptyList(), "تعذر الإدراج في الجدول.", isError = true)
        }
        val start = System.currentTimeMillis()
        try {
            SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                val cv = ContentValues()
                values.forEach { (col, rawVal) ->
                    val cleanCol = col.trim()
                    if (!isValidIdentifier(cleanCol)) return@forEach
                    if (cleanCol in nullColumns) {
                        cv.putNull(cleanCol)
                    } else if (rawVal.isNotEmpty()) {
                        cv.put(cleanCol, rawVal)
                    }
                }
                val rowId = db.insertOrThrow(quoteIdentifier(tableName.trim()), null, cv)
                val elapsed = System.currentTimeMillis() - start
                SqliteQueryResult(
                    columns = emptyList(),
                    rows = emptyList(),
                    message = "تم إدراج صف جديد بنجاح (rowid = $rowId) خلال ${elapsed}ms",
                    durationMs = elapsed,
                )
            }
        } catch (e: Exception) {
            SqliteQueryResult(
                columns = emptyList(),
                rows = emptyList(),
                message = "خطأ أثناء الإدراج: ${e.message}",
                isError = true,
            )
        }
    }

    suspend fun updateRowByRowId(
        dbFile: File,
        tableName: String,
        rowId: Long,
        values: Map<String, String>,
        nullColumns: Set<String> = emptySet(),
    ): SqliteQueryResult = withContext(Dispatchers.IO) {
        if (!dbFile.exists() || !isValidIdentifier(tableName)) {
            return@withContext SqliteQueryResult(emptyList(), emptyList(), "تعذر تحديث الصف.", isError = true)
        }
        val start = System.currentTimeMillis()
        try {
            SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                val cv = ContentValues()
                values.forEach { (col, rawVal) ->
                    val cleanCol = col.trim()
                    if (!isValidIdentifier(cleanCol)) return@forEach
                    if (cleanCol in nullColumns) {
                        cv.putNull(cleanCol)
                    } else {
                        cv.put(cleanCol, rawVal)
                    }
                }
                val affected = db.update(
                    quoteIdentifier(tableName.trim()),
                    cv,
                    "rowid = ?",
                    arrayOf(rowId.toString()),
                )
                val elapsed = System.currentTimeMillis() - start
                SqliteQueryResult(
                    columns = emptyList(),
                    rows = emptyList(),
                    message = "تم تحديث $affected صف (rowid = $rowId) خلال ${elapsed}ms",
                    durationMs = elapsed,
                )
            }
        } catch (e: Exception) {
            SqliteQueryResult(
                columns = emptyList(),
                rows = emptyList(),
                message = "خطأ أثناء التحديث: ${e.message}",
                isError = true,
            )
        }
    }

    suspend fun deleteRowByRowId(
        dbFile: File,
        tableName: String,
        rowId: Long,
    ): SqliteQueryResult = withContext(Dispatchers.IO) {
        if (!dbFile.exists() || !isValidIdentifier(tableName)) {
            return@withContext SqliteQueryResult(emptyList(), emptyList(), "تعذر حذف الصف.", isError = true)
        }
        val start = System.currentTimeMillis()
        try {
            SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                val deleted = db.delete(
                    quoteIdentifier(tableName.trim()),
                    "rowid = ?",
                    arrayOf(rowId.toString()),
                )
                val elapsed = System.currentTimeMillis() - start
                SqliteQueryResult(
                    columns = emptyList(),
                    rows = emptyList(),
                    message = "تم حذف $deleted صف (rowid = $rowId) خلال ${elapsed}ms",
                    durationMs = elapsed,
                )
            }
        } catch (e: Exception) {
            SqliteQueryResult(
                columns = emptyList(),
                rows = emptyList(),
                message = "خطأ أثناء الحذف: ${e.message}",
                isError = true,
            )
        }
    }

    suspend fun exportDatabaseSqlDump(dbFile: File): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!dbFile.exists()) error("ملف قاعدة البيانات غير موجود.")
            val sb = StringBuilder()
            sb.appendLine("-- SQLite SQL Dump generated by professional PHP IDE")
            sb.appendLine("-- Source: ${dbFile.name}")
            sb.appendLine("PRAGMA foreign_keys=OFF;")
            sb.appendLine("BEGIN TRANSACTION;")
            sb.appendLine()
            SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                val tables = mutableListOf<Pair<String, String>>()
                db.rawQuery(
                    "SELECT name, sql FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name != 'android_metadata' ORDER BY name",
                    null,
                ).use { c ->
                    while (c.moveToNext()) {
                        val name = c.getString(0) ?: continue
                        val ddl = c.getString(1) ?: continue
                        tables += name to ddl
                    }
                }
                tables.forEach { (tableName, ddl) ->
                    sb.appendLine("-- Table: $tableName")
                    sb.appendLine("${ddl.trimEnd(';')};")
                    val quotedTable = quoteIdentifier(tableName)
                    db.rawQuery("SELECT * FROM $quotedTable", null).use { rc ->
                        val colNames = rc.columnNames.joinToString(", ") { quoteIdentifier(it) }
                        while (rc.moveToNext()) {
                            val vals = (0 until rc.columnCount).joinToString(", ") { i ->
                                when (rc.getType(i)) {
                                    Cursor.FIELD_TYPE_NULL -> "NULL"
                                    Cursor.FIELD_TYPE_INTEGER -> rc.getLong(i).toString()
                                    Cursor.FIELD_TYPE_FLOAT -> rc.getDouble(i).toString()
                                    Cursor.FIELD_TYPE_BLOB -> {
                                        val bytes = rc.getBlob(i) ?: ByteArray(0)
                                        "X'" + bytes.joinToString("") { "%02X".format(it) } + "'"
                                    }
                                    else -> {
                                        val s = rc.getString(i) ?: ""
                                        "'" + s.replace("'", "''") + "'"
                                    }
                                }
                            }
                            sb.appendLine("INSERT INTO $quotedTable ($colNames) VALUES ($vals);")
                        }
                    }
                    sb.appendLine()
                }
            }
            sb.appendLine("COMMIT;")
            sb.toString()
        }
    }

    suspend fun exportTableCsv(dbFile: File, tableName: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!dbFile.exists() || !isValidIdentifier(tableName)) error("جدول غير صالح.")
            val sb = StringBuilder()
            SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                db.rawQuery("SELECT * FROM ${quoteIdentifier(tableName)}", null).use { c ->
                    sb.appendLine(c.columnNames.joinToString(",") { escapeCsvCell(it) })
                    while (c.moveToNext()) {
                        val line = (0 until c.columnCount).joinToString(",") { i ->
                            val raw = when (c.getType(i)) {
                                Cursor.FIELD_TYPE_NULL -> ""
                                Cursor.FIELD_TYPE_INTEGER -> c.getLong(i).toString()
                                Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i).toString()
                                Cursor.FIELD_TYPE_BLOB -> "[BLOB]"
                                else -> c.getString(i) ?: ""
                            }
                            escapeCsvCell(raw)
                        }
                        sb.appendLine(line)
                    }
                }
            }
            sb.toString()
        }
    }

    private fun escapeCsvCell(value: String): String {
        val needsQuote = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuote) "\"" + value.replace("\"", "\"\"") + "\"" else value
    }

    private fun formatSqlDefaultLiteral(raw: String, type: String): String {
        val upper = raw.uppercase()
        if (upper == "CURRENT_TIMESTAMP" || upper == "CURRENT_DATE" || upper == "CURRENT_TIME" || upper == "NULL") {
            return upper
        }
        if ((type == "INTEGER" || type == "REAL" || type == "NUMERIC") && raw.toDoubleOrNull() != null) {
            return raw
        }
        return "'" + raw.replace("'", "''") + "'"
    }

    /**
     * Splits a SQL script into executable statements respecting single/double quotes and `--` comments.
     */
    fun splitSqlStatements(sql: String): List<String> {
        val statements = mutableListOf<String>()
        val current = StringBuilder()
        var inSingle = false
        var inDouble = false
        var i = 0
        while (i < sql.length) {
            val ch = sql[i]
            val next = sql.getOrNull(i + 1)
            if (!inSingle && !inDouble && ch == '-' && next == '-') {
                while (i < sql.length && sql[i] != '\n') i++
                continue
            }
            if (ch == '\'' && !inDouble) {
                if (inSingle && next == '\'') {
                    current.append("''")
                    i += 2
                    continue
                }
                inSingle = !inSingle
                current.append(ch)
            } else if (ch == '"' && !inSingle) {
                inDouble = !inDouble
                current.append(ch)
            } else if (ch == ';' && !inSingle && !inDouble) {
                val stmt = current.toString().trim()
                if (stmt.isNotEmpty()) statements += stmt
                current.clear()
            } else {
                current.append(ch)
            }
            i++
        }
        val tail = current.toString().trim()
        if (tail.isNotEmpty()) statements += tail
        return statements
    }

    suspend fun executeQuery(dbFile: File, sql: String): SqliteQueryResult = withContext(Dispatchers.IO) {
        if (!dbFile.exists()) {
            return@withContext SqliteQueryResult(emptyList(), emptyList(), "ملف قاعدة البيانات غير موجود.", isError = true)
        }
        val statements = splitSqlStatements(sql)
        if (statements.isEmpty()) {
            return@withContext SqliteQueryResult(emptyList(), emptyList(), "أدخل استعلام SQL للتنفيذ.", isError = true)
        }
        val start = System.currentTimeMillis()
        try {
            SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                var lastResult: SqliteQueryResult? = null
                var executedCount = 0
                for (stmt in statements) {
                    val isQuery = stmt.startsWith("SELECT", true) ||
                        stmt.startsWith("PRAGMA", true) ||
                        stmt.startsWith("EXPLAIN", true) ||
                        stmt.startsWith("WITH", true)
                    if (isQuery) {
                        db.rawQuery(stmt, null).use { cursor ->
                            val cols = cursor.columnNames.toList()
                            val rows = mutableListOf<List<String>>()
                            var guard = 0
                            while (cursor.moveToNext() && guard++ < 250) {
                                val row = mutableListOf<String>()
                                for (i in cols.indices) {
                                    val v = when (cursor.getType(i)) {
                                        Cursor.FIELD_TYPE_NULL -> "NULL"
                                        Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(i).toString()
                                        Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(i).toString()
                                        Cursor.FIELD_TYPE_BLOB -> "[BLOB]"
                                        else -> cursor.getString(i) ?: ""
                                    }
                                    row += v
                                }
                                rows += row
                            }
                            executedCount++
                            val elapsed = System.currentTimeMillis() - start
                            lastResult = SqliteQueryResult(
                                columns = cols,
                                rows = rows,
                                message = "تم جلب ${rows.size} صفاً خلال ${elapsed}ms",
                                durationMs = elapsed,
                            )
                        }
                    } else {
                        db.execSQL(stmt)
                        executedCount++
                        val changes = scalarInt(db, "SELECT changes()")
                        val elapsed = System.currentTimeMillis() - start
                        val summary = if (statements.size > 1) {
                            "تم تنفيذ $executedCount أوامر SQL بنجاح خلال ${elapsed}ms"
                        } else if (changes > 0) {
                            "تم تنفيذ الاستعلام بنجاح ($changes صف متأثر) خلال ${elapsed}ms"
                        } else {
                            "تم تنفيذ الاستعلام بنجاح خلال ${elapsed}ms"
                        }
                        lastResult = SqliteQueryResult(
                            columns = emptyList(),
                            rows = emptyList(),
                            message = summary,
                            durationMs = elapsed,
                        )
                    }
                }
                lastResult ?: SqliteQueryResult(emptyList(), emptyList(), "تم التنفيذ بنجاح.")
            }
        } catch (e: Exception) {
            SqliteQueryResult(
                columns = emptyList(),
                rows = emptyList(),
                message = "خطأ SQL: ${e.message}",
                isError = true,
            )
        }
    }

    /**
     * Executes a full multi-statement SQL script against [dbFile] and captures detailed
     * per-statement results (all SELECT/PRAGMA tables + DDL/DML confirmations + errors)
     * for the Live SQL Preview environment.
     */
    suspend fun executeSqlScript(
        dbFile: File,
        sql: String,
        sourceLabel: String = "queries.sql",
        dbRelativePath: String = dbFile.name,
    ): SqlScriptExecutionPreview = withContext(Dispatchers.IO) {
        val totalStart = System.currentTimeMillis()
        if (!dbFile.exists()) {
            createDatabase(dbFile)
        }
        val statements = splitSqlStatements(sql)
        if (statements.isEmpty()) {
            return@withContext SqlScriptExecutionPreview(
                sourceLabel = sourceLabel,
                dbRelativePath = dbRelativePath,
                executedSql = sql,
                statements = listOf(
                    SqlStatementPreviewResult(
                        index = 1,
                        sql = sql.trim(),
                        isQuery = false,
                        message = "لا توجد أوامر SQL قابلة للتنفيذ في الملف.",
                        isError = true,
                    ),
                ),
                totalDurationMs = System.currentTimeMillis() - totalStart,
            )
        }

        val results = mutableListOf<SqlStatementPreviewResult>()
        try {
            SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                null,
                SQLiteDatabase.CREATE_IF_NECESSARY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
            ).use { db ->
                db.execSQL("PRAGMA foreign_keys = ON;")
                statements.forEachIndexed { idx, stmt ->
                    val stmtStart = System.currentTimeMillis()
                    val isQuery = stmt.startsWith("SELECT", true) ||
                        stmt.startsWith("PRAGMA", true) ||
                        stmt.startsWith("EXPLAIN", true) ||
                        stmt.startsWith("WITH", true)
                    try {
                        if (isQuery) {
                            db.rawQuery(stmt, null).use { cursor ->
                                val cols = cursor.columnNames.toList()
                                val rows = mutableListOf<List<String>>()
                                var guard = 0
                                while (cursor.moveToNext() && guard++ < 250) {
                                    val row = ArrayList<String>(cols.size)
                                    for (i in cols.indices) {
                                        val v = when (cursor.getType(i)) {
                                            Cursor.FIELD_TYPE_NULL -> "NULL"
                                            Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(i).toString()
                                            Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(i).toString()
                                            Cursor.FIELD_TYPE_BLOB -> "[BLOB]"
                                            else -> cursor.getString(i) ?: ""
                                        }
                                        row += v
                                    }
                                    rows += row
                                }
                                val elapsed = System.currentTimeMillis() - stmtStart
                                results += SqlStatementPreviewResult(
                                    index = idx + 1,
                                    sql = stmt,
                                    isQuery = true,
                                    columns = cols,
                                    rows = rows,
                                    durationMs = elapsed,
                                    message = "تم جلب ${rows.size} صف (${cols.size} عمود) خلال ${elapsed}ms",
                                )
                            }
                        } else {
                            db.execSQL(stmt)
                            val changes = scalarInt(db, "SELECT changes()")
                            val elapsed = System.currentTimeMillis() - stmtStart
                            val msg = if (changes > 0) {
                                "تم التنفيذ بنجاح ($changes صف متأثر) خلال ${elapsed}ms"
                            } else {
                                "تم التنفيذ بنجاح خلال ${elapsed}ms"
                            }
                            results += SqlStatementPreviewResult(
                                index = idx + 1,
                                sql = stmt,
                                isQuery = false,
                                affectedRows = changes,
                                durationMs = elapsed,
                                message = msg,
                            )
                        }
                    } catch (stmtErr: Exception) {
                        results += SqlStatementPreviewResult(
                            index = idx + 1,
                            sql = stmt,
                            isQuery = isQuery,
                            durationMs = System.currentTimeMillis() - stmtStart,
                            message = "خطأ SQL: ${stmtErr.message}",
                            isError = true,
                        )
                    }
                }
            }
        } catch (dbErr: Exception) {
            results += SqlStatementPreviewResult(
                index = results.size + 1,
                sql = sql.trim(),
                isQuery = false,
                durationMs = System.currentTimeMillis() - totalStart,
                message = "تعذر فتح قاعدة البيانات المحلية: ${dbErr.message}",
                isError = true,
            )
        }

        SqlScriptExecutionPreview(
            sourceLabel = sourceLabel,
            dbRelativePath = dbRelativePath,
            executedSql = sql,
            statements = results,
            totalDurationMs = System.currentTimeMillis() - totalStart,
        )
    }

    /**
     * Lightweight SQL formatter for quick readability inside the SQL Code Editor.
     */
    fun formatSqlScript(sql: String): String {
        val clauses = listOf(
            "SELECT", "FROM", "WHERE", "INNER JOIN", "LEFT JOIN", "RIGHT JOIN", "JOIN",
            "GROUP BY", "HAVING", "ORDER BY", "LIMIT", "OFFSET", "VALUES", "SET",
        )
        var out = sql.trim().replace(Regex("[ \\t]+"), " ")
        clauses.forEach { kw ->
            val regex = Regex("(?i)(?<!\\n)\\s+\\b${Regex.escape(kw)}\\b")
            out = out.replace(regex, "\n$kw")
        }
        return out.replace(Regex(";\\s*"), ";\n\n").trim()
    }

    /**
     * Executes real PHP PDO code against the project's SQLite database using the built-in PHP interpreter.
     */
    suspend fun executePhpPdoSnippet(
        projectRoot: File,
        phpCode: String,
    ): SqliteQueryResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val tempScript = File(projectRoot, ".pdo_console_tmp.php")
        try {
            tempScript.writeText(phpCode)
            val interpreter = PhpInterpreter(ConcurrentHashMap())
            val req = PhpHttpRequest(
                method = "GET",
                requestUri = "/.pdo_console_tmp.php",
                scriptPath = tempScript.absolutePath,
                queryParams = emptyMap(),
                postParams = emptyMap(),
                cookies = emptyMap(),
                headers = emptyMap(),
                rawBody = "",
                serverPort = 8080,
            )
            val exec = interpreter.executeScript(
                projectRoot = projectRoot,
                entryScript = tempScript,
                request = req,
                displayErrors = false,
            )
            val elapsed = System.currentTimeMillis() - start
            if (exec.errors.isNotEmpty()) {
                val errText = exec.errors.joinToString("\n") { it.message }
                SqliteQueryResult(
                    columns = emptyList(),
                    rows = emptyList(),
                    message = "خطأ PDO: $errText",
                    isError = true,
                    durationMs = elapsed,
                    rawPdoOutput = exec.body.takeIf { it.isNotBlank() },
                )
            } else {
                SqliteQueryResult(
                    columns = emptyList(),
                    rows = emptyList(),
                    message = "تم تنفيذ كود PHP PDO بنجاح خلال ${elapsed}ms",
                    isError = false,
                    durationMs = elapsed,
                    rawPdoOutput = exec.body.ifBlank { "(تم التنفيذ بدون مخرجات نصية)" },
                )
            }
        } catch (e: Exception) {
            SqliteQueryResult(
                columns = emptyList(),
                rows = emptyList(),
                message = "فشل تنفيذ PDO: ${e.message}",
                isError = true,
            )
        } finally {
            runCatching { tempScript.delete() }
        }
    }

    fun buildSqlForTemplate(template: PdoQueryTemplate, table: SqliteTableInfo?): String {
        val tbl = table?.name ?: "items"
        val editableCols = table?.columns?.filterNot { it.isPrimaryKey }?.takeIf { it.isNotEmpty() }
            ?: listOf(SqliteColumnInfo("name", "TEXT", true, false))
        val pkCol = table?.columns?.firstOrNull { it.isPrimaryKey }?.name ?: "id"

        return when (template) {
            PdoQueryTemplate.SELECT -> "SELECT * FROM \"$tbl\" ORDER BY \"$pkCol\" DESC LIMIT 50;"
            PdoQueryTemplate.INSERT -> {
                val names = editableCols.joinToString(", ") { "\"${it.name}\"" }
                val vals = editableCols.joinToString(", ") { col ->
                    if (col.type.equals("INTEGER", true) || col.type.equals("REAL", true)) "1" else "'قيمة تجريبية'"
                }
                "INSERT INTO \"$tbl\" ($names) VALUES ($vals);"
            }
            PdoQueryTemplate.UPDATE -> {
                val firstCol = editableCols.first()
                val sampleVal = if (firstCol.type.equals("INTEGER", true)) "1" else "'قيمة محدثة'"
                "UPDATE \"$tbl\" SET \"${firstCol.name}\" = $sampleVal WHERE \"$pkCol\" = 1;"
            }
            PdoQueryTemplate.DELETE -> "DELETE FROM \"$tbl\" WHERE \"$pkCol\" = 1;"
            PdoQueryTemplate.CREATE_TABLE -> """CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,
    email TEXT UNIQUE,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP
);"""
        }
    }

    fun buildPdoPhpCode(
        dbRelativePath: String,
        template: PdoQueryTemplate,
        table: SqliteTableInfo?,
    ): String {
        val d = "$"
        val tbl = table?.name ?: "items"
        val editableCols = table?.columns?.filterNot { it.isPrimaryKey }?.takeIf { it.isNotEmpty() }
            ?: listOf(SqliteColumnInfo("name", "TEXT", true, false))
        val pkCol = table?.columns?.firstOrNull { it.isPrimaryKey }?.name ?: "id"
        val header = """<?php
${d}pdo = new PDO('sqlite:' . __DIR__ . '/$dbRelativePath');
${d}pdo->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);
"""

        return when (template) {
            PdoQueryTemplate.SELECT -> header + """
${d}stmt = ${d}pdo->query('SELECT * FROM "$tbl" ORDER BY "$pkCol" DESC LIMIT 20');
${d}rows = ${d}stmt->fetchAll(PDO::FETCH_ASSOC);
echo json_encode(${d}rows, JSON_UNESCAPED_UNICODE | JSON_PRETTY_PRINT);
"""
            PdoQueryTemplate.INSERT -> {
                val names = editableCols.joinToString(", ") { it.name }
                val placeholders = editableCols.joinToString(", ") { ":${it.name}" }
                val binds = editableCols.joinToString(",\n") { col ->
                    val sample = if (col.type.equals("INTEGER", true)) "1" else "'عنصر جديد'"
                    "    ':${col.name}' => $sample"
                }
                header + """
${d}stmt = ${d}pdo->prepare('INSERT INTO "$tbl" ($names) VALUES ($placeholders)');
${d}stmt->execute([
$binds
]);
echo "تم الإدراج بنجاح! ID = " . ${d}pdo->lastInsertId();
"""
            }
            PdoQueryTemplate.UPDATE -> {
                val firstCol = editableCols.first()
                val sample = if (firstCol.type.equals("INTEGER", true)) "1" else "'قيمة محدثة'"
                header + """
${d}stmt = ${d}pdo->prepare('UPDATE "$tbl" SET ${firstCol.name} = :val WHERE $pkCol = :id');
${d}stmt->execute([
    ':val' => $sample,
    ':id' => 1
]);
echo "الصفوف المعدّلة: " . ${d}stmt->rowCount();
"""
            }
            PdoQueryTemplate.DELETE -> header + """
${d}stmt = ${d}pdo->prepare('DELETE FROM "$tbl" WHERE $pkCol = :id');
${d}stmt->execute([':id' => 1]);
echo "الصفوف المحذوفة: " . ${d}stmt->rowCount();
"""
            PdoQueryTemplate.CREATE_TABLE -> header + """
${d}pdo->exec("
    CREATE TABLE IF NOT EXISTS users (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        name TEXT NOT NULL,
        email TEXT,
        created_at TEXT DEFAULT CURRENT_TIMESTAMP
    )
");
echo "تم إنشاء جدول users بنجاح عبر PDO.";
"""
        }.trimIndent()
    }
}
