package com.gnakrylive.app.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.data.local.PendingReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/** Le format envoyé doit correspondre à docs/API.md (submit_reports). */
@RunWith(AndroidJUnit4::class)
class ReportJsonTest {
    @Test
    fun reportIsSerializedWithSecondsAndOptionalFields() {
        val json = ReportRepository.reportsToJson(
            listOf(
                PendingReport("id-1", "accident", 9.61, -13.64, "Kipé", 1_796_915_300_123),
                PendingReport("id-2", "power_off", null, null, null, 1_000),
            )
        )
        val first = json.getJSONObject(0)
        assertEquals("id-1", first.getString("client_id"))
        assertEquals("accident", first.getString("type"))
        assertEquals(9.61, first.getDouble("lat"), 0.0)
        assertEquals("Kipé", first.getString("quartier"))
        assertEquals(1_796_915_300L, first.getLong("reported_at"))

        val second = json.getJSONObject(1)
        assertFalse(second.has("lat"))
        assertFalse(second.has("quartier"))
    }
}
