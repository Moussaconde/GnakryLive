package com.gnakrylive.app.ui.onboarding

import android.Manifest
import android.os.Looper
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.gnakrylive.app.App
import com.gnakrylive.app.testing.WorkManagerRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Parcours complet de la première ouverture, comme un usager, sur Android 8 et Android 15. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [26, 35])
class OnboardingScreenTest {
    @get:Rule(order = 0) val workManager = WorkManagerRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    // Lu à chaque accès : Robolectric crée une nouvelle Application pour chaque test.
    private val app: App get() = ApplicationProvider.getApplicationContext()
    private var done = false

    @Before
    fun setUp() {
        // Permissions déjà accordées -> pas de fenêtre système pendant le test.
        shadowOf(app).grantPermissions(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS,
        )
        compose.setContent { OnboardingScreen(onDone = { done = true }) }
    }

    private fun pickQuartier(search: String, id: String) {
        compose.onNodeWithTag("quartier-search").performTextInput(search)
        compose.onNodeWithTag("quartier-list").performScrollToNode(hasTestTag("quartier-$id"))
        compose.onNodeWithTag("quartier-$id").performClick()
    }

    /** Le résultat de la demande de permission est livré via le fil principal : on le laisse tourner. */
    private fun finishAndWait() {
        compose.waitUntil(5_000) {
            shadowOf(Looper.getMainLooper()).idle()
            done
        }
    }

    @Test
    fun fullOnboardingSavesEverything() {
        compose.onNodeWithText("Étape 1 sur 4").assertExists()
        compose.onNodeWithText("Continuer").performClick()

        // Quartier : impossible de continuer sans choisir.
        compose.onNodeWithText("Continuer").assertIsNotEnabled()
        pickQuartier("madina", "matam-madina")
        compose.onNodeWithText("Continuer").assertIsEnabled().performClick()

        // Favoris : la maison est pré-remplie, on ajoute le travail à Kipé.
        compose.onNodeWithText("Madina").assertExists()
        compose.onNodeWithTag("favorite-work").performClick()
        pickQuartier("kipe", "ratoma-kipe")
        compose.onNodeWithText("Kipé").assertExists()
        compose.onNodeWithText("Continuer").performClick()

        // Mesure réseau refusée.
        compose.onNodeWithTag("measure-switch").performClick()
        compose.onNodeWithText("Commencer").performClick()
        finishAndWait()

        assertTrue(app.settings.onboarded)
        assertEquals("matam-madina", app.settings.quartier)
        assertFalse(app.settings.networkMeasureConsent)
        val favorites = runBlocking { app.db.favorites().list() }.associate { it.kind to it.quartier }
        assertEquals(mapOf("home" to "matam-madina", "work" to "ratoma-kipe"), favorites)
        val measure = WorkManager.getInstance(app).getWorkInfosForUniqueWork("network-measure").get()
        assertTrue(measure.none { it.state == WorkInfo.State.ENQUEUED })
    }

    @Test
    fun consentSchedulesNetworkMeasure() {
        compose.onNodeWithText("Continuer").performClick()
        pickQuartier("kipe", "ratoma-kipe")
        compose.onNodeWithText("Continuer").performClick()
        compose.onNodeWithText("Continuer").performClick()
        compose.onNodeWithText("Commencer").performClick()
        finishAndWait()

        assertTrue(app.settings.networkMeasureConsent)
        val measure = WorkManager.getInstance(app).getWorkInfosForUniqueWork("network-measure").get()
        assertEquals(WorkInfo.State.ENQUEUED, measure.single().state)
    }

    @Test
    fun backButtonReturnsToPreviousStep() {
        compose.onNodeWithText("Continuer").performClick()
        compose.onNodeWithText("Étape 2 sur 4").assertExists()
        compose.onNodeWithText("Retour").performClick()
        compose.onNodeWithText("Étape 1 sur 4").assertExists()
    }
}
