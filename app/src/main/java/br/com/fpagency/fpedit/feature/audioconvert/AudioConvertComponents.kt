package br.com.fpagency.fpedit.feature.audioconvert

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import br.com.fpagency.fpedit.core.designsystem.theme.LocalMorphicEnabled
import br.com.fpagency.fpedit.core.morphic.components.MorphicButton
import br.com.fpagency.fpedit.core.morphic.components.MorphicToolbar
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterials
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.fpagency.fpedit.data.media.AudioConversionResult
import br.com.fpagency.fpedit.data.media.AudioOutputFormat
import br.com.fpagency.fpedit.domain.model.Project
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import java.util.Locale

private val ConvertCard = Color(0xFF14161D)
private val ConvertCardAlt = Color(0xFF191C26)
private val ConvertBorder = Color(0xFF232634)
private val ConvertCyan = Color(0xFF00D8F5)
private val ConvertCyanInk = Color(0xFF061318)
private val ConvertMuted = Color(0xFF949BB0)

@Composable
fun AudioConvertTopBar(
    hasSource: Boolean,
    isConverting: Boolean,
    onBackClick: () -> Unit,
    onChangeVideoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(ConvertCard)
                    .border(0.8.dp, ConvertBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Voltar",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Converter em Áudio",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "M4A, AAC, Opus, FLAC, WAV e AMR",
                    color = ConvertMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (hasSource && !isConverting) {
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = ConvertCard,
                border = BorderStroke(0.8.dp, ConvertBorder),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onChangeVideoClick)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        tint = ConvertCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Trocar",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
fun AudioConvertPickerSection(
    recentVideoProjects: List<Project>,
    onPickVideoFromGallery: () -> Unit,
    onSelectProject: (Project) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF13222B), Color(0xFF14161D))
                    )
                )
                .border(1.dp, ConvertCyan.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF00E0FA), Color(0xFF0099FF))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Audiotrack,
                            contentDescription = null,
                            tint = ConvertCyanInk,
                            modifier = Modifier.size(25.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Extraia o áudio em vários codecs",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 22.sp
                        )
                    }
                }

                Text(
                    text = "Converta qualquer vídeo da galeria ou projeto em áudio de alta qualidade escolhendo formato, taxa de bits, amostragem e canais.",
                    color = Color(0xFFB7BECE),
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AudioOutputFormat.entries.forEach { format ->
                        Surface(
                            shape = CircleShape,
                            color = ConvertCardAlt,
                            border = BorderStroke(0.8.dp, ConvertBorder)
                        ) {
                            Text(
                                text = format.label,
                                color = Color(0xFFD5D8E2),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Button(
                    onClick = onPickVideoFromGallery,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ConvertCyan,
                        contentColor = ConvertCyanInk
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VideoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Selecionar Vídeo da Galeria",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        if (recentVideoProjects.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ou converta um projeto recente",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = recentVideoProjects.size.toString(),
                        color = ConvertMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                recentVideoProjects.forEach { project ->
                    AudioConvertRecentProjectCard(
                        project = project,
                        onClick = { onSelectProject(project) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun AudioConvertRecentProjectCard(
    project: Project,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ConvertCard,
        border = BorderStroke(0.8.dp, ConvertBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ConvertCardAlt)
                    .border(0.8.dp, ConvertBorder, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.35f),
                    modifier = Modifier.size(22.dp)
                )
                if (!project.thumbnail.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(project.thumbnail)
                            .decoderFactory(VideoFrameDecoder.Factory())
                            .crossfade(true)
                            .build(),
                        contentDescription = project.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.name,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                val durationStr = remember(project.durationUs) {
                    formatDurationUs(project.durationUs)
                }
                Text(
                    text = "Duração: $durationStr",
                    color = ConvertMuted,
                    fontSize = 12.sp
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Converter projeto em áudio",
                tint = ConvertCyan,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun AudioConvertWorkspace(
    uiState: AudioConvertUiState,
    onSelectFormat: (AudioOutputFormat) -> Unit,
    onSelectBitrate: (Int) -> Unit,
    onSelectSampleRate: (Int) -> Unit,
    onSelectChannelCount: (Int) -> Unit,
    onOutputNameChange: (String) -> Unit,
    onCancelConversion: () -> Unit,
    onTogglePreview: () -> Unit,
    onSaveCopy: () -> Unit,
    onShareResult: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Card do vídeo de origem
        SourceSummaryCard(
            title = uiState.sourceTitle,
            thumbnailUri = uiState.sourceThumbnailUri,
            durationUs = uiState.sourceDurationUs,
            estimatedSize = uiState.estimatedSizeFormatted
        )

        // Progresso ou Resultado ou Erro
        if (uiState.isConverting) {
            ConversionProgressCard(
                progress = uiState.progress,
                progressMessage = uiState.progressMessage,
                onCancel = onCancelConversion
            )
        } else {
            uiState.result?.let { result ->
                ConversionResultCard(
                    result = result,
                    isPlayingPreview = uiState.isPlayingPreview,
                    onTogglePreview = onTogglePreview,
                    onSaveCopy = onSaveCopy,
                    onShare = onShareResult
                )
            }

            uiState.errorMessage?.let { errorMsg ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ConvertCard,
                    border = BorderStroke(0.8.dp, Color(0xFF5A3128)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = Color(0xFFFFB74D),
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = errorMsg,
                            color = Color(0xFFD6DAE6),
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }

        // Seleção de formato / codec
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Formato de codificação",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )

            val formatRows = remember { AudioOutputFormat.entries.chunked(2) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                formatRows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { format ->
                            FormatOptionCard(
                                format = format,
                                selected = format == uiState.selectedFormat,
                                enabled = !uiState.isConverting,
                                onClick = { onSelectFormat(format) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            Text(
                text = uiState.selectedFormat.description,
                color = ConvertMuted,
                fontSize = 12.sp
            )
        }

        // Parâmetros avançados de codificação
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ConvertCard,
            border = BorderStroke(0.8.dp, ConvertBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Parâmetros de áudio",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )

                // Taxa de bits
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Taxa de bits (Bitrate)",
                        color = ConvertMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (uiState.selectedFormat.supportsBitrateSelection) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            uiState.selectedFormat.bitrateOptionsKbps.forEach { kbps ->
                                val selected = kbps == uiState.selectedBitrateKbps
                                EncodeChip(
                                    label = "$kbps kbps",
                                    selected = selected,
                                    enabled = !uiState.isConverting,
                                    onClick = { onSelectBitrate(kbps) }
                                )
                            }
                        }
                    } else {
                        val fixedText = when (uiState.selectedFormat) {
                            AudioOutputFormat.FLAC -> "Compressão sem perda (Lossless)"
                            AudioOutputFormat.WAV_PCM -> "PCM linear sem compressão (16-bit)"
                            AudioOutputFormat.AMR_WB -> "23.85 kbps (padrão AMR-WB)"
                            else -> "Automático"
                        }
                        Text(
                            text = fixedText,
                            color = ConvertCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Taxa de amostragem
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Taxa de amostragem",
                        color = ConvertMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        uiState.selectedFormat.supportedSampleRates.forEach { hz ->
                            val selected = hz == uiState.selectedSampleRate
                            EncodeChip(
                                label = formatSampleRate(hz),
                                selected = selected,
                                enabled = !uiState.isConverting,
                                onClick = { onSelectSampleRate(hz) }
                            )
                        }
                    }
                }

                // Canais
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Canais",
                        color = ConvertMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (uiState.selectedFormat.supportsStereo) {
                            EncodeChip(
                                label = "Estéreo (2.0)",
                                selected = uiState.selectedChannelCount == 2,
                                enabled = !uiState.isConverting,
                                onClick = { onSelectChannelCount(2) }
                            )
                        }
                        EncodeChip(
                            label = "Mono (1.0)",
                            selected = uiState.selectedChannelCount == 1,
                            enabled = !uiState.isConverting,
                            onClick = { onSelectChannelCount(1) }
                        )
                    }
                }

                // Nome do arquivo
                OutlinedTextField(
                    value = uiState.outputName,
                    onValueChange = onOutputNameChange,
                    enabled = !uiState.isConverting,
                    singleLine = true,
                    label = {
                        Text("Nome do arquivo", fontSize = 12.sp)
                    },
                    suffix = {
                        Text(
                            text = ".${uiState.selectedFormat.extension}",
                            color = ConvertCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    },
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ConvertCardAlt,
                        unfocusedContainerColor = ConvertCardAlt,
                        focusedBorderColor = ConvertCyan.copy(alpha = 0.7f),
                        unfocusedBorderColor = ConvertBorder,
                        focusedLabelColor = ConvertCyan,
                        unfocusedLabelColor = ConvertMuted,
                        cursorColor = ConvertCyan
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun SourceSummaryCard(
    title: String,
    thumbnailUri: String?,
    durationUs: Long,
    estimatedSize: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ConvertCard,
        border = BorderStroke(0.8.dp, ConvertBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ConvertCardAlt),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp)
                )
                if (!thumbnailUri.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(thumbnailUri)
                            .decoderFactory(VideoFrameDecoder.Factory())
                            .crossfade(true)
                            .build(),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title.ifBlank { "Vídeo selecionado" },
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (durationUs > 0L) {
                        Text(
                            text = formatDurationUs(durationUs),
                            color = ConvertMuted,
                            fontSize = 11.sp
                        )
                    }
                    Text(
                        text = "• Estimado: $estimatedSize",
                        color = ConvertCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun FormatOptionCard(
    format: AudioOutputFormat,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = if (selected) ConvertCyan.copy(alpha = 0.13f) else ConvertCard,
        border = BorderStroke(
            width = if (selected) 1.3.dp else 0.8.dp,
            color = if (selected) ConvertCyan else ConvertBorder
        ),
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = format.label,
                    color = if (selected) ConvertCyan else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = format.codecBadge,
                    color = ConvertMuted,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (selected) ConvertCyan.copy(alpha = 0.22f) else ConvertCardAlt
            ) {
                Text(
                    text = ".${format.extension.uppercase(Locale.ROOT)}",
                    color = if (selected) ConvertCyan else Color(0xFFBAC0D2),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun EncodeChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        enabled = enabled,
        onClick = onClick,
        label = {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = ConvertCardAlt,
            labelColor = Color(0xFFD5D8E2),
            selectedContainerColor = ConvertCyan.copy(alpha = 0.16f),
            selectedLabelColor = ConvertCyan
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = enabled,
            selected = selected,
            borderColor = ConvertBorder,
            selectedBorderColor = ConvertCyan.copy(alpha = 0.7f)
        )
    )
}

@Composable
private fun ConversionProgressCard(
    progress: Float,
    progressMessage: String,
    onCancel: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ConvertCard,
        border = BorderStroke(0.8.dp, ConvertCyan.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = progressMessage.ifBlank { "Convertendo..." },
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${(progress * 100).toInt().coerceIn(0, 100)}%",
                    color = ConvertCyan,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = ConvertCyan,
                trackColor = ConvertCardAlt,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape)
            )

            OutlinedButton(
                onClick = onCancel,
                border = BorderStroke(1.dp, ConvertBorder),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("Cancelar", color = Color.White, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ConversionResultCard(
    result: AudioConversionResult.Success,
    isPlayingPreview: Boolean,
    onTogglePreview: () -> Unit,
    onSaveCopy: () -> Unit,
    onShare: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF102026),
        border = BorderStroke(1.dp, ConvertCyan.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = ConvertCyan,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Áudio convertido e salvo em Música/FPEdit",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = result.displayName,
                        color = ConvertCyan,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val channelLabel = if (result.channelCount == 1) "Mono" else "Estéreo"
            val bitrateText = if (result.bitrateKbps > 0) " • ${result.bitrateKbps} kbps" else ""
            Text(
                text = "${result.format.label} • ${AudioConvertUiState.formatBytes(result.fileSizeBytes)} • ${AudioConvertUiState.formatDurationMs(result.durationMs)} • ${formatSampleRate(result.sampleRate)} • $channelLabel$bitrateText",
                color = Color(0xFFC8D2E2),
                fontSize = 11.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onTogglePreview,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ConvertCyan,
                        contentColor = ConvertCyanInk
                    ),
                    shape = RoundedCornerShape(11.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                    modifier = Modifier.weight(1.1f)
                ) {
                    Icon(
                        imageVector = if (isPlayingPreview) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isPlayingPreview) "Parar" else "Ouvir",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onSaveCopy,
                    border = BorderStroke(0.9.dp, ConvertCyan.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(11.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Salvar",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onShare,
                    border = BorderStroke(0.9.dp, ConvertCyan.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(11.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 9.dp),
                    modifier = Modifier.weight(1.15f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Enviar",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun AudioConvertBottomBar(
    selectedFormat: AudioOutputFormat,
    hasResult: Boolean,
    onConvertClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (LocalMorphicEnabled.current) {
        MorphicToolbar(
            modifier = modifier,
            docked = true,
            material = MorphicMaterials.Carbon,
        ) {
            MorphicButton(
                text = if (hasResult) {
                    "Converter Novamente (${selectedFormat.label})"
                } else {
                    "Converter para ${selectedFormat.label}"
                },
                leadingIcon = Icons.Rounded.Transform,
                onClick = onConvertClick,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            )
        }
        return
    }

    Surface(
        color = Color(0xFF0D0E13),
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            HorizontalDivider(thickness = 0.8.dp, color = Color(0xFF1B1D26))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Button(
                    onClick = onConvertClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ConvertCyan,
                        contentColor = ConvertCyanInk
                    ),
                    shape = RoundedCornerShape(13.dp),
                    contentPadding = PaddingValues(vertical = 13.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Transform,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (hasResult) {
                            "Converter Novamente (${selectedFormat.label})"
                        } else {
                            "Converter para ${selectedFormat.label}"
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

private fun formatSampleRate(hz: Int): String = when (hz) {
    44100 -> "44.1 kHz"
    48000 -> "48 kHz"
    24000 -> "24 kHz"
    16000 -> "16 kHz"
    else -> "$hz Hz"
}

private fun formatDurationUs(durationUs: Long): String {
    val totalSec = (durationUs / 1_000_000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.ROOT, "%02d:%02d", min, sec)
}
