package com.gnakrylive.app.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.domain.NetworkScore
import com.gnakrylive.app.domain.PowerStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Le format lu doit correspondre à docs/API.md (get_live_state). */
@RunWith(AndroidJUnit4::class)
class LiveStateParserTest {

    @Test
    fun parsesDocumentedExample() {
        val raw = """
            {"t":1796915300,
             "axes":{"route-le-prince":"red"},
             "power":{"Madina":{"s":"on","since":1796915300}},
             "reports":[{"id":3,"type":"traffic_jam","lat":9.6105,"lon":-13.6395,"ok":true}],
             "network":{"Madina":{"Orange GN":{"lvl":3.1,"n":140,"kbps":2300}}}}
        """
        val s = LiveStateParser.parse(raw, fetchedAt = 42)
        assertEquals(42L, s.fetchedAt)
        assertEquals(mapOf("route-le-prince" to "red"), s.axes)
        assertEquals(mapOf("Madina" to PowerStatus(true, 1796915300)), s.power)
        assertEquals(3L, s.reports.single().id)
        assertTrue(s.reports.single().confirmed)
        assertFalse(s.reports.single().mine) // « me » absent = pas à moi
        assertEquals(NetworkScore(3.1, 140, 2300), s.network["Madina"]!!["Orange GN"])
    }

    @Test
    fun nullLevelsAndMissingFieldsAreTolerated() {
        val raw = """
            {"axes":{"a":"purple","b":"green"},
             "power":{"X":{"s":"maybe"},"Y":"oops"},
             "reports":[{"id":1,"type":"accident"},{"id":2,"type":"police","lat":9.6,"lon":-13.6}],
             "network":{"Q":{"MTN":{"lvl":null,"n":5,"kbps":null},"Orange":{"lvl":9,"n":5}}}}
        """
        val s = LiveStateParser.parse(raw, 0)
        assertEquals(mapOf("b" to "green"), s.axes)
        assertEquals(emptyMap<String, PowerStatus>(), s.power)
        assertEquals(listOf(2L), s.reports.map { it.id })
        assertEquals(NetworkScore(null, 5, null), s.network["Q"]!!["MTN"])
        assertEquals(4.0, s.network["Q"]!!["Orange"]!!.level!!, 0.0) // borné à 0..4
    }

    @Test
    fun emptyObjectGivesEmptyState() {
        val s = LiveStateParser.parse("{}", 0)
        assertTrue(s.axes.isEmpty() && s.power.isEmpty() && s.reports.isEmpty() && s.network.isEmpty())
    }
}
