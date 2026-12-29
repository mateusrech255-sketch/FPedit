package br.com.fpagency.fpedit.feature.audioconvert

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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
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
fun AudioConvertScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AudioConvertViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopPreviewPlayback()
        }
    }

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedbackMessage()
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        uri?.let { viewModel.selectVideoUri(it.toString()) }
    }

    val saveCopyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { uri: Uri? ->
        uri?.let { viewModel.saveCopyToUri(it) }
    }

    val morphicEnabled = LocalMorphicEnabled.current
    ProvideMorphicContext(
        screen = MorphicScreenKind.AudioConvert,
        editingState = if (uiState.isConverting) MorphicEditingState.HeavyProcessing else MorphicEditingState.Browsing,
        contentType = MorphicContentType.Audio,
        taskComplexity = if (uiState.isConverting) MorphicTaskComplexity.Critical else MorphicTaskComplexity.Medium,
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
            AudioConvertTopBar(
                hasSource = uiState.hasSource,
                isConverting = uiState.isConverting,
                onBackClick = {
                    viewModel.stopPreviewPlayback()
                    if (uiState.isConverting) {
                        viewModel.cancelConversion()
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
            if (uiState.hasSource && !uiState.isConverting) {
                AudioConvertBottomBar(
                    selectedFormat = uiState.selectedFormat,
                    hasResult = uiState.result != null,
                    onConvertClick = { viewModel.startConversion() }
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
            if (!uiState.hasSource) {
                AudioConvertPickerSection(
                    recentVideoProjects = uiState.recentVideoProjects,
                    onPickVideoFromGallery = {
                        videoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    onSelectProject = { project ->
                        viewModel.selectProject(project)
                    }
                )
            } else {
                AudioConvertWorkspace(
                    uiState = uiState,
                    onSelectFormat = { viewModel.selectFormat(it) },
                    onSelectBitrate = { viewModel.setBitrateKbps(it) },
                    onSelectSampleRate = { viewModel.setSampleRate(it) },
                    onSelectChannelCount = { viewModel.setChannelCount(it) },
                    onOutputNameChange = { viewModel.setOutputName(it) },
                    onCancelConversion = { viewModel.cancelConversion() },
                    onTogglePreview = { viewModel.togglePreviewPlayback() },
                    onSaveCopy = {
                        val res = uiState.result ?: return@AudioConvertWorkspace
                        saveCopyLauncher.launch(res.displayName)
                    },
                    onShareResult = {
                        val res = uiState.result ?: return@AudioConvertWorkspace
                        val audioUri = res.outputUri.toUri()
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = res.format.mimeType
                            putExtra(Intent.EXTRA_STREAM, audioUri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(
                            Intent.createChooser(shareIntent, "Compartilhar áudio (${res.format.label})")
                        )
                    }
                )
            }
        }
    }
    }
}
