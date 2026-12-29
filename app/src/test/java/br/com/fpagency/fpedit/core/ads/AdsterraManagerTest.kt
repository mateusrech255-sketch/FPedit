package br.com.fpagency.fpedit.core.ads

import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdsterraManagerTest {

    private val userPreferencesRepository: UserPreferencesRepository = mockk(relaxed = true)
    private val manager = AdsterraManager(userPreferencesRepository)

    @Test
    fun `isCooldownElapsed returns true when ad was never shown`() = runTest {
        coEvery { userPreferencesRepository.getLastAdDirectLinkShownAtMs() } returns 0L
        assertTrue(manager.isCooldownElapsed(nowMs = 1_000_000L))
    }

    @Test
    fun `isCooldownElapsed respects 3 minute cooldown window`() = runTest {
        val lastShown = 1_000_000L
        coEvery { userPreferencesRepository.getLastAdDirectLinkShownAtMs() } returns lastShown

        // 2 minutes later -> still in cooldown
        assertFalse(manager.isCooldownElapsed(nowMs = lastShown + 2 * 60_000L))

        // Exactly 3 minutes later -> cooldown elapsed
        assertTrue(manager.isCooldownElapsed(nowMs = lastShown + AdsterraConfig.COOLDOWN_MILLIS))
    }

    @Test
    fun `openDirectLinkIfAllowed returns false when user has active paid subscription`() = runTest {
        coEvery { userPreferencesRepository.hasActivePaidSubscription(any()) } returns true
        coEvery { userPreferencesRepository.getLastAdDirectLinkShownAtMs() } returns 0L

        assertTrue(manager.hasAdFreeSubscription(nowMs = 1_000_000L))
        assertFalse(manager.openDirectLinkIfAllowed(activityContext = mockk(relaxed = true), nowMs = 1_000_000L))
    }
}
