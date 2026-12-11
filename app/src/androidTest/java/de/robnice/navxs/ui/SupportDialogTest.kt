package de.robnice.navxs.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SupportDialogTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var opened = 0
    private var dismissed = 0

    private fun setContent() {
        composeRule.setContent {
            SupportDialog(
                onOpenKofi = { opened++ },
                onDismiss = { dismissed++ }
            )
        }
    }

    @Test
    fun kofiButtonOpensLink() {
        setContent()

        composeRule.onNodeWithTag("support_dialog_kofi").assertIsDisplayed().performClick()

        assertEquals(1, opened)
        assertEquals(0, dismissed)
    }

    @Test
    fun closeButtonDismissesWithoutOpeningLink() {
        setContent()

        composeRule.onNodeWithTag("support_dialog_close").assertIsDisplayed().performClick()

        assertEquals(0, opened)
        assertEquals(1, dismissed)
    }
}
