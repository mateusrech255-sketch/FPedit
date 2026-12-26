package br.com.fpagency.fpedit.feature.templates

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.fpagency.fpedit.core.ads.AdsterraManager
import br.com.fpagency.fpedit.core.auth.AuthRepository
import br.com.fpagency.fpedit.core.auth.AuthState
import br.com.fpagency.fpedit.data.media.MediaInspector
import br.com.fpagency.fpedit.data.preferences.UserPreferences
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.data.templates.TemplatesRepository
import br.com.fpagency.fpedit.data.templates.VideoTemplate
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

sealed interface TemplatesEvent {
    data class LaunchMediaPicker(val template: VideoTemplate) : TemplatesEvent
    data class NavigateToEditor(val projectId: String) : TemplatesEvent
    data class ShowMessage(val message: String) : TemplatesEvent
}

@HiltViewModel
class TemplatesViewModel @Inject constructor(
    private val templatesRepository: TemplatesRepository,
    private val adsterraManager: AdsterraManager,
    private val projectRepository: ProjectRepository,
    private val mediaInspector: MediaInspector,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val authRepository: AuthRepository,
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(TemplatesUiState())
    val uiState: StateFlow<TemplatesUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<TemplatesEvent>()
    val events = _events.asSharedFlow()

    init {
        loadTemplates()
        viewModelScope.launch {
            templatesRepository.templatesUpdates.collect {
                loadTemplates()
            }
        }
        viewModelScope.launch {
            authRepository.authState.collect { authState ->
                val uid = if (authState is AuthState.Authenticated) authState.profile.uid else null
                _uiState.update { it.copy(currentUserId = uid) }
            }
        }
    }

    fun loadTemplates() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = templatesRepository.getTemplates()
            result.fold(
                onSuccess = { loaded ->
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            templates = loaded,
                            filteredTemplates = applyFilters(
                                templates = loaded,
                                query = current.searchQuery,
                                category = current.selectedCategory
                            ),
                            errorMessage = null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            errorMessage = if (current.templates.isEmpty()) {
                                error.message ?: "Não foi possível carregar os modelos."
                            } else {
                                null
                            }
                        )
                    }
                    if (_uiState.value.templates.isNotEmpty()) {
                        _events.emit(
                            TemplatesEvent.ShowMessage(
                                error.message ?: "Sem conexão para atualizar os modelos."
                            )
                        )
                    }
                }
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { current ->
            current.copy(
                searchQuery = query,
                filteredTemplates = applyFilters(
                    templates = current.templates,
                    query = query,
                    category = current.selectedCategory
                )
            )
        }
    }

    fun onCategorySelected(category: String) {
        _uiState.update { current ->
            current.copy(
                selectedCategory = category,
                filteredTemplates = applyFilters(
                    templates = current.templates,
                    query = current.searchQuery,
                    category = category
                )
            )
        }
    }

    fun openPreview(template: VideoTemplate) {
        _uiState.update { it.copy(selectedTemplateForPreview = template) }
    }

    fun closePreview() {
        _uiState.update { it.copy(selectedTemplateForPreview = null) }
    }

    fun onUseTemplateClicked(template: VideoTemplate, activityContext: Context) {
        if (_uiState.value.isCreatingProject) return
        viewModelScope.launch {
            val openedAd = adsterraManager.openDirectLinkIfAllowed(activityContext)
            if (openedAd) {
                _uiState.update {
                    it.copy(
                        selectedTemplateForPreview = null,
                        pendingTemplateAfterAd = template
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        selectedTemplateForPreview = null,
                        pendingTemplateAfterAd = null
                    )
                }
                _events.emit(TemplatesEvent.LaunchMediaPicker(template))
            }
        }
    }

    fun onAppResumed() {
        val pending = _uiState.value.pendingTemplateAfterAd ?: return
        _uiState.update { it.copy(pendingTemplateAfterAd = null) }
        viewModelScope.launch {
            _events.emit(TemplatesEvent.LaunchMediaPicker(pending))
        }
    }

    fun createProjectFromTemplate(template: VideoTemplate, uris: List<String>) {
        if (uris.isEmpty() || _uiState.value.isCreatingProject) return

        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingProject = true) }
            try {
                val prefs = runCatching {
                    userPreferencesRepository.getSnapshot()
                }.getOrElse { UserPreferences() }

                val projectId = UUID.randomUUID().toString()
                var currentOffsetUs = 0L
                val videoClips = mutableListOf<VideoClip>()
                val (targetWidth, targetHeight) = template.targetDimensions

                for (uriStr in uris) {
                    val parsedUri = Uri.parse(uriStr)
                    if (parsedUri.scheme == "content" || uriStr.startsWith("content://")) {
                        runCatching {
                            context.contentResolver.takePersistableUriPermission(
                                parsedUri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }
                    }

                    val metadata = mediaInspector.inspectMedia(uriStr)
                    val durationUs = metadata?.durationUs?.takeIf { it > 0L } ?: 5_000_000L

                    val clip = VideoClip(
                        id = UUID.randomUUID().toString(),
                        sourceUri = uriStr,
                        startPositionUs = currentOffsetUs,
                        sourceStartUs = 0L,
                        sourceEndUs = durationUs,
                        durationUs = durationUs,
                        playbackSpeed = 1.0f,
                        volume = 1.0f,
                        rotation = metadata?.rotation ?: 0
                    )
                    videoClips.add(clip)
                    currentOffsetUs += durationUs
                }

                val tracks = listOf(
                    TimelineTrack(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        type = TrackType.VIDEO,
                        name = "Vídeo 1",
                        clips = videoClips,
                        isMuted = false,
                        isVisible = true,
                        volume = 1.0f,
                        order = 0
                    )
                )

                val newProject = Project(
                    id = projectId,
                    name = template.title,
                    thumbnail = uris.firstOrNull(),
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                    durationUs = currentOffsetUs,
                    width = targetWidth,
                    height = targetHeight,
                    frameRate = template.fps,
                    aspectRatio = template.aspectRatioFloat,
                    tracks = tracks,
                    exportSettings = ExportSettings(
                        format = "mp4",
                        resolution = template.resolution,
                        frameRate = template.fps,
                        bitrate = prefs.defaultBitrateMbps.coerceIn(5, 100) * 1000,
                        codec = prefs.defaultCodec,
                        watermarkEnabled = false,
                        aiUpscalingEnabled = false,
                        opticalFlowEnabled = false
                    )
                )

                projectRepository.createProject(newProject)
                _events.emit(TemplatesEvent.NavigateToEditor(projectId))
            } catch (_: Exception) {
                _events.emit(TemplatesEvent.ShowMessage("Não foi possível criar o projeto a partir do modelo."))
            } finally {
                _uiState.update { it.copy(isCreatingProject = false) }
            }
        }
    }

    private fun applyFilters(
        templates: List<VideoTemplate>,
        query: String,
        category: String
    ): List<VideoTemplate> {
        val normalizedQuery = query.trim().lowercase(Locale.ROOT)
        val filterByCategory = category != TemplateCategories.ALL

        return templates.filter { item ->
            val matchesCategory = !filterByCategory ||
                item.category.equals(category, ignoreCase = true)

            val matchesQuery = normalizedQuery.isEmpty() ||
                item.title.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                item.description.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                item.category.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                item.authorName.lowercase(Locale.ROOT).contains(normalizedQuery)

            matchesCategory && matchesQuery
        }
    }

    fun deleteTemplate(template: VideoTemplate) {
        viewModelScope.launch {
            val result = templatesRepository.deleteTemplate(template.id)
            result.fold(
                onSuccess = {
                    _events.emit(TemplatesEvent.ShowMessage("Modelo excluído com sucesso."))
                    if (_uiState.value.selectedTemplateForPreview?.id == template.id) {
                        closePreview()
                    }
                },
                onFailure = { error ->
                    _events.emit(TemplatesEvent.ShowMessage(error.message ?: "Não foi possível excluir o modelo."))
                }
            )
        }
    }
}
