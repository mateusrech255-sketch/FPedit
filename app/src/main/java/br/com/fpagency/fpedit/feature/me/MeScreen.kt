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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Vibration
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
import br.com.fpagency.fpedit.core.morphic.components.MorphicButton
import br.com.fpagency.fpedit.core.morphic.components.MorphicButtonVariant
import br.com.fpagency.fpedit.core.morphic.components.MorphicDialog
import br.com.fpagency.fpedit.core.morphic.components.MorphicRadioButton
import br.com.fpagency.fpedit.core.morphic.diagnostics.rememberMorphicDiagnosticSnapshot
import br.com.fpagency.fpedit.core.morphic.theme.Morphic
import br.com.fpagency.fpedit.data.preferences.hasActivePaidPlan
import br.com.fpagency.fpedit.data.preferences.toMorphicUserPreferences
import br.com.fpagency.fpedit.data.subscription.formatPlanDisplayName
import br.com.fpagency.fpedit.feature.legal.LegalSection
import java.util.Locale

@Composable
fun MeScreen(
    onCreateNewProject: () -> Unit,
    onOpenDraftsTab: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenLegalSection: (LegalSection) -> Unit = {},
    onOpenSubscription: () -> Unit = {},
    viewModel: MeViewModel = hiltViewModel(),
    cloudStorageViewModel: CloudAssetsStorageViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val cloudStorageState by cloudStorageViewModel.uiState.collectAsStateWithLifecycle()
    val prefs = uiState.preferences

    LaunchedEffect(Unit) {
        viewModel.refreshCacheSize()
        cloudStorageViewModel.refresh()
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
    var showMorphicThemeDialog by remember { mutableStateOf(false) }
    var showMorphicQualityDialog by remember { mutableStateOf(false) }
    var showClearCloudAssetsDialog by remember { mutableStateOf(false) }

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

    if (showClearCloudAssetsDialog) {
        AlertDialog(
            onDismissRequest = { showClearCloudAssetsDialog = false },
            containerColor = Color(0xFF14161D),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFB3B8C8),
            title = { Text("Limpar Pacotes da Nuvem", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Isso removerá ${cloudStorageState.downloadedCount} pacote(s) baixado(s) (${cloudStorageState.sizeFormatted}) entre filtros, efeitos, transições, stickers e estilos de texto. Você poderá baixá-los novamente no Editor quando quiser."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearCloudAssetsDialog = false
                        cloudStorageViewModel.clearDownloadedAssets {
                            onShowMessage("Pacotes criativos da nuvem removidos.")
                        }
                    }
                ) {
                    Text("Limpar", color = Color(0xFF00D8F5), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCloudAssetsDialog = false }) {
                    Text("Cancelar", color = Color(0xFF949BB0))
                }
            }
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
                    Text("Design System: FP Morphic — Adaptive Digital Matter", fontSize = 13.sp, color = Color(0xFF00D8F5))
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

    if (showMorphicThemeDialog) {
        val themeOptions = listOf(
            "dark" to "Dark Studio",
            "amoled" to "AMOLED Puro",
            "light" to "Light Editorial",
            "high_contrast" to "Alto Contraste (WCAG)",
            "adaptive" to "Adaptativo do Sistema",
        )
        MorphicDialog(
            onDismissRequest = { showMorphicThemeDialog = false },
            title = "Identidade & Modo Visual",
            actions = {
                MorphicButton(
                    text = "Fechar",
                    variant = MorphicButtonVariant.Tonal,
                    onClick = { showMorphicThemeDialog = false },
                )
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                themeOptions.forEach { (key, label) ->
                    MorphicRadioButton(
                        selected = prefs.morphicThemeMode == key,
                        label = label,
                        onClick = {
                            viewModel.setMorphicThemeMode(key)
                            showMorphicThemeDialog = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showMorphicQualityDialog) {
        val qualityOptions = listOf(
            "auto" to "Morphic Auto (Recomendado)",
            "essential" to "Morphic Essential",
            "balanced" to "Morphic Balanced",
            "advanced" to "Morphic Advanced",
            "ultra" to "Morphic Ultra",
        )
        val diag = rememberMorphicDiagnosticSnapshot(prefs.toMorphicUserPreferences().qualityMode)
        MorphicDialog(
            onDismissRequest = { showMorphicQualityDialog = false },
            title = "Motor Adaptativo de Desempenho",
            actions = {
                MorphicButton(
                    text = "Fechar",
                    variant = MorphicButtonVariant.Tonal,
                    onClick = { showMorphicQualityDialog = false },
                )
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Ativo: ${diag.activeQuality.displayName} · Base: ${diag.baselineQuality.displayName}\n" +
                        "AGSL: ${if (diag.agslActive) "Ativo" else if (diag.agslSupported) "Disponível" else "Fallback"} · " +
                        "${diag.maxRefreshHz.toInt()} Hz (${String.format(Locale.ROOT, "%.1f", diag.targetFrameBudgetMs)} ms/quadro)",
                    color = Morphic.palette.accentOnSurface,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )
                Spacer(modifier = Modifier.height(6.dp))
                qualityOptions.forEach { (key, label) ->
                    MorphicRadioButton(
                        selected = prefs.morphicQualityMode == key,
                        label = label,
                        onClick = {
                            viewModel.setMorphicQualityMode(key)
                            showMorphicQualityDialog = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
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

        MeSubscriptionCard(
            planDisplayName = formatPlanDisplayName(prefs.subscriptionPlan),
            creditsBalance = prefs.creditsBalance,
            isPaidPlan = prefs.hasActivePaidPlan(),
            isAdmin = prefs.isSubscriptionAdmin || prefs.subscriptionPlan.equals("admin", ignoreCase = true),
            onClick = onOpenSubscription
        )

        Spacer(modifier = Modifier.height(14.dp))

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

        val morphicThemeLabel = when (prefs.morphicThemeMode) {
            "amoled" -> "AMOLED"
            "light" -> "Light"
            "high_contrast" -> "Alto Contraste"
            "adaptive" -> "Adaptativo"
            else -> "Dark Studio"
        }
        val morphicQualityLabel = when (prefs.morphicQualityMode) {
            "essential" -> "Essential"
            "balanced" -> "Balanced"
            "advanced" -> "Advanced"
            "ultra" -> "Ultra"
            else -> "Auto"
        }
        MeSettingsGroup(title = "FP Morphic Design System") {
            MeSwitchSettingRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "Interface FP Morphic",
                subtitle = "Adaptive Digital Matter em todo o app",
                checked = prefs.morphicEnabled,
                onCheckedChange = { viewModel.setMorphicEnabled(it) }
            )
            MeNavigationSettingRow(
                icon = Icons.Rounded.Palette,
                title = "Identidade & Modo Visual",
                valueText = morphicThemeLabel,
                onClick = { showMorphicThemeDialog = true }
            )
            MeNavigationSettingRow(
                icon = Icons.Rounded.Speed,
                title = "Motor Adaptativo de Desempenho",
                valueText = morphicQualityLabel,
                onClick = { showMorphicQualityDialog = true }
            )
            MeSwitchSettingRow(
                icon = Icons.Rounded.Vibration,
                title = "Resposta Háptica Tátil",
                subtitle = "Feedback físico sutil em gestos e seleções",
                checked = prefs.morphicHapticsEnabled,
                onCheckedChange = { viewModel.setMorphicHapticsEnabled(it) }
            )
            MeSwitchSettingRow(
                icon = Icons.Rounded.SlowMotionVideo,
                title = "Reduzir Movimento",
                subtitle = "Desativa elasticidade e animações contínuas",
                checked = prefs.morphicReduceMotion,
                onCheckedChange = { viewModel.setMorphicReduceMotion(it) },
                showDivider = false
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        MeSettingsGroup(title = "Armazenamento e Sistema") {
            MeNavigationSettingRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "Pacotes Criativos da Nuvem",
                valueText = if (cloudStorageState.isClearing) {
                    "Limpando..."
                } else {
                    "${cloudStorageState.downloadedCount} baixados · ${cloudStorageState.sizeFormatted}"
                },
                onClick = {
                    if (!cloudStorageState.isClearing && cloudStorageState.downloadedCount > 0) {
                        showClearCloudAssetsDialog = true
                    } else if (cloudStorageState.downloadedCount == 0) {
                        onShowMessage("Nenhum pacote criativo baixado no momento.")
                    }
                }
            )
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
