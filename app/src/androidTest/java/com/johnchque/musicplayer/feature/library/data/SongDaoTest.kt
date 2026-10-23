package com.johnchque.musicplayer.feature.library.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.johnchque.musicplayer.core.database.AppDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SongDaoTest {

    private lateinit var database: AppDatabase
    private lateinit var dao: SongDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .build()
        dao = database.songDao()
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun observeAll_sortsByTitleIgnoringCase() = runTest {
        dao.upsertAll(listOf(song(1, "beta"), song(2, "Alpha"), song(3, "charlie")))

        assertEquals(listOf("Alpha", "beta", "charlie"), dao.observeAll().first().map { it.title })
    }

    @Test
    fun replaceAll_updatesAddsAndDeletes() = runTest {
        dao.upsertAll(listOf(song(1, "One"), song(2, "Two")))

        dao.replaceAll(listOf(song(1, "One (remastered)"), song(3, "Three")))

        assertEquals(
            listOf(1L to "One (remastered)", 3L to "Three"),
            dao.observeAll().first().map { it.id to it.title },
        )
    }

    @Test
    fun replaceAll_deletesMoreRowsThanTheVariableLimit() = runTest {
        dao.upsertAll((1L..2_500L).map { song(it, "Song $it") })

        dao.replaceAll(listOf(song(7, "Kept")))

        assertEquals(listOf(7L), dao.getAllIds())
    }

    private fun song(id: Long, title: String) = SongEntity(id, title, "Artist", "Album", 1, 1_000)
}
