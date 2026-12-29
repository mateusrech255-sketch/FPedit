package br.com.fpagency.fpedit.data.subscription

import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class SubscriptionRepositoryTest {

    private val api: SubscriptionApi = mockk()
    private val userPreferencesRepository: UserPreferencesRepository = mockk(relaxed = true)
    private val repository = SubscriptionRepositoryImpl(
        api = api,
        userPreferencesRepository = userPreferencesRepository
    )

    @Test
    fun `fetchBillingStatus persists account snapshot in DataStore`() = runTest {
        val statusResponse = BillingStatusResponse(
            account = BillingAccountDto(
                uid = "uid-1",
                plan = "pro",
                creditsBalance = 120,
                monthlyQuota = 120,
                isAdmin = false,
                billingCycle = "annual",
                subscriptionStatus = "active",
                expiresAt = 2_000_000_000_000L
            ),
            checkoutConfigured = true,
            annualDiscountPercent = 20,
            plans = DefaultSubscriptionCatalog.plans,
            creditPacks = DefaultSubscriptionCatalog.creditPacks,
            recentOrders = emptyList()
        )
        coEvery { api.getBillingStatus() } returns Response.success(statusResponse)

        val result = repository.fetchBillingStatus()

        assertTrue(result.isSuccess)
        coVerify(exactly = 1) {
            userPreferencesRepository.saveSubscriptionStatus(
                plan = "pro",
                creditsBalance = 120,
                monthlyQuota = 120,
                billingCycle = "annual",
                expiresAtMs = 2_000_000_000_000L,
                isAdmin = false
            )
        }
    }

    @Test
    fun `startCheckout saves pending billing order on success`() = runTest {
        val checkoutResponse = CreateCheckoutResponse(
            orderNsu = "fpe_12345",
            checkoutUrl = "https://checkout.infinitepay.io/fpagency/slug123",
            itemId = "pro",
            billingCycle = "monthly",
            amountCents = 3990,
            creditsToGrant = 120,
            description = "FPedit Pro Mensal"
        )
        coEvery {
            api.createCheckout(
                CreateCheckoutRequest(
                    itemId = "pro",
                    billingCycle = "monthly",
                    customerName = "Felipe"
                )
            )
        } returns Response.success(checkoutResponse)

        val result = repository.startCheckout(
            itemId = "pro",
            billingCycle = "monthly",
            customerName = "Felipe"
        )

        assertTrue(result.isSuccess)
        assertEquals("fpe_12345", result.getOrThrow().orderNsu)
        coVerify(exactly = 1) {
            userPreferencesRepository.savePendingBillingOrder(
                orderNsu = "fpe_12345",
                checkoutUrl = "https://checkout.infinitepay.io/fpagency/slug123"
            )
        }
    }

    @Test
    fun `startCheckout parses 503 infinitepay_not_configured error`() = runTest {
        val errorJson =
            """{"error":"Checkout InfinitePay aguardando configuração da InfiniteTag/API no servidor.","code":"infinitepay_not_configured"}"""
        coEvery { api.createCheckout(any()) } returns Response.error(
            503,
            errorJson.toResponseBody("application/json".toMediaType())
        )

        val result = repository.startCheckout(itemId = "creator", billingCycle = "monthly")

        assertTrue(result.isFailure)
        val exception = result.exceptionOrNull() as BillingApiException
        assertEquals(503, exception.httpCode)
        assertEquals("infinitepay_not_configured", exception.errorCode)
        assertTrue(exception.message.contains("InfinitePay"))
    }

    @Test
    fun `verifyOrder clears pending order and updates cache when paid`() = runTest {
        val verifyResponse = VerifyOrderResponse(
            orderNsu = "fpe_999",
            status = "paid",
            paid = true,
            planId = "studio",
            billingCycle = "monthly",
            creditsGranted = 260,
            receiptUrl = "https://comprovante.infinitepay.io/r/999",
            account = BillingAccountDto(
                uid = "uid-1",
                plan = "studio",
                creditsBalance = 262,
                monthlyQuota = 260,
                isAdmin = false,
                billingCycle = "monthly",
                subscriptionStatus = "active",
                expiresAt = 2_100_000_000_000L
            )
        )
        coEvery { api.verifyOrder(VerifyOrderRequest(orderNsu = "fpe_999")) } returns Response.success(verifyResponse)

        val result = repository.verifyOrder(orderNsu = "fpe_999")

        assertTrue(result.isSuccess)
        coVerify(exactly = 1) {
            userPreferencesRepository.saveSubscriptionStatus(
                plan = "studio",
                creditsBalance = 262,
                monthlyQuota = 260,
                billingCycle = "monthly",
                expiresAtMs = 2_100_000_000_000L,
                isAdmin = false
            )
        }
        coVerify(exactly = 1) {
            userPreferencesRepository.savePendingBillingOrder(null, null)
        }
    }

    @Test
    fun `verifyOrder keeps pending order when still unpaid`() = runTest {
        val verifyResponse = VerifyOrderResponse(
            orderNsu = "fpe_pending",
            status = "pending",
            paid = false,
            planId = "pro",
            billingCycle = "monthly",
            creditsGranted = 0,
            receiptUrl = null,
            account = BillingAccountDto(uid = "uid-1", plan = "free", creditsBalance = 2)
        )
        coEvery { api.verifyOrder(any()) } returns Response.success(verifyResponse)

        val result = repository.verifyOrder(orderNsu = "fpe_pending")

        assertTrue(result.isSuccess)
        coVerify(exactly = 0) {
            userPreferencesRepository.savePendingBillingOrder(null, null)
        }
    }
}
