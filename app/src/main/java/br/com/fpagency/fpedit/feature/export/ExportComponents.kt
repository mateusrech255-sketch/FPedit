package br.com.fpagency.fpedit.feature.export

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import br.com.fpagency.fpedit.core.designsystem.theme.FPeditTheme
import br.com.fpagency.fpedit.domain.export.ExportState
import kotlin.math.roundToInt

private val StudioSurface = Color(0xFF0B0C10)
private val StudioCard = Color(0xFF14161D)
private val StudioBorder = Color(0xFF232634)
private val StudioCyan = Color(0xFF00D8F5)
private val StudioCyanInk = Color(0xFF061318)

/**
 * TopBar da Tela de Exportação no tema Pro Dark Studio.
 */
@Composable
fun ExportTopBar(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(StudioSurface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(52.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar ao Editor",
                    tint = Color.White
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Exportar Vídeo",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.8.dp)
                .background(Color(0xFF191B23))
        )
    }
}

/**
 * ResolutionSelector: Chips para 480p, 540p, 720p, 1080p, 2K, 4K.
 */
@Composable
fun ResolutionSelector(
    selectedResolution: String,
    onResolutionSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val resolutions = listOf("480p", "540p", "720p", "1080p", "2K", "4K")

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Movie,
                contentDescription = null,
                tint = StudioCyan,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Resolução",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(resolutions) { res ->
                val isSelected = res.equals(selectedResolution, ignoreCase = true)
                FilterChip(
                    selected = isSelected,
                    onClick = { onResolutionSelected(res) },
                    label = {
                        Text(
                            text = res,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = StudioCard,
                        labelColor = Color(0xFFB3B8C8),
                        selectedContainerColor = StudioCyan,
                        selectedLabelColor = StudioCyanInk
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = StudioBorder,
                        selectedBorderColor = StudioCyan
                    )
                )
            }
        }
    }
}

/**
 * FrameRateSelector: Chips para 24, 25, 30, 50, 60 FPS.
 */
@Composable
fun FrameRateSelector(
    selectedFrameRate: Int,
    onFrameRateSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val frameRates = listOf(24, 25, 30, 50, 60)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Speed,
                contentDescription = null,
                tint = StudioCyan,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Taxa de Quadros (FPS)",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(frameRates) { fps ->
                val isSelected = fps == selectedFrameRate
                FilterChip(
                    selected = isSelected,
                    onClick = { onFrameRateSelected(fps) },
                    label = {
                        Text(
                            text = "$fps FPS",
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = StudioCard,
                        labelColor = Color(0xFFB3B8C8),
                        selectedContainerColor = StudioCyan,
                        selectedLabelColor = StudioCyanInk
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = StudioBorder,
                        selectedBorderColor = StudioCyan
                    )
                )
            }
        }
    }
}

/**
 * BitrateSlider: Slider com leitor visual de 5 a 100 Mbps.
 */
@Composable
fun BitrateSlider(
    bitrateMbps: Int,
    onBitrateChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    tint = StudioCyan,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Taxa de Bits (Bitrate)",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = StudioCard,
                border = BorderStroke(0.8.dp, StudioBorder),
                modifier = Modifier.padding(start = 8.dp)
            ) {
                Text(
                    text = "$bitrateMbps Mbps",
                    color = StudioCyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Slider(
            value = bitrateMbps.coerceIn(5, 100).toFloat(),
            onValueChange = { onBitrateChanged(it.roundToInt()) },
            valueRange = 5f..100f,
            steps = 94,
            colors = SliderDefaults.colors(
                thumbColor = StudioCyan,
                activeTrackColor = StudioCyan,
                inactiveTrackColor = StudioBorder,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("5 Mbps (Leve)", color = Color(0xFF7D8496), fontSize = 11.sp)
            Text("100 Mbps (Ultra HD)", color = Color(0xFF7D8496), fontSize = 11.sp)
        }
    }
}

/**
 * CodecSelector: Chips para H.264 e HEVC (H.265).
 */
@Composable
fun CodecSelector(
    selectedCodec: String,
    onCodecSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val codecs = listOf("h264" to "H.264 (AVC)", "hevc" to "H.265 (HEVC)")

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Codec de Vídeo",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 4.dp)
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            codecs.forEach { (codecKey, label) ->
                val isSelected = codecKey.equals(selectedCodec, ignoreCase = true)
                FilterChip(
                    selected = isSelected,
                    onClick = { onCodecSelected(codecKey) },
                    label = {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = StudioCard,
                        labelColor = Color(0xFFB3B8C8),
                        selectedContainerColor = StudioCyan,
                        selectedLabelColor = StudioCyanInk
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = StudioBorder,
                        selectedBorderColor = StudioCyan
                    )
                )
            }
        }
    }
}

/**
 * FormatSelector: Chips para MP4, MOV, MKV.
 */
@Composable
fun FormatSelector(
    selectedFormat: String,
    onFormatSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val formats = listOf("mp4", "mov", "mkv")

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Formato de Contêiner",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 4.dp)
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            formats.forEach { fmt ->
                val isSelected = fmt.equals(selectedFormat, ignoreCase = true)
                FilterChip(
                    selected = isSelected,
                    onClick = { onFormatSelected(fmt) },
                    label = {
                        Text(
                            text = fmt.uppercase(),
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = StudioCard,
                        labelColor = Color(0xFFB3B8C8),
                        selectedContainerColor = StudioCyan,
                        selectedLabelColor = StudioCyanInk
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = StudioBorder,
                        selectedBorderColor = StudioCyan
                    )
                )
            }
        }
    }
}

/**
 * SizeEstimatorCard: Card com o texto do tamanho estimado.
 */
@Composable
fun SizeEstimatorCard(
    estimatedSizeFormatted: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = StudioCard),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, StudioBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = StudioCyan.copy(alpha = 0.14f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Storage,
                            contentDescription = null,
                            tint = StudioCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Tamanho Estimado",
                        color = Color(0xFF949BB0),
                        fontSize = 12.sp
                    )
                    Text(
                        text = estimatedSizeFormatted.ifEmpty { "Calculando..." },
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }
        }
    }
}

/**
 * ExportProgressOverlay: Overlay com barra de progresso animada (LinearProgressIndicator),
 * porcentagem (ex: 45%), e botão "Cancelar".
 */
@Composable
fun ExportProgressOverlay(
    exportState: ExportState,
    onCancelExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (exportState !is ExportState.Exporting && exportState !is ExportState.Validating) return

    val progress = if (exportState is ExportState.Exporting) exportState.progress else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
        label = "ExportProgress"
    )

    val percentage = (progress * 100).toInt().coerceIn(0, 100)
    val statusText = when (exportState) {
        is ExportState.Validating -> "Validando configurações do projeto..."
        is ExportState.Exporting -> "Exportando vídeo... $percentage%"
        else -> ""
    }

    Dialog(onDismissRequest = {}) {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = StudioCard),
            border = BorderStroke(1.dp, StudioBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Movie,
                    contentDescription = null,
                    tint = StudioCyan,
                    modifier = Modifier.size(46.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Processando Exportação",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFB3B8C8),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))

                if (exportState is ExportState.Validating) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = StudioCyan,
                        trackColor = StudioBorder
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = StudioCyan,
                        trackColor = StudioBorder
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))
                OutlinedButton(
                    onClick = onCancelExport,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color(0xFFFF6E7A)
                    ),
                    border = BorderStroke(1.dp, Color(0xFFFF6E7A)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Cancelar Exportação")
                }
            }
        }
    }
}

/**
 * ExportSuccessDialog: Dialog ao concluir com botão "Voltar ao Editor" ou "Abrir Vídeo".
 */
@Composable
fun ExportSuccessDialog(
    outputUriString: String,
    onBackToEditor: () -> Unit,
    onOpenVideo: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    AlertDialog(
        onDismissRequest = onBackToEditor,
        modifier = modifier,
        containerColor = StudioCard,
        titleContentColor = Color.White,
        textContentColor = Color(0xFFB3B8C8),
        icon = {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = Color(0xFF2EE59D),
                modifier = Modifier.size(54.dp)
            )
        },
        title = {
            Text(
                text = "Exportação Concluída!",
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "O seu vídeo foi renderizado e salvo na galeria com sucesso.",
                    textAlign = TextAlign.Center
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onOpenVideo(outputUriString) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioCyan,
                    contentColor = StudioCyanInk
                )
            ) {
                Text("Abrir Vídeo", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onBackToEditor,
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
            ) {
                Text("Voltar ao Editor")
            }
        }
    )
}

@Preview(showBackground = true)
@Composable
private fun ExportComponentsPreview() {
    FPeditTheme(darkTheme = true) {
        Column(
            modifier = Modifier
                .background(Color(0xFF0A0B0E))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ExportTopBar(onBackClick = {})
            ResolutionSelector(selectedResolution = "1080p", onResolutionSelected = {})
            FrameRateSelector(selectedFrameRate = 30, onFrameRateSelected = {})
            BitrateSlider(bitrateMbps = 15, onBitrateChanged = {})
            SizeEstimatorCard(estimatedSizeFormatted = "45.2 MB")
        }
    }
}
