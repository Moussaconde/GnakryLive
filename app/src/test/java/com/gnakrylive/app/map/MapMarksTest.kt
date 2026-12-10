package com.gnakrylive.app.map

import com.gnakrylive.app.domain.Layer
import com.gnakrylive.app.domain.LiveReport
import com.gnakrylive.app.domain.LiveState
import com.gnakrylive.app.domain.NetworkScore
import com.gnakrylive.app.domain.PowerStatus
import com.gnakrylive.app.domain.Quartier
import com.gnakrylive.app.domain.QuartierCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapMarksTest {
    private val catalog = QuartierCatalog(
        listOf(
            Quartier("matam-madina", "Madina", "Matam", 9.548, -13.645),
            Quartier("ratoma-kipe", "Kipé", "Ratoma", 9.61, -13.66),
        )
    )
    private val state = LiveState(
        fetchedAt = 0,
        axes = emptyMap(),
        // « Kipé » en texte libre (anciennes versions) doit aussi être reconnu.
        power = mapOf("matam-madina" to PowerStatus(true, 1), "Kipé" to PowerStatus(false, 1), "Paris" to PowerStatus(true, 1)),
        reports = listOf(
            LiveReport(1, "traffic_jam", 9.6, -13.6, confirmed = true),
            LiveReport(2, "road_clear", 9.6, -13.6, confirmed = false),
            LiveReport(3, "police", 9.6, -13.6, confirmed = false),
            LiveReport(4, "power_off", 9.6, -13.6, confirmed = true),
        ),
        network = mapOf(
            "matam-madina" to mapOf("Orange" to NetworkScore(3.4, 50, 2000), "MTN" to NetworkScore(1.0, 20, null)),
            "ratoma-kipe" to mapOf("Orange" to NetworkScore(null, 5, null)),
        ),
    )

    @Test
    fun trafficLayerShowsOnlyTrafficReportsWithColors() {
        val marks = MapMarks.build(state, setOf(Layer.TRAFFIC), catalog)
        assertEquals(listOf(1L, 2L, 3L), marks.map { it.reportId })
        assertEquals(listOf(MapColors.RED, MapColors.GREEN, MapColors.ORANGE), marks.map { it.color })
        assertEquals(listOf("🚗", "✅", "👮"), marks.map { it.icon })
        assertTrue(marks[0].radiusM > marks[1].radiusM) // confirmé = plus visible
    }

    @Test
    fun powerLayerShowsIndividualPowerReports() {
        val reports = MapMarks.build(state, setOf(Layer.POWER), catalog).filter { it.reportId != null }
        assertEquals(listOf(4L), reports.map { it.reportId })
        assertEquals("🕯️", reports.single().icon)
    }

    @Test
    fun sameQuartierUnderTwoKeysKeepsMostRecentPowerStatus() {
        val s = state.copy(power = mapOf("ratoma-kipe" to PowerStatus(true, 100), "Kipé" to PowerStatus(false, 50)))
        val marks = MapMarks.build(s, setOf(Layer.POWER), catalog).filter { it.quartierId != null }
        assertEquals(1, marks.size)
        assertEquals(MapColors.GREEN, marks.single().color)
    }

    @Test
    fun powerLayerColoursKnownQuartiers() {
        val marks = MapMarks.build(state, setOf(Layer.POWER), catalog).filter { it.quartierId != null }.associateBy { it.quartierId }
        assertEquals(setOf("matam-madina", "ratoma-kipe"), marks.keys)
        assertEquals(MapColors.GREEN, marks["matam-madina"]!!.color)
        assertEquals(MapColors.RED, marks["ratoma-kipe"]!!.color)
        assertEquals(9.548, marks["matam-madina"]!!.lat, 0.0)
    }

    @Test
    fun networkLayerUsesBestOperatorAndSkipsUnknownLevels() {
        val marks = MapMarks.build(state, setOf(Layer.NETWORK), catalog)
        assertEquals(listOf("matam-madina"), marks.map { it.quartierId })
        assertEquals(MapColors.GREEN, marks.single().color)
    }

    @Test
    fun networkColourThresholds() {
        assertEquals(MapColors.GREEN, MapMarks.networkColor(3.0))
        assertEquals(MapColors.ORANGE, MapMarks.networkColor(2.5))
        assertEquals(MapColors.RED, MapMarks.networkColor(1.9))
    }

    @Test
    fun myPendingReportsAreShownButNotClickable() {
        val mine = listOf(LiveReport(0, "accident", 9.6, -13.6, false), LiveReport(0, "power_on", 9.6, -13.6, false))
        val traffic = MapMarks.build(LiveState.EMPTY, setOf(Layer.TRAFFIC), catalog, mine)
        assertEquals(1, traffic.size)
        assertTrue(traffic.single().mine)
        assertEquals(null, traffic.single().reportId)
        assertEquals("💥", traffic.single().icon)
        assertEquals(listOf("💡"), MapMarks.build(LiveState.EMPTY, setOf(Layer.POWER), catalog, mine).map { it.icon })
    }

    @Test
    fun hiddenLayersDrawNothing() {
        assertEquals(emptyList<MapMark>(), MapMarks.build(state, emptySet(), catalog))
    }

    @Test
    fun reportsAreDrawnAboveQuartiers() {
        val marks = MapMarks.build(state, Layer.entries.toSet(), catalog)
        assertEquals(Layer.TRAFFIC, marks.last().layer)
    }
}
