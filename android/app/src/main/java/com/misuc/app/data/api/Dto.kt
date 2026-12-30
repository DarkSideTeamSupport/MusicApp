package com.misuc.app.data.api

import com.google.gson.annotations.SerializedName
import com.misuc.app.data.model.Album
import com.misuc.app.data.model.Artist
import com.misuc.app.data.model.Genre
import com.misuc.app.data.model.Playlist
import com.misuc.app.data.model.SessionUser
import com.misuc.app.data.model.Track

data class CursorPageDto<T>(
    val items: List<T> = emptyList(),
    @SerializedName("next_cursor") val nextCursor: String? = null,
)

data class TrackDto(
    val id: String,
    val title: String,
    @SerializedName("artist_id") val artistId: String,
    @SerializedName("artist_name") val artistName: String,
    @SerializedName("album_id") val albumId: String? = null,
    @SerializedName("duration_sec") val durationSec: Int? = null,
    @SerializedName("likes_count") val likesCount: Int = 0,
    @SerializedName("plays_count") val playsCount: Int = 0,
) {
    fun toModel() = Track(
        id = id,
        title = title,
        artistId = artistId,
        artistName = artistName,
        albumId = albumId,
        durationSec = durationSec ?: 0,
        likesCount = likesCount,
        playsCount = playsCount,
    )
}

data class ArtistDto(
    val id: String,
    val name: String,
    val bio: String? = null,
) {
    fun toModel() = Artist(id = id, name = name, bio = bio)
}

data class AlbumDto(
    val id: String,
    val title: String,
    @SerializedName("artist_id") val artistId: String,
    @SerializedName("artist_name") val artistName: String,
) {
    fun toModel() = Album(id = id, title = title, artistId = artistId, artistName = artistName)
}

data class GenreDto(
    val id: String,
    val name: String,
    val slug: String,
) {
    fun toModel() = Genre(id = id, name = name, slug = slug)
}

data class SearchDto(
    val tracks: List<TrackDto> = emptyList(),
    val artists: List<ArtistDto> = emptyList(),
    val albums: List<AlbumDto> = emptyList(),
)

data class LoginRequestDto(
    val email: String,
    val password: String,
)

data class RegisterRequestDto(
    val email: String,
    val password: String,
    @SerializedName("display_name") val displayName: String,
)

data class TokenPairDto(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("refresh_token") val refreshToken: String,
)

data class UserDto(
    val id: String,
    val email: String,
    @SerializedName("display_name") val displayName: String,
) {
    fun toModel() = SessionUser(id = id, email = email, displayName = displayName)
}

data class PlaylistDto(
    val id: String,
    val title: String,
) {
    fun toModel() = Playlist(id = id, title = title)
}

data class PlaylistDetailDto(
    val id: String,
    val title: String,
    val tracks: List<TrackDto> = emptyList(),
) {
    fun toModel() = Playlist(id = id, title = title, trackCount = tracks.size)
}

data class PlaylistTrackAddDto(
    @SerializedName("track_id") val trackId: String,
)

data class PlaylistCreateDto(
    val title: String,
    @SerializedName("is_public") val isPublic: Boolean = false,
)

data class ImportPlaylistTrackDto(
    val title: String,
    val artist: String,
)

data class ImportPlaylistRequestDto(
    val url: String? = null,
    val source: String? = null,
    val title: String? = null,
    val tracks: List<ImportPlaylistTrackDto>? = null,
)

data class ImportPlaylistStartDto(
    @SerializedName("job_id") val jobId: String,
    val source: String = "",
    val title: String = "",
    val total: Int = 0,
)

data class ImportPlaylistStatusDto(
    @SerializedName("job_id") val jobId: String,
    val status: String = "",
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
    fun toModel() = com.misuc.app.data.model.PlaylistImportProgress(
        status = status,
        source = source,
        title = title,
        total = total,
        done = done,
        added = added,
        failed = failed,
        skipped = skipped,
        current = current,
        error = error,
    )
}

data class LikeDto(
    val liked: Boolean = true,
)

data class TrackUploadInitDto(
    val title: String,
    @SerializedName("artist_name") val artistName: String,
    @SerializedName("album_title") val albumTitle: String? = null,
    @SerializedName("genre_ids") val genreIds: List<String> = emptyList(),
    @SerializedName("mime_type") val mimeType: String,
    @SerializedName("size_bytes") val sizeBytes: Long,
)

data class UploadInitDto(
    @SerializedName("upload_id") val uploadId: String,
    @SerializedName("object_key") val objectKey: String,
    @SerializedName("upload_url") val uploadUrl: String,
    @SerializedName("expires_in") val expiresIn: Int,
)

data class TrackUploadCompleteDto(
    @SerializedName("track_id") val trackId: String,
)

data class UploadCompleteDto(
    val id: String,
    val status: String,
)

data class AppUpdateDto(
    @SerializedName("version_code") val versionCode: Int = 0,
    @SerializedName("version_name") val versionName: String = "",
    @SerializedName("apk_url") val apkUrl: String = "",
    val message: String = "",
)

data class ExternalCandidateDto(
    @SerializedName("remote_id") val remoteId: String,
    val title: String,
    val artist: String,
    val provider: String = "",
    @SerializedName("duration_sec") val durationSec: Int? = null,
) {
    fun toModel() = com.misuc.app.data.model.ExternalCandidate(
        remoteId = remoteId,
        title = title,
        artist = artist,
        provider = provider,
        durationSec = durationSec ?: 0,
    )
}

data class ExternalSearchDto(
    val items: List<ExternalCandidateDto> = emptyList(),
    @SerializedName("provider_errors") val providerErrors: List<ExternalProviderErrorDto> = emptyList(),
)

data class ExternalProviderErrorDto(
    val provider: String = "",
    val reason: String = "",
)

data class ExternalDownloadRequestDto(
    val provider: String? = null,
    @SerializedName("remote_id") val remoteId: String,
    val title: String? = null,
    val artist: String? = null,
)

data class ExternalDownloadDto(
    val id: String,
    val status: String = "",
    val title: String = "",
    val artist: String = "",
    val deduplicated: Boolean = false,
)
