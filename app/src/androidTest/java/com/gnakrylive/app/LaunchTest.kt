package com.gnakrylive.app

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

/**
 * Test sur un vrai Android (émulateur Android 8 en CI) : l'appli démarre
 * et affiche l'écran de première ouverture.
 */
@RunWith(AndroidJUnit4::class)
class LaunchTest {
    /** Repart d'une appli jamais ouverte, même sur un téléphone de développeur. */
    @get:Rule(order = 0) val freshInstall = object : ExternalResource() {
        override fun before() {
            ApplicationProvider.getApplicationContext<Context>()
                .getSharedPreferences("settings", Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun appStartsOnWelcomeScreen() {
        compose.onNodeWithText("Commencer").assertIsDisplayed()
        compose.onNodeWithText("Commencer").performClick()
        compose.onNodeWithText("1. Bienvenue").assertIsDisplayed()
    }
}
