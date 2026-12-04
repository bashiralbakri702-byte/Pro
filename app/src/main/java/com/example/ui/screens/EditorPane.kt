package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AiQuickFixUiState
import com.example.data.local.ProjectFileNode
import com.example.ui.editor.AdvancedSearchEngine
import com.example.ui.editor.CodeEditorUtils
import com.example.ui.editor.CodeEditorView
import com.example.ui.editor.CodeFoldingEngine
import com.example.ui.editor.CodeIntelligenceEngine
import com.example.ui.editor.CodeLanguage
import com.example.ui.editor.CodeSnippetItem
import com.example.ui.editor.CompletionItem
import com.example.ui.editor.CompletionKind
import com.example.ui.editor.CustomLanguagePackStore
import com.example.ui.editor.DiagnosticSeverity
import com.example.ui.editor.EditorExtensionId
import com.example.ui.editor.EditorThemePalette
import com.example.ui.editor.EditorThemeRegistry
import com.example.ui.editor.EmmetExpander
import com.example.ui.editor.LineEditOperations
import com.example.ui.editor.LiveLinterQuickFixer
import com.example.ui.editor.ScopeBreadcrumbAnalyzer
import com.example.ui.editor.ScopeKind
import com.example.ui.editor.ScopeSymbol
import com.example.ui.editor.SmartEditingEngine
import com.example.ui.editor.VsCodeSnippetLibrary
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassChip
import com.example.ui.theme.LiquidGlassFillDense
import com.example.ui.theme.LiquidGlassFillHeavy
import com.example.ui.theme.LiquidGlassPrimaryButton
import com.example.ui.theme.LiquidGlassSecondaryButton
import com.example.ui.theme.LiquidGlassTextField
import com.example.ui.theme.LiquidRimBlue
import com.example.ui.theme.LiquidRimCyan
import com.example.ui.theme.LiquidRimViolet
import com.example.ui.sqlite.SqliteInspectorHelper
import com.example.ui.theme.LogError
import com.example.ui.theme.ServerEmerald
import com.example.ui.viewmodel.PhpStudioViewModel
import com.example.ui.viewmodel.WorkspaceTab
import com.example.ui.viewmodel.WorkspaceUiState

private fun isLanguagePackEnabled(language: CodeLanguage, enabled: Set<EditorExtensionId>): Boolean = when (language) {
    CodeLanguage.PHP -> EditorExtensionId.PHP_INTELEPHENSE in enabled
    CodeLanguage.HTML -> EditorExtensionId.HTML_EMMET_PACK in enabled
    CodeLanguage.CSS -> EditorExtensionId.CSS_INTELLISENSE in enabled
    CodeLanguage.JAVASCRIPT -> EditorExtensionId.JS_ES6_PACK in enabled
    CodeLanguage.JSON, CodeLanguage.SQL -> EditorExtensionId.JSON_SQL_PACK in enabled
    CodeLanguage.PLAIN -> true
}

@Composable
fun EditorPane(
    viewModel: PhpStudioViewModel,
    state: WorkspaceUiState,
    showPersistentTree: Boolean,
    errorLines: Set<Int> = emptySet(),
    proAiEnabled: Boolean = com.example.AppFeatures.isProAiEnabled,
) {
    val config = state.editorConfig
    val theme = remember(config.themeId) { EditorThemeRegistry.paletteFor(config.themeId) }
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    LaunchedEffect(context) {
        CustomLanguagePackStore.ensureInitialized(context)
    }

    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val isZen = state.isZenMode

    var activeSidePanel by remember(showPersistentTree) {
        mutableStateOf(if (showPersistentTree) VsCodeActivityPanel.EXPLORER else null)
    }

    if (!showPersistentTree && activeSidePanel != null) {
        BackHandler { activeSidePanel = null }
    }
    var showCommandPalette by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var showGoToLineDialog by remember { mutableStateOf(false) }
    var showScopeJumpMenu by remember { mutableStateOf(false) }
    var localJumpLine by remember { mutableStateOf<Int?>(null) }

    // Floating Assistant Orb & Pro Editor modals state
    var orbExpanded by remember { mutableStateOf(false) }
    var showSmartRenameDialog by remember { mutableStateOf(false) }
    var showBookmarksDialog by remember { mutableStateOf(false) }
    var showLocalHistorySheet by remember { mutableStateOf(false) }
    var showQuickReplSheet by remember { mutableStateOf(false) }

    // File operations dialog state
    var newItemDialog by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var renameTarget by remember { mutableStateOf<ProjectFileNode?>(null) }
    var importTargetDir by remember { mutableStateOf("") }

    // Advanced Find & Replace state (Case-Sensitive + Regex)
    var searchQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var searchCaseSensitive by remember { mutableStateOf(false) }
    var searchUseRegex by remember { mutableStateOf(false) }
    var activeMatchIdx by remember { mutableIntStateOf(0) }

    // Code folding state per open file
    var foldedStartLines by remember(state.activeFilePath) { mutableStateOf<Set<Int>>(emptySet()) }

    val docImporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importAssetUris(importTargetDir, uris)
        }
    }

    val imageImporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importAssetUris(importTargetDir, uris)
        }
    }

    var tfv by remember(state.activeFilePath) {
        mutableStateOf(TextFieldValue(state.editorText))
    }

    LaunchedEffect(state.editorText) {
        if (tfv.text != state.editorText) {
            val sel = TextRange(tfv.selection.start.coerceIn(0, state.editorText.length))
            tfv = TextFieldValue(state.editorText, selection = sel)
        }
    }

    val language = remember(state.activeFilePath) {
        CodeLanguage.fromFilePath(state.activeFilePath)
    }

    val languagePackActive = remember(language, config.enabledExtensions) {
        isLanguagePackEnabled(language, config.enabledExtensions)
    }

    val mergedErrorLines = remember(errorLines, state.diagnostics) {
        errorLines + state.diagnostics.filter { it.severity == DiagnosticSeverity.ERROR }.map { it.line }.toSet()
    }
    val warningLines = remember(state.diagnostics) {
        state.diagnostics.filter { it.severity == DiagnosticSeverity.WARNING }.map { it.line }.toSet()
    }
    val diagSummary = remember(state.diagnostics, errorLines) {
        val errs = state.diagnostics.count { it.severity == DiagnosticSeverity.ERROR }.coerceAtLeast(errorLines.size)
        val warns = state.diagnostics.count { it.severity == DiagnosticSeverity.WARNING }
        errs to warns
    }
    val liveLinterAlerts = remember(state.diagnostics) {
        state.diagnostics.filter {
            it.severity == DiagnosticSeverity.ERROR || it.severity == DiagnosticSeverity.WARNING
        }
    }
    val liveLinterSignature = remember(liveLinterAlerts) {
        liveLinterAlerts.joinToString("|") { "${it.line}:${it.severity}:${it.message}" }
    }
    var dismissedLinterSignature by remember(state.activeFilePath) { mutableStateOf<String?>(null) }

    val completions = remember(tfv.text, tfv.selection.start, language, config.enableIntelliSense, languagePackActive) {
        if (config.enableIntelliSense && languagePackActive && state.activeFilePath != null) {
            CodeIntelligenceEngine.getCompletions(tfv.text, tfv.selection.start, language)
        } else {
            emptyList()
        }
    }

    // Scope breadcrumbs symbols & current enclosing scope
    val cursorLine = remember(tfv.text, tfv.selection.start) {
        CodeEditorUtils.calculateCursorPosition(tfv.text, tfv.selection.start).line
    }
    val fileScopeSymbols = remember(tfv.text, language) {
        ScopeBreadcrumbAnalyzer.extractSymbols(tfv.text, language)
    }
    val enclosingScopes = remember(fileScopeSymbols, cursorLine) {
        fileScopeSymbols
            .filter { cursorLine in it.startLine..it.endLine }
            .sortedWith(compareBy<ScopeSymbol> { it.startLine }.thenByDescending { it.endLine - it.startLine })
    }
    val foldableRegions = remember(tfv.text, language) {
        CodeFoldingEngine.detectFoldableRegions(tfv.text, language)
    }

    // Active variable / symbol occurrence highlighting across the whole file
    val activeSymbolOccurrences = remember(tfv.text, tfv.selection.start, language) {
        SmartEditingEngine.findOccurrencesAtCursor(tfv.text, tfv.selection.start, language)
    }

    // Advanced Search result (case-sensitive + safe regex)
    val searchResult = remember(tfv.text, searchQuery, showSearchBar, searchCaseSensitive, searchUseRegex) {
        if (showSearchBar && searchQuery.isNotEmpty()) {
            AdvancedSearchEngine.findMatches(
                text = tfv.text,
                query = searchQuery,
                caseSensitive = searchCaseSensitive,
                useRegex = searchUseRegex,
            )
        } else {
            AdvancedSearchEngine.SearchResult(emptyList())
        }
    }
    val searchMatches = searchResult.matches

    val currentMatchRange = remember(searchMatches, activeMatchIdx) {
        if (searchMatches.isEmpty()) null
        else searchMatches[activeMatchIdx.coerceIn(0, searchMatches.lastIndex)]
    }

    fun insertSnippetAtCursor(snippet: CodeSnippetItem) {
        val cursor = tfv.selection.min.coerceIn(0, tfv.text.length)
        val end = tfv.selection.max.coerceIn(cursor, tfv.text.length)
        val lineStart = if (cursor <= 0) 0 else tfv.text.lastIndexOf('\n', cursor - 1).let { if (it < 0) 0 else it + 1 }
        val baseIndent = tfv.text.substring(lineStart, cursor).takeWhile { it == ' ' || it == '\t' }
        val expanded = VsCodeSnippetLibrary.resolveExpansion(snippet.body, baseIndent)
        val updated = tfv.text.substring(0, cursor) + expanded.text + tfv.text.substring(end)
        tfv = TextFieldValue(updated, TextRange((cursor + expanded.cursorOffsetInText).coerceIn(0, updated.length)))
        viewModel.onEditorTextChange(updated)
    }

    fun tryExpandEmmetOrInsertTab() {
        val cursor = tfv.selection.min.coerceIn(0, tfv.text.length)
        val end = tfv.selection.max.coerceIn(cursor, tfv.text.length)
        if (cursor == end) {
            val token = CodeIntelligenceEngine.extractTokenBeforeCursor(tfv.text, cursor)
            if (token.isNotEmpty()) {
                val lineStart = if (cursor <= 0) 0 else tfv.text.lastIndexOf('\n', cursor - 1).let { if (it < 0) 0 else it + 1 }
                val baseIndent = tfv.text.substring(lineStart, cursor).takeWhile { it == ' ' || it == '\t' }
                val expanded = EmmetExpander.expand(token, language, baseIndent)
                if (expanded != null) {
                    val replaceStart = (cursor - token.length).coerceAtLeast(0)
                    val updated = tfv.text.substring(0, replaceStart) + expanded.text + tfv.text.substring(cursor)
                    val nextCursor = (replaceStart + expanded.cursorOffsetInText).coerceIn(0, updated.length)
                    tfv = TextFieldValue(updated, TextRange(nextCursor))
                    viewModel.onEditorTextChange(updated)
                    return
                }
            }
        }
        val indent = " ".repeat(config.tabSize)
        val updated = tfv.text.substring(0, cursor) + indent + tfv.text.substring(end)
        tfv = TextFieldValue(updated, TextRange((cursor + indent.length).coerceIn(0, updated.length)))
        viewModel.onEditorTextChange(updated)
    }

    fun openSidePanel(panel: VsCodeActivityPanel?) {
        activeSidePanel = panel
        if (panel != null && !showPersistentTree) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    // Single clean IME inset so the Floating Shortcut Orb & IntelliSense sit 0px above the keyboard
    Row(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.ime)
            .background(theme.editorBg),
    ) {
        if (!isZen) {
            VsCodeActivityBar(
                activePanel = activeSidePanel,
                theme = theme,
                problemsCount = diagSummary.first + diagSummary.second,
                onSelectPanel = { panel ->
                    val next = if (activeSidePanel == panel) null else panel
                    openSidePanel(next)
                },
                onOpenCommandPalette = {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    showCommandPalette = true
                },
            )

            Spacer(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(theme.border),
            )
        }

        val persistentPanel = activeSidePanel
        if (!isZen && showPersistentTree && persistentPanel != null) {
            Box(
                modifier = Modifier
                    .width(270.dp)
                    .fillMaxHeight(),
            ) {
                EditorSidePanelContent(
                    panel = persistentPanel,
                    state = state,
                    theme = theme,
                    viewModel = viewModel,
                    onJumpToLine = { line -> localJumpLine = line },
                    onInsertSnippet = { snip -> insertSnippetAtCursor(snip) },
                    onCreateFileIn = { dir -> newItemDialog = false to dir },
                    onCreateFolderIn = { dir -> newItemDialog = true to dir },
                    onImportDocsTo = { dir ->
                        importTargetDir = dir
                        docImporter.launch(arrayOf("*/*"))
                    },
                    onImportImagesTo = { dir ->
                        importTargetDir = dir
                        imageImporter.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onRenameItem = { renameTarget = it },
                    onAfterMobileSelection = {},
                    onClose = { activeSidePanel = null },
                )
            }
            Spacer(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(theme.border),
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(theme.editorBg),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(theme.editorBg),
            ) {
                if (!isZen) {
                    // 1. Ultra-Slim Multi-File Top Tabs Bar (34dp)
                    VsCodeMultiFileTabBar(
                        openTabs = state.openTabs,
                        projectFiles = state.fileTree.filterNot { it.isDirectory },
                        activeFilePath = state.activeFilePath,
                        tabBuffers = state.tabBuffers,
                        activeIsDirty = state.isDirty,
                        theme = theme,
                        onSelectTab = { viewModel.openFileInEditor(it) },
                        onCloseTab = { viewModel.closeTab(it) },
                        onCloseOtherTabs = { active -> viewModel.closeOtherTabs(active) },
                        onCloseAllTabs = { viewModel.closeAllTabs() },
                        onSaveAll = { viewModel.saveAllOpenFiles() },
                        onNewFile = { newItemDialog = false to "" },
                    )
                    HorizontalDivider(color = theme.border)

                    // 2. Slim Scope Breadcrumbs + Compact Action Toolbar (hidden when IME is open to maximize coding lines)
                    AnimatedVisibility(visible = !isImeVisible || showSearchBar) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(theme.sidebarBg.copy(alpha = 0.72f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                    Box(modifier = Modifier.weight(1f)) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            val fileName = remember(state.activeFilePath) {
                                state.activeFilePath?.substringAfterLast('/') ?: ""
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = state.activeFilePath != null) {
                                        if (fileScopeSymbols.isNotEmpty()) {
                                            showScopeJumpMenu = true
                                        } else {
                                            openSidePanel(VsCodeActivityPanel.EXPLORER)
                                        }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 3.dp)
                                    .testTag("editor_scope_breadcrumbs"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (fileName.isEmpty()) {
                                    Text("لا يوجد ملف مفتوح", style = MaterialTheme.typography.labelSmall, color = theme.textMuted)
                                } else {
                                    Text(
                                        text = fileName,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (enclosingScopes.isEmpty()) theme.textPrimary else theme.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    enclosingScopes.take(2).forEach { scopeItem ->
                                        Icon(
                                            Icons.Default.ChevronRight,
                                            contentDescription = null,
                                            tint = theme.textMuted,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = scopeItem.name,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = when (scopeItem.kind) {
                                                ScopeKind.CLASS, ScopeKind.INTERFACE, ScopeKind.TRAIT -> theme.syntaxClass
                                                ScopeKind.FUNCTION, ScopeKind.METHOD -> theme.syntaxFunction
                                                ScopeKind.TAG -> theme.syntaxTag
                                                ScopeKind.SELECTOR -> theme.accent
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }

                        // Quick Symbol Jump DropdownMenu from Sticky Scope Breadcrumbs
                        DropdownMenu(
                            expanded = showScopeJumpMenu,
                            onDismissRequest = { showScopeJumpMenu = false },
                            containerColor = LiquidGlassFillHeavy,
                        ) {
                            fileScopeSymbols.take(25).forEach { sym ->
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Surface(
                                                color = theme.accent.copy(alpha = 0.18f),
                                                shape = RoundedCornerShape(6.dp),
                                            ) {
                                                Text(
                                                    text = sym.kind.badge,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = theme.accent,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                )
                                            }
                                            Text(
                                                text = sym.name,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 12.sp,
                                                color = IdeTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            Text(
                                                text = ":${sym.startLine}",
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 10.5.sp,
                                                color = IdeTextSecondary,
                                            )
                                        }
                                    },
                                    onClick = {
                                        showScopeJumpMenu = false
                                        // Unfold if jumping inside a folded region
                                        foldedStartLines = emptySet()
                                        localJumpLine = sym.startLine
                                    },
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { viewModel.undoEdit() },
                            enabled = state.undoStack.isNotEmpty(),
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "تراجع", tint = theme.textSecondary, modifier = Modifier.size(17.dp))
                        }
                        IconButton(
                            onClick = { viewModel.redoEdit() },
                            enabled = state.redoStack.isNotEmpty(),
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "إعادة", tint = theme.textSecondary, modifier = Modifier.size(17.dp))
                        }
                        IconButton(
                            onClick = {
                                foldedStartLines = if (foldedStartLines.isEmpty()) {
                                    foldableRegions.map { it.startLine }.toSet()
                                } else {
                                    emptySet()
                                }
                            },
                            enabled = foldableRegions.isNotEmpty(),
                            modifier = Modifier.size(32.dp).testTag("editor_fold_all_btn"),
                        ) {
                            Icon(
                                imageVector = if (foldedStartLines.isEmpty()) Icons.Default.UnfoldLess else Icons.Default.UnfoldMore,
                                contentDescription = if (foldedStartLines.isEmpty()) "طي الكتل البرمجية" else "توسيع الكتل المطوية",
                                tint = if (foldedStartLines.isNotEmpty()) LiquidRimCyan else theme.textSecondary,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        IconButton(
                            onClick = { viewModel.updateEditorConfig { it.copy(wordWrap = !it.wordWrap) } },
                            enabled = state.activeFilePath != null,
                            modifier = Modifier.size(32.dp).testTag("editor_word_wrap_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.WrapText,
                                contentDescription = "التفاف الأسطر",
                                tint = if (config.wordWrap) LiquidRimCyan else theme.textSecondary,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        IconButton(
                            onClick = { viewModel.formatActiveFile() },
                            enabled = state.activeFilePath != null,
                            modifier = Modifier.size(32.dp).testTag("format_code_btn"),
                        ) {
                            Icon(Icons.Default.AutoFixHigh, contentDescription = "تنسيق الكود تلقائياً", tint = theme.accent, modifier = Modifier.size(17.dp))
                        }
                        IconButton(
                            onClick = {
                                showSearchBar = !showSearchBar
                                if (showSearchBar) foldedStartLines = emptySet()
                            },
                            enabled = state.activeFilePath != null,
                            modifier = Modifier.size(32.dp).testTag("editor_search_toggle_btn"),
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = "بحث واستبدال",
                                tint = if (showSearchBar) theme.accent else theme.textSecondary,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        IconButton(
                            onClick = { viewModel.saveCurrentFile() },
                            enabled = state.activeFilePath != null,
                            modifier = Modifier.size(32.dp).testTag("save_file_btn"),
                        ) {
                            Icon(
                                Icons.Default.Save,
                                contentDescription = "حفظ الملف",
                                tint = if (state.isDirty) ServerEmerald else theme.textSecondary,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                focusManager.clearFocus(force = true)
                                keyboardController?.hide()
                                showCommandPalette = true
                            },
                            modifier = Modifier.size(32.dp).testTag("editor_command_palette_btn"),
                        ) {
                            Icon(Icons.Default.Terminal, contentDescription = "لوحة الأوامر", tint = theme.textSecondary, modifier = Modifier.size(17.dp))
                        }
                    }
                            }
                            HorizontalDivider(color = theme.border)
                        }
                    }
                }

                // 3. Advanced Collapsible Find & Replace Bar (Case-Sensitive Aa, Regex .*, Go-To-Line :Ln)
                AnimatedVisibility(visible = showSearchBar && state.activeFilePath != null) {
                    Surface(color = theme.sidebarBg) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    LiquidGlassTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it; activeMatchIdx = 0 },
                                        placeholder = "بحث في الملف...",
                                        singleLine = true,
                                        cornerRadius = 14.dp,
                                        textStyle = MaterialTheme.typography.bodySmall.copy(
                                            color = theme.textPrimary,
                                            fontFamily = JetBrainsMonoFamily,
                                        ),
                                        modifier = Modifier.weight(1f).testTag("editor_find_input"),
                                    )
                                    Text(
                                        text = if (searchMatches.isEmpty()) "0/0" else "${activeMatchIdx + 1}/${searchMatches.size}",
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (searchMatches.isNotEmpty()) LiquidRimCyan else theme.textSecondary,
                                    )
                                    IconButton(
                                        onClick = {
                                            if (searchMatches.isNotEmpty()) {
                                                activeMatchIdx = (activeMatchIdx - 1 + searchMatches.size) % searchMatches.size
                                            }
                                        },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "السابق", tint = theme.textPrimary)
                                    }
                                    IconButton(
                                        onClick = {
                                            if (searchMatches.isNotEmpty()) {
                                                activeMatchIdx = (activeMatchIdx + 1) % searchMatches.size
                                            }
                                        },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "التالي", tint = theme.textPrimary)
                                    }
                                    IconButton(onClick = { showSearchBar = false }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Default.Close, contentDescription = "إغلاق البحث", tint = theme.textMuted)
                                    }
                                }

                                // Option chips: Aa (Case), .* (Regex), :Ln (Go To Line)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    LiquidGlassChip(
                                        label = "Aa",
                                        selected = searchCaseSensitive,
                                        onClick = {
                                            searchCaseSensitive = !searchCaseSensitive
                                            activeMatchIdx = 0
                                        },
                                        modifier = Modifier.testTag("search_case_sensitive_chip"),
                                    )
                                    LiquidGlassChip(
                                        label = ".* Regex",
                                        selected = searchUseRegex,
                                        onClick = {
                                            searchUseRegex = !searchUseRegex
                                            activeMatchIdx = 0
                                        },
                                        accentColor = LiquidRimViolet,
                                        modifier = Modifier.testTag("search_regex_chip"),
                                    )
                                    LiquidGlassChip(
                                        label = ":Ln انتقال لسطر",
                                        selected = false,
                                        onClick = { showGoToLineDialog = true },
                                        accentColor = LiquidRimCyan,
                                        modifier = Modifier.testTag("search_goto_line_chip"),
                                    )
                                }

                                searchResult.regexError?.let { err ->
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LogError,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    LiquidGlassTextField(
                                        value = replaceQuery,
                                        onValueChange = { replaceQuery = it },
                                        placeholder = "استبدال بـ...",
                                        singleLine = true,
                                        cornerRadius = 14.dp,
                                        textStyle = MaterialTheme.typography.bodySmall.copy(
                                            color = theme.textPrimary,
                                            fontFamily = JetBrainsMonoFamily,
                                        ),
                                        modifier = Modifier.weight(1f).testTag("editor_replace_input"),
                                    )
                                    LiquidGlassSecondaryButton(
                                        enabled = currentMatchRange != null,
                                        cornerRadius = 14.dp,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        onClick = {
                                            val range = currentMatchRange ?: return@LiquidGlassSecondaryButton
                                            val (updated, nextCursor) = AdvancedSearchEngine.replaceSingle(tfv.text, range, replaceQuery)
                                            tfv = TextFieldValue(updated, TextRange(nextCursor))
                                            viewModel.onEditorTextChange(updated)
                                        },
                                    ) {
                                        Text("استبدال", style = MaterialTheme.typography.labelSmall, color = LiquidRimCyan, fontWeight = FontWeight.Bold)
                                    }
                                    LiquidGlassSecondaryButton(
                                        enabled = searchMatches.isNotEmpty(),
                                        cornerRadius = 14.dp,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        onClick = {
                                            val updated = AdvancedSearchEngine.replaceAll(
                                                text = tfv.text,
                                                query = searchQuery,
                                                replacement = replaceQuery,
                                                caseSensitive = searchCaseSensitive,
                                                useRegex = searchUseRegex,
                                            )
                                            tfv = TextFieldValue(updated, TextRange(0))
                                            viewModel.onEditorTextChange(updated)
                                        },
                                    ) {
                                        Text("الكل", style = MaterialTheme.typography.labelSmall, color = LiquidRimCyan, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = theme.border)
                }

                // 4. Editor Surface or Dark Liquid Glass Empty Welcome Card
                if (state.activeFilePath == null) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(theme.editorBg)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        LiquidGlassCard(
                            modifier = Modifier.widthIn(max = 380.dp),
                            cornerRadius = 28.dp,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(24.dp),
                            ) {
                                Text("محرر الأكواد الاحترافي", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IdeTextPrimary)
                                Text("افتح ملفاً من المستكشف أو أنشئ ملفاً جديداً للبدء في البرمجة الفورية", style = MaterialTheme.typography.bodySmall, color = IdeTextSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    LiquidGlassPrimaryButton(
                                        onClick = { openSidePanel(VsCodeActivityPanel.EXPLORER) },
                                        cornerRadius = 16.dp,
                                    ) {
                                        Text("مستكشف الملفات", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                                    }
                                    LiquidGlassSecondaryButton(
                                        onClick = { newItemDialog = false to "" },
                                        cornerRadius = 16.dp,
                                    ) {
                                        Text("ملف جديد", color = LiquidRimCyan, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (language == CodeLanguage.SQL) {
                        SqlEditorQuickBar(
                            activeDbName = state.selectedSqliteFile ?: "local.db",
                            onRunSqlPreview = { viewModel.runActiveSqlFileAndPreview(switchToPreview = true) },
                            onOpenDbManager = { viewModel.selectTab(WorkspaceTab.DATABASE) },
                            onFormatSql = {
                                val formatted = SqliteInspectorHelper.formatSqlScript(tfv.text)
                                tfv = TextFieldValue(formatted, TextRange(formatted.length))
                                viewModel.onEditorTextChange(formatted)
                                viewModel.showToast("تم تنسيق كود SQL")
                            },
                            onInsertKeyword = { kw ->
                                val start = tfv.selection.start.coerceIn(0, tfv.text.length)
                                val end = tfv.selection.end.coerceIn(start, tfv.text.length)
                                val updated = tfv.text.substring(0, start) + kw + tfv.text.substring(end)
                                val nextCursor = start + kw.length
                                tfv = TextFieldValue(updated, TextRange(nextCursor))
                                viewModel.onEditorTextChange(updated)
                            },
                        )
                        HorizontalDivider(color = theme.border)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        CodeEditorView(
                            value = tfv,
                            onValueChange = { next ->
                                tfv = next
                                viewModel.onEditorTextChange(next.text)
                            },
                            language = language,
                            config = config,
                            errorLines = mergedErrorLines,
                            warningLines = warningLines,
                            bookmarkedLines = state.bookmarkedLines,
                            onToggleBookmark = { line -> viewModel.toggleBookmarkLine(line) },
                            occurrenceRanges = activeSymbolOccurrences?.ranges.orEmpty(),
                            compactStatusBarHidden = isImeVisible || isZen,
                            diagnosticsCount = diagSummary,
                            targetScrollLine = state.targetScrollLine ?: localJumpLine,
                            onScrolledToLine = {
                                viewModel.clearTargetScrollLine()
                                localJumpLine = null
                            },
                            searchQuery = if (showSearchBar && !searchUseRegex) searchQuery else "",
                            activeMatchRange = currentMatchRange,
                            foldedStartLines = foldedStartLines,
                            onToggleFoldLine = { line ->
                                foldedStartLines = if (line in foldedStartLines) {
                                    foldedStartLines - line
                                } else {
                                    foldedStartLines + line
                                }
                            },
                            onFontSizeChange = { newSize ->
                                viewModel.updateEditorConfig { it.copy(fontSizeSp = newSize) }
                            },
                            onStatusBarGoToLineClick = { showGoToLineDialog = true },
                            onStatusBarToggleWrap = { viewModel.updateEditorConfig { it.copy(wordWrap = !it.wordWrap) } },
                            onStatusBarThemeClick = { openSidePanel(VsCodeActivityPanel.THEMES) },
                            onStatusBarProblemsClick = {
                                dismissedLinterSignature = null
                                openSidePanel(VsCodeActivityPanel.PROBLEMS)
                            },
                            modifier = Modifier.fillMaxSize(),
                        )

                        // Floating Assistant Orb (`الكرة العائمة المساعدة`) right above keyboard / bottom edge
                        FloatingShortcutOrbOverlay(
                            expanded = orbExpanded,
                            onToggleExpanded = { orbExpanded = !orbExpanded },
                            orbOnLeft = config.shortcutOrbOnLeft,
                            onToggleOrbSide = {
                                viewModel.updateEditorConfig { it.copy(shortcutOrbOnLeft = !it.shortcutOrbOnLeft) }
                            },
                            theme = theme,
                            isZenMode = isZen,
                            onToggleZenMode = { viewModel.toggleZenMode() },
                            activeSymbol = activeSymbolOccurrences?.symbol,
                            occurrenceCount = activeSymbolOccurrences?.ranges?.size ?: 0,
                            isCurrentLineBookmarked = cursorLine in state.bookmarkedLines,
                            bookmarkCount = state.bookmarkedLines.size,
                            onMoveCursorLeft = {
                                tfv = LineEditOperations.moveCursorBy(tfv, -1)
                            },
                            onMoveCursorRight = {
                                tfv = LineEditOperations.moveCursorBy(tfv, 1)
                            },
                            onExpandEmmetOrTab = { tryExpandEmmetOrInsertTab() },
                            onInsertSymbol = { sym ->
                                val start = tfv.selection.min.coerceIn(0, tfv.text.length)
                                val end = tfv.selection.max.coerceIn(start, tfv.text.length)
                                val newText = tfv.text.substring(0, start) + sym + tfv.text.substring(end)
                                val nextCursor = (start + sym.length).coerceIn(0, newText.length)
                                tfv = TextFieldValue(newText, TextRange(nextCursor))
                                viewModel.onEditorTextChange(newText)
                            },
                            onWrapOrInsertPair = { open, close ->
                                val updated = SmartEditingEngine.wrapOrInsertPair(tfv, open, close)
                                tfv = updated
                                viewModel.onEditorTextChange(updated.text)
                            },
                            onToggleComment = {
                                val updated = LineEditOperations.toggleLineComment(tfv, language)
                                tfv = updated
                                viewModel.onEditorTextChange(updated.text)
                            },
                            onDuplicateLine = {
                                val updated = LineEditOperations.duplicateCurrentLine(tfv)
                                tfv = updated
                                viewModel.onEditorTextChange(updated.text)
                            },
                            onMoveLineUp = {
                                val updated = LineEditOperations.moveCurrentLine(tfv, moveUp = true)
                                tfv = updated
                                viewModel.onEditorTextChange(updated.text)
                            },
                            onMoveLineDown = {
                                val updated = LineEditOperations.moveCurrentLine(tfv, moveUp = false)
                                tfv = updated
                                viewModel.onEditorTextChange(updated.text)
                            },
                            onDeleteLine = {
                                val updated = LineEditOperations.deleteCurrentLine(tfv)
                                tfv = updated
                                viewModel.onEditorTextChange(updated.text)
                            },
                            onOpenSmartRename = {
                                if (activeSymbolOccurrences != null) {
                                    showSmartRenameDialog = true
                                }
                            },
                            onToggleBookmarkCurrentLine = {
                                viewModel.toggleBookmarkLine(cursorLine)
                            },
                            onJumpNextBookmark = {
                                val sorted = state.bookmarkedLines.sorted()
                                if (sorted.isNotEmpty()) {
                                    val nextLine = sorted.firstOrNull { it > cursorLine } ?: sorted.first()
                                    foldedStartLines = emptySet()
                                    localJumpLine = nextLine
                                }
                            },
                            onOpenBookmarksList = { showBookmarksDialog = true },
                            onOpenLocalHistory = {
                                viewModel.loadActiveFileHistory()
                                showLocalHistorySheet = true
                            },
                            onOpenQuickRepl = { showQuickReplSheet = true },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = if (!isImeVisible && !isZen && !showPersistentTree) 82.dp else 0.dp),
                        )

                        // Floating Zen Mode exit pill at TopEnd
                        if (isZen) {
                            Surface(
                                onClick = { viewModel.setZenMode(false) },
                                color = LiquidGlassFillHeavy.copy(alpha = 0.88f),
                                shape = RoundedCornerShape(100.dp),
                                border = BorderStroke(1.dp, LiquidRimCyan.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .statusBarsPadding()
                                    .padding(10.dp)
                                    .testTag("zen_exit_pill"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        Icons.Default.FullscreenExit,
                                        contentDescription = "خروج من وضع التركيز",
                                        tint = LiquidRimCyan,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = "خروج",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = IdeTextPrimary,
                                    )
                                }
                            }
                        }
                    }

                    // 4b. Real-Time Live Linter Bottom Alert Strip (with One-Tap AI Code Error Fix)
                    AnimatedVisibility(
                        visible = !isZen &&
                            config.showLiveLinterBar &&
                            liveLinterAlerts.isNotEmpty() &&
                            dismissedLinterSignature != liveLinterSignature,
                    ) {
                        LiveLinterBottomBar(
                            diagnostics = liveLinterAlerts,
                            theme = theme,
                            onJumpToLine = { line ->
                                foldedStartLines = emptySet()
                                localJumpLine = line
                            },
                            onApplyQuickFix = { fix ->
                                foldedStartLines = emptySet()
                                val updated = LiveLinterQuickFixer.apply(tfv, fix)
                                tfv = updated
                                viewModel.onEditorTextChange(updated.text)
                            },
                            onRequestAiFix = if (proAiEnabled) {
                                { viewModel.requestAiQuickFix() }
                            } else {
                                null
                            },
                            onDismiss = { dismissedLinterSignature = liveLinterSignature },
                        )
                    }

                    // 5. Ultra-Slim Single-Row IntelliSense & Emmet Autocomplete Pills (~30dp)
                    AnimatedVisibility(visible = completions.isNotEmpty()) {
                        SlimIntelliSenseStrip(
                            items = completions,
                            theme = theme,
                            onPick = { item ->
                                val updated = CodeIntelligenceEngine.applyCompletion(tfv, item)
                                tfv = updated
                                viewModel.onEditorTextChange(updated.text)
                            },
                        )
                    }
                }
            }

            // Compact-screen Native In-Window Fluid Slide-In Side Drawer
            var cachedDrawerPanel by remember { mutableStateOf<VsCodeActivityPanel?>(null) }
            if (activeSidePanel != null) {
                cachedDrawerPanel = activeSidePanel
            }
            val isDrawerOpen = !showPersistentTree && activeSidePanel != null

            androidx.compose.animation.AnimatedVisibility(
                visible = isDrawerOpen,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(180)),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.58f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { activeSidePanel = null },
                        ),
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = isDrawerOpen,
                enter = slideInHorizontally(
                    animationSpec = spring(
                        dampingRatio = 0.86f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    initialOffsetX = { -it },
                ) + fadeIn(tween(180)),
                exit = slideOutHorizontally(
                    animationSpec = tween(200),
                    targetOffsetX = { -it },
                ) + fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(0.88f)
                    .widthIn(max = 330.dp)
                    .fillMaxHeight()
                    .testTag("editor_side_drawer"),
            ) {
                val drawerPanel = activeSidePanel ?: cachedDrawerPanel
                if (drawerPanel != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp))
                            .background(theme.sidebarBg)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            ),
                    ) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            EditorSidePanelContent(
                                panel = drawerPanel,
                                state = state,
                                theme = theme,
                                viewModel = viewModel,
                                onJumpToLine = { line ->
                                    foldedStartLines = emptySet()
                                    localJumpLine = line
                                },
                                onInsertSnippet = { snip -> insertSnippetAtCursor(snip) },
                                onCreateFileIn = { dir -> newItemDialog = false to dir },
                                onCreateFolderIn = { dir -> newItemDialog = true to dir },
                                onImportDocsTo = { dir ->
                                    importTargetDir = dir
                                    docImporter.launch(arrayOf("*/*"))
                                },
                                onImportImagesTo = { dir ->
                                    importTargetDir = dir
                                    imageImporter.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                onRenameItem = { renameTarget = it },
                                onAfterMobileSelection = { activeSidePanel = null },
                                onClose = { activeSidePanel = null },
                            )
                        }
                        Spacer(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(theme.border),
                        )
                    }
                }
            }
        }
    }

    // Command Palette Dialog
    if (showCommandPalette) {
        VsCodeCommandPaletteDialog(
            fileTree = state.fileTree,
            theme = theme,
            onDismiss = { showCommandPalette = false },
            onOpenFile = { viewModel.openFileInEditor(it) },
            onFormatCode = { viewModel.formatActiveFile() },
            onSaveAll = { viewModel.saveAllOpenFiles() },
            onSaveAndRun = { viewModel.saveAndRun() },
            onToggleWrap = { viewModel.updateEditorConfig { it.copy(wordWrap = !it.wordWrap) } },
            onToggleMinimap = { viewModel.updateEditorConfig { it.copy(showMinimap = !it.showMinimap) } },
            onSelectTheme = { id -> viewModel.updateEditorConfig { it.copy(themeId = id) } },
            onGoToLine = { showGoToLineDialog = true },
            onNewFile = { newItemDialog = false to "" },
            onNewFolder = { newItemDialog = true to "" },
            onCloseOtherTabs = { state.activeFilePath?.let { viewModel.closeOtherTabs(it) } },
            onOpenGlobalSearch = { openSidePanel(VsCodeActivityPanel.SEARCH) },
            onOpenSnippets = { openSidePanel(VsCodeActivityPanel.SNIPPETS) },
            onOpenOutline = { openSidePanel(VsCodeActivityPanel.OUTLINE) },
            onOpenProblems = { openSidePanel(VsCodeActivityPanel.PROBLEMS) },
            onOpenExtensions = { openSidePanel(VsCodeActivityPanel.EXTENSIONS) },
            onToggleCommentLine = {
                val updated = LineEditOperations.toggleLineComment(tfv, language)
                tfv = updated
                viewModel.onEditorTextChange(updated.text)
            },
            onDuplicateLine = {
                val updated = LineEditOperations.duplicateCurrentLine(tfv)
                tfv = updated
                viewModel.onEditorTextChange(updated.text)
            },
            onDeleteLine = {
                val updated = LineEditOperations.deleteCurrentLine(tfv)
                tfv = updated
                viewModel.onEditorTextChange(updated.text)
            },
            onToggleZenMode = { viewModel.toggleZenMode() },
            onOpenSmartRename = {
                if (activeSymbolOccurrences != null) showSmartRenameDialog = true
            },
            onOpenBookmarks = { showBookmarksDialog = true },
            onOpenLocalHistory = {
                viewModel.loadActiveFileHistory()
                showLocalHistorySheet = true
            },
            onOpenQuickRepl = { showQuickReplSheet = true },
            onRequestAiFix = if (proAiEnabled) {
                { viewModel.requestAiQuickFix() }
            } else {
                null
            },
        )
    }

    // Smart Whole-File Variable / Symbol Rename Dialog
    if (showSmartRenameDialog && activeSymbolOccurrences != null) {
        SmartRenameDialog(
            oldSymbol = activeSymbolOccurrences.symbol,
            occurrenceCount = activeSymbolOccurrences.ranges.size,
            onDismiss = { showSmartRenameDialog = false },
            onConfirmRename = { newName ->
                val result = SmartEditingEngine.renameAllOccurrences(
                    text = tfv.text,
                    oldSymbol = activeSymbolOccurrences.symbol,
                    rawNewSymbol = newName,
                    currentCursor = tfv.selection.start,
                )
                if (result != null) {
                    tfv = TextFieldValue(result.updatedText, TextRange(result.newCursorOffset))
                    viewModel.onEditorTextChange(result.updatedText)
                }
                showSmartRenameDialog = false
            },
        )
    }

    // Line Bookmarks List Dialog
    if (showBookmarksDialog && state.activeFilePath != null) {
        BookmarksListDialog(
            filePath = state.activeFilePath,
            sourceText = tfv.text,
            bookmarkedLines = state.bookmarkedLines,
            onJumpToLine = { line ->
                foldedStartLines = emptySet()
                localJumpLine = line
                showBookmarksDialog = false
            },
            onRemoveBookmark = { line -> viewModel.toggleBookmarkLine(line) },
            onDismiss = { showBookmarksDialog = false },
        )
    }

    // Local File History & Visual Line Diff Bottom Sheet
    if (showLocalHistorySheet && state.activeFilePath != null) {
        LocalHistoryDiffSheet(
            filePath = state.activeFilePath,
            currentContent = tfv.text,
            snapshots = state.historySnapshots,
            onDismiss = { showLocalHistorySheet = false },
            onRestoreSnapshot = { snap ->
                viewModel.restoreHistorySnapshot(snap)
                showLocalHistorySheet = false
            },
        )
    }

    // Quick PHP REPL Sandbox Sheet
    if (showQuickReplSheet) {
        val selectedCode = remember(showQuickReplSheet) {
            val s = tfv.selection.min.coerceIn(0, tfv.text.length)
            val e = tfv.selection.max.coerceIn(s, tfv.text.length)
            if (e > s) tfv.text.substring(s, e) else ""
        }
        QuickPhpReplSheet(
            initialCode = selectedCode,
            result = state.quickReplResult,
            onRunCode = { code -> viewModel.runQuickPhpRepl(code) },
            onInsertIntoEditor = { snippet ->
                val cursor = tfv.selection.min.coerceIn(0, tfv.text.length)
                val end = tfv.selection.max.coerceIn(cursor, tfv.text.length)
                val updated = tfv.text.substring(0, cursor) + snippet + tfv.text.substring(end)
                tfv = TextFieldValue(updated, TextRange((cursor + snippet.length).coerceIn(0, updated.length)))
                viewModel.onEditorTextChange(updated)
                showQuickReplSheet = false
            },
            onDismiss = { showQuickReplSheet = false },
        )
    }

    // One-Tap AI Code Error Fix Preview Dialog
    if (proAiEnabled && state.aiQuickFixState !is AiQuickFixUiState.Idle) {
        AiQuickFixPreviewDialog(
            state = state.aiQuickFixState,
            onApplyFix = { fixedCode ->
                foldedStartLines = emptySet()
                viewModel.applyAiQuickFix(fixedCode)
            },
            onRetry = { viewModel.requestAiQuickFix() },
            onDismiss = { viewModel.dismissAiQuickFix() },
        )
    }

    // Go To Line Dialog (Dark Liquid Glass)
    if (showGoToLineDialog) {
        var lineInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showGoToLineDialog = false },
            containerColor = LiquidGlassFillHeavy,
            shape = RoundedCornerShape(28.dp),
            title = { Text("الانتقال إلى سطر", color = IdeTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    LiquidGlassTextField(
                        value = lineInput,
                        onValueChange = { lineInput = it.filter { ch -> ch.isDigit() } },
                        placeholder = "أدخل رقم السطر (مثلاً 42)...",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("goto_line_input"),
                    )
                }
            },
            confirmButton = {
                LiquidGlassPrimaryButton(
                    onClick = {
                        lineInput.toIntOrNull()?.let {
                            foldedStartLines = emptySet()
                            localJumpLine = it
                        }
                        showGoToLineDialog = false
                    },
                    cornerRadius = 16.dp,
                ) { Text("انتقال", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showGoToLineDialog = false }) { Text("إلغاء", color = IdeTextSecondary) }
            },
        )
    }

    // New File / New Folder Dialog
    newItemDialog?.let { (isFolder, parentDir) ->
        val prefix = if (parentDir.isBlank()) "" else "$parentDir/"
        var pathInput by remember(isFolder, parentDir) {
            mutableStateOf(prefix + if (isFolder) "components" else "page.php")
        }
        AlertDialog(
            onDismissRequest = { newItemDialog = null },
            containerColor = LiquidGlassFillHeavy,
            shape = RoundedCornerShape(28.dp),
            title = { Text(if (isFolder) "مجلد جديد" else "ملف جديد", color = IdeTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!isFolder) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf(".php", ".html", ".css", ".js", ".json", ".sql")) { ext ->
                                LiquidGlassChip(
                                    label = ext,
                                    selected = pathInput.endsWith(ext, ignoreCase = true),
                                    onClick = {
                                        val base = pathInput.substringBeforeLast('.', pathInput).ifBlank { "${prefix}file" }
                                        pathInput = base + ext
                                    },
                                )
                            }
                        }
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        LiquidGlassTextField(
                            value = pathInput,
                            onValueChange = { pathInput = it },
                            placeholder = if (isFolder) "Folder path" else "File path (e.g. js/app.js)",
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                LiquidGlassPrimaryButton(
                    onClick = {
                        viewModel.createFileOrFolder(pathInput, isFolder)
                        newItemDialog = null
                    },
                    cornerRadius = 16.dp,
                ) { Text("إنشاء", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { newItemDialog = null }) { Text("إلغاء", color = IdeTextSecondary) }
            },
        )
    }

    // Rename Dialog
    renameTarget?.let { node ->
        var newName by remember(node) { mutableStateOf(node.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = LiquidGlassFillHeavy,
            shape = RoundedCornerShape(28.dp),
            title = { Text("إعادة التسمية", color = IdeTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    LiquidGlassTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                LiquidGlassPrimaryButton(
                    onClick = {
                        viewModel.renameItem(node.relativePath, newName)
                        renameTarget = null
                    },
                    cornerRadius = 16.dp,
                ) { Text("حفظ", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("إلغاء", color = IdeTextSecondary) }
            },
        )
    }
}

@Composable
private fun EditorSidePanelContent(
    panel: VsCodeActivityPanel,
    state: WorkspaceUiState,
    theme: EditorThemePalette,
    viewModel: PhpStudioViewModel,
    onJumpToLine: (Int) -> Unit,
    onInsertSnippet: (CodeSnippetItem) -> Unit,
    onCreateFileIn: (String) -> Unit,
    onCreateFolderIn: (String) -> Unit,
    onImportDocsTo: (String) -> Unit,
    onImportImagesTo: (String) -> Unit,
    onRenameItem: (ProjectFileNode) -> Unit,
    onAfterMobileSelection: () -> Unit,
    onClose: (() -> Unit)?,
) {
    when (panel) {
        VsCodeActivityPanel.EXPLORER -> VsCodeExplorerPanel(
            projectName = state.project?.name ?: "المشروع",
            fileTree = state.fileTree,
            activeFilePath = state.activeFilePath,
            collapsedFolders = state.collapsedFolders,
            clipboard = state.fileClipboard,
            theme = theme,
            onSelectFile = {
                viewModel.openFileInEditor(it)
                onAfterMobileSelection()
            },
            onToggleFolder = { viewModel.toggleFolderCollapsed(it) },
            onCollapseAll = { viewModel.collapseAllFolders() },
            onExpandAll = { viewModel.expandAllFolders() },
            onCreateFileIn = onCreateFileIn,
            onCreateFolderIn = onCreateFolderIn,
            onImportDocsTo = onImportDocsTo,
            onImportImagesTo = onImportImagesTo,
            onCopyItem = { viewModel.copyItemToClipboard(it.relativePath) },
            onCutItem = { viewModel.cutItemToClipboard(it.relativePath) },
            onPasteInto = { viewModel.pasteClipboardInto(it) },
            onClearClipboard = { viewModel.clearClipboard() },
            onDuplicateItem = { viewModel.duplicateItem(it.relativePath) },
            onRenameItem = onRenameItem,
            onDeleteItem = { viewModel.deleteItem(it.relativePath) },
            onClosePanel = onClose,
        )
        VsCodeActivityPanel.SEARCH -> VsCodeGlobalSearchPanel(
            query = state.globalSearchQuery,
            results = state.globalSearchResults,
            isSearching = state.isGlobalSearching,
            theme = theme,
            onQueryChange = { viewModel.updateGlobalSearchQuery(it) },
            onSelectMatch = { match ->
                viewModel.openFileInEditor(match.relativePath, jumpToLine = match.lineNumber)
                onAfterMobileSelection()
            },
            onClosePanel = onClose,
        )
        VsCodeActivityPanel.OUTLINE -> VsCodeOutlinePanel(
            filePath = state.activeFilePath,
            symbols = state.documentSymbols,
            theme = theme,
            onJumpToLine = { line ->
                onJumpToLine(line)
                onAfterMobileSelection()
            },
            onClosePanel = onClose,
        )
        VsCodeActivityPanel.PROBLEMS -> VsCodeProblemsPanel(
            filePath = state.activeFilePath,
            diagnostics = state.diagnostics,
            theme = theme,
            onJumpToLine = { line ->
                onJumpToLine(line)
                onAfterMobileSelection()
            },
            onClosePanel = onClose,
        )
        VsCodeActivityPanel.EXTENSIONS -> VsCodeExtensionsPanel(
            enabledExtensions = state.editorConfig.enabledExtensions,
            theme = theme,
            onToggleExtension = { viewModel.toggleExtension(it) },
            onClosePanel = onClose,
        )
        VsCodeActivityPanel.SNIPPETS -> VsCodeSnippetsPanel(
            theme = theme,
            onInsertSnippet = { snip ->
                onInsertSnippet(snip)
                onAfterMobileSelection()
            },
            onClosePanel = onClose,
        )
        VsCodeActivityPanel.THEMES -> VsCodeThemesPanel(
            config = state.editorConfig,
            theme = theme,
            onUpdateConfig = { viewModel.updateEditorConfig(it) },
            onClosePanel = onClose,
        )
    }
}

@Composable
private fun VsCodeMultiFileTabBar(
    openTabs: List<String>,
    projectFiles: List<ProjectFileNode>,
    activeFilePath: String?,
    tabBuffers: Map<String, com.example.ui.viewmodel.EditorTabBuffer>,
    activeIsDirty: Boolean,
    theme: EditorThemePalette,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCloseOtherTabs: (String) -> Unit,
    onCloseAllTabs: () -> Unit,
    onSaveAll: () -> Unit,
    onNewFile: () -> Unit,
) {
    val tabRowState = rememberLazyListState()
    var showFilePickerMenu by remember { mutableStateOf(false) }
    var showTabActionsMenu by remember { mutableStateOf(false) }

    // Smoothly auto-scroll active tab into view when switching files
    LaunchedEffect(activeFilePath, openTabs) {
        val idx = openTabs.indexOf(activeFilePath)
        if (idx >= 0) {
            tabRowState.animateScrollToItem(idx)
        }
    }

    // Detect duplicate basenames across open tabs so we show a compact parent folder hint
    val duplicateNames = remember(openTabs) {
        openTabs.groupingBy { it.substringAfterLast('/') }.eachCount().filterValues { it > 1 }.keys
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .background(theme.tabBarBg)
                .padding(horizontal = 4.dp, vertical = 2.dp)
                .testTag("vscode_tab_bar"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (openTabs.isEmpty()) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "اضغط على أيقونة الملفات لفتح تبويب جديد",
                        fontSize = 11.5.sp,
                        color = theme.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                LazyRow(
                    state = tabRowState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                ) {
                    items(openTabs, key = { it }) { tabPath ->
                        val isActive = tabPath == activeFilePath
                        val isTabDirty = if (isActive) activeIsDirty else (tabBuffers[tabPath]?.isDirty == true)
                        val fileName = tabPath.substringAfterLast('/')
                        val parentHint = if (fileName in duplicateNames && '/' in tabPath) {
                            tabPath.substringBeforeLast('/').substringAfterLast('/')
                        } else {
                            null
                        }
                        val extColor = fileExtensionColor(fileName, false, theme)
                        val tabShape = RoundedCornerShape(12.dp)

                        Surface(
                            onClick = { onSelectTab(tabPath) },
                            shape = tabShape,
                            color = if (isActive) theme.tabActiveBg else theme.tabInactiveBg.copy(alpha = 0.72f),
                            border = BorderStroke(
                                width = if (isActive) 1.2.dp else 0.8.dp,
                                brush = if (isActive) {
                                    Brush.linearGradient(listOf(LiquidRimCyan, LiquidRimBlue, LiquidRimViolet))
                                } else {
                                    Brush.linearGradient(listOf(theme.border, theme.border))
                                },
                            ),
                            modifier = Modifier
                                .fillMaxHeight()
                                .testTag("editor_tab_$fileName"),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(extColor),
                                )
                                Column(verticalArrangement = Arrangement.Center) {
                                    Text(
                                        text = fileName,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isActive) theme.textPrimary else theme.textSecondary,
                                        maxLines = 1,
                                    )
                                    if (parentHint != null) {
                                        Text(
                                            text = parentHint,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 9.sp,
                                            color = theme.textMuted,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                if (isTabDirty) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(ServerEmerald),
                                    )
                                }
                                IconButton(
                                    onClick = { onCloseTab(tabPath) },
                                    modifier = Modifier
                                        .size(24.dp)
                                        .testTag("close_tab_$fileName"),
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "إغلاق تبويب $fileName",
                                        tint = if (isActive) theme.textSecondary else theme.textMuted,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quick Project File Switcher / Opener Dropdown right in the top tab bar
            Box {
                Surface(
                    onClick = { showFilePickerMenu = true },
                    shape = RoundedCornerShape(11.dp),
                    color = LiquidGlassFillDense,
                    border = BorderStroke(1.dp, LiquidRimCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("tab_bar_open_files_picker_btn"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Default.FolderOpen,
                            contentDescription = "فتح أو التبديل بين ملفات المشروع",
                            tint = LiquidRimCyan,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "${openTabs.size}/${projectFiles.size}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = IdeTextPrimary,
                        )
                    }
                }

                DropdownMenu(
                    expanded = showFilePickerMenu,
                    onDismissRequest = { showFilePickerMenu = false },
                    containerColor = LiquidGlassFillHeavy,
                ) {
                    if (projectFiles.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("لا توجد ملفات في المشروع", color = IdeTextSecondary, fontSize = 12.sp) },
                            onClick = { showFilePickerMenu = false },
                        )
                    } else {
                        projectFiles.forEach { fileNode ->
                            val isOpen = fileNode.relativePath in openTabs
                            val isCurrent = fileNode.relativePath == activeFilePath
                            val dotColor = fileExtensionColor(fileNode.name, false, theme)
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(dotColor),
                                        )
                                        Text(
                                            text = fileNode.relativePath,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 12.sp,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isCurrent) LiquidRimCyan else IdeTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (isOpen) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = "مفتوح",
                                                tint = if (isCurrent) LiquidRimCyan else ServerEmerald,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    showFilePickerMenu = false
                                    onSelectTab(fileNode.relativePath)
                                },
                            )
                        }
                    }
                }
            }

            // New File button
            IconButton(
                onClick = onNewFile,
                modifier = Modifier
                    .size(34.dp)
                    .testTag("tab_bar_new_file_btn"),
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "ملف جديد",
                    tint = theme.textPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }

            // Tab Management Overflow Menu (Save All, Close Others, Close All)
            if (openTabs.isNotEmpty()) {
                Box {
                    IconButton(
                        onClick = { showTabActionsMenu = true },
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("tab_bar_actions_menu_btn"),
                    ) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "خيارات التبويبات",
                            tint = theme.textSecondary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = showTabActionsMenu,
                        onDismissRequest = { showTabActionsMenu = false },
                        containerColor = LiquidGlassFillHeavy,
                    ) {
                        DropdownMenuItem(
                            text = { Text("حفظ جميع الملفات المفتوحة", color = IdeTextPrimary, fontSize = 12.5.sp) },
                            onClick = {
                                showTabActionsMenu = false
                                onSaveAll()
                            },
                        )
                        if (activeFilePath != null && openTabs.size > 1) {
                            DropdownMenuItem(
                                text = { Text("إغلاق التبويبات الأخرى", color = IdeTextPrimary, fontSize = 12.5.sp) },
                                onClick = {
                                    showTabActionsMenu = false
                                    onCloseOtherTabs(activeFilePath)
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("إغلاق جميع التبويبات", color = LogError, fontSize = 12.5.sp) },
                            onClick = {
                                showTabActionsMenu = false
                                onCloseAllTabs()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IntelliSenseStrip(
    completions: List<CompletionItem>,
    theme: EditorThemePalette,
    onPickCompletion: (CompletionItem) -> Unit,
) {
    HorizontalDivider(color = theme.border)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.sidebarBg)
                .testTag("intellisense_strip"),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(completions, key = { index, item -> "${index}_${item.kind}_${item.label}" }) { _, item ->
                val badgeColor = when (item.kind) {
                    CompletionKind.EMMET -> Color(0xFF34D399)
                    CompletionKind.SNIPPET -> theme.accent
                    CompletionKind.VARIABLE -> theme.syntaxVariable
                    CompletionKind.FUNCTION -> theme.syntaxFunction
                    CompletionKind.TAG -> theme.syntaxTag
                    CompletionKind.PROPERTY -> theme.syntaxAttribute
                    CompletionKind.CLASS -> theme.syntaxClass
                    CompletionKind.KEYWORD -> theme.syntaxKeyword
                }
                Surface(
                    onClick = { onPickCompletion(item) },
                    color = LiquidGlassFillDense,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            color = badgeColor.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(5.dp),
                        ) {
                            Text(
                                text = item.kind.badge,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                        Column {
                            Text(
                                text = item.label,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = theme.textPrimary,
                                maxLines = 1,
                            )
                            Text(
                                text = item.detail,
                                fontSize = 10.sp,
                                color = theme.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
