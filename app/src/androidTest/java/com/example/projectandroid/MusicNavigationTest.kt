package com.example.projectandroid

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.projectandroid.domain.*
import com.example.projectandroid.ui.*
import com.example.projectandroid.ui.theme.ProjectAndroidTheme
import org.junit.Rule
import org.junit.Test
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class MusicNavigationTest {
    private val filters = object : FiltersRepository {
        override val applied = MutableStateFlow(CatalogFilters())
        override suspend fun apply(filters: CatalogFilters) { applied.value = filters }
    }
    private val favorites = object : FavoritesRepository {
        val saved = MutableStateFlow<List<Track>>(emptyList())
        override fun observeTracks() = saved
        override fun observeTrack(id: Long) = saved.map { list -> list.find { it.trackId == id } }
        override suspend fun setFavorite(track: Track, favorite: Boolean) {
            saved.value = if (favorite) listOf(track) else emptyList()
        }
    }
    @get:Rule val compose = createComposeRule()
    private val track = Track(42, "Test song", "Artist", "Album", 1, 10,
        120000, "Electronic", null, null, null, "USA", null)
    private val repository = object : TrackRepository {
        override suspend fun searchTracks(term: String, limit: Int) = listOf(track)
        override suspend fun getTrack(id: Long) = track.takeIf { it.trackId == id }
    }

    @Test fun listDetailsTabsAndBack() {
        compose.setContent {
            ProjectAndroidTheme { MusicApp(musicViewModelFactory(
                SearchTracksUseCase(repository), GetTrackUseCase(repository), filters, favorites)) }
        }
        compose.waitUntil(5000) { compose.onAllNodesWithTag("track_42").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("track_list").performScrollToNode(hasTestTag("track_42"))
        compose.onNodeWithTag("track_42").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("track_details").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Test song").assertIsDisplayed()
        compose.onNode(hasText("Избранное") and hasClickAction()).performClick()
        compose.onNode(hasText("Избранное") and hasClickAction()).assertIsSelected()
        compose.onNode(hasText("Настройки") and hasClickAction()).performClick()
        compose.onNode(hasText("Настройки") and hasClickAction()).assertIsSelected()
        compose.onNode(hasText("Музыка") and hasClickAction()).performClick()
        compose.onNodeWithTag("track_details").assertIsDisplayed()
        compose.onNodeWithContentDescription("Назад").performClick()
        compose.onNodeWithTag("track_42").assertIsDisplayed()
    }

    @Test fun errorOffersRetry() {
        var retries = 0
        compose.setContent {
            ProjectAndroidTheme {
                DetailsScreen(DetailsUiState.Error(FailureReason.Connection), {}, { retries++ })
            }
        }
        compose.onNodeWithTag("network_error").assertIsDisplayed()
        compose.onNodeWithText("Повторить").performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals(1, retries) }
    }

    @Test fun settingsApplyAndResetAutomaticallyRefreshCatalog() {
        compose.setContent {
            ProjectAndroidTheme { MusicApp(musicViewModelFactory(
                SearchTracksUseCase(repository), GetTrackUseCase(repository), filters, favorites)) }
        }
        compose.waitUntil(5000) { compose.onAllNodesWithTag("track_42").fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("Настройки") and hasClickAction()).performClick()
        compose.onNodeWithText("Жанр").performTextInput("Pop")
        compose.onNodeWithText("Готово").performClick()
        compose.onNodeWithText("Ничего не найдено. Измените запрос или фильтры.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Применены фильтры", useUnmergedTree = true).assertExists()
        compose.onNode(hasText("Настройки") and hasClickAction()).performClick()
        compose.onNodeWithText("Сбросить").performClick()
        compose.onNodeWithText("Готово").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("track_42").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Применены фильтры", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun favoriteCanBeOpenedOfflineAndRemovedBeforeReturningToList() {
        compose.setContent {
            ProjectAndroidTheme { MusicApp(musicViewModelFactory(
                SearchTracksUseCase(repository), GetTrackUseCase(repository), filters, favorites)) }
        }
        compose.waitUntil(5000) { compose.onAllNodesWithTag("track_42").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("track_42").performClick()
        compose.onNodeWithText("В избранное").performClick()
        compose.onNodeWithText("Убрать из избранного").assertIsDisplayed()
        compose.onNode(hasText("Избранное") and hasClickAction()).performClick()
        compose.onNodeWithTag("track_42").performClick()
        compose.onNodeWithText("Test song").assertIsDisplayed()
        compose.onNodeWithText("Убрать из избранного").performClick()
        compose.onNodeWithText("Пока нет избранных треков. Откройте трек и нажмите «В избранное».").assertIsDisplayed()
    }

    @Test fun loadingIsVisible() {
        compose.setContent {
            ProjectAndroidTheme { DetailsScreen(DetailsUiState.Loading, {}, {}) }
        }
        compose.onNodeWithTag("loading").assertIsDisplayed()
    }
}
