package com.gnakrylive.app.ui.onboarding

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.App
import com.gnakrylive.app.domain.FavoriteKind
import com.gnakrylive.app.testing.WorkManagerRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingSaverTest {
    @get:Rule val workManager = WorkManagerRule()
    // Lu à chaque accès : Robolectric crée une nouvelle Application pour chaque test.
    private val app: App get() = ApplicationProvider.getApplicationContext()

    @Test
    fun unknownFavoriteFallsBackToChosenQuartierAsHome() = runTest {
        val state = OnboardingState(
            quartierId = "matam-madina",
            favorites = mapOf(FavoriteKind.WORK to "quartier-disparu"),
            measureConsent = false,
        )
        OnboardingSaver(app).save(state)
        val favs = app.db.favorites().list()
        assertEquals(listOf("home" to "matam-madina"), favs.map { it.kind to it.quartier })
        assertEquals("Madina", favs.single().label)
        assertTrue(app.settings.onboarded)
    }
}
