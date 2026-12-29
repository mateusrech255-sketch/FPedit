package br.com.fpagency.fpedit.feature.editor.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.fpagency.fpedit.domain.assets.CloudCreativeAsset
import coil.compose.AsyncImage
import java.io.File
import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.AudioEnhancementSettings
import br.com.fpagency.fpedit.domain.model.AutoReframePreset
import br.com.fpagency.fpedit.domain.model.AutoReframeSpeed
import br.com.fpagency.fpedit.domain.model.BackgroundRemovalConfig
import br.com.fpagency.fpedit.domain.model.BackgroundRemovalMode
import br.com.fpagency.fpedit.domain.model.BeatGenerationMode
import br.com.fpagency.fpedit.domain.model.BeatMarker
import br.com.fpagency.fpedit.domain.model.CameraTrackingConfig
import br.com.fpagency.fpedit.domain.model.CameraTrackingTargetType
import br.com.fpagency.fpedit.domain.model.Clip
import br.com.fpagency.fpedit.domain.model.ClipAnimationCatalog
import br.com.fpagency.fpedit.domain.model.ClipAnimationCategory
import br.com.fpagency.fpedit.domain.model.ClipAnimationConfig
import br.com.fpagency.fpedit.domain.model.ClipMask
import br.com.fpagency.fpedit.domain.model.ClipStabilization
import br.com.fpagency.fpedit.domain.model.MaskType
import br.com.fpagency.fpedit.domain.model.OverlayClip
import br.com.fpagency.fpedit.domain.model.StabilizationLevel
import br.com.fpagency.fpedit.domain.model.StickerCategory
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.TextOverlay
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import br.com.fpagency.fpedit.domain.model.VideoFxPreset
import br.com.fpagency.fpedit.domain.model.ViralStickerCatalog
import br.com.fpagency.fpedit.domain.model.ViralStickerPreset
import br.com.fpagency.fpedit.domain.model.VoiceIsolationMode
import br.com.fpagency.fpedit.domain.timeline.endPositionUs
import java.util.Locale
import kotlin.math.abs

private val CapCutYellow = Color(0xFFFFD600)

@Composable
fun OpacityControlBar(
    currentOpacity: Float,
    onOpacityChanged: (Float) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var sliderVal by remember(currentOpacity) { mutableFloatStateOf(currentOpacity.coerceIn(0f, 1f)) }

    Surface(color = CapCutPanelBg, modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            InlinePanelHeader(
                title = "Opacidade",
                subtitle = "${(sliderVal * 100).toInt()}%",
                onReset = {
                    sliderVal = 1.0f
                    onOpacityChanged(1.0f)
                },
                onConfirm = onClose
            )

            Slider(
                value = sliderVal,
                onValueChange = {
                    sliderVal = it
                    onOpacityChanged(it)
                },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = CapCutCyan,
                    activeTrackColor = CapCutCyan,
                    inactiveTrackColor = Color(0xFF32323D)
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0f, 0.25f, 0.5f, 0.75f, 1.0f).forEach { preset ->
                    val isSelected = abs(sliderVal - preset) < 0.04f
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            sliderVal = preset
                            onOpacityChanged(preset)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CapCutCyan,
                            selectedLabelColor = Color.Black,
                            containerColor = CapCutCardBg,
                            labelColor = Color.White
                        ),
                        label = {
                            Text(
                                text = "${(preset * 100).toInt()}%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun MaskControlPanel(
    currentMask: ClipMask,
    onMaskChanged: (ClipMask) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(color = CapCutPanelBg, modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            InlinePanelHeader(
                title = "Mascarar",
                subtitle = if (currentMask.isActive()) "Arraste ou pince no vídeo" else "Selecione uma forma",
                onReset = if (currentMask.isActive()) {
                    { onMaskChanged(ClipMask()) }
                } else null,
                onConfirm = onClose
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MaskType.entries.forEach { maskType ->
                    val selected = currentMask.type == maskType
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val next = if (maskType == MaskType.NONE) {
                                ClipMask()
                            } else {
                                currentMask.copy(type = maskType).normalized()
                            }
                            onMaskChanged(next)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CapCutCyan,
                            selectedLabelColor = Color.Black,
                            containerColor = CapCutCardBg,
                            labelColor = Color.White
                        ),
                        label = {
                            Text(
                                text = maskType.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    )
                }
            }

            if (currentMask.isActive()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Suavizar", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, modifier = Modifier.width(66.dp))
                    Slider(
                        value = currentMask.feather,
                        onValueChange = { onMaskChanged(currentMask.copy(feather = it)) },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                        modifier = Modifier.weight(1f)
                    )
                    Text("${(currentMask.feather * 100).toInt()}%", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(34.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Rotação", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, modifier = Modifier.width(66.dp))
                    Slider(
                        value = currentMask.rotationDegrees,
                        onValueChange = { onMaskChanged(currentMask.copy(rotationDegrees = it)) },
                        valueRange = -180f..180f,
                        colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                        modifier = Modifier.weight(1f)
                    )
                    Text("${currentMask.rotationDegrees.toInt()}°", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(34.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (currentMask.type == MaskType.RECTANGLE) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).padding(end = 10.dp)
                        ) {
                            Text("Cantos", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, modifier = Modifier.width(46.dp))
                            Slider(
                                value = currentMask.cornerRadius,
                                onValueChange = { onMaskChanged(currentMask.copy(cornerRadius = it)) },
                                valueRange = 0f..0.5f,
                                colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    FilterChip(
                        selected = currentMask.inverted,
                        onClick = { onMaskChanged(currentMask.copy(inverted = !currentMask.inverted)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CapCutCyan,
                            selectedLabelColor = Color.Black,
                            containerColor = CapCutCardBg,
                            labelColor = Color.White
                        ),
                        label = { Text("Inverter", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    )
                }
            }
        }
    }
}

@Composable
fun BackgroundRemovalPanel(
    currentConfig: BackgroundRemovalConfig,
    onApplyAutoCutout: (invert: Boolean, edgeFeather: Float) -> Unit,
    onUpdateChromaKey: (BackgroundRemovalConfig) -> Unit,
    onResetBackgroundRemoval: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val chromaSwatches = remember {
        listOf("#00FF00", "#00CC44", "#0066FF", "#00C8FF", "#FFFFFF", "#111111")
    }
    var localInvert by remember(currentConfig.invertCutout) { mutableStateOf(currentConfig.invertCutout) }
    var localFeather by remember(currentConfig.edgeFeather) { mutableFloatStateOf(currentConfig.edgeFeather) }

    Surface(color = CapCutPanelBg, modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InlinePanelHeader(
                title = "Remoção de Fundo",
                subtitle = currentConfig.mode.label,
                onReset = if (currentConfig.isActive()) onResetBackgroundRemoval else null,
                onConfirm = onClose
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = currentConfig.mode == BackgroundRemovalMode.NONE,
                    onClick = onResetBackgroundRemoval,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CapCutCyan,
                        selectedLabelColor = Color.Black,
                        containerColor = CapCutCardBg,
                        labelColor = Color.White
                    ),
                    label = { Text("Original", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                )

                FilterChip(
                    selected = currentConfig.mode == BackgroundRemovalMode.AUTO_CUTOUT,
                    onClick = { onApplyAutoCutout(localInvert, localFeather) },
                    leadingIcon = {
                        Icon(Icons.Rounded.PersonRemove, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CapCutCyan,
                        selectedLabelColor = Color.Black,
                        containerColor = CapCutCardBg,
                        labelColor = Color.White
                    ),
                    label = { Text("Remoção auto", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                )

                FilterChip(
                    selected = currentConfig.mode == BackgroundRemovalMode.CHROMA_KEY,
                    onClick = {
                        onUpdateChromaKey(
                            currentConfig.copy(mode = BackgroundRemovalMode.CHROMA_KEY)
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Colorize, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CapCutCyan,
                        selectedLabelColor = Color.Black,
                        containerColor = CapCutCardBg,
                        labelColor = Color.White
                    ),
                    label = { Text("Chroma Key", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                )
            }

            if (currentConfig.mode == BackgroundRemovalMode.AUTO_CUTOUT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Borda", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, modifier = Modifier.width(44.dp))
                        Slider(
                            value = localFeather,
                            onValueChange = { localFeather = it },
                            onValueChangeFinished = { onApplyAutoCutout(localInvert, localFeather) },
                            valueRange = 0f..0.45f,
                            colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    FilterChip(
                        selected = localInvert,
                        onClick = {
                            val nextInv = !localInvert
                            localInvert = nextInv
                            onApplyAutoCutout(nextInv, localFeather)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CapCutCyan,
                            selectedLabelColor = Color.Black,
                            containerColor = CapCutCardBg,
                            labelColor = Color.White
                        ),
                        label = { Text("Inverter", fontSize = 11.sp) }
                    )
                }
            } else if (currentConfig.mode == BackgroundRemovalMode.CHROMA_KEY) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Cor", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                    chromaSwatches.forEach { hex ->
                        val isSelected = currentConfig.chromaColorHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(parseComposeColor(hex, Color.Green))
                                .border(
                                    width = if (isSelected) 2.2.dp else 1.dp,
                                    color = if (isSelected) CapCutCyan else Color.White.copy(alpha = 0.4f),
                                    shape = CircleShape
                                )
                                .clickable {
                                    onUpdateChromaKey(
                                        currentConfig.copy(
                                            mode = BackgroundRemovalMode.CHROMA_KEY,
                                            chromaColorHex = hex
                                        )
                                    )
                                }
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    FilterChip(
                        selected = currentConfig.invertCutout,
                        onClick = {
                            onUpdateChromaKey(currentConfig.copy(invertCutout = !currentConfig.invertCutout))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CapCutCyan,
                            selectedLabelColor = Color.Black,
                            containerColor = CapCutCardBg,
                            labelColor = Color.White
                        ),
                        label = { Text("Inverter", fontSize = 11.sp) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Intensidade", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, modifier = Modifier.width(68.dp))
                    Slider(
                        value = currentConfig.chromaSimilarity,
                        onValueChange = {
                            onUpdateChromaKey(
                                currentConfig.copy(
                                    mode = BackgroundRemovalMode.CHROMA_KEY,
                                    chromaSimilarity = it
                                )
                            )
                        },
                        valueRange = 0.05f..0.75f,
                        colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                        modifier = Modifier.weight(1f)
                    )
                    Text("${(currentConfig.chromaSimilarity * 100).toInt()}%", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(34.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Sombra", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, modifier = Modifier.width(68.dp))
                    Slider(
                        value = currentConfig.chromaSmoothness,
                        onValueChange = {
                            onUpdateChromaKey(
                                currentConfig.copy(
                                    mode = BackgroundRemovalMode.CHROMA_KEY,
                                    chromaSmoothness = it
                                )
                            )
                        },
                        valueRange = 0.01f..0.45f,
                        colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                        modifier = Modifier.weight(1f)
                    )
                    Text("${(currentConfig.chromaSmoothness * 100).toInt()}%", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(34.dp))
                }
            }
        }
    }
}

@Composable
fun NoiseReductionPanel(
    settings: AudioEnhancementSettings,
    onUpdate: (AudioEnhancementSettings) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(color = CapCutPanelBg, modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InlinePanelHeader(
                title = "Redução de Ruído",
                subtitle = if (settings.noiseReductionEnabled) "Ativo (${(settings.noiseReductionIntensity * 100).toInt()}%)" else "Desativado",
                onConfirm = onClose
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Reduzir chiado, vento e ruído ambiente",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Filtro espectral adaptativo STFT + corte de graves < 85Hz",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp
                    )
                }
                Switch(
                    checked = settings.noiseReductionEnabled,
                    onCheckedChange = { enabled ->
                        onUpdate(settings.copy(noiseReductionEnabled = enabled))
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = CapCutCyan
                    )
                )
            }

            if (settings.noiseReductionEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Intensidade", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, modifier = Modifier.width(68.dp))
                    Slider(
                        value = settings.noiseReductionIntensity,
                        onValueChange = { onUpdate(settings.copy(noiseReductionIntensity = it)) },
                        valueRange = 0.1f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                        modifier = Modifier.weight(1f)
                    )
                    Text("${(settings.noiseReductionIntensity * 100).toInt()}%", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(34.dp))
                }
            }
        }
    }
}

@Composable
fun VoiceIsolationPanel(
    settings: AudioEnhancementSettings,
    onUpdate: (AudioEnhancementSettings) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(color = CapCutPanelBg, modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InlinePanelHeader(
                title = "Isolamento de Voz",
                subtitle = settings.voiceIsolationMode.label,
                onConfirm = onClose
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VoiceIsolationMode.entries.forEach { mode ->
                    val selected = settings.voiceIsolationMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onUpdate(settings.copy(voiceIsolationMode = mode)) },
                        leadingIcon = if (mode != VoiceIsolationMode.NONE) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.RecordVoiceOver,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CapCutCyan,
                            selectedLabelColor = Color.Black,
                            containerColor = CapCutCardBg,
                            labelColor = Color.White
                        ),
                        label = {
                            Text(
                                text = mode.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (settings.voiceIsolationMode != VoiceIsolationMode.NONE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Força", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, modifier = Modifier.width(46.dp))
                    Slider(
                        value = settings.voiceIsolationIntensity,
                        onValueChange = { onUpdate(settings.copy(voiceIsolationIntensity = it)) },
                        valueRange = 0.1f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                        modifier = Modifier.weight(1f)
                    )
                    Text("${(settings.voiceIsolationIntensity * 100).toInt()}%", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(34.dp))
                }
            }
        }
    }
}

@Composable
fun StabilizationPanel(
    currentStabilization: ClipStabilization,
    onSelectLevel: (StabilizationLevel) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(color = CapCutPanelBg, modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InlinePanelHeader(
                title = "Estabilização",
                subtitle = if (currentStabilization.isActive()) {
                    "${currentStabilization.level.label} • Zoom ${String.format(Locale.ROOT, "%.2fx", currentStabilization.cropScale)}"
                } else {
                    "Desligado"
                },
                onConfirm = onClose
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StabilizationLevel.entries.forEach { level ->
                    val selected = currentStabilization.level == level
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectLevel(level) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CapCutCyan,
                            selectedLabelColor = Color.Black,
                            containerColor = CapCutCardBg,
                            labelColor = Color.White
                        ),
                        label = {
                            Text(
                                text = level.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun CameraTrackingPanel(
    config: CameraTrackingConfig,
    onConfigChange: (CameraTrackingConfig) -> Unit,
    onStartTracking: (CameraTrackingConfig) -> Unit,
    onClearTracking: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(color = CapCutPanelBg, modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InlinePanelHeader(
                title = "Rastreio da Câmera",
                subtitle = if (config.enabled) "Ativo (${config.trackedPointsCount} pontos)" else config.targetType.label,
                onReset = if (config.enabled) onClearTracking else null,
                onConfirm = onClose
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CameraTrackingTargetType.entries.forEach { type ->
                    val selected = config.targetType == type
                    val icon = when (type) {
                        CameraTrackingTargetType.FACE -> Icons.Rounded.Face
                        CameraTrackingTargetType.POINT -> Icons.Rounded.TouchApp
                        CameraTrackingTargetType.AUTO -> Icons.Rounded.CenterFocusStrong
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { onConfigChange(config.copy(targetType = type)) },
                        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CapCutCyan,
                            selectedLabelColor = Color.Black,
                            containerColor = CapCutCardBg,
                            labelColor = Color.White
                        ),
                        label = { Text(type.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (config.targetType == CameraTrackingTargetType.POINT) {
                Text(
                    text = "Toque ou arraste a mira ciano no vídeo para escolher o objeto a seguir.",
                    color = CapCutCyan,
                    fontSize = 11.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Zoom", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, modifier = Modifier.width(66.dp))
                Slider(
                    value = config.zoomStrength,
                    onValueChange = { onConfigChange(config.copy(zoomStrength = it)) },
                    valueRange = 1.10f..2.00f,
                    colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = String.format(Locale.ROOT, "%.2fx", config.zoomStrength),
                    color = Color.White,
                    fontSize = 11.sp,
                    modifier = Modifier.width(38.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Suavizar", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, modifier = Modifier.width(66.dp))
                Slider(
                    value = config.smoothing,
                    onValueChange = { onConfigChange(config.copy(smoothing = it)) },
                    valueRange = 0.2f..0.92f,
                    colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { onStartTracking(config) },
                    colors = ButtonDefaults.buttonColors(containerColor = CapCutCyan, contentColor = Color.Black),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Rastrear", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun AutoReframePanel(
    currentAspectRatio: Float,
    onApplyAutoReframe: (AutoReframePreset, AutoReframeSpeed, Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val initialPreset = remember(currentAspectRatio) {
        AutoReframePreset.entries.minByOrNull { abs(it.aspectRatio - currentAspectRatio) }
            ?: AutoReframePreset.RATIO_9_16
    }
    var selectedPreset by remember(initialPreset) { mutableStateOf(initialPreset) }
    var selectedSpeed by remember { mutableStateOf(AutoReframeSpeed.NORMAL) }
    var applyBlurBg by remember { mutableStateOf(true) }

    Surface(color = CapCutPanelBg, modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InlinePanelHeader(
                title = "Reequadramento Automático",
                subtitle = "${selectedPreset.label} • ${selectedSpeed.label}",
                onConfirm = onClose
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AutoReframePreset.entries.forEach { preset ->
                    FilterChip(
                        selected = selectedPreset == preset,
                        onClick = { selectedPreset = preset },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CapCutCyan,
                            selectedLabelColor = Color.Black,
                            containerColor = CapCutCardBg,
                            labelColor = Color.White
                        ),
                        label = { Text(preset.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AutoReframeSpeed.entries.forEach { spd ->
                    FilterChip(
                        selected = selectedSpeed == spd,
                        onClick = { selectedSpeed = spd },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CapCutCyan,
                            selectedLabelColor = Color.Black,
                            containerColor = CapCutCardBg,
                            labelColor = Color.White
                        ),
                        label = { Text(spd.label, fontSize = 11.sp) }
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Button(
                    onClick = { onApplyAutoReframe(selectedPreset, selectedSpeed, applyBlurBg) },
                    colors = ButtonDefaults.buttonColors(containerColor = CapCutCyan, contentColor = Color.Black),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Rounded.AspectRatio, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Aplicar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun BeatsControlPanel(
    beats: List<BeatMarker>,
    isNearBeatAtPlayhead: Boolean,
    onGenerateAutoBeats: (BeatGenerationMode) -> Unit,
    onToggleBeatAtPlayhead: () -> Unit,
    onPreviousBeat: () -> Unit,
    onNextBeat: () -> Unit,
    onClearAllBeats: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(color = CapCutPanelBg, modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InlinePanelHeader(
                title = "Ritmos (Batidas)",
                subtitle = "${beats.size} marcações",
                onReset = if (beats.isNotEmpty()) onClearAllBeats else null,
                onConfirm = onClose
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BeatGenerationMode.entries.forEach { mode ->
                    FilterChip(
                        selected = false,
                        onClick = { onGenerateAutoBeats(mode) },
                        leadingIcon = {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = CapCutYellow, modifier = Modifier.size(16.dp))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CapCutCardBg,
                            labelColor = Color.White
                        ),
                        label = { Text(mode.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPreviousBeat, enabled = beats.isNotEmpty()) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Ritmo anterior",
                            tint = if (beats.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.3f)
                        )
                    }
                    Text(
                        text = if (beats.isEmpty()) "Sem ritmos" else "${beats.size} batidas",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp
                    )
                    IconButton(onClick = onNextBeat, enabled = beats.isNotEmpty()) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Próximo ritmo",
                            tint = if (beats.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.3f)
                        )
                    }
                }

                Button(
                    onClick = onToggleBeatAtPlayhead,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isNearBeatAtPlayhead) Color(0xFFFF5252) else CapCutYellow,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(
                        imageVector = if (isNearBeatAtPlayhead) Icons.Rounded.Remove else Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isNearBeatAtPlayhead) "Excluir ritmo" else "Adicionar ritmo",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun LinkClipsInlinePanel(
    selectedClip: Clip,
    candidateEntries: List<Pair<TrackType, Clip>>,
    onToggleLinkWith: (Clip) -> Unit,
    onAutoLinkOverlapping: () -> Unit,
    onUnlinkAll: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeGroupId = selectedClip.linkGroupId
    val linkedPartners = remember(activeGroupId, candidateEntries) {
        if (activeGroupId == null) emptyList()
        else candidateEntries.filter { it.second.linkGroupId == activeGroupId }
    }

    Surface(color = CapCutPanelBg, modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InlinePanelHeader(
                title = "Vincular Clipes",
                subtitle = if (activeGroupId != null) "${linkedPartners.size + 1} vinculados" else "Desvinculado",
                onReset = if (activeGroupId != null) onUnlinkAll else null,
                onConfirm = onClose
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAutoLinkOverlapping,
                    colors = ButtonDefaults.buttonColors(containerColor = CapCutCyan, contentColor = Color.Black),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(34.dp)
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Vincular sobrepostos", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                if (activeGroupId != null) {
                    Button(
                        onClick = onUnlinkAll,
                        colors = ButtonDefaults.buttonColors(containerColor = CapCutCardBg, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Desvincular", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (candidateEntries.isEmpty()) {
                Text(
                    text = "Adicione áudio, camada, texto ou legenda para vincular a este clipe.",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 11.sp
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    candidateEntries.forEach { (trackType, candidate) ->
                        val isLinked = activeGroupId != null && candidate.linkGroupId == activeGroupId
                        val overlaps = candidate.startPositionUs < selectedClip.endPositionUs &&
                            candidate.endPositionUs > selectedClip.startPositionUs
                        val trackLabel = when (trackType) {
                            TrackType.VIDEO -> "Vídeo"
                            TrackType.AUDIO -> (candidate as? AudioClip)?.title?.ifBlank { "Áudio" } ?: "Áudio"
                            TrackType.OVERLAY -> "Camada"
                            TrackType.TEXT -> (candidate as? TextOverlay)?.content?.take(12)?.ifBlank { "Texto" } ?: "Texto"
                            TrackType.SUBTITLE -> (candidate as? SubtitleClip)?.text?.take(12)?.ifBlank { "Legenda" } ?: "Legenda"
                            TrackType.EFFECT -> "Efeito"
                        }
                        val timeRange = String.format(
                            Locale.ROOT,
                            "%.1fs",
                            candidate.startPositionUs / 1_000_000f
                        )
                        FilterChip(
                            selected = isLinked,
                            onClick = { onToggleLinkWith(candidate) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isLinked) Icons.Rounded.Check else Icons.Rounded.Link,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CapCutCyan,
                                selectedLabelColor = Color.Black,
                                containerColor = if (overlaps) Color(0xFF232838) else CapCutCardBg,
                                labelColor = Color.White
                            ),
                            label = {
                                Text(
                                    text = "$trackLabel ($timeRange)",
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CapCutProcessingOverlay(
    title: String,
    progress: Float?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(Color(0xB8050608))
            .clickable(enabled = true, onClick = {}),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xFF171820),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoFixHigh,
                    contentDescription = null,
                    tint = CapCutCyan,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        color = CapCutCyan,
                        trackColor = Color(0xFF2B2D3A),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                    Text(
                        text = "${(progress.coerceIn(0f, 1f) * 100).toInt()}%",
                        color = CapCutCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    LinearProgressIndicator(
                        color = CapCutCyan,
                        trackColor = Color(0xFF2B2D3A),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }
        }
    }
}

@Composable
fun ClipAnimationPanel(
    currentConfig: ClipAnimationConfig,
    clipDurationUs: Long,
    onUpdateConfig: (ClipAnimationConfig) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf(ClipAnimationCategory.IN) }
    val presets = remember(selectedCategory) { ClipAnimationCatalog.presetsFor(selectedCategory) }
    val activeId = when (selectedCategory) {
        ClipAnimationCategory.IN -> currentConfig.inPresetId
        ClipAnimationCategory.OUT -> currentConfig.outPresetId
        ClipAnimationCategory.COMBO -> currentConfig.comboPresetId
    }
    val maxDurSec = (clipDurationUs / 1_000_000f).coerceIn(0.4f, 2.0f)
    val currentDurSec = when (selectedCategory) {
        ClipAnimationCategory.IN -> (currentConfig.inDurationUs / 1_000_000f).coerceIn(0.2f, maxDurSec)
        ClipAnimationCategory.OUT -> (currentConfig.outDurationUs / 1_000_000f).coerceIn(0.2f, maxDurSec)
        ClipAnimationCategory.COMBO -> maxDurSec
    }

    Surface(
        color = CapCutPanelBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InlinePanelHeader(
                title = "Animação",
                subtitle = if (currentConfig.isActive()) "Ativa" else "Nenhuma",
                onReset = if (currentConfig.isActive()) {
                    { onUpdateConfig(ClipAnimationConfig()) }
                } else {
                    null
                },
                onConfirm = onClose
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ClipAnimationCategory.entries.forEach { cat ->
                    val isSelected = selectedCategory == cat
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedCategory = cat },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CapCutCyan,
                            selectedLabelColor = Color(0xFF061318),
                            containerColor = CapCutCardBg,
                            labelColor = Color.White
                        ),
                        label = { Text(cat.label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { preset ->
                    val selected = activeId == preset.id
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) Color(0xFF153139) else CapCutCardBg,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (selected) 1.4.dp else 0.8.dp,
                                color = if (selected) CapCutCyan else Color(0xFF2B2E3B),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                val next = when (selectedCategory) {
                                    ClipAnimationCategory.IN -> currentConfig.copy(inPresetId = preset.id)
                                    ClipAnimationCategory.OUT -> currentConfig.copy(outPresetId = preset.id)
                                    ClipAnimationCategory.COMBO -> currentConfig.copy(comboPresetId = preset.id)
                                }
                                onUpdateConfig(next)
                            }
                    ) {
                        Text(
                            text = preset.label,
                            color = if (selected) CapCutCyan else Color.White,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            if (selectedCategory != ClipAnimationCategory.COMBO && activeId != "none" && maxDurSec > 0.25f) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Duração",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 11.sp
                    )
                    Slider(
                        value = currentDurSec,
                        onValueChange = { sec ->
                            val us = (sec * 1_000_000L).toLong()
                            val next = when (selectedCategory) {
                                ClipAnimationCategory.IN -> currentConfig.copy(inDurationUs = us)
                                ClipAnimationCategory.OUT -> currentConfig.copy(outDurationUs = us)
                                ClipAnimationCategory.COMBO -> currentConfig
                            }
                            onUpdateConfig(next)
                        },
                        valueRange = 0.2f..maxDurSec,
                        colors = SliderDefaults.colors(
                            thumbColor = CapCutCyan,
                            activeTrackColor = CapCutCyan,
                            inactiveTrackColor = Color(0xFF32323D)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = String.format(Locale.ROOT, "%.1fs", currentDurSec),
                        color = CapCutCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun VideoEffectsInlinePanel(
    activeEffects: List<String>,
    onToggleEffect: (effectId: String, applyToAll: Boolean) -> Unit,
    onClearEffects: (applyToAll: Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    cloudEffects: List<CloudCreativeAsset> = emptyList(),
    downloadingIds: Set<String> = emptySet(),
    isSyncingCloud: Boolean = false,
    onSelectCloudEffect: (CloudCreativeAsset, Boolean) -> Unit = { _, _ -> },
    onRefreshCloud: () -> Unit = {}
) {
    var applyToAll by remember { mutableStateOf(false) }
    val activeSet = remember(activeEffects) { activeEffects.toSet() }

    Surface(
        color = CapCutPanelBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    InlinePanelHeader(
                        title = "Efeitos Visuais (FX)",
                        subtitle = if (activeSet.isEmpty()) "Nenhum" else "${activeSet.size} ativo(s)",
                        onReset = if (activeSet.isNotEmpty()) {
                            { onClearEffects(applyToAll) }
                        } else {
                            null
                        },
                        onConfirm = onClose
                    )
                }
                if (cloudEffects.isNotEmpty() || isSyncingCloud) {
                    Spacer(modifier = Modifier.width(8.dp))
                    CloudCatalogSyncChip(isSyncing = isSyncingCloud, onClick = onRefreshCloud)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VideoFxPreset.entries.forEach { preset ->
                    val isSelected = if (preset == VideoFxPreset.NONE) {
                        activeSet.isEmpty()
                    } else {
                        preset.id in activeSet
                    }
                    val accent = Color(preset.accentHex)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) accent.copy(alpha = 0.22f) else CapCutCardBg,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = if (isSelected) 1.5.dp else 0.8.dp,
                                color = if (isSelected) accent else Color(0xFF2B2E3B),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                if (preset == VideoFxPreset.NONE) {
                                    onClearEffects(applyToAll)
                                } else {
                                    onToggleEffect(preset.id, applyToAll)
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = preset.badge,
                                color = accent,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = preset.label,
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                cloudEffects.forEach { asset ->
                    val isSelected = asset.id in activeSet
                    val isDownloading = asset.id in downloadingIds
                    val accent = parseComposeColor(asset.accentHex, CapCutCyan)
                    Box(
                        modifier = Modifier
                            .width(92.dp)
                            .height(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(buildAssetPreviewBrush(asset))
                            .border(
                                width = if (isSelected) 2.dp else 0.9.dp,
                                color = if (isSelected) CapCutCyan else accent.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onSelectCloudEffect(asset, applyToAll) }
                    ) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = asset.badge ?: "FX",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                            Text(
                                text = asset.name,
                                color = Color.White,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        CloudAssetStatusBadges(
                            isDownloaded = asset.isDownloaded,
                            isDownloading = isDownloading,
                            isPro = asset.isPro,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { applyToAll = !applyToAll },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Aplicar efeitos a todos os clipes",
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 12.sp
                )
                Switch(
                    checked = applyToAll,
                    onCheckedChange = { applyToAll = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF061318), checkedTrackColor = CapCutCyan)
                )
            }
        }
    }
}

@Composable
fun AudioFadeControlPanel(
    fadeInUs: Long,
    fadeOutUs: Long,
    clipDurationUs: Long,
    hasMusicClips: Boolean,
    onFadesChanged: (fadeInUs: Long, fadeOutUs: Long) -> Unit,
    onSmartDuckingClick: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val maxFadeSec = ((clipDurationUs / 1_000_000f) * 0.5f).coerceIn(0.5f, 5.0f)
    var fadeInSec by remember(fadeInUs) { mutableFloatStateOf((fadeInUs / 1_000_000f).coerceIn(0f, maxFadeSec)) }
    var fadeOutSec by remember(fadeOutUs) { mutableFloatStateOf((fadeOutUs / 1_000_000f).coerceIn(0f, maxFadeSec)) }

    Surface(
        color = CapCutPanelBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InlinePanelHeader(
                title = "Fade & Mixagem",
                subtitle = String.format(Locale.ROOT, "In %.1fs • Out %.1fs", fadeInSec, fadeOutSec),
                onReset = if (fadeInSec > 0.05f || fadeOutSec > 0.05f) {
                    {
                        fadeInSec = 0f
                        fadeOutSec = 0f
                        onFadesChanged(0L, 0L)
                    }
                } else {
                    null
                },
                onConfirm = onClose
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Fade In", color = Color.White.copy(alpha = 0.85f), fontSize = 11.5.sp, modifier = Modifier.width(56.dp))
                Slider(
                    value = fadeInSec,
                    onValueChange = {
                        fadeInSec = it
                        onFadesChanged((it * 1_000_000L).toLong(), (fadeOutSec * 1_000_000L).toLong())
                    },
                    valueRange = 0f..maxFadeSec,
                    colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                    modifier = Modifier.weight(1f)
                )
                Text(String.format(Locale.ROOT, "%.1fs", fadeInSec), color = CapCutCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Fade Out", color = Color.White.copy(alpha = 0.85f), fontSize = 11.5.sp, modifier = Modifier.width(56.dp))
                Slider(
                    value = fadeOutSec,
                    onValueChange = {
                        fadeOutSec = it
                        onFadesChanged((fadeInSec * 1_000_000L).toLong(), (it * 1_000_000L).toLong())
                    },
                    valueRange = 0f..maxFadeSec,
                    colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                    modifier = Modifier.weight(1f)
                )
                Text(String.format(Locale.ROOT, "%.1fs", fadeOutSec), color = CapCutCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            if (hasMusicClips) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF13262F),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .border(0.8.dp, CapCutCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .clickable(onClick = onSmartDuckingClick)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = CapCutCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-Ducking Inteligente (1 Toque)",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Abaixa músicas de fundo para destacar a voz e legendas",
                                color = Color(0xFFA0AABB),
                                fontSize = 10.5.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StickersInlinePanel(
    onSelectSticker: (ViralStickerPreset) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    cloudStickers: List<CloudCreativeAsset> = emptyList(),
    downloadingIds: Set<String> = emptySet(),
    isSyncingCloud: Boolean = false,
    onSelectCloudSticker: (CloudCreativeAsset) -> Unit = {},
    onRefreshCloud: () -> Unit = {}
) {
    var showCloudTab by remember { mutableStateOf(cloudStickers.isNotEmpty()) }
    var selectedCategory by remember { mutableStateOf(StickerCategory.VIRAL) }
    val stickers = remember(selectedCategory) { ViralStickerCatalog.presetsFor(selectedCategory) }

    Surface(
        color = CapCutPanelBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    InlinePanelHeader(
                        title = "Stickers & CTAs Virais",
                        subtitle = "1 toque para adicionar na agulha",
                        onConfirm = onClose
                    )
                }
                if (cloudStickers.isNotEmpty() || isSyncingCloud) {
                    Spacer(modifier = Modifier.width(8.dp))
                    CloudCatalogSyncChip(isSyncing = isSyncingCloud, onClick = onRefreshCloud)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (cloudStickers.isNotEmpty()) {
                    FilterChip(
                        selected = showCloudTab,
                        onClick = { showCloudTab = true },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CapCutCyan,
                            selectedLabelColor = Color(0xFF061318),
                            containerColor = CapCutCardBg,
                            labelColor = Color.White
                        ),
                        label = { Text("Nuvem", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                    )
                }
                StickerCategory.entries.forEach { cat ->
                    val selected = !showCloudTab && selectedCategory == cat
                    FilterChip(
                        selected = selected,
                        onClick = {
                            showCloudTab = false
                            selectedCategory = cat
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CapCutCyan,
                            selectedLabelColor = Color(0xFF061318),
                            containerColor = CapCutCardBg,
                            labelColor = Color.White
                        ),
                        label = { Text(cat.label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showCloudTab && cloudStickers.isNotEmpty()) {
                    cloudStickers.forEach { asset ->
                        val isDownloading = asset.id in downloadingIds
                        val pngPath = asset.localExtraFilePath?.takeIf { it.isNotBlank() && File(it).exists() }
                        Box(
                            modifier = Modifier
                                .width(104.dp)
                                .height(58.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(buildAssetPreviewBrush(asset))
                                .border(0.9.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                                .clickable { onSelectCloudSticker(asset) }
                        ) {
                            if (pngPath != null) {
                                AsyncImage(
                                    model = File(pngPath),
                                    contentDescription = asset.name,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(6.dp)
                                )
                            } else {
                                Text(
                                    text = asset.previewText ?: asset.name,
                                    color = Color.White,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(horizontal = 6.dp)
                                )
                            }
                            CloudAssetStatusBadges(
                                isDownloaded = asset.isDownloaded,
                                isDownloading = isDownloading,
                                isPro = asset.isPro,
                                modifier = Modifier.matchParentSize()
                            )
                        }
                    }
                } else {
                    stickers.forEach { sticker ->
                        val bgColor = sticker.bgColorHex?.let { parseComposeColor(it, CapCutCardBg) } ?: CapCutCardBg
                        val fgColor = parseComposeColor(sticker.textColorHex, Color.White)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = bgColor,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .border(0.8.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                                .clickable { onSelectSticker(sticker) }
                        ) {
                            Text(
                                text = sticker.text,
                                color = fgColor,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

