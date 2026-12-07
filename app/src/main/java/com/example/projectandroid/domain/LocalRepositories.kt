package com.example.projectandroid.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class CatalogFilters(val genre: String = "", val hideExplicit: Boolean = false) {
    val active get() = genre.isNotEmpty() || hideExplicit
    fun matches(track: Track): Boolean =
        (genre.isEmpty() || track.primaryGenreName?.contains(genre, ignoreCase = true) == true) &&
            (!hideExplicit || track.trackExplicitness != "explicit")
}

interface FiltersRepository {
    val applied: StateFlow<CatalogFilters>
    suspend fun apply(filters: CatalogFilters)
}

interface FavoritesRepository {
    fun observeTracks(): Flow<List<Track>>
    fun observeTrack(id: Long): Flow<Track?>
    suspend fun setFavorite(track: Track, favorite: Boolean)
}
