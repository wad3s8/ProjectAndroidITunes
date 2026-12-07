package com.example.projectandroid.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.projectandroid.domain.Track
import com.google.gson.Gson

/** JSON is read only once, when upgrading the pre-Room database from practice 5. */
object FavoritesMigration : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE favorites_new (
                id INTEGER NOT NULL PRIMARY KEY, trackName TEXT NOT NULL, artistName TEXT NOT NULL,
                collectionName TEXT NOT NULL, trackNumber INTEGER NOT NULL, trackCount INTEGER NOT NULL,
                trackTimeMillis INTEGER, primaryGenreName TEXT, releaseDate TEXT, trackPrice REAL,
                currency TEXT, country TEXT, trackExplicitness TEXT, artworkUrl100 TEXT,
                previewUrl TEXT, trackViewUrl TEXT, added INTEGER NOT NULL
            )
        """.trimIndent())
        val gson = Gson()
        db.query("SELECT id, track, added FROM favorites").use { cursor ->
            while (cursor.moveToNext()) {
                val track = gson.fromJson(cursor.getString(1), Track::class.java)
                db.execSQL("""
                    INSERT INTO favorites_new
                    (id, trackName, artistName, collectionName, trackNumber, trackCount,
                     trackTimeMillis, primaryGenreName, releaseDate, trackPrice, currency, country,
                     trackExplicitness, artworkUrl100, previewUrl, trackViewUrl, added)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(), arrayOf<Any?>(cursor.getLong(0), track.trackName, track.artistName,
                    track.collectionName, track.trackNumber, track.trackCount, track.trackTimeMillis,
                    track.primaryGenreName, track.releaseDate, track.trackPrice, track.currency,
                    track.country, track.trackExplicitness, track.artworkUrl100, track.previewUrl,
                    track.trackViewUrl, cursor.getLong(2)))
            }
        }
        db.execSQL("DROP TABLE favorites")
        db.execSQL("ALTER TABLE favorites_new RENAME TO favorites")
    }
}
