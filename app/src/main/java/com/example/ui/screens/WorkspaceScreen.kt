package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Web
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.ExecutionLogEntity
import com.example.data.local.LogLevel
import com.example.data.local.RemoteServerProfileEntity
import com.example.php.engine.ServerRuntimeState
import com.example.ui.theme.IdeOutline
import com.example.ui.theme.IdeTextMuted
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LiquidGlassFillClear
import com.example.ui.theme.LiquidGlassFillHeavy
import com.example.ui.theme.LiquidGlassFloatingNavBar
import com.example.ui.theme.LiquidGlassIconButton
import com.example.ui.theme.LiquidGlassPrimaryButton
import com.example.ui.theme.LiquidGlassTopBarContainer
import com.example.ui.theme.LiquidNavItem
import com.example.ui.theme.LiquidRimCyan
import com.example.ui.theme.LogError
import com.example.ui.theme.ServerEmerald
import com.example.ui.viewmodel.AutoSaveStatus
import com.example.ui.viewmodel.PhpStudioViewModel
import com.example.ui.viewmodel.WorkspaceTab
import com.example.ui.viewmodel.WorkspaceUiState

@Composable
fun WorkspaceScreen(
    projectId: String,
    initialTab: WorkspaceTab,
    viewModel: PhpStudioViewModel,
    workspaceState: WorkspaceUiState,
    logs: List<ExecutionLogEntity>,
    remoteProfiles: List<RemoteServerProfileEntity>,
    serverState: ServerRuntimeState,
    onBackToProjects: () -> Unit,
    onOpenRemoteManager: () -> Unit,
    onOpenAiBuilder: () -> Unit,
    proAiEnabled: Boolean = com.example.AppFeatures.isProAiEnabled,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Flush any pending auto-save immediately whenever the app pauses or goes to background
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                viewModel.flushAutoSaveNow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.flushAutoSaveNow()
        }
    }

    LaunchedEffect(projectId) {
        viewModel.openWorkspace(projectId, initialTab)
    }

    val scrollNavController = rememberWorkspaceScrollNavController()

    LaunchedEffect(workspaceState.activeTab) {
        scrollNavController.resetForTabChange()
        if (workspaceState.activeTab != WorkspaceTab.EDITOR) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            if (workspaceState.isZenMode) {
                viewModel.setZenMode(false)
            }
        }
    }

    val inZenEditor = workspaceState.isZenMode && workspaceState.activeTab == WorkspaceTab.EDITOR
    val isActiveSqlFile = workspaceState.activeFilePath?.endsWith(".sql", ignoreCase = true) == true

    BackHandler {
        if (inZenEditor) {
            viewModel.setZenMode(false)
        } else {
            viewModel.flushAutoSaveNow()
            onBackToProjects()
        }
    }

    val project = workspaceState.project
    val isRunningHere = project != null &&
        serverState is ServerRuntimeState.Running &&
        serverState.projectId == project.id
    val runningLanUrl = if (isRunningHere && serverState is ServerRuntimeState.Running) {
        serverState.lanUrl
    } else {
        null
    }
    val errorCount = logs.count { it.level == LogLevel.PHP_ERROR.name }

    fun tabIcon(tab: WorkspaceTab): ImageVector = when (tab) {
        WorkspaceTab.EDITOR -> Icons.Default.Code
        WorkspaceTab.PREVIEW -> Icons.Default.Web
        WorkspaceTab.CONSOLE -> Icons.Default.Terminal
        WorkspaceTab.DATABASE -> Icons.Default.Storage
        WorkspaceTab.SETTINGS -> Icons.Default.Settings
    }

    LiquidGlassBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 840.dp
            val density = LocalDensity.current
            val isImeVisible = WindowInsets.ime.getBottom(density) > 0
            val hideBottomBarForKeyboard = !isWide &&
                workspaceState.activeTab == WorkspaceTab.EDITOR &&
                isImeVisible

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0),
                topBar = {
                    if (!inZenEditor) {
                        LiquidGlassTopBarContainer {
                            // Ultra-compact ~46dp Workspace Top Bar (saves ~20dp vertical space vs 64dp TopAppBar)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                LiquidGlassIconButton(
                                    onClick = {
                                        viewModel.flushAutoSaveNow()
                                        onBackToProjects()
                                    },
                                    size = 34.dp,
                                    cornerRadius = 11.dp,
                                    modifier = Modifier.testTag("workspace_back_btn"),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "رجوع للمشاريع",
                                        tint = IdeTextPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(1.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Text(
                                            text = project?.name ?: "...",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = IdeTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (workspaceState.activeTab == WorkspaceTab.EDITOR) {
                                            AutoSaveStatusPill(status = workspaceState.autoSaveStatus)
                                        }
                                    }

                                    // Ultra-slim server status line
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(if (isRunningHere) ServerEmerald else IdeTextMuted),
                                        )
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Text(
                                                text = if (isRunningHere && serverState is ServerRuntimeState.Running) {
                                                    if (serverState.isLanEnabled && !serverState.lanUrl.isNullOrBlank()) {
                                                        "LAN :${serverState.port}"
                                                    } else {
                                                        "127.0.0.1:${serverState.port}"
                                                    }
                                                } else {
                                                    "Stopped"
                                                },
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 9.5.sp,
                                                color = if (isRunningHere) ServerEmerald else IdeTextMuted,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }

                                if (workspaceState.activeTab == WorkspaceTab.EDITOR) {
                                    LiquidGlassIconButton(
                                        onClick = { viewModel.toggleZenMode() },
                                        size = 34.dp,
                                        cornerRadius = 11.dp,
                                        modifier = Modifier.testTag("zen_mode_toggle_btn"),
                                    ) {
                                        Icon(
                                            Icons.Default.Fullscreen,
                                            contentDescription = "وضع التركيز الكامل",
                                            tint = LiquidRimCyan,
                                            modifier = Modifier.size(17.dp),
                                        )
                                    }
                                }

                                if (proAiEnabled) {
                                    LiquidGlassIconButton(
                                        onClick = onOpenAiBuilder,
                                        size = 34.dp,
                                        cornerRadius = 11.dp,
                                        modifier = Modifier.testTag("workspace_ai_builder_btn"),
                                    ) {
                                        Icon(
                                            Icons.Default.AutoAwesome,
                                            contentDescription = "ProAi",
                                            tint = LiquidRimCyan,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }

                                if (isRunningHere) {
                                    LiquidGlassIconButton(
                                        onClick = { viewModel.toggleServerRunning() },
                                        size = 34.dp,
                                        cornerRadius = 11.dp,
                                        modifier = Modifier.testTag("stop_server_btn"),
                                    ) {
                                        Icon(
                                            Icons.Default.Stop,
                                            contentDescription = "إيقاف الخادم",
                                            tint = LogError,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }

                                LiquidGlassPrimaryButton(
                                    onClick = { viewModel.saveAndRun() },
                                    cornerRadius = 13.dp,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("save_and_run_btn"),
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = if (isActiveSqlFile) "تشغيل SQL" else "تشغيل",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                    )
                                }
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (isWide && !inZenEditor) {
                        NavigationRail(containerColor = LiquidGlassFillHeavy) {
                            WorkspaceTab.entries.forEach { tab ->
                                NavigationRailItem(
                                    selected = workspaceState.activeTab == tab,
                                    onClick = { viewModel.selectTab(tab) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = LiquidRimCyan,
                                        selectedTextColor = IdeTextPrimary,
                                        indicatorColor = LiquidRimCyan.copy(alpha = 0.16f),
                                        unselectedIconColor = IdeTextSecondary,
                                        unselectedTextColor = IdeTextSecondary,
                                    ),
                                    icon = {
                                        if (tab == WorkspaceTab.CONSOLE && errorCount > 0) {
                                            BadgedBox(badge = { Badge { Text(errorCount.coerceAtMost(99).toString()) } }) {
                                                Icon(tabIcon(tab), contentDescription = tab.label)
                                            }
                                        } else {
                                            Icon(tabIcon(tab), contentDescription = tab.label)
                                        }
                                    },
                                    label = { Text(tab.label) },
                                )
                            }
                        }
                        Spacer(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(IdeOutline),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .nestedScroll(scrollNavController.nestedScrollConnection),
                    ) {
                        AnimatedContent(
                            targetState = workspaceState.activeTab,
                            transitionSpec = {
                                val forward = targetState.ordinal >= initialState.ordinal
                                val slideOffset: (Int) -> Int = { fullWidth ->
                                    if (forward) fullWidth / 9 else -fullWidth / 9
                                }
                                (slideInHorizontally(
                                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                                    initialOffsetX = slideOffset,
                                ) + fadeIn(tween(200))) togetherWith (
                                    slideOutHorizontally(
                                        animationSpec = tween(180, easing = FastOutSlowInEasing),
                                        targetOffsetX = { -slideOffset(it) },
                                    ) + fadeOut(tween(150))
                                )
                            },
                            contentKey = { it },
                            label = "workspace_tab_transition",
                        ) { activeTab ->
                            when (activeTab) {
                                WorkspaceTab.EDITOR -> {
                                    val activeFileErrorLines = logs
                                        .filter {
                                            it.level == LogLevel.PHP_ERROR.name &&
                                                it.filePath == workspaceState.activeFilePath &&
                                                it.lineNumber != null
                                        }
                                        .mapNotNull { it.lineNumber }
                                        .toSet()
                                    EditorPane(
                                        viewModel = viewModel,
                                        state = workspaceState,
                                        showPersistentTree = isWide,
                                        errorLines = activeFileErrorLines,
                                        proAiEnabled = proAiEnabled,
                                    )
                                }
                                WorkspaceTab.PREVIEW -> PreviewPane(
                                    state = workspaceState,
                                    serverState = serverState,
                                    allowLanServer = workspaceState.editorConfig.allowLanServer,
                                    onToggleLanServer = { viewModel.toggleLanServerMode(it) },
                                    onNavigateUrl = { viewModel.updatePreviewUrl(it) },
                                    onReload = { viewModel.reloadPreview() },
                                    onStartServer = { viewModel.saveAndRun() },
                                    onSelectPreviewMode = { viewModel.setPreviewMode(it) },
                                    onSelectSqliteFile = { viewModel.selectSqliteFile(it) },
                                    onCreateSqliteDb = { name, preset -> viewModel.createNewSqliteDatabaseWithPreset(name, preset) },
                                    onRunActiveSql = { viewModel.runActiveSqlFileAndPreview(switchToPreview = true) },
                                    onQuickPreviewTable = { viewModel.quickPreviewSqliteTable(it) },
                                    onOpenSqlEditorFile = { viewModel.openOrCreateSqlScriptFile() },
                                    onOpenDatabaseManager = { viewModel.selectTab(WorkspaceTab.DATABASE) },
                                    onWebViewScroll = { scrollY, oldScrollY ->
                                        scrollNavController.onWebViewScroll(scrollY, oldScrollY)
                                    },
                                )
                                WorkspaceTab.CONSOLE -> ConsolePane(
                                    logs = logs,
                                    onClearLogs = { viewModel.clearWorkspaceLogs() },
                                    onJumpToFileLine = { file, line ->
                                        viewModel.openFileInEditor(file, jumpToLine = line)
                                    },
                                )
                                WorkspaceTab.DATABASE -> DatabasePane(
                                    viewModel = viewModel,
                                    state = workspaceState,
                                )
                                WorkspaceTab.SETTINGS -> if (project != null) {
                                    ProjectSettingsPane(
                                        project = project,
                                        remoteProfiles = remoteProfiles,
                                        allowLanServer = workspaceState.editorConfig.allowLanServer,
                                        lanPreviewUrl = runningLanUrl,
                                        onToggleLanServer = { viewModel.toggleLanServerMode(it) },
                                        onSaveSettings = { n, e, p, d, m, r ->
                                            viewModel.updateProjectSettings(n, e, p, d, m, r)
                                        },
                                        onExportZip = {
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
                                        },
                                        onOpenRemoteManager = onOpenRemoteManager,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val baseBarAllowed = !inZenEditor && !isWide && !hideBottomBarForKeyboard

            // Truly Floating Workspace Liquid Glass Navigation Bar — auto-hides on scroll down, reveals on scroll up
            AnimatedVisibility(
                visible = baseBarAllowed && scrollNavController.isNavVisible,
                enter = slideInVertically(
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                    initialOffsetY = { it + 56 },
                ) + fadeIn(tween(190)),
                exit = slideOutVertically(
                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                    targetOffsetY = { it + 56 },
                ) + fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding(),
            ) {
                LiquidGlassFloatingNavBar(
                    items = WorkspaceTab.entries.map { tab ->
                        LiquidNavItem(
                            id = tab.name,
                            label = tab.label,
                            icon = tabIcon(tab),
                            badgeCount = if (tab == WorkspaceTab.CONSOLE) errorCount else 0,
                        )
                    },
                    selectedId = workspaceState.activeTab.name,
                    onSelect = { id ->
                        WorkspaceTab.entries.firstOrNull { it.name == id }?.let { viewModel.selectTab(it) }
                    },
                    modifier = Modifier.testTag("workspace_floating_nav_bar"),
                )
            }

            // Compact bottom reveal pill shown when nav bar is auto-hidden by scroll
            AnimatedVisibility(
                visible = baseBarAllowed && !scrollNavController.isNavVisible,
                enter = slideInVertically(
                    animationSpec = tween(200),
                    initialOffsetY = { it + 24 },
                ) + fadeIn(tween(180)),
                exit = slideOutVertically(
                    animationSpec = tween(160),
                    targetOffsetY = { it + 24 },
                ) + fadeOut(tween(140)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 8.dp),
            ) {
                Surface(
                    color = LiquidGlassFillHeavy.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(100.dp),
                    border = BorderStroke(1.dp, LiquidRimCyan.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .clickable { scrollNavController.show() }
                        .testTag("workspace_nav_reveal_handle"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Default.KeyboardArrowUp,
                            contentDescription = "إظهار شريط التنقل",
                            tint = LiquidRimCyan,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = workspaceState.activeTab.label,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IdeTextPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoSaveStatusPill(status: AutoSaveStatus) {
    val (label, tint, icon) = when (status) {
        AutoSaveStatus.Saving -> Triple("حفظ...", LiquidRimCyan, Icons.Default.Sync)
        is AutoSaveStatus.Saved -> Triple("محفوظ", ServerEmerald, Icons.Default.CheckCircle)
        is AutoSaveStatus.Error -> Triple("خطأ حفظ", LogError, Icons.Default.ErrorOutline)
        AutoSaveStatus.Idle -> Triple("تلقائي", IdeTextMuted, Icons.Default.CloudDone)
    }

    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(100.dp),
        border = BorderStroke(0.8.dp, tint.copy(alpha = 0.45f)),
        modifier = Modifier.testTag("auto_save_status_pill"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(10.dp))
            Text(
                text = label,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = tint,
                maxLines = 1,
            )
        }
    }
}
