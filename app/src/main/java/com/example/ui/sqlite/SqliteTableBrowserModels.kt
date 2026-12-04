package com.example.ui.sqlite

import java.util.UUID

enum class SqliteStarterPreset(
    val title: String,
    val subtitle: String,
    val starterSqlStatements: List<String>,
) {
    EMPTY(
        title = "قاعدة فارغة",
        subtitle = "ملف SQLite نظيف بدون جداول مبدئية",
        starterSqlStatements = emptyList(),
    ),
    TASKS(
        title = "جدول مهام (items)",
        subtitle = "جدول items جاهز للتجربة مع صفين تجريبيين",
        starterSqlStatements = listOf(
            """CREATE TABLE IF NOT EXISTS items (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                status TEXT NOT NULL DEFAULT 'open',
                created_at TEXT DEFAULT CURRENT_TIMESTAMP
            );""".trimIndent(),
            "INSERT INTO items (title, status) VALUES ('تهيئة قاعدة البيانات المحلية', 'done');",
            "INSERT INTO items (title, status) VALUES ('ربط PHP PDO بالمشروع', 'open');",
        ),
    ),
    BLOG_USERS(
        title = "مستخدمون ومقالات",
        subtitle = "جداول users و posts مرتبطة بمفتاح خارجي",
        starterSqlStatements = listOf(
            """CREATE TABLE IF NOT EXISTS users (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                email TEXT UNIQUE NOT NULL,
                role TEXT DEFAULT 'member',
                created_at TEXT DEFAULT CURRENT_TIMESTAMP
            );""".trimIndent(),
            """CREATE TABLE IF NOT EXISTS posts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                user_id INTEGER NOT NULL,
                title TEXT NOT NULL,
                body TEXT,
                published INTEGER DEFAULT 1,
                created_at TEXT DEFAULT CURRENT_TIMESTAMP,
                FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
            );""".trimIndent(),
            "INSERT INTO users (name, email, role) VALUES ('أحمد المطور', 'ahmed@local.test', 'admin');",
            "INSERT INTO posts (user_id, title, body, published) VALUES (1, 'مرحباً بـ SQLite و PHP', 'تم إنشاء قاعدة البيانات المحلية بنجاح.', 1);",
        ),
    ),
    SHOP_PRODUCTS(
        title = "متجر ومنتجات",
        subtitle = "جداول categories و products لإدارة المخزون والأسعار",
        starterSqlStatements = listOf(
            """CREATE TABLE IF NOT EXISTS categories (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL UNIQUE
            );""".trimIndent(),
            """CREATE TABLE IF NOT EXISTS products (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                category_id INTEGER,
                name TEXT NOT NULL,
                price REAL NOT NULL DEFAULT 0.0,
                stock INTEGER NOT NULL DEFAULT 0,
                sku TEXT,
                FOREIGN KEY (category_id) REFERENCES categories(id)
            );""".trimIndent(),
            "INSERT INTO categories (name) VALUES ('إلكترونيات'), ('برمجيات');",
            "INSERT INTO products (category_id, name, price, stock, sku) VALUES (1, 'لوحة مفاتيح ميكانيكية', 79.99, 14, 'KB-001');",
            "INSERT INTO products (category_id, name, price, stock, sku) VALUES (2, 'قالب PHP احترافي', 29.50, 50, 'PHP-100');",
        ),
    ),
}

data class SqliteDatabaseSummary(
    val relativePath: String,
    val fileSizeBytes: Long,
    val tableCount: Int,
    val viewCount: Int,
    val indexCount: Int,
    val sqliteVersion: String = "3.x",
    val pageSize: Int = 4096,
)

data class SqliteTableRow(
    val rowId: Long?,
    val values: List<String>,
    val nullMask: List<Boolean>,
)

data class SqliteTablePage(
    val tableName: String,
    val columns: List<SqliteColumnInfo>,
    val rows: List<SqliteTableRow>,
    val totalRows: Long,
    val page: Int,
    val pageSize: Int,
    val sortColumn: String? = null,
    val sortAsc: Boolean = true,
    val filterQuery: String = "",
    val durationMs: Long = 0L,
    val hasRowId: Boolean = true,
    val errorMessage: String? = null,
) {
    val totalPages: Int
        get() = if (totalRows <= 0L) 1 else (((totalRows - 1L) / pageSize.coerceAtLeast(1)) + 1L).toInt()
}

data class SqliteQueryHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val query: String,
    val isPdo: Boolean,
    val isError: Boolean,
    val durationMs: Long,
    val summary: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val dbFile: String = "",
    val isPinned: Boolean = false,
)

enum class WorkspacePreviewMode(val label: String) {
    WEB("معاينة الويب"),
    SQL("معاينة SQL"),
}

data class SqlStatementPreviewResult(
    val index: Int,
    val sql: String,
    val isQuery: Boolean,
    val columns: List<String> = emptyList(),
    val rows: List<List<String>> = emptyList(),
    val affectedRows: Int = 0,
    val durationMs: Long = 0L,
    val message: String = "",
    val isError: Boolean = false,
)

data class SqlScriptExecutionPreview(
    val sourceLabel: String,
    val dbRelativePath: String,
    val executedSql: String,
    val statements: List<SqlStatementPreviewResult>,
    val totalDurationMs: Long,
    val timestampMs: Long = System.currentTimeMillis(),
) {
    val hasErrors: Boolean
        get() = statements.any { it.isError }

    val successCount: Int
        get() = statements.count { !it.isError }

    val resultSetCount: Int
        get() = statements.count { !it.isError && it.columns.isNotEmpty() }
}

