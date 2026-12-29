package br.com.fpagency.fpedit.feature.subscription

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.fpagency.fpedit.core.auth.AuthRepository
import br.com.fpagency.fpedit.core.auth.AuthState
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import br.com.fpagency.fpedit.data.preferences.hasActivePaidPlan
import br.com.fpagency.fpedit.data.subscription.BillingCycle
import br.com.fpagency.fpedit.data.subscription.BillingOrderDto
import br.com.fpagency.fpedit.data.subscription.CreditPackCatalogItem
import br.com.fpagency.fpedit.data.subscription.DefaultSubscriptionCatalog
import br.com.fpagency.fpedit.data.subscription.SubscriptionPlanCatalogItem
import br.com.fpagency.fpedit.data.subscription.SubscriptionRepository
import br.com.fpagency.fpedit.data.subscription.formatPlanDisplayName
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SubscriptionViewModel @Inject constructor(
    private val subscriptionRepository: SubscriptionRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private data class LocalBillingState(
        val selectedCycle: BillingCycle = BillingCycle.MONTHLY,
        val annualDiscountPercent: Int = DefaultSubscriptionCatalog.ANNUAL_DISCOUNT_PERCENT,
        val plans: List<SubscriptionPlanCatalogItem> = DefaultSubscriptionCatalog.plans,
        val creditPacks: List<CreditPackCatalogItem> = DefaultSubscriptionCatalog.creditPacks,
        val recentOrders: List<BillingOrderDto> = emptyList(),
        val checkoutConfigured: Boolean = true,
        val hasSyncedServerStatus: Boolean = false,
        val isLoading: Boolean = false,
        val activeCheckoutItemId: String? = null,
        val isVerifyingOrder: Boolean = false,
        val activatedBannerMessage: String? = null,
        val lastReceiptUrl: String? = null,
        val errorMessage: String? = null
    )

    private val localState = MutableStateFlow(LocalBillingState())

    private val _events = MutableSharedFlow<SubscriptionEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<SubscriptionEvent> = _events.asSharedFlow()

    internal var verificationPollDelayMs: Long = 1500L

    val uiState: StateFlow<SubscriptionUiState> = combine(
        userPreferencesRepository.userPreferences,
        localState
    ) { prefs, local ->
        SubscriptionUiState(
            currentPlan = prefs.subscriptionPlan,
            creditsBalance = prefs.creditsBalance,
            monthlyQuota = prefs.subscriptionMonthlyQuota,
            currentBillingCycle = prefs.subscriptionBillingCycle,
            subscriptionExpiresAtMs = prefs.subscriptionExpiresAtMs.takeIf { it > 0L },
            isAdmin = prefs.isSubscriptionAdmin || prefs.subscriptionPlan.equals("admin", ignoreCase = true),
            hasActivePaidPlan = prefs.hasActivePaidPlan(),
            selectedCycle = local.selectedCycle,
            annualDiscountPercent = local.annualDiscountPercent,
            plans = local.plans,
            creditPacks = local.creditPacks,
            recentOrders = local.recentOrders,
            checkoutConfigured = local.checkoutConfigured,
            hasSyncedServerStatus = local.hasSyncedServerStatus,
            pendingOrderNsu = prefs.pendingBillingOrderNsu,
            pendingCheckoutUrl = prefs.pendingBillingCheckoutUrl,
            isLoading = local.isLoading,
            activeCheckoutItemId = local.activeCheckoutItemId,
            isVerifyingOrder = local.isVerifyingOrder,
            activatedBannerMessage = local.activatedBannerMessage,
            lastReceiptUrl = local.lastReceiptUrl,
            errorMessage = local.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SubscriptionUiState()
    )

    init {
        refreshStatus()
    }

    fun selectBillingCycle(cycle: BillingCycle) {
        localState.update { it.copy(selectedCycle = cycle) }
    }

    fun dismissActivatedBanner() {
        localState.update { it.copy(activatedBannerMessage = null, lastReceiptUrl = null) }
    }

    fun clearErrorMessage() {
        localState.update { it.copy(errorMessage = null) }
    }

    fun refreshStatus() {
        if (localState.value.isLoading) return
        viewModelScope.launch {
            localState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = subscriptionRepository.fetchBillingStatus()
            result.fold(
                onSuccess = { response ->
                    localState.update { current ->
                        current.copy(
                            isLoading = false,
                            checkoutConfigured = response.checkoutConfigured,
                            hasSyncedServerStatus = true,
                            annualDiscountPercent = response.annualDiscountPercent,
                            plans = response.plans.ifEmpty { DefaultSubscriptionCatalog.plans },
                            creditPacks = response.creditPacks.ifEmpty { DefaultSubscriptionCatalog.creditPacks },
                            recentOrders = response.recentOrders,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { error ->
                    localState.update { current ->
                        current.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Não foi possível atualizar os planos."
                        )
                    }
                }
            )
        }
    }

    fun startCheckout(itemId: String, isCreditPack: Boolean) {
        if (localState.value.activeCheckoutItemId != null) return

        val cycleParam = if (isCreditPack) {
            "one_time"
        } else {
            localState.value.selectedCycle.apiValue
        }
        val customerName = (authRepository.authState.value as? AuthState.Authenticated)
            ?.profile
            ?.displayName

        viewModelScope.launch {
            localState.update {
                it.copy(
                    activeCheckoutItemId = itemId,
                    errorMessage = null,
                    activatedBannerMessage = null
                )
            }
            val result = subscriptionRepository.startCheckout(
                itemId = itemId,
                billingCycle = cycleParam,
                customerName = customerName
            )
            result.fold(
                onSuccess = { response ->
                    localState.update { it.copy(activeCheckoutItemId = null) }
                    _events.tryEmit(
                        SubscriptionEvent.OpenCheckoutUrl(
                            url = response.checkoutUrl,
                            orderNsu = response.orderNsu
                        )
                    )
                },
                onFailure = { error ->
                    val message = error.message ?: "Não foi possível iniciar o pagamento."
                    localState.update {
                        it.copy(
                            activeCheckoutItemId = null,
                            errorMessage = message
                        )
                    }
                    _events.tryEmit(SubscriptionEvent.ShowMessage(message))
                }
            )
        }
    }

    fun reopenPendingCheckout() {
        val url = uiState.value.pendingCheckoutUrl
        val orderNsu = uiState.value.pendingOrderNsu
        if (!url.isNullOrBlank() && !orderNsu.isNullOrBlank()) {
            _events.tryEmit(SubscriptionEvent.OpenCheckoutUrl(url = url, orderNsu = orderNsu))
        }
    }

    fun verifyPendingOrder(userInitiated: Boolean = false) {
        val orderNsu = uiState.value.pendingOrderNsu?.takeIf { it.isNotBlank() } ?: return
        if (localState.value.isVerifyingOrder) return

        viewModelScope.launch {
            localState.update { it.copy(isVerifyingOrder = true, errorMessage = null) }
            val maxAttempts = if (userInitiated) 3 else 1
            var confirmed = false
            var lastError: String? = null

            for (attempt in 1..maxAttempts) {
                val result = subscriptionRepository.verifyOrder(orderNsu = orderNsu)
                result.fold(
                    onSuccess = { response ->
                        if (response.paid || response.status.equals("paid", ignoreCase = true)) {
                            confirmed = true
                            val targetName = formatPlanDisplayName(response.planId)
                            val banner = if (response.billingCycle == "one_time") {
                                "Recarga confirmada! +${response.creditsGranted} créditos IA adicionados à sua conta."
                            } else {
                                "Plano $targetName ativado! +${response.creditsGranted} créditos IA liberados e Zero Anúncios ativo."
                            }
                            localState.update {
                                it.copy(
                                    isVerifyingOrder = false,
                                    activatedBannerMessage = banner,
                                    lastReceiptUrl = response.receiptUrl,
                                    errorMessage = null
                                )
                            }
                            _events.tryEmit(SubscriptionEvent.ShowMessage(banner))
                            refreshStatus()
                        }
                    },
                    onFailure = { error ->
                        lastError = error.message
                    }
                )
                if (confirmed) break
                if (attempt < maxAttempts) {
                    delay(verificationPollDelayMs)
                }
            }

            if (!confirmed) {
                localState.update {
                    it.copy(
                        isVerifyingOrder = false,
                        errorMessage = if (userInitiated) {
                            lastError
                                ?: "Pagamento ainda aguardando confirmação da InfinitePay. No Pix, tente novamente em alguns segundos."
                        } else {
                            it.errorMessage
                        }
                    )
                }
                if (userInitiated && lastError == null) {
                    _events.tryEmit(
                        SubscriptionEvent.ShowMessage(
                            "Pagamento ainda em processamento na InfinitePay."
                        )
                    )
                }
            }
        }
    }

    fun clearPendingOrder() {
        viewModelScope.launch {
            userPreferencesRepository.savePendingBillingOrder(null, null)
            localState.update { it.copy(errorMessage = null) }
            _events.tryEmit(SubscriptionEvent.ShowMessage("Checkout pendente cancelado."))
        }
    }
}
