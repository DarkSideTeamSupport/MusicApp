package com.misuc.app.data.model

data class Track(
    val id: String,
    val title: String,
    val artistId: String,
    val artistName: String,
    val albumId: String?,
    val durationSec: Int,
    val likesCount: Int,
    val playsCount: Int,
)

data class Artist(
    val id: String,
    val name: String,
    val bio: String? = null,
)

data class Album(
    val id: String,
    val title: String,
    val artistId: String,
    val artistName: String,
)

data class Genre(
    val id: String,
    val name: String,
    val slug: String,
)

data class Playlist(
    val id: String,
    val title: String,
    val trackCount: Int = 0,
)

data class SearchHits(
    val tracks: List<Track> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val albums: List<Album> = emptyList(),
)

data class ExternalCandidate(
    val remoteId: String,
    val title: String,
    val artist: String,
    val provider: String = "",
    val durationSec: Int = 0,
) {
    val providerLabel: String
        get() = providerLabel(provider)
}

fun providerLabel(provider: String): String = when (provider) {
    "hitmo" -> "hitmo.net"
    "tunemir" -> "tunemir.com"
    "drivemusic" -> "drivemusic.club"
    "mp3xa" -> "mp3xa.me"
    "muzkit" -> "muzkit.net"
    "pixabay" -> "pixabay.com"
    else -> provider
}

data class ProviderError(
    val provider: String,
    val reason: String,
) {
    val label: String
        get() = providerLabel(provider)
}

data class ExternalSearchResult(
    val candidates: List<ExternalCandidate> = emptyList(),
    val providerErrors: List<ProviderError> = emptyList(),
)

data class HomeFeed(
    val tracks: List<Track>,
    val artists: List<Artist>,
    val albums: List<Album>,
    val genres: List<Genre>,
    val fromDemo: Boolean,
)

data class SessionUser(
    val id: String,
    val email: String,
    val displayName: String,
)
