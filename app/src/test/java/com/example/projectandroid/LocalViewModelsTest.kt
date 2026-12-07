package com.example.projectandroid

import androidx.lifecycle.SavedStateHandle
import com.example.projectandroid.domain.*
import com.example.projectandroid.ui.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LocalViewModelsTest {
    private val dispatcher = StandardTestDispatcher()
    private val track = Track(42, "Song", "Artist", "Album", 1, 10, 120000,
        "Electronic", null, null, null, "USA", "notExplicit")
    @Before fun setup() { Dispatchers.setMain(dispatcher) }
    @After fun teardown() { Dispatchers.resetMain() }

    @Test fun filtersFailureKeepsDraftAndDoesNotNavigateOrApply() = runTest(dispatcher) {
        val repo = FakeFiltersRepository().apply { fails = true }
        val model = FiltersViewModel(repo, SavedStateHandle())
        val events = mutableListOf<UiEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.events.toList(events) }
        model.genre("  elec  ")
        model.hideExplicit(true)
        model.apply()
        advanceUntilIdle()
        assertEquals(CatalogFilters(), repo.applied.value)
        assertEquals("  elec  ", model.uiState.value.draft.genre)
        assertFalse(model.uiState.value.saving)
        assertEquals(listOf(UiEvent.Message(R.string.filters_write_error)), events)
        repo.fails = false
        model.apply()
        advanceUntilIdle()
        assertEquals(CatalogFilters("elec", true), repo.applied.value)
        assertEquals(UiEvent.OpenCatalog, events.last())
    }

    @Test fun settingsDraftRestoresAndResetIsNotAppliedUntilDone() = runTest(dispatcher) {
        val repo = FakeFiltersRepository().apply { applied.value = CatalogFilters("Rock", true) }
        val saved = SavedStateHandle()
        val first = FiltersViewModel(repo, saved)
        first.genre("Pop")
        val restored = FiltersViewModel(repo, saved)
        assertEquals(CatalogFilters("Pop", true), restored.uiState.value.draft)
        restored.reset()
        assertEquals(CatalogFilters(), restored.uiState.value.draft)
        assertTrue(repo.applied.value.active)
        restored.apply()
        advanceUntilIdle()
        assertFalse(repo.applied.value.active)
    }

    @Test fun catalogObservesFilterChangesAndCancelsStaleRequests() = runTest(dispatcher) {
        val filters = FakeFiltersRepository()
        var calls = 0
        val network = object : TrackRepository {
            override suspend fun searchTracks(term: String, limit: Int): List<Track> {
                calls++
                if (calls == 1) delay(1000)
                return listOf(track, track.copy(trackId = 43, trackExplicitness = "explicit"),
                    track.copy(trackId = 44, primaryGenreName = "Pop"))
            }
            override suspend fun getTrack(id: Long) = track
        }
        val model = CatalogViewModel(SearchTracksUseCase(network), appliedFilters = filters.applied)
        runCurrent()
        filters.apply(CatalogFilters("elec", true))
        advanceUntilIdle()
        assertEquals(2, calls)
        assertEquals(listOf(track), model.uiState.value.tracks)
        assertTrue(model.uiState.value.filtersActive)
        assertNull(model.uiState.value.error)
        filters.apply(CatalogFilters())
        advanceUntilIdle()
        assertEquals(3, model.uiState.value.tracks.size)
        assertFalse(model.uiState.value.filtersActive)
    }

    @Test fun favoriteListReportsReadFailureAndCanRetry() = runTest(dispatcher) {
        val repo = FakeFavoritesRepository().apply { readFails = true }
        val model = FavoritesViewModel(repo)
        assertEquals(FavoritesUiState.Loading, model.uiState.value)
        advanceUntilIdle()
        assertEquals(FavoritesUiState.Error, model.uiState.value)
        repo.readFails = false
        repo.tracks.value = listOf(track)
        model.retry()
        advanceUntilIdle()
        assertEquals(FavoritesUiState.Content(listOf(track)), model.uiState.value)
        repo.tracks.value = emptyList()
        advanceUntilIdle()
        assertEquals(FavoritesUiState.Content(emptyList()), model.uiState.value)
    }

    @Test fun offlineDetailsBuildStateAndRemoveOnlyNavigatesAfterSuccess() = runTest(dispatcher) {
        val repo = FakeFavoritesRepository().apply { tracks.value = listOf(track); writeFails = true }
        val model = FavoriteDetailsViewModel(repo, SavedStateHandle(mapOf("trackId" to track.trackId)))
        val events = mutableListOf<UiEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.events.toList(events) }
        assertEquals(DetailsUiState.Loading, model.uiState.value)
        advanceUntilIdle()
        assertEquals(DetailsUiState.Content(track, true), model.uiState.value)
        model.remove()
        advanceUntilIdle()
        assertEquals(DetailsUiState.Content(track, true), model.uiState.value)
        assertEquals(listOf(UiEvent.Message(R.string.favorite_write_error)), events)
        repo.writeFails = false
        repo.writeDelay = 100
        model.remove()
        model.remove()
        assertTrue((model.uiState.value as DetailsUiState.Content).isSavingFavorite)
        assertFalse(events.contains(UiEvent.Back))
        advanceUntilIdle()
        assertEquals(2, repo.writes)
        assertEquals(DetailsUiState.NotFound, model.uiState.value)
        assertEquals(UiEvent.Back, events.last())
    }

    @Test fun offlineDetailsHandleInvalidMissingAndUnreadableTrack() = runTest(dispatcher) {
        val repo = FakeFavoritesRepository()
        assertEquals(DetailsUiState.NotFound, FavoriteDetailsViewModel(repo, SavedStateHandle()).uiState.value)
        val model = FavoriteDetailsViewModel(repo, SavedStateHandle(mapOf("trackId" to 42L)))
        advanceUntilIdle()
        assertEquals(DetailsUiState.NotFound, model.uiState.value)
        repo.readFails = true
        model.retry()
        advanceUntilIdle()
        assertEquals(DetailsUiState.Error(FailureReason.Storage), model.uiState.value)
        repo.readFails = false
        repo.tracks.value = listOf(track)
        model.retry()
        advanceUntilIdle()
        assertEquals(DetailsUiState.Content(track, true), model.uiState.value)
    }

    @Test fun onlineDetailsObserveFavoriteStatusAndHandleFailedWrite() = runTest(dispatcher) {
        val repo = FakeFavoritesRepository()
        val network = object : TrackRepository {
            override suspend fun searchTracks(term: String, limit: Int) = listOf(track)
            override suspend fun getTrack(id: Long) = track
        }
        val model = DetailsViewModel(GetTrackUseCase(network), SavedStateHandle(mapOf("trackId" to 42L)), repo)
        val events = mutableListOf<UiEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.events.toList(events) }
        advanceUntilIdle()
        assertEquals(DetailsUiState.Content(track, false), model.uiState.value)
        repo.writeFails = true
        model.toggleFavorite()
        advanceUntilIdle()
        assertEquals(DetailsUiState.Content(track, false), model.uiState.value)
        assertEquals(listOf(UiEvent.Message(R.string.favorite_write_error)), events)
        repo.writeFails = false
        model.toggleFavorite()
        advanceUntilIdle()
        assertEquals(DetailsUiState.Content(track, true), model.uiState.value)
        repo.tracks.value = emptyList()
        advanceUntilIdle()
        assertEquals(DetailsUiState.Content(track, false), model.uiState.value)
    }
}
