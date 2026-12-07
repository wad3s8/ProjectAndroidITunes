package com.example.projectandroid.ui

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.projectandroid.R
import com.example.projectandroid.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface UiEvent {
    data class Message(@param:StringRes val text: Int) : UiEvent
    data object OpenCatalog : UiEvent
    data object Back : UiEvent
}

abstract class EventViewModel : ViewModel() {
    private val queue = Channel<UiEvent>(Channel.BUFFERED)
    val events = queue.receiveAsFlow()
    protected suspend fun emit(event: UiEvent) = queue.send(event)
}

data class FiltersUiState(val draft: CatalogFilters = CatalogFilters(), val saving: Boolean = false)

class FiltersViewModel(private val repository: FiltersRepository, private val saved: SavedStateHandle) : EventViewModel() {
    private val state = MutableStateFlow(FiltersUiState(CatalogFilters(
        saved["genre"] ?: repository.applied.value.genre,
        saved["hideExplicit"] ?: repository.applied.value.hideExplicit,
    )))
    val uiState = state.asStateFlow()

    private fun update(draft: CatalogFilters) {
        if (state.value.saving) return
        saved["genre"] = draft.genre
        saved["hideExplicit"] = draft.hideExplicit
        state.value = state.value.copy(draft = draft)
    }

    fun genre(value: String) = update(state.value.draft.copy(genre = value))
    fun hideExplicit(value: Boolean) = update(state.value.draft.copy(hideExplicit = value))
    fun reset() = update(CatalogFilters())

    fun apply() {
        if (state.value.saving) return
        val draft = state.value.draft
        state.value = state.value.copy(saving = true)
        viewModelScope.launch {
            try {
                repository.apply(draft)
                val applied = repository.applied.value
                saved["genre"] = applied.genre
                saved["hideExplicit"] = applied.hideExplicit
                state.value = FiltersUiState(applied)
                emit(UiEvent.OpenCatalog)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { emit(UiEvent.Message(R.string.filters_write_error)) }
            finally { state.value = state.value.copy(saving = false) }
        }
    }
}

sealed interface FavoritesUiState {
    data object Loading : FavoritesUiState
    data class Content(val tracks: List<Track>) : FavoritesUiState
    data object Error : FavoritesUiState
}

class FavoritesViewModel(private val repository: FavoritesRepository) : ViewModel() {
    private val state = MutableStateFlow<FavoritesUiState>(FavoritesUiState.Loading)
    val uiState = state.asStateFlow()
    private var job: Job? = null
    init { retry() }

    fun retry() {
        job?.cancel()
        state.value = FavoritesUiState.Loading
        job = viewModelScope.launch {
            try { repository.observeTracks().collect { state.value = FavoritesUiState.Content(it) } }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { state.value = FavoritesUiState.Error }
        }
    }
}

class FavoriteDetailsViewModel(
    private val repository: FavoritesRepository,
    saved: SavedStateHandle,
) : EventViewModel() {
    private val id = saved.get<Long>("trackId")
    private val state = MutableStateFlow<DetailsUiState>(DetailsUiState.Loading)
    val uiState = state.asStateFlow()
    private var job: Job? = null
    private var saving = false
    init { retry() }

    fun retry() {
        job?.cancel()
        val trackId = id
        if (trackId == null || trackId <= 0) { state.value = DetailsUiState.NotFound; return }
        state.value = DetailsUiState.Loading
        job = viewModelScope.launch {
            try {
                repository.observeTrack(trackId).collect { track ->
                    state.value = track?.let { DetailsUiState.Content(it, true, saving) } ?: DetailsUiState.NotFound
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { state.value = DetailsUiState.Error(FailureReason.Storage) }
        }
    }

    fun remove() {
        val content = state.value as? DetailsUiState.Content ?: return
        if (saving) return
        saving = true
        state.value = content.copy(isSavingFavorite = true)
        viewModelScope.launch {
            try {
                repository.setFavorite(content.track, false)
                emit(UiEvent.Back)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { emit(UiEvent.Message(R.string.favorite_write_error)) }
            finally {
                saving = false
                (state.value as? DetailsUiState.Content)?.let { state.value = it.copy(isSavingFavorite = false) }
            }
        }
    }
}
