package com.johnchque.musicplayer.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    fun migrate1To2_keepsSongsAndAddsTrackAndYear() {
        helper.createDatabase(DB, 1).use { db ->
            db.execSQL(
                "INSERT INTO songs (id, title, artist, album, albumId, durationMs) VALUES (7, 'Kept', 'Band', 'Album', 3, 1000)",
            )
        }

        // Validates the migrated schema against the exported v2 schema.
        helper.runMigrationsAndValidate(DB, 2, true).use { db ->
            db.query("SELECT title, trackNumber, year FROM songs WHERE id = 7").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Kept", cursor.getString(0))
                assertEquals(0, cursor.getInt(1))
                assertTrue(cursor.isNull(2))
            }
        }
    }

    @Test
    fun migrate2To3_keepsSongsAndAddsSavedPlaybackTables() {
        helper.createDatabase(DB, 2).use { db ->
            db.execSQL(
                "INSERT INTO songs (id, title, artist, album, albumId, durationMs, trackNumber, year) VALUES (7, 'Kept', 'Band', 'Album', 3, 1000, 1, 2020)",
            )
        }

        helper.runMigrationsAndValidate(DB, 3, true).use { db ->
            db.query("SELECT COUNT(*) FROM songs").use { assertTrue(it.moveToFirst()); assertEquals(1, it.getInt(0)) }
            db.query("SELECT COUNT(*) FROM queue_items").use { assertTrue(it.moveToFirst()); assertEquals(0, it.getInt(0)) }
            db.query("SELECT COUNT(*) FROM playback_state").use { assertTrue(it.moveToFirst()); assertEquals(0, it.getInt(0)) }
        }
    }

    @Test
    fun migrate3To4_keepsTheQueueAndAddsShuffleOrigin() {
        helper.createDatabase(DB, 3).use { db ->
            db.execSQL("INSERT INTO queue_items (position, songId) VALUES (0, 7)")
        }

        helper.runMigrationsAndValidate(DB, 4, true).use { db ->
            db.query("SELECT COUNT(*) FROM queue_items").use { assertTrue(it.moveToFirst()); assertEquals(1, it.getInt(0)) }
            db.query("SELECT COUNT(*) FROM shuffle_origin").use { assertTrue(it.moveToFirst()); assertEquals(0, it.getInt(0)) }
        }
    }

    private companion object {
        const val DB = "migration-test"
    }
}
