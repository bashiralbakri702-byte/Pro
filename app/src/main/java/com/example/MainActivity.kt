package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ai.AiProjectBuilderViewModel
import com.example.ai.ProAiCodeContext
import com.example.ai.configureAppCheck
import com.example.data.local.LogLevel
import com.example.ui.screens.AiProjectBuilderScreen
import com.example.ui.screens.ProjectsHubScreen
import com.example.ui.screens.RemoteServersScreen
import com.example.ui.screens.WorkspaceScreen
import com.example.ui.theme.PhpStudioTheme
import com.example.ui.viewmodel.PhpStudioViewModel
import com.example.ui.viewmodel.WorkspaceTab
import kotlinx.serialization.Serializable

@Serializable
object ProjectsHubRoute

@Serializable
data class WorkspaceRoute(
    val projectId: String,
    val initialTabName: String = WorkspaceTab.EDITOR.name,
)

@Serializable
object RemoteServersRoute

@Serializable
object AiBuilderRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch Intent only when ProAi is enabled in this build
        val proAiEnabled = AppFeatures.isProAiEnabled
        if (proAiEnabled) {
            configureAppCheck(this, intent)
        }

        enableEdgeToEdge()
        setContent {
            val viewModel: PhpStudioViewModel = viewModel()
            val aiViewModel: AiProjectBuilderViewModel? = if (proAiEnabled) viewModel() else null
            val workspaceState by viewModel.workspace.collectAsStateWithLifecycle()

            PhpStudioTheme(uiThemeMode = workspaceState.editorConfig.appUiThemeMode) {
                val navController = rememberNavController()
                val snackbarHostState = remember { SnackbarHostState() }

                val projects by viewModel.projects.collectAsStateWithLifecycle()
                val remoteProfiles by viewModel.remoteProfiles.collectAsStateWithLifecycle()
                val serverState by viewModel.serverState.collectAsStateWithLifecycle()
                val logs by viewModel.workspaceLogs.collectAsStateWithLifecycle()
                val isImporting by viewModel.isImporting.collectAsStateWithLifecycle()
                val probeResult by viewModel.remoteProbeResult.collectAsStateWithLifecycle()

                val activeProAiCodeContext = remember(
                    proAiEnabled,
                    workspaceState.project?.id,
                    workspaceState.project?.name,
                    workspaceState.activeFilePath,
                    workspaceState.editorText,
                    workspaceState.diagnostics,
                    logs,
                ) {
                    val proj = workspaceState.project
                    if (!proAiEnabled || proj == null) {
                        null
                    } else {
                        ProAiCodeContext(
                            projectName = proj.name,
                            activeFilePath = workspaceState.activeFilePath,
                            activeFileContent = workspaceState.editorText,
                            diagnostics = workspaceState.diagnostics,
                            runtimeErrorLogs = logs.filter { it.level == LogLevel.PHP_ERROR.name }.take(12),
                        )
                    }
                }

                LaunchedEffect(Unit) {
                    viewModel.toastEvents.collect { msg ->
                        snackbarHostState.showSnackbar(msg)
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = ProjectsHubRoute,
                        enterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { fullWidth -> (fullWidth * 0.14f).toInt() },
                                animationSpec = tween(280, easing = FastOutSlowInEasing),
                            ) + fadeIn(animationSpec = tween(240)) + scaleIn(
                                initialScale = 0.97f,
                                animationSpec = tween(280, easing = FastOutSlowInEasing),
                            )
                        },
                        exitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { fullWidth -> -(fullWidth * 0.08f).toInt() },
                                animationSpec = tween(240, easing = FastOutSlowInEasing),
                            ) + fadeOut(animationSpec = tween(200)) + scaleOut(
                                targetScale = 0.98f,
                                animationSpec = tween(240),
                            )
                        },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { fullWidth -> -(fullWidth * 0.10f).toInt() },
                                animationSpec = tween(260, easing = FastOutSlowInEasing),
                            ) + fadeIn(animationSpec = tween(220)) + scaleIn(
                                initialScale = 0.98f,
                                animationSpec = tween(260, easing = FastOutSlowInEasing),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { fullWidth -> (fullWidth * 0.14f).toInt() },
                                animationSpec = tween(240, easing = FastOutSlowInEasing),
                            ) + fadeOut(animationSpec = tween(200))
                        },
                    ) {
                        composable<ProjectsHubRoute> {
                            ProjectsHubScreen(
                                viewModel = viewModel,
                                aiViewModel = aiViewModel,
                                codeContext = activeProAiCodeContext,
                                projects = projects,
                                remoteProfiles = remoteProfiles,
                                editorConfig = workspaceState.editorConfig,
                                serverState = serverState,
                                isImporting = isImporting,
                                proAiEnabled = proAiEnabled,
                                onOpenWorkspace = { id, tab ->
                                    navController.navigate(WorkspaceRoute(id, tab.name))
                                },
                                onOpenRemoteServers = {
                                    navController.navigate(RemoteServersRoute)
                                },
                                onOpenAiBuilder = {
                                    if (proAiEnabled) navController.navigate(AiBuilderRoute)
                                },
                            )
                        }

                        composable<WorkspaceRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<WorkspaceRoute>()
                            val initialTab = runCatching { WorkspaceTab.valueOf(route.initialTabName) }
                                .getOrDefault(WorkspaceTab.EDITOR)
                            WorkspaceScreen(
                                projectId = route.projectId,
                                initialTab = initialTab,
                                viewModel = viewModel,
                                workspaceState = workspaceState,
                                logs = logs,
                                remoteProfiles = remoteProfiles,
                                serverState = serverState,
                                onBackToProjects = { navController.popBackStack() },
                                onOpenRemoteManager = { navController.navigate(RemoteServersRoute) },
                                onOpenAiBuilder = {
                                    if (proAiEnabled) navController.navigate(AiBuilderRoute)
                                },
                                proAiEnabled = proAiEnabled,
                            )
                        }

                        composable<RemoteServersRoute> {
                            RemoteServersScreen(
                                viewModel = viewModel,
                                profiles = remoteProfiles,
                                probeResult = probeResult,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable<AiBuilderRoute> {
                            if (proAiEnabled && aiViewModel != null) {
                                AiProjectBuilderScreen(
                                    aiViewModel = aiViewModel,
                                    codeContext = activeProAiCodeContext,
                                    onBack = { navController.popBackStack() },
                                    onInstallGeneratedProject = { generated, targetTab ->
                                        viewModel.createAiGeneratedProject(
                                            name = generated.name,
                                            entryFile = generated.entryFile,
                                            files = generated.files.map { it.path to it.content },
                                        ) { newProjectId ->
                                            navController.navigate(WorkspaceRoute(newProjectId, targetTab.name))
                                        }
                                    },
                                    onShowMessage = { msg -> viewModel.showToast(msg) },
                                )
                            } else {
                                LaunchedEffect(Unit) { navController.popBackStack() }
                            }
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 86.dp, start = 16.dp, end = 16.dp),
                    )
                }
            }
        }
    }
}
