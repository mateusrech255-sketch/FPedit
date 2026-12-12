package br.com.fpagency.fpedit.feature.editor.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.fpagency.fpedit.core.designsystem.theme.FPeditTheme
import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.Clip
import br.com.fpagency.fpedit.domain.model.OverlayClip
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.TextOverlay
import br.com.fpagency.fpedit.domain.model.VideoClip

/**
 * Barra de ferramentas contextual (Nível 2 estilo CapCut).
 * Exibe o botão fixo "<" à esquerda para voltar ao menu principal e as ações
 * apropriadas para o tipo de clipe selecionado (Vídeo, Áudio, Texto, Camada, Legenda).
 */
@Composable
fun ContextualToolsRow(
    selectedClip: Clip?,
    isMuted: Boolean = false,
    activeControl: String? = null,
    onBackClick: () -> Unit = {},
    onSplitClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onSpeedClick: () -> Unit,
    onVolumeClick: () -> Unit,
    onMuteClick: () -> Unit,
    onDuplicateClick: () -> Unit = {},
    onFiltersClick: () -> Unit = {},
    onAdjustClick: () -> Unit = {},
    onTransitionClick: () -> Unit = {},
    onEditOverlayOrTextClick: () -> Unit = {},
    onSubtitleStyleClick: () -> Unit = {},
    onBatchEditSubtitlesClick: () -> Unit = {},
    onRemoveFillerWordsClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hasClip = selectedClip != null
    val isVideo = selectedClip is VideoClip
    val isAudio = selectedClip is AudioClip
    val isOverlay = selectedClip is OverlayClip
    val isText = selectedClip is TextOverlay
    val isSubtitle = selectedClip is SubtitleClip

    val supportsSpeed = isVideo || isAudio || isOverlay || selectedClip == null
    val supportsAudio = isVideo || isAudio || (isOverlay && !selectedClip.isImage) || selectedClip == null

    CapCutLevel2Dock(
        onBackClick = onBackClick,
        modifier = modifier
    ) {
        if (isSubtitle) {
            ContextualToolItem(
                icon = Icons.Rounded.ContentCut,
                label = "Dividir",
                enabled = true,
                onClick = onSplitClick
            )
            ContextualToolItem(
                icon = Icons.Rounded.Palette,
                label = "Estilo",
                enabled = true,
                isActive = activeControl == "subtitle_style",
                onClick = onSubtitleStyleClick
            )
            ContextualToolItem(
                icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                label = "Editar legendas",
                enabled = true,
                isActive = activeControl == "subtitle_batch",
                onClick = onBatchEditSubtitlesClick
            )
            ContextualToolItem(
                icon = Icons.Rounded.Edit,
                label = "Editar",
                enabled = true,
                isActive = activeControl == "subtitle_edit",
                onClick = onEditOverlayOrTextClick
            )
            ContextualToolItem(
                icon = Icons.Rounded.ContentCopy,
                label = "Duplicar",
                enabled = true,
                onClick = onDuplicateClick
            )
            ContextualToolItem(
                icon = Icons.Rounded.DeleteOutline,
                label = "Excluir",
                enabled = true,
                onClick = onDeleteClick
            )
            ContextualToolItem(
                icon = Icons.Rounded.AutoFixHigh,
                label = "Palavras extras",
                enabled = true,
                onClick = onRemoveFillerWordsClick
            )
        } else {
            if (isText) {
                ContextualToolItem(
                    icon = Icons.Rounded.Edit,
                    label = "Editar",
                    enabled = true,
                    onClick = onEditOverlayOrTextClick
                )
            }

            ContextualToolItem(
                icon = Icons.Rounded.ContentCut,
                label = "Dividir",
                enabled = hasClip,
                onClick = onSplitClick
            )

            if (supportsSpeed) {
                ContextualToolItem(
                    icon = Icons.Rounded.Speed,
                    label = "Velocidade",
                    enabled = hasClip,
                    isActive = activeControl == "speed",
                    onClick = onSpeedClick
                )
            }

            if (supportsAudio) {
                ContextualToolItem(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    label = "Volume",
                    enabled = hasClip,
                    isActive = activeControl == "volume",
                    onClick = onVolumeClick
                )

                ContextualToolItem(
                    icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    label = if (isMuted) "Ativar som" else "Silenciar",
                    enabled = hasClip,
                    isActive = isMuted,
                    onClick = onMuteClick
                )
            }

            if (isOverlay) {
                ContextualToolItem(
                    icon = Icons.Rounded.Layers,
                    label = "Ajustar",
                    enabled = true,
                    isActive = activeControl == "layer_adjust",
                    onClick = onEditOverlayOrTextClick
                )
            }

            ContextualToolItem(
                icon = Icons.Rounded.DeleteOutline,
                label = "Excluir",
                enabled = hasClip,
                onClick = onDeleteClick
            )

            if (isVideo) {
                ContextualToolItem(
                    icon = Icons.Rounded.AutoAwesome,
                    label = "Filtros",
                    enabled = true,
                    isActive = activeControl == "filters",
                    onClick = onFiltersClick
                )
                ContextualToolItem(
                    icon = Icons.Rounded.Tune,
                    label = "Ajustar",
                    enabled = true,
                    isActive = activeControl == "adjust",
                    onClick = onAdjustClick
                )
                ContextualToolItem(
                    icon = Icons.AutoMirrored.Rounded.CompareArrows,
                    label = "Transição",
                    enabled = true,
                    isActive = activeControl == "transitions",
                    onClick = onTransitionClick
                )
            }

            ContextualToolItem(
                icon = Icons.Rounded.ContentCopy,
                label = "Duplicar",
                enabled = hasClip,
                onClick = onDuplicateClick
            )
        }
    }
}

/**
 * Container padrão de Nível 2 estilo CapCut com botão fixo "<" à esquerda e faixa horizontal rolável.
 */
@Composable
fun CapCutLevel2Dock(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val scrollState = rememberScrollState()

    Surface(
        color = Color(0xFF0B0C10),
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            HorizontalDivider(thickness = 0.8.dp, color = Color(0xFF1A1C24))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(60.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Botão "<" fixo na extrema esquerda (Voltar ao Nível 1)
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF181A22))
                        .clickable(onClick = onBackClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Voltar",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(scrollState),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
            }
        }
    }
}

@Composable
fun ContextualToolItem(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    tintOverride: Color? = null
) {
    val contentColor = when {
        !enabled -> Color.White.copy(alpha = 0.35f)
        tintOverride != null -> tintOverride
        isActive -> Color(0xFF00D8F5)
        else -> Color.White
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (isActive && enabled) Color(0xFF1B1D24) else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ContextualToolsRowPreview() {
    FPeditTheme(darkTheme = true) {
        ContextualToolsRow(
            selectedClip = VideoClip(
                id = "1",
                sourceUri = "sample.mp4",
                startPositionUs = 0L,
                sourceStartUs = 0L,
                sourceEndUs = 4_000_000L,
                durationUs = 4_000_000L,
                playbackSpeed = 1f,
                volume = 1f,
                rotation = 0
            ),
            isMuted = false,
            onSplitClick = {},
            onDeleteClick = {},
            onSpeedClick = {},
            onVolumeClick = {},
            onMuteClick = {}
        )
    }
}
