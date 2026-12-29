package br.com.fpagency.fpedit.feature.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.fpagency.fpedit.core.designsystem.theme.LocalMorphicEnabled
import br.com.fpagency.fpedit.core.morphic.components.MorphicSnackbarHost
import br.com.fpagency.fpedit.core.morphic.context.MorphicContentType
import br.com.fpagency.fpedit.core.morphic.context.MorphicEditingState
import br.com.fpagency.fpedit.core.morphic.context.MorphicScreenKind
import br.com.fpagency.fpedit.core.morphic.context.MorphicTaskComplexity
import br.com.fpagency.fpedit.core.morphic.context.ProvideMorphicContext
import br.com.fpagency.fpedit.core.morphic.editor.MorphicExportInterface
import br.com.fpagency.fpedit.core.morphic.theme.Morphic
import br.com.fpagency.fpedit.data.templates.PublishTemplateState
import br.com.fpagency.fpedit.domain.export.ExportState

/**
 * Tela de Exportação em Tema Escuro (#121212).
 * Integra Scaffold, ExportTopBar, seletores de configurações (Resolução, FPS, Bitrate, Codec, Formato),
 * SizeEstimatorCard, opção de publicar como modelo (estilo CapCut), botão "Iniciar Exportação",
 * ExportProgressOverlay, ExportSuccessDialog e PublishTemplateDialog.
 */
@Composable
fun ExportScreen(
    projectId: String,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateHome: () -> Unit = {},
    viewModel: ExportViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(projectId) {
        if (uiState.project == null || uiState.project?.id != projectId) {
            viewModel.loadProject(projectId)
        }
    }

    LaunchedEffect(uiState.exportState) {
        val state = uiState.exportState
        if (state is ExportState.Failed) {
            snackbarHostState.showSnackbar(
                message = "Erro na exportação: ${state.errorMessage}"
            )
        }
    }

    LaunchedEffect(uiState.publishState) {
        if (uiState.publishState is PublishTemplateState.Success) {
            snackbarHostState.showSnackbar(
                message = "Modelo publicado na aba Modelos!"
            )
        }
    }

    val morphicEnabled = LocalMorphicEnabled.current
    val isExportRunning = uiState.exportState is ExportState.Exporting ||
        uiState.exportState is ExportState.Validating
    val exportProgress = (uiState.exportState as? ExportState.Exporting)?.progress

    ProvideMorphicContext(
        screen = MorphicScreenKind.Export,
        editingState = if (isExportRunning) MorphicEditingState.HeavyProcessing else MorphicEditingState.Browsing,
        contentType = MorphicContentType.Video,
        taskComplexity = MorphicTaskComplexity.Critical,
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
            ExportTopBar(onBackClick = onNavigateBack)
        },
        bottomBar = {
            val buttonLabel = if (uiState.publishAfterExport) {
                "Exportar e Publicar Modelo"
            } else {
                "Iniciar Exportação"
            }
            if (morphicEnabled) {
                MorphicExportInterface(
                    buttonText = buttonLabel,
                    summaryText = "Codificação em andamento (${uiState.settings.resolution.uppercase()} • ${uiState.settings.frameRate}fps)",
                    isExporting = isExportRunning,
                    enabled = uiState.project != null && !isExportRunning,
                    progress = exportProgress,
                    leadingIcon = Icons.Default.FileDownload,
                    onStartExport = { viewModel.startExport() },
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0B0C10))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.8.dp)
                            .background(Color(0xFF191B23))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Button(
                            onClick = { viewModel.startExport() },
                            enabled = uiState.project != null && !isExportRunning,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF00D8F5),
                                contentColor = Color(0xFF061318),
                                disabledContainerColor = Color(0xFF1E222E),
                                disabledContentColor = Color(0xFF6B7280)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileDownload,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = buttonLabel,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            uiState.project?.let { proj ->
                Text(
                    text = proj.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }

            ResolutionSelector(
                selectedResolution = uiState.settings.resolution,
                onResolutionSelected = { viewModel.updateResolution(it) }
            )

            FrameRateSelector(
                selectedFrameRate = uiState.settings.frameRate,
                onFrameRateSelected = { viewModel.updateFrameRate(it) }
            )

            BitrateSlider(
                bitrateMbps = uiState.settings.bitrate,
                onBitrateChanged = { viewModel.updateBitrate(it) }
            )

            CodecSelector(
                selectedCodec = uiState.settings.codec,
                onCodecSelected = { viewModel.updateCodec(it) }
            )

            FormatSelector(
                selectedFormat = uiState.settings.format,
                onFormatSelected = { viewModel.updateFormat(it) }
            )

            SizeEstimatorCard(
                estimatedSizeFormatted = uiState.estimatedSizeFormatted
            )

            PublishAsTemplateOptionCard(
                enabled = uiState.publishAfterExport,
                selectedFormat = uiState.settings.format,
                onToggle = viewModel::togglePublishAfterExport
            )

            Spacer(modifier = Modifier.height(6.dp))
        }

        ExportProgressOverlay(
            exportState = uiState.exportState,
            onCancelExport = { viewModel.cancelExport() }
        )

        val currentExportState = uiState.exportState
        if (currentExportState is ExportState.Completed) {
            if (uiState.isPublishSheetVisible) {
                val proj = uiState.project
                PublishTemplateDialog(
                    templateTitle = uiState.templateTitle,
                    templateDescription = uiState.templateDescription,
                    templateCategory = uiState.templateCategory,
                    aspectRatioLabel = proj?.let { ExportViewModel.resolveAspectRatioLabel(it) } ?: "9:16",
                    durationSeconds = ((proj?.durationUs ?: 15_000_000L) / 1_000_000L).toInt().coerceAtLeast(1),
                    clipsCount = proj?.let { ExportViewModel.resolveClipsCount(it) } ?: 1,
                    resolution = uiState.settings.resolution,
                    fps = uiState.settings.frameRate,
                    currentUser = uiState.currentUser,
                    publishState = uiState.publishState,
                    onTitleChange = viewModel::updateTemplateTitle,
                    onDescriptionChange = viewModel::updateTemplateDescription,
                    onCategorySelected = viewModel::updateTemplateCategory,
                    onPublishClick = viewModel::publishAsTemplate,
                    onDismiss = viewModel::dismissPublishTemplateSheet
                )
            } else {
                ExportSuccessDialog(
                    outputUriString = currentExportState.outputUriString,
                    publishState = uiState.publishState,
                    qualitySummary = "${uiState.settings.resolution.uppercase()} • ${uiState.settings.frameRate}fps • Salvo na Galeria",
                    onBackToEditor = {
                        viewModel.cancelExport()
                        onNavigateBack()
                    },
                    onOpenVideo = { uriString ->
                        try {
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(Uri.parse(uriString), "video/*")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(intent)
                        } catch (_: Exception) {
                        }
                    },
                    onShareToApp = { targetPackage ->
                        shareExportedVideo(
                            context = context,
                            outputUriString = currentExportState.outputUriString,
                            targetPackage = targetPackage,
                            onMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                        )
                    },
                    onPublishAsTemplate = viewModel::openPublishTemplateSheet,
                    onNavigateHome = {
                        viewModel.cancelExport()
                        onNavigateHome()
                    }
                )
            }
        }
    }
    }
}

private fun shareExportedVideo(
    context: Context,
    outputUriString: String,
    targetPackage: String?,
    onMessage: (String) -> Unit
) {
    runCatching {
        val uri = Uri.parse(outputUriString)
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "video/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (targetPackage != null) {
            val directed = Intent(baseIntent).setPackage(targetPackage)
            if (directed.resolveActivity(context.packageManager) != null) {
                context.startActivity(directed)
                return
            }
            if (targetPackage == "com.zhiliaoapp.musically") {
                val alt = Intent(baseIntent).setPackage("com.ss.android.ugc.trill")
                if (alt.resolveActivity(context.packageManager) != null) {
                    context.startActivity(alt)
                    return
                }
            }
        }
        context.startActivity(Intent.createChooser(baseIntent, "Compartilhar vídeo"))
    }.onFailure {
        onMessage("Não foi possível abrir o compartilhamento.")
    }
}

