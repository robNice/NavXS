package de.robnice.navxs.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.robnice.navxs.data.models.HapticFeedbackSettings
import de.robnice.navxs.ui.MainUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GeneralSettingsScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun strengthSliderIsDisabledWhileHapticFeedbackIsOff() {
        setContent(HapticFeedbackSettings(enabled = false))

        composeRule.onNodeWithTag("haptic_feedback_strength_slider").assertIsNotEnabled()
    }

    @Test
    fun strengthSliderIsEnabledWhileHapticFeedbackIsOn() {
        setContent(HapticFeedbackSettings(enabled = true))

        composeRule.onNodeWithTag("haptic_feedback_strength_slider").assertIsEnabled()
    }

    @Test
    fun switchReportsNewState() {
        var reported: Boolean? = null
        setContent(HapticFeedbackSettings(enabled = false), onEnabledChange = { reported = it })

        composeRule.onNodeWithTag("haptic_feedback_switch").performClick()

        assertEquals(true, reported)
    }

    private fun setContent(
        hapticFeedback: HapticFeedbackSettings,
        onEnabledChange: (Boolean) -> Unit = {}
    ) {
        composeRule.setContent {
            GeneralSettingsScreen(
                state = MainUiState(hapticFeedback = hapticFeedback),
                onBurnInProtectionChange = {},
                onHapticFeedbackEnabledChange = onEnabledChange,
                onHapticFeedbackStrengthChange = {},
                onAppThemeModeChange = {}
            )
        }
    }
}
