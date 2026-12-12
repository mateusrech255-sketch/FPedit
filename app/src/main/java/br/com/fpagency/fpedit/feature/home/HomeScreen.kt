package br.com.fpagency.fpedit.feature.home

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.feature.me.MeScreen
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateToEditor: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val projects by viewModel.projects.collectAsState()
    var projectToRename by remember { mutableStateOf<Project?>(null) }
    var selectedBottomTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    BackHandler(enabled = selectedBottomTab != 0) {
        selectedBottomTab = 0
    }

    LaunchedEffect(Unit) {
        viewModel.navigateToEditor.collect { projectId ->
            onNavigateToEditor(projectId)
        }
    }

    val multipleMediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
        onResult = { uris: List<Uri> ->
            if (uris.isNotEmpty()) {
                viewModel.createNewProject(uris.map { it.toString() })
            }
        }
    )

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
        onResult = { uris: List<Uri> ->
            if (uris.isNotEmpty()) {
                viewModel.createNewProject(uris.map { it.toString() })
            }
        }
    )

    projectToRename?.let { project ->
        RenameProjectDialog(
            project = project,
            onDismiss = { projectToRename = null },
            onConfirm = { newName ->
                viewModel.renameProject(project.id, newName)
                projectToRename = null
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF0A0B0E),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            FPEditBottomNavigation(
                selectedTab = selectedBottomTab,
                onTabSelected = { index, label ->
                    when (index) {
                        0, 4 -> selectedBottomTab = index
                        else -> scope.launch {
                            snackbarHostState.showSnackbar("$label estará disponível em breve.")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (selectedBottomTab == 4) {
                MeScreen(
                    onCreateNewProject = {
                        multipleMediaPickerLauncher.launch(
                            PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageAndVideo
                            )
                        )
                    },
                    onOpenDraftsTab = { selectedBottomTab = 0 },
                    onShowMessage = { msg ->
                        scope.launch {
                            snackbarHostState.showSnackbar(msg)
                        }
                    }
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    HomeHeader(
                        onProClick = {
                            scope.launch {
                                snackbarHostState.showSnackbar("Todos os recursos de edição já estão liberados.")
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    PrimaryActionsRow(
                        onNewVideoClick = {
                            multipleMediaPickerLauncher.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageAndVideo
                                )
                            )
                        },
                        onEditPhotoClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    QuickToolsGrid(
                        onToolClick = {
                            multipleMediaPickerLauncher.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageAndVideo
                                )
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    RecentProjectsList(
                        projects = projects,
                        onProjectClick = { projectId -> onNavigateToEditor(projectId) },
                        onRenameProject = { project -> projectToRename = project },
                        onDuplicateProject = { projectId -> viewModel.duplicateProject(projectId) },
                        onDeleteProject = { projectId -> viewModel.deleteProject(projectId) }
                    )

                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }
}
