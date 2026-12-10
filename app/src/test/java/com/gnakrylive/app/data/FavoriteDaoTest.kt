package com.gnakrylive.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gnakrylive.app.data.local.AppDatabase
import com.gnakrylive.app.data.local.Favorite
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FavoriteDaoTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
        .allowMainThreadQueries().build()

    @After
    fun tearDown() = db.close()

    private fun fav(kind: String, q: String) = Favorite(kind = kind, label = q, lat = 9.6, lon = -13.6, quartier = q)

    @Test
    fun replaceAllKeepsOnlyTheNewFavorites() = runTest {
        val dao = db.favorites()
        dao.replaceAll(listOf(fav("home", "a"), fav("work", "b")))
        dao.replaceAll(listOf(fav("home", "c")))
        assertEquals(listOf("home" to "c"), dao.list().map { it.kind to it.quartier })
    }
}
