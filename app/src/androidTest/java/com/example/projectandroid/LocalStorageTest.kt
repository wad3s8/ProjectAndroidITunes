package com.example.projectandroid

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import com.example.projectandroid.data.*
import com.example.projectandroid.domain.CatalogFilters
import com.example.projectandroid.domain.Track
import com.google.gson.Gson
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test

class LocalStorageTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val track = Track(42, "Song", "Artist", "Album", 1, 10, 120000,
        "Electronic", "2020-01-02T00:00:00Z", 1.99, "USD", "USA", "notExplicit",
        "https://example.org/art.jpg", "https://example.org/audio.m4a", "https://example.org/track")

    @Test fun filtersRestoreAndResetBadge() = runBlocking {
        val preferences = context.getSharedPreferences("test_filters", Context.MODE_PRIVATE)
        val cache = FilterCache(preferences)
        cache.apply(CatalogFilters(" elec ", true))
        val restored = FilterCache(preferences).applied.value
        assertTrue(restored.active)
        assertTrue(restored.matches(track))
        assertFalse(restored.matches(track.copy(trackExplicitness = "explicit")))
        assertFalse(restored.matches(track.copy(primaryGenreName = "Pop")))
        cache.apply(CatalogFilters())
        assertFalse(FilterCache(preferences).applied.value.active)
    }

    @Test fun roomPersistsUniqueTracksAndEmitsChanges() = runBlocking {
        val name = "test_room_favorites.db"
        context.deleteDatabase(name)
        val writer = FavoritesDatabase.open(context, name)
        try {
            val repo = RoomFavoritesRepository(writer.favoritesDao())
            repo.setFavorite(track, true)
            repo.setFavorite(track, true)
        } finally { writer.close() }
        val reader = FavoritesDatabase.open(context, name)
        try {
            val repo = RoomFavoritesRepository(reader.favoritesDao())
            assertEquals(listOf(track), withTimeout(5000) { repo.observeTracks().first() })
            assertEquals(track, withTimeout(5000) { repo.observeTrack(track.trackId).first() })
            val removed = async { withTimeout(5000) { repo.observeTracks().first { it.isEmpty() } } }
            repo.setFavorite(track, false)
            assertTrue(removed.await().isEmpty())
            assertNull(withTimeout(5000) { repo.observeTrack(track.trackId).first() })
        } finally { reader.close(); context.deleteDatabase(name) }
    }

    @Test fun migratesLegacyJsonWithoutLosingFieldsOrderOrNullValues() = runBlocking {
        val name = "test_favorites_migration.db"
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name)
        file.parentFile!!.mkdirs()
        val minimal = Track(43, "Minimal", "Artist", "", 0, 0,
            null, null, null, null, null, null, null)
        SQLiteDatabase.openOrCreateDatabase(file, null).use { legacy ->
            legacy.execSQL("CREATE TABLE favorites (id INTEGER PRIMARY KEY, track TEXT NOT NULL, added INTEGER NOT NULL)")
            listOf(track to 100L, minimal to 200L).forEach { (item, added) ->
                legacy.execSQL("INSERT INTO favorites(id, track, added) VALUES (?, ?, ?)",
                    arrayOf(item.trackId, Gson().toJson(item), added))
            }
            legacy.version = 1
        }
        val db = FavoritesDatabase.open(context, name)
        try {
            val repo = RoomFavoritesRepository(db.favoritesDao())
            assertEquals(listOf(minimal, track), withTimeout(5000) { repo.observeTracks().first() })
            val columns = db.openHelper.readableDatabase.query("PRAGMA table_info(favorites)").use { cursor ->
                buildList { while (cursor.moveToNext()) add(cursor.getString(1)) }
            }
            assertFalse(columns.contains("track"))
            assertTrue(columns.containsAll(listOf("trackName", "artistName", "trackPrice", "added")))
            repo.setFavorite(track.copy(trackName = "Updated"), true)
            assertEquals("Updated", withTimeout(5000) { repo.observeTrack(42).first() }!!.trackName)
        } finally { db.close(); context.deleteDatabase(name) }
    }
}
