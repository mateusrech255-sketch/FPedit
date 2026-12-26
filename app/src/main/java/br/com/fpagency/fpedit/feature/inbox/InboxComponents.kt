package br.com.fpagency.fpedit.feature.inbox

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import br.com.fpagency.fpedit.data.inbox.Aviso
import br.com.fpagency.fpedit.data.inbox.AvisoType

private val InboxCardBg = Color(0xFF13151D)
private val InboxCardBorder = Color(0xFF212430)
private val InboxDialogBg = Color(0xFF141620)
private val InboxCyan = Color(0xFF00D8F5)
private val InboxCyanInk = Color(0xFF051319)

fun getAvisoTypeColor(type: AvisoType): Color {
    return when (type) {
        AvisoType.INFO -> Color(0xFF3B82F6) // Azul
        AvisoType.NORMAL -> Color(0xFF22C55E) // Verde
        AvisoType.ALTA -> Color(0xFFEF4444) // Vermelho
        AvisoType.ATENCAO -> Color(0xFFF59E0B) // Âmbar
    }
}

fun getAvisoTypeLabel(type: AvisoType): String {
    return when (type) {
        AvisoType.INFO -> "Info"
        AvisoType.NORMAL -> "Normal"
        AvisoType.ALTA -> "Alta"
        AvisoType.ATENCAO -> "Atenção"
    }
}

@Composable
fun AvisoCard(
    aviso: Aviso,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val typeColor = remember(aviso.type) { getAvisoTypeColor(aviso.type) }
    val previewText = remember(aviso.body) { FPAgencyBodyParser.extractPreviewText(aviso.body) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (!aviso.isRead) Color(0xFF151924) else InboxCardBg)
            .border(
                width = 0.9.dp,
                color = if (!aviso.isRead) InboxCyan.copy(alpha = 0.42f) else InboxCardBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // Barra lateral colorida com altura exata do card conforme o type do aviso
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(typeColor)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 13.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = typeColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = getAvisoTypeLabel(aviso.type),
                                color = typeColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }

                        if (!aviso.isRead) {
                            Surface(
                                shape = CircleShape,
                                color = InboxCyan
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(InboxCyanInk)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Novo",
                                        color = InboxCyanInk,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }

                    if (aviso.date.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = "Data do aviso",
                                tint = Color(0xFF868CA0),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = aviso.date,
                                color = Color(0xFF868CA0),
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = aviso.title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = if (!aviso.isRead) FontWeight.ExtraBold else FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 20.sp
                )

                if (previewText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = previewText,
                        color = Color(0xFFA2A8BA),
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ParsedBodyView(
    body: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val nodes = remember(body) { FPAgencyBodyParser.parseBody(body) }
    val customTabUriHandler = remember(context) {
        object : UriHandler {
            override fun openUri(uri: String) {
                openUrlInBrowser(context, uri)
            }
        }
    }

    CompositionLocalProvider(LocalUriHandler provides customTabUriHandler) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            nodes.forEach { node ->
                when (node) {
                    is BodyNode.Heading -> {
                        val fontSize = when (node.level) {
                            1 -> 19.sp
                            2 -> 16.5.sp
                            else -> 15.sp
                        }
                        val annotatedHeading = remember(node.text) {
                            FPAgencyBodyParser.parseInlineText(node.text)
                        }
                        Text(
                            text = annotatedHeading,
                            color = Color.White,
                            fontSize = fontSize,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = (fontSize.value + 5f).sp,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                        )
                    }

                    is BodyNode.BlockQuote -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF181C26))
                                .border(
                                    width = 0.8.dp,
                                    color = Color(0xFF282D3E),
                                    shape = RoundedCornerShape(8.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .fillMaxHeight()
                                        .background(InboxCyan)
                                )
                                Text(
                                    text = node.annotatedText,
                                    color = Color(0xFFD6DCEB),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    fontSize = 13.5.sp,
                                    lineHeight = 20.sp
                                )
                            }
                        }
                    }

                    is BodyNode.Divider -> {
                        HorizontalDivider(
                            thickness = 0.8.dp,
                            color = Color(0xFF262A38),
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                    is BodyNode.CtaButtonNode -> {
                        Button(
                            onClick = { openUrlInBrowser(context, node.url) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent
                            ),
                            contentPadding = PaddingValues(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF00E0FA), Color(0xFF0088FF))
                                    )
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 16.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = node.label,
                                    color = InboxCyanInk,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    tint = InboxCyanInk,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    is BodyNode.TextBlock -> {
                        Text(
                            text = node.annotatedText,
                            color = Color(0xFFD4D8E8),
                            fontSize = 14.sp,
                            lineHeight = 21.sp
                        )
                    }

                    is BodyNode.TagBadgeNode -> {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            node.tags.forEach { tag ->
                                Surface(
                                    shape = CircleShape,
                                    color = InboxCyan.copy(alpha = 0.16f),
                                    border = BorderStroke(0.8.dp, InboxCyan.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = tag,
                                        color = InboxCyan,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun openUrlInBrowser(context: Context, url: String) {
    val cleanUrl = url.trim()
    if (cleanUrl.isBlank()) return
    val parsedUri = runCatching {
        if (!cleanUrl.startsWith("http://", ignoreCase = true) &&
            !cleanUrl.startsWith("https://", ignoreCase = true)
        ) {
            Uri.parse("https://$cleanUrl")
        } else {
            Uri.parse(cleanUrl)
        }
    }.getOrNull() ?: return

    val activityContext = context.findActivityContext()
    val openedInCustomTab = runCatching {
        val colorScheme = CustomTabColorSchemeParams.Builder()
            .setToolbarColor(AndroidColor.parseColor("#0A0B0E"))
            .setNavigationBarColor(AndroidColor.parseColor("#0A0B0E"))
            .build()

        val customTabsIntent = CustomTabsIntent.Builder()
            .setDefaultColorSchemeParams(colorScheme)
            .setShowTitle(true)
            .build()

        customTabsIntent.launchUrl(activityContext, parsedUri)
        true
    }.getOrDefault(false)

    if (!openedInCustomTab) {
        runCatching {
            val fallbackIntent = Intent(Intent.ACTION_VIEW, parsedUri).apply {
                if (activityContext !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            activityContext.startActivity(fallbackIntent)
        }.onFailure {
            Toast.makeText(context, "Não foi possível abrir o link", Toast.LENGTH_SHORT).show()
        }
    }
}

private tailrec fun Context.findActivityContext(): Context {
    return when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivityContext()
        else -> this
    }
}

@Composable
fun AvisoDetailDialog(
    aviso: Aviso,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val typeColor = remember(aviso.type) { getAvisoTypeColor(aviso.type) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = InboxDialogBg),
            border = BorderStroke(1.dp, Color(0xFF25293A)),
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Faixa superior na cor do tipo do aviso
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(typeColor)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = typeColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = getAvisoTypeLabel(aviso.type),
                                    color = typeColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }

                            if (aviso.date.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = Color(0xFF8D93A8),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = aviso.date,
                                        color = Color(0xFF8D93A8),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF202332))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Fechar",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = aviso.title,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 24.sp
                    )

                    HorizontalDivider(
                        thickness = 0.8.dp,
                        color = Color(0xFF252838),
                        modifier = Modifier.padding(vertical = 12.dp)
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        ParsedBodyView(body = aviso.body)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = "Fechar",
                                color = InboxCyan,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyInboxState(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(InboxCardBg)
                .border(0.8.dp, InboxCardBorder, RoundedCornerShape(18.dp))
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1A1D28)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Inbox,
                    contentDescription = null,
                    tint = InboxCyan,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Nenhum aviso no momento",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Quando houver novidades ou comunicados da FP Agency para o FPedit, eles aparecerão aqui.",
                color = Color(0xFF8F94A6),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
fun ErrorInboxState(
    errorMessage: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(InboxCardBg)
                .border(0.8.dp, InboxCardBorder, RoundedCornerShape(18.dp))
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFFB74D).copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = Color(0xFFFFB74D),
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Não foi possível carregar os avisos",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = errorMessage,
                color = Color(0xFFA8AEC0),
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(
                    containerColor = InboxCyan,
                    contentColor = InboxCyanInk
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("Tentar novamente", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
