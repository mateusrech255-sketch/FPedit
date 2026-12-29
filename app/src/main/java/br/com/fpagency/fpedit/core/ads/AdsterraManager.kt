package br.com.fpagency.fpedit.core.ads

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AdsterraManager @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository
) {
    suspend fun isCooldownElapsed(nowMs: Long = System.currentTimeMillis()): Boolean {
        val lastShownAtMs = runCatching {
            userPreferencesRepository.getLastAdDirectLinkShownAtMs()
        }.getOrDefault(0L)

        if (lastShownAtMs <= 0L) return true
        val elapsedMs = nowMs - lastShownAtMs
        return elapsedMs < 0L || elapsedMs >= AdsterraConfig.COOLDOWN_MILLIS
    }

    suspend fun hasAdFreeSubscription(nowMs: Long = System.currentTimeMillis()): Boolean {
        return runCatching {
            userPreferencesRepository.hasActivePaidSubscription(nowMs)
        }.getOrDefault(false)
    }

    /**
     * Abre o Direct Link da Adsterra via Chrome Custom Tabs quando fora do cooldown
     * e o usuário não possui assinatura paga ativa.
     * Retorna `true` se o Custom Tab / navegador foi aberto (devendo aguardar o retorno ao app)
     * ou `false` se está em cooldown, é assinante ou sem navegador disponível.
     */
    suspend fun openDirectLinkIfAllowed(
        activityContext: Context,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (hasAdFreeSubscription(nowMs)) {
            return false
        }
        if (!isCooldownElapsed(nowMs)) {
            return false
        }

        val uri = Uri.parse(AdsterraConfig.DIRECT_LINK_URL)
        val launched = runCatching {
            val colorScheme = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(Color.parseColor("#0A0B0E"))
                .setNavigationBarColor(Color.parseColor("#0A0B0E"))
                .build()

            val customTabsIntent = CustomTabsIntent.Builder()
                .setDefaultColorSchemeParams(colorScheme)
                .setShowTitle(true)
                .build()

            customTabsIntent.launchUrl(activityContext, uri)
            true
        }.getOrElse {
            runCatching {
                val fallbackIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                activityContext.startActivity(fallbackIntent)
                true
            }.getOrDefault(false)
        }

        if (launched) {
            runCatching {
                userPreferencesRepository.setLastAdDirectLinkShownAtMs(nowMs)
            }
        }
        return launched
    }
}
