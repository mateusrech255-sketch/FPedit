package br.com.fpagency.fpedit.feature.subscription

import br.com.fpagency.fpedit.core.auth.AuthRepository
import br.com.fpagency.fpedit.core.auth.AuthState
import br.com.fpagency.fpedit.core.auth.UserProfile
import br.com.fpagency.fpedit.data.preferences.UserPreferences
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import br.com.fpagency.fpedit.data.subscription.BillingAccountDto
import br.com.fpagency.fpedit.data.subscription.BillingCycle
import br.com.fpagency.fpedit.data.subscription.BillingStatusResponse
import br.com.fpagency.fpedit.data.subscription.CreateCheckoutResponse
import br.com.fpagency.fpedit.data.subscription.DefaultSubscriptionCatalog
import br.com.fpagency.fpedit.data.subscription.SubscriptionRepository
import br.com.fpagency.fpedit.data.subscription.VerifyOrderResponse
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SubscriptionViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val subscriptionRepository: SubscriptionRepository = mockk(relaxed = true)
    private val userPreferencesRepository: UserPreferencesRepository = mockk(relaxed = true)
    private val authRepository: AuthRepository = mockk(relaxed = true)

    private val prefsFlow = MutableStateFlow(UserPreferences())
    private val authFlow = MutableStateFlow<AuthState>(
        AuthState.Authenticated(
            UserProfile(uid = "uid-1", email = "criador@fpagency.com.br", displayName = "Felipe")
        )
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { userPreferencesRepository.userPreferences } returns prefsFlow
        every { authRepository.authState } returns authFlow
        coEvery { subscriptionRepository.fetchBillingStatus() } returns Result.success(
            BillingStatusResponse(
                account = BillingAccountDto(uid = "uid-1", plan = "free", creditsBalance = 2),
                checkoutConfigured = true,
                annualDiscountPercent = 20,
                plans = DefaultSubscriptionCatalog.plans,
                creditPacks = DefaultSubscriptionCatalog.creditPacks,
                recentOrders = emptyList()
            )
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): SubscriptionViewModel = SubscriptionViewModel(
        subscriptionRepository = subscriptionRepository,
        userPreferencesRepository = userPreferencesRepository,
        authRepository = authRepository
    ).apply {
        verificationPollDelayMs = 0L
    }

    @Test
    fun `startCheckout sends annual cycle for plan and emits OpenCheckoutUrl`() = runTest(testDispatcher) {
        coEvery {
            subscriptionRepository.startCheckout(
                itemId = "pro",
                billingCycle = "annual",
                customerName = "Felipe"
            )
        } returns Result.success(
            CreateCheckoutResponse(
                orderNsu = "fpe_annual_1",
                checkoutUrl = "https://checkout.infinitepay.io/fpagency/annual1",
                itemId = "pro",
                billingCycle = "annual",
                amountCents = 38300,
                creditsToGrant = 1440,
                description = "FPedit Pro Anual"
            )
        )

        val viewModel = createViewModel()
        val events = mutableListOf<SubscriptionEvent>()
        val collectJob = launch { viewModel.events.collect { events.add(it) } }
        val stateJob = launch { viewModel.uiState.collect {} }

        viewModel.selectBillingCycle(BillingCycle.ANNUAL)
        viewModel.startCheckout(itemId = "pro", isCreditPack = false)

        assertEquals(BillingCycle.ANNUAL, viewModel.uiState.value.selectedCycle)
        assertTrue(
            events.any {
                it is SubscriptionEvent.OpenCheckoutUrl &&
                    it.orderNsu == "fpe_annual_1" &&
                    it.url.startsWith("https://checkout.infinitepay.io/")
            }
        )
        collectJob.cancel()
        stateJob.cancel()
    }

    @Test
    fun `startCheckout sends one_time cycle for credit packs`() = runTest(testDispatcher) {
        coEvery {
            subscriptionRepository.startCheckout(
                itemId = "pack_80",
                billingCycle = "one_time",
                customerName = "Felipe"
            )
        } returns Result.success(
            CreateCheckoutResponse(
                orderNsu = "fpe_pack_1",
                checkoutUrl = "https://checkout.infinitepay.io/fpagency/pack1",
                itemId = "pack_80",
                billingCycle = "one_time",
                amountCents = 2790,
                creditsToGrant = 80,
                description = "FPedit Recarga +80 Créditos IA"
            )
        )

        val viewModel = createViewModel()
        val events = mutableListOf<SubscriptionEvent>()
        val collectJob = launch { viewModel.events.collect { events.add(it) } }

        viewModel.startCheckout(itemId = "pack_80", isCreditPack = true)

        coVerify(exactly = 1) {
            subscriptionRepository.startCheckout(
                itemId = "pack_80",
                billingCycle = "one_time",
                customerName = "Felipe"
            )
        }
        assertTrue(events.any { it is SubscriptionEvent.OpenCheckoutUrl && it.orderNsu == "fpe_pack_1" })
        collectJob.cancel()
    }

    @Test
    fun `verifyPendingOrder polls until paid and displays confirmation banner`() = runTest(testDispatcher) {
        prefsFlow.value = UserPreferences(
            pendingBillingOrderNsu = "fpe_wait_1",
            pendingBillingCheckoutUrl = "https://checkout.infinitepay.io/fpagency/wait1"
        )
        val pendingResp = VerifyOrderResponse(
            orderNsu = "fpe_wait_1",
            status = "pending",
            paid = false,
            planId = "pro",
            billingCycle = "monthly",
            creditsGranted = 0,
            receiptUrl = null,
            account = BillingAccountDto(uid = "uid-1", plan = "free", creditsBalance = 2)
        )
        val paidResp = VerifyOrderResponse(
            orderNsu = "fpe_wait_1",
            status = "paid",
            paid = true,
            planId = "pro",
            billingCycle = "monthly",
            creditsGranted = 120,
            receiptUrl = "https://comprovante.infinitepay.io/ok/1",
            account = BillingAccountDto(uid = "uid-1", plan = "pro", creditsBalance = 122)
        )
        coEvery { subscriptionRepository.verifyOrder("fpe_wait_1") } returnsMany listOf(
            Result.success(pendingResp),
            Result.success(paidResp)
        )

        val viewModel = createViewModel()
        val stateJob = launch { viewModel.uiState.collect {} }

        viewModel.verifyPendingOrder(userInitiated = true)

        val state = viewModel.uiState.value
        assertNotNull(state.activatedBannerMessage)
        assertTrue(state.activatedBannerMessage!!.contains("Pro"))
        assertEquals("https://comprovante.infinitepay.io/ok/1", state.lastReceiptUrl)
        coVerify(exactly = 2) { subscriptionRepository.verifyOrder("fpe_wait_1") }
        stateJob.cancel()
    }

    @Test
    fun `clearPendingOrder clears DataStore pending order`() = runTest(testDispatcher) {
        prefsFlow.value = UserPreferences(
            pendingBillingOrderNsu = "fpe_cancel_1",
            pendingBillingCheckoutUrl = "https://checkout.infinitepay.io/fpagency/c1"
        )
        val viewModel = createViewModel()
        val stateJob = launch { viewModel.uiState.collect {} }

        viewModel.clearPendingOrder()

        coVerify(exactly = 1) {
            userPreferencesRepository.savePendingBillingOrder(null, null)
        }
        stateJob.cancel()
    }
}
