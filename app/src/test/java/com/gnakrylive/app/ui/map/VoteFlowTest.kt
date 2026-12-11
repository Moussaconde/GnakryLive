package com.gnakrylive.app.ui.map

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.App
import com.gnakrylive.app.R
import com.gnakrylive.app.testing.WorkManagerRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Toucher un signalement -> « Toujours bouché ? » -> oui / non mis en file d'attente, une seule fois. */
@RunWith(AndroidJUnit4::class)
class VoteFlowTest {
    @get:Rule(order = 0) val workManager = WorkManagerRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    private val app: App get() = ApplicationProvider.getApplicationContext()
    private lateinit var vm: MapViewModel

    @Before
    fun setUp() {
        // État de la ville en cache : un bouchon (id 42) et une coupure (id 7).
        app.settings.lastLiveStateJson = """
            {"reports":[{"id":42,"type":"traffic_jam","lat":9.6,"lon":-13.62,"ok":true},
                        {"id":7,"type":"power_off","lat":9.55,"lon":-13.65,"ok":false},
                        {"id":9,"type":"accident","lat":9.58,"lon":-13.63,"ok":false,"me":true}]}
        """
        app.settings.votedReports = emptyList()
        vm = MapViewModel(app)
        compose.setContent { com.gnakrylive.app.ui.AppShell({}, vm, com.gnakrylive.app.ui.Tab.TRAFFIC) }
    }

    private fun votes() = runBlocking { app.db.outbox().votes() }

    @Test
    fun tappingAReportAsksTheRightQuestionAndQueuesTheVote() {
        compose.runOnIdle { vm.selectReport(42) }
        compose.onNodeWithText("Toujours bouché ?").assertExists()
        compose.onNodeWithTag("vote-no").performClick()

        compose.onNodeWithTag("vote-card").assertDoesNotExist()
        compose.waitUntil(5_000) { votes().isNotEmpty() }
        val v = votes().single()
        assertEquals(42L, v.reportId)
        assertEquals(false, v.agree)
        assertEquals(listOf(42L), app.settings.votedReports)
    }

    @Test
    fun cannotVoteTwiceOnTheSameReport() {
        compose.runOnIdle { vm.selectReport(42) }
        compose.onNodeWithTag("vote-yes").performClick()
        compose.waitUntil(5_000) { votes().isNotEmpty() }

        compose.runOnIdle { vm.selectReport(42) }
        compose.onNodeWithTag("vote-card").assertDoesNotExist()
        compose.waitUntil(5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText("Tu as déjà répondu", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(1, votes().size)
    }

    @Test
    fun powerReportAsksAboutPowerAndCanBeClosed() {
        compose.runOnIdle { vm.selectReport(7) }
        compose.onNodeWithText("Le courant est toujours coupé ?").assertExists()
        compose.onNodeWithTag("vote-close").performClick()
        compose.onNodeWithTag("vote-card").assertDoesNotExist()
        assertNull(vm.selected.value)
        assertEquals(0, votes().size)
    }

    @Test
    fun myOwnReportIsNotOfferedForVote() {
        compose.runOnIdle { vm.selectReport(9) }
        compose.onNodeWithTag("vote-card").assertDoesNotExist()
        compose.waitUntil(5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText("C'est ton signalement", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun alreadyVotedReportClosesAnOpenCard() {
        app.settings.votedReports = listOf(42L)
        compose.runOnIdle { vm.selectReport(7) }
        compose.onNodeWithTag("vote-card").assertExists()
        compose.runOnIdle { vm.selectReport(42) }
        compose.onNodeWithTag("vote-card").assertDoesNotExist()
    }

    @Test
    fun voteCardReplacesBottomPanel() {
        compose.onNodeWithTag("panel-traffic").assertExists()
        compose.runOnIdle { vm.selectReport(42) }
        compose.onNodeWithTag("panel-traffic").assertDoesNotExist()
    }

    @Test
    fun unknownReportIsIgnored() {
        compose.runOnIdle { vm.selectReport(999) }
        compose.onNodeWithTag("vote-card").assertDoesNotExist()
    }

    @Test
    fun everyReportTypeHasAQuestion() {
        com.gnakrylive.app.domain.ReportType.entries.map { it.code }.forEach {
            assert(voteQuestion(it) != R.string.vote_q_generic) { it }
        }
    }
}
