package com.misuc.app.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.misuc.app.data.demo.DemoCatalog
import com.misuc.app.data.model.Album
import com.misuc.app.data.model.Artist
import com.misuc.app.data.model.ExternalCandidate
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
    val externalDownloadingId: String? = null,
    val externalDownloadedIds: Set<String> = emptySet(),
    val externalMessage: String? = null,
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
        viewModelScope.launch {
            _catalog.value = _catalog.value.copy(loading = true, error = null)
            val feed = repository.home()
            val likes = repository.likes().ifEmpty {
                if (feed.fromDemo) feed.tracks.take(3) else emptyList()
            }
            _catalog.value = _catalog.value.copy(
                loading = false,
                feed = feed,
                likedTracks = likes,
                likedIds = likes.map { it.id }.toSet(),
                loggedIn = repository.isLoggedIn(),
                userName = repository.currentName() ?: _catalog.value.userName,
            )
        }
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
        if (_catalog.value.externalDownloadingId != null) return
        viewModelScope.launch {
            _catalog.value = _catalog.value.copy(
                externalDownloadingId = candidate.remoteId,
                externalMessage = null,
            )
            runCatching { repository.externalDownload(candidate) }
                .onSuccess { message ->
                    _catalog.value = _catalog.value.copy(
                        externalDownloadingId = null,
                        externalCandidates = _catalog.value.externalCandidates.filterNot {
                            it.remoteId == candidate.remoteId
                        },
                        externalDownloadedIds = _catalog.value.externalDownloadedIds + candidate.remoteId,
                        externalMessage = message,
                    )
                    search(_catalog.value.searchQuery)
                    refresh()
                }
                .onFailure {
                    val text = it.message.orEmpty()
                    val message = when {
                        text.contains("401") -> "Нужно войти, чтобы скачать трек"
                        text.contains("403") -> "Скачивание отключено на сервере"
                        text.contains("422") -> "Не удалось скачать этот трек"
                        text.contains("Failed to connect") || text.contains("Unable to resolve") ->
                            "Нет связи с сервером"
                        else -> text.ifBlank { "Не удалось скачать трек" }
                    }
                    _catalog.value = _catalog.value.copy(
                        externalDownloadingId = null,
                        externalMessage = message,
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
        val liked = track.id in _catalog.value.likedIds
        val ids = if (liked) _catalog.value.likedIds - track.id else _catalog.value.likedIds + track.id
        val tracks = if (liked) {
            _catalog.value.likedTracks.filterNot { it.id == track.id }
        } else {
            listOf(track) + _catalog.value.likedTracks
        }
        _catalog.value = _catalog.value.copy(likedIds = ids, likedTracks = tracks)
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
