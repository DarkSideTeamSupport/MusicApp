package com.misuc.app.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.misuc.app.data.demo.DemoCatalog
import com.misuc.app.data.model.Album
import com.misuc.app.data.model.Artist
import com.misuc.app.data.model.ExternalCandidate
import com.misuc.app.data.model.Playlist
import com.misuc.app.data.model.PlaylistImportProgress
import com.misuc.app.data.model.ProviderError
import com.misuc.app.data.model.HomeFeed
import com.misuc.app.data.model.SearchHits
import com.misuc.app.data.model.Track
import com.misuc.app.data.repo.MusicRepository
import com.misuc.app.di.AppContainer
import com.misuc.app.player.PlayerController
import com.misuc.app.player.PlayerUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

private const val SEARCH_DEBOUNCE_MS = 250L

data class CatalogState(
    val loading: Boolean = true,
    val feed: HomeFeed? = null,
    val likedIds: Set<String> = emptySet(),
    val likedTracks: List<Track> = emptyList(),
    val searchQuery: String = "",
    val searchHits: SearchHits = SearchHits(),
    val externalCandidates: List<ExternalCandidate> = emptyList(),
    val externalBusy: Boolean = false,
    val externalDownloadingIds: Set<String> = emptySet(),
    val externalDownloadedIds: Set<String> = emptySet(),
    val externalMessage: String? = null,
    val playlists: List<Playlist> = emptyList(),
    val playlistPickerTrack: Track? = null,
    val playlistBusy: Boolean = false,
    val playlistMessage: String? = null,
    val importUrl: String = "",
    val importBusy: Boolean = false,
    val importProgress: PlaylistImportProgress? = null,
    val importMessage: String? = null,
    val error: String? = null,
    val userName: String? = null,
    val loggedIn: Boolean = false,
    val uploadBusy: Boolean = false,
    val uploadMessage: String? = null,
    val menuTrack: Track? = null,
    val updateVersionName: String? = null,
    val updateMessage: String? = null,
    val updateApkUrl: String? = null,
)


class MisucViewModel(
    private val repository: MusicRepository,
    private val player: PlayerController,
) : ViewModel() {
    private val demoFeed = DemoCatalog.home()
    private val _catalog = MutableStateFlow(
        CatalogState(
            loading = true,
            feed = demoFeed,
            likedTracks = demoFeed.tracks.take(3),
            likedIds = demoFeed.tracks.take(3).map { it.id }.toSet(),
        ),
    )
    val catalog: StateFlow<CatalogState> = _catalog
    val playerState: StateFlow<PlayerUiState> = player.state
    private var searchJob: Job? = null
    private var importJob: Job? = null

    init {
        player.bindUrlResolver { track ->
            repository.streamUrl(track, _catalog.value.feed?.fromDemo != false)
        }
        player.bindFallbackResolver { track -> DemoCatalog.streamUrl(track.id) }
        viewModelScope.launch {
            _catalog.value = _catalog.value.copy(
                loggedIn = repository.isLoggedIn(),
                userName = repository.currentName(),
            )
        }
        viewModelScope.launch {
            repository.likedIds.collect { ids ->
                if (_catalog.value.feed?.fromDemo == false) {
                    _catalog.value = _catalog.value.copy(likedIds = ids)
                }
            }
        }
        refresh()
        checkUpdate()
    }

    fun checkUpdate() {
        viewModelScope.launch {
            val remote = repository.androidUpdate() ?: return@launch
            if (remote.versionCode > com.misuc.app.BuildConfig.VERSION_CODE) {
                _catalog.value = _catalog.value.copy(
                    updateVersionName = remote.versionName,
                    updateMessage = remote.message,
                    updateApkUrl = remote.apkUrl,
                )
            }
        }
    }

    fun dismissUpdate() {
        _catalog.value = _catalog.value.copy(
            updateVersionName = null,
            updateMessage = null,
            updateApkUrl = null,
        )
    }

    fun refresh() {
        viewModelScope.launch { reloadFeed() }
    }

    private suspend fun reloadFeed() {
        _catalog.value = _catalog.value.copy(loading = true, error = null)
        val feed = repository.home()
        val demo = feed.fromDemo
        val likes = repository.likes()
        val likedTracks = if (demo) feed.tracks.take(3) else likes
        _catalog.value = _catalog.value.copy(
            loading = false,
            feed = feed,
            likedTracks = likedTracks,
            likedIds = if (demo) likedTracks.map { it.id }.toSet() else repository.likedIds.value,
            loggedIn = repository.isLoggedIn(),
            userName = repository.currentName() ?: _catalog.value.userName,
        )
    }

    fun search(query: String) {
        _catalog.value = _catalog.value.copy(
            searchQuery = query,
            externalCandidates = emptyList(),
            externalMessage = null,
            externalDownloadedIds = emptySet(),
        )
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            val hits = if (query.trim().length < 2) SearchHits() else repository.search(query)
            if (_catalog.value.searchQuery == query) {
                _catalog.value = _catalog.value.copy(searchHits = hits)
            }
        }
    }

    fun searchExternal() {
        val query = _catalog.value.searchQuery.trim()
        if (query.length < 2) return
        viewModelScope.launch {
            _catalog.value = _catalog.value.copy(externalBusy = true, externalMessage = null)
            val outcome = runCatching { repository.externalSearch(query) }
            val result = outcome.getOrNull()
            if (result == null) {
                _catalog.value = _catalog.value.copy(
                    externalBusy = false,
                    externalMessage = searchFailureMessage(outcome.exceptionOrNull()),
                )
                return@launch
            }
            val problems = result.providerErrors.joinToString("; ") { providerProblem(it) }
            val message = when {
                result.candidates.isEmpty() && problems.isNotEmpty() -> "$problems. Других результатов нет"
                result.candidates.isEmpty() -> "Ничего не нашлось ни на одном из сайтов-источников"
                problems.isNotEmpty() -> "$problems. Показаны результаты из доступных источников"
                else -> null
            }
            _catalog.value = _catalog.value.copy(
                externalBusy = false,
                externalCandidates = result.candidates,
                externalMessage = message,
            )
        }
    }

    private fun providerProblem(error: ProviderError): String = when (error.reason) {
        "blocked" -> "${error.label}: доступ ограничен"
        "network" -> "${error.label}: нет связи"
        "timeout" -> "${error.label}: сайт не ответил вовремя"
        "unavailable" -> "${error.label}: сайт не отвечает"
        else -> "${error.label}: ошибка"
    }

    private fun searchFailureMessage(error: Throwable?): String {
        val text = error?.message.orEmpty()
        return when {
            text.contains("401") || text.contains("403") -> "Нужно войти в аккаунт"
            text.contains("Failed to connect") || text.contains("Unable to resolve") ||
                text.contains("timeout", ignoreCase = true) -> "Нет связи с сервером"
            else -> "Не удалось выполнить поиск"
        }
    }

    fun downloadExternal(candidate: ExternalCandidate) {
        val state = _catalog.value
        if (candidate.remoteId in state.externalDownloadingIds) return
        _catalog.value = state.copy(
            externalDownloadingIds = state.externalDownloadingIds + candidate.remoteId,
            externalMessage = null,
        )
        viewModelScope.launch {
            val outcome = runCatching { repository.externalDownload(candidate) }
            val result = outcome.getOrNull()
            if (result == null) {
                _catalog.value = _catalog.value.copy(
                    externalDownloadingIds = _catalog.value.externalDownloadingIds - candidate.remoteId,
                    externalMessage = downloadFailureMessage(outcome.exceptionOrNull()),
                )
                return@launch
            }
            _catalog.value = _catalog.value.copy(
                externalDownloadingIds = _catalog.value.externalDownloadingIds - candidate.remoteId,
                externalCandidates = _catalog.value.externalCandidates.filterNot {
                    it.remoteId == candidate.remoteId
                },
                externalDownloadedIds = _catalog.value.externalDownloadedIds + candidate.remoteId,
                externalMessage = result.message,
            )
            reloadFeed()
            autoplayDownloaded(result.trackId)
        }
    }

    private suspend fun autoplayDownloaded(trackId: String) {
        val track = repository.track(trackId) ?: return
        val fromDemo = _catalog.value.feed?.fromDemo != false
        val queue = _catalog.value.feed?.tracks.orEmpty()
        val index = queue.indexOfFirst { it.id == track.id }
        if (index >= 0) {
            player.playQueue(queue, index) { item -> repository.streamUrl(item, fromDemo) }
        } else {
            player.playQueue(listOf(track), 0) { item -> repository.streamUrl(item, fromDemo) }
        }
    }

    private fun downloadFailureMessage(error: Throwable?): String {
        val text = error?.message.orEmpty()
        return when {
            text.contains("401") -> "Нужно войти, чтобы скачать трек"
            text.contains("403") -> "Скачивание отключено на сервере"
            text.contains("422") -> "Не удалось скачать этот трек"
            text.contains("Failed to connect") || text.contains("Unable to resolve") ->
                "Нет связи с сервером"
            else -> text.ifBlank { "Не удалось скачать трек" }
        }
    }

    fun openPlaylistPicker(track: Track) {
        _catalog.value = _catalog.value.copy(
            playlistPickerTrack = track,
            playlistMessage = null,
            playlistBusy = true,
        )
        viewModelScope.launch {
            val lists = repository.playlists()
            _catalog.value = _catalog.value.copy(playlists = lists, playlistBusy = false)
        }
    }

    fun closePlaylistPicker() {
        _catalog.value = _catalog.value.copy(playlistPickerTrack = null, playlistBusy = false)
    }

    fun dismissPlaylistMessage() {
        _catalog.value = _catalog.value.copy(playlistMessage = null)
    }

    fun setImportUrl(url: String) {
        _catalog.value = _catalog.value.copy(importUrl = url, importMessage = null)
    }

    fun startPlaylistImport() {
        val url = _catalog.value.importUrl.trim()
        if (url.isEmpty() || _catalog.value.importBusy || _catalog.value.importProgress?.running == true) {
            return
        }
        importJob?.cancel()
        _catalog.value = _catalog.value.copy(importBusy = true, importMessage = null, importProgress = null)
        importJob = viewModelScope.launch {
            val outcome = runCatching { repository.importPlaylist(url) }
            val started = outcome.getOrNull()
            if (started == null) {
                _catalog.value = _catalog.value.copy(
                    importBusy = false,
                    importMessage = importFailureMessage(outcome.exceptionOrNull()),
                )
                return@launch
            }
            _catalog.value = _catalog.value.copy(
                importBusy = false,
                importUrl = "",
                importProgress = PlaylistImportProgress(
                    status = "queued",
                    source = started.source,
                    title = started.title,
                    total = started.total,
                ),
                importMessage = "Импортируем «${started.title}»",
            )
            pollPlaylistImport(started.jobId)
        }
    }

    private suspend fun pollPlaylistImport(jobId: String) {
        while (true) {
            delay(2000)
            val progress = runCatching { repository.importStatus(jobId) }.getOrNull() ?: continue
            _catalog.value = _catalog.value.copy(importProgress = progress)
            if (progress.finished || progress.jobFailed) break
        }
        val result = _catalog.value.importProgress
        val message = when {
            result == null -> null
            result.jobFailed -> "Импорт не удался: ${result.error.orEmpty()}".trim()
            else -> buildString {
                append("Готово: добавлено ${result.added} из ${result.total}")
                if (result.skipped > 0) append(", уже были в каталоге: ${result.skipped}")
                if (result.failed > 0) append(", не найдено: ${result.failed}")
            }
        }
        _catalog.value = _catalog.value.copy(importMessage = message)
        reloadFeed()
    }

    fun dismissPlaylistImport() {
        importJob?.cancel()
        importJob = null
        _catalog.value = _catalog.value.copy(importProgress = null, importMessage = null)
    }

    private fun importFailureMessage(error: Throwable?): String {
        val text = error?.message.orEmpty()
        return when {
            text.contains("401") -> "Нужно войти в аккаунт"
            text.contains("503") -> "Яндекс.Музыка недоступна с сервера: нужен российский прокси"
            text.contains("422") -> "Проверьте ссылку на плейлист"
            text.contains("Failed to connect") || text.contains("Unable to resolve") ->
                "Нет связи с сервером"
            else -> "Не удалось начать импорт"
        }
    }

    fun addToPlaylist(playlist: Playlist) {
        val track = _catalog.value.playlistPickerTrack ?: return
        if (_catalog.value.playlistBusy) return
        _catalog.value = _catalog.value.copy(playlistBusy = true)
        viewModelScope.launch {
            val outcome = runCatching { repository.addToPlaylist(playlist.id, track.id) }
            if (outcome.isSuccess) {
                _catalog.value = _catalog.value.copy(
                    playlistBusy = false,
                    playlistPickerTrack = null,
                    playlistMessage = "Добавлено в «${playlist.title}»",
                )
            } else {
                val text = outcome.exceptionOrNull()?.message.orEmpty()
                _catalog.value = _catalog.value.copy(
                    playlistBusy = false,
                    playlistMessage = when {
                        text.contains("401") -> "Нужно войти в аккаунт"
                        text.contains("422") -> "Трек уже в плейлисте"
                        else -> "Не удалось добавить в плейлист"
                    },
                )
            }
        }
    }

    fun play(tracks: List<Track>, index: Int) {
        player.playQueue(tracks, index) { track ->
            repository.streamUrl(track, _catalog.value.feed?.fromDemo != false)
        }
    }

    fun playWave() {
        val tracks = _catalog.value.feed?.tracks.orEmpty()
        if (tracks.isNotEmpty()) play(tracks, 0)
    }

    fun togglePlay() = player.toggle()
    fun next() = player.next()
    fun previous() = player.previous()
    fun seek(ms: Long) = player.seekTo(ms)
    fun toggleShuffle() = player.toggleShuffle()
    fun toggleRepeat() = player.toggleRepeat()

    fun openMenu(track: Track) {
        _catalog.value = _catalog.value.copy(menuTrack = track)
    }

    fun closeMenu() {
        _catalog.value = _catalog.value.copy(menuTrack = null)
    }

    fun toggleLike(track: Track) {
        val demo = _catalog.value.feed?.fromDemo != false
        val liked = track.id in _catalog.value.likedIds
        val tracks = if (liked) {
            _catalog.value.likedTracks.filterNot { it.id == track.id }
        } else {
            listOf(track) + _catalog.value.likedTracks
        }
        if (demo) {
            val ids = if (liked) _catalog.value.likedIds - track.id else _catalog.value.likedIds + track.id
            _catalog.value = _catalog.value.copy(likedIds = ids, likedTracks = tracks)
            return
        }
        _catalog.value = _catalog.value.copy(likedTracks = tracks)
        viewModelScope.launch { repository.setLiked(track.id, !liked) }
    }

    fun likeArtist(tracks: List<Track>) {
        tracks.forEach { track ->
            if (track.id !in _catalog.value.likedIds) toggleLike(track)
        }
    }

    suspend fun artist(id: String): Artist? = repository.artist(id)
    suspend fun album(id: String): Album? = repository.album(id)
    fun tracksByArtist(id: String) = _catalog.value.feed?.tracks.orEmpty().filter { it.artistId == id }
    fun tracksByAlbum(id: String) = _catalog.value.feed?.tracks.orEmpty().filter { it.albumId == id }
    fun fileTitle(uri: Uri) = repository.displayName(uri)

    fun upload(uri: Uri, title: String, artist: String, album: String, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            _catalog.value = _catalog.value.copy(uploadBusy = true, uploadMessage = null)
            runCatching { repository.uploadTrack(uri, title, artist, album) }
                .onSuccess {
                    _catalog.value = _catalog.value.copy(uploadBusy = false, uploadMessage = it)
                    refresh()
                    onDone(null)
                }
                .onFailure {
                    val message = it.message ?: "Не удалось загрузить трек"
                    _catalog.value = _catalog.value.copy(uploadBusy = false, uploadMessage = message)
                    onDone(message)
                }
        }
    }

    fun login(email: String, password: String, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            runCatching { repository.login(email, password) }
                .onSuccess {
                    _catalog.value = _catalog.value.copy(userName = it.displayName, loggedIn = true)
                    refresh()
                    onDone(null)
                }
                .onFailure { onDone(authError(it, "Не удалось войти")) }
        }
    }

    fun register(email: String, password: String, name: String, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            runCatching { repository.register(email, password, name) }
                .onSuccess {
                    _catalog.value = _catalog.value.copy(userName = it.displayName, loggedIn = true)
                    refresh()
                    onDone(null)
                }
                .onFailure { onDone(authError(it, "Не удалось зарегистрироваться")) }
        }
    }

    private fun authError(error: Throwable, fallback: String): String {
        val message = error.message.orEmpty()
        return when {
            message.contains("401") -> "Неверный email или пароль"
            message.contains("409") -> "Такой email уже зарегистрирован"
            message.contains("422") -> "Проверьте email, пароль и имя"
            message.contains("Failed to connect") || message.contains("Unable to resolve") -> "Нет связи с сервером"
            message.startsWith("HTTP") || message.isBlank() -> fallback
            else -> message
        }
    }

    companion object {
        fun factory(container: AppContainer) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MisucViewModel(container.repository, container.player) as T
            }
        }
    }
}
