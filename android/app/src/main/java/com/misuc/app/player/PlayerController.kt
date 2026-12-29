package com.misuc.app.player

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.misuc.app.data.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerUiState(
    val queue: List<Track> = emptyList(),
    val index: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeat: Boolean = false,
) {
    val current: Track? get() = queue.getOrNull(index)
}

class PlayerController(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(Dispatchers.Main.immediate)
    private val pending = mutableListOf<(MediaController) -> Unit>()
    private var controller: MediaController? = null
    private var ticker: Job? = null
    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state

    private var urlResolver: (Track) -> String = { "" }
    private var fallbackResolver: (Track) -> String = { "" }
    private var lastStartedUrl: String = ""

    init {
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        future.addListener(
            {
                val mediaController = future.get()
                controller = mediaController
                mediaController.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        publish()
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED) next()
                        publish()
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        val track = _state.value.current ?: return
                        val fallback = fallbackResolver(track)
                        if (fallback.isBlank() || fallback == lastStartedUrl) return
                        start(fallback)
                    }
                })
                pending.toList().forEach { it(mediaController) }
                pending.clear()
                publish()
            },
            ContextCompat.getMainExecutor(appContext),
        )
        ticker = scope.launch {
            while (isActive) {
                publish()
                delay(400)
            }
        }
    }

    fun playQueue(tracks: List<Track>, startIndex: Int, urlFor: (Track) -> String) {
        if (tracks.isEmpty()) return
        val index = startIndex.coerceIn(0, tracks.lastIndex)
        _state.value = _state.value.copy(queue = tracks, index = index)
        start(urlFor(tracks[index]))
    }

    fun toggle() {
        withController { player ->
            if (player.isPlaying) player.pause() else player.play()
            publish()
        }
    }

    fun seekTo(positionMs: Long) {
        withController { player ->
            player.seekTo(positionMs)
            publish()
        }
    }

    fun next() {
        val current = _state.value
        if (current.queue.isEmpty()) return
        val nextIndex = if (current.shuffle) {
            current.queue.indices.random()
        } else {
            (current.index + 1) % current.queue.size
        }
        _state.value = current.copy(index = nextIndex)
        start(lastUrl(current.queue[nextIndex]))
    }

    fun previous() {
        val current = _state.value
        if (current.queue.isEmpty()) return
        val player = controller
        if (player != null && player.currentPosition > 3_000) {
            player.seekTo(0)
            publish()
            return
        }
        val prevIndex = if (current.index == 0) current.queue.lastIndex else current.index - 1
        _state.value = current.copy(index = prevIndex)
        start(lastUrl(current.queue[prevIndex]))
    }

    fun toggleShuffle() {
        _state.value = _state.value.copy(shuffle = !_state.value.shuffle)
    }

    fun toggleRepeat() {
        val enabled = !_state.value.repeat
        withController { player ->
            player.repeatMode = if (enabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        }
        _state.value = _state.value.copy(repeat = enabled)
    }

    fun release() {
        ticker?.cancel()
        controller?.release()
        controller = null
    }

    fun bindUrlResolver(resolver: (Track) -> String) {
        urlResolver = resolver
    }

    fun bindFallbackResolver(resolver: (Track) -> String) {
        fallbackResolver = resolver
    }

    private fun lastUrl(track: Track) = urlResolver(track)

    private fun start(url: String) {
        lastStartedUrl = url
        val track = _state.value.current
        val artwork = CoverArtwork.png(track?.id ?: url)
        val item = MediaItem.Builder()
            .setUri(url)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track?.title ?: "MISUC")
                    .setArtist(track?.artistName ?: "")
                    .setDisplayTitle(track?.title ?: "MISUC")
                    .setArtworkData(artwork, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                    .build(),
            )
            .build()
        withController { player ->
            player.setMediaItem(item)
            player.prepare()
            player.play()
            publish()
        }
    }

    private fun withController(block: (MediaController) -> Unit) {
        val mediaController = controller
        if (mediaController != null) {
            block(mediaController)
        } else {
            pending += block
        }
    }

    private fun publish() {
        val player = controller ?: return
        val duration = player.duration.takeIf { it > 0 } ?: 0L
        _state.value = _state.value.copy(
            isPlaying = player.isPlaying,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = duration,
        )
    }
}
