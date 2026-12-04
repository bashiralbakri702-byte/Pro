package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiQuickFixUiState
import com.example.ai.EditorAiQuickFixService
import com.example.data.local.AppDatabase
import com.example.data.local.BlankProjectStarter
import com.example.data.local.ExecutionLogEntity
import com.example.data.local.FileHistorySnapshot
import com.example.data.local.FullBackupArchiveManager
import com.example.data.local.LocalHistoryAndBookmarksStore
import com.example.data.local.PhpProjectEntity
import com.example.data.local.ProjectFileNode
import com.example.data.local.ProjectRunMode
import com.example.data.local.ProjectSearchMatch
import com.example.data.local.ProjectStorageManager
import com.example.data.local.RemoteServerProfileEntity
import com.example.data.local.RemoteServerType
import com.example.data.local.StarterTemplate
import com.example.data.repository.PhpStudioRepository
import com.example.data.repository.RemoteProbeResult
import com.example.php.engine.LocalPhpHttpServer
import com.example.php.engine.PhpHttpRequest
import com.example.php.engine.PhpInterpreter
import com.example.php.engine.ServerRuntimeState
import com.example.ui.editor.CodeEditorConfig
import com.example.ui.editor.CodeIntelligenceEngine
import com.example.ui.editor.CodeLanguage
import com.example.ui.editor.DocumentOutlineExtractor
import com.example.ui.editor.DocumentSymbol
import com.example.ui.editor.EditorDiagnostic
import com.example.ui.editor.EditorExtensionId
import com.example.ui.editor.EditorPreferencesStore
import com.example.ui.editor.MultiLanguageLinter
import com.example.ui.screens.QuickReplExecutionResult
import com.example.ui.sqlite.PdoQueryTemplate
import com.example.ui.sqlite.SqliteColumnInfo
import com.example.ui.sqlite.SqliteDatabaseSummary
import com.example.ui.sqlite.SqliteInspectorHelper
import com.example.ui.sqlite.SqliteQueryHistoryEntry
import com.example.ui.sqlite.SqliteQueryHistoryStore
import com.example.ui.sqlite.SqliteQueryResult
import com.example.ui.sqlite.SqlScriptExecutionPreview
import com.example.ui.sqlite.SqliteStarterPreset
import com.example.ui.sqlite.SqliteTableInfo
import com.example.ui.sqlite.SqliteTablePage
import com.example.ui.sqlite.WorkspacePreviewMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

enum class WorkspaceTab(val label: String) {
    EDITOR("المحرر"),
    PREVIEW("المعاينة"),
    CONSOLE("السجل"),
    DATABASE("SQLite"),
    SETTINGS("الإعدادات"),
}

data class EditorTabBuffer(
    val relativePath: String,
    val content: String,
    val isDirty: Boolean = false,
    val undoStack: List<String> = emptyList(),
    val redoStack: List<String> = emptyList(),
)

enum class FileClipboardOp { COPY, CUT }

data class FileClipboardItem(
    val relativePath: String,
    val op: FileClipboardOp,
)

sealed interface AutoSaveStatus {
    data object Idle : AutoSaveStatus
    data object Saving : AutoSaveStatus
    data class Saved(val timestampMillis: Long) : AutoSaveStatus
    data class Error(val message: String) : AutoSaveStatus
}

data class WorkspaceUiState(
    val project: PhpProjectEntity? = null,
    val activeTab: WorkspaceTab = WorkspaceTab.EDITOR,
    val fileTree: List<ProjectFileNode> = emptyList(),
    val openTabs: List<String> = emptyList(),
    val tabBuffers: Map<String, EditorTabBuffer> = emptyMap(),
    val activeFilePath: String? = null,
    val editorText: String = "",
    val isDirty: Boolean = false,
    val autoSaveStatus: AutoSaveStatus = AutoSaveStatus.Idle,
    val isZenMode: Boolean = false,
    val bookmarkedLines: Set<Int> = emptySet(),
    val historySnapshots: List<FileHistorySnapshot> = emptyList(),
    val aiQuickFixState: AiQuickFixUiState = AiQuickFixUiState.Idle,
    val quickReplResult: QuickReplExecutionResult = QuickReplExecutionResult(),
    val undoStack: List<String> = emptyList(),
    val redoStack: List<String> = emptyList(),
    val collapsedFolders: Set<String> = emptySet(),
    val fileClipboard: FileClipboardItem? = null,
    val globalSearchQuery: String = "",
    val globalSearchResults: List<ProjectSearchMatch> = emptyList(),
    val isGlobalSearching: Boolean = false,
    val editorConfig: CodeEditorConfig = CodeEditorConfig(),
    val diagnostics: List<EditorDiagnostic> = emptyList(),
    val documentSymbols: List<DocumentSymbol> = emptyList(),
    val targetScrollLine: Int? = null,
    val previewUrl: String = "",
    val previewReloadNonce: Int = 0,
    val previewMode: WorkspacePreviewMode = WorkspacePreviewMode.WEB,
    val sqlScriptPreview: SqlScriptExecutionPreview? = null,
    val isSqlPreviewRunning: Boolean = false,
    val sqliteFiles: List<String> = emptyList(),
    val selectedSqliteFile: String? = null,
    val sqliteDbSummary: SqliteDatabaseSummary? = null,
    val sqliteTables: List<SqliteTableInfo> = emptyList(),
    val selectedSqliteTable: String? = null,
    val sqliteTablePage: SqliteTablePage? = null,
    val sqliteBrowserLoading: Boolean = false,
    val sqliteQueryHistory: List<SqliteQueryHistoryEntry> = emptyList(),
    val sqlInput: String = "",
    val pdoCodeInput: String = "",
    val sqlResult: SqliteQueryResult? = null,
)

class PhpStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    val storage = ProjectStorageManager(application)
    val metaStore = LocalHistoryAndBookmarksStore(application)
    val sqliteHistoryStore = SqliteQueryHistoryStore(application)
    private val backupArchiveManager = FullBackupArchiveManager(application, storage, metaStore)
    private val aiQuickFixService = EditorAiQuickFixService()
    private val editorPrefs = EditorPreferencesStore(application)
    private val repository = PhpStudioRepository(db, storage)
    private val httpServer = LocalPhpHttpServer()
    private val autoSaveMutex = Mutex()
    private var autoSaveJob: Job? = null
    private var aiQuickFixJob: Job? = null

    val projects: StateFlow<List<PhpProjectEntity>> = repository.allProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val remoteProfiles: StateFlow<List<RemoteServerProfileEntity>> = repository.allRemoteProfiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val serverState: StateFlow<ServerRuntimeState> = httpServer.state

    private val _workspace = MutableStateFlow(WorkspaceUiState(editorConfig = editorPrefs.loadConfig()))
    val workspace: StateFlow<WorkspaceUiState> = _workspace.asStateFlow()

    private val _workspaceLogs = MutableStateFlow<List<ExecutionLogEntity>>(emptyList())
    val workspaceLogs: StateFlow<List<ExecutionLogEntity>> = _workspaceLogs.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val _remoteProbeResult = MutableStateFlow<Pair<String, RemoteProbeResult>?>(null)
    val remoteProbeResult: StateFlow<Pair<String, RemoteProbeResult>?> = _remoteProbeResult.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents = _toastEvents.asSharedFlow()

    private var logsObserveJob: Job? = null
    private var projectObserveJob: Job? = null
    private var globalSearchJob: Job? = null
    private var analysisJob: Job? = null

    fun createBlankProject(
        name: String,
        starter: BlankProjectStarter,
        port: Int,
        onCreated: (String) -> Unit,
    ) {
        viewModelScope.launch {
            _isImporting.value = true
            try {
                val safePort = port.coerceIn(1024, 65535)
                val project = repository.createBlankProject(name, starter, safePort)
                _toastEvents.tryEmit("تم إنشاء المشروع الفارغ '${project.name}'")
                onCreated(project.id)
            } catch (e: Exception) {
                _toastEvents.tryEmit("تعذر إنشاء المشروع الفارغ: ${e.message}")
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun createFromTemplate(name: String, template: StarterTemplate, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            _isImporting.value = true
            try {
                val port = 8080 + (projects.value.size % 50)
                val project = repository.createStarterProject(name, template, port)
                _toastEvents.tryEmit("تم إنشاء المشروع '${project.name}'")
                onCreated(project.id)
            } catch (e: Exception) {
                _toastEvents.tryEmit("تعذر إنشاء المشروع: ${e.message}")
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun createAiGeneratedProject(
        name: String,
        entryFile: String,
        files: List<Pair<String, String>>,
        onCreated: (String) -> Unit,
    ) {
        viewModelScope.launch {
            _isImporting.value = true
            try {
                val port = 8080 + (projects.value.size % 50)
                val project = repository.createGeneratedProject(name, entryFile, files, port)
                _toastEvents.tryEmit("تم تثبيت مشروع '${project.name}' (${project.fileCount} ملف) في بيئة PHP")
                onCreated(project.id)
            } catch (e: Exception) {
                _toastEvents.tryEmit("تعذر تثبيت المشروع المولّد: ${e.message}")
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun showToast(message: String) {
        _toastEvents.tryEmit(message)
    }

    fun importFolder(treeUri: Uri, onImported: (String) -> Unit) {
        viewModelScope.launch {
            _isImporting.value = true
            val port = 8080 + (projects.value.size % 50)
            repository.importFolderProject(treeUri, port)
                .onSuccess { project ->
                    _toastEvents.tryEmit("تم استيراد المجلد '${project.name}' (${project.fileCount} ملف)")
                    onImported(project.id)
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.message ?: "فشل استيراد المجلد")
                }
            _isImporting.value = false
        }
    }

    fun importZip(zipUri: Uri, onImported: (String) -> Unit) {
        viewModelScope.launch {
            _isImporting.value = true
            val displayName = resolveUriDisplayName(zipUri)
            val port = 8080 + (projects.value.size % 50)
            repository.importZipProject(zipUri, displayName, port)
                .onSuccess { project ->
                    _toastEvents.tryEmit("تم فك واستيراد '${project.name}' (${project.fileCount} ملف)")
                    onImported(project.id)
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.message ?: "فشل استيراد ملف ZIP")
                }
            _isImporting.value = false
        }
    }

    fun deleteProject(project: PhpProjectEntity) {
        viewModelScope.launch {
            val running = serverState.value
            if (running is ServerRuntimeState.Running && running.projectId == project.id) {
                withContext(Dispatchers.IO) { httpServer.stop() }
            }
            repository.deleteProject(project)
            _toastEvents.tryEmit("تم حذف المشروع '${project.name}'")
        }
    }

    fun exportProjectZip(project: PhpProjectEntity, onReady: (File) -> Unit) {
        viewModelScope.launch {
            storage.exportProjectToZip(project)
                .onSuccess { file -> onReady(file) }
                .onFailure { err -> _toastEvents.tryEmit("فشل تصدير ZIP: ${err.message}") }
        }
    }

    fun openWorkspace(projectId: String, initialTab: WorkspaceTab = WorkspaceTab.EDITOR) {
        projectObserveJob?.cancel()
        logsObserveJob?.cancel()

        logsObserveJob = viewModelScope.launch {
            repository.observeLogs(projectId).collect { logs ->
                _workspaceLogs.value = logs
            }
        }

        projectObserveJob = viewModelScope.launch {
            val loaded = repository.getProject(projectId) ?: return@launch
            val tree = repository.listTree(loaded.rootPath)
            val editableExts = setOf("php", "html", "htm", "css", "js", "json", "sql", "txt", "md")
            val editableFiles = tree.filter { node ->
                !node.isDirectory && node.name.substringAfterLast('.', "").lowercase() in editableExts
            }
            val firstFile = tree.firstOrNull { !it.isDirectory && it.relativePath == loaded.entryFile }?.relativePath
                ?: editableFiles.firstOrNull()?.relativePath
                ?: tree.firstOrNull { !it.isDirectory }?.relativePath

            // Pre-open the entry file plus up to 3 sibling editable files as ready-to-switch top tabs
            val initialTabs = buildList {
                if (firstFile != null) add(firstFile)
                editableFiles
                    .map { it.relativePath }
                    .filter { it != firstFile }
                    .take(3)
                    .forEach { add(it) }
            }
            val initialBuffers = initialTabs.associateWith { rel ->
                EditorTabBuffer(
                    relativePath = rel,
                    content = storage.readFileText(loaded.rootPath, rel),
                )
            }
            val initialText = firstFile?.let { initialBuffers[it]?.content } ?: ""

            val initialBookmarks = if (firstFile != null) {
                metaStore.loadBookmarks(loaded.id, firstFile)
            } else {
                emptySet()
            }

            val initialPreviewMode = if (
                loaded.entryFile.endsWith(".sql", ignoreCase = true) ||
                firstFile?.endsWith(".sql", ignoreCase = true) == true
            ) {
                WorkspacePreviewMode.SQL
            } else {
                WorkspacePreviewMode.WEB
            }

            _workspace.value = WorkspaceUiState(
                project = loaded,
                activeTab = initialTab,
                fileTree = tree,
                openTabs = initialTabs,
                tabBuffers = initialBuffers,
                activeFilePath = firstFile,
                editorText = initialText,
                isDirty = false,
                autoSaveStatus = AutoSaveStatus.Saved(System.currentTimeMillis()),
                bookmarkedLines = initialBookmarks,
                editorConfig = editorPrefs.loadConfig(),
                previewMode = initialPreviewMode,
            )

            if (firstFile != null) {
                viewModelScope.launch {
                    metaStore.recordSnapshot(loaded.id, firstFile, initialText, label = "بداية الجلسة", force = false)
                }
            }
            scheduleCodeAnalysis(immediate = true)
            refreshSqliteFiles()

            // Start or attach server automatically when entering workspace
            if (loaded.runMode == ProjectRunMode.LOCAL_ENGINE.name) {
                val cur = serverState.value
                if (cur !is ServerRuntimeState.Running || cur.projectId != loaded.id) {
                    startLocalServer(loaded)
                } else {
                    _workspace.update { it.copy(previewUrl = "${cur.baseUrl}/${loaded.entryFile}") }
                }
            } else {
                val remote = loaded.remoteProfileId?.let { repository.getRemoteProfile(it) }
                if (remote != null) {
                    _workspace.update {
                        it.copy(previewUrl = "${remote.baseUrl}/${loaded.entryFile.trimStart('/')}")
                    }
                }
            }

            repository.observeProject(projectId).collect { updated ->
                if (updated != null) {
                    _workspace.update { it.copy(project = updated) }
                }
            }
        }
    }

    fun selectTab(tab: WorkspaceTab) {
        _workspace.update { it.copy(activeTab = tab) }
        when (tab) {
            WorkspaceTab.DATABASE -> refreshSqliteFiles()
            WorkspaceTab.PREVIEW -> {
                val state = _workspace.value
                val project = state.project ?: return
                viewModelScope.launch {
                    saveAllOpenFilesSuspend(showToast = false)
                    if (project.runMode == ProjectRunMode.LOCAL_ENGINE.name) {
                        val running = serverState.value
                        if (running !is ServerRuntimeState.Running || running.projectId != project.id) {
                            startLocalServer(project)
                        } else {
                            val targetUrl = "${running.baseUrl}/${project.entryFile}"
                            _workspace.update {
                                it.copy(
                                    previewUrl = it.previewUrl.ifBlank { targetUrl },
                                    previewReloadNonce = it.previewReloadNonce + 1,
                                )
                            }
                        }
                    }
                }
            }
            else -> Unit
        }
    }

    fun openFileInEditor(relativePath: String, jumpToLine: Int? = null) {
        val state = _workspace.value
        val project = state.project ?: return

        // Persist current active tab's buffer in memory before switching tabs
        val updatedBuffers = state.tabBuffers.toMutableMap()
        state.activeFilePath?.let { curPath ->
            updatedBuffers[curPath] = EditorTabBuffer(
                relativePath = curPath,
                content = state.editorText,
                isDirty = state.isDirty,
                undoStack = state.undoStack,
                redoStack = state.redoStack,
            )
        }

        val targetBuffer = updatedBuffers[relativePath] ?: EditorTabBuffer(
            relativePath = relativePath,
            content = storage.readFileText(project.rootPath, relativePath),
        ).also { updatedBuffers[relativePath] = it }

        val updatedTabs = if (relativePath in state.openTabs) state.openTabs else state.openTabs + relativePath

        _workspace.update {
            it.copy(
                openTabs = updatedTabs,
                tabBuffers = updatedBuffers,
                activeFilePath = relativePath,
                editorText = targetBuffer.content,
                isDirty = targetBuffer.isDirty,
                undoStack = targetBuffer.undoStack,
                redoStack = targetBuffer.redoStack,
                targetScrollLine = jumpToLine,
                activeTab = WorkspaceTab.EDITOR,
                bookmarkedLines = emptySet(),
            )
        }
        viewModelScope.launch {
            val bms = metaStore.loadBookmarks(project.id, relativePath)
            metaStore.recordSnapshot(project.id, relativePath, targetBuffer.content, label = "فتح الملف", force = false)
            if (_workspace.value.activeFilePath == relativePath) {
                _workspace.update { it.copy(bookmarkedLines = bms) }
            }
        }
        scheduleCodeAnalysis(immediate = true)
    }

    fun closeTab(relativePath: String) {
        val state = _workspace.value
        val project = state.project ?: return
        if (relativePath !in state.openTabs) return

        // Auto-save closing tab if dirty so no user work is silently lost
        if (state.activeFilePath == relativePath && state.isDirty) {
            storage.writeFileText(project.rootPath, relativePath, state.editorText)
        } else {
            val buf = state.tabBuffers[relativePath]
            if (buf != null && buf.isDirty) {
                storage.writeFileText(project.rootPath, relativePath, buf.content)
            }
        }

        val closedIdx = state.openTabs.indexOf(relativePath)
        val remainingTabs = state.openTabs.filterNot { it == relativePath }
        val remainingBuffers = state.tabBuffers - relativePath

        if (state.activeFilePath != relativePath) {
            _workspace.update {
                it.copy(openTabs = remainingTabs, tabBuffers = remainingBuffers)
            }
            return
        }

        val nextPath = remainingTabs.getOrNull((closedIdx - 1).coerceAtLeast(0)) ?: remainingTabs.firstOrNull()
        val nextBuffer = nextPath?.let { remainingBuffers[it] ?: EditorTabBuffer(it, storage.readFileText(project.rootPath, it)) }

        _workspace.update {
            it.copy(
                openTabs = remainingTabs,
                tabBuffers = if (nextPath != null && nextBuffer != null) remainingBuffers + (nextPath to nextBuffer) else remainingBuffers,
                activeFilePath = nextPath,
                editorText = nextBuffer?.content ?: "",
                isDirty = nextBuffer?.isDirty ?: false,
                undoStack = nextBuffer?.undoStack ?: emptyList(),
                redoStack = nextBuffer?.redoStack ?: emptyList(),
            )
        }
        scheduleCodeAnalysis(immediate = true)
    }

    fun closeOtherTabs(keepPath: String) {
        val state = _workspace.value
        val project = state.project ?: return
        state.openTabs.filter { it != keepPath }.forEach { path ->
            val buf = if (path == state.activeFilePath) {
                EditorTabBuffer(path, state.editorText, state.isDirty)
            } else {
                state.tabBuffers[path]
            }
            if (buf != null && buf.isDirty) {
                storage.writeFileText(project.rootPath, path, buf.content)
            }
        }
        val keepBuf = if (keepPath == state.activeFilePath) {
            EditorTabBuffer(keepPath, state.editorText, state.isDirty, state.undoStack, state.redoStack)
        } else {
            state.tabBuffers[keepPath] ?: EditorTabBuffer(keepPath, storage.readFileText(project.rootPath, keepPath))
        }
        _workspace.update {
            it.copy(
                openTabs = listOf(keepPath),
                tabBuffers = mapOf(keepPath to keepBuf),
                activeFilePath = keepPath,
                editorText = keepBuf.content,
                isDirty = keepBuf.isDirty,
                undoStack = keepBuf.undoStack,
                redoStack = keepBuf.redoStack,
            )
        }
    }

    fun closeAllTabs() {
        val state = _workspace.value
        if (state.project == null || state.openTabs.isEmpty()) return
        viewModelScope.launch {
            saveAllOpenFilesSuspend(showToast = false)
            _workspace.update {
                it.copy(
                    openTabs = emptyList(),
                    tabBuffers = emptyMap(),
                    activeFilePath = null,
                    editorText = "",
                    isDirty = false,
                    undoStack = emptyList(),
                    redoStack = emptyList(),
                    diagnostics = emptyList(),
                    documentSymbols = emptyList(),
                )
            }
            _toastEvents.tryEmit("تم حفظ وإغلاق جميع التبويبات")
        }
    }

    fun clearTargetScrollLine() {
        _workspace.update { it.copy(targetScrollLine = null) }
    }

    fun onEditorTextChange(newText: String) {
        val cur = _workspace.value
        if (newText == cur.editorText) return
        val newUndo = (cur.undoStack + cur.editorText).takeLast(50)
        val path = cur.activeFilePath
        val nextBuffers = if (path != null) {
            cur.tabBuffers + (
                path to EditorTabBuffer(
                    relativePath = path,
                    content = newText,
                    isDirty = true,
                    undoStack = newUndo,
                    redoStack = emptyList(),
                )
            )
        } else {
            cur.tabBuffers
        }
        _workspace.update {
            it.copy(
                editorText = newText,
                isDirty = true,
                autoSaveStatus = AutoSaveStatus.Saving,
                undoStack = newUndo,
                redoStack = emptyList(),
                tabBuffers = nextBuffers,
            )
        }
        triggerImmediateAutoSave(path, newText)
        scheduleCodeAnalysis(immediate = false)
    }

    fun undoEdit() {
        val cur = _workspace.value
        val prev = cur.undoStack.lastOrNull() ?: return
        val newUndo = cur.undoStack.dropLast(1)
        val newRedo = (cur.redoStack + cur.editorText).takeLast(50)
        val path = cur.activeFilePath
        val nextBuffers = if (path != null) {
            cur.tabBuffers + (path to EditorTabBuffer(path, prev, true, newUndo, newRedo))
        } else {
            cur.tabBuffers
        }
        _workspace.update {
            it.copy(
                editorText = prev,
                isDirty = true,
                autoSaveStatus = AutoSaveStatus.Saving,
                undoStack = newUndo,
                redoStack = newRedo,
                tabBuffers = nextBuffers,
            )
        }
        triggerImmediateAutoSave(path, prev)
        scheduleCodeAnalysis(immediate = true)
    }

    fun redoEdit() {
        val cur = _workspace.value
        val next = cur.redoStack.lastOrNull() ?: return
        val newUndo = (cur.undoStack + cur.editorText).takeLast(50)
        val newRedo = cur.redoStack.dropLast(1)
        val path = cur.activeFilePath
        val nextBuffers = if (path != null) {
            cur.tabBuffers + (path to EditorTabBuffer(path, next, true, newUndo, newRedo))
        } else {
            cur.tabBuffers
        }
        _workspace.update {
            it.copy(
                editorText = next,
                isDirty = true,
                autoSaveStatus = AutoSaveStatus.Saving,
                undoStack = newUndo,
                redoStack = newRedo,
                tabBuffers = nextBuffers,
            )
        }
        triggerImmediateAutoSave(path, next)
        scheduleCodeAnalysis(immediate = true)
    }

    /**
     * Immediate background auto-save on every edit with mutex serialization so rapid keystrokes
     * never race on disk and never block the main UI thread.
     */
    private fun triggerImmediateAutoSave(relativePath: String?, contentSnapshot: String) {
        val project = _workspace.value.project ?: return
        val path = relativePath ?: return
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            val savedOk = autoSaveMutex.withLock {
                withContext(Dispatchers.IO) {
                    storage.writeFileText(project.rootPath, path, contentSnapshot)
                }
            }
            if (savedOk) {
                metaStore.recordSnapshot(project.id, path, contentSnapshot, label = "حفظ تلقائي", force = false)
                _workspace.update { cur ->
                    val latestMatches = cur.activeFilePath == path && cur.editorText == contentSnapshot
                    val updatedBuffers = cur.tabBuffers.toMutableMap()
                    updatedBuffers[path]?.let { buf ->
                        if (buf.content == contentSnapshot) {
                            updatedBuffers[path] = buf.copy(isDirty = false)
                        }
                    }
                    cur.copy(
                        isDirty = if (latestMatches) false else cur.isDirty,
                        tabBuffers = updatedBuffers,
                        autoSaveStatus = if (latestMatches) AutoSaveStatus.Saved(System.currentTimeMillis()) else cur.autoSaveStatus,
                    )
                }
            } else {
                _workspace.update { it.copy(autoSaveStatus = AutoSaveStatus.Error("تعذر الحفظ التلقائي")) }
            }
        }
    }

    /**
     * Flushes all open buffers immediately to disk (invoked on lifecycle ON_PAUSE / ON_STOP
     * so no work is ever lost if Android kills or closes the app).
     */
    fun flushAutoSaveNow() {
        val state = _workspace.value
        val project = state.project ?: return
        val toWrite = linkedMapOf<String, String>()
        state.activeFilePath?.let { path ->
            if (state.isDirty) toWrite[path] = state.editorText
        }
        state.tabBuffers.forEach { (path, buf) ->
            if (buf.isDirty && path !in toWrite) toWrite[path] = buf.content
        }
        if (toWrite.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            autoSaveMutex.withLock {
                toWrite.forEach { (path, content) ->
                    storage.writeFileText(project.rootPath, path, content)
                    metaStore.recordSnapshot(project.id, path, content, label = "حفظ عند الإغلاق", force = false)
                }
            }
            _workspace.update { cur ->
                val cleanBuffers = cur.tabBuffers.mapValues { (path, buf) ->
                    if (path in toWrite && buf.content == toWrite[path]) buf.copy(isDirty = false) else buf
                }
                val activeClean = cur.activeFilePath != null &&
                    cur.activeFilePath in toWrite &&
                    cur.editorText == toWrite[cur.activeFilePath]
                cur.copy(
                    isDirty = if (activeClean) false else cur.isDirty,
                    tabBuffers = cleanBuffers,
                    autoSaveStatus = AutoSaveStatus.Saved(System.currentTimeMillis()),
                )
            }
        }
    }

    fun formatActiveFile() {
        val cur = _workspace.value
        val path = cur.activeFilePath ?: return
        val lang = CodeLanguage.fromFilePath(path)
        val formatted = CodeIntelligenceEngine.formatCode(cur.editorText, lang, cur.editorConfig.tabSize)
        if (formatted != cur.editorText) {
            onEditorTextChange(formatted)
            _toastEvents.tryEmit("تم تنسيق الكود تلقائياً ($path)")
        } else {
            _toastEvents.tryEmit("الكود منسّق بالفعل")
        }
    }

    fun updateEditorConfig(transform: (CodeEditorConfig) -> CodeEditorConfig) {
        val next = transform(_workspace.value.editorConfig)
        editorPrefs.saveConfig(next)
        _workspace.update { it.copy(editorConfig = next) }
        scheduleCodeAnalysis(immediate = true)
    }

    fun toggleExtension(extensionId: EditorExtensionId) {
        updateEditorConfig { cfg ->
            val updated = if (extensionId in cfg.enabledExtensions) {
                cfg.enabledExtensions - extensionId
            } else {
                cfg.enabledExtensions + extensionId
            }
            cfg.copy(enabledExtensions = updated)
        }
    }

    private fun scheduleCodeAnalysis(immediate: Boolean = false) {
        analysisJob?.cancel()
        analysisJob = viewModelScope.launch {
            if (!immediate) delay(120)
            val snap = _workspace.value
            val path = snap.activeFilePath
            if (path == null) {
                _workspace.update { it.copy(diagnostics = emptyList(), documentSymbols = emptyList()) }
                return@launch
            }
            val lang = CodeLanguage.fromFilePath(path)
            val text = snap.editorText
            val exts = snap.editorConfig.enabledExtensions
            val (diags, syms) = withContext(Dispatchers.Default) {
                MultiLanguageLinter.analyze(text, lang, exts) to DocumentOutlineExtractor.extract(text, lang)
            }
            _workspace.update { it.copy(diagnostics = diags, documentSymbols = syms) }
        }
    }

    fun saveCurrentFile(showToast: Boolean = true) {
        val state = _workspace.value
        val project = state.project ?: return
        val path = state.activeFilePath ?: return
        val ok = storage.writeFileText(project.rootPath, path, state.editorText)
        if (ok) {
            val updatedBuf = EditorTabBuffer(path, state.editorText, false, state.undoStack, state.redoStack)
            _workspace.update {
                it.copy(
                    isDirty = false,
                    tabBuffers = it.tabBuffers + (path to updatedBuf),
                )
            }
            if (showToast) _toastEvents.tryEmit("تم حفظ $path")
        }
    }

    fun saveAllOpenFiles(showToast: Boolean = true) {
        viewModelScope.launch {
            saveAllOpenFilesSuspend(showToast = showToast)
        }
    }

    private suspend fun saveAllOpenFilesSuspend(showToast: Boolean) {
        val state = _workspace.value
        val project = state.project ?: return
        val (savedCount, updatedBuffers) = withContext(Dispatchers.IO) {
            var count = 0
            val buffers = state.tabBuffers.toMutableMap()

            state.activeFilePath?.let { path ->
                if (state.isDirty && storage.writeFileText(project.rootPath, path, state.editorText)) {
                    buffers[path] = EditorTabBuffer(path, state.editorText, false, state.undoStack, state.redoStack)
                    count++
                }
            }
            state.tabBuffers.forEach { (path, buf) ->
                if (path != state.activeFilePath && buf.isDirty) {
                    if (storage.writeFileText(project.rootPath, path, buf.content)) {
                        buffers[path] = buf.copy(isDirty = false)
                        count++
                    }
                }
            }
            count to buffers
        }
        _workspace.update { it.copy(isDirty = false, tabBuffers = updatedBuffers) }
        if (showToast) {
            _toastEvents.tryEmit(if (savedCount > 0) "تم حفظ $savedCount ملف" else "جميع الملفات محفوظة")
        }
    }

    fun saveAndRun() {
        val state = _workspace.value
        val project = state.project ?: return
        val activePath = state.activeFilePath
        if (activePath?.endsWith(".sql", ignoreCase = true) == true ||
            (activePath == null && project.entryFile.endsWith(".sql", ignoreCase = true))
        ) {
            runActiveSqlFileAndPreview(switchToPreview = true)
            return
        }
        viewModelScope.launch {
            saveAllOpenFilesSuspend(showToast = false)
            repository.touchLastRun(project)
            if (project.runMode == ProjectRunMode.LOCAL_ENGINE.name) {
                val running = serverState.value
                val url = if (running is ServerRuntimeState.Running && running.projectId == project.id) {
                    httpServer.updateProjectConfig(project.entryFile, project.displayErrors)
                    "${running.baseUrl}/${project.entryFile}"
                } else {
                    val started = startLocalServer(project)
                    if (started is ServerRuntimeState.Running) "${started.baseUrl}/${project.entryFile}" else ""
                }
                _workspace.update {
                    it.copy(
                        activeTab = WorkspaceTab.PREVIEW,
                        previewMode = WorkspacePreviewMode.WEB,
                        previewUrl = url.ifBlank { it.previewUrl },
                        previewReloadNonce = it.previewReloadNonce + 1,
                    )
                }
            } else {
                val remote = project.remoteProfileId?.let { repository.getRemoteProfile(it) }
                if (remote != null) {
                    _workspace.update {
                        it.copy(
                            activeTab = WorkspaceTab.PREVIEW,
                            previewUrl = "${remote.baseUrl}/${project.entryFile.trimStart('/')}",
                            previewReloadNonce = it.previewReloadNonce + 1,
                        )
                    }
                } else {
                    _toastEvents.tryEmit("اختر خادماً خارجياً من الإعدادات أولاً")
                }
            }
        }
    }

    fun toggleServerRunning() {
        val project = _workspace.value.project ?: return
        viewModelScope.launch {
            val cur = serverState.value
            if (cur is ServerRuntimeState.Running && cur.projectId == project.id) {
                withContext(Dispatchers.IO) { httpServer.stop() }
                _toastEvents.tryEmit("تم إيقاف الخادم المحلي")
            } else {
                startLocalServer(project)
            }
        }
    }

    private suspend fun startLocalServer(project: PhpProjectEntity): ServerRuntimeState {
        val allowLan = _workspace.value.editorConfig.allowLanServer
        val res = withContext(Dispatchers.IO) {
            httpServer.start(
                projectId = project.id,
                projectRoot = File(project.rootPath),
                entryFile = project.entryFile,
                preferredPort = project.port,
                displayErrors = project.displayErrors,
                allowLanAccess = allowLan,
                onLog = { entry ->
                    viewModelScope.launch(Dispatchers.IO) {
                        repository.appendLog(entry)
                    }
                },
            )
        }
        if (res is ServerRuntimeState.Running) {
            val baseUrl = "${res.baseUrl}/${project.entryFile}"
            _workspace.update {
                it.copy(
                    previewUrl = baseUrl,
                    previewReloadNonce = it.previewReloadNonce + 1,
                )
            }
        }
        return res
    }

    fun createFileOrFolder(relativePath: String, isFolder: Boolean) {
        val project = _workspace.value.project ?: return
        val clean = relativePath.trim().trimStart('/')
        if (clean.isBlank()) return
        val ok = if (isFolder) {
            storage.createNewFolder(project.rootPath, clean)
        } else {
            storage.createNewFile(project.rootPath, clean)
        }
        if (ok) {
            refreshFileTree(project)
            if (!isFolder) openFileInEditor(clean)
        } else {
            _toastEvents.tryEmit("تعذر الإنشاء — قد يكون الاسم موجوداً بالفعل")
        }
    }

    fun renameItem(oldRelativePath: String, newName: String) {
        val project = _workspace.value.project ?: return
        val newRel = storage.renameRelativePath(project.rootPath, oldRelativePath, newName)
        if (newRel != null) {
            refreshFileTree(project)
            val remapPath: (String) -> String = { p ->
                when {
                    p == oldRelativePath -> newRel
                    p.startsWith("$oldRelativePath/") -> newRel + p.removePrefix(oldRelativePath)
                    else -> p
                }
            }
            _workspace.update { cur ->
                val updatedTabs = cur.openTabs.map(remapPath).distinct()
                val updatedBuffers = cur.tabBuffers.entries.associate { (k, v) ->
                    val nk = remapPath(k)
                    nk to v.copy(relativePath = nk)
                }
                cur.copy(
                    openTabs = updatedTabs,
                    tabBuffers = updatedBuffers,
                    activeFilePath = cur.activeFilePath?.let(remapPath),
                )
            }
            _toastEvents.tryEmit("تمت إعادة التسمية إلى $newRel")
        } else {
            _toastEvents.tryEmit("تعذر إعادة التسمية")
        }
    }

    fun deleteItem(relativePath: String) {
        val project = _workspace.value.project ?: return
        if (storage.deleteRelativePath(project.rootPath, relativePath)) {
            refreshFileTree(project)
            val cur = _workspace.value
            val remainingTabs = cur.openTabs.filterNot { it == relativePath || it.startsWith("$relativePath/") }
            val remainingBuffers = cur.tabBuffers.filterKeys { it != relativePath && !it.startsWith("$relativePath/") }
            val needNewActive = cur.activeFilePath == relativePath || cur.activeFilePath?.startsWith("$relativePath/") == true
            if (needNewActive) {
                val next = remainingTabs.firstOrNull() ?: cur.fileTree.firstOrNull { !it.isDirectory }?.relativePath
                val nextBuf = next?.let { remainingBuffers[it] ?: EditorTabBuffer(it, storage.readFileText(project.rootPath, it)) }
                _workspace.update {
                    it.copy(
                        openTabs = if (next != null && next !in remainingTabs) remainingTabs + next else remainingTabs,
                        tabBuffers = if (next != null && nextBuf != null) remainingBuffers + (next to nextBuf) else remainingBuffers,
                        activeFilePath = next,
                        editorText = nextBuf?.content ?: "",
                        isDirty = nextBuf?.isDirty ?: false,
                        undoStack = nextBuf?.undoStack ?: emptyList(),
                        redoStack = nextBuf?.redoStack ?: emptyList(),
                    )
                }
            } else {
                _workspace.update { it.copy(openTabs = remainingTabs, tabBuffers = remainingBuffers) }
            }
            _toastEvents.tryEmit("تم حذف $relativePath")
        }
    }

    fun duplicateItem(relativePath: String) {
        val project = _workspace.value.project ?: return
        val duplicated = storage.duplicateRelativePath(project.rootPath, relativePath)
        if (duplicated != null) {
            refreshFileTree(project)
            if (!File(project.rootPath, duplicated).isDirectory) {
                openFileInEditor(duplicated)
            }
            _toastEvents.tryEmit("تم تكرار العنصر: $duplicated")
        } else {
            _toastEvents.tryEmit("تعذر تكرار العنصر")
        }
    }

    fun copyItemToClipboard(relativePath: String) {
        _workspace.update { it.copy(fileClipboard = FileClipboardItem(relativePath, FileClipboardOp.COPY)) }
        _toastEvents.tryEmit("تم نسخ $relativePath — اختر مجلداً للصق")
    }

    fun cutItemToClipboard(relativePath: String) {
        _workspace.update { it.copy(fileClipboard = FileClipboardItem(relativePath, FileClipboardOp.CUT)) }
        _toastEvents.tryEmit("تم قص $relativePath — اختر مجلداً للنقل")
    }

    fun clearClipboard() {
        _workspace.update { it.copy(fileClipboard = null) }
    }

    fun pasteClipboardInto(targetFolderRelPath: String) {
        val state = _workspace.value
        val project = state.project ?: return
        val clip = state.fileClipboard ?: return
        val resultPath = when (clip.op) {
            FileClipboardOp.COPY -> storage.copyRelativePath(project.rootPath, clip.relativePath, targetFolderRelPath)
            FileClipboardOp.CUT -> storage.moveRelativePath(project.rootPath, clip.relativePath, targetFolderRelPath)
        }
        if (resultPath != null) {
            refreshFileTree(project)
            if (clip.op == FileClipboardOp.CUT) {
                val remapMoved: (String) -> String = { p ->
                    when {
                        p == clip.relativePath -> resultPath
                        p.startsWith("${clip.relativePath}/") -> resultPath + p.removePrefix(clip.relativePath)
                        else -> p
                    }
                }
                _workspace.update { cur ->
                    val updatedTabs = cur.openTabs.map(remapMoved).distinct()
                    val updatedBuffers = cur.tabBuffers.entries.associate { (k, v) ->
                        val nk = remapMoved(k)
                        nk to v.copy(relativePath = nk)
                    }
                    cur.copy(
                        fileClipboard = null,
                        openTabs = updatedTabs,
                        tabBuffers = updatedBuffers,
                        activeFilePath = cur.activeFilePath?.let(remapMoved),
                    )
                }
                _toastEvents.tryEmit("تم النقل إلى $resultPath")
            } else {
                _toastEvents.tryEmit("تم اللصق في $resultPath")
            }
        } else {
            _toastEvents.tryEmit("تعذر تنفيذ اللصق في هذا المجلد")
        }
    }

    fun toggleFolderCollapsed(relativePath: String) {
        _workspace.update { cur ->
            val next = if (relativePath in cur.collapsedFolders) {
                cur.collapsedFolders - relativePath
            } else {
                cur.collapsedFolders + relativePath
            }
            cur.copy(collapsedFolders = next)
        }
    }

    fun collapseAllFolders() {
        val allDirs = _workspace.value.fileTree.filter { it.isDirectory }.map { it.relativePath }.toSet()
        _workspace.update { it.copy(collapsedFolders = allDirs) }
    }

    fun expandAllFolders() {
        _workspace.update { it.copy(collapsedFolders = emptySet()) }
    }

    fun importAssetUris(targetFolderRelPath: String, uris: List<Uri>) {
        val project = _workspace.value.project ?: return
        if (uris.isEmpty()) return
        viewModelScope.launch {
            var importedCount = 0
            var lastTextFile: String? = null
            for (uri in uris) {
                val name = resolveUriDisplayName(uri)
                storage.importFileUri(project.rootPath, targetFolderRelPath, uri, name)
                    .onSuccess { rel ->
                        importedCount++
                        val ext = rel.substringAfterLast('.', "").lowercase()
                        if (ext in setOf("php", "html", "htm", "css", "js", "json", "sql", "txt", "md", "svg")) {
                            lastTextFile = rel
                        }
                    }
            }
            refreshFileTree(project)
            if (importedCount > 0) {
                lastTextFile?.let { openFileInEditor(it) }
                _toastEvents.tryEmit("تم استيراد $importedCount ملف داخل المشروع")
            } else {
                _toastEvents.tryEmit("تعذر استيراد الملفات المحددة")
            }
        }
    }

    fun updateGlobalSearchQuery(query: String) {
        _workspace.update { it.copy(globalSearchQuery = query) }
        globalSearchJob?.cancel()
        val project = _workspace.value.project ?: return
        if (query.trim().length < 2) {
            _workspace.update { it.copy(globalSearchResults = emptyList(), isGlobalSearching = false) }
            return
        }
        globalSearchJob = viewModelScope.launch {
            _workspace.update { it.copy(isGlobalSearching = true) }
            val results = withContext(Dispatchers.IO) {
                storage.searchInProject(project.rootPath, query)
            }
            _workspace.update { it.copy(globalSearchResults = results, isGlobalSearching = false) }
        }
    }

    private fun refreshFileTree(project: PhpProjectEntity) {
        val tree = repository.listTree(project.rootPath)
        _workspace.update { it.copy(fileTree = tree) }
        viewModelScope.launch { repository.updateProject(project) }
    }

    fun updatePreviewUrl(url: String) {
        val trimmed = url.trim()
        val parsed = runCatching { Uri.parse(trimmed) }.getOrNull()
        val scheme = parsed?.scheme?.lowercase()
        val safeUrl = when {
            scheme == "http" || scheme == "https" -> trimmed
            scheme == null && trimmed.isNotEmpty() && !trimmed.contains(':') -> "http://$trimmed"
            else -> {
                _toastEvents.tryEmit("يُسمح فقط بروابط http:// أو https:// في المعاينة")
                return
            }
        }
        _workspace.update {
            it.copy(
                previewUrl = safeUrl,
                previewReloadNonce = it.previewReloadNonce + 1,
            )
        }
    }

    fun reloadPreview() {
        _workspace.update { it.copy(previewReloadNonce = it.previewReloadNonce + 1) }
    }

    fun clearWorkspaceLogs() {
        val projectId = _workspace.value.project?.id ?: return
        viewModelScope.launch { repository.clearLogs(projectId) }
    }

    fun refreshSqliteFiles() {
        val project = _workspace.value.project ?: return
        viewModelScope.launch {
            val dbs = storage.findSqliteFiles(project.rootPath)
            val chosen = _workspace.value.selectedSqliteFile?.takeIf { it in dbs } ?: dbs.firstOrNull()
            _workspace.update { it.copy(sqliteFiles = dbs, selectedSqliteFile = chosen) }
            if (chosen != null) {
                val safeDbFile = storage.resolveSafeChildPath(project.rootPath, chosen)
                if (safeDbFile != null) {
                    loadSqliteTables(safeDbFile, chosen)
                }
            } else {
                _workspace.update {
                    it.copy(
                        sqliteDbSummary = null,
                        sqliteTables = emptyList(),
                        selectedSqliteTable = null,
                        sqliteTablePage = null,
                        sqliteQueryHistory = emptyList(),
                        sqlResult = null,
                        pdoCodeInput = "",
                    )
                }
            }
        }
    }

    fun selectSqliteFile(relPath: String) {
        val project = _workspace.value.project ?: return
        val safeDbFile = storage.resolveSafeChildPath(project.rootPath, relPath) ?: return
        _workspace.update {
            it.copy(
                selectedSqliteFile = relPath,
                selectedSqliteTable = null,
                sqliteTablePage = null,
                sqlResult = null,
            )
        }
        viewModelScope.launch {
            loadSqliteTables(safeDbFile, relPath)
        }
    }

    private suspend fun loadSqliteTables(dbFile: File, dbRelPath: String) {
        val summary = SqliteInspectorHelper.inspectDatabaseSummary(dbFile, dbRelPath)
        val tables = SqliteInspectorHelper.listTables(dbFile)
        val currentSelected = _workspace.value.selectedSqliteTable?.takeIf { sel -> tables.any { it.name == sel } }
            ?: tables.firstOrNull()?.name
        val activeTable = tables.firstOrNull { it.name == currentSelected }
        val prevPage = _workspace.value.sqliteTablePage?.takeIf { it.tableName == currentSelected }
        val refreshedPage = if (activeTable != null) {
            SqliteInspectorHelper.browseTablePage(
                dbFile = dbFile,
                tableName = activeTable.name,
                page = prevPage?.page ?: 0,
                pageSize = prevPage?.pageSize ?: 25,
                sortColumn = prevPage?.sortColumn,
                sortAsc = prevPage?.sortAsc ?: true,
                filterQuery = prevPage?.filterQuery ?: "",
            )
        } else {
            null
        }
        val projectId = _workspace.value.project?.id
        val persistedHistory = if (projectId != null) {
            sqliteHistoryStore.loadHistory(projectId, dbRelPath)
        } else {
            emptyList()
        }
        _workspace.update { state ->
            val defaultPdo = if (state.pdoCodeInput.isBlank()) {
                SqliteInspectorHelper.buildPdoPhpCode(
                    dbRelPath,
                    PdoQueryTemplate.SELECT,
                    activeTable,
                )
            } else {
                state.pdoCodeInput
            }
            val defaultSql = if (state.sqlInput.isBlank() && activeTable != null) {
                "SELECT * FROM ${SqliteInspectorHelper.quoteIdentifier(activeTable.name)} LIMIT 50;"
            } else {
                state.sqlInput
            }
            state.copy(
                sqliteDbSummary = summary,
                sqliteTables = tables,
                selectedSqliteTable = currentSelected,
                sqliteTablePage = refreshedPage,
                sqliteBrowserLoading = false,
                sqliteQueryHistory = persistedHistory,
                sqlInput = defaultSql,
                pdoCodeInput = defaultPdo,
            )
        }
    }

    fun createNewSqliteDatabase(fileName: String, createStarterTable: Boolean) {
        val preset = if (createStarterTable) SqliteStarterPreset.TASKS else SqliteStarterPreset.EMPTY
        createNewSqliteDatabaseWithPreset(fileName, preset)
    }

    fun createNewSqliteDatabaseWithPreset(fileName: String, preset: SqliteStarterPreset) {
        val project = _workspace.value.project ?: return
        val cleanBase = fileName.trim().replace("\u0000", "").replace('\\', '/').trimStart('/')
        if (cleanBase.isBlank()) return
        val finalName = if (
            cleanBase.endsWith(".db", true) ||
            cleanBase.endsWith(".sqlite", true) ||
            cleanBase.endsWith(".sqlite3", true)
        ) {
            cleanBase
        } else {
            "$cleanBase.db"
        }
        val target = storage.resolveSafeChildPath(project.rootPath, finalName)
        if (target == null) {
            _toastEvents.tryEmit("اسم أو مسار قاعدة البيانات غير آمن.")
            return
        }
        viewModelScope.launch {
            SqliteInspectorHelper.createDatabaseWithPreset(target, preset)
                .onSuccess {
                    refreshFileTree(project)
                    _workspace.update {
                        it.copy(
                            selectedSqliteFile = finalName,
                            selectedSqliteTable = null,
                            sqliteTablePage = null,
                            sqlInput = "",
                            pdoCodeInput = "",
                        )
                    }
                    refreshSqliteFiles()
                    _toastEvents.tryEmit("تم إنشاء قاعدة البيانات $finalName")
                }
                .onFailure { err ->
                    _toastEvents.tryEmit("تعذر إنشاء قاعدة البيانات: ${err.message}")
                }
        }
    }

    fun deleteSelectedSqliteDatabase() {
        val state = _workspace.value
        val project = state.project ?: return
        val relPath = state.selectedSqliteFile ?: return
        if (storage.deleteRelativePath(project.rootPath, relPath)) {
            refreshFileTree(project)
            _workspace.update {
                it.copy(
                    selectedSqliteFile = null,
                    sqliteDbSummary = null,
                    selectedSqliteTable = null,
                    sqliteTablePage = null,
                    sqlResult = null,
                )
            }
            refreshSqliteFiles()
            _toastEvents.tryEmit("تم حذف قاعدة البيانات $relPath")
        }
    }

    fun selectSqliteTable(tableName: String) {
        val state = _workspace.value
        val dbRel = state.selectedSqliteFile ?: return
        val table = state.sqliteTables.firstOrNull { it.name == tableName }
        val sql = "SELECT * FROM ${SqliteInspectorHelper.quoteIdentifier(tableName)} LIMIT 50;"
        val pdo = SqliteInspectorHelper.buildPdoPhpCode(dbRel, PdoQueryTemplate.SELECT, table)
        _workspace.update {
            it.copy(
                selectedSqliteTable = tableName,
                sqlInput = sql,
                pdoCodeInput = pdo,
            )
        }
        browseSelectedTable(tableName = tableName, page = 0, sortColumn = null, sortAsc = true, filterQuery = "")
    }

    fun browseSelectedTable(
        tableName: String? = null,
        page: Int = 0,
        pageSize: Int = 25,
        sortColumn: String? = _workspace.value.sqliteTablePage?.sortColumn,
        sortAsc: Boolean = _workspace.value.sqliteTablePage?.sortAsc ?: true,
        filterQuery: String = _workspace.value.sqliteTablePage?.filterQuery ?: "",
    ) {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        val targetTable = tableName ?: state.selectedSqliteTable ?: return
        val dbFile = storage.resolveSafeChildPath(project.rootPath, relDb) ?: return
        _workspace.update { it.copy(sqliteBrowserLoading = true) }
        viewModelScope.launch {
            val tablePage = SqliteInspectorHelper.browseTablePage(
                dbFile = dbFile,
                tableName = targetTable,
                page = page,
                pageSize = pageSize,
                sortColumn = sortColumn,
                sortAsc = sortAsc,
                filterQuery = filterQuery,
            )
            _workspace.update {
                it.copy(
                    sqliteTablePage = tablePage,
                    sqliteBrowserLoading = false,
                )
            }
        }
    }

    fun applyPdoTemplate(template: PdoQueryTemplate) {
        val state = _workspace.value
        val dbRel = state.selectedSqliteFile ?: return
        val table = state.sqliteTables.firstOrNull { it.name == state.selectedSqliteTable }
        _workspace.update {
            it.copy(
                sqlInput = SqliteInspectorHelper.buildSqlForTemplate(template, table),
                pdoCodeInput = SqliteInspectorHelper.buildPdoPhpCode(dbRel, template, table),
            )
        }
    }

    fun createSqliteTable(tableName: String, columns: List<SqliteColumnInfo>) {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        val dbFile = storage.resolveSafeChildPath(project.rootPath, relDb) ?: return
        viewModelScope.launch {
            val result = SqliteInspectorHelper.createTable(dbFile, tableName, columns)
            _workspace.update { it.copy(sqlResult = result) }
            if (!result.isError) {
                val clean = tableName.trim()
                _workspace.update { it.copy(selectedSqliteTable = clean) }
                loadSqliteTables(dbFile, relDb)
                _toastEvents.tryEmit("تم إنشاء الجدول $clean")
            } else {
                _toastEvents.tryEmit(result.message)
            }
        }
    }

    fun addSqliteColumn(tableName: String, column: SqliteColumnInfo) {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        val dbFile = storage.resolveSafeChildPath(project.rootPath, relDb) ?: return
        viewModelScope.launch {
            val result = SqliteInspectorHelper.addColumn(dbFile, tableName, column)
            _workspace.update { it.copy(sqlResult = result) }
            if (!result.isError) {
                loadSqliteTables(dbFile, relDb)
                _toastEvents.tryEmit("تمت إضافة العمود ${column.name} بنجاح")
            } else {
                _toastEvents.tryEmit(result.message)
            }
        }
    }

    fun renameSqliteTable(oldName: String, newName: String) {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        val dbFile = storage.resolveSafeChildPath(project.rootPath, relDb) ?: return
        viewModelScope.launch {
            val result = SqliteInspectorHelper.renameTable(dbFile, oldName, newName)
            _workspace.update { it.copy(sqlResult = result) }
            if (!result.isError) {
                val cleanNew = newName.trim()
                _workspace.update { it.copy(selectedSqliteTable = cleanNew) }
                loadSqliteTables(dbFile, relDb)
                _toastEvents.tryEmit("تمت إعادة تسمية الجدول إلى $cleanNew")
            } else {
                _toastEvents.tryEmit(result.message)
            }
        }
    }

    fun truncateSqliteTable(tableName: String) {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        val dbFile = storage.resolveSafeChildPath(project.rootPath, relDb) ?: return
        viewModelScope.launch {
            val result = SqliteInspectorHelper.truncateTable(dbFile, tableName)
            _workspace.update { it.copy(sqlResult = result) }
            if (!result.isError) {
                loadSqliteTables(dbFile, relDb)
                _toastEvents.tryEmit("تم تفريغ جميع صفوف الجدول $tableName")
            } else {
                _toastEvents.tryEmit(result.message)
            }
        }
    }

    fun dropSqliteTable(tableName: String) {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        val dbFile = storage.resolveSafeChildPath(project.rootPath, relDb) ?: return
        viewModelScope.launch {
            val result = SqliteInspectorHelper.dropTable(dbFile, tableName)
            _workspace.update { it.copy(sqlResult = result) }
            if (!result.isError) {
                loadSqliteTables(dbFile, relDb)
                _toastEvents.tryEmit("تم حذف الجدول $tableName")
            } else {
                _toastEvents.tryEmit(result.message)
            }
        }
    }

    fun insertSqliteRow(
        tableName: String,
        values: Map<String, String>,
        nullColumns: Set<String> = emptySet(),
    ) {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        val dbFile = storage.resolveSafeChildPath(project.rootPath, relDb) ?: return
        viewModelScope.launch {
            val result = SqliteInspectorHelper.insertRow(dbFile, tableName, values, nullColumns)
            _workspace.update { it.copy(sqlResult = result) }
            if (!result.isError) {
                loadSqliteTables(dbFile, relDb)
                _toastEvents.tryEmit(result.message)
            } else {
                _toastEvents.tryEmit(result.message)
            }
        }
    }

    fun updateSqliteRow(
        tableName: String,
        rowId: Long,
        values: Map<String, String>,
        nullColumns: Set<String> = emptySet(),
    ) {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        val dbFile = storage.resolveSafeChildPath(project.rootPath, relDb) ?: return
        viewModelScope.launch {
            val result = SqliteInspectorHelper.updateRowByRowId(dbFile, tableName, rowId, values, nullColumns)
            _workspace.update { it.copy(sqlResult = result) }
            if (!result.isError) {
                loadSqliteTables(dbFile, relDb)
                _toastEvents.tryEmit(result.message)
            } else {
                _toastEvents.tryEmit(result.message)
            }
        }
    }

    fun deleteSqliteRow(tableName: String, rowId: Long) {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        val dbFile = storage.resolveSafeChildPath(project.rootPath, relDb) ?: return
        viewModelScope.launch {
            val result = SqliteInspectorHelper.deleteRowByRowId(dbFile, tableName, rowId)
            _workspace.update { it.copy(sqlResult = result) }
            if (!result.isError) {
                loadSqliteTables(dbFile, relDb)
                _toastEvents.tryEmit(result.message)
            } else {
                _toastEvents.tryEmit(result.message)
            }
        }
    }

    fun exportSqliteDumpToProject() {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        val dbFile = storage.resolveSafeChildPath(project.rootPath, relDb) ?: return
        viewModelScope.launch {
            SqliteInspectorHelper.exportDatabaseSqlDump(dbFile)
                .onSuccess { dumpSql ->
                    val base = relDb.substringAfterLast('/').substringBeforeLast('.')
                    val outPath = "${base}_dump.sql"
                    if (storage.writeFileText(project.rootPath, outPath, dumpSql)) {
                        refreshFileTree(project)
                        _toastEvents.tryEmit("تم تصدير النسخة SQL إلى $outPath داخل المشروع")
                    }
                }
                .onFailure { err ->
                    _toastEvents.tryEmit("تعذر تصدير SQL: ${err.message}")
                }
        }
    }

    fun exportSqliteTableToCsv(tableName: String) {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        val dbFile = storage.resolveSafeChildPath(project.rootPath, relDb) ?: return
        viewModelScope.launch {
            SqliteInspectorHelper.exportTableCsv(dbFile, tableName)
                .onSuccess { csv ->
                    val outPath = "${tableName}_export.csv"
                    if (storage.writeFileText(project.rootPath, outPath, csv)) {
                        refreshFileTree(project)
                        _toastEvents.tryEmit("تم تصدير الجدول إلى $outPath داخل المشروع")
                    }
                }
                .onFailure { err ->
                    _toastEvents.tryEmit("تعذر تصدير CSV: ${err.message}")
                }
        }
    }

    fun clearSqliteQueryHistory(keepPinned: Boolean = false) {
        val state = _workspace.value
        val projectId = state.project?.id
        val relDb = state.selectedSqliteFile
        if (projectId != null && relDb != null) {
            viewModelScope.launch {
                val remaining = sqliteHistoryStore.clearHistory(projectId, relDb, keepPinned)
                _workspace.update { it.copy(sqliteQueryHistory = remaining) }
                _toastEvents.tryEmit(if (keepPinned) "تم مسح السجل غير المثبّت" else "تم مسح سجل الاستعلامات")
            }
        } else {
            _workspace.update {
                it.copy(
                    sqliteQueryHistory = if (keepPinned) it.sqliteQueryHistory.filter { h -> h.isPinned } else emptyList(),
                )
            }
        }
    }

    fun togglePinSqliteHistoryEntry(entryId: String) {
        val state = _workspace.value
        val projectId = state.project?.id ?: return
        val relDb = state.selectedSqliteFile ?: return
        viewModelScope.launch {
            val updated = sqliteHistoryStore.togglePin(projectId, relDb, entryId)
            _workspace.update { it.copy(sqliteQueryHistory = updated) }
        }
    }

    fun deleteSqliteHistoryEntry(entryId: String) {
        val state = _workspace.value
        val projectId = state.project?.id ?: return
        val relDb = state.selectedSqliteFile ?: return
        viewModelScope.launch {
            val updated = sqliteHistoryStore.deleteEntry(projectId, relDb, entryId)
            _workspace.update { it.copy(sqliteQueryHistory = updated) }
        }
    }

    fun rerunSqliteHistoryEntry(entry: SqliteQueryHistoryEntry) {
        if (entry.isPdo) {
            _workspace.update { it.copy(pdoCodeInput = entry.query) }
            runPhpPdoQuery(overrideCode = entry.query)
        } else {
            _workspace.update { it.copy(sqlInput = entry.query) }
            runSqliteQuery(overrideSql = entry.query)
        }
    }

    fun onSqlInputChange(sql: String) {
        _workspace.update { it.copy(sqlInput = sql) }
    }

    fun onPdoCodeInputChange(code: String) {
        _workspace.update { it.copy(pdoCodeInput = code) }
    }

    fun runSqliteQuery(overrideSql: String? = null) {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        val dbFile = storage.resolveSafeChildPath(project.rootPath, relDb) ?: return
        val sql = overrideSql ?: state.sqlInput
        viewModelScope.launch {
            val result = SqliteInspectorHelper.executeQuery(dbFile, sql)
            val histItem = SqliteQueryHistoryEntry(
                query = sql.trim(),
                isPdo = false,
                isError = result.isError,
                durationMs = result.durationMs,
                summary = result.message,
                dbFile = relDb,
            )
            val updatedHistory = sqliteHistoryStore.recordQuery(project.id, relDb, histItem)
            _workspace.update {
                it.copy(
                    sqlResult = result,
                    sqliteQueryHistory = updatedHistory,
                )
            }
            loadSqliteTables(dbFile, relDb)
        }
    }

    fun setPreviewMode(mode: WorkspacePreviewMode) {
        _workspace.update { it.copy(previewMode = mode) }
    }

    /**
     * Saves open files, guarantees a local SQLite database exists (creating local.db if needed),
     * executes the SQL script in full (capturing all result sets and DDL/DML confirmations),
     * records history, refreshes live tables, and displays the Live SQL Preview.
     */
    fun runActiveSqlFileAndPreview(
        overrideSql: String? = null,
        sourceLabelOverride: String? = null,
        switchToPreview: Boolean = true,
    ) {
        val state = _workspace.value
        val project = state.project ?: return
        viewModelScope.launch {
            saveAllOpenFilesSuspend(showToast = false)
            _workspace.update {
                it.copy(
                    isSqlPreviewRunning = true,
                    previewMode = WorkspacePreviewMode.SQL,
                    activeTab = if (switchToPreview) WorkspaceTab.PREVIEW else it.activeTab,
                )
            }

            // Resolve or auto-create a local SQLite database inside the project
            var relDb = _workspace.value.selectedSqliteFile
                ?: _workspace.value.sqliteFiles.firstOrNull()
            var createdNewDb = false
            if (relDb == null) {
                relDb = "local.db"
                val newDbFile = storage.resolveSafeChildPath(project.rootPath, relDb)
                if (newDbFile != null && !newDbFile.exists()) {
                    SqliteInspectorHelper.createDatabase(newDbFile)
                    createdNewDb = true
                }
            }

            val dbFile = storage.resolveSafeChildPath(project.rootPath, relDb)
            if (dbFile == null) {
                _workspace.update { it.copy(isSqlPreviewRunning = false) }
                _toastEvents.tryEmit("تعذر تحديد ملف قاعدة البيانات المحلية")
                return@launch
            }

            val cur = _workspace.value
            val activeSqlFile = cur.activeFilePath?.takeIf { it.endsWith(".sql", ignoreCase = true) }
            val fallbackSqlFile = cur.fileTree.firstOrNull {
                !it.isDirectory && it.relativePath.endsWith(".sql", ignoreCase = true)
            }?.relativePath

            val resolvedSourceLabel = sourceLabelOverride
                ?: activeSqlFile
                ?: fallbackSqlFile
                ?: "SQL Studio"

            val resolvedSql = overrideSql ?: when {
                activeSqlFile != null -> cur.editorText
                fallbackSqlFile != null -> storage.readFileText(project.rootPath, fallbackSqlFile)
                cur.sqlInput.isNotBlank() -> cur.sqlInput
                else -> "SELECT name, type FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name;"
            }

            val preview = SqliteInspectorHelper.executeSqlScript(
                dbFile = dbFile,
                sql = resolvedSql,
                sourceLabel = resolvedSourceLabel,
                dbRelativePath = relDb,
            )

            val summaryMsg = if (preview.hasErrors) {
                preview.statements.firstOrNull { it.isError }?.message ?: "خطأ في تنفيذ SQL"
            } else {
                "تم تنفيذ ${preview.statements.size} أمر (${preview.resultSetCount} نتائج)"
            }
            val histItem = SqliteQueryHistoryEntry(
                query = resolvedSql.trim(),
                isPdo = false,
                isError = preview.hasErrors,
                durationMs = preview.totalDurationMs,
                summary = summaryMsg,
                dbFile = relDb,
            )
            val updatedHistory = sqliteHistoryStore.recordQuery(project.id, relDb, histItem)

            val updatedDbFiles = if (relDb in _workspace.value.sqliteFiles) {
                _workspace.value.sqliteFiles
            } else {
                (_workspace.value.sqliteFiles + relDb).distinct()
            }

            _workspace.update {
                it.copy(
                    isSqlPreviewRunning = false,
                    sqliteFiles = updatedDbFiles,
                    selectedSqliteFile = relDb,
                    sqlScriptPreview = preview,
                    sqliteQueryHistory = updatedHistory,
                    previewMode = WorkspacePreviewMode.SQL,
                )
            }

            if (createdNewDb) {
                refreshFileTree(project)
            }
            loadSqliteTables(dbFile, relDb)
        }
    }

    fun quickPreviewSqliteTable(tableName: String) {
        if (!SqliteInspectorHelper.isValidIdentifier(tableName)) return
        val quoted = SqliteInspectorHelper.quoteIdentifier(tableName)
        runActiveSqlFileAndPreview(
            overrideSql = "SELECT * FROM $quoted LIMIT 50;",
            sourceLabelOverride = "معاينة جدول $tableName",
            switchToPreview = true,
        )
    }

    fun openOrCreateSqlScriptFile() {
        val state = _workspace.value
        val project = state.project ?: return
        val existingSql = state.activeFilePath?.takeIf { it.endsWith(".sql", ignoreCase = true) }
            ?: state.fileTree.firstOrNull { !it.isDirectory && it.relativePath.endsWith(".sql", ignoreCase = true) }?.relativePath

        if (existingSql != null) {
            openFileInEditor(existingSql)
            return
        }

        val targetPath = "queries.sql"
        val starterSql = """-- ملف استعلامات SQL المحلي
-- اضغط «تشغيل» لتنفيذ الاستعلامات ومعاينة النتائج مباشرة

CREATE TABLE IF NOT EXISTS notes (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    title TEXT NOT NULL,
    body TEXT,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO notes (title, body) VALUES ('أول ملاحظة محلية', 'تم التنفيذ بنجاح داخل SQLite المحلي');

SELECT * FROM notes ORDER BY id DESC LIMIT 25;
""".trimIndent() + "\n"

        if (storage.writeFileText(project.rootPath, targetPath, starterSql)) {
            refreshFileTree(project)
            openFileInEditor(targetPath)
            _toastEvents.tryEmit("تم إنشاء $targetPath وفتحه في محرر SQL")
        }
    }

    fun saveCurrentSqlQueryAsFile() {
        val state = _workspace.value
        val project = state.project ?: return
        val sqlText = state.sqlInput.trim()
        if (sqlText.isEmpty()) {
            _toastEvents.tryEmit("أدخل استعلام SQL أولاً قبل الحفظ")
            return
        }
        val targetPath = "queries.sql"
        if (storage.writeFileText(project.rootPath, targetPath, "$sqlText\n")) {
            refreshFileTree(project)
            openFileInEditor(targetPath)
            _toastEvents.tryEmit("تم حفظ الاستعلام في $targetPath وفتحه في المحرر")
        }
    }

    fun runPhpPdoQuery(overrideCode: String? = null) {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        val dbFile = storage.resolveSafeChildPath(project.rootPath, relDb) ?: return
        val code = overrideCode ?: state.pdoCodeInput
        viewModelScope.launch {
            val result = SqliteInspectorHelper.executePhpPdoSnippet(File(project.rootPath), code)
            val histItem = SqliteQueryHistoryEntry(
                query = code.trim(),
                isPdo = true,
                isError = result.isError,
                durationMs = result.durationMs,
                summary = result.message,
                dbFile = relDb,
            )
            val updatedHistory = sqliteHistoryStore.recordQuery(project.id, relDb, histItem)
            _workspace.update {
                it.copy(
                    sqlResult = result,
                    sqliteQueryHistory = updatedHistory,
                )
            }
            loadSqliteTables(dbFile, relDb)
        }
    }

    fun generatePdoConnectionFile() {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        val d = "$"
        val filePath = "pdo_db.php"
        val content = """<?php
// ملف اتصال PDO تلقائي لقاعدة البيانات $relDb
${d}dsn = 'sqlite:' . __DIR__ . '/$relDb';
try {
    ${d}pdo = new PDO(${d}dsn);
    ${d}pdo->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);
    ${d}pdo->setAttribute(PDO::ATTR_DEFAULT_FETCH_MODE, PDO::FETCH_ASSOC);
} catch (PDOException ${d}e) {
    http_response_code(500);
    die('فشل الاتصال بقاعدة البيانات: ' . ${d}e->getMessage());
}
""".trimIndent()
        if (storage.writeFileText(project.rootPath, filePath, content)) {
            refreshFileTree(project)
            openFileInEditor(filePath)
            _toastEvents.tryEmit("تم إنشاء $filePath وفتحه في المحرر")
        }
    }

    fun updateProjectSettings(
        name: String,
        entryFile: String,
        port: Int,
        displayErrors: Boolean,
        runMode: ProjectRunMode,
        remoteProfileId: String?,
    ) {
        val cur = _workspace.value.project ?: return
        val updated = cur.copy(
            name = name.ifBlank { cur.name },
            entryFile = entryFile.trim().trimStart('/').ifBlank { "index.php" },
            port = port.coerceIn(1024, 65535),
            displayErrors = displayErrors,
            runMode = runMode.name,
            remoteProfileId = remoteProfileId,
        )
        viewModelScope.launch {
            repository.updateProject(updated)
            _toastEvents.tryEmit("تم حفظ إعدادات المشروع")
            if (runMode == ProjectRunMode.LOCAL_ENGINE) {
                startLocalServer(updated)
            } else {
                withContext(Dispatchers.IO) { httpServer.stop() }
                val remote = remoteProfileId?.let { repository.getRemoteProfile(it) }
                if (remote != null) {
                    _workspace.update {
                        it.copy(previewUrl = "${remote.baseUrl}/${updated.entryFile}")
                    }
                }
            }
        }
    }

    fun saveRemoteServerProfile(
        id: String?,
        name: String,
        baseUrl: String,
        type: RemoteServerType,
        authHeader: String,
    ) {
        viewModelScope.launch {
            val saved = repository.saveRemoteProfile(id, name, baseUrl, type, authHeader)
            _toastEvents.tryEmit("تم حفظ الخادم '${saved.name}'")
        }
    }

    fun deleteRemoteServerProfile(id: String) {
        viewModelScope.launch {
            repository.deleteRemoteProfile(id)
            _toastEvents.tryEmit("تم حذف الخادم الخارجي")
        }
    }

    fun testRemoteServer(profile: RemoteServerProfileEntity) {
        viewModelScope.launch {
            val res = repository.testRemoteServer(profile)
            _remoteProbeResult.value = profile.id to res
        }
    }

    // ─── Zen Mode, Bookmarks, Local History, Quick REPL, AI Fix, LAN & Full Backup ───

    fun toggleZenMode() {
        _workspace.update { it.copy(isZenMode = !it.isZenMode) }
    }

    fun setZenMode(enabled: Boolean) {
        _workspace.update { it.copy(isZenMode = enabled) }
    }

    fun toggleBookmarkLine(lineNumber: Int) {
        val state = _workspace.value
        val project = state.project ?: return
        val path = state.activeFilePath ?: return
        if (lineNumber < 1) return
        val next = if (lineNumber in state.bookmarkedLines) {
            state.bookmarkedLines - lineNumber
        } else {
            state.bookmarkedLines + lineNumber
        }
        _workspace.update { it.copy(bookmarkedLines = next) }
        viewModelScope.launch {
            metaStore.saveBookmarks(project.id, path, next)
        }
    }

    fun loadActiveFileHistory() {
        val state = _workspace.value
        val project = state.project ?: return
        val path = state.activeFilePath ?: return
        viewModelScope.launch {
            val snaps = metaStore.loadSnapshots(project.id, path)
            _workspace.update { it.copy(historySnapshots = snaps) }
        }
    }

    fun restoreHistorySnapshot(snapshot: FileHistorySnapshot) {
        val state = _workspace.value
        val project = state.project ?: return
        val path = state.activeFilePath ?: return
        viewModelScope.launch {
            metaStore.recordSnapshot(project.id, path, state.editorText, label = "قبل الاستعادة", force = true)
            onEditorTextChange(snapshot.content)
            _toastEvents.tryEmit("تمت استعادة النسخة المحفوظة بنجاح")
            loadActiveFileHistory()
        }
    }

    fun runQuickPhpRepl(rawCode: String) {
        val snippet = rawCode.trim()
        if (snippet.isEmpty()) return
        val wrapped = if (snippet.contains("<?php") || snippet.contains("<?=")) snippet else "<?php\n$snippet"
        _workspace.update { it.copy(quickReplResult = QuickReplExecutionResult(isRunning = true)) }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val startMs = System.currentTimeMillis()
                val tempDir = File(getApplication<Application>().cacheDir, "php_repl_sandbox").apply { mkdirs() }
                val scriptFile = File(tempDir, "repl_eval.php")
                try {
                    scriptFile.writeText(wrapped)
                    val interpreter = PhpInterpreter(ConcurrentHashMap())
                    val req = PhpHttpRequest(
                        method = "GET",
                        requestUri = "/repl_eval.php",
                        scriptPath = scriptFile.absolutePath,
                        queryParams = emptyMap(),
                        postParams = emptyMap(),
                        cookies = emptyMap(),
                        headers = emptyMap(),
                        rawBody = "",
                        serverPort = 8080,
                    )
                    val exec = interpreter.executeScript(tempDir, scriptFile, req, displayErrors = true)
                    val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                    QuickReplExecutionResult(
                        stdout = exec.body,
                        errors = exec.errors.map { item ->
                            if (item.line != null) "سطر ${item.line}: ${item.message}" else item.message
                        },
                        durationMs = elapsed,
                        isRunning = false,
                    )
                } catch (e: Exception) {
                    val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                    QuickReplExecutionResult(
                        stdout = "",
                        errors = listOf(e.message ?: "حدث خطأ غير متوقع أثناء التشغيل"),
                        durationMs = elapsed,
                        isRunning = false,
                    )
                }
            }
            _workspace.update { it.copy(quickReplResult = result) }
        }
    }

    fun requestAiQuickFix() {
        if (!com.example.AppFeatures.isProAiEnabled) return
        val state = _workspace.value
        val path = state.activeFilePath ?: return
        val code = state.editorText
        val lang = CodeLanguage.fromFilePath(path)
        val diagnostics = state.diagnostics
        val summary = diagnostics.firstOrNull()?.let { "سطر ${it.line}: ${it.message}" } ?: "فحص وإصلاح الكود"

        aiQuickFixJob?.cancel()
        aiQuickFixJob = viewModelScope.launch {
            _workspace.update { it.copy(aiQuickFixState = AiQuickFixUiState.Loading(path, summary)) }
            val result = aiQuickFixService.requestFix(
                filePath = path,
                language = lang,
                sourceCode = code,
                diagnostics = diagnostics,
            )
            result.onSuccess { fix ->
                _workspace.update {
                    it.copy(
                        aiQuickFixState = AiQuickFixUiState.Ready(
                            filePath = path,
                            explanation = fix.explanation,
                            originalCode = code,
                            fixedCode = fix.fixedCode,
                        ),
                    )
                }
            }.onFailure { err ->
                _workspace.update {
                    it.copy(
                        aiQuickFixState = AiQuickFixUiState.Error(
                            err.message ?: "تعذر الاتصال بخدمة الذكاء الاصطناعي.",
                        ),
                    )
                }
            }
        }
    }

    fun applyAiQuickFix(fixedCode: String) {
        val state = _workspace.value
        val project = state.project
        val path = state.activeFilePath
        if (project != null && path != null) {
            viewModelScope.launch {
                metaStore.recordSnapshot(project.id, path, state.editorText, label = "قبل إصلاح الذكاء الاصطناعي", force = true)
            }
        }
        onEditorTextChange(fixedCode)
        _workspace.update { it.copy(aiQuickFixState = AiQuickFixUiState.Idle) }
        _toastEvents.tryEmit("تم تطبيق الإصلاح الذكي وحفظ الملف تلقائياً")
    }

    fun dismissAiQuickFix() {
        aiQuickFixJob?.cancel()
        _workspace.update { it.copy(aiQuickFixState = AiQuickFixUiState.Idle) }
    }

    fun toggleLanServerMode(enabled: Boolean) {
        updateEditorConfig { it.copy(allowLanServer = enabled) }
        val project = _workspace.value.project ?: return
        if (project.runMode != ProjectRunMode.LOCAL_ENGINE.name) return
        viewModelScope.launch {
            val res = startLocalServer(project)
            if (res is ServerRuntimeState.Running) {
                if (enabled && res.lanUrl != null) {
                    _toastEvents.tryEmit("تم تفعيل المعاينة عبر Wi-Fi: ${res.lanUrl}")
                } else if (enabled) {
                    _toastEvents.tryEmit("تم تفعيل وضع LAN (تأكد من الاتصال بشبكة Wi-Fi)")
                } else {
                    _toastEvents.tryEmit("تم حصر الخادم على الجهاز المحلي (127.0.0.1)")
                }
            }
        }
    }

    fun exportFullBackupToUri(targetUri: Uri) {
        viewModelScope.launch {
            _isImporting.value = true
            try {
                flushAutoSaveNow()
                val allProjects = projects.value
                val allProfiles = remoteProfiles.value
                backupArchiveManager.exportAllToUri(targetUri, allProjects, allProfiles)
                    .onSuccess { summary ->
                        _toastEvents.tryEmit(
                            "تم تصدير النسخة الاحتياطية (${summary.projectCount} مشروع، ${summary.totalFiles} ملف)",
                        )
                    }
                    .onFailure { err ->
                        _toastEvents.tryEmit("فشل تصدير النسخة الاحتياطية: ${err.message}")
                    }
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun restoreFullBackupFromUri(sourceUri: Uri) {
        viewModelScope.launch {
            _isImporting.value = true
            try {
                backupArchiveManager.restoreFromUri(
                    sourceUri = sourceUri,
                    onPersistProject = { project -> db.projectDao().insertProject(project) },
                    onPersistRemoteProfile = { profile -> db.remoteServerDao().insertProfile(profile) },
                ).onSuccess { summary ->
                    _toastEvents.tryEmit(
                        "تمت استعادة ${summary.restoredProjects} مشروع و${summary.restoredProfiles} خادم بنجاح",
                    )
                }.onFailure { err ->
                    _toastEvents.tryEmit("فشل استعادة النسخة الاحتياطية: ${err.message}")
                }
            } finally {
                _isImporting.value = false
            }
        }
    }

    private fun resolveUriDisplayName(uri: Uri): String? {
        return getApplication<Application>().contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }

    override fun onCleared() {
        super.onCleared()
        Thread { runCatching { httpServer.stop() } }.start()
    }
}
