package com.gnakrylive.app.domain

import com.gnakrylive.app.domain.ReportPolicy.Decision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReportPolicyTest {
    private val kipe = 9.61 to -13.66
    private val now = 1_000_000L

    @Test
    fun trafficWithPositionInConakryIsAccepted() {
        assertEquals(Decision.Accept, ReportPolicy.decide(ReportType.TRAFFIC_JAM, kipe.first, kipe.second, now, null))
    }

    @Test
    fun trafficWithoutPositionNeedsLocation() {
        assertEquals(Decision.NeedsLocation, ReportPolicy.decide(ReportType.ACCIDENT, null, null, now, null))
    }

    @Test
    fun powerWithoutPositionIsAcceptedThanksToQuartier() {
        assertEquals(Decision.Accept, ReportPolicy.decide(ReportType.POWER_OFF, null, null, now, null))
    }

    @Test
    fun positionOutsideConakryIsRefused() {
        assertEquals(Decision.OutsideCity, ReportPolicy.decide(ReportType.TRAFFIC_JAM, 14.69, -17.44, now, null))
        assertEquals(Decision.OutsideCity, ReportPolicy.decide(ReportType.POWER_ON, 14.69, -17.44, now, null))
    }

    @Test
    fun sameTypeTooSoonIsRefusedWithRemainingSeconds() {
        assertEquals(Decision.TooSoon(50), ReportPolicy.decide(ReportType.TRAFFIC_JAM, kipe.first, kipe.second, now, now - 10_000))
        assertEquals(1, ReportPolicy.waitSeconds(now, now - 59_500))
        assertNull(ReportPolicy.waitSeconds(now, now - 60_000))
        assertNull(ReportPolicy.waitSeconds(now, null))
        // Horloge reculée d'une heure depuis le dernier signalement : pas de blocage.
        assertNull(ReportPolicy.waitSeconds(now, now + 3_600_000))
    }
}
