package com.gnakrylive.app

import com.gnakrylive.app.domain.Layer
import com.gnakrylive.app.domain.ReportType
import org.junit.Assert.assertEquals
import org.junit.Test

class ReportTypeTest {
    /** Les codes doivent correspondre exactement à l'enum SQL `report_type`. */
    @Test
    fun codesMatchServerEnum() {
        val server = setOf("traffic_jam", "accident", "flooded", "police", "road_clear", "power_off", "power_on")
        assertEquals(server, ReportType.entries.map { it.code }.toSet())
    }

    @Test
    fun layersSplitAsExpected() {
        assertEquals(5, ReportType.of(Layer.TRAFFIC).size)
        assertEquals(2, ReportType.of(Layer.POWER).size)
    }
}
