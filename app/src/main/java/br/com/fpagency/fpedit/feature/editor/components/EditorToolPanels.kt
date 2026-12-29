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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMerge
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import android.net.Uri
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Adjust
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brightness1
import androidx.compose.material.icons.rounded.Brightness2
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Deblur
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vignette
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbIncandescent
import androidx.compose.material.icons.rounded.WbSunny
import coil.compose.AsyncImage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.draw.blur
import androidx.compose.ui.layout.ContentScale
import br.com.fpagency.fpedit.data.media.BuiltInSfx
import br.com.fpagency.fpedit.domain.assets.CloudAssetRuntimeRegistry
import br.com.fpagency.fpedit.domain.assets.CloudCreativeAsset
import br.com.fpagency.fpedit.domain.export.ExportEstimator
import br.com.fpagency.fpedit.domain.model.AdjustParamType
import br.com.fpagency.fpedit.domain.model.AdjustQualityCatalog
import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.AutoCaptionConfig
import br.com.fpagency.fpedit.domain.model.CanvasBackground
import br.com.fpagency.fpedit.domain.model.CanvasBackgroundCatalog
import br.com.fpagency.fpedit.domain.model.CanvasBackgroundType
import br.com.fpagency.fpedit.domain.model.CaptionLanguage
import br.com.fpagency.fpedit.domain.model.CaptionSourceType
import br.com.fpagency.fpedit.domain.model.CaptionTemplate
import br.com.fpagency.fpedit.domain.model.CaptionTemplateCatalog
import br.com.fpagency.fpedit.domain.model.ImageAdjustments
import br.com.fpagency.fpedit.domain.model.OverlayClip
import br.com.fpagency.fpedit.domain.model.SpeedCurvePreset
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.TextOverlay
import br.com.fpagency.fpedit.domain.model.VideoClip
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.EmojiEmotions
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

internal val CapCutCyan = Color(0xFF00D8F5)
internal val CapCutPanelBg = Color(0xFF151519)
internal val CapCutCardBg = Color(0xFF202027)

@Composable
fun ExitEditorDialog(
    onSaveDraft: () -> Unit,
    onDiscardChanges: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1E1E22),
        titleContentColor = Color.White,
        textContentColor = Color.White.copy(alpha = 0.8f),
        title = {
            Text(
                text = "Sair da edição?",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "Deseja salvar suas alterações como rascunho ou descartar as modificações antes de sair?"
            )
        },
        confirmButton = {
            Button(
                onClick = onSaveDraft,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CapCutCyan,
                    contentColor = Color(0xFF090B0D)
                )
            ) {
                Text("Salvar rascunho", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onDismiss) {
                    Text("Continuar", color = Color.White.copy(alpha = 0.7f))
                }
                TextButton(onClick = onDiscardChanges) {
                    Text("Descartar", color = Color(0xFFFF6B6B))
                }
            }
        }
    )
}

/**
 * Seletor suspenso estilo CapCut (ancorado abaixo da barra superior direita)
 * para Resolução, Taxa de Quadros (FPS) e estimativa dinâmica de tamanho em MB.
 */
@Composable
fun ExportQualityPopover(
    currentResolution: String,
    currentFrameRate: Int,
    durationUs: Long,
    onSelectQuality: (resolution: String, frameRate: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedRes by remember(currentResolution) { mutableStateOf(currentResolution) }
    var selectedFps by remember(currentFrameRate) { mutableIntStateOf(currentFrameRate) }

    val resolutions = listOf("720p", "1080p", "2K", "4K")
    val frameRates = listOf(24, 25, 30, 50, 60, 90, 120, 144)

    val baseBitrateMbps = when {
        selectedRes.equals("4K", ignoreCase = true) -> 35
        selectedRes.equals("2K", ignoreCase = true) -> 22
        selectedRes.equals("720p", ignoreCase = true) -> 6
        else -> 12
    }
    val effectiveBitrate = when {
        selectedFps >= 120 -> (baseBitrateMbps * 1.9f).toInt()
        selectedFps >= 90 -> (baseBitrateMbps * 1.6f).toInt()
        selectedFps >= 50 -> (baseBitrateMbps * 1.35f).toInt()
        else -> baseBitrateMbps
    }
    val estimatedBytes = ExportEstimator.calculateSizeBytes(effectiveBitrate, durationUs.coerceAtLeast(1_000_000L))
    val estimatedMb = estimatedBytes / (1024.0 * 1024.0)

    val resDescription = when {
        selectedRes.equals("4K", ignoreCase = true) -> "Ultra HD para telas grandes e máxima nitidez"
        selectedRes.equals("2K", ignoreCase = true) -> "Alta definição 1440p com ótimo detalhe"
        selectedRes.equals("720p", ignoreCase = true) -> "Arquivo leve para compartilhamento rápido"
        else -> "Alta definição recomendada para redes sociais"
    }
    val fpsDescription = when (selectedFps) {
        24 -> "Visual cinematográfico padrão de filmes"
        25 -> "Padrão de transmissão PAL"
        30 -> "Reprodução fluida padrão para vídeos"
        50 -> "Alta fluidez para cenas com movimento"
        60 -> "Reprodução ultra suave para jogos e esportes"
        90 -> "Alta taxa 90fps para telas fluidas"
        120 -> "Fluidez extrema 120Hz/120fps para ação e slow-mo"
        144 -> "Máxima fluidez 144fps para telas e jogos high-refresh"
        else -> "Reprodução suave em alta taxa de quadros"
    }

    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(-24, 150),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF1A1A20),
            tonalElevation = 8.dp,
            shadowElevation = 14.dp,
            modifier = Modifier
                .statusBarsPadding()
                .widthIn(min = 290.dp, max = 336.dp)
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Qualidade de Exportação",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(26.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Fechar",
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Resolução segmentada estilo CapCut
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Resolução", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(selectedRes.uppercase(), color = CapCutCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF25252D))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        resolutions.forEach { res ->
                            val isSelected = selectedRes.equals(res, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) CapCutCyan else Color.Transparent)
                                    .clickable {
                                        selectedRes = res
                                        onSelectQuality(res, selectedFps)
                                    }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = res.uppercase(),
                                    color = if (isSelected) Color.Black else Color.White.copy(alpha = 0.85f),
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                    Text(
                        text = resDescription,
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 11.sp
                    )
                }

                // Taxa de quadros segmentada estilo CapCut
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Taxa de quadros", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("$selectedFps fps", color = CapCutCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF25252D))
                            .horizontalScroll(rememberScrollState())
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        frameRates.forEach { fps ->
                            val isSelected = selectedFps == fps
                            Box(
                                modifier = Modifier
                                    .widthIn(min = 42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) CapCutCyan else Color.Transparent)
                                    .clickable {
                                        selectedFps = fps
                                        onSelectQuality(selectedRes, fps)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = fps.toString(),
                                    color = if (isSelected) Color.Black else Color.White.copy(alpha = 0.85f),
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                    Text(
                        text = fpsDescription,
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 11.sp
                    )
                }

                // Estimativa de tamanho do arquivo (idêntico ao CapCut)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF22222A),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tamanho estimado:",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 12.sp
                        )
                        Text(
                            text = String.format(Locale.ROOT, "~%.1f MB", estimatedMb.coerceAtLeast(0.5)),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun InlinePanelHeader(
    title: String,
    subtitle: String? = null,
    onCancel: (() -> Unit)? = null,
    onReset: (() -> Unit)? = null,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            onCancel != null -> {
                IconButton(onClick = onCancel, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cancelar",
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            onReset != null -> {
                IconButton(onClick = onReset, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = "Redefinir",
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            else -> {
                Spacer(modifier = Modifier.width(30.dp))
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = CapCutCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        IconButton(
            onClick = onConfirm,
            enabled = confirmEnabled,
            modifier = Modifier.size(30.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Confirmar",
                tint = if (confirmEnabled) CapCutCyan else Color.White.copy(alpha = 0.3f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun SpeedControlBar(
    currentSpeed: Float,
    sourceDurationUs: Long,
    onSpeedChanged: (Float) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    showCurveTab: Boolean = true,
    onApplySpeedCurvePreset: (SpeedCurvePreset) -> Unit = {}
) {
    var modeTab by remember { mutableIntStateOf(0) } // 0 = Normal, 1 = Curva
    var sliderSpeed by remember(currentSpeed) { mutableFloatStateOf(currentSpeed.coerceIn(0.25f, 4.0f)) }
    val oldDurationUs = (sourceDurationUs / currentSpeed.coerceAtLeast(0.1f)).toLong()
    val newDurationUs = (sourceDurationUs / sliderSpeed.coerceAtLeast(0.1f)).toLong()
    val durationLabel = if (modeTab == 0) {
        String.format(
            Locale.ROOT,
            "%.2fx  •  %.1fs → %.1fs",
            sliderSpeed,
            oldDurationUs / 1_000_000f,
            newDurationUs / 1_000_000f
        )
    } else {
        "Rampas dinâmicas em 1 toque"
    }

    Surface(
        color = CapCutPanelBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            InlinePanelHeader(
                title = if (modeTab == 0) "Velocidade Normal" else "Curva de Velocidade",
                subtitle = durationLabel,
                onConfirm = onClose
            )

            if (showCurveTab) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Normal", "Curva (Ramp)").forEachIndexed { idx, label ->
                        val selected = modeTab == idx
                        FilterChip(
                            selected = selected,
                            onClick = { modeTab = idx },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CapCutCyan,
                                selectedLabelColor = Color(0xFF061318),
                                containerColor = CapCutCardBg,
                                labelColor = Color.White
                            ),
                            label = { Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
            }

            if (modeTab == 0) {
                Slider(
                    value = sliderSpeed,
                    onValueChange = { sliderSpeed = it },
                    onValueChangeFinished = { onSpeedChanged(sliderSpeed) },
                    valueRange = 0.25f..4.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = CapCutCyan,
                        activeTrackColor = CapCutCyan,
                        inactiveTrackColor = Color(0xFF32323D)
                    )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f, 4.0f).forEach { preset ->
                        val isSelected = abs(sliderSpeed - preset) < 0.04f
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                sliderSpeed = preset
                                onSpeedChanged(preset)
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CapCutCyan,
                                selectedLabelColor = Color.Black,
                                containerColor = CapCutCardBg,
                                labelColor = Color.White
                            ),
                            label = { Text("${preset}x", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpeedCurvePreset.entries.forEach { preset ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CapCutCardBg,
                            modifier = Modifier
                                .width(104.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(0.8.dp, Color(0xFF2B2E3B), RoundedCornerShape(12.dp))
                                .clickable { onApplySpeedCurvePreset(preset) }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(28.dp)
                                ) {
                                    val path = Path()
                                    val segs = preset.segmentRatiosAndSpeeds
                                    var xAcc = 0f
                                    segs.forEachIndexed { i, (ratio, spd) ->
                                        val normY = 1f - ((spd - 0.25f) / 3.0f).coerceIn(0f, 1f)
                                        val px = xAcc * size.width
                                        val py = normY * size.height
                                        val endX = (xAcc + ratio) * size.width
                                        if (i == 0) {
                                            path.moveTo(px, py)
                                        } else {
                                            path.lineTo(px, py)
                                        }
                                        path.lineTo(endX, py)
                                        xAcc += ratio
                                    }
                                    drawPath(
                                        path = path,
                                        color = CapCutCyan,
                                        style = Stroke(width = 2.dp.toPx())
                                    )
                                }
                                Text(
                                    text = preset.label,
                                    color = Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VolumeControlBar(
    currentVolume: Float,
    isMuted: Boolean,
    onVolumeChanged: (Float) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var sliderVol by remember(currentVolume, isMuted) {
        mutableFloatStateOf(if (isMuted) 0f else currentVolume.coerceIn(0f, 10f))
    }

    Surface(
        color = CapCutPanelBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            InlinePanelHeader(
                title = "Volume",
                subtitle = "${(sliderVol * 100).toInt()}%${if (sliderVol > 1.0f) " (Boost)" else ""}",
                onReset = {
                    sliderVol = 1.0f
                    onVolumeChanged(1.0f)
                },
                onConfirm = onClose
            )

            Slider(
                value = sliderVol,
                onValueChange = {
                    sliderVol = it
                    onVolumeChanged(it)
                },
                valueRange = 0f..10f,
                colors = SliderDefaults.colors(
                    thumbColor = if (sliderVol > 1.0f) Color(0xFFFFD600) else CapCutCyan,
                    activeTrackColor = if (sliderVol > 1.0f) Color(0xFFFFD600) else CapCutCyan,
                    inactiveTrackColor = Color(0xFF32323D)
                )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0f, 1.0f, 2.0f, 5.0f, 10.0f).forEach { preset ->
                    val isSelected = abs(sliderVol - preset) < 0.12f
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            sliderVol = preset
                            onVolumeChanged(preset)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (preset > 1.0f) Color(0xFFFFD600) else CapCutCyan,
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
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun AspectRatioInlinePanel(
    currentRatioLabel: String,
    onSelectRatio: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CapCutPanelBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            InlinePanelHeader(
                title = "Proporção",
                subtitle = currentRatioLabel,
                onConfirm = onClose
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val options = listOf(
                    Triple("16:9", 30.dp, 18.dp),
                    Triple("9:16", 16.dp, 28.dp),
                    Triple("1:1", 22.dp, 22.dp)
                )
                options.forEach { (ratio, boxW, boxH) ->
                    val isSelected = currentRatioLabel == ratio
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) Color(0xFF1A2930) else CapCutCardBg)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) CapCutCyan else Color.White.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectRatio(ratio) }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = boxW, height = boxH)
                                .border(
                                    width = 1.5.dp,
                                    color = if (isSelected) CapCutCyan else Color.White.copy(alpha = 0.75f),
                                    shape = RoundedCornerShape(3.dp)
                                )
                        )
                        Text(
                            text = ratio,
                            color = if (isSelected) CapCutCyan else Color.White,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

// --- ÁUDIO (Nível 2 + Painéis Inline) ---
@Composable
fun AudioCategoryDock(
    isRecording: Boolean,
    recordingDurationMs: Long,
    selectedAudioClip: AudioClip?,
    activeSubPanel: String?,
    onBackClick: () -> Unit,
    onImportMusic: () -> Unit,
    onToggleSfxPanel: () -> Unit,
    onToggleRecording: () -> Unit,
    onOpenVolumePanel: () -> Unit,
    onToggleMuteAudio: () -> Unit,
    onOpenBeatsPanel: () -> Unit = {},
    onOpenNoiseReductionPanel: () -> Unit = {},
    onOpenVoiceIsolationPanel: () -> Unit = {},
    onOpenLinkPanel: () -> Unit = {},
    onOpenFadePanel: () -> Unit = {},
    onSmartDuckingClick: () -> Unit = {},
    onDeleteSelectedAudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    CapCutLevel2Dock(onBackClick = onBackClick, modifier = modifier) {
        ContextualToolItem(
            icon = Icons.Rounded.LibraryMusic,
            label = "Música",
            enabled = true,
            onClick = onImportMusic
        )
        ContextualToolItem(
            icon = Icons.Rounded.MusicNote,
            label = "Efeitos SFX",
            enabled = true,
            isActive = activeSubPanel == "sfx",
            onClick = onToggleSfxPanel
        )
        ContextualToolItem(
            icon = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
            label = if (isRecording) "Parar (${recordingDurationMs / 1000}s)" else "Gravar",
            enabled = true,
            isActive = isRecording || activeSubPanel == "voiceover",
            tintOverride = if (isRecording) Color(0xFFFF5252) else null,
            onClick = onToggleRecording
        )
        ContextualToolItem(
            icon = Icons.Rounded.AutoAwesome,
            label = "Auto-Duck",
            enabled = true,
            onClick = onSmartDuckingClick
        )
        if (selectedAudioClip != null) {
            ContextualToolItem(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                label = "Volume",
                enabled = true,
                isActive = activeSubPanel == "volume",
                onClick = onOpenVolumePanel
            )
            ContextualToolItem(
                icon = Icons.Rounded.Gradient,
                label = "Fade",
                enabled = true,
                isActive = activeSubPanel == "audio_fade" || selectedAudioClip.fadeInUs > 0L || selectedAudioClip.fadeOutUs > 0L,
                onClick = onOpenFadePanel
            )
            ContextualToolItem(
                icon = Icons.Rounded.GraphicEq,
                label = "Ritmos",
                enabled = true,
                isActive = activeSubPanel == "beats" || selectedAudioClip.beatMarkers.isNotEmpty(),
                onClick = onOpenBeatsPanel
            )
            ContextualToolItem(
                icon = Icons.Rounded.NoiseAware,
                label = "Redução ruído",
                enabled = true,
                isActive = activeSubPanel == "noise_reduction" || selectedAudioClip.audioEnhancement.noiseReductionEnabled,
                onClick = onOpenNoiseReductionPanel
            )
            ContextualToolItem(
                icon = Icons.Rounded.RecordVoiceOver,
                label = "Isolar voz",
                enabled = true,
                isActive = activeSubPanel == "voice_isolation" || selectedAudioClip.audioEnhancement.voiceIsolationMode != br.com.fpagency.fpedit.domain.model.VoiceIsolationMode.NONE,
                onClick = onOpenVoiceIsolationPanel
            )
            ContextualToolItem(
                icon = Icons.Rounded.Link,
                label = "Vincular",
                enabled = true,
                isActive = activeSubPanel == "link" || selectedAudioClip.linkGroupId != null,
                onClick = onOpenLinkPanel
            )
            ContextualToolItem(
                icon = if (selectedAudioClip.isMuted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                label = if (selectedAudioClip.isMuted) "Ativar som" else "Silenciar",
                enabled = true,
                isActive = selectedAudioClip.isMuted,
                onClick = onToggleMuteAudio
            )
            ContextualToolItem(
                icon = Icons.Rounded.DeleteOutline,
                label = "Excluir",
                enabled = true,
                onClick = onDeleteSelectedAudio
            )
        }
    }
}

@Composable
fun AudioSfxInlinePanel(
    sfxCatalog: List<BuiltInSfx>,
    isRecording: Boolean,
    recordingDurationMs: Long,
    onAddSfx: (BuiltInSfx) -> Unit,
    onStopRecording: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CapCutPanelBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InlinePanelHeader(
                title = if (isRecording) "Gravando Narração" else "Efeitos Sonoros (SFX)",
                subtitle = if (isRecording) "${recordingDurationMs / 1000}s sincronizados na agulha" else null,
                onConfirm = {
                    if (isRecording) onStopRecording() else onClose()
                }
            )

            if (isRecording) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF2B181A))
                        .clickable(onClick = onStopRecording)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FiberManualRecord,
                        contentDescription = null,
                        tint = Color(0xFFFF5252),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Toque para parar e inserir na trilha (${recordingDurationMs / 1000}s)",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    sfxCatalog.forEach { sfx ->
                        FilterChip(
                            selected = false,
                            onClick = { onAddSfx(sfx) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = CapCutCardBg,
                                labelColor = Color.White
                            ),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = CapCutCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = { Text(sfx.label, fontSize = 12.sp) }
                        )
                    }
                }
            }
        }
    }
}

// --- TEXTO (Nível 2 + Editor Inline ao vivo estilo CapCut) ---
@Composable
fun TextCategoryDock(
    selectedText: TextOverlay?,
    onBackClick: () -> Unit,
    onAddTextClick: () -> Unit,
    onEditTextClick: () -> Unit,
    onAutoSubtitlesClick: () -> Unit,
    onDeleteSelectedText: () -> Unit,
    modifier: Modifier = Modifier,
    onTogglePersistentText: () -> Unit = {},
    onOpenStickersClick: () -> Unit = {}
) {
    CapCutLevel2Dock(onBackClick = onBackClick, modifier = modifier) {
        ContextualToolItem(
            icon = Icons.Rounded.Add,
            label = "Adicionar texto",
            enabled = true,
            onClick = onAddTextClick
        )
        ContextualToolItem(
            icon = Icons.Rounded.EmojiEmotions,
            label = "Stickers",
            enabled = true,
            onClick = onOpenStickersClick
        )
        ContextualToolItem(
            icon = Icons.Rounded.AutoAwesome,
            label = "Auto legendas",
            enabled = true,
            onClick = onAutoSubtitlesClick
        )
        if (selectedText != null) {
            ContextualToolItem(
                icon = Icons.Rounded.Edit,
                label = "Editar",
                enabled = true,
                onClick = onEditTextClick
            )
            ContextualToolItem(
                icon = Icons.Rounded.AllInclusive,
                label = "Todo o vídeo",
                enabled = true,
                isActive = selectedText.isPersistent,
                onClick = onTogglePersistentText
            )
            ContextualToolItem(
                icon = Icons.Rounded.DeleteOutline,
                label = "Excluir",
                enabled = true,
                onClick = onDeleteSelectedText
            )
        }
    }
}

@Composable
fun TextInlineEditorPanel(
    initial: TextOverlay?,
    onCancel: () -> Unit,
    onConfirm: (content: String, fontFamily: String, color: String, bgColor: String?, fontSize: Float, durationUs: Long, animation: String, isPersistent: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    videoDurationUs: Long = 0L,
    onLiveUpdate: ((content: String, fontFamily: String, color: String, bgColor: String?, fontSize: Float, durationUs: Long, animation: String, isPersistent: Boolean) -> Unit)? = null,
    cloudTextStyles: List<CloudCreativeAsset> = emptyList(),
    downloadingIds: Set<String> = emptySet(),
    isSyncingCloud: Boolean = false,
    onSelectCloudTextStyle: (CloudCreativeAsset, onReady: (CloudCreativeAsset) -> Unit) -> Unit = { _, _ -> },
    onRefreshCloud: () -> Unit = {},
    onLiveUpdateStyled: ((content: String, fontFamily: String, color: String, bgColor: String?, strokeColor: String?, shadowColor: String?, fontSize: Float, durationUs: Long, animation: String, isPersistent: Boolean) -> Unit)? = null,
    onConfirmStyled: ((content: String, fontFamily: String, color: String, bgColor: String?, strokeColor: String?, shadowColor: String?, fontSize: Float, durationUs: Long, animation: String, isPersistent: Boolean) -> Unit)? = null
) {
    var content by remember(initial?.id) { mutableStateOf(initial?.content ?: "") }
    var fontFamily by remember(initial?.id) { mutableStateOf(initial?.fontFamily ?: "sans") }
    var colorHex by remember(initial?.id) { mutableStateOf(initial?.color ?: "#FFFFFF") }
    var bgColorHex by remember(initial?.id) { mutableStateOf(initial?.backgroundColor) }
    var strokeColorHex by remember(initial?.id) { mutableStateOf(initial?.strokeColor) }
    var shadowColorHex by remember(initial?.id) { mutableStateOf(initial?.shadowColor) }
    var hasBackground by remember(initial?.id) { mutableStateOf(initial?.backgroundColor != null) }
    var fontSize by remember(initial?.id) { mutableFloatStateOf(initial?.fontSize ?: 24f) }
    var isPersistent by remember(initial?.id, initial?.isPersistent) { mutableStateOf(initial?.isPersistent ?: false) }
    var durationSec by remember(initial?.id) {
        val initialSec = (initial?.durationUs ?: 3_000_000L) / 1_000_000f
        mutableFloatStateOf(initialSec.coerceIn(0.5f, 15f))
    }
    var animation by remember(initial?.id) { mutableStateOf(initial?.animation ?: "fade") }
    var styleTab by remember { mutableStateOf(if (cloudTextStyles.isNotEmpty()) "presets" else "style") } // "presets" | "style" | "font" | "anim"

    val colors = listOf("#FFFFFF", "#FFD700", "#00D8F5", "#FF5252", "#69F0AE", "#FF4081", "#000000")
    val fonts = listOf("sans" to "Padrão", "bold" to "Negrito", "serif" to "Serif", "mono" to "Mono", "cursive" to "Cursiva")
    val animations = listOf("none" to "Nenhuma", "fade" to "Fade", "zoom" to "Zoom", "slide" to "Deslizar")

    fun resolvedDurationUs(): Long =
        if (isPersistent && videoDurationUs > 0L) videoDurationUs else (durationSec * 1_000_000L).toLong()

    fun resolvedBgColor(): String? = if (hasBackground) (bgColorHex ?: "#99000000") else null

    fun notifyLive() {
        if (initial != null && content.isNotBlank()) {
            val bg = resolvedBgColor()
            if (onLiveUpdateStyled != null) {
                onLiveUpdateStyled(
                    content,
                    fontFamily,
                    colorHex,
                    bg,
                    strokeColorHex,
                    shadowColorHex,
                    fontSize,
                    resolvedDurationUs(),
                    animation,
                    isPersistent
                )
            } else {
                onLiveUpdate?.invoke(
                    content,
                    fontFamily,
                    colorHex,
                    bg,
                    fontSize,
                    resolvedDurationUs(),
                    animation,
                    isPersistent
                )
            }
        }
    }

    Surface(
        color = CapCutPanelBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InlinePanelHeader(
                title = if (initial == null) "Adicionar Texto" else "Editar Texto",
                onCancel = onCancel,
                confirmEnabled = content.isNotBlank(),
                onConfirm = {
                    if (content.isNotBlank()) {
                        val bg = resolvedBgColor()
                        if (onConfirmStyled != null) {
                            onConfirmStyled(
                                content,
                                fontFamily,
                                colorHex,
                                bg,
                                strokeColorHex,
                                shadowColorHex,
                                fontSize,
                                resolvedDurationUs(),
                                animation,
                                isPersistent
                            )
                        } else {
                            onConfirm(
                                content,
                                fontFamily,
                                colorHex,
                                bg,
                                fontSize,
                                resolvedDurationUs(),
                                animation,
                                isPersistent
                            )
                        }
                    }
                }
            )

            OutlinedTextField(
                value = content,
                onValueChange = {
                    content = it
                    notifyLive()
                },
                placeholder = { Text("Digite o texto sobre o vídeo...", fontSize = 13.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = CapCutCyan,
                    unfocusedBorderColor = Color(0xFF343440),
                    focusedContainerColor = CapCutCardBg,
                    unfocusedContainerColor = CapCutCardBg
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Opção de texto duradouro (estender para todo o vídeo)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isPersistent) Color(0xFF1A2A30) else CapCutCardBg)
                    .border(
                        width = 1.dp,
                        color = if (isPersistent) CapCutCyan.copy(alpha = 0.6f) else Color(0xFF2A2A35),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable {
                        isPersistent = !isPersistent
                        notifyLive()
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AllInclusive,
                        contentDescription = null,
                        tint = if (isPersistent) CapCutCyan else Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Texto duradouro",
                            color = if (isPersistent) CapCutCyan else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (videoDurationUs > 0L) {
                                "Estender para todo o vídeo (${formatUsToTimeString(videoDurationUs)})"
                            } else {
                                "Estender para todo o vídeo"
                            },
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 10.sp
                        )
                    }
                }
                Switch(
                    checked = isPersistent,
                    onCheckedChange = {
                        isPersistent = it
                        notifyLive()
                    }
                )
            }

            // Abas estilo CapCut: Nuvem | Estilo | Fonte | Animação
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("presets" to "Nuvem", "style" to "Estilo", "font" to "Fonte", "anim" to "Animação").forEach { (key, label) ->
                        val selected = styleTab == key
                        Text(
                            text = label,
                            color = if (selected) CapCutCyan else Color.White.copy(alpha = 0.65f),
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) Color(0xFF202A30) else Color.Transparent)
                                .clickable { styleTab = key }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
                if (styleTab == "presets") {
                    CloudCatalogSyncChip(isSyncing = isSyncingCloud, onClick = onRefreshCloud)
                }
            }

            when (styleTab) {
                "presets" -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        cloudTextStyles.forEach { asset ->
                            val accent = parseComposeColor(asset.accentHex, CapCutCyan)
                            val isDownloading = asset.id in downloadingIds
                            Box(
                                modifier = Modifier
                                    .width(86.dp)
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(buildAssetPreviewBrush(asset))
                                    .border(0.9.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                                    .clickable {
                                        onSelectCloudTextStyle(asset) { ready ->
                                            val payload = CloudAssetRuntimeRegistry.getTextStyle(ready.id)
                                            if (payload != null) {
                                                fontFamily = if (CloudAssetRuntimeRegistry.getFontFilePath(ready.id) != null) {
                                                    ready.id
                                                } else {
                                                    payload.fontFamily
                                                }
                                                colorHex = payload.textColorHex
                                                bgColorHex = payload.backgroundColorHex
                                                hasBackground = payload.backgroundColorHex != null
                                                strokeColorHex = payload.strokeColorHex
                                                shadowColorHex = payload.shadowColorHex
                                                fontSize = payload.defaultFontSize.coerceIn(14f, 44f)
                                                animation = payload.animation
                                                notifyLive()
                                            }
                                        }
                                    }
                            ) {
                                Text(
                                    text = asset.previewText ?: asset.name.take(5).uppercase(),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(horizontal = 4.dp)
                                )
                                CloudAssetStatusBadges(
                                    isDownloaded = asset.isDownloaded,
                                    isDownloading = isDownloading,
                                    isPro = asset.isPro,
                                    modifier = Modifier.matchParentSize()
                                )
                            }
                        }
                    }
                }
                "font" -> {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        fonts.forEach { (key, label) ->
                            FilterChip(
                                selected = fontFamily == key,
                                onClick = {
                                    fontFamily = key
                                    notifyLive()
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CapCutCyan,
                                    selectedLabelColor = Color.Black,
                                    containerColor = CapCutCardBg,
                                    labelColor = Color.White
                                ),
                                label = { Text(label, fontSize = 11.sp) }
                            )
                        }
                    }
                }
                "anim" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            animations.forEach { (key, label) ->
                                FilterChip(
                                    selected = animation == key,
                                    onClick = {
                                        animation = key
                                        notifyLive()
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CapCutCyan,
                                        selectedLabelColor = Color.Black,
                                        containerColor = CapCutCardBg,
                                        labelColor = Color.White
                                    ),
                                    label = { Text(label, fontSize = 11.sp) }
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isPersistent) {
                                    "Duração: Todo o vídeo"
                                } else {
                                    "Duração: ${String.format(Locale.ROOT, "%.1fs", durationSec)}"
                                },
                                color = if (isPersistent) CapCutCyan else Color.White.copy(alpha = 0.8f),
                                fontSize = 11.sp,
                                modifier = Modifier.width(if (isPersistent) 124.dp else 84.dp)
                            )
                            Slider(
                                value = durationSec,
                                onValueChange = { durationSec = it },
                                onValueChangeFinished = { notifyLive() },
                                enabled = !isPersistent,
                                valueRange = 0.5f..15f,
                                colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                colors.forEach { hex ->
                                    val isSelected = colorHex.equals(hex, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(parseComposeColor(hex))
                                            .border(
                                                width = if (isSelected) 2.5.dp else 1.dp,
                                                color = if (isSelected) CapCutCyan else Color.White.copy(alpha = 0.4f),
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                colorHex = hex
                                                notifyLive()
                                            }
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable {
                                    hasBackground = !hasBackground
                                    notifyLive()
                                }
                            ) {
                                Text("Fundo", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                                Spacer(Modifier.width(4.dp))
                                Switch(
                                    checked = hasBackground,
                                    onCheckedChange = {
                                        hasBackground = it
                                        notifyLive()
                                    }
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Tam: ${fontSize.toInt()}sp", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                            Slider(
                                value = fontSize,
                                onValueChange = { fontSize = it },
                                onValueChangeFinished = { notifyLive() },
                                valueRange = 14f..44f,
                                colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- EFEITOS E TRANSIÇÕES (Nível 2 + Painéis Inline) ---
@Composable
fun EffectsCategoryDock(
    activeSubPanel: String?,
    onBackClick: () -> Unit,
    onOpenFilters: () -> Unit,
    onOpenTransitions: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAdjust: () -> Unit = {},
    onOpenVideoFx: () -> Unit = {}
) {
    CapCutLevel2Dock(onBackClick = onBackClick, modifier = modifier) {
        ContextualToolItem(
            icon = Icons.Rounded.AutoAwesomeMotion,
            label = "Efeitos FX",
            enabled = true,
            isActive = activeSubPanel == "video_fx",
            onClick = onOpenVideoFx
        )
        ContextualToolItem(
            icon = Icons.Rounded.AutoAwesome,
            label = "Filtros",
            enabled = true,
            isActive = activeSubPanel == "filters",
            onClick = onOpenFilters
        )
        ContextualToolItem(
            icon = Icons.AutoMirrored.Rounded.CompareArrows,
            label = "Transições",
            enabled = true,
            isActive = activeSubPanel == "transitions",
            onClick = onOpenTransitions
        )
        ContextualToolItem(
            icon = Icons.Rounded.Tune,
            label = "Ajustar",
            enabled = true,
            isActive = activeSubPanel == "adjust",
            onClick = onOpenAdjust
        )
    }
}

@Composable
fun FiltersInlinePanel(
    selectedVideoClip: VideoClip?,
    onApplyFilter: (filterId: String, applyToAll: Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    cloudFilters: List<CloudCreativeAsset> = emptyList(),
    downloadingIds: Set<String> = emptySet(),
    isSyncingCloud: Boolean = false,
    onSelectCloudFilter: (CloudCreativeAsset, Boolean) -> Unit = { _, _ -> },
    onRefreshCloud: () -> Unit = {}
) {
    var applyToAll by remember { mutableStateOf(false) }
    val activeFilter = selectedVideoClip?.filterId ?: "none"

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
                        title = "Filtros",
                        onConfirm = onClose
                    )
                }
                if (cloudFilters.isNotEmpty() || isSyncingCloud) {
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
                VideoFilterPreset.entries.forEach { preset ->
                    val isSelected = activeFilter == preset.id
                    FilterChip(
                        selected = isSelected,
                        onClick = { onApplyFilter(preset.id, applyToAll) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CapCutCyan,
                            selectedLabelColor = Color.Black,
                            containerColor = CapCutCardBg,
                            labelColor = Color.White
                        ),
                        label = { Text(preset.label, fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                    )
                }

                cloudFilters.forEach { asset ->
                    val isSelected = activeFilter == asset.id
                    val isDownloading = asset.id in downloadingIds
                    Box(
                        modifier = Modifier
                            .width(84.dp)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(buildAssetPreviewBrush(asset))
                            .border(
                                width = if (isSelected) 2.dp else 0.8.dp,
                                color = if (isSelected) CapCutCyan else Color.White.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectCloudFilter(asset, applyToAll) }
                    ) {
                        Text(
                            text = asset.name,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 4.dp)
                        )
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
                Text("Aplicar filtro a todos os clipes", color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp)
                Switch(checked = applyToAll, onCheckedChange = { applyToAll = it })
            }
        }
    }
}

@Composable
fun TransitionsInlinePanel(
    selectedVideoClip: VideoClip?,
    onApplyTransition: (transitionId: String, durationUs: Long) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    cloudTransitions: List<CloudCreativeAsset> = emptyList(),
    downloadingIds: Set<String> = emptySet(),
    isSyncingCloud: Boolean = false,
    onSelectCloudTransition: (CloudCreativeAsset, Long) -> Unit = { _, _ -> },
    onRefreshCloud: () -> Unit = {}
) {
    val activeTrans = selectedVideoClip?.transitionIn ?: "none"
    var durSec by remember(selectedVideoClip?.id, selectedVideoClip?.transitionDurationUs) {
        mutableFloatStateOf(((selectedVideoClip?.transitionDurationUs ?: 500_000L) / 1_000_000f).coerceIn(0.2f, 1.5f))
    }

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
                        title = "Transições",
                        subtitle = String.format(Locale.ROOT, "%.1fs", durSec),
                        onConfirm = onClose
                    )
                }
                if (cloudTransitions.isNotEmpty() || isSyncingCloud) {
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
                VideoTransitionPreset.entries.forEach { preset ->
                    val isSelected = activeTrans == preset.id
                    FilterChip(
                        selected = isSelected,
                        onClick = { onApplyTransition(preset.id, (durSec * 1_000_000L).toLong()) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CapCutCyan,
                            selectedLabelColor = Color.Black,
                            containerColor = CapCutCardBg,
                            labelColor = Color.White
                        ),
                        label = { Text(preset.label, fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                    )
                }

                cloudTransitions.forEach { asset ->
                    val isSelected = activeTrans == asset.id
                    val isDownloading = asset.id in downloadingIds
                    Box(
                        modifier = Modifier
                            .width(88.dp)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(buildAssetPreviewBrush(asset))
                            .border(
                                width = if (isSelected) 2.dp else 0.8.dp,
                                color = if (isSelected) CapCutCyan else Color.White.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                onSelectCloudTransition(asset, (durSec * 1_000_000L).toLong())
                            }
                    ) {
                        Text(
                            text = asset.name,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 4.dp)
                        )
                        CloudAssetStatusBadges(
                            isDownloaded = asset.isDownloaded,
                            isDownloading = isDownloading,
                            isPro = asset.isPro,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                }
            }

            if (activeTrans != "none") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Duração", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                    Slider(
                        value = durSec,
                        onValueChange = { durSec = it },
                        onValueChangeFinished = {
                            onApplyTransition(activeTrans, (durSec * 1_000_000L).toLong())
                        },
                        valueRange = 0.2f..1.5f,
                        colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

// --- CAMADA / PiP (Nível 2 + Painel Inline) ---
@Composable
fun LayerCategoryDock(
    selectedOverlay: OverlayClip?,
    activeSubPanel: String?,
    onBackClick: () -> Unit,
    onAddOverlayMedia: () -> Unit,
    onToggleAdjustPanel: () -> Unit,
    onOpenOpacityPanel: () -> Unit = {},
    onOpenMaskPanel: () -> Unit = {},
    onOpenBackgroundRemovalPanel: () -> Unit = {},
    onOpenLinkPanel: () -> Unit = {},
    onToggleMuteOverlay: () -> Unit,
    onDeleteSelectedOverlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    CapCutLevel2Dock(onBackClick = onBackClick, modifier = modifier) {
        ContextualToolItem(
            icon = Icons.Rounded.Layers,
            label = "Adicionar camada",
            enabled = true,
            onClick = onAddOverlayMedia
        )
        if (selectedOverlay != null) {
            ContextualToolItem(
                icon = Icons.Rounded.Tune,
                label = "Ajustar",
                enabled = true,
                isActive = activeSubPanel == "layer_adjust",
                onClick = onToggleAdjustPanel
            )
            ContextualToolItem(
                icon = Icons.Rounded.Opacity,
                label = "Opacidade",
                enabled = true,
                isActive = activeSubPanel == "opacity" || selectedOverlay.opacity < 0.995f,
                onClick = onOpenOpacityPanel
            )
            ContextualToolItem(
                icon = Icons.Rounded.Adjust,
                label = "Mascarar",
                enabled = true,
                isActive = activeSubPanel == "mask" || selectedOverlay.mask.isActive(),
                onClick = onOpenMaskPanel
            )
            ContextualToolItem(
                icon = Icons.Rounded.PersonRemove,
                label = "Remover fundo",
                enabled = true,
                isActive = activeSubPanel == "bg_removal" || selectedOverlay.backgroundRemoval.isActive(),
                onClick = onOpenBackgroundRemovalPanel
            )
            ContextualToolItem(
                icon = Icons.Rounded.Link,
                label = "Vincular",
                enabled = true,
                isActive = activeSubPanel == "link" || selectedOverlay.linkGroupId != null,
                onClick = onOpenLinkPanel
            )
            if (!selectedOverlay.isImage) {
                ContextualToolItem(
                    icon = if (selectedOverlay.isMuted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    label = if (selectedOverlay.isMuted) "Ativar som" else "Silenciar",
                    enabled = true,
                    isActive = selectedOverlay.isMuted,
                    onClick = onToggleMuteOverlay
                )
            }
            ContextualToolItem(
                icon = Icons.Rounded.DeleteOutline,
                label = "Excluir",
                enabled = true,
                onClick = onDeleteSelectedOverlay
            )
        }
    }
}

@Composable
fun LayerAdjustInlinePanel(
    selectedOverlay: OverlayClip,
    onUpdateScale: (Float) -> Unit,
    onUpdateOpacity: (Float) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CapCutPanelBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            InlinePanelHeader(title = "Camada (PiP)", onConfirm = onClose)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Tamanho", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, modifier = Modifier.width(62.dp))
                Slider(
                    value = selectedOverlay.scale,
                    onValueChange = onUpdateScale,
                    valueRange = 0.18f..0.85f,
                    colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Opacidade", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, modifier = Modifier.width(62.dp))
                Slider(
                    value = selectedOverlay.opacity,
                    onValueChange = onUpdateOpacity,
                    valueRange = 0.2f..1.0f,
                    colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

// --- LEGENDAS (CapCut Parity: Dock + Auto Captions Sheet + Estilo + Edição em Lote) ---
@Composable
fun SubtitlesCategoryDock(
    selectedSubtitle: SubtitleClip?,
    hasSubtitles: Boolean,
    isGenerating: Boolean,
    activeSubPanel: String?,
    onBackClick: () -> Unit,
    onOpenAutoCaptionsSheet: () -> Unit,
    onAddManualSubtitleClick: () -> Unit,
    onOpenSubtitleStyleClick: () -> Unit,
    onOpenSubtitleSizeClick: () -> Unit = {},
    onOpenBatchEditClick: () -> Unit,
    onSplitSelectedSubtitle: () -> Unit,
    onDuplicateSelectedSubtitle: () -> Unit,
    onEditSubtitleClick: () -> Unit,
    onDeleteSelectedSubtitle: () -> Unit,
    onRemoveFillerWordsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    CapCutLevel2Dock(onBackClick = onBackClick, modifier = modifier) {
        ContextualToolItem(
            icon = Icons.Rounded.ClosedCaption,
            label = "Inserir legendas",
            enabled = true,
            isActive = activeSubPanel == "subtitle_add",
            onClick = onAddManualSubtitleClick
        )
        ContextualToolItem(
            icon = Icons.Rounded.AutoAwesome,
            label = if (isGenerating) "Gerando..." else "Legendas autom.",
            enabled = !isGenerating,
            onClick = onOpenAutoCaptionsSheet
        )
        ContextualToolItem(
            icon = Icons.Rounded.Palette,
            label = "Modelos",
            enabled = hasSubtitles,
            isActive = activeSubPanel == "subtitle_style",
            onClick = onOpenSubtitleStyleClick
        )
        ContextualToolItem(
            icon = Icons.Rounded.FormatSize,
            label = "Tamanho",
            enabled = hasSubtitles,
            isActive = activeSubPanel == "subtitle_size",
            onClick = onOpenSubtitleSizeClick
        )
        if (hasSubtitles) {
            ContextualToolItem(
                icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                label = "Editar legendas",
                enabled = true,
                isActive = activeSubPanel == "subtitle_batch",
                onClick = onOpenBatchEditClick
            )
            ContextualToolItem(
                icon = Icons.Rounded.AutoFixHigh,
                label = "Palavras extras",
                enabled = true,
                onClick = onRemoveFillerWordsClick
            )
        }
        if (selectedSubtitle != null) {
            ContextualToolItem(
                icon = Icons.Rounded.ContentCut,
                label = "Dividir",
                enabled = true,
                onClick = onSplitSelectedSubtitle
            )
            ContextualToolItem(
                icon = Icons.Rounded.Edit,
                label = "Editar",
                enabled = true,
                isActive = activeSubPanel == "subtitle_edit",
                onClick = onEditSubtitleClick
            )
            ContextualToolItem(
                icon = Icons.Rounded.ContentCopy,
                label = "Duplicar",
                enabled = true,
                onClick = onDuplicateSelectedSubtitle
            )
            ContextualToolItem(
                icon = Icons.Rounded.DeleteOutline,
                label = "Excluir",
                enabled = true,
                onClick = onDeleteSelectedSubtitle
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoCaptionsSetupSheet(
    config: AutoCaptionConfig,
    isGenerating: Boolean,
    generationStatus: String? = null,
    onConfigChange: (AutoCaptionConfig) -> Unit,
    onDismiss: () -> Unit,
    onGenerateClick: (AutoCaptionConfig) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showSourceMenu by remember { mutableStateOf(false) }
    var showLanguageMenu by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = { if (!isGenerating) onDismiss() },
        sheetState = sheetState,
        containerColor = Color(0xFF18181D),
        contentColor = Color.White,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header igual CapCut: título centralizado + botão fechar à direita
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Legendas automáticas",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.Center)
                )
                IconButton(
                    onClick = { if (!isGenerating) onDismiss() },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Fechar",
                        tint = Color.White.copy(alpha = 0.8f)
                    )
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            // Gerar a partir de: Vídeo / Narração / Todos
            Box {
                Surface(
                    color = CapCutCardBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isGenerating) { showSourceMenu = true }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Gerar a partir de",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = config.source.label,
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 13.sp
                            )
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                DropdownMenu(
                    expanded = showSourceMenu,
                    onDismissRequest = { showSourceMenu = false },
                    containerColor = Color(0xFF23232B)
                ) {
                    CaptionSourceType.entries.forEach { src ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = src.label,
                                    color = if (src == config.source) CapCutCyan else Color.White
                                )
                            },
                            onClick = {
                                showSourceMenu = false
                                onConfigChange(config.copy(source = src))
                            }
                        )
                    }
                }
            }

            // Idioma de origem
            Box {
                Surface(
                    color = CapCutCardBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isGenerating) { showLanguageMenu = true }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Idioma de origem",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = config.language.label,
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 13.sp
                            )
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                DropdownMenu(
                    expanded = showLanguageMenu,
                    onDismissRequest = { showLanguageMenu = false },
                    containerColor = Color(0xFF23232B)
                ) {
                    CaptionLanguage.entries.forEach { lang ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = lang.label,
                                    color = if (lang == config.language) CapCutCyan else Color.White
                                )
                            },
                            onClick = {
                                showLanguageMenu = false
                                onConfigChange(config.copy(language = lang))
                            }
                        )
                    }
                }
            }

            // Modelos (Template cards estilo CapCut)
            Surface(
                color = CapCutCardBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Modelos",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CaptionTemplateCatalog.presets.forEach { tpl ->
                            CaptionTemplateThumbnailCard(
                                template = tpl,
                                isSelected = config.templateId == tpl.id,
                                onClick = {
                                    if (!isGenerating) {
                                        onConfigChange(config.copy(templateId = tpl.id))
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Opções avançadas (expansível igual CapCut)
            Surface(
                color = CapCutCardBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isGenerating) { showAdvanced = !showAdvanced }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Opções avançadas",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Icon(
                            imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (showAdvanced) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isGenerating) {
                                    onConfigChange(config.copy(removeFillerWords = !config.removeFillerWords))
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Identificar e remover palavras extras",
                                    color = Color.White,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "Remove hesitações como \"éé\", \"hm\", \"um\" e repetições",
                                    color = Color.White.copy(alpha = 0.55f),
                                    fontSize = 11.sp
                                )
                            }
                            Checkbox(
                                checked = config.removeFillerWords,
                                onCheckedChange = {
                                    if (!isGenerating) {
                                        onConfigChange(config.copy(removeFillerWords = it))
                                    }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = CapCutCyan,
                                    checkmarkColor = Color.Black,
                                    uncheckedColor = Color.White.copy(alpha = 0.5f)
                                )
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isGenerating) {
                                    onConfigChange(config.copy(dynamicWordHighlight = !config.dynamicWordHighlight))
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Destaque sincronizado por palavra",
                                    color = Color.White,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "Anima e destaca cada palavra no ritmo da fala",
                                    color = Color.White.copy(alpha = 0.55f),
                                    fontSize = 11.sp
                                )
                            }
                            Checkbox(
                                checked = config.dynamicWordHighlight,
                                onCheckedChange = {
                                    if (!isGenerating) {
                                        onConfigChange(config.copy(dynamicWordHighlight = it))
                                    }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = CapCutCyan,
                                    checkmarkColor = Color.Black,
                                    uncheckedColor = Color.White.copy(alpha = 0.5f)
                                )
                            )
                        }
                    }
                }
            }

            // Botão Gerar (CapCut Cyan)
            Button(
                onClick = { onGenerateClick(config) },
                enabled = !isGenerating,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CapCutCyan,
                    contentColor = Color.Black,
                    disabledContainerColor = CapCutCyan.copy(alpha = 0.45f),
                    disabledContentColor = Color.Black
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 10.dp)
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.Black
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = generationStatus ?: "Transcrevendo áudio...",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                } else {
                    Text(
                        text = "Gerar",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CaptionTemplateThumbnailCard(
    template: CaptionTemplate,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val bgPreview = parseComposeColor(template.backgroundColor, Color.Transparent)
    val textPreview = parseComposeColor(template.textColor, Color.White)
    val highlightPreview = parseComposeColor(template.highlightColor, CapCutCyan)
    val strokeShadow = template.strokeColor?.let {
        Shadow(color = parseComposeColor(it, Color.Black), offset = Offset(1.5f, 1.5f), blurRadius = 3f)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .width(86.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = 86.dp, height = 62.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF101015))
                .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) CapCutCyan else Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp)
                )
                .padding(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(bgPreview)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                val sample = buildAnnotatedString {
                    if (template.isDynamic) {
                        withStyle(SpanStyle(color = highlightPreview, fontWeight = FontWeight.ExtraBold)) {
                            append(template.sampleText)
                        }
                    } else {
                        withStyle(SpanStyle(color = textPreview, fontWeight = FontWeight.Bold)) {
                            append(template.sampleText)
                        }
                    }
                }
                Text(
                    text = sample,
                    fontSize = 11.sp,
                    fontFamily = when (template.fontFamily) {
                        "serif" -> FontFamily.Serif
                        "mono" -> FontFamily.Monospace
                        else -> FontFamily.SansSerif
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(shadow = strokeShadow)
                )
            }
        }
        Text(
            text = template.name,
            color = if (isSelected) CapCutCyan else Color.White.copy(alpha = 0.78f),
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SubtitleStyleInlinePanel(
    selectedSubtitle: SubtitleClip?,
    onApplyTemplate: (CaptionTemplate, applyToAll: Boolean) -> Unit,
    onUpdateStyle: (
        applyToAll: Boolean,
        fontFamily: String?,
        color: String?,
        highlightColor: String?,
        backgroundColor: String?,
        strokeColor: String?,
        clearStroke: Boolean,
        fontSize: Float?,
        positionY: Float?,
        animation: String?
    ) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    initialTab: Int = 0,
    applyToAllExternal: Boolean? = null,
    onApplyToAllChange: ((Boolean) -> Unit)? = null
) {
    var internalApplyToAll by remember { mutableStateOf(true) }
    val applyToAll = applyToAllExternal ?: internalApplyToAll
    val setApplyToAll: (Boolean) -> Unit = { next ->
        internalApplyToAll = next
        onApplyToAllChange?.invoke(next)
    }
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 4)) } // 0=Modelos, 1=Tamanho, 2=Fontes, 3=Estilos, 4=Animações
    val target = selectedSubtitle
    val currentSize = (target?.fontSize ?: 16f).coerceIn(6f, 48f)
    val currentY = (target?.positionY ?: 0.84f).coerceIn(0.08f, 0.94f)

    Surface(
        color = CapCutPanelBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InlinePanelHeader(
                title = if (activeTab == 1) "Tamanho das Legendas" else "Estilo das Legendas",
                onCancel = onClose,
                confirmEnabled = true,
                onConfirm = onClose
            )

            // Checkbox igual CapCut: "Aplicar a todas as legendas principais"
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { setApplyToAll(!applyToAll) }
            ) {
                Icon(
                    imageVector = if (applyToAll) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = null,
                    tint = if (applyToAll) CapCutCyan else Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Aplicar a todas as legendas",
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 12.sp
                )
            }

            // Abas estilo CapCut: Modelos | Tamanho | Fontes | Estilos | Animações
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                listOf("Modelos", "Tamanho", "Fontes", "Estilos", "Animações").forEachIndexed { index, label ->
                    FilterChip(
                        selected = activeTab == index,
                        onClick = { activeTab = index },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CapCutCyan,
                            selectedLabelColor = Color.Black,
                            containerColor = CapCutCardBg,
                            labelColor = Color.White
                        ),
                        modifier = Modifier.heightIn(max = 30.dp)
                    )
                }
            }

            when (activeTab) {
                0 -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CaptionTemplateCatalog.presets.forEach { tpl ->
                            CaptionTemplateThumbnailCard(
                                template = tpl,
                                isSelected = target?.templateId == tpl.id,
                                onClick = { onApplyTemplate(tpl, applyToAll) }
                            )
                        }
                    }
                }
                1 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Controle dedicado de Tamanho com botões - / + / Reset
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Tamanho",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 11.sp
                            )
                            Text(
                                text = currentSize.roundToInt().toString(),
                                color = CapCutCyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(24.dp),
                                textAlign = TextAlign.Center
                            )
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CapCutCardBg)
                                    .clickable {
                                        val next = (currentSize - 1f).coerceIn(6f, 48f)
                                        onUpdateStyle(applyToAll, null, null, null, null, null, false, next, null, null)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = "Diminuir tamanho",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Slider(
                                value = currentSize,
                                onValueChange = { sz ->
                                    onUpdateStyle(applyToAll, null, null, null, null, null, false, sz, null, null)
                                },
                                valueRange = 6f..48f,
                                colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CapCutCardBg)
                                    .clickable {
                                        val next = (currentSize + 1f).coerceIn(6f, 48f)
                                        onUpdateStyle(applyToAll, null, null, null, null, null, false, next, null, null)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Aumentar tamanho",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    onUpdateStyle(applyToAll, null, null, null, null, null, false, 16f, 0.84f, null)
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = "Redefinir tamanho e posição",
                                    tint = Color.White.copy(alpha = 0.75f),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }

                        // Presets rápidos de tamanho
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            listOf(
                                10f to "PP (10)",
                                13f to "P (13)",
                                16f to "M (16)",
                                20f to "G (20)",
                                26f to "GG (26)",
                                34f to "Extra (34)"
                            ).forEach { (presetSize, label) ->
                                FilterChip(
                                    selected = abs(currentSize - presetSize) < 0.8f,
                                    onClick = {
                                        onUpdateStyle(applyToAll, null, null, null, null, null, false, presetSize, null, null)
                                    },
                                    label = { Text(label, fontSize = 10.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CapCutCyan,
                                        selectedLabelColor = Color.Black,
                                        containerColor = CapCutCardBg,
                                        labelColor = Color.White
                                    ),
                                    modifier = Modifier.heightIn(max = 28.dp)
                                )
                            }
                        }

                        // Posição vertical na tela + alinhamentos rápidos
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Posição",
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 11.sp
                            )
                            Slider(
                                value = currentY,
                                onValueChange = { posY ->
                                    onUpdateStyle(applyToAll, null, null, null, null, null, false, null, posY, null)
                                },
                                valueRange = 0.08f..0.94f,
                                colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                                modifier = Modifier.weight(1f)
                            )
                            listOf(
                                0.18f to "Topo",
                                0.50f to "Meio",
                                0.84f to "Base"
                            ).forEach { (posPreset, label) ->
                                FilterChip(
                                    selected = abs(currentY - posPreset) < 0.04f,
                                    onClick = {
                                        onUpdateStyle(applyToAll, null, null, null, null, null, false, null, posPreset, null)
                                    },
                                    label = { Text(label, fontSize = 10.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CapCutCyan,
                                        selectedLabelColor = Color.Black,
                                        containerColor = CapCutCardBg,
                                        labelColor = Color.White
                                    ),
                                    modifier = Modifier.heightIn(max = 26.dp)
                                )
                            }
                        }
                    }
                }
                2 -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        listOf(
                            "bold" to "Negrito",
                            "sans" to "Padrão",
                            "serif" to "Serifa",
                            "mono" to "Mono"
                        ).forEach { (id, label) ->
                            val isSelected = (target?.fontFamily ?: "bold") == id
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    onUpdateStyle(applyToAll, id, null, null, null, null, false, null, null, null)
                                },
                                label = { Text(label, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CapCutCyan,
                                    selectedLabelColor = Color.Black,
                                    containerColor = CapCutCardBg,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }
                }
                3 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Texto", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, modifier = Modifier.width(56.dp))
                            listOf("#FFFFFF", "#FFE600", "#00D8F5", "#FF3B8D", "#FF111111").forEach { hex ->
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(parseComposeColor(hex))
                                        .border(
                                            width = if (target?.color == hex) 2.5.dp else 1.dp,
                                            color = if (target?.color == hex) CapCutCyan else Color.White.copy(alpha = 0.4f),
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            onUpdateStyle(applyToAll, null, hex, null, null, null, false, null, null, null)
                                        }
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("Destaque", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                            listOf("#FFE600", "#00D8F5", "#39FF14", "#FF3B8D").forEach { hex ->
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(parseComposeColor(hex))
                                        .border(
                                            width = if (target?.highlightColor == hex) 2.5.dp else 1.dp,
                                            color = if (target?.highlightColor == hex) Color.White else Color.Transparent,
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            onUpdateStyle(applyToAll, null, null, hex, null, null, false, null, null, null)
                                        }
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Fundo", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, modifier = Modifier.width(56.dp))
                            listOf(
                                "#00000000" to "Sem",
                                "#B3000000" to "Escuro",
                                "#FFFFE600" to "Amarelo",
                                "#CC14141C" to "Card"
                            ).forEach { (hex, label) ->
                                FilterChip(
                                    selected = target?.backgroundColor == hex,
                                    onClick = {
                                        onUpdateStyle(applyToAll, null, null, null, hex, null, false, null, null, null)
                                    },
                                    label = { Text(label, fontSize = 10.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CapCutCyan,
                                        selectedLabelColor = Color.Black,
                                        containerColor = CapCutCardBg,
                                        labelColor = Color.White
                                    ),
                                    modifier = Modifier.heightIn(max = 28.dp)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Tam ${currentSize.roundToInt()}",
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 11.sp,
                                modifier = Modifier.width(56.dp)
                            )
                            Slider(
                                value = currentSize,
                                onValueChange = { sz ->
                                    onUpdateStyle(applyToAll, null, null, null, null, null, false, sz, null, null)
                                },
                                valueRange = 6f..48f,
                                colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                4 -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        listOf(
                            "none" to "Nenhuma",
                            "karaoke" to "Karaokê",
                            "pop" to "Pop Palavra",
                            "bounce" to "Saltar",
                            "fade" to "Surgir"
                        ).forEach { (id, label) ->
                            val isSelected = (target?.animation ?: "none") == id
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    onUpdateStyle(applyToAll, null, null, null, null, null, false, null, null, id)
                                },
                                label = { Text(label, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CapCutCyan,
                                    selectedLabelColor = Color.Black,
                                    containerColor = CapCutCardBg,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubtitleBatchEditSheet(
    subtitles: List<SubtitleClip>,
    selectedSubtitleId: String?,
    onPlayFromSubtitle: (SubtitleClip) -> Unit,
    onSaveBatchEdits: (Map<String, String>) -> Unit,
    onDeleteSubtitles: (Set<String>) -> Unit,
    onMergeSubtitles: (Set<String>) -> Unit,
    onRemoveFillerWords: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sorted = remember(subtitles) { subtitles.sortedBy { it.startPositionUs } }
    val editedTexts = remember(sorted) {
        mutableStateMapOf<String, String>().apply {
            sorted.forEach { put(it.id, it.text) }
        }
    }
    var multiSelectMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF16161B),
        contentColor = Color.White,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        ) {
            // Header igual CapCut: "Editar legendas" + ✓
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cancelar",
                        tint = Color.White.copy(alpha = 0.75f)
                    )
                }
                Text(
                    text = "Editar legendas",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = {
                        onSaveBatchEdits(editedTexts.toMap())
                        onDismiss()
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Concluir",
                        tint = CapCutCyan
                    )
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            if (sorted.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp)
                ) {
                    Text(
                        text = "Nenhuma legenda na linha do tempo.",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 13.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 380.dp)
                ) {
                    items(sorted, key = { it.id }) { sub ->
                        val isCurrent = sub.id == selectedSubtitleId
                        val isChecked = sub.id in selectedIds
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isCurrent) Color(0xFF22222C) else Color.Transparent
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            if (multiSelectMode) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        selectedIds = if (checked) selectedIds + sub.id else selectedIds - sub.id
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = CapCutCyan,
                                        checkmarkColor = Color.Black
                                    )
                                )
                            }

                            // Botão Play + Timestamp igual CapCut
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onPlayFromSubtitle(sub) }
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Ouvir trecho",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    text = formatUsToTimeString(sub.startPositionUs),
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 11.sp
                                )
                            }

                            OutlinedTextField(
                                value = editedTexts[sub.id] ?: sub.text,
                                onValueChange = { editedTexts[sub.id] = it },
                                placeholder = { Text("Inserir legenda...", fontSize = 12.sp) },
                                singleLine = false,
                                maxLines = 2,
                                textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = CapCutCyan,
                                    unfocusedBorderColor = Color(0xFF2C2C36),
                                    focusedContainerColor = Color(0xFF1E1E25),
                                    unfocusedContainerColor = Color(0xFF1A1A20)
                                ),
                                modifier = Modifier.weight(1f)
                            )

                            if (!multiSelectMode) {
                                IconButton(
                                    onClick = { onDeleteSubtitles(setOf(sub.id)) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Excluir linha",
                                        tint = Color.White.copy(alpha = 0.45f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            // Barra inferior igual CapCut: Selecionar / Mesclar / Excluir / Remover palavras extras
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (multiSelectMode && selectedIds.isNotEmpty()) {
                    if (selectedIds.size >= 2) {
                        TextButton(onClick = {
                            onMergeSubtitles(selectedIds)
                            selectedIds = emptySet()
                            multiSelectMode = false
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.CallMerge, contentDescription = null, tint = CapCutCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Mesclar (${selectedIds.size})", color = CapCutCyan, fontSize = 12.sp)
                        }
                    }
                    TextButton(onClick = {
                        onDeleteSubtitles(selectedIds)
                        selectedIds = emptySet()
                        multiSelectMode = false
                    }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = Color(0xFFFF5252), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Excluir (${selectedIds.size})", color = Color(0xFFFF5252), fontSize = 12.sp)
                    }
                    TextButton(onClick = {
                        selectedIds = emptySet()
                        multiSelectMode = false
                    }) {
                        Text("Cancelar", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            multiSelectMode = !multiSelectMode
                            selectedIds = emptySet()
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckBox,
                            contentDescription = null,
                            tint = if (multiSelectMode) CapCutCyan else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (multiSelectMode) "Selecionando" else "Selecionar",
                            color = if (multiSelectMode) CapCutCyan else Color.White,
                            fontSize = 12.sp
                        )
                    }

                    OutlinedButton(
                        onClick = onRemoveFillerWords,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Remover palavras extras",
                            color = Color.White,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SubtitlesStripInlinePanel(
    subtitles: List<SubtitleClip>,
    selectedSubtitle: SubtitleClip?,
    isGenerating: Boolean,
    onSelectSubtitle: (SubtitleClip) -> Unit,
    onEditSubtitle: (SubtitleClip) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isGenerating && subtitles.isEmpty()) return

    Surface(
        color = CapCutPanelBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isGenerating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = CapCutCyan
                )
                Text(
                    text = "Transcrevendo falas e sincronizando legendas...",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp
                )
            } else {
                subtitles.sortedBy { it.startPositionUs }.forEach { sub ->
                    val isSelected = sub.id == selectedSubtitle?.id
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            if (isSelected) {
                                onEditSubtitle(sub)
                            } else {
                                onSelectSubtitle(sub)
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CapCutCyan,
                            selectedLabelColor = Color.Black,
                            containerColor = CapCutCardBg,
                            labelColor = Color.White
                        ),
                        label = {
                            Text(
                                text = "${formatUsToTimeString(sub.startPositionUs)}: ${sub.text}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 11.sp
                            )
                        },
                        modifier = Modifier.heightIn(max = 32.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SubtitleInlineEditorPanel(
    initial: SubtitleClip?,
    onCancel: () -> Unit,
    onConfirm: (text: String, durationUs: Long, color: String, fontSize: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var text by remember(initial?.id) { mutableStateOf(initial?.text ?: "") }
    var durationSec by remember(initial?.id) { mutableFloatStateOf((initial?.durationUs ?: 2_500_000L) / 1_000_000f) }
    var colorHex by remember(initial?.id) { mutableStateOf(initial?.color ?: "#FFFFFF") }
    var fontSize by remember(initial?.id) { mutableFloatStateOf((initial?.fontSize ?: 16f).coerceIn(6f, 48f)) }

    Surface(
        color = CapCutPanelBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InlinePanelHeader(
                title = if (initial == null) "Nova Legenda" else "Editar Legenda",
                onCancel = onCancel,
                confirmEnabled = text.isNotBlank(),
                onConfirm = {
                    if (text.isNotBlank()) {
                        onConfirm(text, (durationSec * 1_000_000L).toLong(), colorHex, fontSize)
                    }
                }
            )

            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Texto da legenda...", fontSize = 13.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = CapCutCyan,
                    unfocusedBorderColor = Color(0xFF343440),
                    focusedContainerColor = CapCutCardBg,
                    unfocusedContainerColor = CapCutCardBg
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("#FFFFFF", "#FFD700", "#00D8F5", "#69F0AE").forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(parseComposeColor(hex))
                                .border(
                                    width = if (colorHex == hex) 2.5.dp else 1.dp,
                                    color = if (colorHex == hex) CapCutCyan else Color.White.copy(alpha = 0.4f),
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }

                Text(
                    text = String.format(Locale.ROOT, "%.1fs", durationSec),
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 11.sp
                )

                Slider(
                    value = durationSec,
                    onValueChange = { durationSec = it },
                    valueRange = 0.5f..12f,
                    colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Tamanho: ${fontSize.roundToInt()}",
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 11.sp,
                    modifier = Modifier.width(74.dp)
                )
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(CapCutCardBg)
                        .clickable { fontSize = (fontSize - 1f).coerceIn(6f, 48f) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Diminuir tamanho",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Slider(
                    value = fontSize,
                    onValueChange = { fontSize = it },
                    valueRange = 6f..48f,
                    colors = SliderDefaults.colors(thumbColor = CapCutCyan, activeTrackColor = CapCutCyan),
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(CapCutCardBg)
                        .clickable { fontSize = (fontSize + 1f).coerceIn(6f, 48f) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Aumentar tamanho",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

// --- PLANO DE FUNDO (Nível 2 + Painéis Inline estilo CapCut) ---
@Composable
fun BackgroundCategoryDock(
    activeSubPanel: String?,
    currentBackground: CanvasBackground,
    onBackClick: () -> Unit,
    onOpenColor: () -> Unit,
    onOpenImage: () -> Unit,
    onOpenBlur: () -> Unit,
    onResetBackground: () -> Unit,
    modifier: Modifier = Modifier
) {
    CapCutLevel2Dock(onBackClick = onBackClick, modifier = modifier) {
        ContextualToolItem(
            icon = Icons.Rounded.Palette,
            label = "Cor",
            enabled = true,
            isActive = activeSubPanel == "bg_color" ||
                (activeSubPanel == null && currentBackground.type == CanvasBackgroundType.COLOR),
            onClick = onOpenColor
        )
        ContextualToolItem(
            icon = Icons.Rounded.Image,
            label = "Imagem",
            enabled = true,
            isActive = activeSubPanel == "bg_image" ||
                (activeSubPanel == null && currentBackground.type == CanvasBackgroundType.IMAGE),
            onClick = onOpenImage
        )
        ContextualToolItem(
            icon = Icons.Rounded.BlurOn,
            label = "Desfocar",
            enabled = true,
            isActive = activeSubPanel == "bg_blur" ||
                (activeSubPanel == null && currentBackground.type == CanvasBackgroundType.BLUR),
            onClick = onOpenBlur
        )
        ContextualToolItem(
            icon = Icons.Rounded.RestartAlt,
            label = "Redefinir",
            enabled = true,
            onClick = onResetBackground
        )
    }
}

@Composable
private fun CanvasScaleMiniBar(
    canvasScale: Float,
    onScaleChange: (Float) -> Unit,
    onResetTransform: () -> Unit
) {
    var localScale by remember(canvasScale) { mutableFloatStateOf(canvasScale.coerceIn(0.25f, 2.0f)) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Enquadramento",
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
        Slider(
            value = localScale,
            onValueChange = {
                localScale = it
                onScaleChange(it)
            },
            valueRange = 0.35f..1.80f,
            colors = SliderDefaults.colors(
                thumbColor = CapCutCyan,
                activeTrackColor = CapCutCyan,
                inactiveTrackColor = Color(0xFF2D2D38)
            ),
            modifier = Modifier
                .weight(1f)
                .height(26.dp)
        )
        Text(
            text = "${(localScale * 100).toInt()}%",
            color = CapCutCyan,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(CapCutCardBg)
                .clickable {
                    localScale = 1f
                    onResetTransform()
                }
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun CapCutBackgroundFooterBar(
    title: String,
    applyToAll: Boolean,
    onToggleApplyToAll: () -> Unit,
    onConfirm: () -> Unit
) {
    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onToggleApplyToAll)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (applyToAll) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                contentDescription = "Aplicar a tudo",
                tint = if (applyToAll) CapCutCyan else Color.White.copy(alpha = 0.6f),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Aplicar a tudo",
                color = if (applyToAll) Color.White else Color.White.copy(alpha = 0.7f),
                fontSize = 11.sp,
                fontWeight = if (applyToAll) FontWeight.SemiBold else FontWeight.Normal
            )
        }

        Text(
            text = title,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )

        IconButton(
            onClick = onConfirm,
            modifier = Modifier.size(30.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Confirmar",
                tint = CapCutCyan,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun BackgroundColorInlinePanel(
    currentBackground: CanvasBackground,
    canvasScale: Float,
    applyToAll: Boolean,
    onToggleApplyToAll: () -> Unit,
    onSelectBackground: (CanvasBackground) -> Unit,
    onScaleChange: (Float) -> Unit,
    onResetTransform: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CapCutPanelBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isNone = currentBackground.type == CanvasBackgroundType.NONE
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(CapCutCardBg)
                        .border(
                            width = if (isNone) 2.dp else 1.dp,
                            color = if (isNone) CapCutCyan else Color.White.copy(alpha = 0.25f),
                            shape = CircleShape
                        )
                        .clickable { onSelectBackground(CanvasBackground()) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = "Nenhum",
                        tint = if (isNone) CapCutCyan else Color.White.copy(alpha = 0.75f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                CanvasBackgroundCatalog.colorHexes.forEach { hex ->
                    val isSelected = currentBackground.type == CanvasBackgroundType.COLOR &&
                        currentBackground.colorHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(parseComposeColor(hex))
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) CapCutCyan else Color.White.copy(alpha = 0.25f),
                                shape = CircleShape
                            )
                            .clickable {
                                onSelectBackground(
                                    CanvasBackground(
                                        type = CanvasBackgroundType.COLOR,
                                        colorHex = hex
                                    )
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            val checkTint = if (hex.equals("#FFFFFF", true) || hex.equals("#FFCC00", true) || hex.equals("#F5E6CC", true)) {
                                Color.Black
                            } else {
                                Color.White
                            }
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = checkTint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            CanvasScaleMiniBar(
                canvasScale = canvasScale,
                onScaleChange = onScaleChange,
                onResetTransform = onResetTransform
            )

            CapCutBackgroundFooterBar(
                title = "Cor",
                applyToAll = applyToAll,
                onToggleApplyToAll = onToggleApplyToAll,
                onConfirm = onClose
            )
        }
    }
}

@Composable
fun BackgroundImageInlinePanel(
    currentBackground: CanvasBackground,
    canvasScale: Float,
    applyToAll: Boolean,
    onToggleApplyToAll: () -> Unit,
    onSelectBackground: (CanvasBackground) -> Unit,
    onPickGalleryImage: () -> Unit,
    onScaleChange: (Float) -> Unit,
    onResetTransform: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CapCutPanelBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isNone = currentBackground.type == CanvasBackgroundType.NONE
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.clickable { onSelectBackground(CanvasBackground()) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CapCutCardBg)
                            .border(
                                width = if (isNone) 2.dp else 1.dp,
                                color = if (isNone) CapCutCyan else Color.White.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(10.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Block,
                            contentDescription = "Nenhum",
                            tint = if (isNone) CapCutCyan else Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = "Nenhum",
                        color = if (isNone) CapCutCyan else Color.White.copy(alpha = 0.75f),
                        fontSize = 10.sp
                    )
                }

                // Galeria (+ foto local)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.clickable(onClick = onPickGalleryImage)
                ) {
                    val hasCustomUri = currentBackground.type == CanvasBackgroundType.IMAGE &&
                        !currentBackground.imageUri.isNullOrBlank()
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1F2730))
                            .border(
                                width = if (hasCustomUri) 2.dp else 1.dp,
                                color = if (hasCustomUri) CapCutCyan else CapCutCyan.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(10.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (hasCustomUri) {
                            AsyncImage(
                                model = Uri.parse(currentBackground.imageUri),
                                contentDescription = "Imagem da galeria",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Escolher da galeria",
                                tint = CapCutCyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Text(
                        text = "Galeria",
                        color = if (hasCustomUri) CapCutCyan else Color.White.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Presets estilo CapCut
                CanvasBackgroundCatalog.imagePresets.forEach { preset ->
                    val isSelected = currentBackground.type == CanvasBackgroundType.IMAGE &&
                        currentBackground.presetId == preset.id
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.clickable {
                            onSelectBackground(
                                CanvasBackground(
                                    type = CanvasBackgroundType.IMAGE,
                                    presetId = preset.id
                                )
                            )
                        }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) CapCutCyan else Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                        ) {
                            CanvasBackgroundPresetBox(
                                preset = preset,
                                modifier = Modifier.matchParentSize()
                            )
                        }
                        Text(
                            text = preset.label,
                            color = if (isSelected) CapCutCyan else Color.White.copy(alpha = 0.72f),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 56.dp)
                        )
                    }
                }
            }

            CanvasScaleMiniBar(
                canvasScale = canvasScale,
                onScaleChange = onScaleChange,
                onResetTransform = onResetTransform
            )

            CapCutBackgroundFooterBar(
                title = "Imagem",
                applyToAll = applyToAll,
                onToggleApplyToAll = onToggleApplyToAll,
                onConfirm = onClose
            )
        }
    }
}

@Composable
fun BackgroundBlurInlinePanel(
    currentBackground: CanvasBackground,
    canvasScale: Float,
    applyToAll: Boolean,
    onToggleApplyToAll: () -> Unit,
    onSelectBackground: (CanvasBackground) -> Unit,
    onScaleChange: (Float) -> Unit,
    onResetTransform: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CanvasBackgroundCatalog.blurPresets.forEach { preset ->
                    val isSelected = if (preset.level == 0) {
                        currentBackground.type == CanvasBackgroundType.NONE ||
                            (currentBackground.type == CanvasBackgroundType.BLUR && currentBackground.blurLevel == 0)
                    } else {
                        currentBackground.type == CanvasBackgroundType.BLUR && currentBackground.blurLevel == preset.level
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                if (preset.level == 0) {
                                    onSelectBackground(CanvasBackground())
                                } else {
                                    onSelectBackground(
                                        CanvasBackground(
                                            type = CanvasBackgroundType.BLUR,
                                            blurLevel = preset.level
                                        )
                                    )
                                }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(CapCutCardBg)
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) CapCutCyan else Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (preset.level == 0) {
                                Icon(
                                    imageVector = Icons.Rounded.Block,
                                    contentDescription = preset.label,
                                    tint = if (isSelected) CapCutCyan else Color.White.copy(alpha = 0.75f),
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                // Miniatura demonstrativa do nível de desfoque
                                val samplePreset = CanvasBackgroundCatalog.imagePresets.first()
                                CanvasBackgroundPresetBox(
                                    preset = samplePreset,
                                    modifier = Modifier
                                        .matchParentSize()
                                        .blur((preset.level * 3).dp)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.BlurOn,
                                    contentDescription = preset.label,
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text(
                            text = preset.label,
                            color = if (isSelected) CapCutCyan else Color.White.copy(alpha = 0.75f),
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            CanvasScaleMiniBar(
                canvasScale = canvasScale,
                onScaleChange = onScaleChange,
                onResetTransform = onResetTransform
            )

            CapCutBackgroundFooterBar(
                title = "Desfocar",
                applyToAll = applyToAll,
                onToggleApplyToAll = onToggleApplyToAll,
                onConfirm = onClose
            )
        }
    }
}

// --- AJUSTE DE QUALIDADE DE IMAGEM ESTILO CAPCUT ---
@Composable
fun AdjustCategoryDock(
    activeMode: String,
    hasModifications: Boolean,
    onBackClick: () -> Unit,
    onSelectMode: (String) -> Unit,
    onAutoEnhance: () -> Unit,
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    CapCutLevel2Dock(onBackClick = onBackClick, modifier = modifier) {
        ContextualToolItem(
            icon = Icons.Rounded.Tune,
            label = "Personalizar",
            enabled = true,
            isActive = activeMode == "custom",
            onClick = { onSelectMode("custom") }
        )
        ContextualToolItem(
            icon = Icons.Rounded.Hd,
            label = "Qualidade",
            enabled = true,
            isActive = activeMode == "quality",
            onClick = { onSelectMode("quality") }
        )
        ContextualToolItem(
            icon = Icons.Rounded.AutoFixHigh,
            label = "Automático",
            enabled = true,
            onClick = onAutoEnhance
        )
        ContextualToolItem(
            icon = Icons.Rounded.RestartAlt,
            label = "Redefinir",
            enabled = hasModifications,
            onClick = onResetAll
        )
    }
}

@Composable
fun AdjustInlinePanel(
    adjustments: ImageAdjustments,
    mode: String,
    applyToAll: Boolean,
    onModeChange: (String) -> Unit,
    onToggleApplyToAll: () -> Unit,
    onLivePreview: (ImageAdjustments) -> Unit,
    onCommitAdjustments: (ImageAdjustments) -> Unit,
    onApplyPreset: (String) -> Unit,
    onResetParam: (AdjustParamType) -> Unit,
    onResetAll: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedParam by remember { mutableStateOf(AdjustParamType.BRIGHTNESS) }
    var draftAdjustments by remember(adjustments) { mutableStateOf(adjustments) }
    val currentValue = draftAdjustments.valueOf(selectedParam)

    Surface(
        color = CapCutPanelBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Cabeçalho estilo CapCut: Abas Personalizar / Qualidade do vídeo + Valor ao vivo + ✓
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("custom" to "Ajustar", "quality" to "Qualidade do vídeo").forEach { (key, label) ->
                        val selected = mode == key
                        Text(
                            text = label,
                            color = if (selected) CapCutCyan else Color.White.copy(alpha = 0.65f),
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) Color(0xFF1F2730) else Color.Transparent)
                                .clickable { onModeChange(key) }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (mode == "custom" && draftAdjustments.modifiedCount() > 0) {
                        Text(
                            text = "${draftAdjustments.modifiedCount()} ativo(s)",
                            color = CapCutCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF1B2B32))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Confirmar ajustes",
                            tint = CapCutCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (mode == "quality") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AdjustQualityCatalog.qualityPresets.forEach { preset ->
                        val isApplied = draftAdjustments == preset.adjustments
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .width(78.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isApplied) Color(0xFF1A2930) else CapCutCardBg)
                                .border(
                                    width = if (isApplied) 1.5.dp else 1.dp,
                                    color = if (isApplied) CapCutCyan else Color.White.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    draftAdjustments = preset.adjustments
                                    onApplyPreset(preset.id)
                                }
                                .padding(horizontal = 6.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = if (preset.id == "auto") Icons.Rounded.AutoFixHigh else Icons.Rounded.Hd,
                                contentDescription = preset.label,
                                tint = if (isApplied) CapCutCyan else Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = preset.label,
                                color = if (isApplied) CapCutCyan else Color.White.copy(alpha = 0.88f),
                                fontSize = 10.sp,
                                fontWeight = if (isApplied) FontWeight.Bold else FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                // Slider ao vivo com marcação de zero e valor numérico
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = selectedParam.label,
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.width(68.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selectedParam.isBipolar) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(10.dp)
                                    .background(Color.White.copy(alpha = 0.45f))
                            )
                        }
                        Slider(
                            value = currentValue,
                            onValueChange = { rawVal ->
                                val snapped = if (abs(rawVal) < 1.2f) 0f else rawVal.roundToInt().toFloat()
                                val updated = draftAdjustments.withParam(selectedParam, snapped)
                                draftAdjustments = updated
                                onLivePreview(updated)
                            },
                            onValueChangeFinished = {
                                onCommitAdjustments(draftAdjustments)
                            },
                            valueRange = selectedParam.min..selectedParam.max,
                            colors = SliderDefaults.colors(
                                thumbColor = CapCutCyan,
                                activeTrackColor = CapCutCyan,
                                inactiveTrackColor = Color(0xFF2D2D38)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp)
                        )
                    }

                    val rounded = currentValue.roundToInt()
                    val formattedValue = if (selectedParam.isBipolar && rounded > 0) "+$rounded" else "$rounded"
                    Text(
                        text = formattedValue,
                        color = if (rounded != 0) CapCutCyan else Color.White.copy(alpha = 0.72f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .width(44.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(CapCutCardBg)
                            .clickable {
                                val reset = draftAdjustments.resetParam(selectedParam)
                                draftAdjustments = reset
                                onResetParam(selectedParam)
                            }
                            .padding(vertical = 4.dp)
                    )
                }

                // Lista horizontal de ferramentas CapCut (Ajuste automático + 15 parâmetros)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Ajuste automático (Inteligente)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .width(56.dp)
                            .clickable {
                                val autoAdj = AdjustQualityCatalog.autoEnhance.adjustments
                                draftAdjustments = autoAdj
                                onApplyPreset("auto")
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF1B242B))
                                .border(1.dp, CapCutCyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoFixHigh,
                                contentDescription = "Automático",
                                tint = CapCutCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "Auto",
                            color = CapCutCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    AdjustParamType.entries.forEach { param ->
                        val isSelected = param == selectedParam
                        val valInt = draftAdjustments.valueOf(param).roundToInt()
                        val isModified = valInt != 0
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .width(58.dp)
                                .clickable { selectedParam = param }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) Color(0xFF1A2930) else CapCutCardBg)
                                    .border(
                                        width = if (isSelected) 1.8.dp else 1.dp,
                                        color = when {
                                            isSelected -> CapCutCyan
                                            isModified -> CapCutCyan.copy(alpha = 0.45f)
                                            else -> Color.White.copy(alpha = 0.12f)
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = adjustParamIcon(param),
                                    contentDescription = param.label,
                                    tint = if (isSelected || isModified) CapCutCyan else Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(20.dp)
                                )
                                if (isModified) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(CapCutCyan)
                                    )
                                }
                            }
                            Text(
                                text = param.label,
                                color = when {
                                    isSelected -> CapCutCyan
                                    isModified -> Color.White
                                    else -> Color.White.copy(alpha = 0.72f)
                                },
                                fontSize = 10.sp,
                                fontWeight = if (isSelected || isModified) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Rodapé estilo CapCut: Redefinir + Aplicar a tudo
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !draftAdjustments.isDefault()) {
                                draftAdjustments = ImageAdjustments()
                                onResetAll()
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val canReset = !draftAdjustments.isDefault()
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Redefinir tudo",
                            tint = if (canReset) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Redefinir",
                            color = if (canReset) Color.White else Color.White.copy(alpha = 0.35f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (mode == "custom" && draftAdjustments.isModified(selectedParam)) {
                        Text(
                            text = "Zerar ${selectedParam.label}",
                            color = CapCutCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(CapCutCardBg)
                                .clickable {
                                    val reset = draftAdjustments.resetParam(selectedParam)
                                    draftAdjustments = reset
                                    onResetParam(selectedParam)
                                }
                                .padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleApplyToAll)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (applyToAll) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                        contentDescription = "Aplicar a tudo",
                        tint = if (applyToAll) CapCutCyan else Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Aplicar a tudo",
                        color = if (applyToAll) Color.White else Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        fontWeight = if (applyToAll) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

private fun adjustParamIcon(param: AdjustParamType): ImageVector = when (param) {
    AdjustParamType.BRIGHTNESS -> Icons.Rounded.Brightness6
    AdjustParamType.CONTRAST -> Icons.Rounded.Contrast
    AdjustParamType.SATURATION -> Icons.Rounded.WaterDrop
    AdjustParamType.EXPOSURE -> Icons.Rounded.WbSunny
    AdjustParamType.SHARPEN -> Icons.Rounded.AutoAwesome
    AdjustParamType.CLARITY -> Icons.Rounded.Deblur
    AdjustParamType.HIGHLIGHTS -> Icons.Rounded.Flare
    AdjustParamType.SHADOWS -> Icons.Rounded.Brightness2
    AdjustParamType.WHITES -> Icons.Rounded.WbIncandescent
    AdjustParamType.BLACKS -> Icons.Rounded.Brightness1
    AdjustParamType.TEMPERATURE -> Icons.Rounded.Thermostat
    AdjustParamType.TINT -> Icons.Rounded.Gradient
    AdjustParamType.FADE -> Icons.Rounded.Opacity
    AdjustParamType.VIGNETTE -> Icons.Rounded.Vignette
    AdjustParamType.GRAIN -> Icons.Rounded.Grain
}



