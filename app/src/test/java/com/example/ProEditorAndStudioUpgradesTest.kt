package com.example

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BlankProjectStarter
import com.example.data.local.DiffLineKind
import com.example.data.local.FullBackupArchiveManager
import com.example.data.local.LocalHistoryAndBookmarksStore
import com.example.data.local.PhpProjectEntity
import com.example.data.local.ProjectStorageManager
import com.example.data.local.RemoteServerProfileEntity
import com.example.php.engine.ServerRuntimeState
import com.example.ui.editor.CodeLanguage
import com.example.ui.editor.EditorThemeId
import com.example.ui.editor.EditorThemeRegistry
import com.example.ui.editor.SmartEditingEngine
import androidx.compose.ui.test.assertTextContains
import com.example.ai.AiProjectBuilderViewModel
import com.example.ai.GeneratedPhpProject
import com.example.ai.GeneratedProjectFile
import com.example.ai.ProAiAttachmentProcessor
import com.example.ai.ProAiCodeContext
import com.example.ai.ProAiContextSuggestionEngine
import com.example.ai.ProAiExportHelper
import com.example.ui.editor.CodeIntelligenceEngine
import com.example.ui.editor.CustomLanguagePackStore
import com.example.ui.editor.DiagnosticSeverity
import com.example.ui.editor.EditorDiagnostic
import com.example.ui.screens.ALL_PROGRAMMING_ORB_SYMBOLS
import com.example.ui.screens.AiProjectBuilderScreen
import com.example.ui.screens.FloatingShortcutOrbOverlay
import com.example.ui.screens.ProjectsHubScreen
import com.example.ui.screens.WorkspaceScreen
import com.example.ui.theme.AppUiThemeMode
import com.example.ui.theme.PhpStudioTheme
import com.example.ui.viewmodel.AutoSaveStatus
import com.example.ui.viewmodel.PhpStudioViewModel
import com.example.ui.viewmodel.WorkspaceTab
import kotlinx.coroutines.delay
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
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProEditorAndStudioUpgradesTest {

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
    fun smartEditingAutoClosesBracketsQuotesAndHtmlTags() {
        // 1. Auto-close '('
        val prevParen = TextFieldValue("echo ", TextRange(5))
        val typedParen = TextFieldValue("echo (", TextRange(6))
        val closedParen = SmartEditingEngine.processSmartEdit(prevParen, typedParen, CodeLanguage.PHP, true)
        assertEquals("echo ()", closedParen.text)
        assertEquals(TextRange(6), closedParen.selection)

        // 2. Skip-over existing closing ')'
        val typedClose = TextFieldValue("echo ())", TextRange(7))
        val skipped = SmartEditingEngine.processSmartEdit(closedParen, typedClose, CodeLanguage.PHP, true)
        assertEquals("echo ()", skipped.text)
        assertEquals(TextRange(7), skipped.selection)

        // 3. Selection wrap with quotes
        val prevSel = TextFieldValue("echo hello;", TextRange(5, 10))
        val typedQuote = TextFieldValue("echo \";", TextRange(6))
        val wrapped = SmartEditingEngine.processSmartEdit(prevSel, typedQuote, CodeLanguage.PHP, true)
        assertEquals("echo \"hello\";", wrapped.text)
        assertEquals(TextRange(6, 11), wrapped.selection)

        // 4. HTML tag auto-close for non-void tag, skip void tag <br>
        val prevHtml = TextFieldValue("<div", TextRange(4))
        val typedGt = TextFieldValue("<div>", TextRange(5))
        val closedHtml = SmartEditingEngine.processSmartEdit(prevHtml, typedGt, CodeLanguage.HTML, true)
        assertEquals("<div></div>", closedHtml.text)
        assertEquals(TextRange(5), closedHtml.selection)

        val prevVoid = TextFieldValue("<br", TextRange(3))
        val typedVoidGt = TextFieldValue("<br>", TextRange(4))
        val notClosedVoid = SmartEditingEngine.processSmartEdit(prevVoid, typedVoidGt, CodeLanguage.HTML, true)
        assertEquals("<br>", notClosedVoid.text)
    }

    @Test
    fun smartOccurrenceHighlightAndWholeFileRenameAreTokenExact() {
        val code = """
            <?php
            ${'$'}user = 'Ali';
            ${'$'}userId = 42;
            echo ${'$'}user . ' #' . ${'$'}userId;
            ${'$'}user = strtoupper(${'$'}user);
        """.trimIndent()

        val cursorOnUser = code.indexOf("\$user =") + 2
        val occ = SmartEditingEngine.findOccurrencesAtCursor(code, cursorOnUser, CodeLanguage.PHP)
        assertNotNull(occ)
        assertEquals("\$user", occ!!.symbol)
        // Must match the 4 exact occurrences of $user and NOT match $userId
        assertEquals(4, occ.ranges.size)

        val renamed = SmartEditingEngine.renameAllOccurrences(
            text = code,
            oldSymbol = "\$user",
            rawNewSymbol = "memberName",
            currentCursor = cursorOnUser,
        )
        assertNotNull(renamed)
        assertEquals(4, renamed!!.replacedCount)
        assertTrue(renamed.updatedText.contains("\$memberName = 'Ali';"))
        assertTrue(renamed.updatedText.contains("\$userId = 42;"))
        assertFalse(renamed.updatedText.contains("\$user ="))
    }

    @Test
    fun localHistorySnapshotsDiffAndBookmarksPersistCleanly(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val projId = "meta_test_${System.currentTimeMillis()}"
        val store = LocalHistoryAndBookmarksStore(app)

        // Bookmarks persistence
        store.saveBookmarks(projId, "index.php", setOf(3, 12, 25))
        val reloaded = LocalHistoryAndBookmarksStore(app).loadBookmarks(projId, "index.php")
        assertEquals(setOf(3, 12, 25), reloaded)

        // Snapshots & deduplication
        val v1 = "<?php\n\$a = 1;\necho \$a;\n"
        val v2 = "<?php\n\$a = 2;\n\$b = 3;\necho \$a + \$b;\n"
        store.recordSnapshot(projId, "index.php", v1, label = "v1", force = true)
        // Duplicate consecutive content should not create redundant entry
        store.recordSnapshot(projId, "index.php", v1, label = "dup", force = false)
        store.recordSnapshot(projId, "index.php", v2, label = "v2", force = true)

        val list = store.loadSnapshots(projId, "index.php")
        assertEquals(2, list.size)
        assertEquals(v2, list.first().content)

        // Visual line diff accuracy
        val diff = LocalHistoryAndBookmarksStore.computeLineDiff(v1, v2)
        assertTrue(diff.any { it.kind == DiffLineKind.UNCHANGED && it.text == "<?php" })
        assertTrue(diff.any { it.kind == DiffLineKind.REMOVED && it.text == "\$a = 1;" })
        assertTrue(diff.any { it.kind == DiffLineKind.ADDED && it.text == "\$a = 2;" })
        assertTrue(diff.any { it.kind == DiffLineKind.ADDED && it.text == "\$b = 3;" })
    }

    @Test
    fun fullBackupArchiveRoundTripAndZipSlipRejection(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val storage = ProjectStorageManager(app)
        val metaStore = LocalHistoryAndBookmarksStore(app)
        val manager = FullBackupArchiveManager(app, storage, metaStore)

        // Seed a project and remote profile
        val srcId = "backup_src_${System.currentTimeMillis()}"
        val srcDir = storage.createProjectDir(srcId)
        storage.writeFileText(srcDir.absolutePath, "index.php", "<?php echo 'Backup Works!'; ?>")
        val projectEntity = PhpProjectEntity(
            id = srcId,
            name = "Backup Test Project",
            rootPath = srcDir.absolutePath,
            entryFile = "index.php",
            port = 8091,
            fileCount = 1,
        )
        metaStore.saveBookmarks(srcId, "index.php", setOf(1))
        val remoteProfile = RemoteServerProfileEntity(
            id = "remote_test_${System.currentTimeMillis()}",
            name = "Test VPS",
            baseUrl = "https://example.test",
        )

        val backupZip = File(app.cacheDir, "full_backup_test_${System.currentTimeMillis()}.zip")
        val exportResult = manager.exportAllToUri(
            targetUri = Uri.fromFile(backupZip),
            projects = listOf(projectEntity),
            remoteProfiles = listOf(remoteProfile),
        )
        assertTrue("Export failed: ${exportResult.exceptionOrNull()}", exportResult.isSuccess)
        assertTrue(backupZip.exists() && backupZip.length() > 0)

        val restoredProjects = mutableListOf<PhpProjectEntity>()
        val restoredProfiles = mutableListOf<RemoteServerProfileEntity>()
        val restoreResult = manager.restoreFromUri(
            sourceUri = Uri.fromFile(backupZip),
            onPersistProject = { restoredProjects.add(it) },
            onPersistRemoteProfile = { restoredProfiles.add(it) },
        )
        assertTrue("Restore failed: ${restoreResult.exceptionOrNull()}", restoreResult.isSuccess)
        assertEquals(1, restoreResult.getOrThrow().restoredProjects)
        assertEquals(1, restoreResult.getOrThrow().restoredProfiles)
        assertEquals(1, restoredProjects.size)
        assertTrue(File(restoredProjects.first().rootPath, "index.php").readText().contains("Backup Works!"))

        // Verify ZIP-Slip protection rejects malicious entries
        val maliciousZip = File(app.cacheDir, "zip_slip_test_${System.currentTimeMillis()}.zip")
        ZipOutputStream(FileOutputStream(maliciousZip)).use { zos ->
            zos.putNextEntry(ZipEntry("backup_manifest.json"))
            zos.write("""{"schemaVersion":1,"projects":[{"id":"p1","name":"Evil","entryFile":"index.php","port":8080}],"remoteProfiles":[]}""".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("projects/p1/files/../../evil_escape.php"))
            zos.write("<?php echo 'pwned';".toByteArray())
            zos.closeEntry()
        }
        val evilResult = manager.restoreFromUri(
            sourceUri = Uri.fromFile(maliciousZip),
            onPersistProject = {},
            onPersistRemoteProfile = {},
        )
        assertTrue(evilResult.isSuccess)
        val escapedFile = File(app.filesDir, "evil_escape.php")
        assertFalse("ZIP-Slip file must never be written outside project root", escapedFile.exists())

        backupZip.delete()
        maliciousZip.delete()
    }

    @Test
    fun viewModelInstantAutoSaveReplBookmarksAndZenModeWork() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = PhpStudioViewModel(app)

        var createdId: String? = null
        vm.createBlankProject("AutoSave Test", BlankProjectStarter.BLANK_PHP, 8095) { id ->
            createdId = id
        }
        pumpUntil { createdId != null }
        assertNotNull(createdId)

        vm.openWorkspace(createdId!!, WorkspaceTab.EDITOR)
        pumpUntil { vm.workspace.value.activeFilePath == "index.php" }
        assertEquals("index.php", vm.workspace.value.activeFilePath)

        // Edit triggers immediate background auto-save without pressing manual Save
        val updatedCode = "<?php\n\$msg = 'Instant Auto-Save OK';\necho \$msg;\n"
        vm.onEditorTextChange(updatedCode)
        pumpUntil { vm.workspace.value.autoSaveStatus is AutoSaveStatus.Saved }
        assertTrue(
            "Expected AutoSaveStatus.Saved but was ${vm.workspace.value.autoSaveStatus}",
            vm.workspace.value.autoSaveStatus is AutoSaveStatus.Saved,
        )
        val projectRoot = vm.workspace.value.project!!.rootPath
        val diskText = File(projectRoot, "index.php").readText()
        assertEquals(updatedCode, diskText)

        // Bookmarks toggle
        vm.toggleBookmarkLine(2)
        assertTrue(2 in vm.workspace.value.bookmarkedLines)
        vm.toggleBookmarkLine(2)
        assertFalse(2 in vm.workspace.value.bookmarkedLines)

        // Zen mode toggle
        assertFalse(vm.workspace.value.isZenMode)
        vm.toggleZenMode()
        assertTrue(vm.workspace.value.isZenMode)
        vm.setZenMode(false)
        assertFalse(vm.workspace.value.isZenMode)

        // Quick PHP REPL execution
        vm.runQuickPhpRepl("<?php echo 6 * 7;")
        pumpUntil {
            !vm.workspace.value.quickReplResult.isRunning &&
                vm.workspace.value.quickReplResult.stdout.isNotEmpty()
        }
        assertEquals("42", vm.workspace.value.quickReplResult.stdout.trim())
    }

    @Test
    fun floatingShortcutOrbExpandsSwapsSideAndCollapsesCleanly() {
        var expanded by mutableStateOf(false)
        var onLeft by mutableStateOf(false)

        composeTestRule.setContent {
            PhpStudioTheme {
                FloatingShortcutOrbOverlay(
                    expanded = expanded,
                    onToggleExpanded = { expanded = !expanded },
                    orbOnLeft = onLeft,
                    onToggleOrbSide = { onLeft = !onLeft },
                    theme = EditorThemeRegistry.paletteFor(EditorThemeId.LIQUID_GLASS),
                    isZenMode = false,
                    onToggleZenMode = {},
                    activeSymbol = "\$user",
                    occurrenceCount = 3,
                    isCurrentLineBookmarked = false,
                    bookmarkCount = 1,
                    onMoveCursorLeft = {},
                    onMoveCursorRight = {},
                    onExpandEmmetOrTab = {},
                    onInsertSymbol = {},
                    onWrapOrInsertPair = { _, _ -> },
                    onToggleComment = {},
                    onDuplicateLine = {},
                    onMoveLineUp = {},
                    onMoveLineDown = {},
                    onDeleteLine = {},
                    onOpenSmartRename = {},
                    onToggleBookmarkCurrentLine = {},
                    onJumpNextBookmark = {},
                    onOpenBookmarksList = {},
                    onOpenLocalHistory = {},
                    onOpenQuickRepl = {},
                )
            }
        }

        // Initially collapsed: orb is visible, tray is hidden
        composeTestRule.onNodeWithTag("floating_shortcut_orb").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodesWithTag("floating_shortcut_tray").fetchSemanticsNodes().size)

        // Tap orb -> expands shortcut tray
        composeTestRule.onNodeWithTag("floating_shortcut_orb").performClick()
        composeTestRule.waitForIdle()
        assertTrue(expanded)
        composeTestRule.onNodeWithTag("floating_shortcut_tray").assertIsDisplayed()

        // Tap swap side -> toggles right to left
        composeTestRule.onNodeWithTag("floating_orb_swap_side_btn").performClick()
        composeTestRule.waitForIdle()
        assertTrue(onLeft)

        // Tap orb again -> collapses tray cleanly
        composeTestRule.onNodeWithTag("floating_shortcut_orb").performClick()
        composeTestRule.waitForIdle()
        assertFalse(expanded)
        assertEquals(0, composeTestRule.onAllNodesWithTag("floating_shortcut_tray").fetchSemanticsNodes().size)
    }

    @Test
    fun workspaceScreenShowsAutoSavePillAndTogglesZenMode() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = PhpStudioViewModel(app)
        var createdId: String? = null
        vm.createBlankProject("Zen UI Test", BlankProjectStarter.BLANK_PHP, 8096) { id ->
            createdId = id
        }
        pumpUntil { createdId != null }
        val projectId = createdId!!

        composeTestRule.setContent {
            val wsState = vm.workspace.collectAsState().value
            PhpStudioTheme {
                WorkspaceScreen(
                    projectId = projectId,
                    initialTab = WorkspaceTab.EDITOR,
                    viewModel = vm,
                    workspaceState = wsState,
                    logs = emptyList(),
                    remoteProfiles = emptyList(),
                    serverState = ServerRuntimeState.Stopped,
                    onBackToProjects = {},
                    onOpenRemoteManager = {},
                    onOpenAiBuilder = {},
                )
            }
        }

        pumpUntil { vm.workspace.value.activeFilePath == "index.php" }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("auto_save_status_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("zen_mode_toggle_btn").assertIsDisplayed()

        // Enter Zen Mode -> top bar disappears, floating exit pill appears
        composeTestRule.onNodeWithTag("zen_mode_toggle_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("zen_exit_pill").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodesWithTag("auto_save_status_pill").fetchSemanticsNodes().size)

        // Exit Zen Mode -> top bar returns
        composeTestRule.onNodeWithTag("zen_exit_pill").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("auto_save_status_pill").assertIsDisplayed()
    }

    @Test
    fun homeHubDisplaysCenteredLogoShortcutsAndSwitchesLiquidNavTabs() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = PhpStudioViewModel(app)

        composeTestRule.setContent {
            val wsState = vm.workspace.collectAsState().value
            PhpStudioTheme {
                ProjectsHubScreen(
                    viewModel = vm,
                    projects = emptyList(),
                    editorConfig = wsState.editorConfig,
                    serverState = ServerRuntimeState.Stopped,
                    isImporting = false,
                    onOpenWorkspace = { _, _ -> },
                    onOpenRemoteServers = {},
                    onOpenAiBuilder = {},
                )
            }
        }

        // Home tab renders centered logo header, centered shortcuts deck, and floating nav bar (no projects list on HOME)
        composeTestRule.onNodeWithTag("home_centered_logo_header").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_centered_shortcuts_deck").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_floating_nav_bar").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodesWithTag("hub_projects_tab").fetchSemanticsNodes().size)

        // Switch to Projects tab (replaces Templates tab) via Liquid Glass floating nav bar
        composeTestRule.onNodeWithTag("liquid_nav_item_PROJECTS").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hub_projects_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("projects_open_templates_btn").assertIsDisplayed()

        // Switch to Backup & Restore tab
        composeTestRule.onNodeWithTag("liquid_nav_item_BACKUP").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hub_backup_tab").assertIsDisplayed()

        // Switch to App Settings tab & verify live UI theme mode switcher
        composeTestRule.onNodeWithTag("liquid_nav_item_SETTINGS").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hub_settings_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ui_theme_classic_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppUiThemeMode.CLASSIC_GLASS, vm.workspace.value.editorConfig.appUiThemeMode)
        composeTestRule.onNodeWithTag("ui_theme_dark_liquid_glass_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppUiThemeMode.DARK_LIQUID_GLASS, vm.workspace.value.editorConfig.appUiThemeMode)

        // Return to Home tab
        composeTestRule.onNodeWithTag("liquid_nav_item_HOME").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_centered_logo_header").assertIsDisplayed()
    }

    @Test
    fun allProgrammingSymbolsAndCustomLanguagePacksWorkEndToEnd() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val labels = ALL_PROGRAMMING_ORB_SYMBOLS.map { it.label }.toSet()
        val requiredSymbols = listOf(
            "()", "{}", "[]", "<>", "\"\"", "''", "``",
            "===", "!==", "??", "::", "=>", "->", "<?php", "<?=",
            "@", "#", "%", "~", "^", "&", "|", "\\", ";", ":", "!", "?",
        )
        requiredSymbols.forEach { sym ->
            assertTrue("Missing symbol $sym in ALL_PROGRAMMING_ORB_SYMBOLS", sym in labels)
        }

        CustomLanguagePackStore.ensureInitialized(app)
        val created = CustomLanguagePackStore.addPack(
            context = app,
            name = "Custom Laravel Helpers",
            language = CodeLanguage.PHP,
            description = "دوال توجيه وحماية مخصصة",
            symbolsRaw = "myCustomRoute(\nmyAuthGuard(",
        )
        assertEquals(2, created.symbols.size)

        val codeSample = "<?php\nmyCust"
        val completions = CodeIntelligenceEngine.getCompletions(
            text = codeSample,
            cursorOffset = codeSample.length,
            language = CodeLanguage.PHP,
        )
        assertTrue(
            "Expected custom language pack entry in IntelliSense completions",
            completions.any { it.label == "myCustomRoute(" },
        )

        // Clean up test pack
        CustomLanguagePackStore.deletePack(app, created.id)
    }

    @Test
    fun proAiContextSuggestionsStructuredErrorsAndZipExportWork() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val aiVm = AiProjectBuilderViewModel(app)

        val codeCtx = ProAiCodeContext(
            projectName = "ShopApp",
            activeFilePath = "index.php",
            activeFileContent = "<?php\n\$pdo = new PDO('sqlite:app.db');\necho \$_GET['id'];\n",
            diagnostics = listOf(
                EditorDiagnostic(
                    line = 3,
                    message = "Missing semicolon or unescaped output",
                    severity = DiagnosticSeverity.ERROR,
                    source = "PHP Linter",
                ),
            ),
        )

        val suggestions = ProAiContextSuggestionEngine.buildSuggestions(codeCtx)
        assertTrue(suggestions.any { it.id == "ctx_fix_errors" })
        assertTrue(suggestions.any { it.id == "ctx_security_audit" })

        val structured = ProAiContextSuggestionEngine.buildStructuredErrors(codeCtx, cloudErrorMessage = null)
        assertEquals(1, structured.size)
        assertEquals("index.php", structured.first().filePath)
        assertEquals(3, structured.first().lineNumber)

        // Verify ZIP export and ZIP extraction with ZIP-Slip guard
        val payload = GeneratedPhpProject(
            name = "ExportDemo",
            entryFile = "index.php",
            summary = "Demo",
            files = listOf(
                GeneratedProjectFile("index.php", "<?php echo 'ok'; ?>"),
                GeneratedProjectFile("style.css", "body { color: #fff; }"),
            ),
        )
        val outZip = File(app.cacheDir, "proai_export_test_${System.currentTimeMillis()}.zip")
        FileOutputStream(outZip).use { fos ->
            ProAiExportHelper.writeProjectZip(payload, fos)
        }
        assertTrue(outZip.exists() && outZip.length() > 0)

        val extracted = outZip.inputStream().use { ProAiAttachmentProcessor.extractZipForPrompt(it) }
        assertTrue(extracted.promptBody.contains("index.php"))
        assertTrue(extracted.promptBody.contains("style.css"))
        outZip.delete()

        // Verify ProAi UI renders title, structured errors card, and media/file attach controls
        composeTestRule.setContent {
            PhpStudioTheme {
                AiProjectBuilderScreen(
                    aiViewModel = aiVm,
                    codeContext = codeCtx,
                    onBack = {},
                    onInstallGeneratedProject = { _, _ -> },
                    onShowMessage = {},
                    embeddedInHub = true,
                )
            }
        }

        composeTestRule.onNodeWithTag("pro_ai_brand_title")
            .assertIsDisplayed()
            .assertTextContains("ProAi")
        composeTestRule.onNodeWithTag("ai_chat_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pro_ai_attach_media_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pro_ai_attach_file_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pro_ai_structured_errors_card").assertIsDisplayed()
    }
}
