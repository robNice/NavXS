package de.robnice.navxs.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.robnice.navxs.R
import de.robnice.navxs.data.NavDefaults
import de.robnice.navxs.data.models.AppOverlayConfiguration
import de.robnice.navxs.data.models.InstalledAppInfo
import de.robnice.navxs.ui.MainUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun string(id: Int) = composeRule.activity.getString(id)

    private fun setScreen(
        state: MainUiState = MainUiState(settings = NavDefaults.defaultOverlaySettings()),
        onOpenEditMode: () -> Unit = {}
    ) {
        composeRule.setContent {
            SettingsScreen(
                state = state,
                onSelectButton = {},
                onActiveChange = { _, _ -> },
                onColorChange = { _, _ -> },
                onOpacityChange = { _, _ -> },
                onSizeChange = { _, _ -> },
                onBackgroundColorChange = { _, _ -> },
                onBackgroundOpacityChange = { _, _ -> },
                onBackgroundSizeChange = { _, _ -> },
                onBackgroundSoftnessChange = { _, _ -> },
                onThemeChange = { _, _ -> },
                onOpenEditMode = onOpenEditMode,
                onSelectConfiguration = {},
                onIndividualConfigurationChange = {},
                onCopyConfiguration = {}
            )
        }
    }

    private fun appStateWithIndividual(individualEnabled: Boolean) = MainUiState(
        settings = NavDefaults.defaultOverlaySettings(),
        selectedConfigurationPackage = TestPackage,
        installedApps = listOf(
            InstalledAppInfo(
                appName = "Test App",
                packageName = TestPackage,
                icon = null,
                systemApp = false,
                enabled = true
            )
        ),
        appConfigurations = mapOf(
            TestPackage to AppOverlayConfiguration(
                individualEnabled = individualEnabled,
                buttons = NavDefaults.defaultOverlaySettings().buttons
            )
        )
    )

    @Test
    fun settingsScreenShowsSelectorAndControls() {
        setScreen()

        composeRule.onNodeWithText(string(R.string.button_back)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.button_home)).assertIsDisplayed()
        composeRule
            .onAllNodesWithText(string(R.string.settings_colour))
            .onFirst()
            .assertIsDisplayed()
    }

    @Test
    fun editModeFlagOpensEditMode() {
        var opened = 0
        setScreen(onOpenEditMode = { opened++ })

        composeRule.onNodeWithContentDescription(string(R.string.settings_edit_mode))
            .assertIsEnabled()
            .performClick()

        assertEquals(1, opened)
    }

    @Test
    fun editModeFlagAndCopyAreDisabledWhenIndividualLayoutIsOff() {
        var opened = 0
        setScreen(state = appStateWithIndividual(false), onOpenEditMode = { opened++ })

        composeRule.onNodeWithContentDescription(string(R.string.settings_edit_mode))
            .assertIsNotEnabled()
        composeRule.onNodeWithContentDescription(string(R.string.settings_copy_from))
            .assertIsDisplayed()
            .assertIsNotEnabled()
        assertEquals(0, opened)
    }

    @Test
    fun copyButtonIsEnabledWhenIndividualLayoutIsOn() {
        setScreen(state = appStateWithIndividual(true))

        composeRule.onNodeWithContentDescription(string(R.string.settings_copy_from))
            .assertIsEnabled()
        composeRule.onNodeWithContentDescription(string(R.string.settings_edit_mode))
            .assertIsEnabled()
    }

    @Test
    fun individualLayoutInfoShowsExplanation() {
        setScreen(state = appStateWithIndividual(true))

        composeRule.onNodeWithText(string(R.string.settings_individual_design_layout_description))
            .assertDoesNotExist()
        composeRule.onNodeWithContentDescription(string(R.string.settings_individual_info))
            .performClick()
        composeRule.onNodeWithText(string(R.string.settings_individual_design_layout_description))
            .assertIsDisplayed()
    }

    private companion object {
        const val TestPackage = "com.example.test"
    }
}
