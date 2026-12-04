package com.example

import android.app.Application
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BlankProjectStarter
import com.example.php.engine.ServerRuntimeState
import com.example.ui.screens.ProjectsHubScreen
import com.example.ui.screens.WorkspaceScreen
import com.example.ui.theme.PhpStudioTheme
import com.example.ui.viewmodel.PhpStudioViewModel
import com.example.ui.viewmodel.WorkspaceTab
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NoAiEditionRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun pumpUntil(timeoutMs: Long = 5_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!predicate() && System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(25)
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
    }

    @Test
    fun defaultBuildRestoresProAiEnabled() {
        assertTrue("Default build must keep ProAi enabled", AppFeatures.isProAiEnabled)
    }

    @Test
    fun proAiModeShowsProAiControlsInHub() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = PhpStudioViewModel(app)

        composeTestRule.setContent {
            PhpStudioTheme {
                ProjectsHubScreen(
                    viewModel = vm,
                    aiViewModel = null,
                    codeContext = null,
                    projects = emptyList(),
                    serverState = ServerRuntimeState.Stopped,
                    isImporting = false,
                    proAiEnabled = true,
                    onOpenWorkspace = { _, _ -> },
                    onOpenRemoteServers = {},
                    onOpenAiBuilder = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("open_ai_builder_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("liquid_nav_item_PRO_AI").assertIsDisplayed()
    }

    @Test
    fun noAiModeHidesAllProAiControlsInHubWhileKeepingCoreFeatures() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = PhpStudioViewModel(app)

        composeTestRule.setContent {
            PhpStudioTheme {
                ProjectsHubScreen(
                    viewModel = vm,
                    aiViewModel = null,
                    codeContext = null,
                    projects = emptyList(),
                    serverState = ServerRuntimeState.Stopped,
                    isImporting = false,
                    proAiEnabled = false,
                    onOpenWorkspace = { _, _ -> },
                    onOpenRemoteServers = {},
                    onOpenAiBuilder = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        // ProAi banner, shortcut tile, and floating nav item are completely hidden
        assertTrue(composeTestRule.onAllNodesWithTag("hub_ai_builder_card").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("open_ai_builder_btn").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("liquid_nav_item_PRO_AI").fetchSemanticsNodes().isEmpty())

        // All core features remain visible and balanced
        composeTestRule.onNodeWithTag("home_centered_shortcuts_deck").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hero_open_projects_tile_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_blank_project_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hero_new_template_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hero_open_backup_btn").assertIsDisplayed()

        // Opening Create Sheet hides sheet_ai_builder_btn while showing sheet_blank_project_btn
        composeTestRule.onNodeWithTag("add_project_fab").performClick()
        composeTestRule.waitForIdle()
        assertTrue(composeTestRule.onAllNodesWithTag("sheet_ai_builder_btn").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithTag("sheet_blank_project_btn").assertIsDisplayed()
    }

    @Test
    fun noAiModeHidesWorkspaceProAiButtonWhileKeepingEditorAndTools() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = PhpStudioViewModel(app)
        var createdId: String? = null
        vm.createBlankProject("Friend Project", BlankProjectStarter.BLANK_PHP, 8098) { id ->
            createdId = id
        }
        pumpUntil { createdId != null }
        val projectId = requireNotNull(createdId)
        vm.openWorkspace(projectId, WorkspaceTab.EDITOR)
        pumpUntil { vm.workspace.value.activeFilePath == "index.php" }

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
                    proAiEnabled = false,
                )
            }
        }
        composeTestRule.waitForIdle()

        // Top bar ProAi button is hidden
        assertTrue(composeTestRule.onAllNodesWithTag("workspace_ai_builder_btn").fetchSemanticsNodes().isEmpty())
        // Core editor & server actions stay visible
        composeTestRule.onNodeWithTag("zen_mode_toggle_btn").assertIsDisplayed()
    }
}
