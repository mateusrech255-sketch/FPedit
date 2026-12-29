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
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import br.com.fpagency.fpedit.core.designsystem.theme.LocalMorphicEnabled
import br.com.fpagency.fpedit.core.morphic.components.MorphicSnackbarHost
import br.com.fpagency.fpedit.core.morphic.context.MorphicContentType
import br.com.fpagency.fpedit.core.morphic.context.MorphicEditingState
import br.com.fpagency.fpedit.core.morphic.context.MorphicScreenKind
import br.com.fpagency.fpedit.core.morphic.context.ProvideMorphicContext
import br.com.fpagency.fpedit.core.morphic.theme.Morphic
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.feature.ai.AiLabScreen
import br.com.fpagency.fpedit.feature.ai.AiToolId
import br.com.fpagency.fpedit.feature.ai.TeleprompterStudioDialog
import br.com.fpagency.fpedit.feature.inbox.InboxScreen
import br.com.fpagency.fpedit.feature.legal.LegalSection
import br.com.fpagency.fpedit.feature.me.MeScreen
import br.com.fpagency.fpedit.feature.templates.TemplatesScreen
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateToEditor: (String) -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToEditorWithTool: (projectId: String, initialTool: String?) -> Unit = { id, _ -> onNavigateToEditor(id) },
    onNavigateToTranscribe: () -> Unit = {},
    onNavigateToAudioConvert: () -> Unit = {},
    onNavigateToLegal: (LegalSection) -> Unit = {},
    onNavigateToSubscription: () -> Unit = {},
) {
    val projects by viewModel.projects.collectAsState()
    val authProfile by viewModel.authProfile.collectAsState()
    val effectiveAvatarUri by viewModel.effectiveAvatarUri.collectAsState()
    val hasUnreadInbox by viewModel.hasUnreadInbox.collectAsState()
    val subscriptionPlan by viewModel.subscriptionPlan.collectAsState()
    val subscriptionPlanBadge by viewModel.subscriptionPlanBadge.collectAsState()
    val creditsBalance by viewModel.creditsBalance.collectAsState()
    val isSubscriptionAdmin by viewModel.isSubscriptionAdmin.collectAsState()
    var projectToRename by remember { mutableStateOf<Project?>(null) }
    var selectedBottomTab by rememberSaveable { mutableIntStateOf(0) }
    var pendingAiTool by remember { mutableStateOf<AiToolId?>(null) }
    var pendingEditorTool by remember { mutableStateOf<String?>(null) }
    var showTeleprompterDialog by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    
    var selectedProjectIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val isSelectionMode = selectedProjectIds.isNotEmpty()

    BackHandler(enabled = selectedBottomTab != 0 || isSelectionMode) {
        if (isSelectionMode) {
            selectedProjectIds = emptySet()
        } else {
            selectedBottomTab = 0
        }
    }

    LaunchedEffect(Unit) {
        viewModel.navigateToEditorWithTool.collect { (projectId, tool) ->
            onNavigateToEditorWithTool(projectId, tool)
        }
    }

    val multipleMediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
        onResult = { uris: List<Uri> ->
            val tool = pendingEditorTool
            pendingEditorTool = null
            if (uris.isNotEmpty()) {
                viewModel.createNewProject(uris.map { it.toString() }, initialTool = tool)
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

    if (showTeleprompterDialog) {
        TeleprompterStudioDialog(
            initialText = "",
            onDismiss = { showTeleprompterDialog = false }
        )
    }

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

    val morphicEnabled = LocalMorphicEnabled.current
    val homeScreenKind = when (selectedBottomTab) {
        1 -> MorphicScreenKind.Templates
        2 -> MorphicScreenKind.AiLab
        3 -> MorphicScreenKind.Inbox
        4 -> MorphicScreenKind.Profile
        else -> MorphicScreenKind.Home
    }
    val homeEditingState = if (isSelectionMode) {
        MorphicEditingState.Selecting
    } else {
        MorphicEditingState.Browsing
    }

    ProvideMorphicContext(
        screen = homeScreenKind,
        editingState = homeEditingState,
        contentType = if (selectedBottomTab == 2) MorphicContentType.AiGeneration else MorphicContentType.General,
    ) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = if (morphicEnabled) Morphic.palette.canvas else Color(0xFF0A0B0E),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            if (morphicEnabled) {
                MorphicSnackbarHost(snackbarHostState)
            } else {
                SnackbarHost(snackbarHostState)
            }
        },
        bottomBar = {
            if (isSelectionMode) {
                SelectionBottomBar(
                    selectedCount = selectedProjectIds.size,
                    onClearSelection = { selectedProjectIds = emptySet() },
                    onDeleteSelected = {
                        viewModel.deleteProjects(selectedProjectIds.toList())
                        selectedProjectIds = emptySet()
                    }
                )
            } else {
                FPEditBottomNavigation(
                    selectedTab = selectedBottomTab,
                    hasUnreadInbox = hasUnreadInbox,
                    onTabSelected = { index, _ ->
                        selectedBottomTab = index
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            when (selectedBottomTab) {
                1 -> {
                    TemplatesScreen(
                        onNavigateToEditor = onNavigateToEditor,
                        onShowMessage = { msg ->
                            scope.launch {
                                snackbarHostState.showSnackbar(msg)
                            }
                        }
                    )
                }
                2 -> {
                    AiLabScreen(
                        onNavigateToEditor = onNavigateToEditor,
                        onNavigateToTranscribe = onNavigateToTranscribe,
                        onNavigateToAudioConvert = onNavigateToAudioConvert,
                        onShowMessage = { msg ->
                            scope.launch {
                                snackbarHostState.showSnackbar(msg)
                            }
                        },
                        initialToolToOpen = pendingAiTool,
                        onInitialToolConsumed = { pendingAiTool = null },
                        creditsBalance = creditsBalance,
                        subscriptionPlan = subscriptionPlan,
                        isSubscriptionAdmin = isSubscriptionAdmin,
                        onNavigateToSubscription = onNavigateToSubscription
                    )
                }
                3 -> {
                    InboxScreen(
                        onShowMessage = { msg ->
                            scope.launch {
                                snackbarHostState.showSnackbar(msg)
                            }
                        }
                    )
                }
                4 -> {
                    MeScreen(
                        onCreateNewProject = {
                            multipleMediaPickerLauncher.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageAndVideo
                                )
                            )
                        },
                        onOpenDraftsTab = { selectedBottomTab = 0 },
                        onOpenLegalSection = onNavigateToLegal,
                        onOpenSubscription = onNavigateToSubscription,
                        onShowMessage = { msg ->
                            scope.launch {
                                snackbarHostState.showSnackbar(msg)
                            }
                        }
                    )
                }
                else -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    HomeHeader(
                        userProfile = authProfile,
                        avatarUriOverride = effectiveAvatarUri,
                        planBadgeText = subscriptionPlanBadge,
                        onAvatarClick = { selectedBottomTab = 4 },
                        onProClick = onNavigateToSubscription
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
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

                    Spacer(modifier = Modifier.height(12.dp))

                    TranscribeVideoBanner(
                        onClick = onNavigateToTranscribe
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    VideoToAudioBanner(
                        onClick = onNavigateToAudioConvert
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    QuickToolsGrid(
                        onToolClick = { toolName ->
                            when (toolName) {
                                "AutoCut" -> {
                                    pendingAiTool = AiToolId.AUTOCUT
                                    selectedBottomTab = 2
                                }
                                "Teleprompter" -> {
                                    showTeleprompterDialog = true
                                }
                                "Legendas" -> {
                                    pendingEditorTool = "captions"
                                    multipleMediaPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                }
                                "Efeitos" -> {
                                    pendingEditorTool = "effects"
                                    multipleMediaPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                }
                                "Stickers" -> {
                                    pendingEditorTool = "stickers"
                                    multipleMediaPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                }
                                "Ajustar" -> {
                                    pendingEditorTool = "adjust"
                                    multipleMediaPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                }
                                "Filtros" -> {
                                    pendingEditorTool = "filters"
                                    multipleMediaPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                }
                                "Proporção" -> {
                                    pendingEditorTool = "ratio"
                                    multipleMediaPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                }
                                else -> {
                                    pendingEditorTool = null
                                    multipleMediaPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                }
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    RecentProjectsList(
                        projects = projects,
                        selectedProjectIds = selectedProjectIds,
                        onProjectClick = { projectId ->
                            if (isSelectionMode) {
                                selectedProjectIds = if (selectedProjectIds.contains(projectId)) {
                                    selectedProjectIds - projectId
                                } else {
                                    selectedProjectIds + projectId
                                }
                            } else {
                                onNavigateToEditor(projectId)
                            }
                        },
                        onProjectLongClick = { projectId ->
                            if (!isSelectionMode) {
                                selectedProjectIds = selectedProjectIds + projectId
                            }
                        },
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
    }
    }
}
