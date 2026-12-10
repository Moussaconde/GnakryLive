package com.gnakrylive.app.domain

import com.gnakrylive.app.data.local.Favorite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerAlertsTest {
    private fun fav(kind: String, q: String?, alert: Boolean = true) =
        Favorite(kind = kind, label = q ?: "", lat = null, lon = null, quartier = q, alertPower = alert)

    private val on = PowerStatus(true, 100)
    private val off = PowerStatus(false, 100)

    @Test
    fun watchesOnlyFavoritesWithPowerAlertOnce() {
        val favs = listOf(fav("home", "a"), fav("work", "a"), fav("shop", "b", alert = false), fav("home", null), fav("work", " "))
        assertEquals(listOf("a"), PowerAlerts.watched(favs))
    }

    @Test
    fun watchesAtMostTenQuartiers() {
        assertEquals(10, PowerAlerts.watched((1..15).map { fav("home", "q$it") }).size)
    }

    @Test
    fun alertsOnlyWhenPowerComesBack() {
        val favs = listOf(fav("home", "a"), fav("work", "b"), fav("shop", "c"), fav("home", "d"))
        val seen = mapOf("a" to false, "b" to true, "c" to false)
        val now = mapOf("a" to on, "b" to on, "c" to off, "d" to on)
        val alerts = PowerAlerts.changes(seen, now, favs)
        // a : coupé -> revenu ; b : déjà là ; c : toujours coupé ; d : jamais vu (pas d'alerte au premier passage)
        assertEquals(listOf("a"), alerts.map { it.quartierId })
        assertEquals(listOf("home"), alerts.single().favorites.map { it.kind })
    }

    @Test
    fun groupsFavoritesOfTheSameQuartier() {
        val favs = listOf(fav("home", "a"), fav("work", "a"))
        val alerts = PowerAlerts.changes(mapOf("a" to false), mapOf("a" to on), favs)
        assertEquals(listOf("home", "work"), alerts.single().favorites.map { it.kind })
    }

    @Test
    fun noInfoIsNotAnAlert() {
        assertTrue(PowerAlerts.changes(mapOf("a" to false), emptyMap(), listOf(fav("home", "a"))).isEmpty())
    }

    @Test
    fun remembersLastKnownStateAndForgetsUnwatched() {
        val favs = listOf(fav("home", "a"), fav("work", "b"))
        val seen = mapOf("a" to false, "b" to true, "old" to false)
        // a revient, b n'a plus d'info récente (on garde « allumé »), old n'est plus surveillé.
        assertEquals(mapOf("a" to true, "b" to true), PowerAlerts.remember(seen, mapOf("a" to on), favs))
    }
}
