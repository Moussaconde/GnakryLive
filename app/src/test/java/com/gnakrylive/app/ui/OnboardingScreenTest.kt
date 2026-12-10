package com.gnakrylive.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.App
import com.gnakrylive.app.testing.WorkManagerRule
import com.gnakrylive.app.ui.onboarding.OnboardingScreen
import androidx.work.WorkInfo
import androidx.work.WorkManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Test d'écran : l'usager termine la première ouverture et ses choix sont enregistrés. */
@RunWith(AndroidJUnit4::class)
class OnboardingScreenTest {
    @get:Rule(order = 0) val workManager = WorkManagerRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    @Test
    fun finishingOnboardingSavesQuartierAndConsent() {
        val app = ApplicationProvider.getApplicationContext<App>()
        var done = false
        compose.setContent { OnboardingScreen(onDone = { done = true }) }

        compose.onNodeWithText("Ton quartier").performTextInput("  Kipé ")
        compose.onNodeWithText("Commencer").performScrollTo().assertIsDisplayed().performClick()

        assertTrue(done)
        assertTrue(app.settings.onboarded)
        assertEquals("Kipé", app.settings.quartier)
        assertTrue(app.settings.networkMeasureConsent)
        // La mesure réseau périodique est bien programmée après l'accord.
        val measure = WorkManager.getInstance(app).getWorkInfosForUniqueWork("network-measure").get()
        assertEquals(WorkInfo.State.ENQUEUED, measure.single().state)
    }
}
