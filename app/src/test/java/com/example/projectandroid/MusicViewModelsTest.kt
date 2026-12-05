package com.example.projectandroid

import androidx.lifecycle.SavedStateHandle
import com.example.projectandroid.domain.*
import com.example.projectandroid.ui.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import java.util.Locale
import org.junit.Assert.*
import org.junit.Before
import org.junit.After
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MusicViewModelsTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun setup() { Dispatchers.setMain(dispatcher) }
    @After fun teardown() { Dispatchers.resetMain() }

    private class FakeRepository : TrackRepository {
        var failure = false
        var tracks = emptyList<Track>()
        val terms = mutableListOf<String>()
        override suspend fun searchTracks(term: String, limit: Int): List<Track> {
            terms += term
            if (term == "slow") delay(1000)
            if (failure) throw TrackLoadingException(FailureReason.Connection, java.io.IOException())
            return tracks
        }
        override suspend fun getTrack(id: Long): Track? {
            if (failure) throw TrackLoadingException(FailureReason.Server, java.io.IOException())
            return tracks.find { it.trackId == id }
        }
    }

    private val sampleTrack = Track(
        123L, "Song", "Artist", "Album", 1, 10, 274_000L, "Electronic",
        "2013-05-17T07:00:00Z", 1.29, "USD", "USA", "notExplicit",
        artworkUrl100 = "https://example.com/art.jpg",
    )

    @Test fun catalogAndDetailsExposeFormattedValuesAndPreserveFavoriteData() = runTest(dispatcher) {
        val previousLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            val repository = FakeRepository().apply { tracks = listOf(sampleTrack) }
            val catalog = CatalogViewModel(SearchTracksUseCase(repository))
            val details = DetailsViewModel(GetTrackUseCase(repository), SavedStateHandle(mapOf("trackId" to 123L)))
            advanceUntilIdle()
            val track = catalog.uiState.value.tracks.single()
            assertEquals("4:34", track.duration)
            assertEquals("$1.29", track.price)
            assertEquals("17 May 2013", track.releaseDate)
            assertEquals(track, (details.uiState.value as DetailsUiState.Content).track)
            assertEquals(sampleTrack, track.source)
        } finally {
            Locale.setDefault(previousLocale)
        }
    }

    @Test fun favoritesMapUpdatesAndMissingMetadataBeforeDisplay() = runTest(dispatcher) {
        val tracks = MutableStateFlow(listOf(sampleTrack))
        val model = FavoritesViewModel(tracks)
        assertNull(model.uiState.value)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect() }
        runCurrent()
        assertEquals("4:34", model.uiState.value!!.single().duration)
        tracks.value = listOf(sampleTrack.copy(trackTimeMillis = null, trackPrice = null, releaseDate = null))
        runCurrent()
        val track = model.uiState.value!!.single()
        assertEquals("—", track.duration)
        assertEquals("—", track.price)
        assertEquals("—", track.releaseDate)
        tracks.value = emptyList()
        runCurrent()
        assertTrue(model.uiState.value!!.isEmpty())
    }

    @Test fun loadingErrorRetryAndEmptyResults() = runTest(dispatcher) {
        val repository = FakeRepository().apply { failure = true }
        val model = CatalogViewModel(SearchTracksUseCase(repository))
        assertTrue(model.uiState.value.isLoading)
        advanceUntilIdle()
        assertEquals(FailureReason.Connection, model.uiState.value.error)
        repository.failure = false
        model.retry()
        assertTrue(model.uiState.value.isLoading)
        advanceUntilIdle()
        assertNull(model.uiState.value.error)
        assertFalse(model.uiState.value.isLoading)
        assertTrue(model.uiState.value.tracks.isEmpty())
    }

    @Test fun searchTrimsQueryAndBlankDoesNotSendRequest() = runTest(dispatcher) {
        val repository = FakeRepository()
        val saved = SavedStateHandle()
        val model = CatalogViewModel(SearchTracksUseCase(repository), saved)
        advanceUntilIdle()
        model.changeQuery("  Muse  ")
        model.search()
        advanceUntilIdle()
        assertEquals("Muse", repository.terms.last())
        assertEquals("Muse", saved.get<String>("submittedQuery"))
        model.changeQuery("  ")
        model.search()
        advanceUntilIdle()
        assertEquals(2, repository.terms.size)
    }

    @Test fun cancelledSearchDoesNotReplaceLatestResultWithError() = runTest(dispatcher) {
        val repository = FakeRepository()
        val model = CatalogViewModel(SearchTracksUseCase(repository))
        advanceUntilIdle()
        model.changeQuery("slow")
        model.search()
        runCurrent()
        model.changeQuery("new")
        model.search()
        advanceUntilIdle()
        assertEquals("new", model.uiState.value.submittedQuery)
        assertNull(model.uiState.value.error)
        assertFalse(model.uiState.value.isLoading)
    }

    @Test fun detailsErrorRetryNotFoundAndInvalidId() = runTest(dispatcher) {
        val repository = FakeRepository().apply { failure = true }
        val useCase = GetTrackUseCase(repository)
        val model = DetailsViewModel(useCase, SavedStateHandle(mapOf("trackId" to 123L)))
        assertEquals(DetailsUiState.Loading, model.uiState.value)
        advanceUntilIdle()
        assertEquals(DetailsUiState.Error(FailureReason.Server), model.uiState.value)
        repository.failure = false
        model.retry()
        advanceUntilIdle()
        assertEquals(DetailsUiState.NotFound, model.uiState.value)
        assertEquals(DetailsUiState.NotFound, DetailsViewModel(useCase, SavedStateHandle()).uiState.value)
    }

    @Test fun optionalMetadataIsSafeToDisplay() {
        assertEquals("—", formatDuration(null))
        assertEquals("—", formatDuration(-1))
        assertEquals("10:00", formatDuration(600_000))
        assertEquals("—", formatPrice(null, "USD"))
        assertEquals("—", formatReleaseDate("invalid"))
    }
}
