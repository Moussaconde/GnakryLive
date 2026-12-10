package com.gnakrylive.app.ui.map

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.App
import com.gnakrylive.app.domain.Layer
import com.gnakrylive.app.map.MapLayers
import com.gnakrylive.app.network.CellSnapshot
import com.gnakrylive.app.network.SpeedResult
import com.gnakrylive.app.testing.WorkManagerRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Panneau Réseau : note des opérateurs du quartier et test de débit. */
@RunWith(AndroidJUnit4::class)
class NetworkPanelTest {
    @get:Rule(order = 0) val workManager = WorkManagerRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    private val app: App get() = ApplicationProvider.getApplicationContext()
    private lateinit var vm: MapViewModel
    private var now = 10_000_000L
    private var tests = 0

    @Before
    fun setUp() {
        val q = app.quartiers.all[0]
        app.settings.quartier = q.id
        app.settings.networkMeasureConsent = true
        app.settings.lastSpeedTestAt = 0
        app.settings.mapLayers = MapLayers().select(Layer.NETWORK).encode()
        app.settings.lastLiveStateJson = """
            {"network":{"${q.id}":{"MTN GN":{"lvl":1.6,"n":40,"kbps":400},"Orange GN":{"lvl":3.4,"n":140,"kbps":2300}}}}
        """
        vm = MapViewModel(app).apply {
            clock = { now }
            onCellular = { true }
            readCell = { CellSnapshot("Orange GN", "61101", "4G", -90, 3) }
            speedTest = { tests++; SpeedResult(downKbps = 2300, latencyMs = 80) }
        }
        compose.setContent { SpeedTestScreen(vm, onBack = {}) }
    }

    private fun waitOutcome() = compose.waitUntil(5_000) {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        vm.speed.value.outcome != null
    }

    private fun measurements() = runBlocking { app.db.measurements().batch() }

    @Test
    fun showsOperatorsBestFirst() {
        compose.onNodeWithText("Réseau à ${app.quartiers.all[0].nom} (7 derniers jours)").assertExists()
        compose.onNodeWithTag("operator-Orange GN").assertExists()
        compose.onNodeWithText("Bon · 2,3 Mb/s").assertExists()
        compose.onNodeWithText("Faible · 400 kb/s").assertExists()
        assertEquals(listOf("Orange GN", "MTN GN"), vm.networkHere.value.map { it.operator })
    }

    @Test
    fun speedTestOnMobileIsShownAndShared() {
        compose.onNodeWithTag("speedtest").performClick()
        waitOutcome()
        compose.onNodeWithText("Orange GN · 4G · 2,3 Mb/s — Rapide").assertExists()
        val m = measurements().single()
        assertEquals(2300, m.downKbps)
        assertEquals("Orange GN", m.operatorName)
        assertEquals(now, app.settings.lastSpeedTestAt)
    }

    @Test
    fun wifiResultIsNotShared() {
        vm.onCellular = { false }
        compose.onNodeWithTag("speedtest").performClick()
        waitOutcome()
        compose.onNodeWithText("Wi-Fi · 2,3 Mb/s — Rapide (non partagé)").assertExists()
        assertTrue(measurements().isEmpty())
    }

    @Test
    fun withoutConsentResultIsNotShared() {
        app.settings.networkMeasureConsent = false
        compose.onNodeWithTag("speedtest").performClick()
        waitOutcome()
        assertTrue(measurements().isEmpty())
    }

    @Test
    fun secondTestWithinTenMinutesIsRefused() {
        compose.onNodeWithTag("speedtest").performClick()
        waitOutcome()
        now += 3 * 60_000
        compose.onNodeWithTag("speedtest").performClick()
        compose.onNodeWithText("Réessaie dans 7 min", substring = true).assertExists()
        assertEquals(1, tests)
        now += 7 * 60_000
        compose.onNodeWithTag("speedtest").performClick()
        compose.waitUntil(5_000) { tests == 2 }
    }

    @Test
    fun failedTestStillCountsBecauseDataWasUsed() {
        vm.speedTest = { tests++; null }
        compose.onNodeWithTag("speedtest").performClick()
        waitOutcome()
        compose.onNodeWithText("Test indisponible pour le moment").assertExists()
        assertEquals(now, app.settings.lastSpeedTestAt)
        compose.onNodeWithTag("speedtest").performClick()
        compose.onNodeWithText("Réessaie dans 10 min", substring = true).assertExists()
        assertEquals(1, tests)
    }

    @Test
    fun emptyQuartierSaysSo() {
        app.settings.lastLiveStateJson = "{}"
        val fresh = MapViewModel(app)
        assertTrue(fresh.networkHere.value.isEmpty())
    }
}
