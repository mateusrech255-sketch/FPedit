package br.com.fpagency.fpedit.feature.me

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.fpagency.fpedit.core.designsystem.theme.LocalMorphicEnabled
import br.com.fpagency.fpedit.core.morphic.components.MorphicSwitch
import androidx.compose.ui.unit.sp
import br.com.fpagency.fpedit.core.auth.CircularUserAvatar
import kotlin.math.roundToInt

private val MeCardColor = Color(0xFF14161D)
private val MeBorderColor = Color(0xFF232634)
private val MeCyan = Color(0xFF00D8F5)
private val MeCyanInk = Color(0xFF061318)
private val MeMutedText = Color(0xFF949BB0)

@Composable
fun MeTopBar(
    onSettingsActionClick: () -> Unit,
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
        Text(
            text = "Eu",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.3).sp
        )

        IconButton(
            onClick = onSettingsActionClick,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(MeCardColor)
                .border(0.8.dp, MeBorderColor, CircleShape)
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Configurações de Exportação Padrão",
                tint = Color.White,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
fun MeProfileHeader(
    displayName: String,
    handle: String,
    bio: String,
    avatarUri: String?,
    email: String? = null,
    roleBadge: String? = null,
    onAvatarClick: () -> Unit,
    onEditProfileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clickable(onClick = onAvatarClick)
        ) {
            CircularUserAvatar(
                photoUrl = avatarUri,
                displayName = displayName,
                size = 68.dp,
                initialsFontSize = 22.sp,
                borderWidth = 1.5.dp,
                borderColor = Color.White.copy(alpha = 0.25f)
            )

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1A1D27))
                    .border(1.dp, Color(0xFF34384B), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = "Alterar foto",
                    tint = MeCyan,
                    modifier = Modifier.size(12.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = displayName,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!roleBadge.isNullOrBlank()) {
                    Surface(
                        shape = CircleShape,
                        color = MeCyan.copy(alpha = 0.14f),
                        border = BorderStroke(0.8.dp, MeCyan.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = roleBadge,
                            color = MeCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = email?.takeIf { it.isNotBlank() } ?: handle,
                color = MeCyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (bio.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = bio,
                    color = MeMutedText,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Surface(
            shape = CircleShape,
            color = MeCardColor,
            border = BorderStroke(0.8.dp, MeBorderColor),
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onEditProfileClick)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Editar Perfil",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Editar",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun MeStatsBar(
    projectsCount: Int,
    totalDurationFormatted: String,
    defaultQualityLabel: String,
    onProjectsClick: () -> Unit,
    onQualityClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        color = MeCardColor,
        border = BorderStroke(0.8.dp, MeBorderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatColumn(
                value = projectsCount.toString(),
                label = "Projetos",
                onClick = onProjectsClick,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(0.8.dp)
                    .height(28.dp)
                    .background(MeBorderColor)
            )
            StatColumn(
                value = totalDurationFormatted,
                label = "Tempo Editado",
                onClick = onProjectsClick,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(0.8.dp)
                    .height(28.dp)
                    .background(MeBorderColor)
            )
            StatColumn(
                value = defaultQualityLabel,
                label = "Saída Padrão",
                onClick = onQualityClick,
                modifier = Modifier.weight(1.15f)
            )
        }
    }
}

@Composable
private fun StatColumn(
    value: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = MeMutedText,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MeSubscriptionCard(
    planDisplayName: String,
    creditsBalance: Int,
    isPaidPlan: Boolean,
    isAdmin: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (isPaidPlan) Color(0xFF10B981) else MeCyan
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF11202D), Color(0xFF16182A), Color(0xFF1D152E))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(MeCyan.copy(alpha = 0.6f), Color(0xFF8B5CF6).copy(alpha = 0.45f))
                ),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.16f),
                        border = BorderStroke(0.7.dp, accent.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = planDisplayName.uppercase(),
                            color = accent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (isPaidPlan) {
                        Text(
                            text = "Zero Anúncios",
                            color = Color(0xFF10B981),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isAdmin) {
                        "Créditos IA ilimitados"
                    } else {
                        "$creditsBalance crédito(s) IA disponíveis"
                    },
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isPaidPlan) {
                        "Gerencie seu plano ou recarregue via InfinitePay."
                    } else {
                        "Assine via Pix ou Cartão (InfinitePay) e remova anúncios."
                    },
                    color = MeMutedText,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MeCyan,
                    contentColor = MeCyanInk
                ),
                shape = CircleShape,
                modifier = Modifier.height(36.dp)
            ) {
                Text(
                    text = if (isPaidPlan) "Gerenciar" else "Planos",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
fun MeStudioBannerCard(
    onNewProjectClick: () -> Unit,
    onOpenProjectsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF0E2934), Color(0xFF15192B))
                )
            )
            .border(1.dp, MeCyan.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MeCyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "FPEdit Studio Local",
                    color = MeCyan,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Renderização em hardware, legendas offline e ajustes de imagem prontos para uso.",
                color = Color(0xFFD5DAE8),
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onNewProjectClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MeCyan,
                        contentColor = MeCyanInk
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text(
                        text = "Novo Projeto",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenProjectsClick)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    ) {
                        Text(
                            text = "Ver Rascunhos",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MeSettingsGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = title,
            color = MeMutedText,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MeCardColor,
            border = BorderStroke(0.8.dp, MeBorderColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun MeNavigationSettingRow(
    icon: ImageVector,
    title: String,
    valueText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    statusBadgeText: String? = null,
    showDivider: Boolean = true,
    iconTint: Color = MeCyan
) {
    val hasSubtitle = !subtitle.isNullOrBlank()
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(
                    horizontal = 14.dp,
                    vertical = if (hasSubtitle) 12.dp else 14.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        color = MeMutedText,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!statusBadgeText.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(10.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF22C55E).copy(alpha = 0.14f),
                    border = BorderStroke(0.8.dp, Color(0xFF22C55E).copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF22C55E))
                        )
                        Text(
                            text = statusBadgeText,
                            color = Color(0xFF4ADE80),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
            } else if (valueText.isNotBlank()) {
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = valueText,
                    color = MeMutedText,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    modifier = Modifier.widthIn(max = 140.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            } else {
                Spacer(modifier = Modifier.width(8.dp))
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = Color(0xFF6B7285),
                modifier = Modifier.size(18.dp)
            )
        }
        if (showDivider) {
            HorizontalDivider(
                thickness = 0.8.dp,
                color = Color(0xFF1D202C),
                modifier = Modifier.padding(start = 60.dp)
            )
        }
    }
}

@Composable
fun MeSwitchSettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    showDivider: Boolean = true,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MeCyan.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MeCyan,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = subtitle,
                    color = MeMutedText,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (LocalMorphicEnabled.current) {
                MorphicSwitch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                )
            } else {
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MeCyanInk,
                        checkedTrackColor = MeCyan,
                        uncheckedThumbColor = Color(0xFF9EA3B4),
                        uncheckedTrackColor = Color(0xFF232634),
                        uncheckedBorderColor = Color(0xFF34384B)
                    )
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                thickness = 0.8.dp,
                color = Color(0xFF1D202C),
                modifier = Modifier.padding(start = 60.dp)
            )
        }
    }
}

@Composable
fun EditProfileDialog(
    currentName: String,
    currentHandle: String,
    currentBio: String,
    hasAvatar: Boolean,
    onDismiss: () -> Unit,
    onRemoveAvatar: () -> Unit,
    onSave: (name: String, handle: String, bio: String) -> Unit
) {
    var name by remember(currentName) { mutableStateOf(currentName) }
    var handle by remember(currentHandle) { mutableStateOf(currentHandle) }
    var bio by remember(currentBio) { mutableStateOf(currentBio) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MeCardColor,
        titleContentColor = Color.White,
        title = { Text("Editar Perfil", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome de exibição") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
                    label = { Text("Usuário (@handle)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Bio") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (hasAvatar) {
                    TextButton(
                        onClick = {
                            onRemoveAvatar()
                            onDismiss()
                        }
                    ) {
                        Text("Remover foto de perfil", color = Color(0xFFFF6E7A))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(name, handle, bio)
                    onDismiss()
                }
            ) {
                Text("Salvar", color = MeCyan, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = MeMutedText)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DefaultExportQualityDialog(
    initialResolution: String,
    initialFrameRate: Int,
    initialCodec: String,
    initialBitrateMbps: Int,
    onDismiss: () -> Unit,
    onSave: (resolution: String, frameRate: Int, codec: String, bitrateMbps: Int) -> Unit
) {
    var resolution by remember(initialResolution) { mutableStateOf(initialResolution) }
    var frameRate by remember(initialFrameRate) { mutableIntStateOf(initialFrameRate) }
    var codec by remember(initialCodec) { mutableStateOf(initialCodec) }
    var bitrateMbps by remember(initialBitrateMbps) { mutableIntStateOf(initialBitrateMbps) }

    val resolutions = listOf("720p", "1080p", "2K", "4K")
    val frameRates = listOf(24, 30, 60, 90, 120, 144)
    val codecs = listOf("h264" to "H.264", "hevc" to "H.265")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MeCardColor,
        titleContentColor = Color.White,
        title = { Text("Exportação Padrão", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Resolução", color = MeMutedText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    resolutions.forEach { res ->
                        val selected = res.equals(resolution, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { resolution = res },
                            label = { Text(res.uppercase(), fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color(0xFF1C1F2A),
                                labelColor = Color(0xFFB8BECE),
                                selectedContainerColor = MeCyan,
                                selectedLabelColor = MeCyanInk
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = MeBorderColor,
                                selectedBorderColor = MeCyan
                            )
                        )
                    }
                }

                Text("Taxa de Quadros (FPS)", color = MeMutedText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    frameRates.forEach { fps ->
                        val selected = fps == frameRate
                        FilterChip(
                            selected = selected,
                            onClick = { frameRate = fps },
                            label = { Text("${fps}fps", fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color(0xFF1C1F2A),
                                labelColor = Color(0xFFB8BECE),
                                selectedContainerColor = MeCyan,
                                selectedLabelColor = MeCyanInk
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = MeBorderColor,
                                selectedBorderColor = MeCyan
                            )
                        )
                    }
                }

                Text("Codec", color = MeMutedText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    codecs.forEach { (key, label) ->
                        val selected = key.equals(codec, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { codec = key },
                            label = { Text(label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color(0xFF1C1F2A),
                                labelColor = Color(0xFFB8BECE),
                                selectedContainerColor = MeCyan,
                                selectedLabelColor = MeCyanInk
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = MeBorderColor,
                                selectedBorderColor = MeCyan
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Bitrate Padrão", color = MeMutedText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("$bitrateMbps Mbps", color = MeCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = bitrateMbps.coerceIn(5, 50).toFloat(),
                    onValueChange = { bitrateMbps = it.roundToInt() },
                    valueRange = 5f..50f,
                    colors = SliderDefaults.colors(
                        thumbColor = MeCyan,
                        activeTrackColor = MeCyan,
                        inactiveTrackColor = MeBorderColor
                    )
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(resolution, frameRate, codec, bitrateMbps)
                    onDismiss()
                }
            ) {
                Text("Aplicar", color = MeCyan, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = MeMutedText)
            }
        }
    )
}

@Composable
fun DefaultAspectRatioDialog(
    currentRatio: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val options = listOf(
        "auto" to "Automática (Seguir primeira mídia)",
        "9:16" to "9:16 (Reels, TikTok, Shorts)",
        "16:9" to "16:9 (YouTube, Widescreen)",
        "1:1" to "1:1 (Feed Quadrado)"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MeCardColor,
        titleContentColor = Color.White,
        title = { Text("Proporção Padrão", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { (key, label) ->
                    val selected = key == currentRatio
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MeCyan.copy(alpha = 0.16f) else Color(0xFF1A1D27),
                        border = BorderStroke(1.dp, if (selected) MeCyan else MeBorderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelect(key)
                                onDismiss()
                            }
                    ) {
                        Text(
                            text = label,
                            color = if (selected) MeCyan else Color.White,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar", color = MeMutedText)
            }
        }
    )
}
