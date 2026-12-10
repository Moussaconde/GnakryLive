package com.gnakrylive.app.ui.map

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.App
import com.gnakrylive.app.testing.WorkManagerRule
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EditPlacesButtonTest {
    @get:Rule(order = 0) val workManager = WorkManagerRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    private val app: App get() = ApplicationProvider.getApplicationContext()

    @Test
    fun gearOpensEditPlaces() {
        var opened = false
        compose.setContent { MapScreen(MapViewModel(app), onEditPlaces = { opened = true }) }
        compose.onNodeWithTag("edit-places").performClick()
        assertTrue(opened)
    }
}
