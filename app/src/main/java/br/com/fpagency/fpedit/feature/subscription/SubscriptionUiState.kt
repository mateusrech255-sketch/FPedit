package br.com.fpagency.fpedit.feature.subscription

import br.com.fpagency.fpedit.data.subscription.BillingCycle
import br.com.fpagency.fpedit.data.subscription.BillingOrderDto
import br.com.fpagency.fpedit.data.subscription.CreditPackCatalogItem
import br.com.fpagency.fpedit.data.subscription.DefaultSubscriptionCatalog
import br.com.fpagency.fpedit.data.subscription.SubscriptionPlanCatalogItem

sealed interface SubscriptionEvent {
    data class OpenCheckoutUrl(val url: String, val orderNsu: String) : SubscriptionEvent
    data class ShowMessage(val message: String) : SubscriptionEvent
}

data class SubscriptionUiState(
    val currentPlan: String = "free",
    val creditsBalance: Int = 0,
    val monthlyQuota: Int = 0,
    val currentBillingCycle: String = "monthly",
    val subscriptionExpiresAtMs: Long? = null,
    val isAdmin: Boolean = false,
    val hasActivePaidPlan: Boolean = false,
    val selectedCycle: BillingCycle = BillingCycle.MONTHLY,
    val annualDiscountPercent: Int = DefaultSubscriptionCatalog.ANNUAL_DISCOUNT_PERCENT,
    val plans: List<SubscriptionPlanCatalogItem> = DefaultSubscriptionCatalog.plans,
    val creditPacks: List<CreditPackCatalogItem> = DefaultSubscriptionCatalog.creditPacks,
    val recentOrders: List<BillingOrderDto> = emptyList(),
    val checkoutConfigured: Boolean = true,
    val hasSyncedServerStatus: Boolean = false,
    val pendingOrderNsu: String? = null,
    val pendingCheckoutUrl: String? = null,
    val isLoading: Boolean = false,
    val activeCheckoutItemId: String? = null,
    val isVerifyingOrder: Boolean = false,
    val activatedBannerMessage: String? = null,
    val lastReceiptUrl: String? = null,
    val errorMessage: String? = null
)
