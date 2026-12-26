package br.com.fpagency.fpedit.feature.export

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.MusicNote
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import br.com.fpagency.fpedit.core.auth.CircularUserAvatar
import br.com.fpagency.fpedit.core.auth.UserProfile
import br.com.fpagency.fpedit.core.designsystem.theme.FPeditTheme
import br.com.fpagency.fpedit.data.templates.PublishTemplateState
import br.com.fpagency.fpedit.domain.export.ExportState
import br.com.fpagency.fpedit.feature.templates.TemplateCategories
import java.util.Locale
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
                .heightIn(min = 52.dp)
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
 * FrameRateSelector: Chips para 24, 25, 30, 50, 60, 90, 120, 144 FPS.
 */
@Composable
fun FrameRateSelector(
    selectedFrameRate: Int,
    onFrameRateSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val frameRates = listOf(24, 25, 30, 50, 60, 90, 120, 144)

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
 * Card estilo CapCut na tela de Exportação para ativar a publicação automática como modelo.
 */
@Composable
fun PublishAsTemplateOptionCard(
    enabled: Boolean,
    selectedFormat: String,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onToggle(!enabled) },
        colors = CardDefaults.cardColors(
            containerColor = if (enabled) Color(0xFF102029) else StudioCard
        ),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) StudioCyan.copy(alpha = 0.65f) else StudioBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = StudioCyan.copy(alpha = 0.16f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = StudioCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Publicar como Modelo",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = StudioCyan.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "NOVO",
                                    color = StudioCyan,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "Disponibilize na aba Modelos e em fpagency.com.br",
                            color = Color(0xFF949BB0),
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = StudioCyanInk,
                        checkedTrackColor = StudioCyan,
                        uncheckedThumbColor = Color(0xFF949BB0),
                        uncheckedTrackColor = StudioBorder
                    )
                )
            }

            if (enabled) {
                val hint = if (selectedFormat.equals("mkv", ignoreCase = true)) {
                    "O formato será ajustado para MP4 para compatibilidade com o catálogo de modelos."
                } else {
                    "Ao concluir a renderização, você poderá definir título e categoria para publicar."
                }
                Text(
                    text = hint,
                    color = StudioCyan.copy(alpha = 0.9f),
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

/**
 * ExportSuccessDialog: Dialog ao concluir estilo CapCut com opção destacada de
 * "Publicar como Modelo", além de "Abrir Vídeo" e "Voltar ao Editor".
 */
@Composable
fun ExportSuccessDialog(
    outputUriString: String,
    publishState: PublishTemplateState,
    onBackToEditor: () -> Unit,
    onOpenVideo: (String) -> Unit,
    onPublishAsTemplate: () -> Unit,
    modifier: Modifier = Modifier,
    qualitySummary: String = "Salvo na Galeria",
    onShareToApp: (targetPackage: String?) -> Unit = {},
    onNavigateHome: () -> Unit = {}
) {
    val isPublished = publishState is PublishTemplateState.Success

    AlertDialog(
        onDismissRequest = onBackToEditor,
        modifier = modifier,
        containerColor = StudioCard,
        titleContentColor = Color.White,
        textContentColor = Color(0xFFB3B8C8),
        icon = {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2EE59D).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF2EE59D),
                    modifier = Modifier.size(38.dp)
                )
            }
        },
        title = {
            Text(
                text = "Vídeo Pronto!",
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF1B2030)
                ) {
                    Text(
                        text = qualitySummary,
                        color = StudioCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                // Launchpad Social 1-Toque
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Compartilhar agora",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val targets = listOf(
                            Triple("TikTok", "com.zhiliaoapp.musically", Color(0xFFFE2C55)),
                            Triple("Reels", "com.instagram.android", Color(0xFFE1306C)),
                            Triple("Shorts", "com.google.android.youtube", Color(0xFFFF0033)),
                            Triple("Kwai", "com.kwai.video", Color(0xFFFF7A00)),
                            Triple("WhatsApp", "com.whatsapp", Color(0xFF25D366)),
                            Triple("Mais", null, StudioCyan)
                        )
                        targets.forEach { (label, pkg, color) ->
                            val icon = when (label) {
                                "TikTok" -> Icons.Rounded.MusicNote
                                "Reels" -> Icons.Rounded.VideoLibrary
                                "Shorts" -> Icons.Rounded.PlayArrow
                                "Kwai" -> Icons.Rounded.SlowMotionVideo
                                "WhatsApp" -> Icons.Rounded.ChatBubbleOutline
                                else -> Icons.Rounded.Share
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onShareToApp(pkg) }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(color.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = color,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = label,
                                    color = Color(0xFFD0D5E2),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isPublished) Color(0xFF0F2920) else Color(0xFF101D26),
                    border = BorderStroke(
                        1.dp,
                        if (isPublished) Color(0xFF2EE59D).copy(alpha = 0.6f)
                        else StudioCyan.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !isPublished) { onPublishAsTemplate() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isPublished) Color(0xFF2EE59D).copy(alpha = 0.16f)
                                    else StudioCyan.copy(alpha = 0.16f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPublished) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.CloudUpload
                                },
                                contentDescription = null,
                                tint = if (isPublished) Color(0xFF2EE59D) else StudioCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isPublished) {
                                    "Modelo Publicado!"
                                } else {
                                    "Publicar como Modelo"
                                },
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isPublished) {
                                    "Já disponível na aba Modelos do FPedit."
                                } else {
                                    "Compartilhe na aba Modelos e no site"
                                },
                                color = Color(0xFF9FB0C4),
                                fontSize = 11.sp
                            )
                        }
                        if (!isPublished) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = StudioCyan
                            )
                        }
                    }
                }

                TextButton(
                    onClick = onNavigateHome,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Home,
                        contentDescription = null,
                        tint = Color(0xFFB3B8C8),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ir para o Início", color = Color(0xFFB3B8C8), fontSize = 12.5.sp)
                }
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

/**
 * Modal estilo CapCut para configurar e publicar o vídeo exportado como modelo no Firebase Storage.
 */
@Composable
fun PublishTemplateDialog(
    templateTitle: String,
    templateDescription: String,
    templateCategory: String,
    aspectRatioLabel: String,
    durationSeconds: Int,
    clipsCount: Int,
    resolution: String,
    fps: Int,
    currentUser: UserProfile?,
    publishState: PublishTemplateState,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onCategorySelected: (String) -> Unit,
    onPublishClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isUploading = publishState is PublishTemplateState.Uploading
    val isSuccess = publishState is PublishTemplateState.Success
    val categories = TemplateCategories.items.filter { it != TemplateCategories.ALL }
    val safeMinutes = durationSeconds.coerceAtLeast(1) / 60
    val safeSecs = durationSeconds.coerceAtLeast(1) % 60
    val durationFormatted = String.format(Locale.ROOT, "%02d:%02d", safeMinutes, safeSecs)

    Dialog(
        onDismissRequest = { if (!isUploading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .navigationBarsPadding()
                .imePadding()
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = StudioCard),
                border = BorderStroke(1.dp, StudioBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Cabeçalho
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(StudioCyan, Color(0xFF0077FF))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = StudioCyanInk,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Publicar Modelo",
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Nuvem FP Agency · vídeos-modelos/",
                                    color = Color(0xFF8C94A8),
                                    fontSize = 11.5.sp
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            enabled = !isUploading
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Fechar",
                                tint = if (isUploading) Color(0xFF555D70) else Color.White
                            )
                        }
                    }

                    // Card resumo do vídeo exportado + autor
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF0F1117),
                        border = BorderStroke(1.dp, StudioBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularUserAvatar(
                                    photoUrl = currentUser?.effectivePhotoUrl,
                                    displayName = currentUser?.displayName ?: "FP Agency",
                                    size = 32.dp,
                                    initialsFontSize = 12.sp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = currentUser?.displayName ?: "Recrutador FP Agency",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (currentUser != null) {
                                            "Autor verificado FP Agency"
                                        } else {
                                            "Entre na sua conta para publicar"
                                        },
                                        color = if (currentUser != null) Color(0xFF8C94A8) else Color(0xFFFFB74D),
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MetadataBadgePill(text = aspectRatioLabel)
                                MetadataBadgePill(text = durationFormatted)
                                MetadataBadgePill(text = "$clipsCount cortes")
                                MetadataBadgePill(text = "${resolution.uppercase()} · ${fps}fps")
                            }
                        }
                    }

                    if (isSuccess) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF0F2920),
                            border = BorderStroke(1.dp, Color(0xFF2EE59D).copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF2EE59D),
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "Modelo publicado com sucesso!",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Ele já aparece na aba Modelos do FPedit e em fpagency.com.br/modelos.",
                                    color = Color(0xFFB5E8D5),
                                    fontSize = 12.5.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioCyan,
                                contentColor = StudioCyanInk
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Concluir", fontWeight = FontWeight.ExtraBold)
                        }
                    } else {
                        // Título
                        OutlinedTextField(
                            value = templateTitle,
                            onValueChange = onTitleChange,
                            enabled = !isUploading,
                            singleLine = true,
                            label = { Text("Título do Modelo") },
                            placeholder = { Text("Ex: Corte Rápido Kwai 15s") },
                            supportingText = {
                                Text(
                                    text = "${templateTitle.length}/80",
                                    color = Color(0xFF7D8496),
                                    fontSize = 11.sp
                                )
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = StudioCyan,
                                unfocusedBorderColor = StudioBorder,
                                focusedLabelColor = StudioCyan,
                                unfocusedLabelColor = Color(0xFF949BB0),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                cursorColor = StudioCyan
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Categoria
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Categoria",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(categories) { category ->
                                    val isSelected = category == templateCategory
                                    FilterChip(
                                        selected = isSelected,
                                        enabled = !isUploading,
                                        onClick = { onCategorySelected(category) },
                                        label = {
                                            Text(
                                                text = category,
                                                fontSize = 12.5.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = Color(0xFF0F1117),
                                            labelColor = Color(0xFFB3B8C8),
                                            selectedContainerColor = StudioCyan,
                                            selectedLabelColor = StudioCyanInk
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = !isUploading,
                                            selected = isSelected,
                                            borderColor = StudioBorder,
                                            selectedBorderColor = StudioCyan
                                        )
                                    )
                                }
                            }
                        }

                        // Descrição
                        OutlinedTextField(
                            value = templateDescription,
                            onValueChange = onDescriptionChange,
                            enabled = !isUploading,
                            minLines = 2,
                            maxLines = 3,
                            label = { Text("Descrição e dicas de uso (opcional)") },
                            placeholder = { Text("Explique onde encaixar o gancho, batida ou legendas...") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = StudioCyan,
                                unfocusedBorderColor = StudioBorder,
                                focusedLabelColor = StudioCyan,
                                unfocusedLabelColor = Color(0xFF949BB0),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                cursorColor = StudioCyan
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Progresso de Upload
                        if (publishState is PublishTemplateState.Uploading) {
                            val pct = (publishState.progress * 100).roundToInt().coerceIn(0, 100)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Enviando para a nuvem...",
                                        color = StudioCyan,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "$pct%",
                                        color = StudioCyan,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { publishState.progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = StudioCyan,
                                    trackColor = StudioBorder
                                )
                            }
                        }

                        // Erro
                        if (publishState is PublishTemplateState.Error) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF2B1318),
                                border = BorderStroke(1.dp, Color(0xFFFF6E7A).copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = Color(0xFFFF6E7A),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = publishState.message,
                                        color = Color(0xFFFFB4BC),
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }

                        // Botão Publicar
                        Button(
                            onClick = onPublishClick,
                            enabled = !isUploading && templateTitle.isNotBlank() && currentUser != null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioCyan,
                                contentColor = StudioCyanInk,
                                disabledContainerColor = Color(0xFF1E222E),
                                disabledContentColor = Color(0xFF6B7280)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudUpload,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isUploading) "Publicando..." else "Publicar Modelo",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataBadgePill(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFF181B24),
        border = BorderStroke(0.8.dp, StudioBorder)
    ) {
        Text(
            text = text,
            color = Color(0xFFD5DAE8),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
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
            PublishAsTemplateOptionCard(
                enabled = true,
                selectedFormat = "mp4",
                onToggle = {}
            )
        }
    }
}
