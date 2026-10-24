package com.johnchque.musicplayer.feature.playback.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.johnchque.musicplayer.core.database.AppDatabase
import com.johnchque.musicplayer.feature.library.data.SongEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SavedPlaybackDaoTest {

    private lateinit var database: AppDatabase
    private lateinit var repository: SavedPlaybackRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        repository = SavedPlaybackRepository(database.savedPlaybackDao())
    }

    @After
    fun tearDown() = database.close()

    private fun song(id: Long) = SongEntity(id, "Song $id", "Artist", "Album", 1, 60_000)

    @Test
    fun savedQueueComesBackInOrderWithDeletedSongsLeftOut() = runTest {
        database.songDao().upsertAll(listOf(song(30), song(10), song(20)))
        repository.saveQueue(listOf(20, 99, 10, 30)) // 99 isn't in the library (deleted)
        repository.saveState(PlaybackStateEntity(currentIndex = 2, positionMs = 5_000, shuffleEnabled = false, repeatMode = 0))

        val restored = repository.load()!!

        assertEquals(listOf(20L, 10L, 30L), restored.songs.map { it.id })
        assertEquals(1, restored.currentIndex) // song 10, after the deleted one dropped out
        assertEquals(5_000L, restored.positionMs)
    }

    @Test
    fun savingAgainReplacesTheQueue() = runTest {
        database.songDao().upsertAll(listOf(song(1), song(2), song(3)))
        repository.saveQueue(listOf(1, 2, 3))
        repository.saveQueue(listOf(3))
        repository.saveState(PlaybackStateEntity(currentIndex = 0, positionMs = 0, shuffleEnabled = false, repeatMode = 0))

        assertEquals(listOf(3L), repository.load()!!.songs.map { it.id })
    }

    @Test
    fun nothingSavedRestoresNothing() = runTest {
        assertEquals(null, repository.load())
    }
}
