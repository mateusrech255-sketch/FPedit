package br.com.fpagency.fpedit

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.fpagency.fpedit.core.designsystem.theme.FPeditTheme
import br.com.fpagency.fpedit.core.morphic.theme.Morphic
import br.com.fpagency.fpedit.data.preferences.UserPreferences
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import br.com.fpagency.fpedit.data.preferences.toMorphicUserPreferences
import br.com.fpagency.fpedit.feature.update.AppUpdateInfo
import br.com.fpagency.fpedit.feature.update.AppUpdateViewModel
import br.com.fpagency.fpedit.feature.update.ForceUpdateScreen
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    private val appUpdateViewModel: AppUpdateViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureHighRefreshRateDisplay()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        window.isNavigationBarContrastEnforced = false
        setContent {
            val prefs by userPreferencesRepository.userPreferences
                .collectAsStateWithLifecycle(initialValue = UserPreferences())
            val requiredUpdate by appUpdateViewModel.updateInfo.collectAsStateWithLifecycle()
            val morphicPrefs = remember(
                prefs.morphicThemeMode,
                prefs.morphicQualityMode,
                prefs.morphicHapticsEnabled,
                prefs.morphicReduceMotion,
            ) {
                prefs.toMorphicUserPreferences()
            }

            FPeditTheme(
                darkTheme = true,
                dynamicColor = false,
                morphicEnabled = prefs.morphicEnabled,
                morphicPreferences = morphicPrefs,
            ) {
                val useDarkBars = requiredUpdate != null || Morphic.palette.isDark
                LaunchedEffect(useDarkBars) {
                    val barStyle = if (useDarkBars) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                    enableEdgeToEdge(
                        statusBarStyle = barStyle,
                        navigationBarStyle = barStyle,
                    )
                }
                val update = requiredUpdate
                if (update != null) {
                    ForceUpdateScreen(
                        onUpdateClick = { openAppUpdate(update) },
                        onBlockedBack = { moveTaskToBack(true) },
                    )
                } else {
                    br.com.fpagency.fpedit.core.navigation.FPEditNavigation()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        appUpdateViewModel.checkForUpdates()
    }

    private fun openAppUpdate(update: AppUpdateInfo) {
        val primaryIntent = Intent(Intent.ACTION_VIEW, Uri.parse(update.downloadUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching { startActivity(primaryIntent) }.isSuccess
        if (!opened && update.releasePageUrl != update.downloadUrl) {
            runCatching {
                startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(update.releasePageUrl)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }
    }

    /**
     * Em Android 12–14 solicita o modo de exibição de maior taxa (60Hz até 144Hz) na resolução
     * nativa; no Android 15+ mantém o Adaptive Refresh Rate (ARR) combinado com preferredFrameRate.
     */
    private fun configureHighRefreshRateDisplay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            return
        }
        runCatching {
            val activeDisplay = display ?: return
            val currentMode = activeDisplay.mode
            val bestMode = activeDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight &&
                        it.refreshRate <= 144.5f
                }
                .maxByOrNull { it.refreshRate }
                ?: return
            if (bestMode.modeId != currentMode.modeId) {
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = bestMode.modeId
                }
            }
        }
    }
}
