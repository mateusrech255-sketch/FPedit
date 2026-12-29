package br.com.fpagency.fpedit.core.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object LoginRoute : NavKey

@Serializable
data object HomeRoute : NavKey

@Serializable
data class EditorRoute(val projectId: String, val initialTool: String? = null) : NavKey

@Serializable
data class ExportRoute(val projectId: String) : NavKey

@Serializable
data object TranscribeRoute : NavKey

@Serializable
data object AudioConvertRoute : NavKey

@Serializable
data class LegalRoute(val sectionKey: String = "privacy") : NavKey

@Serializable
data object SubscriptionRoute : NavKey
