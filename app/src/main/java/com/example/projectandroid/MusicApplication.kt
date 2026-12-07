package com.example.projectandroid

import android.app.Application
import com.example.projectandroid.data.FavoritesDatabase
import com.example.projectandroid.data.FilterCache
import com.example.projectandroid.data.RoomFavoritesRepository

class MusicApplication : Application() {
    private val filters by lazy { FilterCache(getSharedPreferences("catalog_filters", MODE_PRIVATE)) }
    private val database by lazy { FavoritesDatabase.open(this) }
    private val favorites by lazy { RoomFavoritesRepository(database.favoritesDao()) }
    val viewModelFactory by lazy {
        musicViewModelFactory(AppContainer.searchTracks, AppContainer.getTrack, filters, favorites)
    }
}
