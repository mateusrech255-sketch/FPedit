package br.com.fpagency.fpedit.feature.me

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.fpagency.fpedit.feature.legal.LegalSection

@Composable
fun MeScreen(
    onCreateNewProject: () -> Unit,
    onOpenDraftsTab: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenLegalSection: (LegalSection) -> Unit = {},
    viewModel: MeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = uiState.preferences

    LaunchedEffect(Unit) {
        viewModel.refreshCacheSize()
    }

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (!msg.isNullOrBlank()) {
            onShowMessage(msg)
            viewModel.clearFeedbackMessage()
        }
    }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.updateAvatarUri(uri.toString())
        }
    }

    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showExportQualityDialog by remember { mutableStateOf(false) }
    var showAspectRatioDialog by remember { mutableStateOf(false) }
    var showClearCacheDialog by remember { mutableStateOf(false) }
    var showResetDefaultsDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    val authProfile = uiState.authProfile
    val effectiveDisplayName = authProfile?.displayName ?: prefs.displayName
    val effectiveAvatarUri = authProfile?.effectivePhotoUrl ?: prefs.avatarUri
    val effectiveEmail = authProfile?.email
    val effectiveRoleBadge = authProfile?.role ?: if (authProfile != null) "Recrutador" else null

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            containerColor = Color(0xFF14161D),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFB3B8C8),
            title = { Text("Sair da conta", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Você será desconectado da sua conta FP Agency. Seus projetos locais permanecerão salvos neste aparelho."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutDialog = false
                        viewModel.signOut()
                    }
                ) {
                    Text("Sair", color = Color(0xFFFF6B6B), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Cancelar", color = Color(0xFF949BB0))
                }
            }
        )
    }

    if (showEditProfileDialog) {
        EditProfileDialog(
            currentName = effectiveDisplayName,
            currentHandle = prefs.handle,
            currentBio = prefs.bio,
            hasAvatar = !prefs.avatarUri.isNullOrBlank(),
            onDismiss = { showEditProfileDialog = false },
            onRemoveAvatar = { viewModel.updateAvatarUri(null) },
            onSave = { name, handle, bio ->
                viewModel.updateProfile(name, handle, bio)
            }
        )
    }

    if (showExportQualityDialog) {
        DefaultExportQualityDialog(
            initialResolution = prefs.defaultResolution,
            initialFrameRate = prefs.defaultFrameRate,
            initialCodec = prefs.defaultCodec,
            initialBitrateMbps = prefs.defaultBitrateMbps,
            onDismiss = { showExportQualityDialog = false },
            onSave = { res, fps, codec, bitrate ->
                viewModel.updateDefaultExportQuality(res, fps, codec, bitrate)
            }
        )
    }

    if (showAspectRatioDialog) {
        DefaultAspectRatioDialog(
            currentRatio = prefs.defaultAspectRatio,
            onDismiss = { showAspectRatioDialog = false },
            onSelect = { ratio -> viewModel.updateDefaultAspectRatio(ratio) }
        )
    }

    if (showClearCacheDialog) {
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            containerColor = Color(0xFF14161D),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFB3B8C8),
            title = { Text("Limpar Cache", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Isso removerá miniaturas em memória e arquivos temporários (${uiState.cacheSizeFormatted}). Seus projetos salvos não serão afetados."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearCacheDialog = false
                        viewModel.clearCache()
                    }
                ) {
                    Text("Limpar", color = Color(0xFF00D8F5), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheDialog = false }) {
                    Text("Cancelar", color = Color(0xFF949BB0))
                }
            }
        )
    }

    if (showResetDefaultsDialog) {
        AlertDialog(
            onDismissRequest = { showResetDefaultsDialog = false },
            containerColor = Color(0xFF14161D),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFB3B8C8),
            title = { Text("Restaurar Padrões", fontWeight = FontWeight.Bold) },
            text = {
                Text("Deseja restaurar a qualidade de exportação (1080P 30fps) e as preferências do editor para os valores originais?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDefaultsDialog = false
                        viewModel.resetDefaults()
                    }
                ) {
                    Text("Restaurar", color = Color(0xFF00D8F5), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDefaultsDialog = false }) {
                    Text("Cancelar", color = Color(0xFF949BB0))
                }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = Color(0xFF14161D),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFB3B8C8),
            title = { Text("Sobre o FPEdit", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Versão ${uiState.appVersion}", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Motor de vídeo: AndroidX Media3 Transformer (HW)", fontSize = 13.sp)
                    Text("Efeitos ao vivo: AGSL RuntimeShader & ColorMatrix", fontSize = 13.sp)
                    Text("IA & Visão: ML Kit On-Device + FastConformer Neural Offline", fontSize = 13.sp)
                    if (uiState.hardwareSummary.isNotBlank()) {
                        Text(
                            text = uiState.hardwareSummary,
                            fontSize = 12.sp,
                            color = Color(0xFF00D8F5),
                            lineHeight = 17.sp
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("OK", color = Color(0xFF00D8F5), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAboutDialog = false
                        onOpenLegalSection(LegalSection.PRIVACY_POLICY)
                    }
                ) {
                    Text("Termos e Privacidade", color = Color(0xFF949BB0))
                }
            }
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        MeTopBar(
            onSettingsActionClick = { showExportQualityDialog = true }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            MeProfileHeader(
            displayName = effectiveDisplayName,
            handle = prefs.handle,
            bio = prefs.bio,
            avatarUri = effectiveAvatarUri,
            email = effectiveEmail,
            roleBadge = effectiveRoleBadge,
            onAvatarClick = {
                avatarPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onEditProfileClick = { showEditProfileDialog = true }
        )

        Spacer(modifier = Modifier.height(14.dp))

        val qualityShort = "${prefs.defaultResolution.uppercase()} · ${prefs.defaultFrameRate}fps"
        MeStatsBar(
            projectsCount = uiState.projectsCount,
            totalDurationFormatted = uiState.totalDurationFormatted,
            defaultQualityLabel = qualityShort,
            onProjectsClick = onOpenDraftsTab,
            onQualityClick = { showExportQualityDialog = true }
        )

        Spacer(modifier = Modifier.height(16.dp))

        MeStudioBannerCard(
            onNewProjectClick = onCreateNewProject,
            onOpenProjectsClick = onOpenDraftsTab
        )

        Spacer(modifier = Modifier.height(20.dp))

        val aspectLabel = when (prefs.defaultAspectRatio) {
            "auto" -> "Automática"
            else -> prefs.defaultAspectRatio
        }
        val codecLabel = if (prefs.defaultCodec.equals("hevc", ignoreCase = true)) "H.265" else "H.264"
        MeSettingsGroup(title = "Padrões de Novos Projetos") {
            MeNavigationSettingRow(
                icon = Icons.Rounded.HighQuality,
                title = "Exportação Padrão",
                valueText = "${prefs.defaultResolution.uppercase()} · ${prefs.defaultFrameRate}fps · $codecLabel",
                onClick = { showExportQualityDialog = true }
            )
            MeNavigationSettingRow(
                icon = Icons.Rounded.AspectRatio,
                title = "Proporção Padrão",
                valueText = aspectLabel,
                onClick = { showAspectRatioDialog = true },
                showDivider = false
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        MeSettingsGroup(title = "Preferências do Editor") {
            MeSwitchSettingRow(
                icon = Icons.Rounded.Save,
                title = "Salvar Rascunho Automaticamente",
                subtitle = "Mantém alterações sincronizadas localmente",
                checked = prefs.autoSaveDraft,
                onCheckedChange = { viewModel.setAutoSaveDraft(it) }
            )
            MeSwitchSettingRow(
                icon = Icons.Rounded.GridOn,
                title = "Guias de Alinhamento (Snap)",
                subtitle = "Alinhar textos e camadas ao centro do vídeo",
                checked = prefs.snapGuidesEnabled,
                onCheckedChange = { viewModel.setSnapGuidesEnabled(it) }
            )
            MeSwitchSettingRow(
                icon = Icons.Rounded.AutoFixHigh,
                title = "Preview em Alta Qualidade",
                subtitle = "Renderizar filtros e ajustes em tempo real",
                checked = prefs.highQualityPreview,
                onCheckedChange = { viewModel.setHighQualityPreview(it) },
                showDivider = false
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        MeSettingsGroup(title = "Armazenamento e Sistema") {
            MeNavigationSettingRow(
                icon = Icons.Rounded.CleaningServices,
                title = "Limpar Cache de Mídia",
                valueText = if (uiState.isClearingCache) "Limpando..." else uiState.cacheSizeFormatted,
                onClick = {
                    if (!uiState.isClearingCache) showClearCacheDialog = true
                }
            )
            MeNavigationSettingRow(
                icon = Icons.Rounded.RestartAlt,
                title = "Restaurar Configurações Padrão",
                valueText = "",
                iconTint = Color(0xFFFFB74D),
                onClick = { showResetDefaultsDialog = true }
            )
            MeNavigationSettingRow(
                icon = Icons.Rounded.Info,
                title = "Sobre o FPEdit",
                valueText = "v${uiState.appVersion}",
                iconTint = Color(0xFF9EA3B4),
                onClick = { showAboutDialog = true },
                showDivider = false
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        MeSettingsGroup(title = "Jurídico e Privacidade") {
            MeNavigationSettingRow(
                icon = Icons.Rounded.VerifiedUser,
                title = "Política de Privacidade",
                valueText = "LGPD",
                onClick = { onOpenLegalSection(LegalSection.PRIVACY_POLICY) }
            )
            MeNavigationSettingRow(
                icon = Icons.Rounded.Description,
                title = "Termos de Serviço",
                valueText = "",
                onClick = { onOpenLegalSection(LegalSection.TERMS_OF_SERVICE) }
            )
            MeNavigationSettingRow(
                icon = Icons.Rounded.Gavel,
                title = "Aviso Legal",
                valueText = "",
                iconTint = Color(0xFFFFB74D),
                onClick = { onOpenLegalSection(LegalSection.LEGAL_NOTICE) },
                showDivider = false
            )
        }

        if (authProfile != null) {
            Spacer(modifier = Modifier.height(16.dp))

            MeSettingsGroup(title = "Conta FP Agency") {
                MeNavigationSettingRow(
                    icon = Icons.Rounded.VerifiedUser,
                    title = "Sessão Conectada",
                    subtitle = authProfile.email ?: authProfile.displayName,
                    valueText = "",
                    statusBadgeText = "Ativa",
                    iconTint = Color(0xFF00D8F5),
                    onClick = {
                        val details = if (!authProfile.email.isNullOrBlank() &&
                            !authProfile.email.equals(authProfile.displayName, ignoreCase = true)
                        ) {
                            "${authProfile.displayName} (${authProfile.email})"
                        } else {
                            authProfile.displayName
                        }
                        onShowMessage("Conectado como $details")
                    }
                )
                MeNavigationSettingRow(
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    title = "Sair da conta (Sign Out)",
                    valueText = "",
                    iconTint = Color(0xFFFF6B6B),
                    onClick = { showSignOutDialog = true },
                    showDivider = false
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
