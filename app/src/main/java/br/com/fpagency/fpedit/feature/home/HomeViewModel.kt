package br.com.fpagency.fpedit.feature.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.fpagency.fpedit.core.auth.AuthRepository
import br.com.fpagency.fpedit.core.auth.AuthState
import br.com.fpagency.fpedit.core.auth.UserProfile
import br.com.fpagency.fpedit.data.inbox.InboxRepository
import br.com.fpagency.fpedit.data.media.MediaInspector
import br.com.fpagency.fpedit.data.preferences.UserPreferences
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import br.com.fpagency.fpedit.data.preferences.formattedPlanBadge
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val projectRepository: ProjectRepository,
    private val mediaInspector: MediaInspector,
    @param:ApplicationContext private val context: Context,
    private val userPreferencesRepository: UserPreferencesRepository,
    authRepository: AuthRepository,
    private val inboxRepository: InboxRepository
) : ViewModel() {

    val authProfile: StateFlow<UserProfile?> = authRepository.authState
        .map { state -> (state as? AuthState.Authenticated)?.profile }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = (authRepository.authState.value as? AuthState.Authenticated)?.profile
        )

    val hasUnreadInbox: StateFlow<Boolean> = inboxRepository.observeUnreadCount()
        .map { count -> count > 0 }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    val localAvatarUri: StateFlow<String?> = userPreferencesRepository.userPreferences
        .map { it.avatarUri }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val effectiveAvatarUri: StateFlow<String?> = combine(authProfile, localAvatarUri) { profile, local ->
        profile?.effectivePhotoUrl ?: local
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = (authRepository.authState.value as? AuthState.Authenticated)?.profile?.effectivePhotoUrl
    )

    val subscriptionPlan: StateFlow<String> = userPreferencesRepository.userPreferences
        .map { it.subscriptionPlan }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = "free"
        )

    val subscriptionPlanBadge: StateFlow<String> = userPreferencesRepository.userPreferences
        .map { it.formattedPlanBadge() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = "PRO"
        )

    val creditsBalance: StateFlow<Int> = userPreferencesRepository.userPreferences
        .map { it.creditsBalance }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    val isSubscriptionAdmin: StateFlow<Boolean> = userPreferencesRepository.userPreferences
        .map { it.isSubscriptionAdmin || it.subscriptionPlan.equals("admin", ignoreCase = true) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    val projects: StateFlow<List<Project>> = projectRepository.getAllProjects()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _navigateToEditor = MutableSharedFlow<String>()
    val navigateToEditor = _navigateToEditor.asSharedFlow()

    private val _navigateToEditorWithTool = MutableSharedFlow<Pair<String, String?>>()
    val navigateToEditorWithTool = _navigateToEditorWithTool.asSharedFlow()

    init {
        viewModelScope.launch {
            authRepository.authState
                .map { state -> (state as? AuthState.Authenticated)?.profile?.uid }
                .distinctUntilChanged()
                .collect { uid ->
                    if (!uid.isNullOrBlank()) {
                        inboxRepository.refreshAvisos()
                    }
                }
        }
    }

    fun createNewProject(uris: List<String>, initialTool: String? = null) {
        viewModelScope.launch {
            val prefs = try {
                userPreferencesRepository.getSnapshot()
            } catch (_: Exception) {
                UserPreferences()
            }
            val projectId = UUID.randomUUID().toString()
            var currentOffsetUs = 0L
            val videoClips = mutableListOf<VideoClip>()
            var projectWidth = 1080
            var projectHeight = 1920

            for (uriStr in uris) {
                val parsedUri = Uri.parse(uriStr)
                if ((parsedUri.scheme == "content") || uriStr.startsWith("content://")) {
                    try {
                        context.contentResolver.takePersistableUriPermission(
                            parsedUri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    } catch (_: Exception) {}
                }

                val metadata = mediaInspector.inspectMedia(uriStr)
                val durationUs = metadata?.durationUs?.takeIf { it > 0 } ?: 5_000_000L

                if (metadata != null) {
                    if (projectWidth == 1080 && metadata.width > 0) projectWidth = metadata.width
                    if (projectHeight == 1920 && metadata.height > 0) projectHeight = metadata.height
                }

                val clip = VideoClip(
                    id = UUID.randomUUID().toString(),
                    sourceUri = uriStr,
                    startPositionUs = currentOffsetUs,
                    sourceStartUs = 0L,
                    sourceEndUs = durationUs,
                    durationUs = durationUs,
                    playbackSpeed = 1.0f,
                    volume = 1.0f,
                    rotation = metadata?.rotation ?: 0,
                    isImage = metadata?.isImage == true,
                    sourceWidth = metadata?.width ?: 0,
                    sourceHeight = metadata?.height ?: 0
                )
                videoClips.add(clip)
                currentOffsetUs += durationUs
            }

            val tracks = if (videoClips.isNotEmpty()) {
                listOf(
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
            } else {
                emptyList()
            }

            val resolvedAspectRatio = when (prefs.defaultAspectRatio) {
                "9:16" -> 9f / 16f
                "16:9" -> 16f / 9f
                "1:1" -> 1f
                else -> projectWidth.toFloat() / projectHeight.toFloat()
            }

            val newProject = Project(
                id = projectId,
                name = "Meu Projeto",
                thumbnail = uris.firstOrNull(),
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                durationUs = currentOffsetUs,
                width = projectWidth,
                height = projectHeight,
                frameRate = prefs.defaultFrameRate,
                aspectRatio = resolvedAspectRatio,
                tracks = tracks,
                exportSettings = ExportSettings(
                    format = "mp4",
                    resolution = prefs.defaultResolution,
                    frameRate = prefs.defaultFrameRate,
                    bitrate = prefs.defaultBitrateMbps.coerceIn(5, 100) * 1000,
                    codec = prefs.defaultCodec,
                    watermarkEnabled = false,
                    aiUpscalingEnabled = false,
                    opticalFlowEnabled = false
                )
            )
            projectRepository.createProject(newProject)
            _navigateToEditorWithTool.emit(projectId to initialTool)
            _navigateToEditor.emit(projectId)
        }
    }

    fun duplicateProject(projectId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            projectRepository.duplicateProject(projectId)
        }
    }

    fun renameProject(projectId: String, newName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            projectRepository.renameProject(projectId, newName)
        }
    }

    fun deleteProjects(projectIds: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            projectIds.forEach { projectId ->
                projectRepository.deleteProject(projectId)
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            projectRepository.deleteProject(projectId)
        }
    }
}

