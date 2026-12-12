package br.com.fpagency.fpedit.core.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest

/**
 * Avatar circular padronizado para o ecossistema FP Agency.
 * Carrega a foto de perfil de forma assíncrona com Coil (CircleShape + ContentScale.Crop)
 * e faz fallback para iniciais do usuário ou ícone padrão.
 */
@Composable
fun CircularUserAvatar(
    photoUrl: String?,
    displayName: String,
    size: Dp,
    modifier: Modifier = Modifier,
    initialsFontSize: TextUnit = 14.sp,
    borderWidth: Dp = 1.5.dp,
    borderColor: Color = Color(0xFF00D8F5).copy(alpha = 0.65f),
    onClick: (() -> Unit)? = null
) {
    val initials = remember(displayName) {
        displayName.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
    }

    var loadFailed by remember(photoUrl) { mutableStateOf(false) }
    val hasValidPhoto = !photoUrl.isNullOrBlank() && !loadFailed

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF00D8F5), Color(0xFF0077FF))
                )
            )
            .border(borderWidth, borderColor, CircleShape)
            .then(clickableModifier),
        contentAlignment = Alignment.Center
    ) {
        if (hasValidPhoto) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(photoUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = "Foto de perfil de $displayName",
                contentScale = ContentScale.Crop,
                onError = { loadFailed = true },
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else if (initials.isNotEmpty()) {
            Text(
                text = initials,
                color = Color(0xFF061318),
                fontSize = initialsFontSize,
                fontWeight = FontWeight.ExtraBold
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = "Avatar padrão",
                tint = Color(0xFF061318),
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}
