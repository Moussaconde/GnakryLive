package com.gnakrylive.app.ui.map

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.App
import com.gnakrylive.app.testing.WorkManagerRule
import com.gnakrylive.app.ui.AppShell
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Onglets du bas : accueil, puis une carte par thème avec sa légende et son gros bouton. */
@RunWith(AndroidJUnit4::class)
class MapScreenTest {
    @get:Rule(order = 0) val workManager = WorkManagerRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    // Lu à chaque accès : Robolectric crée une nouvelle Application pour chaque test.
    private val app: App get() = ApplicationProvider.getApplicationContext()
    private lateinit var vm: MapViewModel

    @Before
    fun setUp() {
        app.settings.quartier = "matam-madina"
        // ViewModel créé avec l'Application de ce test (la fabrique par défaut garde celle du premier test).
        vm = MapViewModel(app).apply {
            locate = { 9.548 to -13.645 }
            online = { true }
        }
        compose.setContent { AppShell(onEditPlaces = {}, vm = vm) }
    }

    @Test
    fun homeShowsMyQuartierTilesAndMap() {
        compose.onNodeWithTag("tab-home").assertIsSelected()
        compose.onNodeWithText("Madina").assertExists()
        compose.onNodeWithTag("tile-traffic").assertExists()
        compose.onNodeWithTag("tile-power").assertExists()
        compose.onNodeWithTag("tile-network").assertExists()
        compose.onNodeWithTag("map").assertExists()
    }

    @Test
    fun tileOpensItsTab() {
        compose.onNodeWithTag("tile-power").performClick()
        compose.onNodeWithTag("tab-power").assertIsSelected()
        compose.onNodeWithTag("panel-power").assertExists()
    }

    @Test
    fun reportFromTrafficTabShowsThanksAndAppearsInQueue() {
        compose.onNodeWithTag("tab-traffic").performClick()
        compose.onNodeWithTag("panel-traffic").assertExists()
        compose.onNodeWithTag("report-open").performClick()
        compose.onNodeWithText("Quel est le problème ?").assertExists()
        compose.onNodeWithTag("report-traffic_jam").performClick()
        // L'écran se ferme tout de suite ; le message s'affiche sur la carte.
        compose.onNodeWithTag("panel-traffic").assertExists()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Merci ! Signalement envoyé").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(listOf("traffic_jam"), runBlocking { app.db.outbox().reports() }.map { it.type })
    }

    @Test
    fun eachTabHasItsPanel() {
        compose.onNodeWithTag("tab-power").performClick()
        compose.onNodeWithTag("panel-power").assertExists()
        compose.onNodeWithTag("report-open").performClick()
        compose.onNodeWithText("Courant coupé").assertExists()
        compose.onNodeWithText("Annuler").performClick()

        compose.onNodeWithTag("tab-network").performClick()
        compose.onNodeWithTag("panel-network").assertExists()
        compose.onNodeWithTag("speedtest-open").performClick()
        compose.onNodeWithTag("speedtest").assertExists()

        // Un onglet ferme l'écran ouvert par-dessus.
        compose.onNodeWithTag("tab-favorites").performClick()
        compose.onNodeWithTag("speedtest").assertDoesNotExist()
        compose.onNodeWithText("Mes favoris").assertExists()
    }

    @Test
    fun alertsListOpensFromTheBell() {
        compose.onNodeWithTag("open-alerts").performClick()
        compose.onNodeWithTag("alerts-list").assertExists()
    }
}
