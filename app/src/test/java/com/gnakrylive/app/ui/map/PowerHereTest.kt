package com.gnakrylive.app.ui.map

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.App
import com.gnakrylive.app.domain.Layer
import com.gnakrylive.app.map.MapLayers
import com.gnakrylive.app.testing.WorkManagerRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.TimeZone

/** Panneau « Courant » : l'état de mon quartier en une ligne. */
@RunWith(AndroidJUnit4::class)
class PowerHereTest {
    @get:Rule(order = 0) val workManager = WorkManagerRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    private val app: App get() = ApplicationProvider.getApplicationContext()
    private val utc = TimeZone.getTimeZone("UTC") // heure de Conakry

    private fun show(powerJson: String) {
        val q = app.quartiers.all[0]
        app.settings.quartier = q.id
        app.settings.mapLayers = MapLayers().select(Layer.POWER).encode()
        app.settings.lastLiveStateJson = """{"power":{$powerJson}}""".replace("QID", q.id)
        compose.setContent { com.gnakrylive.app.ui.AppShell({}, MapViewModel(app), com.gnakrylive.app.ui.Tab.POWER) }
    }

    @Test
    fun showsPowerCutInMyQuartier() {
        show(""""QID":{"s":"off","since":1796900000}""")
        compose.onNodeWithTag("power-here").assertExists()
        compose.onNodeWithText("Courant coupé à ${app.quartiers.all[0].nom} depuis", substring = true).assertExists()
    }

    @Test
    fun showsPowerBack() {
        show(""""QID":{"s":"on","since":1796900000}""")
        compose.onNodeWithText("Courant présent à ${app.quartiers.all[0].nom} depuis", substring = true).assertExists()
    }

    @Test
    fun unknownTimeIsNotShownAs1970() {
        show(""""QID":{"s":"off"}""")
        compose.onNodeWithText("Courant coupé à ${app.quartiers.all[0].nom}").assertExists()
    }

    @Test
    fun findsStatusStoredUnderTheOldFreeTextName() {
        val q = app.quartiers.all[0]
        app.settings.quartier = q.nom
        app.settings.mapLayers = MapLayers().select(Layer.POWER).encode()
        app.settings.lastLiveStateJson = """{"power":{"${q.nom}":{"s":"off","since":1796900000}}}"""
        compose.setContent { com.gnakrylive.app.ui.AppShell({}, MapViewModel(app), com.gnakrylive.app.ui.Tab.POWER) }
        compose.onNodeWithText("Courant coupé à ${q.nom} depuis", substring = true).assertExists()
    }

    @Test
    fun saysWhenThereIsNoInfo() {
        show("")
        compose.onNodeWithText("Pas encore d'info sur le courant à ${app.quartiers.all[0].nom}").assertExists()
    }

    @Test
    fun formatsTimeOfDayOrDate() {
        val since = 1796900000L // 10/12/2026 10:53 UTC
        assertEquals("10:53", formatSince(since, now = since * 1000 + 3_600_000, zone = utc))
        assertEquals("10/12 10:53", formatSince(since, now = since * 1000 + 24 * 3_600_000, zone = utc))
    }
}
