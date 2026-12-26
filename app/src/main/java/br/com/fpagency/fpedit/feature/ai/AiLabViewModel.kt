package br.com.fpagency.fpedit.feature.ai

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import br.com.fpagency.fpedit.data.media.AudioToolsRepository
import br.com.fpagency.fpedit.data.media.MediaInspector
import br.com.fpagency.fpedit.data.preferences.UserPreferences
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.AutoCaptionConfig
import br.com.fpagency.fpedit.domain.model.CanvasBackground
import br.com.fpagency.fpedit.domain.model.CanvasBackgroundType
import br.com.fpagency.fpedit.domain.model.CaptionLanguage
import br.com.fpagency.fpedit.domain.model.CaptionSourceType
import br.com.fpagency.fpedit.domain.model.CaptionTemplateCatalog
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class AiLabViewModel @Inject constructor(
    private val projectRepository: ProjectRepository,
    private val mediaInspector: MediaInspector,
    private val audioToolsRepository: AudioToolsRepository,
    private val aiVoiceSynthesizer: AiVoiceSynthesizer,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val geminiImageGenerator: GeminiImageGenerator,
    private val geminiVideoGenerator: GeminiVideoGenerator,
    private val geminiScriptGenerator: GeminiScriptGenerator,
    private val smartReframeAnalyzer: SmartReframeAnalyzer,
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiLabUiState())
    val uiState: StateFlow<AiLabUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AiLabEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<AiLabEvent> = _events.asSharedFlow()

    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO

    init {
        viewModelScope.launch {
            projectRepository.getAllProjects().collect { projects ->
                _uiState.update { it.copy(recentProjects = projects.take(8)) }
            }
        }
    }

    fun selectCategory(category: AiToolCategory) {
        _uiState.update { current ->
            val filtered = if (category == AiToolCategory.ALL) {
                current.tools
            } else {
                current.tools.filter { it.category == category }
            }
            current.copy(
                selectedCategory = category,
                filteredTools = filtered
            )
        }
    }

    fun onToolClicked(toolId: AiToolId) {
        when (toolId) {
            AiToolId.VIDEO_TRANSCRIBE -> {
                _events.tryEmit(AiLabEvent.NavigateToTranscribe)
            }
            AiToolId.AUDIO_EXTRACTOR -> {
                _events.tryEmit(AiLabEvent.NavigateToAudioConvert)
            }
            AiToolId.SCRIPT_WRITER -> {
                _uiState.update { current ->
                    current.copy(
                        activeDialogTool = toolId,
                        isProcessing = true,
                        processingTitle = "Gerando Roteiros",
                        processingStatus = "Conectando ao Gemini AI..."
                    )
                }

                viewModelScope.launch {
                    val current = _uiState.value
                    val initialScripts = current.generatedScripts.ifEmpty {
                        geminiScriptGenerator.generateScripts(
                            rawTopic = current.scriptTopic,
                            format = current.selectedScriptFormat,
                            tone = current.selectedScriptTone
                        )
                    }
                    
                    _uiState.update { 
                        it.copy(
                            generatedScripts = initialScripts,
                            isProcessing = false
                        )
                    }
                }
            }
            AiToolId.IMAGE_GENERATOR -> {
                _uiState.update {
                    it.copy(
                        activeDialogTool = toolId,
                        generatedMediaFilePath = null,
                        mediaGenerationImageUri = null,
                        lastGeneratedInteractionId = null,
                        mediaGenerationError = null
                    )
                }
            }
            AiToolId.VIDEO_GENERATOR -> {
                _uiState.update {
                    it.copy(
                        activeDialogTool = toolId,
                        generatedMediaFilePath = null,
                        mediaGenerationImageUri = null,
                        lastGeneratedInteractionId = null,
                        mediaGenerationError = null
                    )
                }
            }
            else -> {
                _uiState.update { it.copy(activeDialogTool = toolId) }
            }
        }
    }

    fun dismissDialog() {
        if (_uiState.value.isProcessing) return
        _uiState.update { it.copy(activeDialogTool = null) }
    }

    // --- CONFIGURAÇÕES AUTOCUT ---
    fun selectAutoCutStyle(style: AutoCutStylePreset) {
        _uiState.update { it.copy(selectedAutoCutStyle = style) }
    }

    fun toggleAutoCutSfx(enabled: Boolean) {
        _uiState.update { it.copy(includeAutoCutSfx = enabled) }
    }

    fun requestAutoCutMedia() {
        _uiState.update { it.copy(activeDialogTool = null) }
        _events.tryEmit(AiLabEvent.LaunchMultipleMediaPicker(AiMediaPickerAction.AUTOCUT))
    }

    // --- CONFIGURAÇÕES LEGENDAS IA ---
    fun selectCaptionTemplate(templateId: String) {
        _uiState.update { it.copy(selectedCaptionTemplateId = templateId) }
    }

    fun selectCaptionLanguage(language: CaptionLanguage) {
        _uiState.update { it.copy(selectedCaptionLanguage = language) }
    }

    fun toggleRemoveFillerWords(enabled: Boolean) {
        _uiState.update { it.copy(removeFillerWords = enabled) }
    }

    fun requestAutoCaptionsMedia() {
        _uiState.update { it.copy(activeDialogTool = null) }
        _events.tryEmit(
            AiLabEvent.LaunchMultipleMediaPicker(
                action = AiMediaPickerAction.AUTO_CAPTIONS,
                videosOnly = true
            )
        )
    }

    fun applyAutoCaptionsToRecentProject(sourceProject: Project) {
        if (_uiState.value.isProcessing) return
        viewModelScope.launch {
            val state = _uiState.value
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingTitle = "Legendando Projeto com IA",
                    processingStatus = "Reconhecendo falas em ${sourceProject.name}..."
                )
            }

            try {
                val captionConfig = AutoCaptionConfig(
                    source = CaptionSourceType.ALL,
                    language = state.selectedCaptionLanguage,
                    templateId = state.selectedCaptionTemplateId,
                    removeFillerWords = state.removeFillerWords,
                    dynamicWordHighlight = true
                )
                val captionResult = audioToolsRepository.generateAutoSubtitles(
                    project = sourceProject,
                    config = captionConfig
                ) { progressMsg ->
                    _uiState.update { it.copy(processingStatus = progressMsg) }
                }

                val newProjectId = UUID.randomUUID().toString()
                val baseTracks = sourceProject.tracks
                    .filterNot { it.type == TrackType.SUBTITLE }
                    .map { track ->
                        track.copy(
                            id = UUID.randomUUID().toString(),
                            projectId = newProjectId
                        )
                    }
                    .toMutableList()

                if (captionResult.clips.isNotEmpty()) {
                    baseTracks.add(
                        TimelineTrack(
                            id = UUID.randomUUID().toString(),
                            projectId = newProjectId,
                            type = TrackType.SUBTITLE,
                            name = "Legendas IA",
                            clips = captionResult.clips,
                            isMuted = false,
                            isVisible = true,
                            volume = 1.0f,
                            order = 4
                        )
                    )
                }

                val captionedProject = sourceProject.copy(
                    id = newProjectId,
                    name = "${sourceProject.name} · Legendas IA",
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                    tracks = baseTracks
                )

                projectRepository.createProject(captionedProject)
                _uiState.update { it.copy(activeDialogTool = null) }
                if (captionResult.clips.isEmpty()) {
                    _events.emit(
                        AiLabEvent.ShowMessage(
                            captionResult.message
                                ?: "Nenhuma fala detectada automaticamente. Você pode ajustar no editor."
                        )
                    )
                }
                _events.emit(AiLabEvent.NavigateToEditor(newProjectId))
            } catch (_: Exception) {
                _events.emit(AiLabEvent.ShowMessage("Não foi possível gerar legendas para este projeto."))
            } finally {
                _uiState.update { it.copy(isProcessing = false) }
            }
        }
    }

    // --- CONFIGURAÇÕES ROTEIRO & GANCHOS IA ---
    fun updateScriptTopic(topic: String) {
        _uiState.update { it.copy(scriptTopic = topic.take(120)) }
    }

    fun selectScriptFormat(format: AiScriptFormat) {
        _uiState.update { it.copy(selectedScriptFormat = format) }
    }

    fun selectScriptTone(tone: AiScriptTone) {
        _uiState.update { it.copy(selectedScriptTone = tone) }
    }

    fun selectGeneratedScriptIndex(index: Int) {
        _uiState.update { current ->
            if (index in current.generatedScripts.indices) {
                current.copy(selectedScriptIndex = index)
            } else {
                current
            }
        }
    }

    fun generateScripts() {
        _uiState.update { 
            it.copy(
                isProcessing = true,
                processingTitle = "Gerando Roteiros",
                processingStatus = "Gerando opções com Gemini AI..."
            )
        }

        viewModelScope.launch {
            val current = _uiState.value
            val scripts = geminiScriptGenerator.generateScripts(
                rawTopic = current.scriptTopic,
                format = current.selectedScriptFormat,
                tone = current.selectedScriptTone
            )
            
            _uiState.update { 
                it.copy(
                    generatedScripts = scripts,
                    selectedScriptIndex = 0,
                    isProcessing = false
                )
            }
        }
    }

    fun sendSelectedScriptToTts() {
        val current = _uiState.value
        val script = current.generatedScripts.getOrNull(current.selectedScriptIndex) ?: return
        _uiState.update {
            it.copy(
                ttsText = script.fullNarrationText,
                activeDialogTool = AiToolId.TEXT_TO_SPEECH
            )
        }
    }

    fun openTeleprompterWithSelectedScript() {
        val current = _uiState.value
        val script = current.generatedScripts.getOrNull(current.selectedScriptIndex)
        _uiState.update {
            it.copy(
                teleprompterText = script?.fullNarrationText ?: it.teleprompterText,
                activeDialogTool = AiToolId.TELEPROMPTER
            )
        }
    }

    fun requestMediaForSelectedScript() {
        val current = _uiState.value
        if (current.generatedScripts.isEmpty()) return
        _uiState.update { it.copy(activeDialogTool = null) }
        _events.tryEmit(AiLabEvent.LaunchMultipleMediaPicker(AiMediaPickerAction.SCRIPT_PROJECT))
    }

    // --- CONFIGURAÇÕES TEXTO EM VOZ IA (TTS) ---
    fun updateTtsText(text: String) {
        _uiState.update { it.copy(ttsText = text.take(900)) }
    }

    fun selectVoicePreset(preset: AiVoicePreset) {
        _uiState.update { it.copy(selectedVoicePreset = preset) }
    }

    fun toggleGenerateCaptionsForTts(enabled: Boolean) {
        _uiState.update { it.copy(generateCaptionsForTts = enabled) }
    }

    fun synthesizeTtsAndPickMedia() {
        val state = _uiState.value
        val cleanText = state.ttsText.trim()
        if (cleanText.isEmpty()) {
            _events.tryEmit(AiLabEvent.ShowMessage("Digite ou gere um roteiro para criar a narração IA."))
            return
        }
        if (state.isProcessing) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingTitle = "Gerando Narração Neural",
                    processingStatus = "Sintetizando voz (${state.selectedVoicePreset.label})..."
                )
            }

            val result = aiVoiceSynthesizer.synthesizeToWav(cleanText, state.selectedVoicePreset)
            result.fold(
                onSuccess = { wavFile ->
                    _uiState.update {
                        it.copy(
                            isProcessing = false,
                            activeDialogTool = null,
                            synthesizedVoiceFilePath = wavFile.absolutePath
                        )
                    }
                    _events.emit(
                        AiLabEvent.LaunchMultipleMediaPicker(AiMediaPickerAction.TTS_VOICEOVER_PROJECT)
                    )
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isProcessing = false) }
                    _events.emit(
                        AiLabEvent.ShowMessage(
                            error.message ?: "Não foi possível sintetizar a voz neste dispositivo."
                        )
                    )
                }
            )
        }
    }

    fun applyTtsToRecentProject(project: Project) {
        val state = _uiState.value
        val cleanText = state.ttsText.trim()
        if (cleanText.isEmpty()) {
            _events.tryEmit(AiLabEvent.ShowMessage("Digite um texto antes de aplicar a narração."))
            return
        }
        if (state.isProcessing) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingTitle = "Aplicando Narração IA",
                    processingStatus = "Sintetizando voz e alinhando legendas..."
                )
            }

            val result = aiVoiceSynthesizer.synthesizeToWav(cleanText, state.selectedVoicePreset)
            result.fold(
                onSuccess = { wavFile ->
                    val newProjectId = createVoiceoverEnhancedProjectCopy(
                        sourceProject = project,
                        wavFile = wavFile,
                        narrationText = cleanText,
                        includeCaptions = state.generateCaptionsForTts
                    )
                    _uiState.update {
                        it.copy(
                            isProcessing = false,
                            activeDialogTool = null,
                            synthesizedVoiceFilePath = null
                        )
                    }
                    _events.emit(AiLabEvent.NavigateToEditor(newProjectId))
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isProcessing = false) }
                    _events.emit(
                        AiLabEvent.ShowMessage(
                            error.message ?: "Falha ao gerar narração para o projeto."
                        )
                    )
                }
            )
        }
    }

    // --- CONFIGURAÇÕES MELHORAR QUALIDADE HDR ---
    fun selectEnhancerMode(mode: AiEnhancerMode) {
        _uiState.update { it.copy(selectedEnhancerMode = mode) }
    }

    fun toggleSmooth60Fps(enabled: Boolean) {
        _uiState.update { it.copy(enableSmooth60Fps = enabled) }
    }

    fun requestQualityEnhancerMedia() {
        _uiState.update { it.copy(activeDialogTool = null) }
        _events.tryEmit(AiLabEvent.LaunchMultipleMediaPicker(AiMediaPickerAction.QUALITY_ENHANCER))
    }

    fun applyQualityEnhancerToRecentProject(sourceProject: Project) {
        if (_uiState.value.isProcessing) return
        viewModelScope.launch {
            val state = _uiState.value
            val mode = state.selectedEnhancerMode
            val newProjectId = UUID.randomUUID().toString()
            val targetFps = if (state.enableSmooth60Fps) 60 else sourceProject.frameRate

            val updatedTracks = sourceProject.tracks.map { track ->
                val remappedClips = if (track.type == TrackType.VIDEO) {
                    track.clips.map { clip ->
                        if (clip is VideoClip) {
                            clip.copy(
                                id = UUID.randomUUID().toString(),
                                filterId = mode.filterId ?: clip.filterId,
                                adjustments = mode.adjustments
                            )
                        } else {
                            clip
                        }
                    }
                } else {
                    track.clips
                }
                track.copy(
                    id = UUID.randomUUID().toString(),
                    projectId = newProjectId,
                    clips = remappedClips
                )
            }

            val enhancedProject = sourceProject.copy(
                id = newProjectId,
                name = "${sourceProject.name} · ${mode.label}",
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                frameRate = targetFps,
                tracks = updatedTracks,
                exportSettings = sourceProject.exportSettings.copy(
                    frameRate = targetFps,
                    aiUpscalingEnabled = true,
                    opticalFlowEnabled = state.enableSmooth60Fps
                )
            )

            projectRepository.createProject(enhancedProject)
            _uiState.update { it.copy(activeDialogTool = null) }
            _events.emit(AiLabEvent.NavigateToEditor(newProjectId))
        }
    }

    // --- CONFIGURAÇÕES AUTO ENQUADRAMENTO ---
    fun selectReframeTarget(target: SmartReframeTarget) {
        _uiState.update { it.copy(selectedReframeTarget = target) }
    }

    fun selectReframeBlurLevel(level: Int) {
        _uiState.update { it.copy(selectedReframeBlurLevel = level.coerceIn(1, 4)) }
    }

    fun requestSmartReframeMedia() {
        _uiState.update { it.copy(activeDialogTool = null) }
        _events.tryEmit(AiLabEvent.LaunchMultipleMediaPicker(AiMediaPickerAction.SMART_REFRAME))
    }

    fun applySmartReframeToRecentProject(sourceProject: Project) {
        if (_uiState.value.isProcessing) return
        viewModelScope.launch {
            val state = _uiState.value
            val target = state.selectedReframeTarget
            val blurBg = CanvasBackground(
                type = CanvasBackgroundType.BLUR,
                blurLevel = state.selectedReframeBlurLevel
            )
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingTitle = "Auto Enquadramento IA",
                    processingStatus = "Rastreando sujeito principal para ${target.ratioLabel}..."
                )
            }

            try {
                val newProjectId = UUID.randomUUID().toString()
                val updatedTracks = sourceProject.tracks.map { track ->
                    val remappedClips = if (track.type == TrackType.VIDEO) {
                        track.clips.map { clip ->
                            if (clip is VideoClip) {
                                val reframe = smartReframeAnalyzer.analyzeClip(clip, target.aspectRatioFloat)
                                clip.copy(
                                    id = UUID.randomUUID().toString(),
                                    background = blurBg,
                                    canvasScale = reframe.canvasScale,
                                    canvasOffsetX = reframe.canvasOffsetX,
                                    canvasOffsetY = reframe.canvasOffsetY,
                                    keyframes = reframe.keyframes
                                )
                            } else {
                                clip
                            }
                        }
                    } else {
                        track.clips
                    }
                    track.copy(
                        id = UUID.randomUUID().toString(),
                        projectId = newProjectId,
                        clips = remappedClips
                    )
                }

                val reframedProject = sourceProject.copy(
                    id = newProjectId,
                    name = "${sourceProject.name} (${target.ratioLabel})",
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                    width = target.width,
                    height = target.height,
                    aspectRatio = target.aspectRatioFloat,
                    tracks = updatedTracks,
                    exportSettings = sourceProject.exportSettings.copy(
                        canvasBackground = blurBg
                    )
                )

                projectRepository.createProject(reframedProject)
                _uiState.update { it.copy(activeDialogTool = null) }
                _events.emit(AiLabEvent.NavigateToEditor(newProjectId))
            } catch (_: Exception) {
                _events.emit(AiLabEvent.ShowMessage("Não foi possível re-enquadrar o projeto."))
            } finally {
                _uiState.update { it.copy(isProcessing = false) }
            }
        }
    }

    // --- PROCESSAMENTO DE MÍDIAS SELECIONADAS ---
    fun onMediaPicked(action: AiMediaPickerAction, uris: List<String>) {
        if (uris.isEmpty() || _uiState.value.isProcessing) return

        when (action) {
            AiMediaPickerAction.AUTOCUT -> buildAutoCutProject(uris)
            AiMediaPickerAction.AUTO_CAPTIONS -> buildAutoCaptionedProject(uris)
            AiMediaPickerAction.SCRIPT_PROJECT -> buildScriptGuidedProject(uris)
            AiMediaPickerAction.TTS_VOICEOVER_PROJECT -> buildTtsVoiceoverProject(uris)
            AiMediaPickerAction.QUALITY_ENHANCER -> buildQualityEnhancedProject(uris)
            AiMediaPickerAction.SMART_REFRAME -> buildSmartReframedProject(uris)
            AiMediaPickerAction.ANIMATE_PHOTO,
            AiMediaPickerAction.IMAGE_REFERENCE -> setMediaGenerationImageUri(uris.firstOrNull())
        }
    }

    private fun setMediaGenerationImageUri(uri: String?) {
        _uiState.update { it.copy(mediaGenerationImageUri = uri) }
    }

    private fun buildAutoCutProject(uris: List<String>) {
        viewModelScope.launch {
            val state = _uiState.value
            val style = state.selectedAutoCutStyle
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingTitle = "AutoCut Mágico IA",
                    processingStatus = "Sincronizando cortes, transições e cor (${style.label})..."
                )
            }

            try {
                val prefs = readUserPreferencesSafely()
                val projectId = UUID.randomUUID().toString()
                val (targetW, targetH) = style.targetDimensions
                var offsetUs = 0L
                val videoClips = mutableListOf<VideoClip>()
                val cutPositionsUs = mutableListOf<Long>()

                uris.forEachIndexed { index, uriStr ->
                    persistReadPermission(uriStr)
                    val meta = withContext(ioDispatcher) { mediaInspector.inspectMedia(uriStr) }
                    val rawDurationUs = meta?.durationUs?.takeIf { it > 0L } ?: 4_000_000L
                    val trimmedDurationUs = minOf(rawDurationUs, style.maxClipDurationUs)
                        .coerceAtLeast(1_200_000L)
                    val sourceStartUs = if (rawDurationUs > trimmedDurationUs * 2) {
                        // Pega um trecho central dinâmico quando o vídeo original é longo
                        ((rawDurationUs - trimmedDurationUs) / 4L).coerceAtLeast(0L)
                    } else {
                        0L
                    }

                    val transition = if (index == 0) {
                        null
                    } else {
                        cutPositionsUs.add(offsetUs)
                        style.transitions[(index - 1) % style.transitions.size]
                    }

                    videoClips.add(
                        VideoClip(
                            id = UUID.randomUUID().toString(),
                            sourceUri = uriStr,
                            startPositionUs = offsetUs,
                            sourceStartUs = sourceStartUs,
                            sourceEndUs = sourceStartUs + trimmedDurationUs,
                            durationUs = trimmedDurationUs,
                            playbackSpeed = 1.0f,
                            volume = 1.0f,
                            rotation = meta?.rotation ?: 0,
                            isImage = meta?.isImage == true,
                            filterId = style.filterId,
                            transitionIn = transition,
                            transitionDurationUs = 450_000L,
                            adjustments = style.adjustments
                        )
                    )
                    offsetUs += trimmedDurationUs
                }

                val tracks = mutableListOf(
                    TimelineTrack(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        type = TrackType.VIDEO,
                        name = "Vídeo IA",
                        clips = videoClips,
                        isMuted = false,
                        isVisible = true,
                        volume = 1.0f,
                        order = 0
                    )
                )

                if (state.includeAutoCutSfx && cutPositionsUs.isNotEmpty()) {
                    val sfxFile = runCatching {
                        audioToolsRepository.getOrCreateSfxFile(style.sfxId)
                    }.getOrNull()
                    if (sfxFile != null && sfxFile.exists()) {
                        val sfxUri = Uri.fromFile(sfxFile).toString()
                        val sfxDurUs = audioToolsRepository.builtInSfxCatalog
                            .firstOrNull { it.id == style.sfxId }?.durationUs ?: 550_000L
                        val sfxClips = cutPositionsUs.map { cutPos ->
                            AudioClip(
                                id = UUID.randomUUID().toString(),
                                sourceUri = sfxUri,
                                startPositionUs = (cutPos - 120_000L).coerceAtLeast(0L),
                                sourceStartUs = 0L,
                                sourceEndUs = sfxDurUs,
                                volume = 0.72f,
                                fadeInUs = 0L,
                                fadeOutUs = 80_000L,
                                title = "SFX AutoCut",
                                category = "sfx"
                            )
                        }
                        tracks.add(
                            TimelineTrack(
                                id = UUID.randomUUID().toString(),
                                projectId = projectId,
                                type = TrackType.AUDIO,
                                name = "Efeitos Sonoros IA",
                                clips = sfxClips,
                                isMuted = false,
                                isVisible = true,
                                volume = 1.0f,
                                order = 1
                            )
                        )
                    }
                }

                val project = Project(
                    id = projectId,
                    name = "AutoCut · ${style.label}",
                    thumbnail = uris.firstOrNull(),
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                    durationUs = offsetUs,
                    width = targetW,
                    height = targetH,
                    frameRate = style.targetFps,
                    aspectRatio = style.aspectRatioFloat,
                    tracks = tracks,
                    exportSettings = ExportSettings(
                        format = "mp4",
                        resolution = prefs.defaultResolution,
                        frameRate = style.targetFps,
                        bitrate = prefs.defaultBitrateMbps.coerceIn(5, 100),
                        codec = prefs.defaultCodec,
                        watermarkEnabled = false,
                        aiUpscalingEnabled = true,
                        opticalFlowEnabled = style.targetFps >= 60
                    )
                )

                projectRepository.createProject(project)
                _events.emit(AiLabEvent.NavigateToEditor(projectId))
            } catch (_: Exception) {
                _events.emit(AiLabEvent.ShowMessage("Não foi possível montar o projeto AutoCut."))
            } finally {
                _uiState.update { it.copy(isProcessing = false) }
            }
        }
    }

    private fun buildAutoCaptionedProject(uris: List<String>) {
        viewModelScope.launch {
            val state = _uiState.value
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingTitle = "Gerando Legendas com IA",
                    processingStatus = "Iniciando reconhecimento de voz offline..."
                )
            }

            try {
                val baseProject = createStandardProjectFromUris(
                    uris = uris,
                    projectName = "Legendas IA"
                )

                val captionConfig = AutoCaptionConfig(
                    source = CaptionSourceType.VIDEO,
                    language = state.selectedCaptionLanguage,
                    templateId = state.selectedCaptionTemplateId,
                    removeFillerWords = state.removeFillerWords,
                    dynamicWordHighlight = true
                )

                val captionResult = audioToolsRepository.generateAutoSubtitles(
                    project = baseProject,
                    config = captionConfig
                ) { progressMsg ->
                    _uiState.update { it.copy(processingStatus = progressMsg) }
                }

                val finalProject = if (captionResult.clips.isNotEmpty()) {
                    val subTrack = TimelineTrack(
                        id = UUID.randomUUID().toString(),
                        projectId = baseProject.id,
                        type = TrackType.SUBTITLE,
                        name = "Legendas IA",
                        clips = captionResult.clips,
                        isMuted = false,
                        isVisible = true,
                        volume = 1.0f,
                        order = 4
                    )
                    baseProject.copy(tracks = baseProject.tracks + subTrack)
                } else {
                    baseProject
                }

                projectRepository.createProject(finalProject)
                if (captionResult.clips.isEmpty()) {
                    _events.emit(
                        AiLabEvent.ShowMessage(
                            captionResult.message
                                ?: "Projeto criado. Nenhuma fala detectada automaticamente no áudio."
                        )
                    )
                }
                _events.emit(AiLabEvent.NavigateToEditor(finalProject.id))
            } catch (_: Exception) {
                _events.emit(AiLabEvent.ShowMessage("Erro ao processar legendas automáticas."))
            } finally {
                _uiState.update { it.copy(isProcessing = false) }
            }
        }
    }

    private fun buildScriptGuidedProject(uris: List<String>) {
        viewModelScope.launch {
            val state = _uiState.value
            val script = state.generatedScripts.getOrNull(state.selectedScriptIndex) ?: return@launch
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingTitle = "Montando Storyboard IA",
                    processingStatus = "Sincronizando cenas do roteiro na linha do tempo..."
                )
            }

            try {
                val baseProject = createStandardProjectFromUris(
                    uris = uris,
                    projectName = script.title
                )
                val template = CaptionTemplateCatalog.findById("cyan_dynamic")
                val totalTimelineUs = baseProject.durationUs.coerceAtLeast(3_000_000L)
                val scriptTotalSec = script.totalSeconds.coerceAtLeast(1)

                var cursorUs = 0L
                val guideSubtitles = script.scenes.mapIndexed { idx, scene ->
                    val proportionalUs = if (idx == script.scenes.lastIndex) {
                        (totalTimelineUs - cursorUs).coerceAtLeast(1_000_000L)
                    } else {
                        ((scene.durationSeconds.toDouble() / scriptTotalSec.toDouble()) * totalTimelineUs)
                            .toLong()
                            .coerceAtLeast(1_000_000L)
                    }
                    val clip = SubtitleClip(
                        id = UUID.randomUUID().toString(),
                        text = scene.narration,
                        startPositionUs = cursorUs,
                        durationUs = proportionalUs,
                        fontSize = template.fontSize,
                        color = template.textColor,
                        backgroundColor = template.backgroundColor,
                        isAutoGenerated = true,
                        templateId = template.id,
                        fontFamily = template.fontFamily,
                        highlightColor = template.highlightColor,
                        animation = template.animation,
                        strokeColor = template.strokeColor,
                        words = audioToolsRepository.rebuildProportionalWords(
                            scene.narration,
                            proportionalUs
                        )
                    )
                    cursorUs += proportionalUs
                    clip
                }

                val subTrack = TimelineTrack(
                    id = UUID.randomUUID().toString(),
                    projectId = baseProject.id,
                    type = TrackType.SUBTITLE,
                    name = "Guia de Roteiro IA",
                    clips = guideSubtitles,
                    isMuted = false,
                    isVisible = true,
                    volume = 1.0f,
                    order = 4
                )

                val projectWithScript = baseProject.copy(
                    durationUs = maxOf(baseProject.durationUs, cursorUs),
                    tracks = baseProject.tracks + subTrack
                )
                projectRepository.createProject(projectWithScript)
                _events.emit(AiLabEvent.NavigateToEditor(projectWithScript.id))
            } catch (_: Exception) {
                _events.emit(AiLabEvent.ShowMessage("Não foi possível criar o projeto com o roteiro."))
            } finally {
                _uiState.update { it.copy(isProcessing = false) }
            }
        }
    }

    private fun buildTtsVoiceoverProject(uris: List<String>) {
        viewModelScope.launch {
            val state = _uiState.value
            val wavPath = state.synthesizedVoiceFilePath
            val wavFile = wavPath?.let { File(it) }
            val cleanText = state.ttsText.trim()

            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingTitle = "Sincronizando Narração IA",
                    processingStatus = "Alinhando locução e legendas aos seus clipes..."
                )
            }

            try {
                val baseProject = createStandardProjectFromUris(
                    uris = uris,
                    projectName = "Narração IA"
                )

                if (wavFile == null || !wavFile.exists()) {
                    projectRepository.createProject(baseProject)
                    _events.emit(AiLabEvent.NavigateToEditor(baseProject.id))
                    return@launch
                }

                val newProjectId = createVoiceoverEnhancedProjectCopy(
                    sourceProject = baseProject,
                    wavFile = wavFile,
                    narrationText = cleanText,
                    includeCaptions = state.generateCaptionsForTts,
                    preserveProjectId = true
                )
                _uiState.update { it.copy(synthesizedVoiceFilePath = null) }
                _events.emit(AiLabEvent.NavigateToEditor(newProjectId))
            } catch (_: Exception) {
                _events.emit(AiLabEvent.ShowMessage("Erro ao montar projeto com narração IA."))
            } finally {
                _uiState.update { it.copy(isProcessing = false) }
            }
        }
    }

    private suspend fun createVoiceoverEnhancedProjectCopy(
        sourceProject: Project,
        wavFile: File,
        narrationText: String,
        includeCaptions: Boolean,
        preserveProjectId: Boolean = false
    ): String {
        val targetProjectId = if (preserveProjectId) {
            sourceProject.id
        } else {
            UUID.randomUUID().toString()
        }

        val voiceUri = Uri.fromFile(wavFile).toString()
        val voiceMeta = withContext(ioDispatcher) { mediaInspector.inspectMedia(voiceUri) }
        val estimatedSpeechUs = (narrationText.split(Regex("\\s+")).size * 380_000L)
            .coerceAtLeast(2_000_000L)
        val voiceDurationUs = voiceMeta?.durationUs?.takeIf { it > 0L } ?: estimatedSpeechUs

        val voiceClip = AudioClip(
            id = UUID.randomUUID().toString(),
            sourceUri = voiceUri,
            startPositionUs = 0L,
            sourceStartUs = 0L,
            sourceEndUs = voiceDurationUs,
            volume = 1.0f,
            fadeInUs = 0L,
            fadeOutUs = 0L,
            title = "Narração IA",
            category = "voiceover"
        )

        val remappedTracks = sourceProject.tracks.map { track ->
            track.copy(
                id = if (preserveProjectId) track.id else UUID.randomUUID().toString(),
                projectId = targetProjectId
            )
        }.toMutableList()

        remappedTracks.add(
            TimelineTrack(
                id = UUID.randomUUID().toString(),
                projectId = targetProjectId,
                type = TrackType.AUDIO,
                name = "Narração IA",
                clips = listOf(voiceClip),
                isMuted = false,
                isVisible = true,
                volume = 1.0f,
                order = 1
            )
        )

        if (includeCaptions && narrationText.isNotBlank()) {
            val subtitleClips = buildProportionalSubtitleChunks(
                fullText = narrationText,
                totalDurationUs = voiceDurationUs
            )
            if (subtitleClips.isNotEmpty()) {
                remappedTracks.add(
                    TimelineTrack(
                        id = UUID.randomUUID().toString(),
                        projectId = targetProjectId,
                        type = TrackType.SUBTITLE,
                        name = "Legendas Narração IA",
                        clips = subtitleClips,
                        isMuted = false,
                        isVisible = true,
                        volume = 1.0f,
                        order = 4
                    )
                )
            }
        }

        val finalProject = sourceProject.copy(
            id = targetProjectId,
            name = if (preserveProjectId) sourceProject.name else "${sourceProject.name} · Voz IA",
            updatedAt = System.currentTimeMillis(),
            durationUs = maxOf(sourceProject.durationUs, voiceDurationUs),
            tracks = remappedTracks
        )

        projectRepository.createProject(finalProject)
        return targetProjectId
    }

    private fun buildProportionalSubtitleChunks(
        fullText: String,
        totalDurationUs: Long
    ): List<SubtitleClip> {
        val words = fullText.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()

        val chunks = words.chunked(5)
        val totalChars = chunks.sumOf { chunk -> chunk.sumOf { it.length + 1 } }
            .coerceAtLeast(1)
        val template = CaptionTemplateCatalog.findById("hormozi_yellow")

        var cursorUs = 0L
        return chunks.mapIndexed { idx, chunkWords ->
            val chunkText = chunkWords.joinToString(" ")
            val chunkChars = chunkWords.sumOf { it.length + 1 }
            val chunkDurUs = if (idx == chunks.lastIndex) {
                (totalDurationUs - cursorUs).coerceAtLeast(600_000L)
            } else {
                ((chunkChars.toDouble() / totalChars.toDouble()) * totalDurationUs)
                    .toLong()
                    .coerceAtLeast(600_000L)
            }

            val sub = SubtitleClip(
                id = UUID.randomUUID().toString(),
                text = chunkText,
                startPositionUs = cursorUs,
                durationUs = chunkDurUs,
                fontSize = template.fontSize,
                color = template.textColor,
                backgroundColor = template.backgroundColor,
                isAutoGenerated = true,
                templateId = template.id,
                fontFamily = template.fontFamily,
                highlightColor = template.highlightColor,
                animation = template.animation,
                strokeColor = template.strokeColor,
                words = audioToolsRepository.rebuildProportionalWords(chunkText, chunkDurUs)
            )
            cursorUs += chunkDurUs
            sub
        }
    }

    private fun buildQualityEnhancedProject(uris: List<String>) {
        viewModelScope.launch {
            val state = _uiState.value
            val mode = state.selectedEnhancerMode
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingTitle = "Realce de Qualidade IA",
                    processingStatus = "Aplicando ${mode.label} e calibração HDR..."
                )
            }

            try {
                val baseProject = createStandardProjectFromUris(
                    uris = uris,
                    projectName = "IA · ${mode.label}"
                )
                val targetFps = if (state.enableSmooth60Fps) 60 else baseProject.frameRate

                val enhancedTracks = baseProject.tracks.map { track ->
                    if (track.type == TrackType.VIDEO) {
                        track.copy(
                            clips = track.clips.map { clip ->
                                if (clip is VideoClip) {
                                    clip.copy(
                                        filterId = mode.filterId,
                                        adjustments = mode.adjustments
                                    )
                                } else {
                                    clip
                                }
                            }
                        )
                    } else {
                        track
                    }
                }

                val enhancedProject = baseProject.copy(
                    frameRate = targetFps,
                    tracks = enhancedTracks,
                    exportSettings = baseProject.exportSettings.copy(
                        frameRate = targetFps,
                        aiUpscalingEnabled = true,
                        opticalFlowEnabled = state.enableSmooth60Fps
                    )
                )

                projectRepository.createProject(enhancedProject)
                _events.emit(AiLabEvent.NavigateToEditor(enhancedProject.id))
            } catch (_: Exception) {
                _events.emit(AiLabEvent.ShowMessage("Não foi possível aplicar melhoria de qualidade."))
            } finally {
                _uiState.update { it.copy(isProcessing = false) }
            }
        }
    }

    private fun buildSmartReframedProject(uris: List<String>) {
        viewModelScope.launch {
            val state = _uiState.value
            val target = state.selectedReframeTarget
            val blurBg = CanvasBackground(
                type = CanvasBackgroundType.BLUR,
                blurLevel = state.selectedReframeBlurLevel
            )

            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingTitle = "Auto Enquadramento IA",
                    processingStatus = "Analisando rosto e sujeito para ${target.ratioLabel}..."
                )
            }

            try {
                val baseProject = createStandardProjectFromUris(
                    uris = uris,
                    projectName = "Reframe ${target.ratioLabel}"
                )

                val reframedTracks = baseProject.tracks.map { track ->
                    if (track.type == TrackType.VIDEO) {
                        track.copy(
                            clips = track.clips.map { clip ->
                                if (clip is VideoClip) {
                                    val reframe = smartReframeAnalyzer.analyzeClip(clip, target.aspectRatioFloat)
                                    clip.copy(
                                        background = blurBg,
                                        canvasScale = reframe.canvasScale,
                                        canvasOffsetX = reframe.canvasOffsetX,
                                        canvasOffsetY = reframe.canvasOffsetY,
                                        keyframes = reframe.keyframes
                                    )
                                } else {
                                    clip
                                }
                            }
                        )
                    } else {
                        track
                    }
                }

                val reframedProject = baseProject.copy(
                    width = target.width,
                    height = target.height,
                    aspectRatio = target.aspectRatioFloat,
                    tracks = reframedTracks,
                    exportSettings = baseProject.exportSettings.copy(
                        canvasBackground = blurBg
                    )
                )

                projectRepository.createProject(reframedProject)
                _events.emit(AiLabEvent.NavigateToEditor(reframedProject.id))
            } catch (_: Exception) {
                _events.emit(AiLabEvent.ShowMessage("Não foi possível re-enquadrar as mídias."))
            } finally {
                _uiState.update { it.copy(isProcessing = false) }
            }
        }
    }

    private suspend fun createStandardProjectFromUris(
        uris: List<String>,
        projectName: String
    ): Project {
        val prefs = readUserPreferencesSafely()
        val projectId = UUID.randomUUID().toString()
        var currentOffsetUs = 0L
        var projectWidth = 1080
        var projectHeight = 1920
        val videoClips = mutableListOf<VideoClip>()

        uris.forEachIndexed { idx, uriStr ->
            persistReadPermission(uriStr)
            val meta = withContext(ioDispatcher) { mediaInspector.inspectMedia(uriStr) }
            val durationUs = meta?.durationUs?.takeIf { it > 0L } ?: 5_000_000L

            if (idx == 0 && meta != null && meta.width > 0 && meta.height > 0) {
                projectWidth = meta.width
                projectHeight = meta.height
            }

            videoClips.add(
                VideoClip(
                    id = UUID.randomUUID().toString(),
                    sourceUri = uriStr,
                    startPositionUs = currentOffsetUs,
                    sourceStartUs = 0L,
                    sourceEndUs = durationUs,
                    durationUs = durationUs,
                    playbackSpeed = 1.0f,
                    volume = 1.0f,
                    rotation = meta?.rotation ?: 0,
                    isImage = meta?.isImage == true
                )
            )
            currentOffsetUs += durationUs
        }

        val resolvedAspect = when (prefs.defaultAspectRatio) {
            "9:16" -> 9f / 16f
            "16:9" -> 16f / 9f
            "1:1" -> 1f
            else -> projectWidth.toFloat() / projectHeight.toFloat().coerceAtLeast(1f)
        }

        return Project(
            id = projectId,
            name = projectName,
            thumbnail = uris.firstOrNull(),
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            durationUs = currentOffsetUs,
            width = projectWidth,
            height = projectHeight,
            frameRate = prefs.defaultFrameRate,
            aspectRatio = resolvedAspect,
            tracks = listOf(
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
            ),
            exportSettings = ExportSettings(
                format = "mp4",
                resolution = prefs.defaultResolution,
                frameRate = prefs.defaultFrameRate,
                bitrate = prefs.defaultBitrateMbps.coerceIn(5, 100),
                codec = prefs.defaultCodec,
                watermarkEnabled = false,
                aiUpscalingEnabled = false,
                opticalFlowEnabled = false
            )
        )
    }

    private suspend fun readUserPreferencesSafely(): UserPreferences {
        return runCatching {
            userPreferencesRepository.getSnapshot()
        }.getOrElse { UserPreferences() }
    }

    private fun persistReadPermission(uriStr: String) {
        val parsed = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return
        if (parsed.scheme == "content" || uriStr.startsWith("content://")) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    parsed,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
    }

    fun updateMediaGenerationPrompt(prompt: String) {
        _uiState.update { it.copy(mediaGenerationPrompt = prompt) }
    }

    fun selectImageAspectRatio(aspectRatio: String) {
        _uiState.update { it.copy(selectedImageAspectRatio = aspectRatio) }
    }

    fun selectVideoAspectRatio(aspectRatio: String) {
        _uiState.update { it.copy(selectedVideoAspectRatio = aspectRatio) }
    }

    fun clearMediaReferenceImage() {
        _uiState.update { it.copy(mediaGenerationImageUri = null) }
    }

    fun requestImageReferencePhoto() {
        viewModelScope.launch {
            _events.emit(
                AiLabEvent.LaunchMultipleMediaPicker(
                    action = AiMediaPickerAction.IMAGE_REFERENCE,
                    imagesOnly = true
                )
            )
        }
    }

    fun generateImage(prompt: String) {
        val state = _uiState.value
        val sourceImageUri = state.mediaGenerationImageUri
        if (prompt.isBlank() && sourceImageUri.isNullOrBlank()) return
        val aspectRatio = state.selectedImageAspectRatio
        val isExtendFromPhoto = !sourceImageUri.isNullOrBlank() && prompt.isBlank()

        _uiState.update {
            it.copy(
                isProcessing = true,
                processingTitle = if (isExtendFromPhoto) "Estendendo Foto" else "Gerando Imagem",
                processingStatus = "Conectando ao Gemini Nano Banana ($aspectRatio)...",
                mediaGenerationPrompt = prompt,
                mediaGenerationError = null
            )
        }

        viewModelScope.launch {
            val result = geminiImageGenerator.generateImage(
                prompt = prompt,
                aspectRatio = aspectRatio,
                sourceImageUri = sourceImageUri,
                isExtend = isExtendFromPhoto
            )

            if (result.isSuccess) {
                val media = result.getOrNull()
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        generatedMediaFilePath = media?.filePath,
                        lastGeneratedInteractionId = media?.interactionId,
                        mediaGenerationError = null
                    )
                }
            } else {
                val errorMsg = result.exceptionOrNull()?.message ?: "Erro ao gerar imagem"
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        mediaGenerationError = errorMsg
                    )
                }
                _events.emit(AiLabEvent.ShowMessage(errorMsg))
            }
        }
    }

    fun extendGeneratedImage(prompt: String) {
        val state = _uiState.value
        val interactionId = state.lastGeneratedInteractionId
        val sourceImageUri = state.mediaGenerationImageUri
        if (interactionId == null && sourceImageUri.isNullOrBlank()) return
        val aspectRatio = state.selectedImageAspectRatio

        _uiState.update {
            it.copy(
                isProcessing = true,
                processingTitle = "Estendendo Foto",
                processingStatus = "Expandindo imagem para o formato $aspectRatio...",
                mediaGenerationPrompt = prompt,
                mediaGenerationError = null
            )
        }

        viewModelScope.launch {
            val result = geminiImageGenerator.generateImage(
                prompt = prompt,
                aspectRatio = aspectRatio,
                sourceImageUri = if (interactionId == null) sourceImageUri else null,
                previousInteractionId = interactionId,
                isExtend = true
            )

            if (result.isSuccess) {
                val media = result.getOrNull()
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        generatedMediaFilePath = media?.filePath,
                        lastGeneratedInteractionId = media?.interactionId ?: interactionId,
                        mediaGenerationError = null
                    )
                }
            } else {
                val errorMsg = result.exceptionOrNull()?.message ?: "Erro ao estender imagem"
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        mediaGenerationError = errorMsg
                    )
                }
                _events.emit(AiLabEvent.ShowMessage(errorMsg))
            }
        }
    }

    fun generateVideo(prompt: String) {
        val state = _uiState.value
        val imageUri = state.mediaGenerationImageUri
        if (prompt.isBlank() && imageUri.isNullOrBlank()) return
        val aspectRatio = state.selectedVideoAspectRatio

        _uiState.update {
            it.copy(
                isProcessing = true,
                processingTitle = "Gerando Vídeo",
                processingStatus = "Conectando ao Gemini Omni Flash ($aspectRatio)...",
                mediaGenerationPrompt = prompt,
                mediaGenerationError = null
            )
        }

        viewModelScope.launch {
            val result = geminiVideoGenerator.generateVideo(
                prompt = prompt,
                aspectRatio = aspectRatio,
                sourceImageUri = imageUri
            )

            if (result.isSuccess) {
                val media = result.getOrNull()
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        generatedMediaFilePath = media?.filePath,
                        lastGeneratedInteractionId = media?.interactionId,
                        mediaGenerationError = null
                    )
                }
            } else {
                val errorMsg = result.exceptionOrNull()?.message ?: "Erro ao gerar vídeo"
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        mediaGenerationError = errorMsg
                    )
                }
                _events.emit(AiLabEvent.ShowMessage(errorMsg))
            }
        }
    }

    fun extendGeneratedVideo(prompt: String) {
        val interactionId = _uiState.value.lastGeneratedInteractionId ?: return

        _uiState.update {
            it.copy(
                isProcessing = true,
                processingTitle = "Estendendo Vídeo",
                processingStatus = "Continuando cena com Gemini Omni Flash (+10s)...",
                mediaGenerationPrompt = prompt,
                mediaGenerationError = null
            )
        }

        viewModelScope.launch {
            val result = geminiVideoGenerator.generateVideo(
                prompt = prompt,
                previousInteractionId = interactionId,
                isExtend = true
            )

            if (result.isSuccess) {
                val media = result.getOrNull()
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        generatedMediaFilePath = media?.filePath,
                        lastGeneratedInteractionId = media?.interactionId ?: interactionId,
                        mediaGenerationError = null
                    )
                }
            } else {
                val errorMsg = result.exceptionOrNull()?.message ?: "Erro ao estender vídeo"
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        mediaGenerationError = errorMsg
                    )
                }
                _events.emit(AiLabEvent.ShowMessage(errorMsg))
            }
        }
    }

    fun downloadGeneratedImage() {
        val filePath = _uiState.value.generatedMediaFilePath ?: return
        viewModelScope.launch {
            val savedResult = withContext(Dispatchers.IO) {
                runCatching {
                    val sourceFile = File(filePath)
                    if (!sourceFile.exists()) {
                        error("Arquivo de imagem não encontrado.")
                    }
                    val extension = sourceFile.extension.lowercase().ifBlank { "png" }
                    val mimeType = when (extension) {
                        "jpg", "jpeg" -> "image/jpeg"
                        "webp" -> "image/webp"
                        else -> "image/png"
                    }
                    val displayName = "FPedit_IA_${System.currentTimeMillis()}.$extension"
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                        put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/FPedit")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }

                    val resolver = context.contentResolver
                    val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    val itemUri = resolver.insert(collection, values)
                        ?: error("Não foi possível criar o arquivo na galeria.")

                    try {
                        resolver.openOutputStream(itemUri)?.use { outputStream ->
                            sourceFile.inputStream().use { inputStream ->
                                inputStream.copyTo(outputStream)
                            }
                        } ?: error("Não foi possível gravar a imagem na galeria.")

                        val completedValues = ContentValues().apply {
                            put(MediaStore.Images.Media.IS_PENDING, 0)
                        }
                        resolver.update(itemUri, completedValues, null, null)
                        displayName
                    } catch (e: Exception) {
                        resolver.delete(itemUri, null, null)
                        throw e
                    }
                }
            }

            if (savedResult.isSuccess) {
                _events.emit(AiLabEvent.ShowMessage("Imagem salva na galeria em qualidade original!"))
            } else {
                val errorMsg = savedResult.exceptionOrNull()?.message ?: "Erro ao salvar imagem na galeria."
                _events.emit(AiLabEvent.ShowMessage(errorMsg))
            }
        }
    }

    fun editGeneratedImage() {
        val filePath = _uiState.value.generatedMediaFilePath ?: return
        val promptLabel = _uiState.value.mediaGenerationPrompt
            .trim()
            .take(28)
            .ifBlank { "Imagem IA" }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingTitle = "Abrindo no Editor",
                    processingStatus = "Preparando imagem em qualidade original..."
                )
            }

            try {
                val persistentUri = withContext(Dispatchers.IO) {
                    val sourceFile = File(filePath)
                    if (!sourceFile.exists()) {
                        error("Arquivo de imagem não encontrado.")
                    }
                    val persistentDir = File(context.filesDir, "ai_images").apply { mkdirs() }
                    val extension = sourceFile.extension.lowercase().ifBlank { "png" }
                    val targetFile = File(persistentDir, "ai_img_${UUID.randomUUID()}.$extension")
                    sourceFile.copyTo(targetFile, overwrite = true)
                    Uri.fromFile(targetFile).toString()
                }

                val baseProject = createStandardProjectFromUris(
                    uris = listOf(persistentUri),
                    projectName = "IA · $promptLabel"
                )
                val naturalAspectRatio = if (baseProject.width > 0 && baseProject.height > 0) {
                    baseProject.width.toFloat() / baseProject.height.toFloat()
                } else {
                    baseProject.aspectRatio
                }
                val finalProject = baseProject.copy(aspectRatio = naturalAspectRatio)

                projectRepository.createProject(finalProject)
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        activeDialogTool = null
                    )
                }
                _events.emit(AiLabEvent.NavigateToEditor(finalProject.id))
            } catch (e: Exception) {
                _uiState.update { it.copy(isProcessing = false) }
                _events.emit(
                    AiLabEvent.ShowMessage(
                        e.message ?: "Não foi possível abrir a imagem no editor."
                    )
                )
            }
        }
    }

    fun requestVideoBasePhoto() {
        viewModelScope.launch {
            _events.emit(
                AiLabEvent.LaunchMultipleMediaPicker(
                    action = AiMediaPickerAction.ANIMATE_PHOTO,
                    imagesOnly = true
                )
            )
        }
    }

    fun downloadGeneratedVideo() {
        val filePath = _uiState.value.generatedMediaFilePath ?: return
        viewModelScope.launch {
            val savedResult = withContext(Dispatchers.IO) {
                runCatching {
                    val sourceFile = File(filePath)
                    if (!sourceFile.exists()) {
                        error("Arquivo de vídeo não encontrado.")
                    }
                    val extension = sourceFile.extension.lowercase().ifBlank { "mp4" }
                    val mimeType = when (extension) {
                        "webm" -> "video/webm"
                        "mov" -> "video/quicktime"
                        else -> "video/mp4"
                    }
                    val displayName = "FPedit_IA_${System.currentTimeMillis()}.$extension"
                    val values = ContentValues().apply {
                        put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                        put(MediaStore.Video.Media.MIME_TYPE, mimeType)
                        put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/FPedit")
                        put(MediaStore.Video.Media.IS_PENDING, 1)
                    }

                    val resolver = context.contentResolver
                    val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    val itemUri = resolver.insert(collection, values)
                        ?: error("Não foi possível criar o arquivo de vídeo na galeria.")

                    try {
                        resolver.openOutputStream(itemUri)?.use { outputStream ->
                            sourceFile.inputStream().use { inputStream ->
                                inputStream.copyTo(outputStream)
                            }
                        } ?: error("Não foi possível gravar o vídeo na galeria.")

                        val completedValues = ContentValues().apply {
                            put(MediaStore.Video.Media.IS_PENDING, 0)
                        }
                        resolver.update(itemUri, completedValues, null, null)
                        displayName
                    } catch (e: Exception) {
                        resolver.delete(itemUri, null, null)
                        throw e
                    }
                }
            }

            if (savedResult.isSuccess) {
                _events.emit(AiLabEvent.ShowMessage("Vídeo salvo na galeria em qualidade original!"))
            } else {
                val errorMsg = savedResult.exceptionOrNull()?.message ?: "Erro ao salvar vídeo na galeria."
                _events.emit(AiLabEvent.ShowMessage(errorMsg))
            }
        }
    }

    fun editGeneratedVideo() {
        val filePath = _uiState.value.generatedMediaFilePath ?: return
        val promptLabel = _uiState.value.mediaGenerationPrompt
            .trim()
            .take(28)
            .ifBlank { "Vídeo IA" }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingTitle = "Abrindo no Editor",
                    processingStatus = "Preparando vídeo em qualidade original..."
                )
            }

            try {
                val persistentUri = withContext(Dispatchers.IO) {
                    val sourceFile = File(filePath)
                    if (!sourceFile.exists()) {
                        error("Arquivo de vídeo não encontrado.")
                    }
                    val persistentDir = File(context.filesDir, "ai_videos").apply { mkdirs() }
                    val extension = sourceFile.extension.lowercase().ifBlank { "mp4" }
                    val targetFile = File(persistentDir, "ai_vid_${UUID.randomUUID()}.$extension")
                    sourceFile.copyTo(targetFile, overwrite = true)
                    Uri.fromFile(targetFile).toString()
                }

                val baseProject = createStandardProjectFromUris(
                    uris = listOf(persistentUri),
                    projectName = "IA · $promptLabel"
                )
                val naturalAspectRatio = if (baseProject.width > 0 && baseProject.height > 0) {
                    baseProject.width.toFloat() / baseProject.height.toFloat()
                } else {
                    baseProject.aspectRatio
                }
                val finalProject = baseProject.copy(aspectRatio = naturalAspectRatio)

                projectRepository.createProject(finalProject)
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        activeDialogTool = null
                    )
                }
                _events.emit(AiLabEvent.NavigateToEditor(finalProject.id))
            } catch (e: Exception) {
                _uiState.update { it.copy(isProcessing = false) }
                _events.emit(
                    AiLabEvent.ShowMessage(
                        e.message ?: "Não foi possível abrir o vídeo no editor."
                    )
                )
            }
        }
    }
    
}