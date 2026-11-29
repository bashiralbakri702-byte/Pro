package com.example

import android.app.Application
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BlankProjectStarter
import com.example.ui.screens.DatabasePane
import com.example.ui.sqlite.SqliteColumnInfo
import com.example.ui.sqlite.SqliteInspectorHelper
import com.example.ui.sqlite.SqliteQueryHistoryEntry
import com.example.ui.sqlite.SqliteQueryHistoryStore
import com.example.ui.sqlite.SqliteStarterPreset
import com.example.ui.theme.PhpStudioTheme
import com.example.ui.viewmodel.PhpStudioViewModel
import com.example.ui.viewmodel.WorkspaceTab
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SqliteDatabaseManagerRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun pumpUntil(timeoutMs: Long = 6_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!predicate() && System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(25)
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
    }

    private fun createTempDbFile(name: String): File {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dir = File(app.cacheDir, "sqlite_mgr_test_${System.nanoTime()}").apply { mkdirs() }
        return File(dir, name)
    }

    @Test
    fun createsDatabasesWithStarterPresetsAndInspectsSummary() = runBlocking {
        val blogDb = createTempDbFile("blog.db")
        val createRes = SqliteInspectorHelper.createDatabaseWithPreset(blogDb, SqliteStarterPreset.BLOG_USERS)
        assertTrue(createRes.isSuccess)
        assertTrue(blogDb.exists())

        val summary = SqliteInspectorHelper.inspectDatabaseSummary(blogDb, "blog.db")
        assertEquals("blog.db", summary.relativePath)
        assertEquals(2, summary.tableCount)
        assertTrue(summary.fileSizeBytes > 0L)
        assertTrue(summary.sqliteVersion.isNotBlank())

        val tables = SqliteInspectorHelper.listTables(blogDb)
        val tableNames = tables.map { it.name }.toSet()
        assertTrue(tableNames.contains("users"))
        assertTrue(tableNames.contains("posts"))
        assertTrue(tables.first { it.name == "posts" }.createSql.contains("CREATE TABLE", ignoreCase = true))

        val emptyDb = createTempDbFile("empty.db")
        assertTrue(SqliteInspectorHelper.createDatabaseWithPreset(emptyDb, SqliteStarterPreset.EMPTY).isSuccess)
        assertEquals(0, SqliteInspectorHelper.inspectDatabaseSummary(emptyDb, "empty.db").tableCount)
    }

    @Test
    fun visualTableBrowserSupportsPaginationSortingFilteringAndRowCrud() = runBlocking {
        val shopDb = createTempDbFile("shop.db")
        assertTrue(SqliteInspectorHelper.createDatabaseWithPreset(shopDb, SqliteStarterPreset.SHOP_PRODUCTS).isSuccess)

        // Insert a 4th product with a NULL description/sku test via custom column + verify insertRow
        val insertRes = SqliteInspectorHelper.insertRow(
            dbFile = shopDb,
            tableName = "products",
            values = mapOf(
                "sku" to "PRD-999",
                "name" to "USB-C Dock",
                "price" to "199.50",
                "stock" to "8",
            ),
        )
        assertFalse(insertRes.isError)

        // 1. Pagination (3 rows total: 2 starter + 1 inserted, pageSize = 2 -> 2 pages)
        val page0 = SqliteInspectorHelper.browseTablePage(
            dbFile = shopDb,
            tableName = "products",
            page = 0,
            pageSize = 2,
            sortColumn = "price",
            sortAsc = true,
        )
        assertEquals(3L, page0.totalRows)
        assertEquals(2, page0.totalPages)
        assertEquals(2, page0.rows.size)
        assertTrue(page0.hasRowId)
        assertNotNull(page0.rows.first().rowId)

        val page1 = SqliteInspectorHelper.browseTablePage(
            dbFile = shopDb,
            tableName = "products",
            page = 1,
            pageSize = 2,
            sortColumn = "price",
            sortAsc = true,
        )
        assertEquals(1, page1.rows.size)
        val priceIdx = page0.columns.indexOfFirst { it.name == "price" }
        assertTrue(page0.rows.first().values[priceIdx].toDouble() <= page1.rows.last().values[priceIdx].toDouble())

        // 2. Descending sort check
        val descPage = SqliteInspectorHelper.browseTablePage(
            dbFile = shopDb,
            tableName = "products",
            page = 0,
            pageSize = 10,
            sortColumn = "price",
            sortAsc = false,
        )
        assertTrue(descPage.rows.first().values[priceIdx].toDouble() >= descPage.rows.last().values[priceIdx].toDouble())

        // 3. Parameterized live filter across columns
        val filtered = SqliteInspectorHelper.browseTablePage(
            dbFile = shopDb,
            tableName = "products",
            page = 0,
            pageSize = 10,
            filterQuery = "PRD-999",
        )
        assertEquals(1L, filtered.totalRows)
        assertEquals(1, filtered.rows.size)
        val dockRowId = filtered.rows.first().rowId!!

        // 4. Visual row update (including setting a nullable column to NULL)
        val addNoteCol = SqliteInspectorHelper.addColumn(
            dbFile = shopDb,
            tableName = "products",
            column = SqliteColumnInfo(name = "notes", type = "TEXT", notNull = false, isPrimaryKey = false),
        )
        assertFalse(addNoteCol.isError)

        val updateRes = SqliteInspectorHelper.updateRowByRowId(
            dbFile = shopDb,
            tableName = "products",
            rowId = dockRowId,
            values = mapOf("name" to "USB-C Pro Dock", "stock" to "15", "notes" to ""),
            nullColumns = setOf("notes"),
        )
        assertFalse(updateRes.isError)

        val afterUpdate = SqliteInspectorHelper.browseTablePage(
            dbFile = shopDb,
            tableName = "products",
            filterQuery = "USB-C Pro Dock",
        )
        assertEquals(1L, afterUpdate.totalRows)
        val notesIdx = afterUpdate.columns.indexOfFirst { it.name == "notes" }
        assertTrue(afterUpdate.rows.first().nullMask[notesIdx])
        assertEquals("NULL", afterUpdate.rows.first().values[notesIdx])

        // 5. Visual row delete
        val delRes = SqliteInspectorHelper.deleteRowByRowId(shopDb, "products", dockRowId)
        assertFalse(delRes.isError)
        val afterDelete = SqliteInspectorHelper.browseTablePage(shopDb, "products")
        assertEquals(2L, afterDelete.totalRows)
    }

    @Test
    fun schemaEvolutionMultiStatementSqlAndExportsWorkCorrectly() = runBlocking {
        val db = createTempDbFile("schema_ops.db")
        assertTrue(SqliteInspectorHelper.createDatabaseWithPreset(db, SqliteStarterPreset.EMPTY).isSuccess)

        // Multi-statement SQL respecting quoted semicolons and comments
        val multiSql = """
            -- Create custom table
            CREATE TABLE notes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                body TEXT
            );
            INSERT INTO notes (title, body) VALUES ('Hello; world', 'Line with "quotes", commas');
            INSERT INTO notes (title, body) VALUES ('Second', 'Plain text');
            SELECT id, title FROM notes ORDER BY id ASC;
        """.trimIndent()
        val statements = SqliteInspectorHelper.splitSqlStatements(multiSql)
        assertEquals(4, statements.size)

        val queryRes = SqliteInspectorHelper.executeQuery(db, multiSql)
        assertFalse(queryRes.isError)
        assertEquals(listOf("id", "title"), queryRes.columns)
        assertEquals(2, queryRes.rows.size)
        assertEquals("Hello; world", queryRes.rows[0][1])

        // CSV Export properly escapes quotes and commas
        val csv = SqliteInspectorHelper.exportTableCsv(db, "notes").getOrThrow()
        assertTrue(csv.startsWith("id,title,body"))
        assertTrue(csv.contains("\"Line with \"\"quotes\"\", commas\""))

        // SQL Dump Export contains CREATE TABLE and INSERT INTO
        val dump = SqliteInspectorHelper.exportDatabaseSqlDump(db).getOrThrow()
        assertTrue(dump.contains("CREATE TABLE notes"))
        assertTrue(dump.contains("INSERT INTO \"notes\""))

        // Rename, truncate, drop table
        assertFalse(SqliteInspectorHelper.renameTable(db, "notes", "archived_notes").isError)
        assertTrue(SqliteInspectorHelper.listTables(db).any { it.name == "archived_notes" })

        assertFalse(SqliteInspectorHelper.truncateTable(db, "archived_notes").isError)
        assertEquals(0L, SqliteInspectorHelper.browseTablePage(db, "archived_notes").totalRows)

        assertFalse(SqliteInspectorHelper.dropTable(db, "archived_notes").isError)
        assertTrue(SqliteInspectorHelper.listTables(db).isEmpty())
    }

    @Test
    fun databasePaneRendersVisualTableBrowserSchemaAndQueryTabs() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = PhpStudioViewModel(app)

        var createdId: String? = null
        viewModel.createBlankProject("SQLite UI Demo", BlankProjectStarter.BLANK_PHP, 8097) { id ->
            createdId = id
        }
        pumpUntil { createdId != null }
        assertNotNull(createdId)

        viewModel.openWorkspace(createdId!!, WorkspaceTab.DATABASE)
        pumpUntil { viewModel.workspace.value.project?.id == createdId }

        // Create a local SQLite database with the Tasks starter preset
        viewModel.createNewSqliteDatabaseWithPreset("tasks.db", SqliteStarterPreset.TASKS)
        pumpUntil {
            val s = viewModel.workspace.value
            s.selectedSqliteFile == "tasks.db" && (s.sqliteTablePage?.rows?.isNotEmpty() == true)
        }

        composeTestRule.setContent {
            PhpStudioTheme {
                val state by viewModel.workspace.collectAsState()
                DatabasePane(viewModel = viewModel, state = state)
            }
        }
        composeTestRule.waitForIdle()

        // 1. Visual Table Browser is active by default and shows data grid rows
        composeTestRule.onNodeWithTag("visual_table_browser_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("visual_table_data_grid").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("db_browser_row_0").performScrollTo().assertIsDisplayed()

        // 2. Switch to Schema Inspector tab
        composeTestRule.onNodeWithTag("db_tab_schema").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sqlite_schema_inspector_card").performScrollTo().assertIsDisplayed()

        // 3. Switch to SQL/PDO Query tab and execute a SELECT query
        composeTestRule.onNodeWithTag("db_tab_query").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("run_sql_btn").performScrollTo().performClick()
        pumpUntil {
            viewModel.workspace.value.sqlResult != null &&
                viewModel.workspace.value.sqliteQueryHistory.isNotEmpty()
        }
        composeTestRule.waitForIdle()

        assertTrue(composeTestRule.onAllNodesWithTag("sql_query_result_card").fetchSemanticsNodes().isNotEmpty())

        // 4. Open dedicated History tab inside SQL Query interface
        composeTestRule.onNodeWithTag("mode_query_history_chip").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("db_query_history_list").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("history_entry_card_0").performScrollTo().assertIsDisplayed()

        // 5. Edit past query -> switches back to SQL editor with query loaded
        val firstSavedQuery = viewModel.workspace.value.sqliteQueryHistory.first().query
        viewModel.onSqlInputChange("SELECT 1;")
        composeTestRule.onNodeWithTag("history_edit_btn_0").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(firstSavedQuery, viewModel.workspace.value.sqlInput)
        composeTestRule.onNodeWithTag("run_sql_btn").performScrollTo().assertIsDisplayed()

        // 6. Switch back to History tab, pin entry, and one-tap Re-run
        composeTestRule.onNodeWithTag("mode_query_history_chip").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("history_pin_btn_0").performScrollTo().performClick()
        pumpUntil { viewModel.workspace.value.sqliteQueryHistory.firstOrNull()?.isPinned == true }
        assertTrue(viewModel.workspace.value.sqliteQueryHistory.first().isPinned)

        composeTestRule.onNodeWithTag("history_rerun_btn_0").performScrollTo().performClick()
        pumpUntil { viewModel.workspace.value.sqlResult != null }
        composeTestRule.waitForIdle()
        assertTrue(composeTestRule.onAllNodesWithTag("sql_query_result_card").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun sqliteQueryHistoryStorePersistsDeduplicatesPinsAndClears() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val store = SqliteQueryHistoryStore(app)
        val projectId = "proj_hist_${System.nanoTime()}"
        val dbRel = "app.db"

        val e1 = SqliteQueryHistoryEntry(
            query = "SELECT * FROM users;",
            isPdo = false,
            isError = false,
            durationMs = 4L,
            summary = "2 rows",
            timestampMs = 1_000L,
        )
        val e2 = SqliteQueryHistoryEntry(
            query = "SELECT COUNT(*) FROM posts;",
            isPdo = false,
            isError = false,
            durationMs = 2L,
            summary = "1 row",
            timestampMs = 2_000L,
        )

        store.recordQuery(projectId, dbRel, e1)
        val afterSecond = store.recordQuery(projectId, dbRel, e2)
        assertEquals(2, afterSecond.size)
        assertEquals(e2.query, afterSecond.first().query)

        // Pin e1 -> pinned entry sorts first across fresh load
        val pinnedList = store.togglePin(projectId, dbRel, e1.id)
        assertTrue(pinnedList.first().isPinned)
        assertEquals(e1.query, pinnedList.first().query)

        // Re-running e1 deduplicates instead of duplicating, and keeps pinned state
        val afterRerun = store.recordQuery(projectId, dbRel, e1.copy(timestampMs = 3_000L, durationMs = 1L))
        assertEquals(2, afterRerun.size)
        assertTrue(afterRerun.first { it.query == e1.query }.isPinned)

        // Fresh store instance reloads persisted history from disk
        val reloaded = SqliteQueryHistoryStore(app).loadHistory(projectId, dbRel)
        assertEquals(2, reloaded.size)
        assertEquals(e1.query, reloaded.first().query)

        // Clear unpinned keeps pinned entries
        val keptPinned = store.clearHistory(projectId, dbRel, keepPinned = true)
        assertEquals(1, keptPinned.size)
        assertEquals(e1.query, keptPinned.first().query)

        // Delete remaining entry leaves empty history
        val afterDelete = store.deleteEntry(projectId, dbRel, keptPinned.first().id)
        assertTrue(afterDelete.isEmpty())
    }
}
