package com.example.projectandroid.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.projectandroid.domain.Track

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val id: Long,
    val trackName: String,
    val artistName: String,
    val collectionName: String,
    val trackNumber: Int,
    val trackCount: Int,
    val trackTimeMillis: Long?,
    val primaryGenreName: String?,
    val releaseDate: String?,
    val trackPrice: Double?,
    val currency: String?,
    val country: String?,
    val trackExplicitness: String?,
    val artworkUrl100: String?,
    val previewUrl: String?,
    val trackViewUrl: String?,
    val added: Long,
) {
    fun toTrack() = Track(id, trackName, artistName, collectionName, trackNumber, trackCount,
        trackTimeMillis, primaryGenreName, releaseDate, trackPrice, currency, country,
        trackExplicitness, artworkUrl100, previewUrl, trackViewUrl)

    companion object {
        fun from(track: Track, added: Long) = with(track) {
            FavoriteEntity(trackId, trackName, artistName, collectionName, trackNumber, trackCount,
                trackTimeMillis, primaryGenreName, releaseDate, trackPrice, currency, country,
                trackExplicitness, artworkUrl100, previewUrl, trackViewUrl, added)
        }
    }
}
