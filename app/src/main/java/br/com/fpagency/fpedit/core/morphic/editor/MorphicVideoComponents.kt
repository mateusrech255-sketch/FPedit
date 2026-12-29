package br.com.fpagency.fpedit.core.morphic.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.preferredFrameRate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.fpagency.fpedit.core.morphic.components.MorphicButton
import br.com.fpagency.fpedit.core.morphic.components.MorphicChip
import br.com.fpagency.fpedit.core.morphic.components.MorphicIconButton
import br.com.fpagency.fpedit.core.morphic.components.MorphicProgress
import br.com.fpagency.fpedit.core.morphic.components.MorphicSurface
import br.com.fpagency.fpedit.core.morphic.haptics.MorphicHapticEvent
import br.com.fpagency.fpedit.core.morphic.interaction.morphicClickable
import br.com.fpagency.fpedit.core.morphic.interaction.morphicPressDeform
import br.com.fpagency.fpedit.core.morphic.interaction.rememberMorphicPressState
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterials
import br.com.fpagency.fpedit.core.morphic.navigation.MorphicBar
import br.com.fpagency.fpedit.core.morphic.navigation.MorphicBarItem
import br.com.fpagency.fpedit.core.morphic.navigation.MorphicBarStyle
import br.com.fpagency.fpedit.core.morphic.performance.MorphicWorkload
import br.com.fpagency.fpedit.core.morphic.performance.MorphicWorkloadEffect
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicPalette
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicElevation
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicShapeTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicSpacingTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicTypographyTokens

/** Item de ferramenta contextual para [MorphicContextualTools]. */
@Immutable
data class MorphicToolItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val selected: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * Contêiner especializado para a timeline multitrack de vídeo.
 * Usa superfície `Carbon` (mínimo reflexo, foco total nos quadros) e declara `MorphicWorkload.Playback`
 * enquanto [isPlaying] ou [isScrubbing] estiverem ativos para que a UI ceda GPU/CPU ao pipeline de vídeo.
 */
@Composable
fun MorphicTimeline(
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
    isScrubbing: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (isPlaying || isScrubbing) {
        MorphicWorkloadEffect(MorphicWorkload.Playback)
    }
    MorphicSurface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isPlaying || isScrubbing) Modifier.preferredFrameRate(FrameRateCategory.High)
                else Modifier
            ),
        material = MorphicMaterials.Carbon,
        shape = RoundedCornerShape(0.dp),
        elevation = MorphicElevation.Flat,
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

/** Alias semântico explícito para aplicativos de edição de vídeo. */
@Composable
fun MorphicVideoTimeline(
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
    isScrubbing: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    MorphicTimeline(modifier = modifier, isPlaying = isPlaying, isScrubbing = isScrubbing, content = content)
}

/** Dock Nível 1 do editor: ancorado, rolável, superfície `Carbon` e posições previsíveis. */
@Composable
fun MorphicEditingDock(
    items: List<MorphicBarItem>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    contextual: (@Composable ColumnScope.() -> Unit)? = null,
    contextualExpanded: Boolean = false,
    onContextualExpandedChange: ((Boolean) -> Unit)? = null,
) {
    MorphicBar(
        items = items,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        modifier = modifier,
        style = MorphicBarStyle.Docked,
        scrollable = true,
        material = MorphicMaterials.Carbon,
        contextual = contextual,
        contextualExpanded = contextualExpanded,
        onContextualExpandedChange = onContextualExpandedChange,
    )
}

/**
 * Faixa Nível 2 de ferramentas contextuais com botão fixo de retorno `<` ancorado à esquerda
 * e rolagem horizontal estável para as ações da ferramenta selecionada.
 */
@Composable
fun MorphicContextualTools(
    tools: List<MorphicToolItem>,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMorphicPalette.current
    MorphicSurface(
        modifier = modifier.fillMaxWidth(),
        material = MorphicMaterials.Carbon,
        shape = RoundedCornerShape(topStart = MorphicShapeTokens.lg, topEnd = MorphicShapeTokens.lg),
        elevation = MorphicElevation.Floating,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .heightIn(min = 64.dp)
                .padding(horizontal = MorphicSpacingTokens.xs, vertical = MorphicSpacingTokens.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MorphicIconButton(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "Voltar ao menu principal",
                onClick = onBackClick,
                material = MorphicMaterials.Matte,
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = MorphicSpacingTokens.xs)
                    .width(1.dp)
                    .height(28.dp)
                    .background(palette.outline),
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(MorphicSpacingTokens.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tools.forEach { tool ->
                    val interaction = remember { MutableInteractionSource() }
                    val press = rememberMorphicPressState(interaction)
                    val fg = if (tool.selected) palette.accentOnSurface else palette.onSurface
                    Column(
                        modifier = Modifier
                            .morphicClickable(
                                interactionSource = interaction,
                                enabled = tool.enabled,
                                role = Role.Button,
                                onClick = tool.onClick,
                            )
                            .morphicPressDeform(press)
                            .clip(MorphicShapeTokens.shapeSm)
                            .padding(horizontal = MorphicSpacingTokens.md, vertical = MorphicSpacingTokens.xs),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(tool.icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tool.label,
                            color = fg,
                            style = if (tool.selected) MorphicTypographyTokens.barLabelSelected else MorphicTypographyTokens.barLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Controles de reprodução profissionais com timecode tabular (`tnum`), botão central Play/Pause
 * tátil e slots laterais. Nenhum efeito gráfico é aplicado sobre a superfície do vídeo.
 */
@Composable
fun MorphicPlaybackControls(
    isPlaying: Boolean,
    timecodeText: String,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier,
    leadingContent: (@Composable RowScope.() -> Unit)? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
) {
    val palette = LocalMorphicPalette.current
    MorphicSurface(
        modifier = modifier.fillMaxWidth().heightIn(min = 44.dp),
        material = MorphicMaterials.Carbon,
        shape = RoundedCornerShape(0.dp),
        elevation = MorphicElevation.Flat,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MorphicSpacingTokens.md),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier.align(Alignment.CenterStart),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MorphicSpacingTokens.sm),
            ) {
                Text(
                    text = timecodeText,
                    color = palette.onSurface,
                    style = TextStyle(fontFeatureSettings = "tnum").merge(MorphicTypographyTokens.label),
                    maxLines = 1,
                )
                leadingContent?.invoke(this)
            }

            MorphicIconButton(
                icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pausar" else "Reproduzir",
                onClick = onTogglePlayPause,
                haptic = MorphicHapticEvent.Selection,
                modifier = Modifier.align(Alignment.Center),
            )

            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MorphicSpacingTokens.xs),
            ) {
                trailingContent?.invoke(this)
            }
        }
    }
}

/** Linha de metadado técnico exibida no [MorphicMediaInspector]. */
@Immutable
data class MorphicInspectorEntry(val label: String, val value: String)

/** Inspetor compacto de propriedades de mídia/clipe (resolução, FPS, codec, duração, áudio). */
@Composable
fun MorphicMediaInspector(
    title: String,
    entries: List<MorphicInspectorEntry>,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMorphicPalette.current
    MorphicSurface(
        modifier = modifier.fillMaxWidth(),
        material = MorphicMaterials.Carbon,
        shape = MorphicShapeTokens.shapeMd,
        elevation = MorphicElevation.Raised,
    ) {
        Column(
            modifier = Modifier.padding(MorphicSpacingTokens.md),
            verticalArrangement = Arrangement.spacedBy(MorphicSpacingTokens.xs),
        ) {
            Text(
                text = title,
                style = MorphicTypographyTokens.labelSelected,
                color = palette.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            entries.forEach { entry ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(entry.label, style = MorphicTypographyTokens.barLabel, color = palette.onSurfaceMuted)
                    Text(
                        entry.value,
                        style = TextStyle(fontFeatureSettings = "tnum").merge(MorphicTypographyTokens.barLabelSelected),
                        color = palette.onSurface,
                    )
                }
            }
        }
    }
}

/** Controlador tátil para edição de keyframes (anterior/próximo, adicionar/remover, interpolação). */
@Composable
fun MorphicKeyframeEditor(
    hasPrevious: Boolean,
    hasNext: Boolean,
    isOnKeyframe: Boolean,
    easingLabels: List<String>,
    selectedEasingIndex: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleKeyframe: () -> Unit,
    onSelectEasing: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    MorphicSurface(
        modifier = modifier.fillMaxWidth(),
        material = MorphicMaterials.Carbon,
        shape = MorphicShapeTokens.shapeLg,
        elevation = MorphicElevation.Raised,
    ) {
        Column(
            modifier = Modifier.padding(MorphicSpacingTokens.md),
            verticalArrangement = Arrangement.spacedBy(MorphicSpacingTokens.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MorphicIconButton(
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Keyframe anterior",
                    onClick = onPrevious,
                    enabled = hasPrevious,
                )
                MorphicButton(
                    text = if (isOnKeyframe) "Remover keyframe" else "Adicionar keyframe",
                    onClick = onToggleKeyframe,
                    leadingIcon = Icons.Rounded.Add,
                )
                MorphicIconButton(
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Próximo keyframe",
                    onClick = onNext,
                    enabled = hasNext,
                )
            }
            if (easingLabels.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(MorphicSpacingTokens.xs),
                ) {
                    easingLabels.forEachIndexed { index, label ->
                        MorphicChip(
                            label = label,
                            selected = index == selectedEasingIndex,
                            onClick = { onSelectEasing(index) },
                        )
                    }
                }
            }
        }
    }
}

/** Canal individual de áudio para [MorphicAudioMixer]. */
@Immutable
data class MorphicAudioChannel(
    val id: String,
    val label: String,
    val gain: Float,
    val muted: Boolean,
    val onGainChange: (Float) -> Unit,
    val onToggleMute: () -> Unit,
)

/** Mixer de canais de áudio com mute tátil e controle preciso de ganho. */
@Composable
fun MorphicAudioMixer(
    channels: List<MorphicAudioChannel>,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMorphicPalette.current
    MorphicSurface(
        modifier = modifier.fillMaxWidth(),
        material = MorphicMaterials.Carbon,
        shape = MorphicShapeTokens.shapeLg,
        elevation = MorphicElevation.Raised,
    ) {
        Column(
            modifier = Modifier.padding(MorphicSpacingTokens.md),
            verticalArrangement = Arrangement.spacedBy(MorphicSpacingTokens.sm),
        ) {
            channels.forEach { channel ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MorphicSpacingTokens.sm),
                ) {
                    MorphicIconButton(
                        icon = if (channel.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = if (channel.muted) "Reativar ${channel.label}" else "Silenciar ${channel.label}",
                        selected = channel.muted,
                        onClick = channel.onToggleMute,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(channel.label, style = MorphicTypographyTokens.label, color = palette.onSurface)
                            Text(
                                "${(channel.gain * 100).toInt()}%",
                                style = TextStyle(fontFeatureSettings = "tnum").merge(MorphicTypographyTokens.barLabel),
                                color = palette.onSurfaceMuted,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = MorphicSpacingTokens.xxs),
                        ) {
                            MorphicProgress(
                                progress = if (channel.muted) 0f else channel.gain.coerceIn(0f, 1f),
                                height = 6.dp,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Moldura padronizada para painéis de efeitos e ajustes de cor/imagem. */
@Composable
fun MorphicEffectsPanel(
    title: String,
    modifier: Modifier = Modifier,
    onReset: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalMorphicPalette.current
    MorphicSurface(
        modifier = modifier.fillMaxWidth(),
        material = MorphicMaterials.Carbon,
        shape = MorphicShapeTokens.shapeLg,
        elevation = MorphicElevation.Floating,
    ) {
        Column(
            modifier = Modifier.padding(MorphicSpacingTokens.md),
            verticalArrangement = Arrangement.spacedBy(MorphicSpacingTokens.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MorphicTypographyTokens.title,
                    color = palette.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                if (onReset != null) {
                    MorphicIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Redefinir $title",
                        onClick = onReset,
                    )
                }
            }
            content()
        }
    }
}

/**
 * Interface de ação/progresso para exportação de vídeo.
 * Declara automaticamente [MorphicWorkload.Intensive] enquanto [isExporting] = true para
 * priorizar codificação Media3 Transformer e evitar competição térmica/GPU.
 */
@Composable
fun MorphicExportInterface(
    buttonText: String,
    summaryText: String,
    isExporting: Boolean,
    enabled: Boolean,
    onStartExport: () -> Unit,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    leadingIcon: ImageVector? = null,
) {
    if (isExporting) {
        MorphicWorkloadEffect(MorphicWorkload.Intensive)
    }
    val palette = LocalMorphicPalette.current
    MorphicSurface(
        modifier = modifier.fillMaxWidth(),
        material = MorphicMaterials.Matte,
        shape = RoundedCornerShape(topStart = MorphicShapeTokens.lg, topEnd = MorphicShapeTokens.lg),
        elevation = MorphicElevation.Floating,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = MorphicSpacingTokens.lg, vertical = MorphicSpacingTokens.md),
            verticalArrangement = Arrangement.spacedBy(MorphicSpacingTokens.sm),
        ) {
            if (isExporting) {
                MorphicProgress(progress = progress)
                Text(
                    text = summaryText,
                    style = MorphicTypographyTokens.barLabel,
                    color = palette.onSurfaceMuted,
                )
            }
            MorphicButton(
                text = buttonText,
                onClick = onStartExport,
                enabled = enabled,
                loading = isExporting,
                leadingIcon = leadingIcon,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Contêiner de navegador de mídia/projetos com padding consistente e proteção contra sobreposição. */
@Composable
fun MorphicMediaBrowser(
    title: String,
    modifier: Modifier = Modifier,
    headerAction: (@Composable () -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(MorphicSpacingTokens.lg),
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalMorphicPalette.current
    Column(modifier = modifier.fillMaxWidth().padding(contentPadding)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MorphicTypographyTokens.title,
                color = palette.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            headerAction?.invoke()
        }
        Spacer(Modifier.height(MorphicSpacingTokens.sm))
        content()
    }
}
