package br.com.fpagency.fpedit.core.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import br.com.fpagency.fpedit.feature.editor.EditorScreen
import br.com.fpagency.fpedit.feature.export.ExportScreen
import br.com.fpagency.fpedit.feature.home.HomeScreen
import br.com.fpagency.fpedit.feature.home.HomeViewModel

@Composable
fun FPEditNavigation() {
    val backStack = rememberNavBackStack(HomeRoute)

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider = { key ->
            when (key) {
                is HomeRoute -> NavEntry(key) {
                    val viewModel = hiltViewModel<HomeViewModel>()
                    HomeScreen(
                        viewModel = viewModel,
                        onNavigateToEditor = { projectId ->
                            backStack.add(EditorRoute(projectId))
                        }
                    )
                }

                is EditorRoute -> NavEntry(key) {
                    EditorScreen(
                        projectId = key.projectId,
                        onNavigateBack = { backStack.removeLastOrNull() },
                        onNavigateToExport = { projectId ->
                            backStack.add(ExportRoute(projectId))
                        }
                    )
                }

                is ExportRoute -> NavEntry(key) {
                    ExportScreen(
                        projectId = key.projectId,
                        onNavigateBack = { backStack.removeLast() }
                    )
                }

                else -> {
                    error("Unknown route: $key")
                }
            }
        }
    )
}
