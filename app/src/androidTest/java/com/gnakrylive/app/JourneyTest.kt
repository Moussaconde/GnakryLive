package com.gnakrylive.app

import android.Manifest
import android.content.Context
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

/**
 * Parcours complet sur un vrai Android 8 (émulateur en CI), comme un nouvel usager :
 * position simulée à Kipé par la CI (adb emu geo fix), première ouverture -> carte -> signalement « courant coupé » (mis en file, pas de serveur en test)
 * -> test de débit -> ⚙️ Mes lieux -> retour à la carte.
 */
@RunWith(AndroidJUnit4::class)
class JourneyTest {
    @get:Rule(order = 0) val freshInstall = object : ExternalResource() {
        override fun before() {
            val context = ApplicationProvider.getApplicationContext<Context>()
            context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().clear().commit()
            // Base vidée et non supprimée : l'appli (même processus que LaunchTest) la garde ouverte.
            (context.applicationContext as App).db.clearAllTables()
        }
    }

    /** Pas de fenêtre système de permission pendant le parcours. */
    @get:Rule(order = 1) val permissions: GrantPermissionRule =
        GrantPermissionRule.grant(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)

    @get:Rule(order = 2) val compose = createAndroidComposeRule<MainActivity>()

    private fun waitFor(text: String, substring: Boolean = false) = compose.waitUntil(20_000) {
        compose.onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForTag(tag: String) = compose.waitUntil(20_000) {
        compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun newUserJourney() {
        // 1. Première ouverture : quartier Kipé, maison pré-remplie, mesure acceptée.
        compose.onNodeWithTag("splash-start").performClick()
        compose.onNodeWithTag("onboarding-next").performClick()
        compose.onNodeWithTag("quartier-search").performTextInput("kipe")
        compose.onNodeWithTag("quartier-list").performScrollToNode(hasTestTag("quartier-ratoma-kipe"))
        compose.onNodeWithTag("quartier-ratoma-kipe").performClick()
        compose.onNodeWithTag("onboarding-next").performClick()
        compose.onNodeWithTag("onboarding-next").performClick()
        compose.onNodeWithTag("measure-accept").performScrollTo().performClick()
        compose.onNodeWithTag("onboarding-next").performClick()

        // 2. Accueil : mon quartier, 3 tuiles, la carte.
        waitForTag("map")
        compose.onNodeWithTag("tile-traffic").assertExists()

        // 3. Courant coupé en un geste : gardé en file d'attente (pas de serveur pendant le test).
        compose.onNodeWithTag("tab-power").performClick()
        compose.onNodeWithTag("report-open").performClick()
        compose.onNodeWithTag("report-power_off").performClick()
        waitFor("1 en attente d'envoi")

        // 4. Test de débit : indisponible sans serveur de test, mais l'appli répond.
        compose.onNodeWithTag("tab-network").performClick()
        compose.onNodeWithTag("speedtest-open").performClick()
        waitForTag("speedtest")
        compose.onNodeWithTag("speedtest").performClick()
        waitForTag("speedtest-result")

        // 5. Mon quartier et mes lieux depuis l'accueil, puis retour sans rien changer.
        compose.onNodeWithTag("tab-home").performClick()
        compose.onNodeWithTag("edit-places").performClick()
        waitFor("2. Localisation")
        compose.onNodeWithTag("back").performClick()
        waitForTag("map")
        compose.onNodeWithTag("tab-power").performClick()
        compose.onNodeWithText("1 en attente d'envoi").assertExists()
    }
}
