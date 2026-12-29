package br.com.fpagency.fpedit.feature.me

import br.com.fpagency.fpedit.core.auth.UserProfile
import br.com.fpagency.fpedit.data.preferences.UserPreferences

data class MeUiState(
    val preferences: UserPreferences = UserPreferences(),
    val authProfile: UserProfile? = null,
    val projectsCount: Int = 0,
    val totalDurationFormatted: String = "00:00",
    val cacheSizeBytes: Long = 0L,
    val cacheSizeFormatted: String = "0 B",
    val appVersion: String = "1.0.0",
    val hardwareSummary: String = "",
    val isClearingCache: Boolean = false,
    val feedbackMessage: String? = null
)
