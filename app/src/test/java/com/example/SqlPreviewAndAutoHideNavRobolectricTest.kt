package com.example

import android.app.Application
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BlankProjectStarter
import com.example.php.engine.ServerRuntimeState
import com.example.ui.screens.WorkspaceScreen
import com.example.ui.screens.WorkspaceScrollNavController
import com.example.ui.sqlite.SqliteInspectorHelper
import com.example.ui.sqlite.WorkspacePreviewMode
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
class SqlPreviewAndAutoHideNavRobolectricTest {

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

    @Test
    fun scrollNavControllerAutoHidesOnScrollDownAndShowsOnScrollUp() {
        val controller = WorkspaceScrollNavController(hideThresholdPx = 30f, showThresholdPx = 15f)
        assertTrue("Nav bar starts visible", controller.isNavVisible)

        // Small jitter below threshold keeps nav visible
        controller.onScrollDelta(-10f)
        assertTrue("Small downward scroll stays visible", controller.isNavVisible)

        // Crossing downward threshold hides nav bar
        controller.onScrollDelta(-25f)
        assertFalse("Scrolling down past threshold hides nav bar", controller.isNavVisible)

        // Scrolling upward reveals nav bar
        controller.onScrollDelta(20f)
        assertTrue("Scrolling up past threshold reveals nav bar", controller.isNavVisible)

        // WebView scroll coordinates (increasing scrollY = scroll down)
        controller.onWebViewScroll(scrollY = 120, oldScrollY = 60)
        assertFalse("WebView scroll down hides nav bar", controller.isNavVisible)

        controller.onWebViewScroll(scrollY = 80, oldScrollY = 120)
        assertTrue("WebView scroll up reveals nav bar", controller.isNavVisible)

        // Tab switch always restores visibility
        controller.hide()
        assertFalse(controller.isNavVisible)
        controller.resetForTabChange()
        assertTrue("Switching tabs restores nav bar visibility", controller.isNavVisible)
    }

    @Test
    fun executeSqlScriptRunsMultipleStatementsAndCapturesResultTables() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dbFile = File(app.cacheDir, "test_sql_preview_${System.currentTimeMillis()}.db")
        try {
            val script = """
                CREATE TABLE heroes (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, score INTEGER);
                INSERT INTO heroes (name, score) VALUES ('Ali', 95), ('Sara', 100);
                SELECT name, score FROM heroes ORDER BY score DESC;
            """.trimIndent()

            val preview = SqliteInspectorHelper.executeSqlScript(
                dbFile = dbFile,
                sql = script,
                sourceLabel = "queries.sql",
                dbRelativePath = dbFile.name,
            )

            assertFalse("Multi-statement SQL script should succeed", preview.hasErrors)
            assertEquals(3, preview.statements.size)
            assertEquals(1, preview.resultSetCount)
            val selectResult = preview.statements.last()
            assertEquals(listOf("name", "score"), selectResult.columns)
            assertEquals(2, selectResult.rows.size)
            assertEquals(listOf("Sara", "100"), selectResult.rows[0])

            val formatted = SqliteInspectorHelper.formatSqlScript("SELECT id, name FROM heroes WHERE score > 50 ORDER BY score DESC;")
            assertTrue(formatted.contains("\nFROM"))
            assertTrue(formatted.contains("\nWHERE"))
            assertTrue(formatted.contains("\nORDER BY"))
        } finally {
            dbFile.delete()
        }
    }

    @Test
    fun sqlPlaygroundShowsSqlEditorBarAndRunsIntoLiveSqlPreview() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = PhpStudioViewModel(app)
        var createdId: String? = null
        vm.createBlankProject("SQL Local Env", BlankProjectStarter.SQL_PLAYGROUND, 8099) { id ->
            createdId = id
        }
        pumpUntil { createdId != null }
        val projectId = requireNotNull(createdId)
        vm.openWorkspace(projectId, WorkspaceTab.EDITOR)
        pumpUntil { vm.workspace.value.activeFilePath == "queries.sql" }

        composeTestRule.setContent {
            PhpStudioTheme {
                val state by vm.workspace.collectAsState()
                WorkspaceScreen(
                    projectId = projectId,
                    initialTab = WorkspaceTab.EDITOR,
                    viewModel = vm,
                    workspaceState = state,
                    logs = emptyList(),
                    remoteProfiles = emptyList(),
                    serverState = ServerRuntimeState.Stopped,
                    onBackToProjects = {},
                    onOpenRemoteManager = {},
                    onOpenAiBuilder = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        // SQL editor toolbar is displayed for queries.sql
        composeTestRule.onNodeWithTag("sql_editor_action_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("editor_run_sql_btn").assertIsDisplayed()

        // Running SQL executes queries.sql against local.db and opens Live SQL Preview
        composeTestRule.onNodeWithTag("editor_run_sql_btn").performClick()
        pumpUntil {
            val st = vm.workspace.value
            st.activeTab == WorkspaceTab.PREVIEW &&
                st.previewMode == WorkspacePreviewMode.SQL &&
                st.sqlScriptPreview != null &&
                !st.isSqlPreviewRunning
        }
        composeTestRule.waitForIdle()

        val preview = vm.workspace.value.sqlScriptPreview
        assertNotNull("Live SQL preview result should be populated", preview)
        assertFalse("Starter SQL script should execute without errors", preview!!.hasErrors)
        assertTrue("Starter script should produce at least 2 result sets", preview.resultSetCount >= 2)

        composeTestRule.onNodeWithTag("preview_mode_sql_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sql_live_preview_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sql_preview_summary_card").assertIsDisplayed()
    }
}
