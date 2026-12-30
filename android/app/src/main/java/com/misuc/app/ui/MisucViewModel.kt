package com.misuc.app.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.misuc.app.data.demo.DemoCatalog
import com.misuc.app.data.model.Album
import com.misuc.app.data.model.Artist
import com.misuc.app.data.model.ExternalCandidate
import com.misuc.app.data.model.ImportJobUi
import com.misuc.app.data.model.Playlist
import com.misuc.app.data.model.ProviderError
import com.misuc.app.data.model.HomeFeed
import com.misuc.app.data.model.SearchHits
import com.misuc.app.data.model.Track
import com.misuc.app.data.model.WaveSettings
import com.misuc.app.data.wave.TrackWave
import com.misuc.app.data.wave.WaveTrackFilter
import com.misuc.app.data.repo.MusicRepository
import com.misuc.app.di.AppContainer
import com.misuc.app.player.PlayerController
import com.misuc.app.player.PlayerUiState
import com.misuc.app.ui.screens.SleepTimerUi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

private const val SEARCH_DEBOUNCE_MS = 120L

data class CatalogState(
    val loading: Boolean = true,
    val feed: HomeFeed? = null,
    val likedIds: Set<String> = emptySet(),
    val likedTracks: List<Track> = emptyList(),
    val searchQuery: String = "",
    val searchGenreId: String? = null,
    val searchHits: SearchHits = SearchHits(),
    val searchBusy: Boolean = false,
    val waveTracks: List<Track> = emptyList(),
    val waveBusy: Boolean = false,
    val waveSettings: WaveSettings = WaveSettings(),
    val waveMessage: String? = null,
    val collectionPlaylistTitle: String = "",
    val externalCandidates: List<ExternalCandidate> = emptyList(),
    val externalBusy: Boolean = false,
    val externalDownloadingIds: Set<String> = emptySet(),
    val externalDownloadedIds: Set<String> = emptySet(),
    val externalMessage: String? = null,
    val playlists: List<Playlist> = emptyList(),
    val playlistPickerTrack: Track? = null,
    val playlistBusy: Boolean = false,
    val playlistNewTitle: String = "",
    val playlistMessage: String? = null,
    val importUrl: String = "",
    val importBusy: Boolean = false,
    val imports: List<ImportJobUi> = emptyList(),
    val importMessage: String? = null,
    val error: String? = null,
    val userName: String? = null,
    val userEmail: String? = null,
    val loggedIn: Boolean = false,
    val autoDownloadLikes: Boolean = false,
    val downloadWifiOnly: Boolean = true,
    val downloadedCount: Int = 0,
    val downloadedIds: Set<String> = emptySet(),
    val downloadingIds: Set<String> = emptySet(),
    val downloadBusy: Boolean = false,
    val dislikedTracks: List<Track> = emptyList(),
    val dislikedIds: Set<String> = emptySet(),
    val profileMessage: String? = null,
    val updateBusy: Boolean = false,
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
    private val playlistTrackCache = mutableMapOf<String, List<Track>>()
    val playerState: StateFlow<PlayerUiState> = player.state
    val playerProgress: StateFlow<com.misuc.app.player.PlayerProgress> = player.progress
    private val _sleepTimer = MutableStateFlow(SleepTimerUi())
    val sleepTimer: StateFlow<SleepTimerUi> = _sleepTimer
    private var sleepJob: Job? = null
    private var searchJob: Job? = null
    private var importPoller: Job? = null
    private var pendingImports = 0

    init {
        player.bindUrlResolver { track ->
            repository.streamUrl(track, _catalog.value.feed?.fromDemo != false)
        }
        player.bindFallbackResolver { track -> DemoCatalog.streamUrl(track.id) }
        viewModelScope.launch {
            _catalog.value = _catalog.value.copy(
                loggedIn = repository.isLoggedIn(),
                userName = repository.currentName(),
                userEmail = repository.currentEmail(),
                downloadedCount = repository.downloadedCount(),
            )
        }
        viewModelScope.launch {
            repository.settings.collect { settings ->
                _catalog.value = _catalog.value.copy(
                    autoDownloadLikes = settings.autoDownloadLikes,
                    downloadWifiOnly = settings.downloadWifiOnly,
                    dislikedTracks = settings.dislikedTracks,
                    dislikedIds = settings.dislikedTracks.map { it.id }.toSet(),
                )
            }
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
        viewModelScope.launch {
            player.progress.collect { progress ->
                val sleep = _sleepTimer.value
                if (sleep.active && sleep.endOfTrack && progress.durationMs > 0L &&
                    progress.positionMs >= progress.durationMs - 700L
                ) {
                    player.pause()
                    stopSleepTimer()
                }
            }
        }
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
        val loggedIn = repository.isLoggedIn()
        val playlists = if (loggedIn && !demo) repository.playlists() else emptyList()
        val waveTracks = loadWaveTracks(feed, loggedIn)
        _catalog.value = _catalog.value.copy(
            loading = false,
            feed = feed,
            likedTracks = likedTracks,
            likedIds = if (demo) likedTracks.map { it.id }.toSet() else repository.likedIds.value,
            loggedIn = loggedIn,
            userName = repository.currentName() ?: _catalog.value.userName,
            userEmail = repository.currentEmail() ?: _catalog.value.userEmail,
            playlists = playlists,
            waveTracks = waveTracks,
            downloadedCount = repository.downloadedCount(),
            downloadedIds = downloadedIdsFor(feed.tracks + likedTracks + waveTracks),
        )
        prefetchPlaylists(playlists)
        maybeDownloadLikes()
    }

    private suspend fun loadWaveTracks(feed: HomeFeed, loggedIn: Boolean): List<Track> {
        val settings = _catalog.value.waveSettings
        if (!feed.fromDemo) {
            val filtered = repository.wave(settings)
            if (filtered != null) return filtered
            if (loggedIn) {
                val recommended = repository.recommendations()
                if (recommended.isNotEmpty()) return recommended
            }
        }
        val base = if (loggedIn && !feed.fromDemo) {
            repository.recommendations().ifEmpty { feed.tracks }
        } else {
            feed.tracks
        }
        return WaveTrackFilter.apply(base, _catalog.value.likedIds, settings)
            .ifEmpty { if (settings.active) emptyList() else base.sortedByDescending { it.playsCount } }
    }

    fun search(query: String) {
        val searching = query.trim().length >= 2
        _catalog.value = _catalog.value.copy(
            searchQuery = query,
            searchBusy = searching,
            searchHits = if (searching) localHits(query) else SearchHits(),
            externalCandidates = emptyList(),
            externalMessage = null,
            externalDownloadedIds = emptySet(),
        )
        launchSearch(query, _catalog.value.searchGenreId, debounce = true)
    }

    fun setSearchGenre(genreId: String?) {
        val query = _catalog.value.searchQuery
        val searching = query.trim().length >= 2
        _catalog.value = _catalog.value.copy(
            searchGenreId = genreId,
            searchBusy = searching,
            searchHits = if (searching) localHits(query) else _catalog.value.searchHits,
        )
        launchSearch(query, genreId, debounce = false)
    }

    private fun localHits(query: String): SearchHits {
        val feed = _catalog.value.feed ?: return DemoCatalog.search(query)
        val q = query.trim().lowercase()
        if (q.length < 2) return SearchHits()
        return SearchHits(
            tracks = feed.tracks.filter {
                it.title.lowercase().contains(q) || it.artistName.lowercase().contains(q)
            },
            artists = feed.artists.filter { it.name.lowercase().contains(q) },
            albums = feed.albums.filter {
                it.title.lowercase().contains(q) || it.artistName.lowercase().contains(q)
            },
        )
    }

    private fun launchSearch(query: String, genreId: String?, debounce: Boolean) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (debounce) delay(SEARCH_DEBOUNCE_MS)
            val trimmed = query.trim()
            val hits = if (trimmed.length < 2) SearchHits() else repository.search(trimmed, genreId)
            if (_catalog.value.searchQuery == query && _catalog.value.searchGenreId == genreId) {
                _catalog.value = _catalog.value.copy(searchHits = hits, searchBusy = false)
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
            prefetchPlaylists(lists)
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
        if (url.isEmpty() || _catalog.value.importBusy) return
        val placeholderId = "pending-${pendingImports++}"
        _catalog.value = _catalog.value.copy(
            importBusy = true,
            importUrl = "",
            importMessage = null,
            imports = _catalog.value.imports + ImportJobUi(
                id = placeholderId,
                title = "Проверяем ссылку…",
                pending = true,
            ),
        )
        viewModelScope.launch {
            val outcome = runCatching { repository.importPlaylist(url) }
            val started = outcome.getOrNull()
            _catalog.value = _catalog.value.copy(importBusy = false)
            if (started == null) {
                _catalog.value = _catalog.value.copy(
                    imports = _catalog.value.imports.filterNot { it.id == placeholderId },
                    importMessage = importFailureMessage(outcome.exceptionOrNull()),
                )
                return@launch
            }
            _catalog.value = _catalog.value.copy(
                imports = _catalog.value.imports.map { job ->
                    if (job.id == placeholderId) {
                        ImportJobUi(
                            id = started.jobId,
                            source = started.source,
                            title = started.title,
                            total = started.total,
                            status = "queued",
                        )
                    } else {
                        job
                    }
                },
            )
            ensureImportPolling()
        }
    }

    fun dismissImportJob(jobId: String) {
        _catalog.value = _catalog.value.copy(
            imports = _catalog.value.imports.filterNot { it.id == jobId },
            importMessage = null,
        )
    }

    fun dismissPlaylistImport() {
        _catalog.value = _catalog.value.copy(imports = emptyList(), importMessage = null)
    }

    private fun ensureImportPolling() {
        if (importPoller?.isActive == true) return
        importPoller = viewModelScope.launch {
            var idleTicks = 0
            while (true) {
                delay(1500)
                val active = _catalog.value.imports.filter { it.running && !it.pending }
                if (active.isEmpty()) {
                    idleTicks += 1
                    if (idleTicks >= 20) break
                    continue
                }
                idleTicks = 0
                val updates = mutableMapOf<String, com.misuc.app.data.model.PlaylistImportProgress>()
                for (job in active) {
                    val progress = runCatching { repository.importStatus(job.id) }.getOrNull() ?: continue
                    updates[job.id] = progress
                }
                if (updates.isEmpty()) continue
                var newlyFinished = false
                var lastMessage: String? = null
                val updatedJobs = _catalog.value.imports.map { job ->
                    val progress = updates[job.id] ?: return@map job
                    val done = !progress.running
                    if (done && !job.notified) {
                        newlyFinished = true
                        lastMessage = finishMessage(job.title, progress)
                    }
                    job.copy(
                        status = progress.status,
                        source = progress.source,
                        title = progress.title.ifBlank { job.title },
                        total = progress.total,
                        done = progress.done,
                        added = progress.added,
                        failed = progress.failed,
                        skipped = progress.skipped,
                        current = progress.current,
                        error = progress.error,
                        notified = job.notified || done,
                    )
                }
                _catalog.value = _catalog.value.copy(
                    imports = updatedJobs,
                    importMessage = lastMessage ?: _catalog.value.importMessage,
                )
                if (newlyFinished) {
                    reloadFeed()
                }
            }
        }
    }

    private fun finishMessage(
        title: String,
        progress: com.misuc.app.data.model.PlaylistImportProgress,
    ): String {
        if (progress.jobFailed) {
            return "«$title»: импорт не удался"
        }
        return buildString {
            append("«$title»: добавлено ${progress.added} из ${progress.total}")
            if (progress.skipped > 0) append(", уже были: ${progress.skipped}")
            if (progress.failed > 0) append(", не найдено: ${progress.failed}")
        }
    }

    fun setPlaylistNewTitle(title: String) {
        _catalog.value = _catalog.value.copy(playlistNewTitle = title)
    }

    fun createPlaylistAndAdd() {
        val title = _catalog.value.playlistNewTitle.trim()
        val track = _catalog.value.playlistPickerTrack ?: return
        if (title.isEmpty() || _catalog.value.playlistBusy) return
        _catalog.value = _catalog.value.copy(playlistBusy = true)
        viewModelScope.launch {
            val created = runCatching { repository.createPlaylist(title) }
            val playlist = created.getOrNull()
            if (playlist == null) {
                val text = created.exceptionOrNull()?.message.orEmpty()
                _catalog.value = _catalog.value.copy(
                    playlistBusy = false,
                    playlistMessage = when {
                        text.contains("401") -> "Нужно войти в аккаунт"
                        text.contains("422") -> "Название плейлиста слишком короткое"
                        else -> "Не удалось создать плейлист"
                    },
                )
                return@launch
            }
            val added = runCatching { repository.addToPlaylist(playlist.id, track.id) }
            _catalog.value = _catalog.value.copy(
                playlists = _catalog.value.playlists + playlist,
                playlistBusy = false,
                playlistNewTitle = "",
                playlistPickerTrack = if (added.isSuccess) null else _catalog.value.playlistPickerTrack,
                playlistMessage = if (added.isSuccess) {
                    "Добавлено в «${playlist.title}»"
                } else {
                    "Плейлист создан, но трек не добавился"
                },
            )
        }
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

    fun playNext(track: Track) {
        player.playNext(track) { item ->
            repository.streamUrl(item, _catalog.value.feed?.fromDemo != false)
        }
    }

    fun addToQueue(track: Track) {
        player.addToQueue(track) { item ->
            repository.streamUrl(item, _catalog.value.feed?.fromDemo != false)
        }
    }

    fun setWaveSettings(settings: WaveSettings) {
        _catalog.value = _catalog.value.copy(waveSettings = settings, waveMessage = null)
        viewModelScope.launch { refreshWave(playAfter = false) }
    }

    fun playWaveFromTrack(track: Track) {
        viewModelScope.launch {
            _catalog.value = _catalog.value.copy(waveBusy = true, waveMessage = null)
            val demo = _catalog.value.feed?.fromDemo != false
            val remote = if (!demo) repository.waveByTrack(track.id) else null
            val catalog = _catalog.value.feed?.tracks.orEmpty()
            val queue = remote?.takeIf { it.isNotEmpty() } ?: TrackWave.build(track, catalog.ifEmpty { listOf(track) })
            _catalog.value = _catalog.value.copy(waveBusy = false)
            if (queue.isNotEmpty()) play(queue, 0)
        }
    }

    fun playWave() {
        val cached = _catalog.value.waveTracks
        if (cached.isNotEmpty()) {
            play(cached, 0)
            viewModelScope.launch { refreshWave(playAfter = false) }
            return
        }
        viewModelScope.launch { refreshWave(playAfter = true) }
    }

    private suspend fun refreshWave(playAfter: Boolean) {
        val feed = _catalog.value.feed ?: return
        _catalog.value = _catalog.value.copy(waveBusy = true)
        val tracks = loadWaveTracks(feed, repository.isLoggedIn())
        val message = if (tracks.isEmpty() && _catalog.value.waveSettings.active) {
            "Под эти настройки треков не нашлось"
        } else {
            null
        }
        _catalog.value = _catalog.value.copy(waveBusy = false, waveTracks = tracks, waveMessage = message)
        if (playAfter && tracks.isNotEmpty()) play(tracks, 0)
    }

    fun setCollectionPlaylistTitle(title: String) {
        _catalog.value = _catalog.value.copy(collectionPlaylistTitle = title)
    }

    fun playPlaylist(playlist: Playlist) {
        val cached = playlistTrackCache[playlist.id]
        if (!cached.isNullOrEmpty()) {
            play(cached, 0)
            viewModelScope.launch { refreshPlaylistTracks(playlist.id) }
            return
        }
        viewModelScope.launch {
            val tracks = refreshPlaylistTracks(playlist.id)
            if (tracks.isEmpty()) {
                _catalog.value = _catalog.value.copy(playlistMessage = "В плейлисте пока нет треков")
            } else {
                play(tracks, 0)
            }
        }
    }

    private suspend fun refreshPlaylistTracks(playlistId: String): List<Track> {
        val tracks = repository.playlistTracks(playlistId)
        if (tracks.isNotEmpty()) {
            playlistTrackCache[playlistId] = tracks
        }
        return tracks
    }

    private fun prefetchPlaylists(playlists: List<Playlist>) {
        playlists.forEach { playlist ->
            viewModelScope.launch { refreshPlaylistTracks(playlist.id) }
        }
    }

    fun createNamedPlaylist() {
        val title = _catalog.value.collectionPlaylistTitle.trim()
        if (title.isEmpty() || _catalog.value.playlistBusy) return
        if (!_catalog.value.loggedIn) {
            _catalog.value = _catalog.value.copy(playlistMessage = "Нужно войти в аккаунт")
            return
        }
        _catalog.value = _catalog.value.copy(playlistBusy = true)
        viewModelScope.launch {
            val created = runCatching { repository.createPlaylist(title) }
            val playlist = created.getOrNull()
            if (playlist == null) {
                val text = created.exceptionOrNull()?.message.orEmpty()
                _catalog.value = _catalog.value.copy(
                    playlistBusy = false,
                    playlistMessage = when {
                        text.contains("401") -> "Нужно войти в аккаунт"
                        text.contains("422") -> "Проверьте название плейлиста"
                        else -> "Не удалось создать плейлист"
                    },
                )
                return@launch
            }
            _catalog.value = _catalog.value.copy(
                playlists = listOf(playlist) + _catalog.value.playlists.filterNot { it.id == playlist.id },
                playlistBusy = false,
                collectionPlaylistTitle = "",
                playlistMessage = "Плейлист «${playlist.title}» создан",
            )
        }
    }

    fun togglePlay() = player.toggle()
    fun pausePlayback() = player.pause()
    fun isDownloaded(trackId: String): Boolean =
        trackId in _catalog.value.downloadedIds || repository.isDownloaded(trackId)

    fun downloadCurrentTrack() {
        val track = player.state.value.current ?: return
        downloadTrack(track)
    }

    fun downloadTrack(track: Track) {
        if (track.id in _catalog.value.downloadingIds) return
        if (isDownloaded(track.id)) {
            _catalog.value = _catalog.value.copy(
                downloadedIds = _catalog.value.downloadedIds + track.id,
            )
            return
        }
        _catalog.value = _catalog.value.copy(
            downloadingIds = _catalog.value.downloadingIds + track.id,
        )
        viewModelScope.launch {
            val demo = _catalog.value.feed?.fromDemo != false
            val ok = repository.downloadTrack(track, demo)
            _catalog.value = _catalog.value.copy(
                downloadingIds = _catalog.value.downloadingIds - track.id,
                downloadedIds = if (ok) _catalog.value.downloadedIds + track.id else _catalog.value.downloadedIds,
                downloadedCount = repository.downloadedCount(),
                profileMessage = if (ok) "Трек скачан" else "Не удалось скачать трек",
            )
        }
    }

    fun dislikeCurrent() {
        val track = player.state.value.current ?: return
        dislikeTrack(track)
        next()
    }

    fun dislikeTrack(track: Track) {
        if (track.id in _catalog.value.likedIds) toggleLike(track)
        val tracks = listOf(track) + _catalog.value.dislikedTracks.filterNot { it.id == track.id }
        _catalog.value = _catalog.value.copy(
            dislikedTracks = tracks,
            dislikedIds = tracks.map { it.id }.toSet(),
        )
        viewModelScope.launch { repository.setDislikedTracks(tracks) }
    }

    fun undislikeTrack(track: Track) {
        val tracks = _catalog.value.dislikedTracks.filterNot { it.id == track.id }
        _catalog.value = _catalog.value.copy(
            dislikedTracks = tracks,
            dislikedIds = tracks.map { it.id }.toSet(),
        )
        viewModelScope.launch { repository.setDislikedTracks(tracks) }
    }

    private fun downloadedIdsFor(tracks: List<Track>): Set<String> =
        tracks.map { it.id }.filter { repository.isDownloaded(it) }.toSet()

    fun setSleepEndOfTrack(enabled: Boolean) {
        _sleepTimer.value = _sleepTimer.value.copy(endOfTrack = enabled)
    }

    fun startSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        val endOfTrack = _sleepTimer.value.endOfTrack
        if (endOfTrack) {
            _sleepTimer.value = SleepTimerUi(active = true, remainingMs = 0L, endOfTrack = true)
            return
        }
        val total = minutes.coerceIn(1, 60) * 60_000L
        _sleepTimer.value = SleepTimerUi(active = true, remainingMs = total, endOfTrack = false)
        sleepJob = viewModelScope.launch {
            var left = total
            while (left > 0L) {
                delay(1000)
                left -= 1000L
                _sleepTimer.value = _sleepTimer.value.copy(remainingMs = left.coerceAtLeast(0L))
            }
            player.pause()
            stopSleepTimer()
        }
    }

    fun stopSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        _sleepTimer.value = SleepTimerUi(endOfTrack = _sleepTimer.value.endOfTrack)
    }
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
            if (!liked) maybeDownloadLikes(track)
            return
        }
        _catalog.value = _catalog.value.copy(likedTracks = tracks)
        viewModelScope.launch {
            repository.setLiked(track.id, !liked)
            if (!liked) maybeDownloadLikes(track)
        }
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
                    val text = it.message.orEmpty()
                    val message = when {
                        text.contains("409") -> "Такой трек уже есть в системе"
                        text.contains("401") -> "Нужно войти в аккаунт"
                        text.contains("422") -> "Проверьте формат и размер файла"
                        text.isNotBlank() && !text.startsWith("HTTP") -> text
                        else -> "Не удалось загрузить трек"
                    }
                    _catalog.value = _catalog.value.copy(uploadBusy = false, uploadMessage = message)
                    onDone(message)
                }
        }
    }

    fun login(email: String, password: String, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            runCatching { repository.login(email, password) }
                .onSuccess {
                    _catalog.value = _catalog.value.copy(
                        userName = it.displayName,
                        userEmail = repository.currentEmail(),
                        loggedIn = true,
                    )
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
                    _catalog.value = _catalog.value.copy(
                        userName = it.displayName,
                        userEmail = repository.currentEmail(),
                        loggedIn = true,
                    )
                    refresh()
                    onDone(null)
                }
                .onFailure { onDone(authError(it, "Не удалось зарегистрироваться")) }
        }
    }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
            _catalog.value = _catalog.value.copy(
                loggedIn = false,
                userName = null,
                userEmail = null,
                playlists = emptyList(),
                profileMessage = "Вы вышли из аккаунта",
            )
            refresh()
        }
    }

    fun setAutoDownloadLikes(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoDownloadLikes(enabled)
            _catalog.value = _catalog.value.copy(
                autoDownloadLikes = enabled,
                profileMessage = if (enabled) "Любимые треки будут скачиваться автоматически" else "Автоскачивание выключено",
            )
            if (enabled) maybeDownloadLikes()
        }
    }

    fun setDownloadWifiOnly(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDownloadWifiOnly(enabled)
            _catalog.value = _catalog.value.copy(downloadWifiOnly = enabled)
            if (_catalog.value.autoDownloadLikes) maybeDownloadLikes()
        }
    }

    fun clearDownloads() {
        repository.clearDownloads()
        _catalog.value = _catalog.value.copy(
            downloadedCount = 0,
            downloadedIds = emptySet(),
            downloadingIds = emptySet(),
            profileMessage = "Скачанные треки удалены",
        )
    }

    fun checkUpdateNow() {
        viewModelScope.launch {
            _catalog.value = _catalog.value.copy(updateBusy = true, profileMessage = null)
            val remote = repository.androidUpdate()
            if (remote == null) {
                _catalog.value = _catalog.value.copy(
                    updateBusy = false,
                    profileMessage = "Не удалось проверить обновление",
                )
                return@launch
            }
            if (remote.versionCode > com.misuc.app.BuildConfig.VERSION_CODE) {
                _catalog.value = _catalog.value.copy(
                    updateBusy = false,
                    updateVersionName = remote.versionName,
                    updateMessage = remote.message,
                    updateApkUrl = remote.apkUrl,
                    profileMessage = "Доступна версия ${remote.versionName}",
                )
            } else {
                _catalog.value = _catalog.value.copy(
                    updateBusy = false,
                    profileMessage = "Установлена последняя версия",
                )
            }
        }
    }

    private fun maybeDownloadLikes(single: Track? = null) {
        viewModelScope.launch {
            val settings = repository.settingsSnapshot()
            if (!settings.autoDownloadLikes) return@launch
            if (settings.downloadWifiOnly && !repository.isWifi()) {
                _catalog.value = _catalog.value.copy(profileMessage = "Автоскачивание ждёт Wi-Fi")
                return@launch
            }
            val demo = _catalog.value.feed?.fromDemo != false
            val targets = if (single != null) listOf(single) else _catalog.value.likedTracks
            if (targets.isEmpty()) return@launch
            _catalog.value = _catalog.value.copy(
                downloadBusy = true,
                downloadingIds = _catalog.value.downloadingIds + targets.map { it.id },
            )
            var saved = 0
            targets.forEach { track ->
                if (repository.downloadTrack(track, demo)) saved += 1
            }
            _catalog.value = _catalog.value.copy(
                downloadBusy = false,
                downloadingIds = _catalog.value.downloadingIds - targets.map { it.id }.toSet(),
                downloadedIds = downloadedIdsFor(targets) + _catalog.value.downloadedIds,
                downloadedCount = repository.downloadedCount(),
                profileMessage = if (saved > 0) "Скачано треков: $saved" else _catalog.value.profileMessage,
            )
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
