package br.com.fpagency.fpedit.data.subscription

import androidx.annotation.Keep
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class BillingCycle(val apiValue: String, val label: String) {
    MONTHLY(apiValue = "monthly", label = "Mensal"),
    ANNUAL(apiValue = "annual", label = "Anual");

    companion object {
        fun fromApiValue(raw: String?): BillingCycle {
            return if (raw.equals("annual", ignoreCase = true)) ANNUAL else MONTHLY
        }
    }
}

@Keep
@JsonClass(generateAdapter = true)
data class SubscriptionPlanCatalogItem(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "tagline") val tagline: String,
    @Json(name = "monthlyCredits") val monthlyCredits: Int,
    @Json(name = "monthlyPriceCents") val monthlyPriceCents: Int,
    @Json(name = "annualPriceCents") val annualPriceCents: Int,
    @Json(name = "annualMonthlyEquivalentCents") val annualMonthlyEquivalentCents: Int,
    @Json(name = "annualTotalCredits") val annualTotalCredits: Int,
    @Json(name = "badge") val badge: String? = null,
    @Json(name = "highlighted") val highlighted: Boolean = false,
    @Json(name = "features") val features: List<String> = emptyList()
)

@Keep
@JsonClass(generateAdapter = true)
data class CreditPackCatalogItem(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "credits") val credits: Int,
    @Json(name = "priceCents") val priceCents: Int,
    @Json(name = "badge") val badge: String? = null,
    @Json(name = "highlighted") val highlighted: Boolean = false
)

@Keep
@JsonClass(generateAdapter = true)
data class BillingAccountDto(
    @Json(name = "uid") val uid: String = "",
    @Json(name = "plan") val plan: String = "free",
    @Json(name = "creditsBalance") val creditsBalance: Int = 0,
    @Json(name = "monthlyQuota") val monthlyQuota: Int = 0,
    @Json(name = "isAdmin") val isAdmin: Boolean = false,
    @Json(name = "billingCycle") val billingCycle: String = "monthly",
    @Json(name = "subscriptionStatus") val subscriptionStatus: String = "none",
    @Json(name = "expiresAt") val expiresAt: Long? = null
)

@Keep
@JsonClass(generateAdapter = true)
data class BillingOrderDto(
    @Json(name = "orderNsu") val orderNsu: String,
    @Json(name = "planId") val planId: String,
    @Json(name = "billingCycle") val billingCycle: String,
    @Json(name = "amountCents") val amountCents: Int,
    @Json(name = "creditsToGrant") val creditsToGrant: Int,
    @Json(name = "status") val status: String,
    @Json(name = "captureMethod") val captureMethod: String? = null,
    @Json(name = "receiptUrl") val receiptUrl: String? = null,
    @Json(name = "createdAt") val createdAt: Long = 0L,
    @Json(name = "paidAt") val paidAt: Long? = null
)

@Keep
@JsonClass(generateAdapter = true)
data class BillingStatusResponse(
    @Json(name = "account") val account: BillingAccountDto,
    @Json(name = "checkoutConfigured") val checkoutConfigured: Boolean = false,
    @Json(name = "annualDiscountPercent") val annualDiscountPercent: Int = 20,
    @Json(name = "plans") val plans: List<SubscriptionPlanCatalogItem> = emptyList(),
    @Json(name = "creditPacks") val creditPacks: List<CreditPackCatalogItem> = emptyList(),
    @Json(name = "recentOrders") val recentOrders: List<BillingOrderDto> = emptyList()
)

@Keep
@JsonClass(generateAdapter = true)
data class CreateCheckoutRequest(
    @Json(name = "itemId") val itemId: String,
    @Json(name = "billingCycle") val billingCycle: String,
    @Json(name = "customerName") val customerName: String? = null
)

@Keep
@JsonClass(generateAdapter = true)
data class CreateCheckoutResponse(
    @Json(name = "orderNsu") val orderNsu: String,
    @Json(name = "checkoutUrl") val checkoutUrl: String,
    @Json(name = "itemId") val itemId: String,
    @Json(name = "billingCycle") val billingCycle: String,
    @Json(name = "amountCents") val amountCents: Int,
    @Json(name = "creditsToGrant") val creditsToGrant: Int,
    @Json(name = "description") val description: String
)

@Keep
@JsonClass(generateAdapter = true)
data class VerifyOrderRequest(
    @Json(name = "orderNsu") val orderNsu: String,
    @Json(name = "slug") val slug: String? = null,
    @Json(name = "transactionNsu") val transactionNsu: String? = null
)

@Keep
@JsonClass(generateAdapter = true)
data class VerifyOrderResponse(
    @Json(name = "orderNsu") val orderNsu: String,
    @Json(name = "status") val status: String,
    @Json(name = "paid") val paid: Boolean,
    @Json(name = "planId") val planId: String,
    @Json(name = "billingCycle") val billingCycle: String,
    @Json(name = "creditsGranted") val creditsGranted: Int = 0,
    @Json(name = "receiptUrl") val receiptUrl: String? = null,
    @Json(name = "account") val account: BillingAccountDto
)

object DefaultSubscriptionCatalog {
    const val ANNUAL_DISCOUNT_PERCENT = 20
    private const val CREATOR_ANNUAL_CENTS = 19100
    private const val PRO_ANNUAL_CENTS = 38300
    private const val STUDIO_ANNUAL_CENTS = 76700

    val plans: List<SubscriptionPlanCatalogItem> = listOf(
        SubscriptionPlanCatalogItem(
            id = "creator",
            name = "Creator",
            tagline = "Ideal para criadores consistentes no Reels, Shorts e TikTok.",
            monthlyCredits = 50,
            monthlyPriceCents = 1990,
            annualPriceCents = CREATOR_ANNUAL_CENTS,
            annualMonthlyEquivalentCents = (CREATOR_ANNUAL_CENTS / 12.0).roundToInt(),
            annualTotalCredits = 600,
            highlighted = false,
            features = listOf(
                "50 créditos IA/mês (até 25 imagens 2K)",
                "Sem links patrocinados (Zero Anúncios)",
                "Editor local, AutoCut e legendas ilimitados",
                "Roteiros IA Gemini sem consumo de créditos"
            )
        ),
        SubscriptionPlanCatalogItem(
            id = "pro",
            name = "Pro",
            tagline = "Mais equilíbrio para quem produz vídeos com IA toda semana.",
            monthlyCredits = 120,
            monthlyPriceCents = 3990,
            annualPriceCents = PRO_ANNUAL_CENTS,
            annualMonthlyEquivalentCents = (PRO_ANNUAL_CENTS / 12.0).roundToInt(),
            annualTotalCredits = 1440,
            badge = "MAIS POPULAR",
            highlighted = true,
            features = listOf(
                "120 créditos IA/mês (imagens 2K e vídeos IA)",
                "Sem links patrocinados (Zero Anúncios)",
                "Até 5 vídeos 720p ou 30 vídeos 360p rápidos",
                "Fila prioritária no proxy FPedit IA"
            )
        ),
        SubscriptionPlanCatalogItem(
            id = "studio",
            name = "Studio",
            tagline = "Potência máxima para agências, recrutadores e equipes criativas.",
            monthlyCredits = 260,
            monthlyPriceCents = 7990,
            annualPriceCents = STUDIO_ANNUAL_CENTS,
            annualMonthlyEquivalentCents = (STUDIO_ANNUAL_CENTS / 12.0).roundToInt(),
            annualTotalCredits = 3120,
            badge = "AGÊNCIAS & PROS",
            highlighted = false,
            features = listOf(
                "260 créditos IA/mês de alto volume",
                "Sem links patrocinados (Zero Anúncios)",
                "Ideal para campanhas recorrentes e clientes",
                "Melhor custo por crédito entre os planos"
            )
        )
    )

    val creditPacks: List<CreditPackCatalogItem> = listOf(
        CreditPackCatalogItem(
            id = "pack_30",
            name = "+30 Créditos IA",
            credits = 30,
            priceCents = 1290,
            highlighted = false
        ),
        CreditPackCatalogItem(
            id = "pack_80",
            name = "+80 Créditos IA",
            credits = 80,
            priceCents = 2790,
            badge = "MELHOR CUSTO",
            highlighted = true
        ),
        CreditPackCatalogItem(
            id = "pack_200",
            name = "+200 Créditos IA",
            credits = 200,
            priceCents = 5990,
            highlighted = false
        )
    )
}

private val PtBrLocale: Locale = Locale.forLanguageTag("pt-BR")

fun formatBrlCents(cents: Int): String {
    val safeCents = cents.coerceAtLeast(0)
    val reais = safeCents / 100
    val centavos = safeCents % 100
    val formattedReais = String.format(PtBrLocale, "%,d", reais)
    return "R$ $formattedReais,${centavos.toString().padStart(2, '0')}"
}

fun formatPlanDisplayName(planId: String): String {
    return when (planId.lowercase()) {
        "admin" -> "Admin"
        "studio" -> "Studio"
        "pro" -> "Pro"
        "creator" -> "Creator"
        "pack_30" -> "Recarga +30 CR"
        "pack_80" -> "Recarga +80 CR"
        "pack_200" -> "Recarga +200 CR"
        else -> "Starter Gratuito"
    }
}

fun formatBillingDateBr(timestampMs: Long?): String? {
    if (timestampMs == null || timestampMs <= 0L) return null
    val formatter = SimpleDateFormat("dd/MM/yyyy", PtBrLocale)
    return formatter.format(Date(timestampMs))
}
