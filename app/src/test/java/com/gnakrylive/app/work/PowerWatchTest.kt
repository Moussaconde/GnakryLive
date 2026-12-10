package com.gnakrylive.app.work

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.App
import com.gnakrylive.app.data.local.Favorite
import com.gnakrylive.app.domain.PowerStatus
import com.gnakrylive.app.notify.Notifications
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Alerte « 💡 Le courant est revenu » pour les quartiers favoris. */
@RunWith(AndroidJUnit4::class)
class PowerWatchTest {
    private val app: App get() = ApplicationProvider.getApplicationContext()
    private val nm get() = shadowOf(app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
    private val home get() = app.quartiers.all[0]
    private val work get() = app.quartiers.all[1]

    private var answer: Map<String, PowerStatus> = emptyMap()
    private var asked: List<List<String>> = emptyList()
    private val watch get() = PowerWatch(app) { keys -> asked = asked + listOf(keys); answer }

    @Before
    fun setUp() = runBlocking {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Notifications.createChannels(app)
        app.settings.powerSeen = emptyMap()
        app.db.favorites().replaceAll(
            listOf(
                Favorite(kind = "home", label = home.nom, lat = null, lon = null, quartier = home.id),
                Favorite(kind = "work", label = work.nom, lat = null, lon = null, quartier = work.id),
            )
        )
    }

    private fun check() = runBlocking { watch.check() }

    @Test
    fun noAlertTheFirstTimeOnlyRemembers() {
        answer = mapOf(home.id to PowerStatus(true, 1))
        assertEquals(0, check())
        assertEquals(0, nm.allNotifications.size)
        assertEquals(mapOf(home.id to true), app.settings.powerSeen)
        assertEquals(listOf(listOf(home.id, work.id)), asked)
    }

    @Test
    fun alertsWhenPowerComesBackAtHome() {
        answer = mapOf(home.id to PowerStatus(false, 1), work.id to PowerStatus(true, 1))
        check()
        answer = mapOf(home.id to PowerStatus(true, 2), work.id to PowerStatus(true, 1))
        assertEquals(1, check())

        val n = nm.allNotifications.single()
        assertEquals("💡 Le courant est revenu", n.extras.getString("android.title"))
        assertEquals("${home.nom} · 🏠 Maison", n.extras.getString("android.text"))
        assertNotNull(n.contentIntent)

        // Pas de nouvelle alerte tant que le courant reste là.
        assertEquals(0, check())
        assertEquals(1, nm.allNotifications.size)
    }

    @Test
    fun nothingToWatchMeansNoNetworkCall() = runBlocking {
        app.db.favorites().replaceAll(
            listOf(Favorite(kind = "home", label = "x", lat = null, lon = null, quartier = home.id, alertPower = false))
        )
        app.settings.powerSeen = mapOf(home.id to false)
        assertEquals(0, watch.check())
        assertTrue(asked.isEmpty())
        assertEquals(emptyMap<String, Boolean>(), app.settings.powerSeen)
    }

    @Test
    fun withoutNotificationPermissionNothingIsShownButStateIsKept() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        app.settings.powerSeen = mapOf(home.id to false)
        answer = mapOf(home.id to PowerStatus(true, 2))
        check()
        assertEquals(0, nm.allNotifications.size)
        assertEquals(true, app.settings.powerSeen[home.id])
    }

    @Test
    @Config(sdk = [26])
    fun worksOnAndroid8() {
        app.settings.powerSeen = mapOf(work.id to false)
        answer = mapOf(work.id to PowerStatus(true, 2))
        assertEquals(1, check())
        assertEquals("${work.nom} · 💼 Travail", nm.allNotifications.single().extras.getString("android.text"))
        assertNotNull((app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).getNotificationChannel(Notifications.CHANNEL_POWER))
    }
}
