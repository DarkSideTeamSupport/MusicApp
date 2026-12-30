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
    "youtube" -> "YouTube"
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

data class PlaylistImportProgress(
    val status: String = "queued",
    val source: String = "",
    val title: String = "",
    val total: Int = 0,
    val done: Int = 0,
    val added: Int = 0,
    val failed: Int = 0,
    val skipped: Int = 0,
    val current: String? = null,
    val error: String? = null,
) {
    val running: Boolean get() = status == "queued" || status == "running"
    val jobFailed: Boolean get() = status == "failed"
    val finished: Boolean get() = status == "done"
    val sourceLabel: String
        get() = when (source) {
            "spotify" -> "Spotify"
            "yandex" -> "Яндекс.Музыка"
            else -> source
        }
}

data class ImportJobUi(
    val id: String,
    val source: String = "",
    val title: String = "",
    val total: Int = 0,
    val done: Int = 0,
    val added: Int = 0,
    val failed: Int = 0,
    val skipped: Int = 0,
    val current: String? = null,
    val status: String = "queued",
    val error: String? = null,
    val pending: Boolean = false,
    val notified: Boolean = false,
) {
    val running: Boolean get() = status == "queued" || status == "running"
    val jobFailed: Boolean get() = status == "failed"
    val finished: Boolean get() = status == "done" || status == "failed"
    val sourceLabel: String
        get() = when (source) {
            "spotify" -> "Spotify"
            "yandex" -> "Яндекс.Музыка"
            else -> source
        }
}
