package br.com.fpagency.fpedit.core.morphic

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import br.com.fpagency.fpedit.core.morphic.brand.FPAgencyBrand
import br.com.fpagency.fpedit.core.morphic.components.MorphicButton
import br.com.fpagency.fpedit.core.morphic.components.MorphicSwitch
import br.com.fpagency.fpedit.core.morphic.navigation.MorphicBar
import br.com.fpagency.fpedit.core.morphic.navigation.MorphicBarItem
import br.com.fpagency.fpedit.core.morphic.theme.MorphicTheme
import br.com.fpagency.fpedit.core.morphic.theme.MorphicUserPreferences
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MorphicComponentsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun morphicBar_switchesSelectionAndUpdatesSemantics() {
        val items = listOf(
            MorphicBarItem("edit", "Editar", Icons.Rounded.Edit),
            MorphicBarItem("me", "Eu", Icons.Rounded.Person),
        )
        var selected = 0
        composeRule.setContent {
            MorphicTheme(brand = FPAgencyBrand) {
                var idx by remember { mutableIntStateOf(selected) }
                MorphicBar(
                    items = items,
                    selectedIndex = idx,
                    onSelect = {
                        idx = it
                        selected = it
                    },
                )
            }
        }
        composeRule.onNodeWithText("Editar").assertIsSelected()
        composeRule.onNodeWithText("Eu").performClick()
        composeRule.onNodeWithText("Eu").assertIsSelected()
        assertEquals(1, selected)
    }

    @Test
    fun morphicSwitch_togglesStateAndRestoresAcrossRecreation() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent {
            MorphicTheme(brand = FPAgencyBrand) {
                var checked by rememberSaveable { mutableStateOf(false) }
                MorphicSwitch(checked = checked, onCheckedChange = { checked = it })
            }
        }
        composeRule.onNode(androidx.compose.ui.test.isToggleable()).assertIsOff().performClick().assertIsOn()
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.onNode(androidx.compose.ui.test.isToggleable()).assertIsOn()
    }

    @Test
    fun morphicButton_loadingBlocksClicksAndExposesState() {
        var clicks = 0
        composeRule.setContent {
            MorphicTheme(
                brand = FPAgencyBrand,
                preferences = MorphicUserPreferences(themeMode = MorphicThemeMode.HighContrast),
            ) {
                MorphicButton(text = "Exportar", loading = true, onClick = { clicks++ })
            }
        }
        composeRule.onNodeWithText("Exportar").performClick()
        composeRule.onNodeWithContentDescription("Carregando").assertExists()
        assertEquals(0, clicks)
    }
}
