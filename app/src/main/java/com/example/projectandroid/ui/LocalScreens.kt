package com.example.projectandroid.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.projectandroid.R

@Composable
internal fun FiltersScreen(
    state: FiltersUiState,
    onGenre: (String) -> Unit,
    onHideExplicit: (Boolean) -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(R.string.filters), style = MaterialTheme.typography.headlineLarge)
        OutlinedTextField(state.draft.genre, onGenre, Modifier.fillMaxWidth(), singleLine = true,
            enabled = !state.saving, label = { Text(stringResource(R.string.genre)) })
        Row(Modifier.fillMaxWidth().toggleable(state.draft.hideExplicit, enabled = !state.saving,
            role = Role.Switch, onValueChange = onHideExplicit),
            verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.hide_explicit), Modifier.weight(1f))
            Switch(state.draft.hideExplicit, onCheckedChange = null, enabled = !state.saving)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onDone, enabled = !state.saving) { Text(stringResource(R.string.done)) }
            TextButton(onClick = onReset, enabled = !state.saving) { Text(stringResource(R.string.reset)) }
        }
        if (state.saving) LinearProgressIndicator()
    }
}

@Composable
internal fun FavoritesScreen(state: FavoritesUiState, onRetry: () -> Unit, onTrackClick: (Long) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text(stringResource(R.string.favorites), style = MaterialTheme.typography.headlineLarge) }
        when (state) {
            FavoritesUiState.Loading -> item { CircularProgressIndicator() }
            FavoritesUiState.Error -> item {
                Text(stringResource(R.string.favorite_read_error))
                Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
            }
            is FavoritesUiState.Content -> {
                if (state.tracks.isEmpty()) item { Text(stringResource(R.string.empty_favorites)) }
                else items(state.tracks, key = { it.trackId }) { track -> TrackRow(track) { onTrackClick(track.trackId) } }
            }
        }
    }
}
