package br.com.fpagency.fpedit.feature.ai

import android.net.Uri
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import java.io.File

private val DialogBg = Color(0xFF14161D)
private val DialogBorder = Color(0xFF232634)
private val BrandCyan = Color(0xFF00D8F5)
private val BrandCyanInk = Color(0xFF061318)
private val MutedText = Color(0xFF949BB0)

private val ImageAspectRatioOptions = listOf(
    "16:9" to "16:9",
    "9:16" to "9:16",
    "1:1" to "1:1",
    "4:3" to "4:3",
    "3:4" to "3:4"
)

private val VideoAspectRatioOptions = listOf(
    "16:9" to "16:9 · Horizontal",
    "9:16" to "9:16 · Vertical"
)

@Composable
fun ImageGenerationDialog(
    prompt: String,
    onPromptChange: (String) -> Unit,
    selectedAspectRatio: String,
    onSelectAspectRatio: (String) -> Unit,
    imageUri: String?,
    onPickImageClick: () -> Unit,
    onClearImageClick: () -> Unit,
    onGenerate: (String) -> Unit,
    onExtend: (String) -> Unit,
    canExtend: Boolean,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
    generatedImagePath: String?,
    errorMessage: String? = null,
    onUpgradeClick: (() -> Unit)? = null
) {
    var localPrompt by remember { mutableStateOf(prompt) }
    val canGenerate = localPrompt.isNotBlank() || !imageUri.isNullOrBlank()
    val generateLabel = if (!imageUri.isNullOrBlank() && localPrompt.isBlank()) {
        "Estender Foto ($selectedAspectRatio)"
    } else {
        "Gerar Imagem ($selectedAspectRatio)"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.75f))
            .statusBarsPadding()
            .imePadding()
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .clip(RoundedCornerShape(24.dp))
                .background(DialogBg)
                .border(1.dp, DialogBorder, RoundedCornerShape(24.dp))
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null
                ) { /* Consome cliques dentro do card para nao propagar ao background */ }
                .padding(24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(BrandCyan.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Rounded.Image, contentDescription = null, tint = BrandCyan, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text(
                            text = "Gerar Imagens (Nano Banana)",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Custo: 2 créditos IA por geração",
                            color = BrandCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF232634))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Fechar",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            OutlinedTextField(
                value = localPrompt,
                onValueChange = {
                    localPrompt = it
                    onPromptChange(it)
                },
                placeholder = { Text("Descreva a imagem ou como deseja estender a foto...", color = MutedText) },
                modifier = Modifier.fillMaxWidth().height(110.dp),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BrandCyan,
                    unfocusedBorderColor = DialogBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = Color(0xFF0A0B0E),
                    unfocusedContainerColor = Color(0xFF0A0B0E)
                )
            )

            Spacer(modifier = Modifier.height(14.dp))

            AspectRatioSelectorRow(
                title = "Formato da imagem",
                options = ImageAspectRatioOptions,
                selectedRatio = selectedAspectRatio,
                onSelect = onSelectAspectRatio
            )

            Spacer(modifier = Modifier.height(14.dp))

            ReferencePhotoSelectorRow(
                imageUri = imageUri,
                emptyLabel = "Usar / estender foto da galeria (opcional)",
                selectedLabel = "Foto base selecionada (trocar)",
                onPickClick = onPickImageClick,
                onClearClick = onClearImageClick
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    color = Color(0xFFFF5252),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                if (onUpgradeClick != null) {
                    OutlinedButton(
                        onClick = onUpgradeClick,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BrandCyan.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = BrandCyan.copy(alpha = 0.12f),
                            contentColor = BrandCyan
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Text(
                            text = "Ver Planos e Recarregar Créditos",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Surface(
                onClick = { onGenerate(localPrompt) },
                enabled = canGenerate,
                shape = RoundedCornerShape(12.dp),
                color = if (canGenerate) BrandCyan else BrandCyan.copy(alpha = 0.3f),
                contentColor = BrandCyanInk,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(generateLabel, fontWeight = FontWeight.Bold)
                }
            }

            if (!generatedImagePath.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(20.dp))
                Text("Resultado:", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black)
                        .border(1.dp, DialogBorder, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = File(generatedImagePath),
                        contentDescription = "Imagem Gerada",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (canExtend) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { onExtend(localPrompt) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = BrandCyan.copy(alpha = 0.10f),
                            contentColor = BrandCyan
                        ),
                        border = BorderStroke(1.dp, BrandCyan.copy(alpha = 0.5f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AspectRatio,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Estender foto para $selectedAspectRatio",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MediaActionButton(
                        icon = Icons.Rounded.Download,
                        label = "Baixar",
                        onClick = onDownload,
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                    MediaActionButton(
                        icon = Icons.Rounded.Share,
                        label = "Compartilhar",
                        onClick = onShare,
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                    MediaActionButton(
                        icon = Icons.Rounded.Edit,
                        label = "Editar",
                        onClick = onEdit,
                        isPrimary = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun VideoGenerationDialog(
    prompt: String,
    onPromptChange: (String) -> Unit,
    selectedAspectRatio: String,
    onSelectAspectRatio: (String) -> Unit,
    imageUri: String?,
    onPickImageClick: () -> Unit,
    onClearImageClick: () -> Unit,
    onGenerate: (String) -> Unit,
    onExtend: (String) -> Unit,
    canExtend: Boolean,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
    generatedVideoPath: String?,
    errorMessage: String? = null,
    onUpgradeClick: (() -> Unit)? = null
) {
    var localPrompt by remember { mutableStateOf(prompt) }
    val canGenerate = localPrompt.isNotBlank() || !imageUri.isNullOrBlank()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.75f))
            .statusBarsPadding()
            .imePadding()
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .clip(RoundedCornerShape(24.dp))
                .background(DialogBg)
                .border(1.dp, DialogBorder, RoundedCornerShape(24.dp))
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null
                ) { /* Consome cliques dentro do card para nao propagar ao background */ }
                .padding(24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF10B981).copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Rounded.Movie, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text(
                            text = "Gerar / Animar Vídeo (Omni)",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Custo: 12–24 créditos IA (720p HD)",
                            color = Color(0xFF10B981),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF232634))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Fechar",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            OutlinedTextField(
                value = localPrompt,
                onValueChange = {
                    localPrompt = it
                    onPromptChange(it)
                },
                placeholder = { Text("Descreva a cena ou o que acontece na continuação...", color = MutedText) },
                modifier = Modifier.fillMaxWidth().height(110.dp),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BrandCyan,
                    unfocusedBorderColor = DialogBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = Color(0xFF0A0B0E),
                    unfocusedContainerColor = Color(0xFF0A0B0E)
                )
            )

            Spacer(modifier = Modifier.height(14.dp))

            AspectRatioSelectorRow(
                title = "Formato do vídeo",
                options = VideoAspectRatioOptions,
                selectedRatio = selectedAspectRatio,
                onSelect = onSelectAspectRatio
            )

            Spacer(modifier = Modifier.height(14.dp))

            ReferencePhotoSelectorRow(
                imageUri = imageUri,
                emptyLabel = "Usar uma foto como base (opcional)",
                selectedLabel = "Foto base selecionada (trocar)",
                onPickClick = onPickImageClick,
                onClearClick = onClearImageClick
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    color = Color(0xFFFF5252),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                if (onUpgradeClick != null) {
                    OutlinedButton(
                        onClick = onUpgradeClick,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BrandCyan.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = BrandCyan.copy(alpha = 0.12f),
                            contentColor = BrandCyan
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Text(
                            text = "Ver Planos e Recarregar Créditos",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Surface(
                onClick = { onGenerate(localPrompt) },
                enabled = canGenerate,
                shape = RoundedCornerShape(12.dp),
                color = if (canGenerate) BrandCyan else BrandCyan.copy(alpha = 0.3f),
                contentColor = BrandCyanInk,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("Gerar Vídeo ($selectedAspectRatio)", fontWeight = FontWeight.Bold)
                }
            }

            if (!generatedVideoPath.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(20.dp))
                Text("Resultado:", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black)
                        .border(1.dp, DialogBorder, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    VideoPreviewPlayer(
                        videoPath = generatedVideoPath,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (canExtend) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { onExtend(localPrompt) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = BrandCyan.copy(alpha = 0.10f),
                            contentColor = BrandCyan
                        ),
                        border = BorderStroke(1.dp, BrandCyan.copy(alpha = 0.5f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Estender vídeo (+10s)",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MediaActionButton(
                        icon = Icons.Rounded.Download,
                        label = "Baixar",
                        onClick = onDownload,
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                    MediaActionButton(
                        icon = Icons.Rounded.Share,
                        label = "Compartilhar",
                        onClick = onShare,
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                    MediaActionButton(
                        icon = Icons.Rounded.Edit,
                        label = "Editar",
                        onClick = onEdit,
                        isPrimary = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AspectRatioSelectorRow(
    title: String,
    options: List<Pair<String, String>>,
    selectedRatio: String,
    onSelect: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = MutedText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (value, label) ->
                val isSelected = value == selectedRatio
                Surface(
                    onClick = { onSelect(value) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) BrandCyan.copy(alpha = 0.18f) else Color(0xFF0A0B0E),
                    contentColor = if (isSelected) BrandCyan else Color.White,
                    border = BorderStroke(1.dp, if (isSelected) BrandCyan else DialogBorder)
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReferencePhotoSelectorRow(
    imageUri: String?,
    emptyLabel: String,
    selectedLabel: String,
    onPickClick: () -> Unit,
    onClearClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = onPickClick,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            border = BorderStroke(1.dp, if (imageUri != null) BrandCyan else DialogBorder)
        ) {
            Icon(
                imageVector = Icons.Rounded.PhotoCamera,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (imageUri != null) selectedLabel else emptyLabel,
                fontSize = 13.sp,
                maxLines = 2
            )
        }

        if (imageUri != null) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF232634))
                    .clickable(onClick = onClearClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remover foto base",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun MediaActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    isPrimary: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isPrimary) BrandCyan else Color(0xFF1D202B),
        contentColor = if (isPrimary) BrandCyanInk else Color.White,
        border = if (isPrimary) null else BorderStroke(1.dp, DialogBorder),
        modifier = modifier.height(56.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VideoPreviewPlayer(
    videoPath: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val exoPlayer = remember(videoPath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(videoPath))))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                player = exoPlayer
                useController = true
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
        },
        update = { view ->
            view.player = exoPlayer
        },
        modifier = modifier
    )
}
