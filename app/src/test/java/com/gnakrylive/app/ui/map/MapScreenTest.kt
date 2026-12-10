package com.gnakrylive.app.ui.map

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.App
import com.gnakrylive.app.map.MapLayers
import com.gnakrylive.app.testing.WorkManagerRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** L'usager active et masque les couches ; le panneau du bas suit la couche au premier plan. */
@RunWith(AndroidJUnit4::class)
class MapScreenTest {
    @get:Rule(order = 0) val workManager = WorkManagerRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    // Lu à chaque accès : Robolectric crée une nouvelle Application pour chaque test.
    private val app: App get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        app.settings.quartier = "matam-madina"
        app.settings.mapLayers = null
        // ViewModel créé avec l'Application de ce test (la fabrique par défaut garde celle du premier test).
        val vm = MapViewModel(app).apply {
            locate = { 9.548 to -13.645 }
            online = { true }
        }
        compose.setContent { MapScreen(vm) }
    }

    @Test
    fun trafficPanelIsShownFirst() {
        compose.onNodeWithTag("map").assertExists()
        compose.onNodeWithTag("panel-traffic").assertExists()
        compose.onNodeWithText("Bouchon").assertExists()
    }

    @Test
    fun oneTapReportShowsThanksAndAppearsInQueue() {
        compose.onNodeWithTag("report-traffic_jam").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("🚗 Merci ! Signalement envoyé").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(listOf("traffic_jam"), runBlocking { app.db.outbox().reports() }.map { it.type })
    }

    @Test
    fun switchingLayersChangesPanelAndIsRemembered() {
        compose.onNodeWithTag("layer-power").performClick()
        compose.onNodeWithTag("panel-power").assertExists()
        compose.onNodeWithText("Courant coupé").assertExists()

        compose.onNodeWithTag("layer-network").performClick()
        compose.onNodeWithTag("panel-network").assertExists()
        compose.onNodeWithText("📶 Tester mon réseau").assertExists()

        // Nouvel appui sur la couche au premier plan : elle est masquée.
        compose.onNodeWithTag("layer-network").performClick().assertIsNotSelected()
        compose.onNodeWithTag("layer-traffic").assertIsSelected()

        assertEquals(2, MapLayers.decode(app.settings.mapLayers).visible.size)
    }
}
