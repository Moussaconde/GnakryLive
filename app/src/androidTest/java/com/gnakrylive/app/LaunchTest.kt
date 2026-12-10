package com.gnakrylive.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Test sur un vrai Android (émulateur Android 8 en CI) : l'appli démarre
 * et affiche l'écran de première ouverture.
 */
@RunWith(AndroidJUnit4::class)
class LaunchTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun appStartsOnWelcomeScreen() {
        compose.onNodeWithText("Commencer").assertExists()
        compose.onNodeWithText("📍 Bienvenue").assertIsDisplayed()
    }
}
