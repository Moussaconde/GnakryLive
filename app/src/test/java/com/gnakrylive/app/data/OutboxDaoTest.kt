package com.gnakrylive.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.data.local.AppDatabase
import com.gnakrylive.app.data.local.PendingReport
import com.gnakrylive.app.data.local.PendingVote
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Test d'intégration de la file d'attente hors ligne (vraie base SQLite en mémoire). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [26, 35]) // Android 8 (minimum visé) et Android 15
class OutboxDaoTest {
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() = db.close()

    private fun report(id: String, at: Long) = PendingReport(id, "traffic_jam", 9.6, -13.6, "Kipé", at)

    @Test
    fun reportsComeOutOldestFirstAndCanBeDeleted() = runTest {
        val dao = db.outbox()
        dao.addReport(report("b", 2_000))
        dao.addReport(report("a", 1_000))
        assertEquals(listOf("a", "b"), dao.reports().map { it.clientId })
        assertEquals(2, dao.pendingCount().first())

        dao.deleteReports(listOf("a"))
        assertEquals(listOf("b"), dao.reports().map { it.clientId })
    }

    @Test
    fun sameClientIdIsStoredOnlyOnce() = runTest {
        val dao = db.outbox()
        dao.addReport(report("a", 1_000))
        dao.addReport(report("a", 5_000))
        assertEquals(1, dao.pendingCount().first())
        assertEquals(1_000, dao.reports().single().reportedAt)
    }

    @Test
    fun purgeRemovesOnlyOldReports() = runTest {
        val dao = db.outbox()
        dao.addReport(report("old", 1_000))
        dao.addReport(report("new", 9_000))
        dao.purgeReportsBefore(5_000)
        assertEquals(listOf("new"), dao.reports().map { it.clientId })
    }

    @Test
    fun votesAreQueued() = runTest {
        val dao = db.outbox()
        dao.addVote(PendingVote("v1", reportId = 42, agree = false, votedAt = 1_000))
        val v = dao.votes().single()
        assertEquals(42L, v.reportId)
        assertEquals(false, v.agree)
        dao.deleteVotes(listOf("v1"))
        assertEquals(0, dao.votes().size)
    }
}
