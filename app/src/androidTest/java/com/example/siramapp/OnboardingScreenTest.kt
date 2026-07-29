package com.example.siramapp

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.siramapp.ui.screens.OnboardingScreen
import com.example.siramapp.ui.theme.SiramAppTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class OnboardingScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun onboardingDisplaysCoreContentAndGetStartedWorks() {
        var getStartedClicked = false

        composeRule.setContent {
            SiramAppTheme {
                OnboardingScreen(onGetStarted = { getStartedClicked = true })
            }
        }

        composeRule.onNodeWithText("BiasSense AI").assertIsDisplayed()
        composeRule.onNodeWithText("Select Lab Data").assertIsDisplayed()
        composeRule.onNodeWithText("Get Started").assertIsDisplayed().performClick()
        composeRule.runOnIdle {
            assertTrue(getStartedClicked)
        }
    }
}
