package com.gnakrylive.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuartierCatalogTest {
    private val kipe = Quartier("ratoma-kipe", "Kipé", "Ratoma", 9.61, -13.66)
    private val kaporo = Quartier("ratoma-kaporo", "Kaporo", "Ratoma", 9.63, -13.665)
    private val madina = Quartier("matam-madina", "Madina", "Matam", 9.548, -13.645)
    private val dar = Quartier("ratoma-dar-es-salam", "Dar-es-Salam", "Ratoma", 9.585, -13.625)
    private val catalog = QuartierCatalog(listOf(madina, kipe, kaporo, dar))

    @Test
    fun normalizeIgnoresAccentsCaseAndDashes() {
        assertEquals("kipe", QuartierCatalog.normalize("  KIPÉ "))
        assertEquals("dar es salam", QuartierCatalog.normalize("Dar-es-Salam"))
    }

    @Test
    fun searchWithoutAccentFindsQuartier() {
        assertEquals(listOf(kipe), catalog.search("kipe"))
    }

    @Test
    fun searchRanksPrefixBeforeContains() {
        // « ka » : Kaporo commence par « ka », Dar-es-Salam ne le contient pas, Madina non plus.
        assertEquals(listOf(kaporo), catalog.search("ka"))
        // « a » : préfixe d'aucun nom sauf… aucun ; tous ceux qui contiennent « a » viennent ensuite, triés par nom.
        assertEquals(listOf("Dar-es-Salam", "Kaporo", "Madina"), catalog.search("a").map { it.nom })
    }

    @Test
    fun searchByCommune() {
        assertEquals(listOf(madina), catalog.search("matam"))
    }

    @Test
    fun emptySearchListsEverythingByCommuneThenName() {
        assertEquals(listOf("Madina", "Dar-es-Salam", "Kaporo", "Kipé"), catalog.search(" ").map { it.nom })
    }

    @Test
    fun resolveAcceptsIdOrFreeText() {
        assertEquals(kipe, catalog.resolve("ratoma-kipe"))
        assertEquals(kipe, catalog.resolve("kipe"))
        assertNull(catalog.resolve("Paris"))
        assertNull(catalog.resolve(null))
    }

    @Test
    fun nearestPicksClosestCentre() {
        assertEquals(kipe, catalog.nearest(9.612, -13.659))
        assertEquals(madina, catalog.nearest(9.549, -13.646))
    }

    @Test
    fun nearestIsNullOutsideConakry() {
        assertNull(catalog.nearest(14.69, -17.44)) // Dakar
    }

    @Test
    fun distanceIsRoughlyCorrect() {
        // 0,01° de latitude ≈ 1,11 km
        val d = QuartierCatalog.distanceKm(9.60, -13.62, 9.61, -13.62)
        assertTrue("distance = $d", d in 1.10..1.12)
    }
}
