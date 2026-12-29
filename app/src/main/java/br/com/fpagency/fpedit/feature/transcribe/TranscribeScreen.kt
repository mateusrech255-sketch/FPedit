package br.com.fpagency.fpedit.feature.transcribe

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import br.com.fpagency.fpedit.core.designsystem.theme.LocalMorphicEnabled
import br.com.fpagency.fpedit.core.morphic.components.MorphicSnackbarHost
import br.com.fpagency.fpedit.core.morphic.context.MorphicContentType
import br.com.fpagency.fpedit.core.morphic.context.MorphicEditingState
import br.com.fpagency.fpedit.core.morphic.context.MorphicScreenKind
import br.com.fpagency.fpedit.core.morphic.context.MorphicTaskComplexity
import br.com.fpagency.fpedit.core.morphic.context.ProvideMorphicContext
import br.com.fpagency.fpedit.core.morphic.theme.Morphic

@Composable
fun TranscribeScreen(
    onNavigateBack: () -> Unit,
    onNavigateToEditor: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TranscribeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var editingSegment by remember { mutableStateOf<TranscribedSegmentItem?>(null) }

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedbackMessage()
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.transcribeVideoUri(uri.toString())
        }
    }

    val saveTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.saveTranscriptToUri(uri)
        }
    }

    editingSegment?.let { segment ->
        EditSegmentDialog(
            segment = segment,
            onDismiss = { editingSegment = null },
            onSave = { newText ->
                viewModel.updateSegmentText(segment.id, newText)
                editingSegment = null
            }
        )
    }

    val morphicEnabled = LocalMorphicEnabled.current
    ProvideMorphicContext(
        screen = MorphicScreenKind.Transcribe,
        editingState = if (uiState.isTranscribing) MorphicEditingState.HeavyProcessing else MorphicEditingState.Browsing,
        contentType = MorphicContentType.Subtitles,
        taskComplexity = if (uiState.isTranscribing) MorphicTaskComplexity.Critical else MorphicTaskComplexity.Medium,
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
        topBar = {
            TranscribeTopBar(
                hasSource = uiState.hasSource,
                isTranscribing = uiState.isTranscribing,
                onBackClick = {
                    if (uiState.isTranscribing) {
                        viewModel.cancelTranscription()
                    }
                    onNavigateBack()
                },
                onChangeVideoClick = {
                    videoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                    )
                }
            )
        },
        bottomBar = {
            if (!uiState.isTranscribing && uiState.segments.isNotEmpty()) {
                TranscribeBottomActionBar(
                    isCreatingProject = uiState.isCreatingProject,
                    onCopyAll = {
                        val text = viewModel.buildExportableText()
                        if (text.isNotBlank()) {
                            copyToClipboard(context, "Transcrição FPEdit", text)
                            viewModel.notifyCopied()
                        }
                    },
                    onSaveTxt = {
                        val baseName = uiState.sourceTitle
                            .substringBeforeLast('.')
                            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                            .ifBlank { "transcricao" }
                        saveTxtLauncher.launch("${baseName}_transcricao.txt")
                    },
                    onShare = {
                        val text = viewModel.buildExportableText()
                        if (text.isNotBlank()) {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Transcrição: ${uiState.sourceTitle}")
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(
                                Intent.createChooser(sendIntent, "Compartilhar transcrição")
                            )
                        }
                    },
                    onOpenInEditor = {
                        viewModel.openInEditorWithSubtitles(onNavigateToEditor)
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
                .imePadding()
        ) {
            when {
                !uiState.hasSource && !uiState.isTranscribing -> {
                    TranscribePickerSection(
                        selectedLanguage = uiState.language,
                        recentVideoProjects = uiState.recentVideoProjects,
                        onLanguageSelected = { viewModel.setLanguage(it) },
                        onPickVideoFromGallery = {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        onSelectProject = { project ->
                            viewModel.transcribeProject(project)
                        }
                    )
                }

                uiState.isTranscribing -> {
                    TranscribeProgressSection(
                        title = uiState.sourceTitle,
                        thumbnailUri = uiState.sourceThumbnailUri,
                        durationUs = uiState.sourceDurationUs,
                        progressMessage = uiState.progressMessage,
                        onCancel = { viewModel.cancelTranscription() }
                    )
                }

                uiState.segments.isEmpty() -> {
                    TranscribeErrorSection(
                        title = uiState.sourceTitle,
                        thumbnailUri = uiState.sourceThumbnailUri,
                        durationUs = uiState.sourceDurationUs,
                        errorMessage = uiState.errorMessage ?: "Não foi possível transcrever este vídeo.",
                        selectedLanguage = uiState.language,
                        onLanguageSelected = { viewModel.setLanguage(it) },
                        onRetry = { viewModel.retryTranscription() },
                        onChooseAnother = { viewModel.clearSource() }
                    )
                }

                else -> {
                    TranscribeResultSection(
                        uiState = uiState,
                        onViewModeChange = { viewModel.setViewMode(it) },
                        onIncludeTimestampsChange = { viewModel.setIncludeTimestamps(it) },
                        onSearchQueryChange = { viewModel.setSearchQuery(it) },
                        onFullTextChange = { viewModel.updateFullText(it) },
                        onEditSegment = { editingSegment = it },
                        onCopySegment = { seg ->
                            val formatted = if (uiState.includeTimestamps) {
                                "[${TranscribeViewModel.formatTimestampMs(seg.startMs)} - ${TranscribeViewModel.formatTimestampMs(seg.endMs)}] ${seg.text.trim()}"
                            } else {
                                seg.text.trim()
                            }
                            copyToClipboard(context, "Trecho transcrito", formatted)
                            viewModel.notifyCopied("Trecho copiado.")
                        }
                    )
                }
            }
        }
    }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}
