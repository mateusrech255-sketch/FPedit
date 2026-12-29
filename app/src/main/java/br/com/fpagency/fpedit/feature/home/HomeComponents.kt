package br.com.fpagency.fpedit.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.rounded.Close
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.FilterBAndW
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.fpagency.fpedit.core.auth.CircularUserAvatar
import br.com.fpagency.fpedit.core.auth.UserProfile
import br.com.fpagency.fpedit.core.designsystem.theme.LocalMorphicEnabled
import br.com.fpagency.fpedit.core.morphic.components.MorphicButton
import br.com.fpagency.fpedit.core.morphic.components.MorphicButtonVariant
import br.com.fpagency.fpedit.core.morphic.components.MorphicDialog
import br.com.fpagency.fpedit.core.morphic.components.MorphicIconButton
import br.com.fpagency.fpedit.core.morphic.components.MorphicSurface
import br.com.fpagency.fpedit.core.morphic.components.MorphicTextField
import br.com.fpagency.fpedit.core.morphic.components.MorphicToolbar
import br.com.fpagency.fpedit.core.morphic.context.LocalMorphicContext
import br.com.fpagency.fpedit.core.morphic.haptics.MorphicHapticEvent
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterials
import br.com.fpagency.fpedit.core.morphic.navigation.MorphicBar
import br.com.fpagency.fpedit.core.morphic.navigation.MorphicBarBadge
import br.com.fpagency.fpedit.core.morphic.navigation.MorphicBarItem
import br.com.fpagency.fpedit.core.morphic.theme.Morphic
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicElevation
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicShapeTokens
import br.com.fpagency.fpedit.domain.model.Project
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
private fun Modifier.bounceClick(onClick: () -> Unit): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1.0f,
        label = "bounceClickScale"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = androidx.compose.foundation.LocalIndication.current,
            onClick = onClick
        )
}

private fun resolveAspectBadge(aspectRatio: Float): String = when {
    abs(aspectRatio - (9f / 16f)) < 0.08f -> "9:16"
    abs(aspectRatio - (3f / 4f)) < 0.08f -> "3:4"
    abs(aspectRatio - 1f) < 0.08f -> "1:1"
    abs(aspectRatio - (4f / 3f)) < 0.08f -> "4:3"
    else -> "16:9"
}

private fun formatRelativeTimestamp(updatedAtMs: Long): String {
    val diffMs = (System.currentTimeMillis() - updatedAtMs).coerceAtLeast(0L)
    val min = diffMs / 60_000L
    val hours = min / 60L
    return when {
        min < 1L -> "Agora"
        min < 60L -> "Há $min min"
        hours < 24L -> "Há $hours h"
        else -> SimpleDateFormat("dd/MM/yy", Locale.ROOT).format(Date(updatedAtMs))
    }
}

@Composable
fun HomeHeader(
    userProfile: UserProfile? = null,
    avatarUriOverride: String? = null,
    planBadgeText: String = "PRO",
    onAvatarClick: () -> Unit = {},
    onProClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0A0B0E))
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF00D8F5), Color(0xFF0088FF))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCut,
                    contentDescription = null,
                    tint = Color(0xFF071117),
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = "FPEdit",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.3).sp
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF15242B),
                modifier = Modifier
                    .clip(CircleShape)
                    .border(1.dp, Color(0xFF00D8F5).copy(alpha = 0.45f), CircleShape)
                    .clickable(onClick = onProClick)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFF00D8F5),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = planBadgeText,
                        color = Color(0xFF00D8F5),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (userProfile != null) {
                CircularUserAvatar(
                    photoUrl = avatarUriOverride ?: userProfile.effectivePhotoUrl,
                    displayName = userProfile.displayName,
                    size = 34.dp,
                    initialsFontSize = 12.sp,
                    borderWidth = 1.5.dp,
                    onClick = onAvatarClick
                )
            }
        }
    }
}

@Composable
fun PrimaryActionsRow(
    onNewVideoClick: () -> Unit,
    onEditPhotoClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Card Principal estilo CapCut "Novo Vídeo"
        Box(
            modifier = Modifier
                .weight(1.25f)
                .height(112.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF00E0FA), Color(0xFF00A3FF))
                    )
                )
                .bounceClick(onClick = onNewVideoClick),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddCircle,
                    contentDescription = "Novo Vídeo",
                    tint = Color(0xFF051319),
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Novo Vídeo",
                    color = Color(0xFF051319),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // Card Secundário "Editar Foto"
        Box(
            modifier = Modifier
                .weight(0.95f)
                .height(112.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF151720))
                .border(1.dp, Color(0xFF252836), RoundedCornerShape(18.dp))
                .bounceClick(onClick = onEditPhotoClick),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = "Editar Foto",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Editar Foto",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun TranscribeVideoBanner(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF13242E), Color(0xFF151720))
                )
            )
            .border(1.dp, Color(0xFF00D8F5).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF00E0FA), Color(0xFF0094FF))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = Color(0xFF051319),
                modifier = Modifier.size(22.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Transcrever Vídeo em Texto",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF00D8F5).copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "IA",
                        color = Color(0xFF00D8F5),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Extraia tudo que foi falado para copiar ou legendar",
                color = Color(0xFFA2A9BC),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Abrir ferramenta de transcrição",
            tint = Color(0xFF00D8F5),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun VideoToAudioBanner(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF141E2B), Color(0xFF151720))
                )
            )
            .border(1.dp, Color(0xFF4DD0E1).copy(alpha = 0.32f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF26E2D5), Color(0xFF00A3FF))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Audiotrack,
                contentDescription = null,
                tint = Color(0xFF051319),
                modifier = Modifier.size(22.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Converter Vídeo em Áudio",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF4DD0E1).copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "CODECS",
                        color = Color(0xFF4DD0E1),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Extraia em M4A, AAC, Opus, FLAC, WAV ou AMR",
                color = Color(0xFFA2A9BC),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Abrir conversor de vídeo em áudio",
            tint = Color(0xFF4DD0E1),
            modifier = Modifier.size(22.dp)
        )
    }
}

data class QuickTool(val name: String, val icon: ImageVector, val accentColor: Color)

@Composable
fun QuickToolsGrid(
    onToolClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tools = listOf(
        QuickTool("AutoCut", Icons.Rounded.ContentCut, Color(0xFF00D8F5)),
        QuickTool("Legendas", Icons.Rounded.ClosedCaption, Color(0xFFFFD54F)),
        QuickTool("Teleprompter", Icons.Rounded.Subtitles, Color(0xFF34D399)),
        QuickTool("Efeitos", Icons.Rounded.AutoFixHigh, Color(0xFFCE93D8)),
        QuickTool("Stickers", Icons.Rounded.EmojiEmotions, Color(0xFFFFAB91)),
        QuickTool("Ajustar", Icons.Rounded.Tune, Color(0xFF64B5F6)),
        QuickTool("Filtros", Icons.Rounded.FilterBAndW, Color(0xFF80CBC4)),
        QuickTool("Proporção", Icons.Rounded.AspectRatio, Color(0xFFA5D6A7))
    )

    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        modifier = modifier
            .fillMaxWidth()
            .height(166.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false
    ) {
        items(tools.size) { index ->
            val tool = tools[index]
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .bounceClick { onToolClick(tool.name) }
                    .padding(vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color(0xFF151720))
                        .border(0.8.dp, Color(0xFF232634), RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = tool.icon,
                        contentDescription = tool.name,
                        tint = tool.accentColor,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = tool.name,
                    color = Color(0xFFD5D8E2),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun RecentProjectsList(
    projects: List<Project>,
    selectedProjectIds: Set<String> = emptySet(),
    onProjectClick: (String) -> Unit = {},
    onProjectLongClick: (String) -> Unit = {},
    onRenameProject: (Project) -> Unit = {},
    onDuplicateProject: (String) -> Unit = {},
    onDeleteProject: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var aspectFilter by remember { mutableStateOf("all") } // all | 9:16 | 16:9 | 1:1

    val filteredProjects = remember(projects, searchQuery, aspectFilter) {
        projects.filter { proj ->
            val matchesQuery = searchQuery.isBlank() ||
                proj.name.contains(searchQuery.trim(), ignoreCase = true)
            val badge = resolveAspectBadge(proj.aspectRatio)
            val matchesRatio = aspectFilter == "all" || badge == aspectFilter
            matchesQuery && matchesRatio
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Projetos Recentes",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            if (projects.isNotEmpty()) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF191B24)
                ) {
                    Text(
                        text = "${filteredProjects.size}/${projects.size}",
                        color = Color(0xFF9EA3B4),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }

        if (projects.isNotEmpty()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Buscar projeto...", fontSize = 12.5.sp, color = Color(0xFF7D8294)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = Color(0xFF7D8294),
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = if (searchQuery.isNotBlank()) {
                    {
                        IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Limpar busca",
                                tint = Color(0xFF9EA3B4),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF00D8F5),
                    unfocusedBorderColor = Color(0xFF232634),
                    focusedContainerColor = Color(0xFF12141C),
                    unfocusedContainerColor = Color(0xFF12141C)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val filterChips = listOf(
                    "all" to "Todos",
                    "9:16" to "9:16 Reels/TikTok",
                    "16:9" to "16:9 YouTube",
                    "1:1" to "1:1 Feed"
                )
                items(filterChips) { (key, label) ->
                    val selected = aspectFilter == key
                    FilterChip(
                        selected = selected,
                        onClick = { aspectFilter = key },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF00D8F5),
                            selectedLabelColor = Color(0xFF061318),
                            containerColor = Color(0xFF151720),
                            labelColor = Color(0xFFC5C9D8)
                        ),
                        label = {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    )
                }
            }
        }

        if (projects.isEmpty()) {
            EmptyProjectsState()
        } else if (filteredProjects.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF13151D))
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Nenhum projeto corresponde ao filtro.",
                    color = Color(0xFF8C90A0),
                    fontSize = 12.5.sp
                )
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filteredProjects, key = { it.id }) { project ->
                    RecentProjectItem(
                        project = project,
                        isSelected = selectedProjectIds.contains(project.id),
                        isSelectionMode = selectedProjectIds.isNotEmpty(),
                        onClick = { onProjectClick(project.id) },
                        onLongClick = { onProjectLongClick(project.id) },
                        onRename = { onRenameProject(project) },
                        onDuplicate = { onDuplicateProject(project.id) },
                        onDelete = { onDeleteProject(project.id) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecentProjectItem(
    project: Project,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    onRename: () -> Unit = {},
    onDuplicate: () -> Unit = {},
    onDelete: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .width(128.dp)
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF171922))
                .border(0.8.dp, Color(0xFF282B38), RoundedCornerShape(14.dp))
        ) {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(32.dp),
                tint = Color.White.copy(alpha = 0.28f)
            )

            if (!project.thumbnail.isNullOrEmpty()) {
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

            // Gradiente sutil inferior para leitura do tempo
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
            )

            val formatStr = remember(project.durationUs) {
                String.format(
                    Locale.ROOT,
                    "%02d:%02d",
                    project.durationUs / 60000000,
                    (project.durationUs / 1000000) % 60
                )
            }
            Text(
                text = formatStr,
                style = TextStyle(
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            )

            val ratioBadge = remember(project.aspectRatio) { resolveAspectBadge(project.aspectRatio) }
            Surface(
                shape = RoundedCornerShape(5.dp),
                color = Color(0xFF00D8F5).copy(alpha = 0.88f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
            ) {
                Text(
                    text = ratioBadge,
                    color = Color(0xFF061318),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                )
            }

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF00D8F5).copy(alpha = 0.25f))
                        .border(2.dp, Color(0xFF00D8F5), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selecionado",
                        tint = Color(0xFF00D8F5),
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
            ) {
                if (!isSelectionMode) {
                    IconButton(
                        onClick = { showMenu = true },
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Mais opções",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = Color(0xFF1A1C24)
                ) {
                    DropdownMenuItem(
                        text = { Text("Renomear", color = Color.White) },
                        onClick = {
                            showMenu = false
                            onRename()
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Renomear",
                                tint = Color.White
                            )
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Duplicar", color = Color.White) },
                        onClick = {
                            showMenu = false
                            onDuplicate()
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Duplicar",
                                tint = Color.White
                            )
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Excluir",
                                color = Color(0xFFFF6B6B)
                            )
                        },
                        onClick = {
                            showMenu = false
                            onDelete()
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Excluir",
                                tint = Color(0xFFFF6B6B)
                            )
                        }
                    )
                }
                }
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = project.name,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val date = remember(project.updatedAt) {
            formatRelativeTimestamp(project.updatedAt)
        }
        Text(
            text = date,
            color = Color(0xFF8C90A0),
            fontSize = 11.sp
        )
    }
}

@Composable
fun EmptyProjectsState(modifier: Modifier = Modifier) {
    if (LocalMorphicEnabled.current) {
        val palette = Morphic.palette
        MorphicSurface(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            material = MorphicMaterials.Adaptive,
            shape = MorphicShapeTokens.shapeMd,
            elevation = MorphicElevation.Flat,
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Inbox,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = palette.onSurfaceMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Nenhum projeto ainda",
                    color = palette.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        return
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 24.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF13151D))
            .border(0.8.dp, Color(0xFF212430), RoundedCornerShape(16.dp))
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.Inbox,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = Color(0xFF6B7082)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Nenhum projeto ainda",
                color = Color(0xFFB5B9C7),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun FPEditBottomNavigation(
    selectedTab: Int = 0,
    hasUnreadInbox: Boolean = false,
    onTabSelected: (index: Int, label: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val navItems = listOf(
        "Editar" to Icons.Rounded.Edit,
        "Modelos" to Icons.Rounded.Dashboard,
        "Lab de IA" to Icons.Rounded.AutoAwesome,
        "Inbox" to Icons.Rounded.Email,
        "Eu" to Icons.Rounded.Person
    )

    if (LocalMorphicEnabled.current) {
        val barItems = remember(hasUnreadInbox) {
            navItems.mapIndexed { index, (label, icon) ->
                MorphicBarItem(
                    key = "home_$index",
                    label = label,
                    icon = icon,
                    badge = if (index == 3 && hasUnreadInbox) MorphicBarBadge.Dot else MorphicBarBadge.None
                )
            }
        }
        val contextDecision = LocalMorphicContext.current
        MorphicBar(
            items = barItems,
            selectedIndex = selectedTab.coerceIn(0, barItems.lastIndex),
            onSelect = { index -> onTabSelected(index, navItems[index].first) },
            style = contextDecision.barStyle,
            material = contextDecision.recommendedMaterial,
            modifier = modifier,
        )
        return
    }

    Surface(
        color = Color(0xFF0D0E13),
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            HorizontalDivider(thickness = 0.8.dp, color = Color(0xFF1B1D26))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                navItems.forEachIndexed { index, (label, icon) ->
                    val selected = index == selectedTab
                    val tint = if (selected) Color(0xFF00D8F5) else Color(0xFF8B8F9E)
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onTabSelected(index, label)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = tint,
                                modifier = Modifier.size(21.dp)
                            )
                            if (index == 3 && hasUnreadInbox) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF00D8F5))
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = label,
                            color = tint,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RenameProjectDialog(
    project: Project,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(project) { mutableStateOf(project.name) }

    if (LocalMorphicEnabled.current) {
        MorphicDialog(
            onDismissRequest = onDismiss,
            title = "Renomear Projeto",
            actions = {
                MorphicButton(
                    text = "Cancelar",
                    variant = MorphicButtonVariant.Tonal,
                    onClick = onDismiss,
                    haptic = MorphicHapticEvent.Selection,
                )
                MorphicButton(
                    text = "Salvar",
                    variant = MorphicButtonVariant.Primary,
                    enabled = name.isNotBlank(),
                    onClick = {
                        if (name.isNotBlank()) onConfirm(name.trim())
                    },
                )
            }
        ) {
            MorphicTextField(
                value = name,
                onValueChange = { name = it },
                label = "Nome do projeto",
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF171922),
        titleContentColor = Color.White,
        title = { Text("Renomear Projeto", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome do projeto") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onConfirm(name.trim())
                    }
                }
            ) {
                Text("Salvar", color = Color(0xFF00D8F5), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = Color(0xFFA0A4B3))
            }
        }
    )
}


@Composable
fun SelectionBottomBar(
    selectedCount: Int,
    onClearSelection: () -> Unit,
    onDeleteSelected: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (LocalMorphicEnabled.current) {
        val palette = Morphic.palette
        MorphicToolbar(
            modifier = modifier,
            docked = true,
            material = MorphicMaterials.Satin,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MorphicIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Cancelar",
                    onClick = onClearSelection,
                )
                Text(
                    text = "$selectedCount selecionado(s)",
                    color = palette.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            MorphicIconButton(
                icon = Icons.Rounded.Delete,
                contentDescription = "Excluir",
                tint = palette.error,
                haptic = MorphicHapticEvent.Error,
                onClick = onDeleteSelected,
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClearSelection) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancelar",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = "$selectedCount selecionado(s)",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
                
                IconButton(onClick = onDeleteSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Excluir",
                        tint = Color(0xFFFF6B6B)
                    )
                }
            }
        }
    }
}
