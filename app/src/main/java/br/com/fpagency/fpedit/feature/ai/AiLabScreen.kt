package br.com.fpagency.fpedit.feature.ai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.fpagency.fpedit.core.designsystem.theme.LocalMorphicEnabled
import br.com.fpagency.fpedit.core.morphic.context.MorphicContentType
import br.com.fpagency.fpedit.core.morphic.context.MorphicEditingState
import br.com.fpagency.fpedit.core.morphic.context.MorphicScreenKind
import br.com.fpagency.fpedit.core.morphic.context.MorphicTaskComplexity
import br.com.fpagency.fpedit.core.morphic.context.ProvideMorphicContext
import br.com.fpagency.fpedit.core.morphic.theme.Morphic
import br.com.fpagency.fpedit.data.subscription.formatPlanDisplayName

@Composable
fun AiLabScreen(
    onNavigateToEditor: (String) -> Unit,
    onNavigateToTranscribe: () -> Unit,
    onNavigateToAudioConvert: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    initialToolToOpen: AiToolId? = null,
    onInitialToolConsumed: () -> Unit = {},
    creditsBalance: Int = 0,
    subscriptionPlan: String = "free",
    isSubscriptionAdmin: Boolean = false,
    onNavigateToSubscription: () -> Unit = {},
    viewModel: AiLabViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingPickerAction by remember { mutableStateOf<AiMediaPickerAction?>(null) }

    LaunchedEffect(initialToolToOpen) {
        if (initialToolToOpen != null) {
            viewModel.onToolClicked(initialToolToOpen)
            onInitialToolConsumed()
        }
    }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris: List<Uri> ->
        val action = pendingPickerAction
        pendingPickerAction = null
        if (action != null && uris.isNotEmpty()) {
            viewModel.onMediaPicked(
                action = action,
                uris = uris.map { it.toString() }
            )
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is AiLabEvent.LaunchMultipleMediaPicker -> {
                    pendingPickerAction = event.action
                    val mediaType = when {
                        event.videosOnly -> ActivityResultContracts.PickVisualMedia.VideoOnly
                        event.imagesOnly -> ActivityResultContracts.PickVisualMedia.ImageOnly
                        else -> ActivityResultContracts.PickVisualMedia.ImageAndVideo
                    }
                    mediaPickerLauncher.launch(PickVisualMediaRequest(mediaType))
                }
                is AiLabEvent.NavigateToEditor -> onNavigateToEditor(event.projectId)
                AiLabEvent.NavigateToTranscribe -> onNavigateToTranscribe()
                AiLabEvent.NavigateToAudioConvert -> onNavigateToAudioConvert()
                is AiLabEvent.ShowMessage -> onShowMessage(event.message)
            }
        }
    }

    val morphicEnabled = LocalMorphicEnabled.current
    ProvideMorphicContext(
        screen = MorphicScreenKind.AiLab,
        editingState = if (uiState.isProcessing) MorphicEditingState.HeavyProcessing else MorphicEditingState.Browsing,
        contentType = MorphicContentType.AiGeneration,
        taskComplexity = if (uiState.isProcessing) MorphicTaskComplexity.Critical else MorphicTaskComplexity.Medium,
    ) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (morphicEnabled) Morphic.palette.canvas else AiStudioBg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AiLabTopBar(
                creditsBalance = creditsBalance,
                isAdmin = isSubscriptionAdmin,
                onPlansClick = onNavigateToSubscription
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AiLabCreditsStrip(
                    planName = formatPlanDisplayName(subscriptionPlan),
                    creditsBalance = creditsBalance,
                    isAdmin = isSubscriptionAdmin,
                    onPlansClick = onNavigateToSubscription
                )

                AutoCutHeroBanner(
                    onStartAutoCut = { viewModel.onToolClicked(AiToolId.AUTOCUT) }
                )

                AiCategoryChipsRow(
                    selectedCategory = uiState.selectedCategory,
                    onCategorySelected = viewModel::selectCategory
                )

                AiToolsBentoGrid(
                    tools = uiState.filteredTools,
                    onToolClick = viewModel::onToolClicked
                )

                RecentProjectsAiSection(
                    projects = uiState.recentProjects,
                    onEnhanceProject = { project ->
                        viewModel.onToolClicked(AiToolId.QUALITY_ENHANCER)
                        viewModel.applyQualityEnhancerToRecentProject(project)
                    },
                    onReframeProject = { project ->
                        viewModel.onToolClicked(AiToolId.SMART_REFRAME)
                        viewModel.applySmartReframeToRecentProject(project)
                    },
                    onCaptionProject = { project ->
                        viewModel.applyAutoCaptionsToRecentProject(project)
                    }
                )

                Spacer(modifier = Modifier.height(22.dp))
            }
        }

        // Modais interativos e Overlays de cada ferramenta de IA renderizados por CIMA do conteúdo
        when (uiState.activeDialogTool) {
            AiToolId.AUTOCUT -> {
                AutoCutStudioDialog(
                    selectedStyle = uiState.selectedAutoCutStyle,
                    includeSfx = uiState.includeAutoCutSfx,
                    onSelectStyle = viewModel::selectAutoCutStyle,
                    onToggleSfx = viewModel::toggleAutoCutSfx,
                    onConfirmPickMedia = viewModel::requestAutoCutMedia,
                    onDismiss = viewModel::dismissDialog
                )
            }

            AiToolId.AUTO_CAPTIONS -> {
                AutoCaptionsStudioDialog(
                    selectedTemplateId = uiState.selectedCaptionTemplateId,
                    selectedLanguage = uiState.selectedCaptionLanguage,
                    removeFillerWords = uiState.removeFillerWords,
                    recentProjects = uiState.recentProjects,
                    onSelectTemplate = viewModel::selectCaptionTemplate,
                    onSelectLanguage = viewModel::selectCaptionLanguage,
                    onToggleRemoveFiller = viewModel::toggleRemoveFillerWords,
                    onPickVideo = viewModel::requestAutoCaptionsMedia,
                    onApplyToRecentProject = viewModel::applyAutoCaptionsToRecentProject,
                    onDismiss = viewModel::dismissDialog
                )
            }

            AiToolId.SCRIPT_WRITER -> {
                AiScriptWriterDialog(
                    topic = uiState.scriptTopic,
                    selectedFormat = uiState.selectedScriptFormat,
                    selectedTone = uiState.selectedScriptTone,
                    generatedScripts = uiState.generatedScripts,
                    selectedScriptIndex = uiState.selectedScriptIndex,
                    onTopicChange = viewModel::updateScriptTopic,
                    onSelectFormat = viewModel::selectScriptFormat,
                    onSelectTone = viewModel::selectScriptTone,
                    onGenerateClick = viewModel::generateScripts,
                    onSelectScriptIndex = viewModel::selectGeneratedScriptIndex,
                    onCopyScript = { script ->
                        copyTextToClipboard(context, script.toFormattedClipboardText())
                        onShowMessage("Roteiro copiado para a área de transferência!")
                    },
                    onSendToTts = viewModel::sendSelectedScriptToTts,
                    onOpenTeleprompter = viewModel::openTeleprompterWithSelectedScript,
                    onUseInEditor = viewModel::requestMediaForSelectedScript,
                    onDismiss = viewModel::dismissDialog
                )
            }

            AiToolId.TELEPROMPTER -> {
                TeleprompterStudioDialog(
                    initialText = uiState.teleprompterText,
                    onDismiss = viewModel::dismissDialog
                )
            }

            AiToolId.TEXT_TO_SPEECH -> {
                AiTextToSpeechDialog(
                    ttsText = uiState.ttsText,
                    selectedVoicePreset = uiState.selectedVoicePreset,
                    generateCaptions = uiState.generateCaptionsForTts,
                    recentProjects = uiState.recentProjects,
                    onTextChange = viewModel::updateTtsText,
                    onSelectVoicePreset = viewModel::selectVoicePreset,
                    onToggleCaptions = viewModel::toggleGenerateCaptionsForTts,
                    onSynthesizeAndPickMedia = viewModel::synthesizeTtsAndPickMedia,
                    onApplyToRecentProject = viewModel::applyTtsToRecentProject,
                    onDismiss = viewModel::dismissDialog
                )
            }

            AiToolId.QUALITY_ENHANCER -> {
                AiQualityEnhancerDialog(
                    selectedMode = uiState.selectedEnhancerMode,
                    enableSmooth60Fps = uiState.enableSmooth60Fps,
                    recentProjects = uiState.recentProjects,
                    onSelectMode = viewModel::selectEnhancerMode,
                    onToggleSmooth60Fps = viewModel::toggleSmooth60Fps,
                    onPickMedia = viewModel::requestQualityEnhancerMedia,
                    onApplyToRecentProject = viewModel::applyQualityEnhancerToRecentProject,
                    onDismiss = viewModel::dismissDialog
                )
            }

            AiToolId.SMART_REFRAME -> {
                SmartReframeDialog(
                    selectedTarget = uiState.selectedReframeTarget,
                    selectedBlurLevel = uiState.selectedReframeBlurLevel,
                    recentProjects = uiState.recentProjects,
                    onSelectTarget = viewModel::selectReframeTarget,
                    onSelectBlurLevel = viewModel::selectReframeBlurLevel,
                    onPickMedia = viewModel::requestSmartReframeMedia,
                    onApplyToRecentProject = viewModel::applySmartReframeToRecentProject,
                    onDismiss = viewModel::dismissDialog
                )
            }

            AiToolId.IMAGE_GENERATOR -> {
                ImageGenerationDialog(
                    prompt = uiState.mediaGenerationPrompt,
                    onPromptChange = viewModel::updateMediaGenerationPrompt,
                    selectedAspectRatio = uiState.selectedImageAspectRatio,
                    onSelectAspectRatio = viewModel::selectImageAspectRatio,
                    imageUri = uiState.mediaGenerationImageUri,
                    onPickImageClick = viewModel::requestImageReferencePhoto,
                    onClearImageClick = viewModel::clearMediaReferenceImage,
                    onGenerate = { promptText -> viewModel.generateImage(promptText) },
                    onExtend = { promptText -> viewModel.extendGeneratedImage(promptText) },
                    canExtend = uiState.lastGeneratedInteractionId != null || uiState.mediaGenerationImageUri != null,
                    onDownload = viewModel::downloadGeneratedImage,
                    onShare = {
                        val path = uiState.generatedMediaFilePath
                        if (!path.isNullOrBlank()) {
                            shareImageFile(
                                context = context,
                                filePath = path,
                                onError = onShowMessage
                            )
                        }
                    },
                    onEdit = viewModel::editGeneratedImage,
                    onDismiss = viewModel::dismissDialog,
                    generatedImagePath = uiState.generatedMediaFilePath,
                    errorMessage = uiState.mediaGenerationError,
                    onUpgradeClick = {
                        viewModel.dismissDialog()
                        onNavigateToSubscription()
                    }
                )
            }
            AiToolId.VIDEO_GENERATOR -> {
                VideoGenerationDialog(
                    prompt = uiState.mediaGenerationPrompt,
                    onPromptChange = viewModel::updateMediaGenerationPrompt,
                    selectedAspectRatio = uiState.selectedVideoAspectRatio,
                    onSelectAspectRatio = viewModel::selectVideoAspectRatio,
                    imageUri = uiState.mediaGenerationImageUri,
                    onPickImageClick = viewModel::requestVideoBasePhoto,
                    onClearImageClick = viewModel::clearMediaReferenceImage,
                    onGenerate = { promptText -> viewModel.generateVideo(promptText) },
                    onExtend = { promptText -> viewModel.extendGeneratedVideo(promptText) },
                    canExtend = uiState.lastGeneratedInteractionId != null,
                    onDownload = viewModel::downloadGeneratedVideo,
                    onShare = {
                        val path = uiState.generatedMediaFilePath
                        if (!path.isNullOrBlank()) {
                            shareVideoFile(
                                context = context,
                                filePath = path,
                                onError = onShowMessage
                            )
                        }
                    },
                    onEdit = viewModel::editGeneratedVideo,
                    onDismiss = viewModel::dismissDialog,
                    generatedVideoPath = uiState.generatedMediaFilePath,
                    errorMessage = uiState.mediaGenerationError,
                    onUpgradeClick = {
                        viewModel.dismissDialog()
                        onNavigateToSubscription()
                    }
                )
            }
            AiToolId.VIDEO_TRANSCRIBE,
            AiToolId.AUDIO_EXTRACTOR,
            null -> Unit
        }

        if (uiState.isProcessing) {
            AiProcessingDialog(
                title = uiState.processingTitle,
                status = uiState.processingStatus
            )
        }
    }
    }
}

private fun copyTextToClipboard(context: Context, text: String) {
    runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Roteiro FPedit IA", text))
    }
}

private fun shareImageFile(
    context: Context,
    filePath: String,
    onError: (String) -> Unit
) {
    runCatching {
        val file = File(filePath)
        if (!file.exists()) {
            onError("Arquivo de imagem não encontrado.")
            return
        }
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val mimeType = when (file.extension.lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            else -> "image/png"
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, contentUri)
            clipData = ClipData.newRawUri("Imagem FPedit IA", contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Compartilhar imagem"))
    }.onFailure {
        onError("Não foi possível compartilhar a imagem.")
    }
}

private fun shareVideoFile(
    context: Context,
    filePath: String,
    onError: (String) -> Unit
) {
    runCatching {
        val file = File(filePath)
        if (!file.exists()) {
            onError("Arquivo de vídeo não encontrado.")
            return
        }
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val mimeType = when (file.extension.lowercase()) {
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            else -> "video/mp4"
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, contentUri)
            clipData = ClipData.newRawUri("Vídeo FPedit IA", contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Compartilhar vídeo"))
    }.onFailure {
        onError("Não foi possível compartilhar o vídeo.")
    }
}
