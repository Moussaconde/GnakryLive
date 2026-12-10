package com.gnakrylive.app.domain

import com.gnakrylive.app.data.local.Favorite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerAlertsTest {
    private fun fav(kind: String, q: String?, alert: Boolean = true) =
        Favorite(kind = kind, label = q ?: "", lat = null, lon = null, quartier = q, alertPower = alert)

    private val now = 1_796_900_000_000L
    private val fresh = now / 1000 - 60

    @Test
    fun watchesOnlyFavoritesWithPowerAlertOnce() {
        val favs = listOf(fav("home", "a"), fav("work", "a"), fav("shop", "b", alert = false), fav("home", null), fav("work", " "))
        assertEquals(listOf("a"), PowerAlerts.watched(favs))
        assertEquals(setOf("power_a"), PowerAlerts.topics(favs))
    }

    @Test
    fun watchesAtMostTenQuartiers() {
        assertEquals(10, PowerAlerts.topics((1..15).map { fav("home", "q$it") }).size)
    }

    @Test
    fun topicNamesAreValidForFcm() {
        assertEquals("power_ratoma-kipe", PowerAlerts.topic("ratoma-kipe"))
        assertEquals("power_Kip__Centre", PowerAlerts.topic("Kipé Centre"))
    }

    @Test
    fun recipientsAreMyFavoritesInThatQuartier() {
        val favs = listOf(fav("home", "a"), fav("work", "a"), fav("shop", "b"), fav("work", "a", alert = false).copy(kind = "shop"))
        assertEquals(listOf("home", "work"), PowerAlerts.recipients("a", fresh, now, favs).map { it.kind })
    }

    @Test
    fun staleOrForeignPushesAreIgnored() {
        val favs = listOf(fav("home", "a"))
        assertTrue(PowerAlerts.recipients("b", fresh, now, favs).isEmpty())
        assertTrue(PowerAlerts.recipients(null, fresh, now, favs).isEmpty())
        assertTrue(PowerAlerts.recipients("a", null, now, favs).isEmpty())
        assertTrue(PowerAlerts.recipients("a", now / 1000 - 3 * 3600, now, favs).isEmpty())
    }
}
