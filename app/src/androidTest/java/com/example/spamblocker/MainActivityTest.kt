package com.example.spamblocker

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class MainActivityTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun testMenuAppearsAndHasRequiredItems() {
        // Find the hamburger menu icon and click it
        composeTestRule.onNodeWithContentDescription("Menu").performClick()

        // Verify that the dropdown menu opens and contains the 4 required options
        composeTestRule.onNodeWithText("Impostazioni").assertExists()
        composeTestRule.onNodeWithText("Importa CSV o TXT").assertExists()
        composeTestRule.onNodeWithText("Esporta CSV o TXT").assertExists()
        composeTestRule.onNodeWithText("Info").assertExists()
    }

    @Test
    fun testMainScreenBodyText() {
        composeTestRule.onNodeWithText("Registro chiamate (da implementare)").assertExists()
    }
}
