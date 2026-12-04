package com.example

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BlankProjectStarter
import com.example.php.engine.PhpHttpRequest
import com.example.php.engine.PhpInterpreter
import com.example.php.engine.ServerRuntimeState
import com.example.ui./*  */editor.CodeEditorConfig
import com.example.ui.editor.CodeEditorView
import com.example.ui.editor.CodeIntelligenceEngine
import com.example.ui.editor.CodeLanguage
import com.example.ui.editor.CompletionKind
import com.example.ui.editor.LineEditOperations
import com.example.ui.editor.MultiLanguageLinter
import com.example.ui.screens.WorkspaceScreen
import com.example.ui.theme.PhpStudioTheme
import com.example.ui.viewmodel.PhpStudioViewModel
import com.example.ui.viewmodel.WorkspaceTab
import com.example.ui.viewmodel.WorkspaceUiState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EditorAndPreviewCrashReproTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun typingDollarAfterPhpTagDoesNotCrashCodeEditorView() {
        var tfv by mutableStateOf(TextFieldValue("<?php\n\n", TextRange(6)))

        composeTestRule.setContent {
            PhpStudioTheme {
                CodeEditorView(
                    value = tfv,
                    onValueChange = { tfv = it },
                    language = CodeLanguage.PHP,
                    config = CodeEditorConfig(),
                )
            }
        }
        composeTestRule.waitForIdle()

        // Simulate typing '$' on line 2 right after "<?php\n"
        tfv = TextFieldValue("<?php\n$\n", TextRange(7))
        composeTestRule.waitForIdle()

        // Simulate typing variable name and assignment at end of text
        tfv = TextFieldValue("<?php\n\$user = 'ali';", TextRange(19))
        composeTestRule.waitForIdle()

        assertTrue(tfv.text.contains("\$user"))
    }

    @Test
    fun typingViaComposeInputOnLine2WithDollarDoesNotCrash() {
        var tfv by mutableStateOf(TextFieldValue("<?php\n\n", TextRange(6)))

        composeTestRule.setContent {
            PhpStudioTheme {
                CodeEditorView(
                    value = tfv,
                    onValueChange = { tfv = it },
                    language = CodeLanguage.PHP,
                    config = CodeEditorConfig(),
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("code_editor_input").performTextInput("$")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("code_editor_input").performTextInput("name = 1;")
        composeTestRule.waitForIdle()

        assertTrue(tfv.text.contains("\$name"))
    }

    @Test
    fun minimapWithSub28PxAndZeroHeightDoesNotCrash() {
        val tfv = TextFieldValue("<?php\n\$\n", TextRange(7))
        var containerHeight by mutableStateOf(4.dp)

        composeTestRule.setContent {
            PhpStudioTheme {
                Box(modifier = Modifier.width(360.dp).height(containerHeight)) {
                    CodeEditorView(
                        value = tfv,
                        onValueChange = {},
                        language = CodeLanguage.PHP,
                        config = CodeEditorConfig(showMinimap = true, showStatusBar = false),
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        containerHeight = 0.dp
        composeTestRule.waitForIdle()

        containerHeight = 16.dp
        composeTestRule.waitForIdle()
    }

    @Test
    fun switchingFromEditorToPreviewWithUrlAndWithoutUrlDoesNotCrash() {
        var activeTab by mutableStateOf(WorkspaceTab.EDITOR)
        var previewUrl by mutableStateOf("http://127.0.0.1:8080/index.php")
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = PhpStudioViewModel(app)
        val project = runBlocking {
            vm.storage.createBlankProject("Blank PHP Test", BlankProjectStarter.BLANK_PHP, 8089)
        }

        val baseState = WorkspaceUiState(
            project = project,
            activeTab = WorkspaceTab.EDITOR,
            openTabs = listOf("index.php"),
            activeFilePath = "index.php",
            editorText = "<?php\n\n",
            previewUrl = previewUrl,
        )

        composeTestRule.setContent {
            PhpStudioTheme {
                WorkspaceScreen(
                    projectId = project.id,
                    initialTab = activeTab,
                    viewModel = vm,
                    workspaceState = baseState.copy(activeTab = activeTab, previewUrl = previewUrl),
                    logs = emptyList(),
                    remoteProfiles = emptyList(),
                    serverState = ServerRuntimeState.Running(project.id, 8089, "http://127.0.0.1:8089"),
                    onBackToProjects = {},
                    onOpenRemoteManager = {},
                    onOpenAiBuilder = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        // Switch from EDITOR -> PREVIEW (with active previewUrl -> mounts WebView)
        activeTab = WorkspaceTab.PREVIEW
        composeTestRule.waitForIdle()

        // Switch PREVIEW -> EDITOR -> PREVIEW (with blank previewUrl -> mounts server stopped card)
        activeTab = WorkspaceTab.EDITOR
        composeTestRule.waitForIdle()

        previewUrl = ""
        activeTab = WorkspaceTab.PREVIEW
        composeTestRule.waitForIdle()

        // Switch through remaining tabs
        activeTab = WorkspaceTab.CONSOLE
        composeTestRule.waitForIdle()
        activeTab = WorkspaceTab.DATABASE
        composeTestRule.waitForIdle()
        activeTab = WorkspaceTab.SETTINGS
        composeTestRule.waitForIdle()
    }

    @Test
    fun blankPhpProjectRtlTypingDollarAndSwitchingToPreviewViaViewModelDoesNotCrash() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = PhpStudioViewModel(app)
        val project = runBlocking {
            val created = vm.storage.createBlankProject("Blank RTL PHP", BlankProjectStarter.BLANK_PHP, 8091)
            com.example.data.local.AppDatabase.getInstance(app).projectDao().insertProject(created)
            created
        }

        try {
            composeTestRule.setContent {
                val wsState by vm.workspace.collectAsState()
                val logs by vm.workspaceLogs.collectAsState()
                val profiles by vm.remoteProfiles.collectAsState()
                val srvState by vm.serverState.collectAsState()

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    PhpStudioTheme {
                        WorkspaceScreen(
                            projectId = project.id,
                            initialTab = WorkspaceTab.EDITOR,
                            viewModel = vm,
                            workspaceState = wsState,
                            logs = logs,
                            remoteProfiles = profiles,
                            serverState = srvState,
                            onBackToProjects = {},
                            onOpenRemoteManager = {},
                            onOpenAiBuilder = {},
                        )
                    }
                }
            }

            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                vm.workspace.value.activeFilePath == "index.php"
            }
            composeTestRule.waitForIdle()

            // Type '$' on line 2 and variable declaration
            vm.onEditorTextChange("<?php\n\$\n")
            composeTestRule.waitForIdle()

            vm.onEditorTextChange("<?php\n\$greeting = 'مرحبا';\necho \$greeting;\n")
            composeTestRule.waitForIdle()

            // Switch directly to Preview tab (triggers auto-save + async local server start + WebView mount)
            vm.selectTab(WorkspaceTab.PREVIEW)
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                vm.workspace.value.activeTab == WorkspaceTab.PREVIEW
            }
            composeTestRule.waitForIdle()

            // Trigger Save & Run as well
            vm.saveAndRun()
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()

            // Return to Editor and switch back to Preview again (exercises WebView onRelease + re-mount)
            vm.selectTab(WorkspaceTab.EDITOR)
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()

            vm.selectTab(WorkspaceTab.PREVIEW)
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()

            assertEquals(WorkspaceTab.PREVIEW, vm.workspace.value.activeTab)
        } finally {
            vm.toggleServerRunning()
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
        }
    }

    @Test
    fun lineEditOperationsAndCodeIntelligenceHandleCursorZeroAndReversedSelection() {
        val leadingNewlineAtZero = TextFieldValue("\n<?php\n\$x = 1;", TextRange(0))

        val commented = LineEditOperations.toggleLineComment(leadingNewlineAtZero, CodeLanguage.PHP)
        assertTrue(commented.text.startsWith("// "))

        val duplicated = LineEditOperations.duplicateCurrentLine(leadingNewlineAtZero)
        assertTrue(duplicated.text.startsWith("\n\n"))

        val deleted = LineEditOperations.deleteCurrentLine(leadingNewlineAtZero)
        assertEquals("<?php\n\$x = 1;", deleted.text)

        val completionsAtZero = CodeIntelligenceEngine.getCompletions(
            text = "\n<?php\n\$user = 1;",
            cursorOffset = 0,
            language = CodeLanguage.PHP,
        )
        assertTrue(completionsAtZero.isEmpty())

        // Test reversed selection in applyCompletion
        val reversed = TextFieldValue("<?php\n\$name = 1;", TextRange(start = 11, end = 6))
        val completions = CodeIntelligenceEngine.getCompletions(
            text = "<?php\n\$",
            cursorOffset = 7,
            language = CodeLanguage.PHP,
        )
        assertTrue(completions.isNotEmpty())
        val applied = CodeIntelligenceEngine.applyCompletion(reversed, completions.first())
        assertTrue(applied.text.isNotEmpty())
        assertTrue(applied.selection.start in 0..applied.text.length)
    }

    @Test
    fun multiLanguageLinterHandlesLoneDollarWithoutCrashing() {
        val samples = listOf(
            "<?php\n$",
            "<?php\n$\n",
            "<?php\n\$",
            "<?php\n\$a",
            "<?php\n\$a =",
            "<?php\n\$\$",
            "<?php\n\"\${\"",
        )
        samples.forEach { sample ->
            MultiLanguageLinter.analyze(sample, CodeLanguage.PHP)
        }
    }

    @Test
    fun phpStrPadWithLargeInputDoesNotThrowCoerceInEmptyRange() {
        val tempDir = Files.createTempDirectory("php_str_pad_test").toFile()
        try {
            val indexFile = File(tempDir, "index.php")
            indexFile.writeText(
                """<?php
                ${'$'}big = str_repeat('aaaaaaaaaa', 7000);
                ${'$'}padded = str_pad(${'$'}big, 10, '0');
                echo strlen(${'$'}padded);
                """.trimIndent(),
            )
            val interpreter = PhpInterpreter(ConcurrentHashMap())
            val req = PhpHttpRequest(
                method = "GET",
                requestUri = "/index.php",
                scriptPath = indexFile.absolutePath,
                queryParams = emptyMap(),
                postParams = emptyMap(),
                cookies = emptyMap(),
                headers = emptyMap(),
                rawBody = "",
                serverPort = 8080,
            )
            val result = interpreter.executeScript(tempDir, indexFile, req, displayErrors = true)
            assertEquals(200, result.statusCode)
            assertTrue(result.errors.isEmpty())
            assertEquals("70000", result.body)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
