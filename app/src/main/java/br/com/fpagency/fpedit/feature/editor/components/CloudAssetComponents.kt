package br.com.fpagency.fpedit.feature.editor.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import br.com.fpagency.fpedit.domain.assets.CloudCreativeAsset

@Composable
fun CloudAssetStatusBadges(
    isDownloaded: Boolean,
    isDownloading: Boolean,
    isPro: Boolean,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        if (isPro) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF1F1630).copy(alpha = 0.92f),
                border = BorderStroke(0.6.dp, Color(0xFFC084FC).copy(alpha = 0.8f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
            ) {
                Text(
                    text = "PRO",
                    color = Color(0xFFE9D5FF),
                    fontSize = 7.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }

        if (isDownloading) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = CapCutCyan,
                    strokeWidth = 1.6.dp,
                    modifier = Modifier.size(11.dp)
                )
            }
        } else if (!isDownloaded) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudDownload,
                    contentDescription = "Baixar da nuvem",
                    tint = Color.White,
                    modifier = Modifier.size(10.dp)
                )
            }
        }
    }
}

@Composable
fun CloudCatalogSyncChip(
    isSyncing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = Color(0xFF13262F),
        border = BorderStroke(0.8.dp, CapCutCyan.copy(alpha = 0.45f)),
        modifier = modifier
            .clip(CircleShape)
            .clickable(enabled = !isSyncing, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isSyncing) {
                CircularProgressIndicator(
                    color = CapCutCyan,
                    strokeWidth = 1.5.dp,
                    modifier = Modifier.size(11.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.CloudSync,
                    contentDescription = "Sincronizar catálogo na nuvem",
                    tint = CapCutCyan,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = if (isSyncing) "Sinc..." else "Nuvem",
                color = CapCutCyan,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun buildAssetPreviewBrush(asset: CloudCreativeAsset): Brush {
    val parsed = asset.previewColors.mapNotNull { hex ->
        runCatching { parseComposeColor(hex) }.getOrNull()
    }
    return when {
        parsed.size >= 2 -> Brush.linearGradient(parsed)
        parsed.size == 1 -> Brush.linearGradient(listOf(parsed.first(), Color(0xFF12141E)))
        else -> Brush.linearGradient(
            listOf(parseComposeColor(asset.accentHex, CapCutCyan), Color(0xFF12141E))
        )
    }
}

@Composable
fun CapCutProAssetDialog(
    asset: CloudCreativeAsset,
    onUpgradeClick: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF14161E))
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(CapCutCyan.copy(alpha = 0.7f), Color(0xFF8B5CF6).copy(alpha = 0.7f))
                    ),
                    shape = RoundedCornerShape(22.dp)
                )
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(buildAssetPreviewBrush(asset))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Recurso Exclusivo PRO",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "\"${asset.name}\" faz parte da biblioteca criativa premium do FPedit na nuvem.",
                color = Color(0xFFB3B9CC),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF0D1E26),
                border = BorderStroke(0.7.dp, CapCutCyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    ProBulletRow(Icons.Rounded.CloudDone, "Libera todos os filtros, FX, transições, textos e stickers PRO")
                    ProBulletRow(Icons.Rounded.AutoAwesome, "Inclui créditos mensais de IA + Zero Anúncios")
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = onUpgradeClick,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CapCutCyan,
                    contentColor = Color(0xFF061318)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Text(
                    text = "Desbloquear com FPedit PRO",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Agora não",
                    color = Color(0xFF949BB0),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun ProBulletRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = CapCutCyan,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = text,
            color = Color(0xFFE2E6F2),
            fontSize = 11.5.sp,
            lineHeight = 15.sp
        )
    }
}
