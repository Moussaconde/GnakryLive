package com.gnakrylive.app.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.App
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VotedReportsTest {
    private val settings get() = ApplicationProvider.getApplicationContext<App>().settings

    @Test
    fun keepsOnlyTheMostRecent300() {
        settings.votedReports = (1L..350L).toList()
        assertEquals(300, settings.votedReports.size)
        assertEquals(51L, settings.votedReports.first())
        assertEquals(350L, settings.votedReports.last())
    }

    @Test
    fun emptyByDefault() {
        assertEquals(emptyList<Long>(), settings.votedReports)
    }
}
