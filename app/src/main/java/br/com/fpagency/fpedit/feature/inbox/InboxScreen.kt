package br.com.fpagency.fpedit.feature.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.fpagency.fpedit.core.designsystem.theme.LocalMorphicEnabled
import br.com.fpagency.fpedit.core.morphic.components.MorphicBadge
import br.com.fpagency.fpedit.core.morphic.components.MorphicIconButton
import br.com.fpagency.fpedit.core.morphic.components.MorphicLoading
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterials
import br.com.fpagency.fpedit.core.morphic.theme.Morphic

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    modifier: Modifier = Modifier,
    onShowMessage: (String) -> Unit = {},
    viewModel: InboxViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is InboxEvent.ShowMessage -> onShowMessage(event.message)
            }
        }
    }

    uiState.selectedAviso?.let { selected ->
        AvisoDetailDialog(
            aviso = selected,
            onDismiss = viewModel::dismissDetail
        )
    }

    val morphicEnabled = LocalMorphicEnabled.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (morphicEnabled) Morphic.palette.canvas else Color(0xFF0A0B0E))
    ) {
        // Cabeçalho da aba Inbox
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF00E0FA), Color(0xFF0088FF))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Email,
                        contentDescription = null,
                        tint = Color(0xFF051319),
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column {
                    Text(
                        text = "Inbox",
                        color = if (morphicEnabled) Morphic.palette.onSurface else Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.3).sp
                    )
                    Text(
                        text = "Avisos e comunicados FP Agency",
                        color = if (morphicEnabled) Morphic.palette.onSurfaceMuted else Color(0xFFA2A9BC),
                        fontSize = 11.sp
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (uiState.unreadCount > 0) {
                    if (morphicEnabled) {
                        MorphicBadge(
                            count = uiState.unreadCount,
                            description = "${uiState.unreadCount} aviso(s) não lido(s)"
                        )
                        MorphicIconButton(
                            icon = Icons.Rounded.DoneAll,
                            contentDescription = "Marcar todos como lidos",
                            tint = Morphic.palette.accentOnSurface,
                            material = MorphicMaterials.Carbon,
                            onClick = viewModel::markAllAsRead,
                        )
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF00D8F5).copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "${uiState.unreadCount} não lido(s)",
                                color = Color(0xFF00D8F5),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        IconButton(
                            onClick = viewModel::markAllAsRead,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF151720))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DoneAll,
                                contentDescription = "Marcar todos como lidos",
                                tint = Color(0xFF00D8F5),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (morphicEnabled) {
                    MorphicIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Atualizar avisos",
                        enabled = !uiState.isRefreshing,
                        material = MorphicMaterials.Carbon,
                        onClick = viewModel::refresh,
                    )
                } else {
                    IconButton(
                        onClick = viewModel::refresh,
                        enabled = !uiState.isRefreshing,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF151720))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Atualizar avisos",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize()
        ) {
            when {
                uiState.isLoading && uiState.avisos.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (morphicEnabled) {
                            MorphicLoading(diameter = 36.dp)
                        } else {
                            CircularProgressIndicator(
                                color = Color(0xFF00D8F5),
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                }
                !uiState.errorMessage.isNullOrBlank() && uiState.avisos.isEmpty() -> {
                    ErrorInboxState(
                        errorMessage = uiState.errorMessage.orEmpty(),
                        onRetry = viewModel::refresh,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                uiState.avisos.isEmpty() -> {
                    EmptyInboxState(modifier = Modifier.fillMaxSize())
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = uiState.avisos,
                            key = { it.id }
                        ) { aviso ->
                            AvisoCard(
                                aviso = aviso,
                                onClick = { viewModel.selectAviso(aviso) }
                            )
                        }

                        item {
                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }
                }
            }
        }
    }
}
