package br.com.fpagency.fpedit.core.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute : NavKey

@Serializable
data class EditorRoute(val projectId: String) : NavKey

@Serializable
data class ExportRoute(val projectId: String) : NavKey
