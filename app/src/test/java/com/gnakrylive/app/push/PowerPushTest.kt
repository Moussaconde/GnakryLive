package com.gnakrylive.app.push

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.App
import com.gnakrylive.app.data.local.Favorite
import com.gnakrylive.app.notify.Notifications
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** « 💡 Le courant est revenu » : message push reçu -> notification ; abonnements aux sujets. */
@RunWith(AndroidJUnit4::class)
class PowerPushTest {
    private val app: App get() = ApplicationProvider.getApplicationContext()
    private val manager get() = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val shown get() = shadowOf(manager).allNotifications
    private val home get() = app.quartiers.all[0]
    private val work get() = app.quartiers.all[1]
    private val now = 1_796_900_000_000L

    private fun msg(q: String, sinceSec: Long = now / 1000 - 60) =
        mapOf("type" to "power_on", "q" to q, "since" to sinceSec.toString())

    private fun handle(data: Map<String, String>) = runBlocking { PowerPush.handle(app, data, now) }

    @Before
    fun setUp() = runBlocking {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Notifications.createChannels(app)
        app.settings.pushTopics = emptySet()
        app.db.favorites().replaceAll(
            listOf(
                Favorite(kind = "home", label = home.nom, lat = null, lon = null, quartier = home.id),
                Favorite(kind = "work", label = work.nom, lat = null, lon = null, quartier = work.id),
                Favorite(kind = "shop", label = work.nom, lat = null, lon = null, quartier = work.id, alertPower = false),
            )
        )
    }

    @Test
    fun powerBackAtHomeShowsANotification() {
        assertTrue(handle(msg(home.id)))
        val n = shown.single()
        assertEquals("💡 Le courant est revenu", n.extras.getString("android.title"))
        assertEquals("${home.nom} · 🏠 Maison", n.extras.getString("android.text"))
        assertNotNull(n.contentIntent)
    }

    @Test
    fun onlyFavoritesWithAlertAreListed() {
        handle(msg(work.id))
        assertEquals("${work.nom} · 💼 Travail", shown.single().extras.getString("android.text"))
    }

    @Test
    fun foreignStaleOrUnknownMessagesAreIgnored() {
        assertFalse(handle(msg(app.quartiers.all[2].id)))
        assertFalse(handle(msg(home.id, sinceSec = now / 1000 - 3 * 3600)))
        assertFalse(handle(mapOf("type" to "autre", "q" to home.id)))
        assertFalse(handle(mapOf("type" to "power_on", "q" to home.id))) // sans heure
        assertEquals(0, shown.size)
    }

    @Test
    fun withoutPermissionNothingIsShown() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(handle(msg(home.id)))
        assertEquals(0, shown.size)
    }

    @Test
    @Config(sdk = [26])
    fun worksOnAndroid8() {
        assertTrue(handle(msg(home.id)))
        assertNotNull(manager.getNotificationChannel(Notifications.CHANNEL_POWER))
    }

    @Test
    fun topicsFollowFavorites() = runBlocking {
        val calls = mutableListOf<String>()
        val client = object : TopicClient {
            override fun subscribe(topic: String) { calls += "+$topic" }
            override fun unsubscribe(topic: String) { calls += "-$topic" }
        }
        Push.syncTopics(app.settings, { app.db.favorites().list() }, client)
        assertEquals(setOf("+power_${home.id}", "+power_${work.id}"), calls.toSet())
        assertEquals(setOf("power_${home.id}", "power_${work.id}"), app.settings.pushTopics)

        // Le travail n'est plus un favori : désabonnement, la maison reste (pas de nouvel appel).
        calls.clear()
        app.db.favorites().replaceAll(listOf(Favorite(kind = "home", label = "", lat = null, lon = null, quartier = home.id)))
        Push.syncTopics(app.settings, { app.db.favorites().list() }, client)
        assertEquals(listOf("-power_${work.id}"), calls)
        assertEquals(setOf("power_${home.id}"), app.settings.pushTopics)
    }

    @Test
    fun newTokenResubscribesEverything() = runBlocking {
        val calls = mutableListOf<String>()
        val client = object : TopicClient {
            override fun subscribe(topic: String) { calls += "+$topic" }
            override fun unsubscribe(topic: String) { calls += "-$topic" }
        }
        Push.syncTopics(app.settings, { app.db.favorites().list() }, client)
        calls.clear()
        Push.syncTopics(app.settings, { app.db.favorites().list() }, client, reset = true)
        assertEquals(setOf("+power_${home.id}", "+power_${work.id}"), calls.toSet())
    }

    @Test
    fun pushIsOffWhenFirebaseIsNotConfigured() {
        // Les tests sont compilés sans les variables Firebase (voir android.yml).
        org.junit.Assume.assumeFalse(Push.isConfigured)
        assertFalse(Push.init(app))
    }
}
