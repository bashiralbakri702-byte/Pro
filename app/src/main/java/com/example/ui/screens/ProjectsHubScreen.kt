package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.R
import com.example.ai.AiProjectBuilderViewModel
import com.example.ai.ProAiCodeContext
import com.example.data.local.BlankProjectStarter
import com.example.data.local.PhpProjectEntity
import com.example.data.local.ProjectRunMode
import com.example.data.local.RemoteServerProfileEntity
import com.example.data.local.StarterTemplate
import com.example.php.engine.ServerRuntimeState
import com.example.ui.editor.CodeEditorConfig
import com.example.ui.theme.IdeOutline
import com.example.ui.theme.IdeTextMuted
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassFillClear
import com.example.ui.theme.LiquidGlassFillDense
import com.example.ui.theme.LiquidGlassFillHeavy
import com.example.ui.theme.LiquidGlassFloatingNavBar
import com.example.ui.theme.LiquidGlassIconButton
import com.example.ui.theme.LiquidGlassPrimaryButton
import com.example.ui.theme.LiquidGlassSecondaryButton
import com.example.ui.theme.LiquidGlassSheetTopRim
import com.example.ui.theme.LiquidGlassTextField
import com.example.ui.theme.LiquidNavItem
import com.example.ui.theme.LiquidRimBlue
import com.example.ui.theme.LiquidRimCyan
import com.example.ui.theme.LiquidRimViolet
import com.example.ui.theme.LogError
import com.example.ui.theme.ServerEmerald
import com.example.ui.theme.liquidGlassSlab
import com.example.ui.theme.liquidRimBrush
import com.example.ui.viewmodel.PhpStudioViewModel
import com.example.ui.viewmodel.WorkspaceTab
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class HubNavTab(val label: String) {
    HOME("الرئيسية"),
    PROJECTS("المشاريع"),
    PRO_AI("ProAi"),
    BACKUP("النسخ"),
    SETTINGS("الإعدادات"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsHubScreen(
    viewModel: PhpStudioViewModel,
    aiViewModel: AiProjectBuilderViewModel? = null,
    codeContext: ProAiCodeContext? = null,
    projects: List<PhpProjectEntity>,
    remoteProfiles: List<RemoteServerProfileEntity> = emptyList(),
    editorConfig: CodeEditorConfig = CodeEditorConfig(),
    serverState: ServerRuntimeState,
    isImporting: Boolean,
    onOpenWorkspace: (String, WorkspaceTab) -> Unit,
    onOpenRemoteServers: () -> Unit,
    onOpenAiBuilder: () -> Unit,
    proAiEnabled: Boolean = com.example.AppFeatures.isProAiEnabled,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    var activeTab by remember { mutableStateOf(HubNavTab.HOME) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var showBlankProjectDialog by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf<StarterTemplate?>(null) }
    var projectToDelete by remember { mutableStateOf<PhpProjectEntity?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    // Back press from secondary Hub tabs smoothly returns to HOME
    if (activeTab != HubNavTab.HOME) {
        BackHandler { activeTab = HubNavTab.HOME }
    }

    val filteredProjects = remember(projects, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) projects
        else projects.filter {
            it.name.contains(q, ignoreCase = true) || it.entryFile.contains(q, ignoreCase = true)
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            viewModel.importFolder(uri) { id -> onOpenWorkspace(id, WorkspaceTab.EDITOR) }
        }
    }

    val zipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importZip(uri) { id -> onOpenWorkspace(id, WorkspaceTab.EDITOR) }
        }
    }

    val fullBackupCreator = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportFullBackupToUri(uri)
        }
    }

    val fullBackupRestorer = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.restoreFullBackupFromUri(uri)
        }
    }

    fun exportSingleProject(project: PhpProjectEntity) {
        viewModel.exportProjectZip(project) { zipFile ->
            runCatching {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    zipFile,
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/zip"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "مشاركة أرشيف المشروع"))
            }
        }
    }

    fun launchFullBackupExport() {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        fullBackupCreator.launch("php_studio_backup_$stamp.zip")
    }

    fun launchFullBackupRestore() {
        fullBackupRestorer.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
    }

    fun hubTabIcon(tab: HubNavTab): ImageVector = when (tab) {
        HubNavTab.HOME -> Icons.Default.Home
        HubNavTab.PROJECTS -> Icons.Default.Folder
        HubNavTab.PRO_AI -> Icons.Default.AutoAwesome
        HubNavTab.BACKUP -> Icons.Default.Backup
        HubNavTab.SETTINGS -> Icons.Default.Settings
    }

    val visibleHubTabs = remember(proAiEnabled) {
        HubNavTab.entries.filter { proAiEnabled || it != HubNavTab.PRO_AI }
    }
    val hideBottomNav = proAiEnabled && activeTab == HubNavTab.PRO_AI && isImeVisible

    LiquidGlassBackdrop {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0),
                topBar = {
                    if (!proAiEnabled || activeTab != HubNavTab.PRO_AI) {
                        HomeLogoTopHeader(
                            activeTab = activeTab,
                            serverState = serverState,
                            onOpenRemoteServers = onOpenRemoteServers,
                            onQuickCreate = { showCreateSheet = true },
                            proAiEnabled = proAiEnabled,
                        )
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 880.dp),
                    ) {
                        AnimatedVisibility(visible = isImporting) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = LiquidRimCyan,
                                trackColor = LiquidGlassFillClear,
                            )
                        }

                        // Silky-smooth directional animated transitions between all 5 Home tabs
                        AnimatedContent(
                            targetState = activeTab,
                            transitionSpec = {
                                val forward = targetState.ordinal >= initialState.ordinal
                                val slideOffset: (Int) -> Int = { w -> if (forward) (w * 0.12f).toInt() else -(w * 0.12f).toInt() }
                                (
                                    slideInHorizontally(
                                        initialOffsetX = slideOffset,
                                        animationSpec = tween(260, easing = FastOutSlowInEasing),
                                    ) + fadeIn(tween(220)) + scaleIn(initialScale = 0.98f, animationSpec = tween(260))
                                    ) togetherWith (
                                    slideOutHorizontally(
                                        targetOffsetX = { w -> -slideOffset(w) / 2 },
                                        animationSpec = tween(200, easing = FastOutSlowInEasing),
                                    ) + fadeOut(tween(170))
                                    )
                            },
                            label = "home_hub_tab_transition",
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        ) { tab ->
                            when (tab) {
                                HubNavTab.HOME -> {
                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("hub_home_tab"),
                                        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 122.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        // Centered Signature Shortcuts Hub in the middle of the Home Screen
                                        item {
                                            CenteredShortcutsHubCard(
                                                serverState = serverState,
                                                projectCount = projects.size,
                                                proAiEnabled = proAiEnabled,
                                                onCreateBlank = { showBlankProjectDialog = true },
                                                onOpenProjects = { activeTab = HubNavTab.PROJECTS },
                                                onOpenProAi = {
                                                    if (proAiEnabled) {
                                                        if (aiViewModel != null) activeTab = HubNavTab.PRO_AI else onOpenAiBuilder()
                                                    }
                                                },
                                                onOpenTemplates = { showTemplatesSheet = true },
                                                onImportFolder = { folderPicker.launch(null) },
                                                onImportZip = { zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*")) },
                                                onOpenBackup = { activeTab = HubNavTab.BACKUP },
                                                onOpenRemoteServers = onOpenRemoteServers,
                                                onOpenSqlEnvironment = {
                                                    val existingSqlProject = projects.firstOrNull {
                                                        it.entryFile.endsWith(".sql", ignoreCase = true)
                                                    }
                                                    if (existingSqlProject != null) {
                                                        onOpenWorkspace(existingSqlProject.id, WorkspaceTab.EDITOR)
                                                    } else {
                                                        val suggestedPort = 8080 + (projects.size % 50)
                                                        viewModel.createBlankProject(
                                                            name = "بيئة SQL المحلية",
                                                            starter = BlankProjectStarter.SQL_PLAYGROUND,
                                                            port = suggestedPort,
                                                        ) { id ->
                                                            onOpenWorkspace(id, WorkspaceTab.EDITOR)
                                                        }
                                                    }
                                                },
                                            )
                                        }

                                        // Compact ProAi Banner Card (hidden in No-AI edition)
                                        if (proAiEnabled) {
                                            item {
                                                ProAiHomeBannerCard(
                                                    onOpenProAi = {
                                                        if (aiViewModel != null) activeTab = HubNavTab.PRO_AI else onOpenAiBuilder()
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }

                                HubNavTab.PROJECTS -> {
                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("hub_projects_tab"),
                                        contentPadding = PaddingValues(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 122.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        item {
                                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Column {
                                                        Text(
                                                            text = "مشاريعك المحلية (${projects.size})",
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = IdeTextPrimary,
                                                        )
                                                        Text(
                                                            text = "حفظ تلقائي فوري • تشغيل PHP 8.3 و SQLite",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = IdeTextSecondary,
                                                        )
                                                    }
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Surface(
                                                            onClick = { showTemplatesSheet = true },
                                                            color = LiquidRimViolet.copy(alpha = 0.16f),
                                                            shape = RoundedCornerShape(100.dp),
                                                            border = BorderStroke(1.dp, LiquidRimViolet.copy(alpha = 0.5f)),
                                                            modifier = Modifier.testTag("projects_open_templates_btn"),
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                            ) {
                                                                Icon(
                                                                    Icons.Default.DashboardCustomize,
                                                                    contentDescription = null,
                                                                    tint = LiquidRimViolet,
                                                                    modifier = Modifier.size(13.dp),
                                                                )
                                                                Text(
                                                                    text = "القوالب",
                                                                    fontSize = 11.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = LiquidRimViolet,
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                if (projects.size >= 2) {
                                                    LiquidGlassTextField(
                                                        value = searchQuery,
                                                        onValueChange = { searchQuery = it },
                                                        placeholder = "ابحث في مشاريعك...",
                                                        leadingIcon = {
                                                            Icon(
                                                                Icons.Default.Search,
                                                                contentDescription = null,
                                                                tint = IdeTextMuted,
                                                                modifier = Modifier.size(18.dp),
                                                            )
                                                        },
                                                        singleLine = true,
                                                        cornerRadius = 18.dp,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .testTag("projects_search_input"),
                                                    )
                                                }
                                            }
                                        }

                                        if (projects.isEmpty()) {
                                            item {
                                                EmptyProjectsCard(
                                                    onCreateBlank = { showBlankProjectDialog = true },
                                                    onSelectTemplate = { tmpl -> showTemplateDialog = tmpl },
                                                )
                                            }
                                        } else {
                                            items(filteredProjects, key = { it.id }) { project ->
                                                val isRunning = serverState is ServerRuntimeState.Running &&
                                                    serverState.projectId == project.id
                                                val runningPort = (serverState as? ServerRuntimeState.Running)?.port ?: project.port
                                                ProjectCard(
                                                    project = project,
                                                    isRunning = isRunning,
                                                    activePort = runningPort,
                                                    onRun = { onOpenWorkspace(project.id, WorkspaceTab.PREVIEW) },
                                                    onEdit = { onOpenWorkspace(project.id, WorkspaceTab.EDITOR) },
                                                    onExportZip = { exportSingleProject(project) },
                                                    onDelete = { projectToDelete = project },
                                                )
                                            }
                                        }
                                    }
                                }

                                HubNavTab.PRO_AI -> if (proAiEnabled && aiViewModel != null) {
                                    AiProjectBuilderScreen(
                                        aiViewModel = aiViewModel,
                                        codeContext = codeContext,
                                        onBack = { activeTab = HubNavTab.HOME },
                                        onInstallGeneratedProject = { generated, targetTab ->
                                            viewModel.createAiGeneratedProject(
                                                name = generated.name,
                                                entryFile = generated.entryFile,
                                                files = generated.files.map { it.path to it.content },
                                            ) { newProjectId ->
                                                onOpenWorkspace(newProjectId, targetTab)
                                            }
                                        },
                                        onShowMessage = { msg -> viewModel.showToast(msg) },
                                        embeddedInHub = true,
                                    )
                                }

                                HubNavTab.BACKUP -> HomeBackupTab(
                                    projects = projects,
                                    remoteProfileCount = remoteProfiles.size,
                                    onExportFullBackup = { launchFullBackupExport() },
                                    onRestoreFullBackup = { launchFullBackupRestore() },
                                    onImportFolder = { folderPicker.launch(null) },
                                    onImportZip = { zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*")) },
                                    onExportSingleProject = { proj -> exportSingleProject(proj) },
                                )

                                HubNavTab.SETTINGS -> HomeAppSettingsTab(
                                    config = editorConfig,
                                    onUpdateConfig = { transform -> viewModel.updateEditorConfig(transform) },
                                    onToggleLanServer = { enabled -> viewModel.toggleLanServerMode(enabled) },
                                    onOpenRemoteServers = onOpenRemoteServers,
                                    proAiEnabled = proAiEnabled,
                                )
                            }
                        }
                    }
                }
            }

            // Truly Floating Liquid Glass Navigation Bar detached over scrolling content
            AnimatedVisibility(
                visible = !hideBottomNav,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding(),
            ) {
                LiquidGlassFloatingNavBar(
                    items = visibleHubTabs.map { tab ->
                        LiquidNavItem(
                            id = tab.name,
                            label = tab.label,
                            icon = hubTabIcon(tab),
                        )
                    },
                    selectedId = activeTab.name,
                    onSelect = { id ->
                        val target = visibleHubTabs.firstOrNull { it.name == id } ?: return@LiquidGlassFloatingNavBar
                        if (target == HubNavTab.PRO_AI && aiViewModel == null) {
                            if (proAiEnabled) onOpenAiBuilder()
                        } else {
                            activeTab = target
                        }
                    },
                    modifier = Modifier.testTag("home_floating_nav_bar"),
                )
            }
        }
    }

    // Ready-Made Templates Gallery Sheet (accessible from Home shortcuts or Projects tab)
    if (showTemplatesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTemplatesSheet = false },
            containerColor = LiquidGlassFillHeavy,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            LiquidGlassSheetTopRim()
            Box(modifier = Modifier.fillMaxWidth().height(540.dp)) {
                HomeTemplatesTab(
                    onCreateBlank = {
                        showTemplatesSheet = false
                        showBlankProjectDialog = true
                    },
                    onSelectTemplate = { tmpl ->
                        showTemplatesSheet = false
                        showTemplateDialog = tmpl
                    },
                    onOpenProAi = {
                        showTemplatesSheet = false
                        if (proAiEnabled) {
                            if (aiViewModel != null) activeTab = HubNavTab.PRO_AI else onOpenAiBuilder()
                        }
                    },
                    proAiEnabled = proAiEnabled,
                )
            }
        }
    }

    // Create / Import Heavy Glass Bottom Sheet
    if (showCreateSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCreateSheet = false },
            containerColor = LiquidGlassFillHeavy,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            LiquidGlassSheetTopRim()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "إنشاء مساحة عمل جديدة",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = IdeTextPrimary,
                )

                if (proAiEnabled) {
                    LiquidGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sheet_ai_builder_btn"),
                        cornerRadius = 22.dp,
                        isHighlighted = true,
                        onClick = {
                            showCreateSheet = false
                            if (aiViewModel != null) activeTab = HubNavTab.PRO_AI else onOpenAiBuilder()
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .liquidGlassSlab(
                                        cornerRadius = 14.dp,
                                        fillColor = LiquidGlassFillDense,
                                        rimWidth = 1.dp,
                                        rimAlpha = 0.85f,
                                        elevation = 4.dp,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("إنشاء مشروع تلقائياً بواسطة ProAi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = IdeTextPrimary)
                                Text(
                                    "اطلب أي مشروع PHP وسيولّد ProAi جميع ملفاته لتشغيلها أو تعديلها مباشرة",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = IdeTextSecondary,
                                )
                            }
                        }
                    }
                }

                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sheet_blank_project_btn"),
                    cornerRadius = 22.dp,
                    onClick = {
                        showCreateSheet = false
                        showBlankProjectDialog = true
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .liquidGlassSlab(
                                    cornerRadius = 14.dp,
                                    fillColor = LiquidGlassFillDense,
                                    rimWidth = 1.dp,
                                    rimAlpha = 0.8f,
                                    elevation = 4.dp,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = LiquidRimViolet, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("مشروع فارغ من الصفر", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = IdeTextPrimary)
                            Text(
                                "ابدأ بمجلد فارغ تماماً أو ملف index.php / index.html / queries.sql",
                                style = MaterialTheme.typography.bodySmall,
                                color = IdeTextSecondary,
                            )
                        }
                    }
                }

                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sheet_sql_playground_btn"),
                    cornerRadius = 22.dp,
                    onClick = {
                        showCreateSheet = false
                        val suggestedPort = 8080 + (projects.size % 50)
                        viewModel.createBlankProject(
                            name = "بيئة SQL المحلية",
                            starter = BlankProjectStarter.SQL_PLAYGROUND,
                            port = suggestedPort,
                        ) { id ->
                            onOpenWorkspace(id, WorkspaceTab.EDITOR)
                        }
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .liquidGlassSlab(
                                    cornerRadius = 14.dp,
                                    fillColor = LiquidGlassFillDense,
                                    rimWidth = 1.dp,
                                    rimAlpha = 0.8f,
                                    elevation = 4.dp,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.Storage, contentDescription = null, tint = ServerEmerald, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("بيئة قواعد بيانات SQL محلية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = IdeTextPrimary)
                            Text(
                                "محرر أكواد SQL مع قاعدة SQLite محلية ومعاينة فورية للجداول والنتائج",
                                style = MaterialTheme.typography.bodySmall,
                                color = IdeTextSecondary,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LiquidGlassSecondaryButton(
                        onClick = {
                            showCreateSheet = false
                            folderPicker.launch(null)
                        },
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sheet_import_folder_btn"),
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("استيراد مجلد", color = IdeTextPrimary)
                    }
                    LiquidGlassSecondaryButton(
                        onClick = {
                            showCreateSheet = false
                            zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                        },
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sheet_import_zip_btn"),
                    ) {
                        Icon(Icons.Default.Archive, contentDescription = null, tint = ServerEmerald, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("استيراد ZIP", color = IdeTextPrimary)
                    }
                }

                HorizontalDivider(color = IdeOutline, modifier = Modifier.padding(vertical = 4.dp))
                Text("أو ابدأ من قالب جاهز", style = MaterialTheme.typography.labelMedium, color = IdeTextSecondary)

                StarterTemplate.entries.forEach { template ->
                    LiquidGlassCard(
                        cornerRadius = 20.dp,
                        rimAlpha = 0.45f,
                        onClick = {
                            showCreateSheet = false
                            showTemplateDialog = template
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = when (template) {
                                    StarterTemplate.SQLITE_PDO_TASKS -> Icons.Default.Storage
                                    StarterTemplate.JSON_REST_API -> Icons.Default.Code
                                    StarterTemplate.HELLO_PHP_SITE -> Icons.Default.Terminal
                                    StarterTemplate.PHP_FULLSTACK_MVC -> Icons.Default.FolderOpen
                                    StarterTemplate.HTML_CSS_JS_SITE -> Icons.Default.Code
                                    StarterTemplate.LANDING_PAGE -> Icons.Default.PlayArrow
                                    StarterTemplate.SQL_LOCAL_LAB -> Icons.Default.Storage
                                },
                                contentDescription = null,
                                tint = LiquidRimCyan,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(template.title, style = MaterialTheme.typography.titleSmall, color = IdeTextPrimary)
                                Text(template.subtitle, style = MaterialTheme.typography.bodySmall, color = IdeTextSecondary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    // Blank Project from Scratch Dialog
    if (showBlankProjectDialog) {
        val suggestedPort = 8080 + (projects.size % 50)
        var projectName by remember { mutableStateOf("") }
        var selectedStarter by remember { mutableStateOf(BlankProjectStarter.EMPTY_FOLDER) }
        var portText by remember { mutableStateOf(suggestedPort.toString()) }

        AlertDialog(
            onDismissRequest = { showBlankProjectDialog = false },
            containerColor = LiquidGlassFillHeavy,
            shape = RoundedCornerShape(28.dp),
            title = { Text("إنشاء مشروع فارغ من الصفر", color = IdeTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                ) {
                    LiquidGlassTextField(
                        value = projectName,
                        onValueChange = { projectName = it },
                        placeholder = "اسم المشروع (مثال: متجري أو app-core)",
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("blank_project_name_input"),
                    )

                    Text("هيكل البداية", style = MaterialTheme.typography.labelMedium, color = IdeTextSecondary)

                    BlankProjectStarter.entries.forEach { starter ->
                        val isSelected = selectedStarter == starter
                        LiquidGlassCard(
                            cornerRadius = 18.dp,
                            isHighlighted = isSelected,
                            onClick = { selectedStarter = starter },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("blank_starter_${starter.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { selectedStarter = starter },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = LiquidRimCyan,
                                        unselectedColor = IdeTextSecondary,
                                    ),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(starter.title, style = MaterialTheme.typography.titleSmall, color = IdeTextPrimary)
                                    Text(starter.subtitle, style = MaterialTheme.typography.bodySmall, color = IdeTextSecondary)
                                }
                            }
                        }
                    }

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        LiquidGlassTextField(
                            value = portText,
                            onValueChange = { portText = it.filter { ch -> ch.isDigit() } },
                            placeholder = "Local HTTP Port (8080)",
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                LiquidGlassPrimaryButton(
                    onClick = {
                        val finalPort = portText.toIntOrNull() ?: suggestedPort
                        showBlankProjectDialog = false
                        viewModel.createBlankProject(projectName, selectedStarter, finalPort) { id ->
                            onOpenWorkspace(id, WorkspaceTab.EDITOR)
                        }
                    },
                    cornerRadius = 16.dp,
                    modifier = Modifier.testTag("confirm_blank_project_btn"),
                ) {
                    Text("إنشاء وفتح المحرر", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlankProjectDialog = false }) { Text("إلغاء", color = IdeTextSecondary) }
            },
        )
    }

    showTemplateDialog?.let { template ->
        var nameInput by remember(template) { mutableStateOf(template.defaultName) }
        AlertDialog(
            onDismissRequest = { showTemplateDialog = null },
            containerColor = LiquidGlassFillHeavy,
            shape = RoundedCornerShape(28.dp),
            title = { Text("تسمية المشروع", color = IdeTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(template.title, style = MaterialTheme.typography.bodySmall, color = LiquidRimCyan)
                    LiquidGlassTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        placeholder = "اسم المشروع",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                LiquidGlassPrimaryButton(
                    onClick = {
                        val chosen = template
                        showTemplateDialog = null
                        viewModel.createFromTemplate(nameInput, chosen) { id ->
                            onOpenWorkspace(id, WorkspaceTab.EDITOR)
                        }
                    },
                    cornerRadius = 16.dp,
                ) {
                    Text("إنشاء وفتح", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTemplateDialog = null }) { Text("إلغاء", color = IdeTextSecondary) }
            },
        )
    }

    projectToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { projectToDelete = null },
            containerColor = LiquidGlassFillHeavy,
            shape = RoundedCornerShape(28.dp),
            title = { Text("حذف المشروع", color = IdeTextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("هل تريد حذف '${target.name}' وجميع ملفاته المحلية نهائياً؟", color = IdeTextSecondary) },
            confirmButton = {
                LiquidGlassPrimaryButton(
                    accentStart = LogError,
                    accentEnd = LogError,
                    cornerRadius = 16.dp,
                    onClick = {
                        viewModel.deleteProject(target)
                        projectToDelete = null
                    },
                ) {
                    Text("حذف نهائي", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { projectToDelete = null }) { Text("إلغاء", color = IdeTextSecondary) }
            },
        )
    }
}

/**
 * World-class centered App Logo header at the top of the Main Home Screen.
 */
@Composable
private fun HomeLogoTopHeader(
    activeTab: HubNavTab,
    serverState: ServerRuntimeState,
    onOpenRemoteServers: () -> Unit,
    onQuickCreate: () -> Unit,
    proAiEnabled: Boolean = com.example.AppFeatures.isProAiEnabled,
) {
    val isRunning = serverState is ServerRuntimeState.Running

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("home_centered_logo_header"),
    ) {
        // Left-side subtle VPS button
        LiquidGlassIconButton(
            onClick = onOpenRemoteServers,
            size = 40.dp,
            cornerRadius = 14.dp,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .testTag("remote_servers_button"),
        ) {
            Icon(
                imageVector = Icons.Default.CloudQueue,
                contentDescription = "الخوادم الخارجية VPS",
                tint = LiquidRimCyan,
                modifier = Modifier.size(19.dp),
            )
        }

        // Centered Brand Logo + Title + Live Engine Badge
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(
                                        LiquidRimCyan.copy(alpha = 0.30f),
                                        LiquidRimViolet.copy(alpha = 0.14f),
                                        Color.Transparent,
                                    ),
                                ),
                                radius = size.minDimension * 0.85f,
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_professional_logo_1795741943095),
                        contentDescription = "شعار تطبيق professional",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .border(1.3.dp, liquidRimBrush(0.92f), RoundedCornerShape(13.dp)),
                    )
                }
                Column(horizontalAlignment = Alignment.Start) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = "professional",
                            style = TextStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                brush = Brush.horizontalGradient(
                                    listOf(IdeTextPrimary, LiquidRimCyan, Color(0xFFC4B5FD)),
                                ),
                            ),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isRunning) ServerEmerald else LiquidRimCyan),
                        )
                        Text(
                            text = if (activeTab == HubNavTab.HOME) {
                                if (isRunning && serverState is ServerRuntimeState.Running) {
                                    "خادم نشط :${serverState.port}"
                                } else {
                                    if (proAiEnabled) "PHP 8.3 • SQLite • ProAi" else "PHP 8.3 • SQLite • IDE"
                                }
                            } else {
                                activeTab.label
                            },
                            fontSize = 10.sp,
                            color = if (isRunning) ServerEmerald else IdeTextSecondary,
                        )
                    }
                }
            }
        }

        // Right-side Quick Create (+) Button
        LiquidGlassIconButton(
            onClick = onQuickCreate,
            size = 40.dp,
            cornerRadius = 14.dp,
            isActive = true,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .testTag("add_project_fab"),
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "إنشاء مشروع جديد",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Centered Interactive Shortcuts Hub in the middle of the Main Home Screen.
 */
@Composable
private fun CenteredShortcutsHubCard(
    serverState: ServerRuntimeState,
    projectCount: Int,
    proAiEnabled: Boolean = com.example.AppFeatures.isProAiEnabled,
    onCreateBlank: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenProAi: () -> Unit,
    onOpenTemplates: () -> Unit,
    onImportFolder: () -> Unit,
    onImportZip: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenRemoteServers: () -> Unit,
    onOpenSqlEnvironment: () -> Unit,
) {
    val isRunning = serverState is ServerRuntimeState.Running
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_centered_shortcuts_deck"),
        cornerRadius = 28.dp,
        isHighlighted = isRunning,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "الاختصارات السريعة",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = IdeTextPrimary,
                )
                Surface(
                    onClick = onOpenProjects,
                    color = LiquidRimCyan.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(100.dp),
                    border = BorderStroke(1.dp, LiquidRimCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("home_open_projects_pill"),
                ) {
                    Text(
                        text = "$projectCount مشروع ▸",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = LiquidRimCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            // Primary Hero CTA
            LiquidGlassPrimaryButton(
                onClick = onCreateBlank,
                cornerRadius = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_blank_project_btn"),
            ) {
                Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("إنشاء مشروع فارغ من الصفر", color = Color.White, fontWeight = FontWeight.Bold)
            }

            // Direct 1-Tap Local SQL Database Environment CTA (SQL Code Editor + Live SQL Preview)
            LiquidGlassSecondaryButton(
                onClick = onOpenSqlEnvironment,
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hero_open_sql_env_btn"),
            ) {
                Icon(Icons.Default.Storage, contentDescription = null, tint = ServerEmerald, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("بيئة قواعد بيانات SQL المحلية (محرر + معاينة)", color = ServerEmerald, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
            }

            // 2x3 Interactive Shortcut Grid centered neatly in the Home Screen
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (proAiEnabled) {
                    ShortcutGridTile(
                        icon = Icons.Default.AutoAwesome,
                        label = "ProAi",
                        accent = LiquidRimCyan,
                        onClick = onOpenProAi,
                        modifier = Modifier.weight(1f).testTag("open_ai_builder_btn"),
                    )
                } else {
                    ShortcutGridTile(
                        icon = Icons.Default.Folder,
                        label = "المشاريع",
                        accent = LiquidRimCyan,
                        onClick = onOpenProjects,
                        modifier = Modifier.weight(1f).testTag("hero_open_projects_tile_btn"),
                    )
                }
                ShortcutGridTile(
                    icon = Icons.Default.DashboardCustomize,
                    label = "القوالب",
                    accent = LiquidRimViolet,
                    onClick = onOpenTemplates,
                    modifier = Modifier.weight(1f).testTag("hero_new_template_btn"),
                )
                ShortcutGridTile(
                    icon = Icons.Default.Backup,
                    label = "النسخ",
                    accent = ServerEmerald,
                    onClick = onOpenBackup,
                    modifier = Modifier.weight(1f).testTag("hero_open_backup_btn"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ShortcutGridTile(
                    icon = Icons.Default.FolderOpen,
                    label = "مجلد",
                    accent = Color(0xFFF59E0B),
                    onClick = onImportFolder,
                    modifier = Modifier.weight(1f).testTag("hero_import_folder_btn"),
                )
                ShortcutGridTile(
                    icon = Icons.Default.Archive,
                    label = "ملف ZIP",
                    accent = LiquidRimBlue,
                    onClick = onImportZip,
                    modifier = Modifier.weight(1f).testTag("hero_import_zip_btn"),
                )
                ShortcutGridTile(
                    icon = Icons.Default.CloudQueue,
                    label = "VPS",
                    accent = Color(0xFFEC4899),
                    onClick = onOpenRemoteServers,
                    modifier = Modifier.weight(1f).testTag("hero_open_vps_btn"),
                )
            }
        }
    }
}

@Composable
private fun ShortcutGridTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LiquidGlassCard(
        cornerRadius = 18.dp,
        fillColor = LiquidGlassFillClear,
        rimAlpha = 0.52f,
        onClick = onClick,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(0.9.dp, accent.copy(alpha = 0.48f), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = IdeTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProAiHomeBannerCard(
    onOpenProAi: () -> Unit,
) {
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hub_ai_builder_card"),
        cornerRadius = 26.dp,
        rimAlpha = 0.82f,
        isHighlighted = true,
        onClick = onOpenProAi,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .liquidGlassSlab(
                        cornerRadius = 16.dp,
                        fillColor = LiquidGlassFillDense,
                        rimWidth = 1.2.dp,
                        rimAlpha = 0.92f,
                        elevation = 8.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "مساعد ProAi الذكي",
                    tint = LiquidRimCyan,
                    modifier = Modifier.size(23.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = "ProAi",
                            style = TextStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                brush = Brush.horizontalGradient(listOf(LiquidRimCyan, LiquidRimViolet)),
                            ),
                        )
                    }
                    Surface(
                        color = LiquidRimCyan.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(100.dp),
                        border = BorderStroke(1.dp, LiquidRimCyan.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = "المساعد الذكي",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = LiquidRimCyan,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = "اطلب أي مشروع PHP وسيبنيه ProAi لحظياً بملفات كاملة جاهزة للتشغيل الفوري.",
                    style = MaterialTheme.typography.bodySmall,
                    color = IdeTextSecondary,
                )
            }
        }
    }
}

@Composable
private fun EmptyProjectsCard(
    onCreateBlank: () -> Unit,
    onSelectTemplate: (StarterTemplate) -> Unit,
) {
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 28.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "ابدأ مساحة عملك الأولى",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = IdeTextPrimary,
            )
            Text(
                text = "يمكنك البدء بمشروع فارغ بالكامل أو اختيار أحد القوالب الجاهزة مع SQLite وPHP 8.3:",
                style = MaterialTheme.typography.bodySmall,
                color = IdeTextSecondary,
            )
            LiquidGlassSecondaryButton(
                onClick = onCreateBlank,
                cornerRadius = 18.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("بدء مشروع فارغ من الصفر", color = LiquidRimCyan, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(color = IdeOutline)
            StarterTemplate.entries.take(3).forEach { template ->
                LiquidGlassCard(
                    cornerRadius = 20.dp,
                    rimAlpha = 0.42f,
                    onClick = { onSelectTemplate(template) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(template.title, style = MaterialTheme.typography.titleSmall, color = IdeTextPrimary)
                            Text(template.subtitle, style = MaterialTheme.typography.bodySmall, color = IdeTextSecondary)
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Default.PlayArrow, contentDescription = "إنشاء", tint = LiquidRimCyan, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectCard(
    project: PhpProjectEntity,
    isRunning: Boolean,
    activePort: Int,
    onRun: () -> Unit,
    onEdit: () -> Unit,
    onExportZip: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val isRemote = project.runMode == ProjectRunMode.REMOTE_SERVER.name

    LiquidGlassCard(
        cornerRadius = 26.dp,
        isHighlighted = isRunning,
        onClick = onEdit,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("project_card_${project.id}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .liquidGlassSlab(
                                cornerRadius = 14.dp,
                                fillColor = if (isRunning) ServerEmerald.copy(alpha = 0.16f) else LiquidGlassFillDense,
                                rimWidth = 1.dp,
                                rimAlpha = 0.75f,
                                elevation = 4.dp,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = null,
                            tint = if (isRunning) ServerEmerald else LiquidRimCyan,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = project.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = IdeTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = if (isRemote) {
                                    "XAMPP/VPS • ${project.entryFile}"
                                } else {
                                    "127.0.0.1:$activePort/${project.entryFile} • ${project.fileCount} files"
                                },
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = if (isRunning) ServerEmerald else IdeTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "خيارات المشروع", tint = IdeTextSecondary)
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = LiquidGlassFillHeavy,
                    ) {
                        DropdownMenuItem(
                            text = { Text("تصدير كملف ZIP", color = IdeTextPrimary) },
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, tint = LiquidRimCyan) },
                            onClick = {
                                menuExpanded = false
                                onExportZip()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("حذف المشروع", color = LogError) },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = null,
                                    tint = LogError,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LiquidGlassPrimaryButton(
                    onClick = onEdit,
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Code, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("فتح المحرر", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                }
                LiquidGlassSecondaryButton(
                    onClick = onRun,
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.weight(0.82f),
                ) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = if (isRunning) ServerEmerald else LiquidRimCyan,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isRunning) "معاينة" else "تشغيل",
                        color = if (isRunning) ServerEmerald else LiquidRimCyan,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
