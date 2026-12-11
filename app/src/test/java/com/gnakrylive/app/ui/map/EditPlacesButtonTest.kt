package com.gnakrylive.app.ui.map

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.App
import com.gnakrylive.app.testing.WorkManagerRule
import com.gnakrylive.app.ui.AppShell
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** « Mon quartier et mes lieux » s'ouvre depuis l'en-tête de l'accueil, les réglages et les favoris. */
@RunWith(AndroidJUnit4::class)
class EditPlacesButtonTest {
    @get:Rule(order = 0) val workManager = WorkManagerRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    private val app: App get() = ApplicationProvider.getApplicationContext()

    @Test
    fun headerSettingsAndFavoritesOpenEditPlaces() {
        var opened = 0
        compose.setContent { AppShell(onEditPlaces = { opened++ }, vm = MapViewModel(app)) }
        compose.onNodeWithTag("edit-places").performClick()
        compose.onNodeWithTag("open-settings").performClick()
        compose.onNodeWithTag("settings-places").performClick()
        compose.onNodeWithTag("tab-favorites").performClick()
        compose.onNodeWithTag("favorites-edit").performClick()
        assertEquals(3, opened)
    }
}
