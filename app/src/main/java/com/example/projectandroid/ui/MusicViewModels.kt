package com.example.projectandroid.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.projectandroid.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class CatalogUiState(
    val query: String = "Daft Punk",
    val submittedQuery: String = "Daft Punk",
    val tracks: List<Track> = emptyList(),
    val isLoading: Boolean = true,
    val error: FailureReason? = null,
    val filtersActive: Boolean = false,
)
class CatalogViewModel(
    private val searchTracks: SearchTracksUseCase,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
    private val appliedFilters: StateFlow<CatalogFilters> = MutableStateFlow(CatalogFilters()),
) : ViewModel() {
    private val state = MutableStateFlow(CatalogUiState(
        query = savedStateHandle["query"] ?: "Daft Punk",
        submittedQuery = savedStateHandle["submittedQuery"] ?: "Daft Punk",
        filtersActive = appliedFilters.value.active,
    ))
    val uiState = state.asStateFlow()
    private var searchJob: Job? = null
    init {
        viewModelScope.launch {
            appliedFilters.collect { filters ->
                state.value = state.value.copy(filtersActive = filters.active)
                load(state.value.submittedQuery)
            }
        }
    }

    fun changeQuery(query: String) {
        savedStateHandle["query"] = query
        state.value = state.value.copy(query = query)
    }
    fun search() {
        val term = state.value.query.trim()
        if (term.isNotEmpty()) load(term)
    }
    fun retry() = load(state.value.submittedQuery)
    private fun load(term: String) {
        searchJob?.cancel()
        val filters = appliedFilters.value
        savedStateHandle["submittedQuery"] = term
        state.value = state.value.copy(submittedQuery = term, tracks = emptyList(), isLoading = true, error = null)
        searchJob = viewModelScope.launch {
            try {
                val tracks = searchTracks(term).filter(filters::matches)
                state.value = state.value.copy(tracks = tracks, isLoading = false)
            } catch (error: CancellationException) { throw error }
            catch (error: Exception) {
                state.value = state.value.copy(isLoading = false,
                    error = (error as? TrackLoadingException)?.reason ?: FailureReason.InvalidResponse)
            }
        }
    }
}
sealed interface DetailsUiState {
    data object Loading : DetailsUiState
    data class Content(val track: Track, val isFavorite: Boolean? = null,
        val isSavingFavorite: Boolean = false) : DetailsUiState
    data class Error(val reason: FailureReason) : DetailsUiState
    data object NotFound : DetailsUiState
}
class DetailsViewModel(
    private val getTrack: GetTrackUseCase,
    savedStateHandle: SavedStateHandle,
    private val favorites: FavoritesRepository,
) : EventViewModel() {
    private val trackId = savedStateHandle.get<Long>("trackId")
    private val state = MutableStateFlow<DetailsUiState>(DetailsUiState.Loading)
    val uiState = state.asStateFlow()
    private var job: Job? = null
    private var favoriteJob: Job? = null
    private var selected: Boolean? = null
    private var saving = false
    init { retry() }
    fun retry() {
        job?.cancel()
        val id = trackId
        if (id == null || id <= 0) { state.value = DetailsUiState.NotFound; return }
        observeFavorite(id)
        state.value = DetailsUiState.Loading
        job = viewModelScope.launch {
            try {
                state.value = getTrack(id)?.let { DetailsUiState.Content(it, selected, saving) } ?: DetailsUiState.NotFound
            } catch (error: CancellationException) { throw error }
            catch (error: Exception) {
                state.value = DetailsUiState.Error((error as? TrackLoadingException)?.reason ?: FailureReason.InvalidResponse)
            }
        }
    }

    private fun observeFavorite(id: Long) {
        favoriteJob?.cancel()
        selected = null
        favoriteJob = viewModelScope.launch {
            try {
                favorites.observeTrack(id).collect { track ->
                    selected = track != null
                    updateFavoriteState()
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { emit(UiEvent.Message(com.example.projectandroid.R.string.favorite_read_error)) }
        }
    }

    private fun updateFavoriteState() {
        val content = state.value as? DetailsUiState.Content ?: return
        state.value = content.copy(isFavorite = selected, isSavingFavorite = saving)
    }

    fun toggleFavorite() {
        val content = state.value as? DetailsUiState.Content ?: return
        val wasSelected = selected ?: return
        if (saving) return
        saving = true
        updateFavoriteState()
        viewModelScope.launch {
            try { favorites.setFavorite(content.track, !wasSelected) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { emit(UiEvent.Message(com.example.projectandroid.R.string.favorite_write_error)) }
            finally { saving = false; updateFavoriteState() }
        }
    }
}
