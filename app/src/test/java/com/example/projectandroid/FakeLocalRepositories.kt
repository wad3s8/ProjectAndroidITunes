package com.example.projectandroid

import com.example.projectandroid.domain.*
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*

class FakeFavoritesRepository : FavoritesRepository {
    val tracks = MutableStateFlow<List<Track>>(emptyList())
    var readFails = false
    var writeFails = false
    var writeDelay = 0L
    var writes = 0

    override fun observeTracks(): Flow<List<Track>> = flow {
        if (readFails) throw IOException("read failed")
        emitAll(tracks)
    }
    override fun observeTrack(id: Long) = observeTracks().map { list -> list.find { it.trackId == id } }
    override suspend fun setFavorite(track: Track, favorite: Boolean) {
        writes++
        delay(writeDelay)
        if (writeFails) throw IOException("write failed")
        tracks.value = tracks.value.filterNot { it.trackId == track.trackId } + if (favorite) listOf(track) else emptyList()
    }
}

class FakeFiltersRepository : FiltersRepository {
    override val applied = MutableStateFlow(CatalogFilters())
    var fails = false
    override suspend fun apply(filters: CatalogFilters) {
        if (fails) throw IOException("write failed")
        applied.value = filters.copy(genre = filters.genre.trim())
    }
}
