package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import com.example.ai.configureAppCheck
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

        // Configure Firebase App Check with launch Intent BEFORE any UI, ViewModel, or Firebase call
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            PhpStudioTheme {
                val navController = rememberNavController()
                val viewModel: PhpStudioViewModel = viewModel()
                val aiViewModel: AiProjectBuilderViewModel = viewModel()
                val snackbarHostState = remember { SnackbarHostState() }

                val projects by viewModel.projects.collectAsStateWithLifecycle()
                val remoteProfiles by viewModel.remoteProfiles.collectAsStateWithLifecycle()
                val serverState by viewModel.serverState.collectAsStateWithLifecycle()
                val workspaceState by viewModel.workspace.collectAsStateWithLifecycle()
                val logs by viewModel.workspaceLogs.collectAsStateWithLifecycle()
                val isImporting by viewModel.isImporting.collectAsStateWithLifecycle()
                val probeResult by viewModel.remoteProbeResult.collectAsStateWithLifecycle()

                LaunchedEffect(Unit) {
                    viewModel.toastEvents.collect { msg ->
                        snackbarHostState.showSnackbar(msg)
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = ProjectsHubRoute,
                    ) {
                        composable<ProjectsHubRoute> {
                            ProjectsHubScreen(
                                viewModel = viewModel,
                                projects = projects,
                                serverState = serverState,
                                isImporting = isImporting,
                                onOpenWorkspace = { id, tab ->
                                    navController.navigate(WorkspaceRoute(id, tab.name))
                                },
                                onOpenRemoteServers = {
                                    navController.navigate(RemoteServersRoute)
                                },
                                onOpenAiBuilder = {
                                    navController.navigate(AiBuilderRoute)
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
                                onOpenAiBuilder = { navController.navigate(AiBuilderRoute) },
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
                            AiProjectBuilderScreen(
                                aiViewModel = aiViewModel,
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
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(16.dp),
                    )
                }
            }
        }
    }
}
