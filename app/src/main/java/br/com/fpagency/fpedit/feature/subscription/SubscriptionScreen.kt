package br.com.fpagency.fpedit.feature.subscription

import android.content.Context
import android.content.Intent
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.graphics.toColorInt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.fpagency.fpedit.core.designsystem.theme.FPeditTheme
import br.com.fpagency.fpedit.core.designsystem.theme.LocalMorphicEnabled
import br.com.fpagency.fpedit.core.morphic.components.MorphicSnackbarHost
import br.com.fpagency.fpedit.core.morphic.context.MorphicContentType
import br.com.fpagency.fpedit.core.morphic.context.MorphicEditingState
import br.com.fpagency.fpedit.core.morphic.context.MorphicScreenKind
import br.com.fpagency.fpedit.core.morphic.context.ProvideMorphicContext
import br.com.fpagency.fpedit.core.morphic.theme.Morphic
import br.com.fpagency.fpedit.data.subscription.BillingCycle
import br.com.fpagency.fpedit.data.subscription.CreditPackCatalogItem
import br.com.fpagency.fpedit.data.subscription.DefaultSubscriptionCatalog
import br.com.fpagency.fpedit.feature.legal.LegalSection

@Composable
fun SubscriptionScreen(
    onNavigateBack: () -> Unit,
    onOpenLegalSection: (LegalSection) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SubscriptionViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentPendingOrder by rememberUpdatedState(uiState.pendingOrderNsu)

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && !currentPendingOrder.isNullOrBlank()) {
                viewModel.verifyPendingOrder(userInitiated = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SubscriptionEvent.OpenCheckoutUrl -> {
                    openExternalSecureTab(
                        context = context,
                        urlString = event.url,
                        onError = { msg ->
                            viewModel.refreshStatus()
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(msg)
                            }
                        }
                    )
                }
                is SubscriptionEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    SubscriptionScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onBackClick = onNavigateBack,
        onRefreshClick = viewModel::refreshStatus,
        onSelectCycle = viewModel::selectBillingCycle,
        onSelectPlan = { planId ->
            viewModel.startCheckout(itemId = planId, isCreditPack = false)
        },
        onBuyPack = { pack: CreditPackCatalogItem ->
            viewModel.startCheckout(itemId = pack.id, isCreditPack = true)
        },
        onVerifyPendingOrder = { viewModel.verifyPendingOrder(userInitiated = true) },
        onReopenPendingCheckout = viewModel::reopenPendingCheckout,
        onCancelPendingOrder = viewModel::clearPendingOrder,
        onDismissActivatedBanner = viewModel::dismissActivatedBanner,
        onDismissError = viewModel::clearErrorMessage,
        onOpenReceiptUrl = { receiptUrl ->
            openExternalSecureTab(context = context, urlString = receiptUrl)
        },
        onOpenLegalSection = onOpenLegalSection,
        modifier = modifier
    )
}

@Composable
fun SubscriptionScreenContent(
    uiState: SubscriptionUiState,
    snackbarHostState: SnackbarHostState,
    onBackClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onSelectCycle: (BillingCycle) -> Unit,
    onSelectPlan: (String) -> Unit,
    onBuyPack: (CreditPackCatalogItem) -> Unit,
    onVerifyPendingOrder: () -> Unit,
    onReopenPendingCheckout: () -> Unit,
    onCancelPendingOrder: () -> Unit,
    onDismissActivatedBanner: () -> Unit,
    onDismissError: () -> Unit,
    onOpenReceiptUrl: (String) -> Unit,
    onOpenLegalSection: (LegalSection) -> Unit,
    modifier: Modifier = Modifier
) {
    val morphicEnabled = LocalMorphicEnabled.current
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    ProvideMorphicContext(
        screen = MorphicScreenKind.Subscription,
        editingState = MorphicEditingState.Browsing,
        contentType = MorphicContentType.General
    ) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = if (morphicEnabled) Morphic.palette.canvas else SubBg,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                if (morphicEnabled) {
                    MorphicSnackbarHost(snackbarHostState)
                } else {
                    SnackbarHost(snackbarHostState)
                }
            },
            topBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                        ),
                    contentAlignment = Alignment.TopCenter
                ) {
                    SubscriptionTopBar(
                        isLoading = uiState.isLoading,
                        onBackClick = onBackClick,
                        onRefreshClick = onRefreshClick,
                        modifier = Modifier.widthIn(max = 760.dp)
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                    ),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Spacer(modifier = Modifier.height(2.dp))

                    SubscriptionWalletHeroCard(
                        currentPlan = uiState.currentPlan,
                        creditsBalance = uiState.creditsBalance,
                        monthlyQuota = uiState.monthlyQuota,
                        expiresAtMs = uiState.subscriptionExpiresAtMs,
                        isAdmin = uiState.isAdmin,
                        hasActivePaidPlan = uiState.hasActivePaidPlan
                    )

                    if (!uiState.activatedBannerMessage.isNullOrBlank()) {
                        PaymentConfirmedBanner(
                            message = uiState.activatedBannerMessage,
                            receiptUrl = uiState.lastReceiptUrl,
                            onOpenReceipt = onOpenReceiptUrl,
                            onDismiss = onDismissActivatedBanner
                        )
                    }

                    if (!uiState.pendingOrderNsu.isNullOrBlank()) {
                        PendingCheckoutBanner(
                            orderNsu = uiState.pendingOrderNsu,
                            hasCheckoutUrl = !uiState.pendingCheckoutUrl.isNullOrBlank(),
                            isVerifying = uiState.isVerifyingOrder,
                            onVerifyClick = onVerifyPendingOrder,
                            onReopenClick = onReopenPendingCheckout,
                            onCancelClick = onCancelPendingOrder
                        )
                    }

                    if (uiState.hasSyncedServerStatus && !uiState.checkoutConfigured) {
                        ServerConfigNoticeBanner()
                    }

                    if (!uiState.errorMessage.isNullOrBlank()) {
                        ErrorInlineBanner(
                            message = uiState.errorMessage,
                            onDismiss = onDismissError
                        )
                    }

                    BillingCycleSelector(
                        selectedCycle = uiState.selectedCycle,
                        annualDiscountPercent = uiState.annualDiscountPercent,
                        onSelectCycle = onSelectCycle
                    )

                    uiState.plans.forEach { plan ->
                        SubscriptionPlanCard(
                            plan = plan,
                            selectedCycle = uiState.selectedCycle,
                            isCurrentPlan = uiState.hasActivePaidPlan &&
                                uiState.currentPlan.equals(plan.id, ignoreCase = true),
                            isLoadingThisPlan = uiState.activeCheckoutItemId == plan.id,
                            checkoutBusy = uiState.activeCheckoutItemId != null,
                            onSelectPlan = { onSelectPlan(plan.id) }
                        )
                    }

                    FreeStarterPlanCard(
                        isCurrentPlan = !uiState.hasActivePaidPlan
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    CreditTopUpSection(
                        creditPacks = uiState.creditPacks,
                        activeCheckoutItemId = uiState.activeCheckoutItemId,
                        onBuyPack = onBuyPack
                    )

                    AiCreditCostBreakdownCard()

                    if (uiState.recentOrders.isNotEmpty()) {
                        RecentBillingOrdersCard(
                            orders = uiState.recentOrders,
                            onOpenReceipt = onOpenReceiptUrl
                        )
                    }

                    InfinitePaySecurityFooter(
                        onOpenLegalSection = onOpenLegalSection
                    )

                    Spacer(modifier = Modifier.height(navBottomPadding + 24.dp))
                }
            }
        }
    }
}

private fun openExternalSecureTab(
    context: Context,
    urlString: String,
    onError: ((String) -> Unit)? = null
) {
    val parsed = runCatching { urlString.toUri() }.getOrNull()
    if (parsed == null || !parsed.scheme.equals("https", ignoreCase = true)) {
        onError?.invoke("Link de checkout inválido.")
        return
    }
    val launched = runCatching {
        val barColor = "#0A0B0E".toColorInt()
        val colorScheme = CustomTabColorSchemeParams.Builder()
            .setToolbarColor(barColor)
            .setNavigationBarColor(barColor)
            .build()
        val customTabsIntent = CustomTabsIntent.Builder()
            .setDefaultColorSchemeParams(colorScheme)
            .setShowTitle(true)
            .build()
        customTabsIntent.launchUrl(context, parsed)
        true
    }.getOrElse {
        runCatching {
            val fallbackIntent = Intent(Intent.ACTION_VIEW, parsed).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallbackIntent)
            true
        }.getOrDefault(false)
    }
    if (!launched) {
        onError?.invoke("Não foi possível abrir o navegador para finalizar o pagamento.")
    }
}

@Preview(name = "Planos & Créditos IA", showSystemUi = true)
@Composable
fun SubscriptionScreenPreview() {
    FPeditTheme(darkTheme = true, dynamicColor = false, morphicEnabled = true) {
        SubscriptionScreenContent(
            uiState = SubscriptionUiState(
                currentPlan = "free",
                creditsBalance = 2,
                selectedCycle = BillingCycle.ANNUAL,
                plans = DefaultSubscriptionCatalog.plans,
                creditPacks = DefaultSubscriptionCatalog.creditPacks,
                checkoutConfigured = true,
                hasSyncedServerStatus = true
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onBackClick = {},
            onRefreshClick = {},
            onSelectCycle = {},
            onSelectPlan = {},
            onBuyPack = {},
            onVerifyPendingOrder = {},
            onReopenPendingCheckout = {},
            onCancelPendingOrder = {},
            onDismissActivatedBanner = {},
            onDismissError = {},
            onOpenReceiptUrl = {},
            onOpenLegalSection = {}
        )
    }
}
