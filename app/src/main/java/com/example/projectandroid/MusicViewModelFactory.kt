package com.example.projectandroid

import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.projectandroid.domain.*
import com.example.projectandroid.ui.*

/** Composition root: screens receive a factory, never a database or preferences. */
fun musicViewModelFactory(
    searchTracks: SearchTracksUseCase,
    getTrack: GetTrackUseCase,
    filters: FiltersRepository,
    favorites: FavoritesRepository,
) = viewModelFactory {
    initializer { CatalogViewModel(searchTracks, createSavedStateHandle(), filters.applied) }
    initializer { DetailsViewModel(getTrack, createSavedStateHandle(), favorites) }
    initializer { FiltersViewModel(filters, createSavedStateHandle()) }
    initializer { FavoritesViewModel(favorites) }
    initializer { FavoriteDetailsViewModel(favorites, createSavedStateHandle()) }
}
