package com.gnakrylive.app.ui.onboarding

import android.Manifest
import android.os.Looper
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.App
import com.gnakrylive.app.data.local.Favorite
import com.gnakrylive.app.testing.WorkManagerRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** ⚙️ depuis la carte : modifier quartier, lieux et mesure, ou annuler sans rien changer. */
@RunWith(AndroidJUnit4::class)
class EditPlacesTest {
    @get:Rule(order = 0) val workManager = WorkManagerRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    private val app: App get() = ApplicationProvider.getApplicationContext()
    private var done = false

    @Before
    fun setUp() = runBlocking {
        shadowOf(app).grantPermissions(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS,
        )
        app.settings.onboarded = true
        app.settings.quartier = "matam-madina"
        app.settings.networkMeasureConsent = true
        app.db.favorites().replaceAll(
            listOf(
                Favorite(kind = "home", label = "Madina", lat = null, lon = null, quartier = "matam-madina"),
                Favorite(kind = "work", label = "Mon bureau", lat = null, lon = null, quartier = "ratoma-kipe", alertTraffic = true),
            )
        )
        compose.setContent { EditPlacesScreen(onDone = { done = true }) }
    }

    private fun waitDone() = compose.waitUntil(5_000) {
        shadowOf(Looper.getMainLooper()).idle()
        done
    }

    private fun favorites() = runBlocking { app.db.favorites().list() }.associate { it.kind to it.quartier }

    @Test
    fun startsAtQuartierWithSavedChoices() {
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("quartier-search")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("2. Localisation").assertExists()
        compose.onNodeWithTag("onboarding-next").performClick()
        compose.onNodeWithText("Madina").assertExists()
        compose.onNodeWithText("Kipé").assertExists()
    }

    @Test
    fun unchangedPlaceKeepsItsSettings() {
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("quartier-search")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("onboarding-next").performClick()
        compose.onNodeWithTag("onboarding-next").performClick()
        compose.onNodeWithTag("onboarding-next").performClick()
        waitDone()
        val work = runBlocking { app.db.favorites().list() }.single { it.kind == "work" }
        assertEquals("Mon bureau", work.label)
        assertTrue(work.alertTraffic)
    }

    @Test
    fun backOnFirstStepCancelsWithoutChanges() {
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("back")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("back").performClick()
        waitDone()
        assertEquals(mapOf("home" to "matam-madina", "work" to "ratoma-kipe"), favorites())
        assertEquals("matam-madina", app.settings.quartier)
    }

    @Test
    fun changingQuartierAndStoppingMeasureIsSaved() {
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("quartier-search")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("quartier-search").performTextInput("kipe")
        compose.onNodeWithTag("quartier-list").performScrollToNode(hasTestTag("quartier-ratoma-kipe"))
        compose.onNodeWithTag("quartier-ratoma-kipe").performClick()
        compose.onNodeWithTag("onboarding-next").performClick()
        // La maison reprenait l'ancien quartier : elle suit le nouveau.
        compose.onNodeWithTag("onboarding-next").performClick()
        compose.onNodeWithTag("measure-switch").performScrollTo().performClick()
        compose.onNodeWithTag("onboarding-next").performClick()
        waitDone()

        assertEquals("ratoma-kipe", app.settings.quartier)
        assertEquals(false, app.settings.networkMeasureConsent)
        assertEquals(mapOf("home" to "ratoma-kipe", "work" to "ratoma-kipe"), favorites())
        assertTrue(app.settings.onboarded)
    }
}
