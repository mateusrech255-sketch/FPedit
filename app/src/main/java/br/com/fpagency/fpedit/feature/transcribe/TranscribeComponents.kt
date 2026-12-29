package br.com.fpagency.fpedit.feature.transcribe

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import br.com.fpagency.fpedit.core.designsystem.theme.LocalMorphicEnabled
import br.com.fpagency.fpedit.core.morphic.components.MorphicButton
import br.com.fpagency.fpedit.core.morphic.components.MorphicToolbar
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterials
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.fpagency.fpedit.domain.model.CaptionLanguage
import br.com.fpagency.fpedit.domain.model.Project
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import java.util.Locale

private val TranscribeCard = Color(0xFF14161D)
private val TranscribeCardAlt = Color(0xFF191C26)
private val TranscribeBorder = Color(0xFF232634)
private val TranscribeCyan = Color(0xFF00D8F5)
private val TranscribeCyanInk = Color(0xFF061318)
private val TranscribeMuted = Color(0xFF949BB0)

private val SupportedTranscribeLanguages = listOf(
    CaptionLanguage.AUTO to "Automático",
    CaptionLanguage.PT_BR to "Português",
    CaptionLanguage.EN_US to "Inglês",
    CaptionLanguage.ES_ES to "Espanhol"
)

@Composable
fun TranscribeTopBar(
    hasSource: Boolean,
    isTranscribing: Boolean,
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
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(TranscribeCard)
                    .border(0.8.dp, TranscribeBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Voltar",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column {
                Text(
                    text = "Transcrever Vídeo",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Áudio para texto editável",
                    color = TranscribeMuted,
                    fontSize = 11.sp
                )
            }
        }

        if (hasSource && !isTranscribing) {
            Surface(
                shape = CircleShape,
                color = TranscribeCard,
                border = BorderStroke(0.8.dp, TranscribeBorder),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onChangeVideoClick)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        tint = TranscribeCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Trocar vídeo",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun TranscribeLanguageRow(
    selectedLanguage: CaptionLanguage,
    onLanguageSelected: (CaptionLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Idioma da fala",
            color = TranscribeMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SupportedTranscribeLanguages.forEach { (language, label) ->
                val selected = language == selectedLanguage
                FilterChip(
                    selected = selected,
                    onClick = { onLanguageSelected(language) },
                    label = {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = TranscribeCardAlt,
                        labelColor = Color(0xFFD5D8E2),
                        selectedContainerColor = TranscribeCyan.copy(alpha = 0.16f),
                        selectedLabelColor = TranscribeCyan
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = TranscribeBorder,
                        selectedBorderColor = TranscribeCyan.copy(alpha = 0.7f)
                    )
                )
            }
        }
    }
}

@Composable
fun TranscribePickerSection(
    selectedLanguage: CaptionLanguage,
    recentVideoProjects: List<Project>,
    onLanguageSelected: (CaptionLanguage) -> Unit,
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
        // Hero Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF13222B), Color(0xFF14161D))
                    )
                )
                .border(1.dp, TranscribeCyan.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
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
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = TranscribeCyanInk,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Transcrever tudo que foi falado em texto",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 22.sp
                        )
                    }
                }

                Text(
                    text = "Escolha um vídeo da galeria ou de seus projetos para extrair toda a fala em texto contínuo ou por trechos com marcação de tempo.",
                    color = Color(0xFFB7BECE),
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )

                TranscribeLanguageRow(
                    selectedLanguage = selectedLanguage,
                    onLanguageSelected = onLanguageSelected
                )

                Button(
                    onClick = onPickVideoFromGallery,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TranscribeCyan,
                        contentColor = TranscribeCyanInk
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
                        text = "Ou transcreva um projeto recente",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${recentVideoProjects.size}",
                        color = TranscribeMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                recentVideoProjects.forEach { project ->
                    TranscribeRecentProjectCard(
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
private fun TranscribeRecentProjectCard(
    project: Project,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = TranscribeCard,
        border = BorderStroke(0.8.dp, TranscribeBorder),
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
                    .background(TranscribeCardAlt)
                    .border(0.8.dp, TranscribeBorder, RoundedCornerShape(10.dp)),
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
                    color = TranscribeMuted,
                    fontSize = 12.sp
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Transcrever projeto",
                tint = TranscribeCyan,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun TranscribeSourceSummaryCard(
    title: String,
    thumbnailUri: String?,
    durationUs: Long,
    detectedLanguage: String?,
    wordCount: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = TranscribeCard,
        border = BorderStroke(0.8.dp, TranscribeBorder),
        modifier = modifier.fillMaxWidth()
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
                    .size(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TranscribeCardAlt),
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (durationUs > 0L) {
                        Text(
                            text = formatDurationUs(durationUs),
                            color = TranscribeMuted,
                            fontSize = 11.sp
                        )
                    }
                    if (wordCount > 0) {
                        Text(
                            text = "• $wordCount palavras",
                            color = TranscribeMuted,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            if (!detectedLanguage.isNullOrBlank()) {
                Surface(
                    shape = CircleShape,
                    color = TranscribeCyan.copy(alpha = 0.14f),
                    border = BorderStroke(0.8.dp, TranscribeCyan.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = detectedLanguage.uppercase(Locale.ROOT),
                        color = TranscribeCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun TranscribeProgressSection(
    title: String,
    thumbnailUri: String?,
    durationUs: Long,
    progressMessage: String,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        TranscribeSourceSummaryCard(
            title = title,
            thumbnailUri = thumbnailUri,
            durationUs = durationUs,
            detectedLanguage = null,
            wordCount = 0
        )

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = TranscribeCard,
            border = BorderStroke(0.8.dp, TranscribeBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(TranscribeCyan.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = TranscribeCyan,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Text(
                    text = "Transcrevendo áudio...",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = progressMessage.ifBlank { "Analisando áudio do vídeo..." },
                    color = TranscribeMuted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )

                LinearProgressIndicator(
                    color = TranscribeCyan,
                    trackColor = TranscribeCardAlt,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                )

                OutlinedButton(
                    onClick = onCancel,
                    border = BorderStroke(1.dp, TranscribeBorder),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Cancelar",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun TranscribeErrorSection(
    title: String,
    thumbnailUri: String?,
    durationUs: Long,
    errorMessage: String,
    selectedLanguage: CaptionLanguage,
    onLanguageSelected: (CaptionLanguage) -> Unit,
    onRetry: () -> Unit,
    onChooseAnother: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TranscribeSourceSummaryCard(
            title = title,
            thumbnailUri = thumbnailUri,
            durationUs = durationUs,
            detectedLanguage = null,
            wordCount = 0
        )

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = TranscribeCard,
            border = BorderStroke(0.8.dp, Color(0xFF47312A)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = Color(0xFFFFB74D),
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Transcrição indisponível",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = errorMessage,
                    color = Color(0xFFD0D4E2),
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )

                TranscribeLanguageRow(
                    selectedLanguage = selectedLanguage,
                    onLanguageSelected = onLanguageSelected
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onChooseAnother,
                        border = BorderStroke(1.dp, TranscribeBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Outro Vídeo",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TranscribeCyan,
                            contentColor = TranscribeCyanInk
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Tentar de novo",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TranscribeResultSection(
    uiState: TranscribeUiState,
    onViewModeChange: (TranscribeViewMode) -> Unit,
    onIncludeTimestampsChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onFullTextChange: (String) -> Unit,
    onEditSegment: (TranscribedSegmentItem) -> Unit,
    onCopySegment: (TranscribedSegmentItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TranscribeSourceSummaryCard(
            title = uiState.sourceTitle,
            thumbnailUri = uiState.sourceThumbnailUri,
            durationUs = uiState.sourceDurationUs,
            detectedLanguage = uiState.detectedLanguage,
            wordCount = uiState.wordCount
        )

        // Mode switcher + Timestamp toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(TranscribeCard)
                    .border(0.8.dp, TranscribeBorder, RoundedCornerShape(12.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ModePill(
                    label = "Texto Completo",
                    selected = uiState.viewMode == TranscribeViewMode.FULL_TEXT,
                    onClick = { onViewModeChange(TranscribeViewMode.FULL_TEXT) }
                )
                ModePill(
                    label = "Por Trechos (${uiState.segments.size})",
                    selected = uiState.viewMode == TranscribeViewMode.SEGMENTS,
                    onClick = { onViewModeChange(TranscribeViewMode.SEGMENTS) }
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (uiState.includeTimestamps) TranscribeCyan.copy(alpha = 0.16f) else TranscribeCard,
                border = BorderStroke(
                    0.8.dp,
                    if (uiState.includeTimestamps) TranscribeCyan.copy(alpha = 0.7f) else TranscribeBorder
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onIncludeTimestampsChange(!uiState.includeTimestamps) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.includeTimestamps) Icons.Rounded.Check else Icons.Rounded.Schedule,
                        contentDescription = "Incluir tempos na exportação",
                        tint = if (uiState.includeTimestamps) TranscribeCyan else TranscribeMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Tempos",
                        color = if (uiState.includeTimestamps) TranscribeCyan else TranscribeMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (uiState.viewMode == TranscribeViewMode.FULL_TEXT) {
            OutlinedTextField(
                value = uiState.fullText,
                onValueChange = onFullTextChange,
                placeholder = {
                    Text(
                        text = "O texto transcrito aparecerá aqui...",
                        color = TranscribeMuted
                    )
                },
                textStyle = TextStyle(
                    color = Color.White,
                    fontSize = 15.sp,
                    lineHeight = 23.sp
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = TranscribeCard,
                    unfocusedContainerColor = TranscribeCard,
                    focusedBorderColor = TranscribeCyan.copy(alpha = 0.7f),
                    unfocusedBorderColor = TranscribeBorder,
                    cursorColor = TranscribeCyan
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = 8.dp)
            )
        } else {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChange,
                singleLine = true,
                placeholder = {
                    Text(
                        text = "Buscar palavra ou frase...",
                        color = TranscribeMuted,
                        fontSize = 13.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = TranscribeMuted,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Limpar busca",
                                tint = TranscribeMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                },
                textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = TranscribeCard,
                    unfocusedContainerColor = TranscribeCard,
                    focusedBorderColor = TranscribeCyan.copy(alpha = 0.7f),
                    unfocusedBorderColor = TranscribeBorder,
                    cursorColor = TranscribeCyan
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            val query = uiState.searchQuery.trim()
            val filteredSegments = remember(uiState.segments, query) {
                if (query.isBlank()) {
                    uiState.segments
                } else {
                    uiState.segments.filter { it.text.contains(query, ignoreCase = true) }
                }
            }

            if (filteredSegments.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Nenhum trecho corresponde à busca.",
                        color = TranscribeMuted,
                        fontSize = 13.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredSegments, key = { it.id }) { segment ->
                        SegmentCard(
                            segment = segment,
                            onEdit = { onEditSegment(segment) },
                            onCopy = { onCopySegment(segment) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (selected) TranscribeCyan else Color.Transparent,
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (selected) TranscribeCyanInk else Color(0xFFD5D8E2),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun SegmentCard(
    segment: TranscribedSegmentItem,
    onEdit: () -> Unit,
    onCopy: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = TranscribeCard,
        border = BorderStroke(0.8.dp, TranscribeBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = TranscribeCyan.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "${TranscribeViewModel.formatTimestampMs(segment.startMs)} - ${TranscribeViewModel.formatTimestampMs(segment.endMs)}",
                        color = TranscribeCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Editar trecho",
                            tint = TranscribeMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copiar trecho",
                            tint = TranscribeMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Text(
                text = segment.text,
                color = Color.White,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        }
    }
}

@Composable
fun TranscribeBottomActionBar(
    isCreatingProject: Boolean,
    onCopyAll: () -> Unit,
    onSaveTxt: () -> Unit,
    onShare: () -> Unit,
    onOpenInEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (LocalMorphicEnabled.current) {
        MorphicToolbar(
            modifier = modifier,
            docked = true,
            material = MorphicMaterials.Carbon,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SecondaryActionButton(
                        label = "Copiar",
                        icon = Icons.Rounded.ContentCopy,
                        onClick = onCopyAll,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryActionButton(
                        label = "Salvar .txt",
                        icon = Icons.Rounded.Description,
                        onClick = onSaveTxt,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryActionButton(
                        label = "Compartilhar",
                        icon = Icons.Rounded.Share,
                        onClick = onShare,
                        modifier = Modifier.weight(1f)
                    )
                }
                MorphicButton(
                    text = if (isCreatingProject) "Preparando projeto..." else "Legendar e Abrir no Editor",
                    onClick = onOpenInEditor,
                    enabled = !isCreatingProject,
                    loading = isCreatingProject,
                    leadingIcon = Icons.Rounded.ClosedCaption,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        return
    }

    Surface(
        color = Color(0xFF0D0E13),
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            HorizontalDivider(thickness = 0.8.dp, color = Color(0xFF1B1D26))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SecondaryActionButton(
                        label = "Copiar",
                        icon = Icons.Rounded.ContentCopy,
                        onClick = onCopyAll,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryActionButton(
                        label = "Salvar .txt",
                        icon = Icons.Rounded.Description,
                        onClick = onSaveTxt,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryActionButton(
                        label = "Compartilhar",
                        icon = Icons.Rounded.Share,
                        onClick = onShare,
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = onOpenInEditor,
                    enabled = !isCreatingProject,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TranscribeCyan,
                        contentColor = TranscribeCyanInk,
                        disabledContainerColor = TranscribeCyan.copy(alpha = 0.4f)
                    ),
                    shape = RoundedCornerShape(13.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isCreatingProject) {
                        CircularProgressIndicator(
                            color = TranscribeCyanInk,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Preparando projeto...",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.ClosedCaption,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Legendar e Abrir no Editor",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SecondaryActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = TranscribeCard,
        border = BorderStroke(0.8.dp, TranscribeBorder),
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun EditSegmentDialog(
    segment: TranscribedSegmentItem,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var draftText by remember(segment) { mutableStateOf(segment.text) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF171922),
        titleContentColor = Color.White,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Editar Trecho",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
                Text(
                    text = "${TranscribeViewModel.formatTimestampMs(segment.startMs)} - ${TranscribeViewModel.formatTimestampMs(segment.endMs)}",
                    color = TranscribeCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        text = {
            OutlinedTextField(
                value = draftText,
                onValueChange = { draftText = it },
                textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TranscribeCyan,
                    unfocusedBorderColor = TranscribeBorder,
                    cursorColor = TranscribeCyan
                ),
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = draftText.trim()
                    if (trimmed.isNotEmpty()) {
                        onSave(trimmed)
                    }
                }
            ) {
                Text("Salvar", color = TranscribeCyan, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = TranscribeMuted)
            }
        }
    )
}

private fun formatDurationUs(durationUs: Long): String {
    val totalSec = (durationUs / 1_000_000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.ROOT, "%02d:%02d", min, sec)
}
