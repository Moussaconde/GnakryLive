package com.gnakrylive.app.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.App
import com.gnakrylive.app.map.MapConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Vérifie le référentiel réellement embarqué dans l'APK. */
@RunWith(AndroidJUnit4::class)
class QuartierRepositoryTest {
    private val catalog get() = ApplicationProvider.getApplicationContext<App>().quartiers

    @Test
    fun assetLoadsWithUniqueIds() {
        assertTrue(catalog.all.size >= 40)
        assertEquals(catalog.all.size, catalog.all.map { it.id }.toSet().size)
        assertEquals("Madina", catalog.byId("matam-madina")?.nom)
    }

    @Test
    fun everyQuartierIsInsideConakry() {
        val b = MapConfig.CONAKRY_BOUNDS
        catalog.all.forEach {
            assertTrue("${it.id} hors de Conakry", it.lat in b.latSouth..b.latNorth && it.lon in b.lonWest..b.lonEast)
        }
    }

    @Test
    fun allFiveCommunesAreCovered() {
        assertEquals(setOf("Kaloum", "Dixinn", "Matam", "Ratoma", "Matoto"), catalog.all.map { it.commune }.toSet())
    }

    /** L'appli et le serveur doivent connaître exactement les mêmes identifiants. */
    @Test
    fun idsMatchServerSeed() {
        val sql = File(System.getProperty("repoRoot", ".."), "backend/supabase/referentiel/quartiers.sql").readText()
        val serverIds = Regex("""\('([a-z0-9-]+)',""").findAll(sql).map { it.groupValues[1] }.toSet()
        assertEquals(serverIds, catalog.all.map { it.id }.toSet())
    }
}
