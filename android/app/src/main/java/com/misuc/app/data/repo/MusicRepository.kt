package com.misuc.app.data.repo

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import com.misuc.app.BuildConfig
import com.misuc.app.data.api.LoginRequestDto
import com.misuc.app.data.api.ExternalDownloadRequestDto
import com.misuc.app.data.api.ImportPlaylistRequestDto
import com.misuc.app.data.api.ImportPlaylistStartDto
import com.misuc.app.data.api.ImportPlaylistTrackDto
import com.misuc.app.data.api.MisucApi
import com.misuc.app.data.api.PlaylistCreateDto
import com.misuc.app.data.api.PlaylistTrackAddDto
import com.misuc.app.data.api.RegisterRequestDto
import com.misuc.app.data.api.TrackUploadCompleteDto
import com.misuc.app.data.api.TrackUploadInitDto
import com.misuc.app.data.demo.DemoCatalog
import com.misuc.app.data.local.OfflineStore
import com.misuc.app.data.local.SessionStore
import com.misuc.app.data.local.SettingsStore
import com.misuc.app.data.model.Album
import com.misuc.app.data.model.Artist
import com.misuc.app.data.model.ExternalCandidate
import com.misuc.app.data.model.ExternalSearchResult
import com.misuc.app.data.model.Playlist
import com.misuc.app.data.model.PlaylistImportProgress
import com.misuc.app.data.model.ProviderError
import com.misuc.app.data.model.HomeFeed
import com.misuc.app.data.model.SearchHits
import com.misuc.app.data.model.SessionUser
import com.misuc.app.data.model.Track
import com.misuc.app.data.model.WaveSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import com.google.gson.JsonParser
import retrofit2.HttpException
import java.io.File
import java.util.UUID

data class ExternalDownloadOutcome(
    val trackId: String,
    val message: String,
)

data class PlaylistImportStart(
    val jobId: String,
    val source: String,
    val title: String,
    val total: Int,
)

class MusicRepository(
    private val api: MisucApi,
    private val sessionStore: SessionStore,
    private val resolver: ContentResolver,
    private val uploadClient: OkHttpClient,
    private val downloadClient: OkHttpClient,
    private val settingsStore: SettingsStore,
    private val offlineStore: OfflineStore,
) {
    private val _likedIds = MutableStateFlow<Set<String>>(emptySet())
    val likedIds: StateFlow<Set<String>> = _likedIds.asStateFlow()

    suspend fun androidUpdate() = runCatching { api.androidUpdate() }.getOrNull()

    suspend fun home(): HomeFeed = runCatching {
        val tracks = api.tracks().items.map { it.toModel() }
        val artists = api.artists().items.map { it.toModel() }
        val albums = api.albums().items.map { it.toModel() }
        val genres = api.genres().map { it.toModel() }
        if (tracks.isEmpty() && artists.isEmpty()) DemoCatalog.home()
        else HomeFeed(tracks, artists, albums, genres, fromDemo = false)
    }.getOrElse { DemoCatalog.home() }

    suspend fun search(query: String): SearchHits = search(query, null)

    suspend fun search(query: String, genreId: String?): SearchHits = runCatching {
        val dto = api.search(query, genre = genreId)
        SearchHits(
            tracks = dto.tracks.map { it.toModel() },
            artists = dto.artists.map { it.toModel() },
            albums = dto.albums.map { it.toModel() },
        )
    }.getOrElse { DemoCatalog.search(query) }

    suspend fun recommendations(limit: Int = 30): List<Track> = runCatching {
        api.recommendations(limit).map { it.toModel() }
    }.getOrElse { emptyList() }

    suspend fun wave(settings: WaveSettings, limit: Int = 30): List<Track>? = runCatching {
        api.wave(
            limit = limit,
            occupation = settings.occupation,
            character = settings.character,
            mood = settings.mood,
            language = settings.language,
        ).map { it.toModel() }
    }.getOrNull()

    suspend fun waveByTrack(trackId: String, limit: Int = 30): List<Track>? = runCatching {
        api.waveByTrack(trackId, limit).map { it.toModel() }
    }.getOrNull()

    suspend fun externalSearch(query: String): ExternalSearchResult {
        val dto = api.externalSearch(query)
        return ExternalSearchResult(
            candidates = dto.items.map { it.toModel() },
            providerErrors = dto.providerErrors.map { ProviderError(it.provider, it.reason) },
        )
    }

    suspend fun externalDownload(candidate: ExternalCandidate): ExternalDownloadOutcome {
        if (!isLoggedIn()) error("Нужно войти, чтобы скачать трек")
        val result = api.externalDownload(
            ExternalDownloadRequestDto(
                provider = candidate.provider.ifBlank { null },
                remoteId = candidate.remoteId,
                title = candidate.title,
                artist = candidate.artist,
            ),
        )
        val message = if (result.deduplicated) "Трек уже есть в каталоге" else "Трек добавлен в каталог"
        return ExternalDownloadOutcome(trackId = result.id, message = message)
    }

    suspend fun artist(id: String): Artist? = runCatching {
        api.artist(id).toModel()
    }.getOrElse { DemoCatalog.artist(id) }

    suspend fun album(id: String): Album? = runCatching {
        api.album(id).toModel()
    }.getOrElse { DemoCatalog.album(id) }

    suspend fun likes(): List<Track> = runCatching {
        api.likes().items.map { it.toModel() }
    }.getOrElse { emptyList() }

    suspend fun setLiked(trackId: String, liked: Boolean) {
        val previous = _likedIds.value
        _likedIds.value = if (liked) previous + trackId else previous - trackId
        val ok = runCatching {
            if (liked) api.like(trackId) else api.unlike(trackId)
        }.isSuccess
        if (!ok) _likedIds.value = previous
    }

    suspend fun track(id: String): Track? = runCatching { api.track(id).toModel() }.getOrNull()

    suspend fun playlists(): List<Playlist> = runCatching {
        api.playlists().items.map { it.toModel() }
    }.getOrElse { emptyList() }

    suspend fun playlistTracks(playlistId: String): List<Track> = runCatching {
        api.playlist(playlistId).tracks.map { it.toModel() }
    }.getOrElse { emptyList() }

    suspend fun addToPlaylist(playlistId: String, trackId: String): Playlist =
        api.addTrackToPlaylist(playlistId, PlaylistTrackAddDto(trackId)).toModel()

    suspend fun createPlaylist(title: String): Playlist {
        val dto = api.createPlaylist(UUID.randomUUID().toString(), PlaylistCreateDto(title.trim()))
        return dto.toModel()
    }

    suspend fun importPlaylist(url: String): PlaylistImportStart {
        if (!isLoggedIn()) error("Нужно войти, чтобы перенести плейлист")
        val trimmed = url.trim()
        return try {
            api.importPlaylist(ImportPlaylistRequestDto(url = trimmed)).toStart()
        } catch (error: HttpException) {
            if (error.code() != 503) throw error
            val key = yandexPlaylistKey(trimmed) ?: throw error
            val (title, tracks) = withContext(Dispatchers.IO) { fetchYandexPlaylist(key) }
            api.importPlaylist(
                ImportPlaylistRequestDto(source = "yandex", title = title, tracks = tracks),
            ).toStart()
        }
    }

    private fun ImportPlaylistStartDto.toStart() =
        PlaylistImportStart(jobId = jobId, source = source, title = title, total = total)

    private fun yandexPlaylistKey(url: String): String? {
        val uri = Uri.parse(url)
        if (!uri.host.orEmpty().contains("music.yandex")) return null
        val parts = uri.pathSegments
        val index = parts.indexOf("playlists")
        if (index < 0 || index + 1 >= parts.size) return null
        val key = parts[index + 1]
        val next = parts.getOrNull(index + 2)
        return if (next != null && next.isNotEmpty() && next.all { it.isDigit() }) "$key/$next" else key
    }

    private fun fetchYandexPlaylist(key: String): Pair<String, List<ImportPlaylistTrackDto>> {
        val path = if (key.contains("/")) "playlists/$key" else "playlist/$key"
        val request = Request.Builder()
            .url("https://api.music.yandex.net/$path")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android)")
            .header("Accept", "*/*")
            .header("X-Yandex-Music-Client", "YandexMusicDesktopAppWindows/5.0.0")
            .build()
        uploadClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Яндекс.Музыка вернула ${response.code}")
            val root = JsonParser.parseString(response.body?.string().orEmpty()).asJsonObject
            val result = root.getAsJsonObject("result") ?: error("Пустой ответ Яндекс.Музыки")
            val title = result.get("title")
                ?.takeIf { !it.isJsonNull }
                ?.asString
                ?.takeIf { it.isNotBlank() }
                ?: "Плейлист Яндекс.Музыки"
            val tracks = mutableListOf<ImportPlaylistTrackDto>()
            result.getAsJsonArray("tracks")?.forEach { element ->
                val track = runCatching { element.asJsonObject.getAsJsonObject("track") }.getOrNull()
                    ?: return@forEach
                val name = track.get("title")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                if (name.isEmpty()) return@forEach
                val artist = track.getAsJsonArray("artists")
                    ?.mapNotNull { node ->
                        runCatching { node.asJsonObject.get("name")?.takeIf { it.isJsonNull.not() }?.asString }
                            .getOrNull()
                    }
                    .orEmpty()
                    .joinToString(", ")
                    .ifBlank { "Unknown artist" }
                tracks += ImportPlaylistTrackDto(title = name, artist = artist)
            }
            return title to tracks
        }
    }

    suspend fun importStatus(jobId: String): PlaylistImportProgress =
        api.importPlaylistStatus(jobId).toModel()

    suspend fun login(email: String, password: String): SessionUser {
        val tokens = api.login(LoginRequestDto(email, password))
        sessionStore.saveTokens(tokens.accessToken, tokens.refreshToken)
        val me = api.me().toModel()
        sessionStore.saveProfile(me.email, me.displayName)
        return me
    }

    suspend fun register(email: String, password: String, displayName: String): SessionUser {
        api.register(RegisterRequestDto(email, password, displayName))
        return login(email, password)
    }

    suspend fun logout() = sessionStore.clear()

    suspend fun isLoggedIn(): Boolean = !sessionStore.accessToken().isNullOrBlank()

    suspend fun currentName(): String? = sessionStore.displayName.first()

    suspend fun currentEmail(): String? = sessionStore.currentEmail()

    val settings = settingsStore.settings

    suspend fun settingsSnapshot() = settingsStore.snapshot()

    suspend fun setAutoDownloadLikes(enabled: Boolean) = settingsStore.setAutoDownloadLikes(enabled)

    suspend fun setDownloadWifiOnly(enabled: Boolean) = settingsStore.setDownloadWifiOnly(enabled)

    suspend fun setDislikedTracks(tracks: List<Track>) = settingsStore.setDislikedTracks(tracks)

    fun downloadedCount(): Int = offlineStore.downloadedCount()

    fun isDownloaded(trackId: String): Boolean = offlineStore.isReady(trackId)

    fun isWifi(): Boolean = offlineStore.isWifi()

    fun clearDownloads() = offlineStore.clear()

    suspend fun uploadTrack(uri: Uri, title: String, artist: String, album: String?): String {
        if (!isLoggedIn()) error("Нужно войти, чтобы загрузить трек")
        val payload = withContext(Dispatchers.IO) { readAudio(uri) }
        val init = api.initTrackUpload(
            UUID.randomUUID().toString(),
            TrackUploadInitDto(
                title = title.trim(),
                artistName = artist.trim(),
                albumTitle = album?.trim()?.ifBlank { null },
                mimeType = payload.mime,
                sizeBytes = payload.bytes.size.toLong(),
            ),
        )
        withContext(Dispatchers.IO) {
            val body = payload.bytes.toRequestBody(payload.mime.toMediaType())
            val request = Request.Builder()
                .url(rewriteHost(init.uploadUrl))
                .put(body)
                .header("Content-Type", payload.mime)
                .build()
            uploadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("Хранилище отклонило файл (${response.code})")
            }
        }
        val done = api.completeTrackUpload(TrackUploadCompleteDto(init.uploadId))
        return if (done.status == "approved") {
            "Трек загружен и доступен в каталоге"
        } else {
            "Трек загружен и отправлен на модерацию"
        }
    }

    fun streamUrl(track: Track, demo: Boolean): String {
        return offlineStore.localUri(track.id) ?: remoteStreamUrl(track, demo)
    }

    suspend fun downloadTrack(track: Track, demo: Boolean): Boolean {
        if (offlineStore.isReady(track.id)) return true
        val url = remoteStreamUrl(track, demo)
        return withContext(Dispatchers.IO) {
            val dest = offlineStore.fileFor(track.id)
            val part = File(dest.path + ".part")
            runCatching {
                downloadClient.newCall(Request.Builder().url(url).build()).execute().use { response ->
                    if (!response.isSuccessful) error("download ${response.code}")
                    val body = response.body ?: error("empty body")
                    part.outputStream().use { output -> body.byteStream().copyTo(output) }
                }
                if (part.length() <= 1024L) error("file too small")
                if (dest.exists()) dest.delete()
                if (!part.renameTo(dest)) {
                    part.copyTo(dest, overwrite = true)
                    part.delete()
                }
                dest.exists() && dest.length() > 1024L
            }.getOrElse {
                part.delete()
                false
            }
        }
    }

    private fun remoteStreamUrl(track: Track, demo: Boolean): String {
        return if (demo || track.id.startsWith("t")) {
            DemoCatalog.streamUrl(track.id)
        } else {
            val base = BuildConfig.API_BASE_URL.trimEnd('/') + "/tracks/${track.id}/audio"
            val key = BuildConfig.STREAM_ACCESS_KEY
            if (key.isBlank()) base else base + "?key=" + Uri.encode(key)
        }
    }

    private fun readAudio(uri: Uri): AudioPayload {
        val mime = normalizeMime(resolver.getType(uri), uri)
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Не удалось прочитать файл")
        if (bytes.isEmpty()) error("Файл пустой")
        if (bytes.size > 52_428_800) error("Файл больше 50 МБ")
        return AudioPayload(bytes, mime)
    }

    private fun normalizeMime(raw: String?, uri: Uri): String {
        val mime = raw?.lowercase().orEmpty()
        return when {
            mime in ALLOWED -> mime
            mime == "audio/mp3" || mime == "audio/x-mpeg" -> "audio/mpeg"
            mime == "audio/x-m4a" || mime == "audio/m4a" -> "audio/mp4"
            uri.toString().endsWith(".mp3", true) -> "audio/mpeg"
            uri.toString().endsWith(".m4a", true) -> "audio/mp4"
            uri.toString().endsWith(".flac", true) -> "audio/flac"
            uri.toString().endsWith(".ogg", true) -> "audio/ogg"
            uri.toString().endsWith(".wav", true) -> "audio/wav"
            uri.toString().endsWith(".aac", true) -> "audio/aac"
            else -> error("Поддерживаются MP3, M4A, AAC, FLAC, OGG и WAV")
        }
    }

    fun displayName(uri: Uri): String {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                return cursor.getString(0).substringBeforeLast('.')
            }
        }
        return "Новый трек"
    }

    private fun rewriteHost(url: String): String {
        return url
            .replace("://localhost", "://10.0.2.2")
            .replace("://127.0.0.1", "://10.0.2.2")
    }

    private data class AudioPayload(val bytes: ByteArray, val mime: String)

    companion object {
        private val ALLOWED = setOf(
            "audio/mpeg",
            "audio/mp4",
            "audio/aac",
            "audio/flac",
            "audio/ogg",
            "audio/wav",
            "audio/x-wav",
        )
    }
}
