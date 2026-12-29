package br.com.fpagency.fpedit.feature.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import br.com.fpagency.fpedit.domain.model.CanvasBackgroundCatalog
import br.com.fpagency.fpedit.domain.model.CaptionLanguage
import br.com.fpagency.fpedit.domain.model.CaptionTemplateCatalog
import br.com.fpagency.fpedit.domain.model.Project
import java.util.Locale

internal val AiStudioBg = Color(0xFF0A0B0E)
internal val AiCardBg = Color(0xFF131620)
internal val AiDialogBg = Color(0xFF141722)
internal val AiCardBorder = Color(0xFF232738)
internal val AiCyan = Color(0xFF00D8F5)
internal val AiCyanInk = Color(0xFF051319)
internal val AiMuted = Color(0xFF969EB2)

fun getAiToolIcon(toolId: AiToolId): ImageVector {
    return when (toolId) {
        AiToolId.AUTOCUT -> Icons.Rounded.ContentCut
        AiToolId.AUTO_CAPTIONS -> Icons.Rounded.ClosedCaption
        AiToolId.SCRIPT_WRITER -> Icons.Rounded.EditNote
        AiToolId.TEXT_TO_SPEECH -> Icons.Rounded.RecordVoiceOver
        AiToolId.QUALITY_ENHANCER -> Icons.Rounded.Hd
        AiToolId.SMART_REFRAME -> Icons.Rounded.AspectRatio
        AiToolId.VIDEO_TRANSCRIBE -> Icons.Rounded.GraphicEq
        AiToolId.AUDIO_EXTRACTOR -> Icons.Rounded.Audiotrack
        AiToolId.TELEPROMPTER -> Icons.Rounded.Subtitles
        AiToolId.IMAGE_GENERATOR -> Icons.Rounded.AutoAwesome
        AiToolId.VIDEO_GENERATOR -> Icons.Rounded.Movie
    }
}

@Composable
fun AiLabTopBar(
    creditsBalance: Int = 0,
    isAdmin: Boolean = false,
    onPlansClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(AiStudioBg)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF00E0FA), Color(0xFF6366F1))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column {
                Text(
                    text = "Lab de IA",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.3).sp
                )
                Text(
                    text = "Ferramentas mágicas · Estúdio FPedit",
                    color = AiMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Surface(
            shape = CircleShape,
            color = AiCyan.copy(alpha = 0.14f),
            border = BorderStroke(0.8.dp, AiCyan.copy(alpha = 0.38f)),
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onPlansClick)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(AiCyan)
                )
                Text(
                    text = if (isAdmin) "ADMIN · ∞" else "$creditsBalance CR · PLANOS",
                    color = AiCyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun AiLabCreditsStrip(
    planName: String,
    creditsBalance: Int,
    isAdmin: Boolean,
    onPlansClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onPlansClick),
        shape = RoundedCornerShape(14.dp),
        color = AiCardBg,
        border = BorderStroke(0.9.dp, AiCyan.copy(alpha = 0.32f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isAdmin) {
                        "Plano Admin · Créditos ilimitados"
                    } else {
                        "Plano $planName · $creditsBalance crédito(s) IA"
                    },
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Recarregue ou assine via Pix e Cartão (InfinitePay)",
                    color = AiMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Planos",
                    color = AiCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Ver planos",
                    tint = AiCyan,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun AutoCutHeroBanner(
    onStartAutoCut: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF102433),
                        Color(0xFF151929),
                        Color(0xFF1B142E)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        AiCyan.copy(alpha = 0.65f),
                        Color(0xFF8B5CF6).copy(alpha = 0.55f)
                    )
                ),
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onStartAutoCut)
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = AiCyan.copy(alpha = 0.18f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            tint = AiCyan,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "DESTAQUE ESTILO CAPCUT",
                            color = AiCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                Text(
                    text = "9:16 · 60fps",
                    color = Color(0xFFB8C2D8),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "AutoCut Mágico com IA",
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Escolha seus vídeos ou fotos e a IA monta cortes dinâmicos no ritmo com transições, grade de cor HDR e efeitos sonoros.",
                    color = Color(0xFFC2C9DC),
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Cortes no Ritmo", "Zoom & Flash", "Cor HDR", "SFX Automático").forEach { tag ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White.copy(alpha = 0.07f)
                    ) {
                        Text(
                            text = tag,
                            color = Color(0xFFDCE3F2),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Button(
                onClick = onStartAutoCut,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AiCyan,
                    contentColor = AiCyanInk
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Criar com AutoCut",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
fun AiCategoryChipsRow(
    selectedCategory: AiToolCategory,
    onCategorySelected: (AiToolCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(AiToolCategory.entries) { category ->
            val selected = category == selectedCategory
            FilterChip(
                selected = selected,
                onClick = { onCategorySelected(category) },
                label = {
                    Text(
                        text = category.label,
                        fontSize = 12.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = AiCardBg,
                    labelColor = Color(0xFFB5BDCE),
                    selectedContainerColor = AiCyan,
                    selectedLabelColor = AiCyanInk
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = AiCardBorder,
                    selectedBorderColor = AiCyan
                ),
                shape = CircleShape
            )
        }
    }
}

@Composable
fun AiToolsBentoGrid(
    tools: List<AiToolCardItem>,
    onToolClick: (AiToolId) -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = remember(tools) { tools.chunked(2) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        rows.forEach { pair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { item ->
                    AiToolBentoCard(
                        item = item,
                        onClick = { onToolClick(item.id) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun AiToolBentoCard(
    item: AiToolCardItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val startColor = Color(item.accentStartHex)
    val endColor = Color(item.accentEndHex)

    Card(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AiCardBg),
        border = BorderStroke(0.9.dp, AiCardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(listOf(startColor, endColor))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = getAiToolIcon(item.id),
                            contentDescription = item.title,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = startColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = item.badge,
                            color = startColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = item.title,
                        color = Color.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.subtitle,
                        color = AiMuted,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Abrir estúdio",
                    color = startColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = startColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun RecentProjectsAiSection(
    projects: List<Project>,
    onEnhanceProject: (Project) -> Unit,
    onReframeProject: (Project) -> Unit,
    onCaptionProject: (Project) -> Unit,
    modifier: Modifier = Modifier
) {
    if (projects.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Aplicar IA em Projeto Recente",
                    color = Color.White,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Crie uma versão otimizada sem alterar o rascunho original",
                    color = AiMuted,
                    fontSize = 11.5.sp
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(projects, key = { it.id }) { project ->
                val secs = (project.durationUs / 1_000_000L).coerceAtLeast(1L)
                val durationFormatted = String.format(Locale.ROOT, "%02d:%02d", secs / 60, secs % 60)

                Card(
                    shape = RoundedCornerShape(15.dp),
                    colors = CardDefaults.cardColors(containerColor = AiCardBg),
                    border = BorderStroke(0.9.dp, AiCardBorder),
                    modifier = Modifier.width(236.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF1D2232)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VideoLibrary,
                                    contentDescription = null,
                                    tint = AiCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = project.name,
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$durationFormatted · ${project.width}x${project.height}",
                                    color = AiMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QuickActionMiniChip(
                                label = "HDR",
                                color = Color(0xFFF59E0B),
                                onClick = { onEnhanceProject(project) },
                                modifier = Modifier.weight(1f)
                            )
                            QuickActionMiniChip(
                                label = "9:16",
                                color = Color(0xFF3B82F6),
                                onClick = { onReframeProject(project) },
                                modifier = Modifier.weight(1f)
                            )
                            QuickActionMiniChip(
                                label = "Legendar",
                                color = AiCyan,
                                onClick = { onCaptionProject(project) },
                                modifier = Modifier.weight(1.25f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionMiniChip(
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(0.7.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)
        )
    }
}

@Composable
fun AutoCutStudioDialog(
    selectedStyle: AutoCutStylePreset,
    includeSfx: Boolean,
    onSelectStyle: (AutoCutStylePreset) -> Unit,
    onToggleSfx: (Boolean) -> Unit,
    onConfirmPickMedia: () -> Unit,
    onDismiss: () -> Unit
) {
    AiStudioBaseDialog(
        title = "AutoCut Mágico IA",
        subtitle = "Cortes rítmicos, transições e cor automática",
        icon = Icons.Rounded.ContentCut,
        onDismiss = onDismiss
    ) {
        Text(
            text = "Estilo de Montagem",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AutoCutStylePreset.entries.forEach { preset ->
                val selected = preset == selectedStyle
                SelectableOptionCard(
                    title = preset.label,
                    subtitle = preset.description,
                    trailingBadge = "${preset.aspectRatioLabel} · ${preset.targetFps}fps",
                    selected = selected,
                    onClick = { onSelectStyle(preset) }
                )
            }
        }

        StudioSwitchRow(
            title = "Efeitos sonoros nas transições (SFX)",
            subtitle = "Adiciona impactos e whooshes sincronizados aos cortes",
            checked = includeSfx,
            onCheckedChange = onToggleSfx
        )

        PrimaryStudioButton(
            label = "Selecionar Vídeos e Fotos",
            icon = Icons.Rounded.AutoAwesome,
            onClick = onConfirmPickMedia
        )
    }
}

@Composable
fun AutoCaptionsStudioDialog(
    selectedTemplateId: String,
    selectedLanguage: CaptionLanguage,
    removeFillerWords: Boolean,
    recentProjects: List<Project>,
    onSelectTemplate: (String) -> Unit,
    onSelectLanguage: (CaptionLanguage) -> Unit,
    onToggleRemoveFiller: (Boolean) -> Unit,
    onPickVideo: () -> Unit,
    onApplyToRecentProject: (Project) -> Unit,
    onDismiss: () -> Unit
) {
    AiStudioBaseDialog(
        title = "Legendas Automáticas IA",
        subtitle = "Reconhecimento de fala com karaokê dinâmico",
        icon = Icons.Rounded.ClosedCaption,
        onDismiss = onDismiss
    ) {
        Text(
            text = "Estilo Visual (Presets CapCut)",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CaptionTemplateCatalog.presets, key = { it.id }) { preset ->
                val selected = preset.id == selectedTemplateId
                FilterChip(
                    selected = selected,
                    onClick = { onSelectTemplate(preset.id) },
                    label = {
                        Text(
                            text = preset.name,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color(0xFF0E1017),
                        labelColor = Color(0xFFD0D6E6),
                        selectedContainerColor = AiCyan,
                        selectedLabelColor = AiCyanInk
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = AiCardBorder,
                        selectedBorderColor = AiCyan
                    )
                )
            }
        }

        Text(
            text = "Idioma da Fala",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CaptionLanguage.entries) { lang ->
                val selected = lang == selectedLanguage
                FilterChip(
                    selected = selected,
                    onClick = { onSelectLanguage(lang) },
                    label = {
                        Text(
                            text = lang.label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color(0xFF0E1017),
                        labelColor = Color(0xFFD0D6E6),
                        selectedContainerColor = AiCyan.copy(alpha = 0.22f),
                        selectedLabelColor = AiCyan
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = AiCardBorder,
                        selectedBorderColor = AiCyan
                    )
                )
            }
        }

        StudioSwitchRow(
            title = "Remover pausas e vícios de linguagem",
            subtitle = "Limpa hesitações (\"é...\", \"tipo\", \"né\") automaticamente",
            checked = removeFillerWords,
            onCheckedChange = onToggleRemoveFiller
        )

        RecentProjectsInlinePicker(
            projects = recentProjects,
            actionLabel = "Legendar projeto existente",
            onProjectSelected = onApplyToRecentProject
        )

        PrimaryStudioButton(
            label = "Escolher Vídeo da Galeria",
            icon = Icons.Rounded.ClosedCaption,
            onClick = onPickVideo
        )
    }
}

@Composable
fun AiScriptWriterDialog(
    topic: String,
    selectedFormat: AiScriptFormat,
    selectedTone: AiScriptTone,
    generatedScripts: List<GeneratedAiScript>,
    selectedScriptIndex: Int,
    onTopicChange: (String) -> Unit,
    onSelectFormat: (AiScriptFormat) -> Unit,
    onSelectTone: (AiScriptTone) -> Unit,
    onGenerateClick: () -> Unit,
    onSelectScriptIndex: (Int) -> Unit,
    onCopyScript: (GeneratedAiScript) -> Unit,
    onSendToTts: () -> Unit,
    onUseInEditor: () -> Unit,
    onDismiss: () -> Unit,
    onOpenTeleprompter: () -> Unit = {}
) {
    val activeScript = generatedScripts.getOrNull(selectedScriptIndex)

    AiStudioBaseDialog(
        title = "Roteiro & Ganchos Virais IA",
        subtitle = "Estruturas de alta retenção para vídeos curtos",
        icon = Icons.Rounded.EditNote,
        onDismiss = onDismiss
    ) {
        OutlinedTextField(
            value = topic,
            onValueChange = onTopicChange,
            singleLine = true,
            label = { Text("Sobre o que é o seu vídeo?") },
            placeholder = { Text("Ex: Como crescer no Kwai Cut editando pelo celular") },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AiCyan,
                unfocusedBorderColor = AiCardBorder,
                focusedLabelColor = AiCyan,
                unfocusedLabelColor = AiMuted,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = AiCyan
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        // Sugestões rápidas de tema
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val suggestions = listOf(
                "Edição viral Kwai Cut",
                "Storytelling Narrastars",
                "Bastidores e rotina criativa",
                "Antes e depois de edição"
            )
            items(suggestions) { idea ->
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF0F121A),
                    border = BorderStroke(0.7.dp, AiCardBorder),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onTopicChange(idea) }
                ) {
                    Text(
                        text = idea,
                        color = Color(0xFFBDC5D8),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        Text(
            text = "Formato e Duração",
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AiScriptFormat.entries) { format ->
                val selected = format == selectedFormat
                FilterChip(
                    selected = selected,
                    onClick = { onSelectFormat(format) },
                    label = { Text(format.label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color(0xFF0E1017),
                        labelColor = Color(0xFFD0D6E6),
                        selectedContainerColor = AiCyan,
                        selectedLabelColor = AiCyanInk
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = AiCardBorder,
                        selectedBorderColor = AiCyan
                    )
                )
            }
        }

        Text(
            text = "Tom da Narrativa",
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AiScriptTone.entries) { tone ->
                val selected = tone == selectedTone
                FilterChip(
                    selected = selected,
                    onClick = { onSelectTone(tone) },
                    label = { Text(tone.label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color(0xFF0E1017),
                        labelColor = Color(0xFFD0D6E6),
                        selectedContainerColor = Color(0xFFA855F7).copy(alpha = 0.28f),
                        selectedLabelColor = Color(0xFFE9D5FF)
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = AiCardBorder,
                        selectedBorderColor = Color(0xFFA855F7)
                    )
                )
            }
        }

        OutlinedButton(
            onClick = onGenerateClick,
            border = BorderStroke(1.dp, AiCyan),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = AiCyan),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Gerar Variações de Roteiro", fontWeight = FontWeight.Bold)
        }

        if (generatedScripts.isNotEmpty() && activeScript != null) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(generatedScripts.size) { index ->
                    val selected = index == selectedScriptIndex
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectScriptIndex(index) },
                        label = {
                            Text(
                                text = "Roteiro ${index + 1}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color(0xFF0E1017),
                            labelColor = AiMuted,
                            selectedContainerColor = AiCyan.copy(alpha = 0.2f),
                            selectedLabelColor = AiCyan
                        )
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF0D1017),
                border = BorderStroke(1.dp, AiCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "${activeScript.title} · ${activeScript.totalSeconds}s",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )

                    activeScript.scenes.forEach { scene ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF151926))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = scene.stageTitle,
                                    color = AiCyan,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = scene.timeRangeLabel,
                                    color = AiMuted,
                                    fontSize = 11.sp
                                )
                            }
                            Text(
                                text = "\"${scene.narration}\"",
                                color = Color.White,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp
                            )
                            Text(
                                text = "Câmera/Edição: ${scene.visualDirection}",
                                color = Color(0xFF9AA3B8),
                                fontSize = 11.sp
                            )
                        }
                    }

                    Text(
                        text = activeScript.hashtags.joinToString(" "),
                        color = AiCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onCopyScript(activeScript) },
                    border = BorderStroke(1.dp, AiCardBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Copiar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onSendToTts,
                    border = BorderStroke(1.dp, Color(0xFF10B981)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF34D399)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.25f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RecordVoiceOver,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Gerar Voz IA", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            OutlinedButton(
                onClick = onOpenTeleprompter,
                border = BorderStroke(1.dp, AiCyan.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AiCyan),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Subtitles,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Gravar com Teleprompter Pro", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }

            PrimaryStudioButton(
                label = "Montar Storyboard no Editor",
                icon = Icons.Rounded.Movie,
                onClick = onUseInEditor
            )
        }
    }
}

@Composable
fun AiTextToSpeechDialog(
    ttsText: String,
    selectedVoicePreset: AiVoicePreset,
    generateCaptions: Boolean,
    recentProjects: List<Project>,
    onTextChange: (String) -> Unit,
    onSelectVoicePreset: (AiVoicePreset) -> Unit,
    onToggleCaptions: (Boolean) -> Unit,
    onSynthesizeAndPickMedia: () -> Unit,
    onApplyToRecentProject: (Project) -> Unit,
    onDismiss: () -> Unit
) {
    AiStudioBaseDialog(
        title = "Texto em Voz · Narração IA",
        subtitle = "Locução sintética offline alinhada com legendas",
        icon = Icons.Rounded.RecordVoiceOver,
        onDismiss = onDismiss
    ) {
        OutlinedTextField(
            value = ttsText,
            onValueChange = onTextChange,
            minLines = 3,
            maxLines = 5,
            label = { Text("Texto da Narração") },
            placeholder = { Text("Digite ou cole o roteiro que a IA vai narrar no vídeo...") },
            supportingText = {
                Text(
                    text = "${ttsText.length}/900 caracteres",
                    color = AiMuted,
                    fontSize = 11.sp
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AiCyan,
                unfocusedBorderColor = AiCardBorder,
                focusedLabelColor = AiCyan,
                unfocusedLabelColor = AiMuted,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = AiCyan
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (ttsText.isBlank()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val samples = listOf(
                    "Olha essa transformação incrível que fizemos em poucos segundos no FPedit!",
                    "Três dicas essenciais para aumentar a retenção dos seus vídeos hoje mesmo."
                )
                items(samples.size) { index ->
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF0F121A),
                        border = BorderStroke(0.7.dp, AiCardBorder),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onTextChange(samples[index]) }
                    ) {
                        Text(
                            text = "Usar exemplo ${index + 1}",
                            color = AiCyan,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        Text(
            text = "Timbre e Ritmo da Voz",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AiVoicePreset.entries.forEach { preset ->
                SelectableOptionCard(
                    title = preset.label,
                    subtitle = preset.subtitle,
                    trailingBadge = "${String.format(Locale.ROOT, "%.1fx", preset.speechRate)}",
                    selected = preset == selectedVoicePreset,
                    onClick = { onSelectVoicePreset(preset) }
                )
            }
        }

        StudioSwitchRow(
            title = "Gerar legendas sincronizadas automaticamente",
            subtitle = "Cria a faixa de legendas Amarelo Pop alinhada à locução",
            checked = generateCaptions,
            onCheckedChange = onToggleCaptions
        )

        if (ttsText.isNotBlank()) {
            RecentProjectsInlinePicker(
                projects = recentProjects,
                actionLabel = "Adicionar narração a projeto recente",
                onProjectSelected = onApplyToRecentProject
            )
        }

        PrimaryStudioButton(
            label = "Gerar Voz IA e Escolher Mídias",
            icon = Icons.Rounded.RecordVoiceOver,
            enabled = ttsText.isNotBlank(),
            onClick = onSynthesizeAndPickMedia
        )
    }
}

@Composable
fun AiQualityEnhancerDialog(
    selectedMode: AiEnhancerMode,
    enableSmooth60Fps: Boolean,
    recentProjects: List<Project>,
    onSelectMode: (AiEnhancerMode) -> Unit,
    onToggleSmooth60Fps: (Boolean) -> Unit,
    onPickMedia: () -> Unit,
    onApplyToRecentProject: (Project) -> Unit,
    onDismiss: () -> Unit
) {
    AiStudioBaseDialog(
        title = "Melhorar Qualidade & HDR",
        subtitle = "Restauração de nitidez, cor e fluidez 60fps",
        icon = Icons.Rounded.Hd,
        onDismiss = onDismiss
    ) {
        Text(
            text = "Modo de Aprimoramento IA",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AiEnhancerMode.entries.forEach { mode ->
                SelectableOptionCard(
                    title = mode.label,
                    subtitle = mode.description,
                    trailingBadge = "IA HDR",
                    selected = mode == selectedMode,
                    onClick = { onSelectMode(mode) }
                )
            }
        }

        StudioSwitchRow(
            title = "Fluidez 60fps (Optical Flow IA)",
            subtitle = "Ativa interpolação suave e upscaling na exportação",
            checked = enableSmooth60Fps,
            onCheckedChange = onToggleSmooth60Fps
        )

        RecentProjectsInlinePicker(
            projects = recentProjects,
            actionLabel = "Aprimorar projeto existente",
            onProjectSelected = onApplyToRecentProject
        )

        PrimaryStudioButton(
            label = "Selecionar Vídeo ou Foto",
            icon = Icons.Rounded.Hd,
            onClick = onPickMedia
        )
    }
}

@Composable
fun SmartReframeDialog(
    selectedTarget: SmartReframeTarget,
    selectedBlurLevel: Int,
    recentProjects: List<Project>,
    onSelectTarget: (SmartReframeTarget) -> Unit,
    onSelectBlurLevel: (Int) -> Unit,
    onPickMedia: () -> Unit,
    onApplyToRecentProject: (Project) -> Unit,
    onDismiss: () -> Unit
) {
    AiStudioBaseDialog(
        title = "Auto Enquadramento IA",
        subtitle = "Adaptação inteligente de proporção com fundo Blur",
        icon = Icons.Rounded.AspectRatio,
        onDismiss = onDismiss
    ) {
        Text(
            text = "Proporção de Destino",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SmartReframeTarget.entries.forEach { target ->
                SelectableOptionCard(
                    title = target.title,
                    subtitle = target.platformHint,
                    trailingBadge = "${target.width}x${target.height}",
                    selected = target == selectedTarget,
                    onClick = { onSelectTarget(target) }
                )
            }
        }

        Text(
            text = "Intensidade do Desfoque de Fundo (Blur IA)",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val blurOptions = CanvasBackgroundCatalog.blurPresets.filter { it.level > 0 }
            items(blurOptions, key = { it.level }) { blurPreset ->
                val selected = blurPreset.level == selectedBlurLevel
                FilterChip(
                    selected = selected,
                    onClick = { onSelectBlurLevel(blurPreset.level) },
                    label = {
                        Text(
                            text = blurPreset.label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color(0xFF0E1017),
                        labelColor = Color(0xFFD0D6E6),
                        selectedContainerColor = AiCyan,
                        selectedLabelColor = AiCyanInk
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = AiCardBorder,
                        selectedBorderColor = AiCyan
                    )
                )
            }
        }

        RecentProjectsInlinePicker(
            projects = recentProjects,
            actionLabel = "Re-enquadrar projeto existente",
            onProjectSelected = onApplyToRecentProject
        )

        PrimaryStudioButton(
            label = "Escolher Mídia da Galeria",
            icon = Icons.Rounded.AspectRatio,
            onClick = onPickMedia
        )
    }
}

@Composable
fun AiProcessingDialog(
    title: String,
    status: String
) {
    Dialog(onDismissRequest = {}) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = AiDialogBg),
            border = BorderStroke(1.dp, AiCardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(
                    color = AiCyan,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    text = title.ifBlank { "Processando com IA" },
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = status.ifBlank { "Preparando linha do tempo inteligente..." },
                    color = AiMuted,
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
private fun AiStudioBaseDialog(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = AiDialogBg),
            border = BorderStroke(1.dp, AiCardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .navigationBarsPadding()
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    Brush.linearGradient(listOf(AiCyan, Color(0xFF0077FF)))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = AiCyanInk,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = title,
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = subtitle,
                                color = AiMuted,
                                fontSize = 11.5.sp
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF202536))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Fechar",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                HorizontalDivider(thickness = 0.8.dp, color = AiCardBorder)

                content()
            }
        }
    }
}

@Composable
private fun SelectableOptionCard(
    title: String,
    subtitle: String,
    trailingBadge: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = if (selected) Color(0xFF10222E) else Color(0xFF0E1017),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) AiCyan.copy(alpha = 0.7f) else AiCardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    color = AiMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
            }

            Surface(
                shape = RoundedCornerShape(7.dp),
                color = if (selected) AiCyan.copy(alpha = 0.18f) else Color(0xFF1A1E2B)
            ) {
                Text(
                    text = trailingBadge,
                    color = if (selected) AiCyan else Color(0xFFB5BDCE),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun StudioSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0E1017))
            .border(0.8.dp, AiCardBorder, RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 13.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = AiMuted,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AiCyanInk,
                checkedTrackColor = AiCyan,
                uncheckedThumbColor = AiMuted,
                uncheckedTrackColor = AiCardBorder
            )
        )
    }
}

@Composable
private fun RecentProjectsInlinePicker(
    projects: List<Project>,
    actionLabel: String,
    onProjectSelected: (Project) -> Unit
) {
    if (projects.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = actionLabel,
            color = AiMuted,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(projects.take(5), key = { it.id }) { proj ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF0E1017),
                    border = BorderStroke(0.8.dp, AiCardBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onProjectSelected(proj) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = AiCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = proj.name,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrimaryStudioButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = AiCyan,
            contentColor = AiCyanInk,
            disabledContainerColor = Color(0xFF1D2230),
            disabledContentColor = Color(0xFF6B7284)
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}
