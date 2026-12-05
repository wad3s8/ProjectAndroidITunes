package com.example.projectandroid.ui

import com.example.projectandroid.data.Track

/** Display values prepared by the ViewModels for both catalog and details. */
data class TrackUiModel(
    val trackId: Long,
    val trackName: String,
    val artistName: String,
    val collectionName: String,
    val trackNumber: Int,
    val trackCount: Int,
    val duration: String,
    val price: String,
    val releaseDate: String,
    val primaryGenreName: String?,
    val country: String?,
    val trackExplicitness: String?,
)

internal fun Track.toUiModel() = TrackUiModel(
    trackId = trackId,
    trackName = trackName,
    artistName = artistName,
    collectionName = collectionName,
    trackNumber = trackNumber,
    trackCount = trackCount,
    duration = formatDuration(trackTimeMillis),
    price = formatPrice(trackPrice, currency),
    releaseDate = formatReleaseDate(releaseDate),
    primaryGenreName = primaryGenreName,
    country = country,
    trackExplicitness = trackExplicitness,
)
