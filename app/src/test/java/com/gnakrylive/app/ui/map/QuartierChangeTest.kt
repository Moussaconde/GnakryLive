package com.gnakrylive.app.ui.map

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.App
import com.gnakrylive.app.testing.WorkManagerRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Après un changement de quartier depuis ⚙️, la carte rouverte suit le nouveau quartier sans attendre le réseau. */
@RunWith(AndroidJUnit4::class)
class QuartierChangeTest {
    @get:Rule val workManager = WorkManagerRule()
    private val app: App get() = ApplicationProvider.getApplicationContext()

    @Test
    fun reopeningTheMapFollowsTheNewQuartier() {
        val (a, b) = app.quartiers.all.take(2)
        app.settings.quartier = a.id
        app.settings.lastLiveStateJson = """
            {"power":{"${b.id}":{"s":"off","since":1796900000}},
             "network":{"${b.id}":{"Orange GN":{"lvl":3.0,"n":10,"kbps":1000}}}}
        """
        val vm = MapViewModel(app)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(a.nom, vm.powerHere.value?.quartier)
        assertEquals(emptyList<Any>(), vm.networkHere.value)

        app.settings.quartier = b.id // enregistré depuis ⚙️ Mes lieux
        vm.stopRefreshing()
        vm.startRefreshing()          // la carte est rouverte
        vm.stopRefreshing()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

        assertEquals(b.nom, vm.quartierName)
        assertEquals(b.nom, vm.powerHere.value?.quartier)
        assertEquals(false, vm.powerHere.value?.status?.on)
        assertEquals(listOf("Orange GN"), vm.networkHere.value.map { it.operator })
    }
}
