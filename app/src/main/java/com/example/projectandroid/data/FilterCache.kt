package com.example.projectandroid.data

import android.content.SharedPreferences
import com.example.projectandroid.domain.CatalogFilters
import com.example.projectandroid.domain.FiltersRepository
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class FilterCache(private val preferences: SharedPreferences) : FiltersRepository {
    private val state = MutableStateFlow(CatalogFilters(
        preferences.getString("genre", "").orEmpty(),
        preferences.getBoolean("hideExplicit", false),
    ))
    override val applied = state.asStateFlow()

    override suspend fun apply(filters: CatalogFilters) = withContext(Dispatchers.IO) {
        val normalized = filters.copy(genre = filters.genre.trim())
        if (!preferences.edit().putString("genre", normalized.genre)
                .putBoolean("hideExplicit", normalized.hideExplicit).commit()) {
            throw IOException("Could not save catalog filters")
        }
        state.value = normalized
    }
}
