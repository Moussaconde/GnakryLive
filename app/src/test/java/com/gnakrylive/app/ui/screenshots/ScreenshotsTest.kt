package com.gnakrylive.app.ui.screenshots

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.App
import com.gnakrylive.app.data.local.Favorite
import com.gnakrylive.app.network.CellSnapshot
import com.gnakrylive.app.network.SpeedResult
import com.gnakrylive.app.testing.WorkManagerRule
import com.gnakrylive.app.ui.AppShell
import com.gnakrylive.app.ui.Tab
import com.gnakrylive.app.ui.map.MapViewModel
import com.gnakrylive.app.ui.map.SpeedTestScreen
import com.gnakrylive.app.ui.onboarding.OnboardingScreen
import com.gnakrylive.app.ui.theme.AppTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Captures de chaque écran (téléphone 392 × 850 dp), pour relire l'interface sans téléphone.
 * Lancées seulement à la demande : CED_SCREENSHOTS=dossier ./gradlew testDebugUnitTest --tests '*ScreenshotsTest'
 * (la carte reste grise : pas de tuiles sans réseau pendant les tests).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h850dp-xxhdpi")
class ScreenshotsTest {
    @get:Rule(order = 0) val workManager = WorkManagerRule()
    @get:Rule(order = 1) val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val app: App get() = ApplicationProvider.getApplicationContext()
    private val out = System.getenv("CED_SCREENSHOTS")?.let(::File)

    @Before
    fun setUp() {
        assumeTrue(out != null)
        out!!.mkdirs()
        app.settings.onboarded = true
        app.settings.quartier = "matam-madina"
        app.settings.networkMeasureConsent = true
        app.settings.lastLiveStateJson = """
            {"power":{"matam-madina":{"s":"on","since":${System.currentTimeMillis() / 1000 - 2 * 3600}},
                      "ratoma-kipe":{"s":"off","since":${System.currentTimeMillis() / 1000 - 40 * 60}}},
             "reports":[{"id":1,"type":"traffic_jam","lat":9.58,"lon":-13.64,"ok":true},
                        {"id":2,"type":"accident","lat":9.59,"lon":-13.63,"ok":false},
                        {"id":3,"type":"flooded","lat":9.54,"lon":-13.645,"ok":true},
                        {"id":4,"type":"police","lat":9.519,"lon":-13.694,"ok":false}],
             "network":{"matam-madina":{"Orange GN":{"lvl":3.4,"n":140,"kbps":5300},"MTN GN":{"lvl":2.6,"n":80,"kbps":1800},"Cellcom":{"lvl":1.4,"n":20,"kbps":350}}}}
        """
        runBlocking {
            app.db.favorites().replaceAll(
                listOf(
                    Favorite(kind = "home", label = "Madina", lat = 9.548, lon = -13.645, quartier = "matam-madina"),
                    Favorite(kind = "work", label = "Kipé", lat = 9.61, lon = -13.66, quartier = "ratoma-kipe"),
                    Favorite(kind = "shop", label = "Bonfi", lat = 9.54, lon = -13.645, quartier = "matam-bonfi", alertPower = false),
                )
            )
        }
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        // Rendu logiciel de la fenêtre (PixelCopy n'existe pas sous Robolectric).
        val view = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bmp))
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun content(c: @Composable () -> Unit) = compose.setContent { AppTheme { c() } }

    private fun vm() = MapViewModel(app).apply {
        clock = { 10_000_000L }
        onCellular = { true }
        readCell = { CellSnapshot("Orange GN", "61101", "4G", -90, 3) }
        speedTest = { SpeedResult(downKbps = 5300, latencyMs = 48) }
    }

    @Test
    fun onboarding() {
        app.settings.onboarded = false
        app.settings.quartier = null
        content { OnboardingScreen(onDone = {}) }
        shot("01-presentation")
        compose.onNodeWithTag("splash-start").performClick()
        shot("02-etape1-bienvenue")
        compose.onNodeWithTag("onboarding-next").performClick()
        compose.onNodeWithTag("quartier-search").performTextInput("madina")
        compose.onNodeWithTag("quartier-matam-madina").performClick()
        shot("03-etape2-quartier")
        compose.onNodeWithTag("onboarding-next").performClick()
        shot("04-etape3-favoris")
        compose.onNodeWithTag("onboarding-next").performClick()
        shot("05-etape4-mesure")
        compose.onNodeWithTag("measure-accept").performScrollTo().performClick()
        shot("06-etape5-pret")
    }

    @Test
    fun home() {
        content { AppShell({}, vm()) }
        shot("10-accueil")
        compose.onNodeWithTag("open-alerts").performClick()
        shot("11-alertes")
    }

    @Test
    fun traffic() {
        val vm = vm()
        content { AppShell({}, vm, Tab.TRAFFIC) }
        shot("20-trafic-carte")
        compose.onNodeWithTag("report-open").performClick()
        shot("21-trafic-signaler")
        compose.onNodeWithTag("back").performClick()
        compose.runOnIdle { vm.selectReport(1) }
        shot("22-trafic-detail-confirmer")
    }

    @Test
    fun power() {
        content { AppShell({}, vm(), Tab.POWER) }
        shot("30-courant-carte")
        compose.onNodeWithTag("report-open").performClick()
        shot("31-courant-signaler")
    }

    @Test
    fun network() {
        content { AppShell({}, vm(), Tab.NETWORK) }
        shot("40-reseau-carte")
    }

    @Test
    fun speedTest() {
        val vm = vm()
        content { SpeedTestScreen(vm, onBack = {}) }
        compose.onNodeWithTag("speedtest").performClick()
        compose.waitUntil(5_000) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            vm.speed.value.outcome != null
        }
        shot("41-reseau-test-debit")
    }

    @Test
    fun favoritesAndSettings() {
        content { AppShell({}, vm(), Tab.FAVORITES) }
        shot("50-favoris")
        compose.onNodeWithTag("place-work").performClick()
        shot("51-favori-alertes")
        compose.onNodeWithTag("tab-home").performClick()
        compose.onNodeWithTag("open-settings").performClick()
        shot("52-reglages")
    }
}
