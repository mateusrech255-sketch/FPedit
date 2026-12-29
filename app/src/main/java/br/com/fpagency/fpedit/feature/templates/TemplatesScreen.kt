package br.com.fpagency.fpedit.feature.templates

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.fpagency.fpedit.core.designsystem.theme.LocalMorphicEnabled
import br.com.fpagency.fpedit.core.morphic.components.MorphicLoading
import br.com.fpagency.fpedit.core.morphic.context.MorphicScreenKind
import br.com.fpagency.fpedit.core.morphic.context.ProvideMorphicContext
import br.com.fpagency.fpedit.core.morphic.theme.Morphic
import br.com.fpagency.fpedit.data.templates.VideoTemplate

@Composable
fun TemplatesScreen(
    onNavigateToEditor: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TemplatesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var activeTemplateForPicker by remember { mutableStateOf<VideoTemplate?>(null) }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris: List<Uri> ->
        val template = activeTemplateForPicker
        activeTemplateForPicker = null
        if (uris.isNotEmpty() && template != null) {
            viewModel.createProjectFromTemplate(
                template = template,
                uris = uris.map { it.toString() }
            )
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onAppResumed()
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is TemplatesEvent.LaunchMediaPicker -> {
                    activeTemplateForPicker = event.template
                    mediaPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                }
                is TemplatesEvent.NavigateToEditor -> {
                    onNavigateToEditor(event.projectId)
                }
                is TemplatesEvent.ShowMessage -> {
                    onShowMessage(event.message)
                }
            }
        }
    }

    uiState.selectedTemplateForPreview?.let { previewTemplate ->
        TemplatePreviewDialog(
            template = previewTemplate,
            isCreatingProject = uiState.isCreatingProject,
            currentUserId = uiState.currentUserId,
            onDismiss = viewModel::closePreview,
            onUseTemplate = {
                viewModel.onUseTemplateClicked(
                    template = previewTemplate,
                    activityContext = context.findActivityContext()
                )
            },
            onDeleteTemplate = viewModel::deleteTemplate
        )
    }

    val morphicEnabled = LocalMorphicEnabled.current
    ProvideMorphicContext(screen = MorphicScreenKind.Templates) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (morphicEnabled) Morphic.palette.canvas else Color(0xFF0A0B0E))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TemplatesTopSection(
                searchQuery = uiState.searchQuery,
                selectedCategory = uiState.selectedCategory,
                isLoading = uiState.isLoading,
                onSearchQueryChange = viewModel::onSearchQueryChange,
                onCategorySelected = viewModel::onCategorySelected,
                onRefreshClick = viewModel::loadTemplates
            )

            when {
                uiState.isLoading && uiState.templates.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (morphicEnabled) {
                            MorphicLoading(diameter = 36.dp)
                        } else {
                            CircularProgressIndicator(color = Color(0xFF00D8F5))
                        }
                    }
                }
                !uiState.errorMessage.isNullOrBlank() && uiState.templates.isEmpty() -> {
                    TemplatesStatePlaceholder(
                        isOfflineError = true,
                        message = uiState.errorMessage.orEmpty(),
                        onRetry = viewModel::loadTemplates
                    )
                }
                uiState.filteredTemplates.isEmpty() -> {
                    val emptyMsg = if (uiState.templates.isEmpty()) {
                        "Nenhum modelo disponível na pasta vídeos-modelos no momento."
                    } else {
                        "Nenhum modelo encontrado para os filtros aplicados."
                    }
                    TemplatesStatePlaceholder(
                        isOfflineError = false,
                        message = emptyMsg,
                        onRetry = if (uiState.templates.isEmpty()) viewModel::loadTemplates else null
                    )
                }
                else -> {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Adaptive(minSize = 168.dp),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = 20.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalItemSpacing = 12.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = uiState.filteredTemplates,
                            key = { it.id }
                        ) { template ->
                            TemplateStaggeredCard(
                                template = template,
                                onClick = { viewModel.openPreview(template) }
                            )
                        }
                    }
                }
            }
        }

        if (uiState.isCreatingProject) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                if (morphicEnabled) {
                    MorphicLoading(diameter = 36.dp)
                } else {
                    CircularProgressIndicator(color = Color(0xFF00D8F5))
                }
            }
        }
    }
    }
}

private tailrec fun Context.findActivityContext(): Context {
    return when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivityContext()
        else -> this
    }
}
