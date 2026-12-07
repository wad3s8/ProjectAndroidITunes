package com.example.projectandroid.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import com.example.projectandroid.MusicApplication
import com.example.projectandroid.R
import kotlinx.coroutines.flow.Flow

private enum class Tab(val route: String, val label: Int, val icon: Int) {
    Music("music", R.string.music, R.drawable.ic_music),
    Favorites("favorites", R.string.favorites, R.drawable.ic_heart),
    Settings("settings", R.string.settings, R.drawable.ic_settings),
}

@Composable
fun MusicApp(
    factory: ViewModelProvider.Factory = (LocalContext.current.applicationContext as MusicApplication).viewModelFactory,
) {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val catalog: CatalogViewModel = viewModel(factory = factory)
    val catalogState by catalog.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = entry?.destination?.hierarchy?.any { it.route == tab.route } == true,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            BadgedBox(badge = {
                                if (tab == Tab.Settings && catalogState.filtersActive) {
                                    val description = stringResource(R.string.active_filters)
                                    Badge(modifier = Modifier.semantics { contentDescription = description },
                                        containerColor = Color(0xFFF58A12))
                                }
                            }) { Icon(painterResource(tab.icon), contentDescription = null) }
                        },
                        label = { Text(stringResource(tab.label)) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(navController, startDestination = Tab.Music.route, modifier = Modifier.padding(padding)) {
            navigation(startDestination = "catalog", route = Tab.Music.route) {
                composable("catalog") {
                    CatalogScreen(catalogState, catalog::changeQuery, catalog::search, catalog::retry) {
                        navController.navigate("track/$it")
                    }
                }
                composable("track/{trackId}", arguments = listOf(navArgument("trackId") { type = NavType.LongType })) {
                    val model: DetailsViewModel = viewModel(factory = factory)
                    val state by model.uiState.collectAsStateWithLifecycle()
                    ScreenEvents(model.events, snackbar)
                    DetailsScreen(state, onBack = { navController.popBackStack() }, onRetry = model::retry,
                        onFavoriteClick = model::toggleFavorite)
                }
            }
            navigation(startDestination = "favorite_list", route = Tab.Favorites.route) {
                composable("favorite_list") {
                    val model: FavoritesViewModel = viewModel(factory = factory)
                    val state by model.uiState.collectAsStateWithLifecycle()
                    FavoritesScreen(state, model::retry) { navController.navigate("favorite/$it") }
                }
                composable("favorite/{trackId}", arguments = listOf(navArgument("trackId") { type = NavType.LongType })) {
                    val model: FavoriteDetailsViewModel = viewModel(factory = factory)
                    val state by model.uiState.collectAsStateWithLifecycle()
                    ScreenEvents(model.events, snackbar, onBack = { navController.popBackStack() })
                    DetailsScreen(state, onBack = { navController.popBackStack() }, onRetry = model::retry,
                        onFavoriteClick = model::remove)
                }
            }
            composable(Tab.Settings.route) {
                val model: FiltersViewModel = viewModel(factory = factory)
                val state by model.uiState.collectAsStateWithLifecycle()
                ScreenEvents(model.events, snackbar, onCatalog = {
                    navController.navigate("catalog") {
                        popUpTo("catalog")
                        launchSingleTop = true
                    }
                })
                FiltersScreen(state, model::genre, model::hideExplicit, model::reset, model::apply)
            }
        }
    }
}

/** UI renders effects chosen by the ViewModel; it does not catch storage failures. */
@Composable
private fun ScreenEvents(
    events: Flow<UiEvent>,
    snackbar: SnackbarHostState,
    onBack: () -> Unit = {},
    onCatalog: () -> Unit = {},
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val back by rememberUpdatedState(onBack)
    val catalog by rememberUpdatedState(onCatalog)
    LaunchedEffect(events, owner, snackbar) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            events.collect { event ->
                when (event) {
                    is UiEvent.Message -> snackbar.showSnackbar(context.getString(event.text))
                    UiEvent.Back -> back()
                    UiEvent.OpenCatalog -> catalog()
                }
            }
        }
    }
}
