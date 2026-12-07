package com.example.projectandroid.data

import com.example.projectandroid.domain.FavoritesRepository
import com.example.projectandroid.domain.Track
import kotlinx.coroutines.flow.map

class RoomFavoritesRepository(private val dao: FavoritesDao) : FavoritesRepository {
    override fun observeTracks() = dao.observeAll().map { rows -> rows.map(FavoriteEntity::toTrack) }
    override fun observeTrack(id: Long) = dao.observeById(id).map { it?.toTrack() }
    override suspend fun setFavorite(track: Track, favorite: Boolean) {
        if (favorite) dao.save(FavoriteEntity.from(track, System.currentTimeMillis()))
        else dao.delete(track.trackId)
    }
}
