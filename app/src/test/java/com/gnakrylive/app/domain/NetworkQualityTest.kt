package com.gnakrylive.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class NetworkQualityTest {
    private fun state(vararg ops: Pair<String, NetworkScore>, key: String = "madina") =
        LiveState(0, emptyMap(), emptyMap(), emptyList(), mapOf(key to mapOf(*ops)))

    @Test
    fun bestOperatorFirstThenFastest() {
        val s = state(
            "MTN" to NetworkScore(2.5, 50, 900),
            "Orange" to NetworkScore(3.4, 140, 2300),
            "Cellcom" to NetworkScore(2.5, 30, 1500),
            "Inconnu" to NetworkScore(null, 10, null),
        )
        assertEquals(listOf("Orange", "Cellcom", "MTN"), NetworkQuality.forQuartier(s, listOf("madina")).map { it.operator })
    }

    @Test
    fun fallsBackToTheOldFreeTextKey() {
        val s = state("Orange" to NetworkScore(3.0, 5, null), key = "Madina")
        assertEquals(1, NetworkQuality.forQuartier(s, listOf("madina", "Madina")).size)
        assertEquals(0, NetworkQuality.forQuartier(s, listOf(null, "autre")).size)
    }

    @Test
    fun mergesIdAndOldNameKeepingTheRichestEntry() {
        val s = LiveState(0, emptyMap(), emptyMap(), emptyList(), mapOf(
            "madina" to mapOf("MTN" to NetworkScore(2.0, 10, null)),
            "Madina" to mapOf("MTN" to NetworkScore(3.0, 50, null), "Orange" to NetworkScore(3.5, 20, null)),
        ))
        val r = NetworkQuality.forQuartier(s, listOf("madina", "Madina"))
        assertEquals(listOf("Orange" to 3.5, "MTN" to 3.0), r.map { it.operator to it.level })
    }

    @Test
    fun verdictsMatchMapColours() {
        assertEquals(Verdict.GOOD, NetworkQuality.verdict(3.0))
        assertEquals(Verdict.OK, NetworkQuality.verdict(2.0))
        assertEquals(Verdict.POOR, NetworkQuality.verdict(1.9))
    }

    @Test
    fun barsAreRoundedAndClamped() {
        assertEquals("●●●○", NetworkQuality.bars(3.4))
        assertEquals("●●●●", NetworkQuality.bars(3.6))
        assertEquals("○○○○", NetworkQuality.bars(-1.0))
        assertEquals("●●●●", NetworkQuality.bars(9.0))
    }

    @Test
    fun speedVerdictsAndFormat() {
        assertEquals(Verdict.POOR, NetworkQuality.speedVerdict(499))
        assertEquals(Verdict.OK, NetworkQuality.speedVerdict(500))
        assertEquals(Verdict.GOOD, NetworkQuality.speedVerdict(2000))
        assertEquals("850 kb/s", NetworkQuality.formatKbps(850))
        assertEquals("2,3 Mb/s", NetworkQuality.formatKbps(2300))
    }
}
