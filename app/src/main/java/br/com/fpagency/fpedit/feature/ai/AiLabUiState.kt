package br.com.fpagency.fpedit.feature.ai

import br.com.fpagency.fpedit.domain.model.CaptionLanguage
import br.com.fpagency.fpedit.domain.model.Project

enum class AiMediaPickerAction {
    AUTOCUT,
    AUTO_CAPTIONS,
    SCRIPT_PROJECT,
    TTS_VOICEOVER_PROJECT,
    QUALITY_ENHANCER,
    SMART_REFRAME,
    ANIMATE_PHOTO, // Selecionar foto base para vídeo
    IMAGE_REFERENCE // Selecionar foto base para editar/estender imagem
}

sealed interface AiLabEvent {
    data class LaunchMultipleMediaPicker(
        val action: AiMediaPickerAction,
        val videosOnly: Boolean = false,
        val imagesOnly: Boolean = false
    ) : AiLabEvent

    data class NavigateToEditor(val projectId: String) : AiLabEvent
    data object NavigateToTranscribe : AiLabEvent
    data object NavigateToAudioConvert : AiLabEvent
    data class ShowMessage(val message: String) : AiLabEvent
}

data class AiLabUiState(
    val selectedCategory: AiToolCategory = AiToolCategory.ALL,
    val tools: List<AiToolCardItem> = AiLabCatalog.tools,
    val filteredTools: List<AiToolCardItem> = AiLabCatalog.tools,
    val recentProjects: List<Project> = emptyList(),
    val activeDialogTool: AiToolId? = null,
    val isProcessing: Boolean = false,
    val processingTitle: String = "",
    val processingStatus: String = "",

    // AutoCut IA
    val selectedAutoCutStyle: AutoCutStylePreset = AutoCutStylePreset.KWAI_VIRAL,
    val includeAutoCutSfx: Boolean = true,

    // Legendas Automáticas IA
    val selectedCaptionTemplateId: String = "hormozi_yellow",
    val selectedCaptionLanguage: CaptionLanguage = CaptionLanguage.PT_BR,
    val removeFillerWords: Boolean = true,

    // Roteiro & Ganchos Virais IA
    val scriptTopic: String = "",
    val selectedScriptFormat: AiScriptFormat = AiScriptFormat.HOOK_15S,
    val selectedScriptTone: AiScriptTone = AiScriptTone.VIRAL_DIRECT,
    val generatedScripts: List<GeneratedAiScript> = emptyList(),
    val selectedScriptIndex: Int = 0,

    // Texto em Voz IA (TTS)
    val ttsText: String = "",
    val selectedVoicePreset: AiVoicePreset = AiVoicePreset.NATURAL_BR,
    val generateCaptionsForTts: Boolean = true,
    val synthesizedVoiceFilePath: String? = null,

    // Melhoria de Qualidade & HDR IA
    val selectedEnhancerMode: AiEnhancerMode = AiEnhancerMode.HDR_VIVID,
    val enableSmooth60Fps: Boolean = true,

    // Auto Enquadramento Inteligente
    val selectedReframeTarget: SmartReframeTarget = SmartReframeTarget.VERTICAL_9_16,
    val selectedReframeBlurLevel: Int = 3,

    // Geração de Mídia (Nano Banana / Omni Flash)
    val mediaGenerationPrompt: String = "Um gato fofo explorando o espaco em estilo cinematico 4K",
    val mediaGenerationImageUri: String? = null,
    val generatedMediaFilePath: String? = null,
    val lastGeneratedInteractionId: String? = null,
    val selectedImageAspectRatio: String = "16:9",
    val selectedVideoAspectRatio: String = "16:9",
    val mediaGenerationError: String? = null,

    // Teleprompter Pro
    val teleprompterText: String = ""
)
