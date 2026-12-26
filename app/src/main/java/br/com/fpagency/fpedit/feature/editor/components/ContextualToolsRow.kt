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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Adjust
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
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
import br.com.fpagency.fpedit.domain.model.VoiceIsolationMode
import br.com.fpagency.fpedit.domain.model.clipKeyframes
import br.com.fpagency.fpedit.domain.model.supportsKeyframes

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
    onCropClick: () -> Unit = {},
    onFiltersClick: () -> Unit = {},
    onAdjustClick: () -> Unit = {},
    onTransitionClick: () -> Unit = {},
    onKeyframeClick: () -> Unit = {},
    onEditOverlayOrTextClick: () -> Unit = {},
    onTogglePersistentTextClick: () -> Unit = {},
    onSubtitleStyleClick: () -> Unit = {},
    onSubtitleSizeClick: () -> Unit = {},
    onBatchEditSubtitlesClick: () -> Unit = {},
    onRemoveFillerWordsClick: () -> Unit = {},
    onFreezeClick: () -> Unit = {},
    onReverseClick: () -> Unit = {},
    onMaskClick: () -> Unit = {},
    onLinkClick: () -> Unit = {},
    onNoiseReductionClick: () -> Unit = {},
    onVoiceIsolationClick: () -> Unit = {},
    onCameraTrackingClick: () -> Unit = {},
    onStabilizationClick: () -> Unit = {},
    onAutoReframeClick: () -> Unit = {},
    onOpacityClick: () -> Unit = {},
    onBackgroundRemovalClick: () -> Unit = {},
    onBeatsClick: () -> Unit = {},
    onAnimationClick: () -> Unit = {},
    onExtractAudioClick: () -> Unit = {},
    onVideoFxClick: () -> Unit = {},
    onAudioFadeClick: () -> Unit = {},
    onReplaceClick: () -> Unit = {},
    onRotate90Click: () -> Unit = {},
    onMirrorClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hasClip = selectedClip != null
    val isVideo = selectedClip is VideoClip
    val isAudio = selectedClip is AudioClip
    val isOverlay = selectedClip is OverlayClip
    val isText = selectedClip is TextOverlay
    val isSubtitle = selectedClip is SubtitleClip

    val supportsSpeed = isVideo || isAudio || (isOverlay && !selectedClip.isImage) || selectedClip == null
    val supportsAudio = isVideo || isAudio || (isOverlay && !selectedClip.isImage) || selectedClip == null
    val supportsOpacity = isVideo || isOverlay || isText
    val supportsMaskAndCutout = isVideo || isOverlay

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
                icon = Icons.Rounded.FormatSize,
                label = "Tamanho",
                enabled = true,
                isActive = activeControl == "subtitle_size",
                onClick = onSubtitleSizeClick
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
                icon = Icons.Rounded.Link,
                label = "Vincular",
                enabled = true,
                isActive = activeControl == "link" || selectedClip.linkGroupId != null,
                onClick = onLinkClick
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
                ContextualToolItem(
                    icon = Icons.Rounded.AllInclusive,
                    label = "Todo o vídeo",
                    enabled = true,
                    isActive = selectedClip.isPersistent,
                    onClick = onTogglePersistentTextClick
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

            if (isAudio) {
                ContextualToolItem(
                    icon = Icons.Rounded.Gradient,
                    label = "Fade",
                    enabled = true,
                    isActive = activeControl == "audio_fade" || selectedClip.fadeInUs > 0L || selectedClip.fadeOutUs > 0L,
                    onClick = onAudioFadeClick
                )
            }

            if (isVideo && !selectedClip.isImage) {
                ContextualToolItem(
                    icon = Icons.Rounded.AudioFile,
                    label = "Extrair áudio",
                    enabled = true,
                    onClick = onExtractAudioClick
                )
            }

            if (isVideo || isOverlay) {
                val animActive = (selectedClip as? VideoClip)?.animation?.isActive() == true ||
                    (selectedClip as? OverlayClip)?.animation?.isActive() == true
                ContextualToolItem(
                    icon = Icons.Rounded.AutoAwesomeMotion,
                    label = "Animação",
                    enabled = true,
                    isActive = activeControl == "animation" || animActive,
                    onClick = onAnimationClick
                )
            }

            if (isVideo) {
                ContextualToolItem(
                    icon = Icons.Rounded.AutoAwesome,
                    label = "Efeitos FX",
                    enabled = true,
                    isActive = activeControl == "video_fx" || selectedClip.effects.any { it != "none" },
                    onClick = onVideoFxClick
                )
                ContextualToolItem(
                    icon = Icons.Rounded.SwapHoriz,
                    label = "Substituir",
                    enabled = true,
                    onClick = onReplaceClick
                )
            }

            if (isVideo || isOverlay) {
                val mirrored = (selectedClip as? VideoClip)?.isMirrored == true ||
                    (selectedClip as? OverlayClip)?.isMirrored == true
                ContextualToolItem(
                    icon = Icons.AutoMirrored.Rounded.RotateRight,
                    label = "Girar 90°",
                    enabled = true,
                    onClick = onRotate90Click
                )
                ContextualToolItem(
                    icon = Icons.Rounded.Flip,
                    label = "Espelhar",
                    enabled = true,
                    isActive = mirrored,
                    onClick = onMirrorClick
                )
            }

            if (selectedClip?.supportsKeyframes == true) {
                ContextualToolItem(
                    icon = Icons.Rounded.Diamond,
                    label = "Quadro-chave",
                    enabled = true,
                    isActive = activeControl == "keyframe" || selectedClip.clipKeyframes.isNotEmpty(),
                    onClick = onKeyframeClick
                )
            }

            if (supportsOpacity) {
                val hasOpacity = when (selectedClip) {
                    is VideoClip -> selectedClip.opacity < 0.995f
                    is OverlayClip -> selectedClip.opacity < 0.995f
                    is TextOverlay -> selectedClip.opacity < 0.995f
                    else -> false
                }
                ContextualToolItem(
                    icon = Icons.Rounded.Opacity,
                    label = "Opacidade",
                    enabled = true,
                    isActive = activeControl == "opacity" || hasOpacity,
                    onClick = onOpacityClick
                )
            }

            if (isVideo) {
                ContextualToolItem(
                    icon = Icons.Rounded.Crop,
                    label = "Recortar",
                    enabled = true,
                    isActive = activeControl == "crop" || !selectedClip.crop.isDefault(),
                    onClick = onCropClick
                )
            }

            if (supportsMaskAndCutout) {
                val maskActive = (selectedClip as? VideoClip)?.mask?.isActive() == true ||
                    (selectedClip as? OverlayClip)?.mask?.isActive() == true
                val bgRemovalActive = (selectedClip as? VideoClip)?.backgroundRemoval?.isActive() == true ||
                    (selectedClip as? OverlayClip)?.backgroundRemoval?.isActive() == true

                ContextualToolItem(
                    icon = Icons.Rounded.Adjust,
                    label = "Mascarar",
                    enabled = true,
                    isActive = activeControl == "mask" || maskActive,
                    onClick = onMaskClick
                )
                ContextualToolItem(
                    icon = Icons.Rounded.PersonRemove,
                    label = "Remover fundo",
                    enabled = true,
                    isActive = activeControl == "bg_removal" || bgRemovalActive,
                    onClick = onBackgroundRemovalClick
                )
            }

            if (isVideo) {
                ContextualToolItem(
                    icon = Icons.Rounded.Videocam,
                    label = "Estabilização",
                    enabled = !selectedClip.isImage,
                    isActive = activeControl == "stabilization" || selectedClip.stabilization.isActive(),
                    onClick = onStabilizationClick
                )
                ContextualToolItem(
                    icon = Icons.Rounded.CenterFocusStrong,
                    label = "Rastreio câmera",
                    enabled = true,
                    isActive = activeControl == "camera_tracking" || selectedClip.cameraTracking.enabled,
                    onClick = onCameraTrackingClick
                )
                ContextualToolItem(
                    icon = Icons.Rounded.AspectRatio,
                    label = "Reequadrar auto",
                    enabled = true,
                    isActive = activeControl == "auto_reframe",
                    onClick = onAutoReframeClick
                )
            }

            if (isVideo || isAudio || (isOverlay && !selectedClip.isImage)) {
                val enh = when (selectedClip) {
                    is VideoClip -> selectedClip.audioEnhancement
                    is AudioClip -> selectedClip.audioEnhancement
                    is OverlayClip -> selectedClip.audioEnhancement
                    else -> null
                }
                ContextualToolItem(
                    icon = Icons.Rounded.NoiseAware,
                    label = "Redução ruído",
                    enabled = true,
                    isActive = activeControl == "noise_reduction" || enh?.noiseReductionEnabled == true,
                    onClick = onNoiseReductionClick
                )
                ContextualToolItem(
                    icon = Icons.Rounded.RecordVoiceOver,
                    label = "Isolar voz",
                    enabled = true,
                    isActive = activeControl == "voice_isolation" ||
                        (enh != null && enh.voiceIsolationMode != VoiceIsolationMode.NONE),
                    onClick = onVoiceIsolationClick
                )
            }

            if (isVideo || isAudio) {
                val hasBeats = (selectedClip as? VideoClip)?.beatMarkers?.isNotEmpty() == true ||
                    (selectedClip as? AudioClip)?.beatMarkers?.isNotEmpty() == true
                ContextualToolItem(
                    icon = Icons.Rounded.GraphicEq,
                    label = "Ritmos",
                    enabled = !(selectedClip is VideoClip && selectedClip.isImage),
                    isActive = activeControl == "beats" || hasBeats,
                    onClick = onBeatsClick
                )
            }

            if (isVideo || isOverlay) {
                val isReversed = (selectedClip as? VideoClip)?.isReversed == true ||
                    (selectedClip as? OverlayClip)?.isReversed == true
                val isImg = (selectedClip as? VideoClip)?.isImage == true ||
                    (selectedClip as? OverlayClip)?.isImage == true

                ContextualToolItem(
                    icon = Icons.Rounded.AcUnit,
                    label = "Congelar",
                    enabled = true,
                    onClick = onFreezeClick
                )
                if (!isImg) {
                    ContextualToolItem(
                        icon = Icons.Rounded.Replay,
                        label = "Reverso",
                        enabled = true,
                        isActive = isReversed,
                        onClick = onReverseClick
                    )
                }
            }

            if (hasClip) {
                ContextualToolItem(
                    icon = Icons.Rounded.Link,
                    label = "Vincular",
                    enabled = true,
                    isActive = activeControl == "link" || selectedClip.linkGroupId != null,
                    onClick = onLinkClick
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

            ContextualToolItem(
                icon = Icons.Rounded.DeleteOutline,
                label = "Excluir",
                enabled = hasClip,
                onClick = onDeleteClick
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
                    .heightIn(min = 66.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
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
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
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
