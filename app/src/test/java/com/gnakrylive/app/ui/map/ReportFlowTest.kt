package com.gnakrylive.app.ui.map

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.App
import com.gnakrylive.app.domain.ReportType
import com.gnakrylive.app.testing.WorkManagerRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Intégration : bouton -> règles -> file d'attente locale -> message à l'usager. */
@RunWith(AndroidJUnit4::class)
class ReportFlowTest {
    @get:Rule val workManager = WorkManagerRule()

    private val app: App get() = ApplicationProvider.getApplicationContext()
    private lateinit var vm: MapViewModel
    private var now = 1_800_000_000_000L
    private var position: Pair<Double, Double>? = 9.61 to -13.66

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        app.settings.quartier = "ratoma-kipe"
        vm = MapViewModel(app).apply {
            locate = { position }
            clock = { now }
            online = { false }
            whyNoLocation = { com.gnakrylive.app.location.LocationProvider.Missing.NO_PERMISSION }
        }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun report(type: ReportType): UiEvent = runBlocking {
        vm.report(type)
        withTimeout(5_000) { vm.events.first() }
    }

    private fun queued() = runBlocking { app.db.outbox().reports() }

    @Test
    fun trafficReportIsQueuedWithPositionAndQuartier() {
        assertEquals(UiEvent.Reported(ReportType.TRAFFIC_JAM, queued = true), report(ReportType.TRAFFIC_JAM))
        val r = queued().single()
        assertEquals("traffic_jam", r.type)
        assertEquals(9.61, r.lat!!, 0.0)
        assertEquals("ratoma-kipe", r.quartier)
        assertEquals(now, r.reportedAt)
    }

    @Test
    fun secondTapWithinAMinuteIsRefused() {
        report(ReportType.ACCIDENT)
        now += 20_000
        assertEquals(UiEvent.TooSoon(40), report(ReportType.ACCIDENT))
        assertEquals(1, queued().size)
        // Un autre type reste possible tout de suite.
        assertEquals(UiEvent.Reported(ReportType.POLICE, queued = true), report(ReportType.POLICE))
    }

    @Test
    fun trafficWithoutPositionIsNotQueued() {
        position = null
        assertEquals(
            UiEvent.NeedsLocation(ReportType.FLOODED, com.gnakrylive.app.location.LocationProvider.Missing.NO_PERMISSION),
            report(ReportType.FLOODED),
        )
        assertEquals(0, queued().size)
    }

    @Test
    fun powerWithoutPositionIsQueuedWithQuartier() {
        position = null
        assertEquals(UiEvent.Reported(ReportType.POWER_OFF, queued = true), report(ReportType.POWER_OFF))
        val r = queued().single()
        assertEquals(null, r.lat)
        assertEquals("ratoma-kipe", r.quartier)
    }

    @Test
    fun positionOutsideConakryIsRefused() {
        position = 14.69 to -17.44
        assertEquals(UiEvent.OutsideCity, report(ReportType.TRAFFIC_JAM))
        assertEquals(0, queued().size)
    }

    @Test
    fun locationErrorDoesNotCrash() {
        vm.locate = { throw SecurityException("permission retirée") }
        assertEquals(UiEvent.Failed, report(ReportType.TRAFFIC_JAM))
        assertEquals(0, queued().size)
    }

    @Test
    fun powerReportWithoutPositionIsShownAtQuartierCentre() {
        position = null
        app.settings.mapLayers = null
        report(ReportType.POWER_OFF)
        val mark = runBlocking {
            withTimeout(5_000) { vm.marks.first { list -> list.any { it.mine } } }
        }.single { it.mine }
        assertEquals(9.61, mark.lat, 0.0) // centre de Kipé dans le référentiel
    }

    @Test
    fun onlineReportSaysSent() {
        vm.online = { true }
        assertEquals(UiEvent.Reported(ReportType.ROAD_CLEAR, queued = false), report(ReportType.ROAD_CLEAR))
    }
}
