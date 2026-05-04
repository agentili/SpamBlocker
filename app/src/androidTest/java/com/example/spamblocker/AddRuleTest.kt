package com.example.spamblocker

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class AddRuleTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun testAddRuleButtonAndDialog() {
        // 1. Check if the floating button exists
        composeTestRule.onNodeWithContentDescription("Aggiungi numero").assertExists().performClick()

        // 2. Check if the dialog opens
        composeTestRule.onNodeWithText("Aggiungi Numero").assertExists()

        // 3. Check for the input field
        composeTestRule.onNodeWithText("Numero di telefono").assertExists()

        // 4. Check for Toggles
        composeTestRule.onNodeWithText("Radice (Wildcard)").assertExists()
        composeTestRule.onNodeWithText("Silenzia (invece di Bloccare)").assertExists()

        // 6. Check for Confirm and Cancel buttons
        composeTestRule.onNodeWithText("Conferma").assertExists()
        composeTestRule.onNodeWithText("Annulla").assertExists()
    }

    @Test
    fun testAddRuleInputAndValidation() {
        composeTestRule.onNodeWithContentDescription("Aggiungi numero").performClick()

        // Type a number
        composeTestRule.onNodeWithText("Numero di telefono").performTextInput("123456789")

        // Toggle Wildcard
        composeTestRule.onNodeWithText("Radice (Wildcard)").performClick()

        // Toggle Silence
        composeTestRule.onNodeWithText("Silenzia (invece di Bloccare)").performClick()

        // Click confirm
        composeTestRule.onNodeWithText("Conferma").performClick()

        // Verify dialog is closed
        composeTestRule.onNodeWithText("Aggiungi Numero").assertDoesNotExist()
    }

    @Test
    fun testCancelDialog() {
        composeTestRule.onNodeWithContentDescription("Aggiungi numero").performClick()
        
        // Click cancel
        composeTestRule.onNodeWithText("Annulla").performClick()

        // Verify dialog is closed
        composeTestRule.onNodeWithText("Aggiungi Numero").assertDoesNotExist()
    }

    @Test
    fun testConfirmDisabledWhenEmpty() {
        composeTestRule.onNodeWithContentDescription("Aggiungi numero").performClick()
        
        // Confirm should be disabled because number is empty
        composeTestRule.onNodeWithText("Conferma").assertIsNotEnabled()
        
        // Input text
        composeTestRule.onNodeWithText("Numero di telefono").performTextInput("555")
        
        // Confirm should be enabled now
        composeTestRule.onNodeWithText("Conferma").assertIsEnabled()
        
        // Clear text
        composeTestRule.onNodeWithText("555").performTextClearance()
        
        // Confirm should be disabled again
        composeTestRule.onNodeWithText("Conferma").assertIsNotEnabled()
    }
}
