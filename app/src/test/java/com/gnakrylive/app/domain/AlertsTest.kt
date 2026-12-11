package com.gnakrylive.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertsTest {
    private val madina = Quartier("matam-madina", "Madina", "Matam", 9.55, -13.65)
    private val kipe = Quartier("ratoma-kipe", "Kipé", "Ratoma", 9.62, -13.63)
    private val catalog = QuartierCatalog(listOf(madina, kipe))

    @Test
    fun myPowerFirstThenReportsNearestFirst() {
        val state = LiveState(
            0, emptyMap(),
            power = mapOf("matam-madina" to PowerStatus(on = false, since = 100), "ratoma-kipe" to PowerStatus(true, 50)),
            reports = listOf(
                LiveReport(1, "traffic_jam", 9.62, -13.63, confirmed = true),
                LiveReport(2, "accident", 9.551, -13.651, confirmed = false),
            ),
        )
        val alerts = Alerts.build(state, catalog, listOf("matam-madina", "ratoma-kipe", "matam-madina"))
        assertEquals(Alert.Power(madina, on = false, since = 100), alerts[0])
        assertEquals(Alert.Power(kipe, on = true, since = 50), alerts[1])
        assertEquals(listOf(2L, 1L), alerts.drop(2).map { (it as Alert.Report).report.id })
        assertEquals(kipe, (alerts[3] as Alert.Report).quartier)
    }

    @Test
    fun unknownTypesAndPlacesAreIgnored() {
        val state = LiveState(0, emptyMap(), emptyMap(), listOf(LiveReport(1, "alien", 9.55, -13.65, false)))
        assertTrue(Alerts.build(state, catalog, listOf("nulle-part", null)).isEmpty())
    }

    @Test
    fun powerStoredUnderOldNameIsFound() {
        val state = LiveState(0, emptyMap(), mapOf("Madina" to PowerStatus(true, 0)), emptyList())
        assertEquals(listOf(Alert.Power(madina, true, 0)), Alerts.build(state, catalog, listOf("Madina")))
    }
}
