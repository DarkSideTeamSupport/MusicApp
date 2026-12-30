package com.misuc.app.player

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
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
import kotlin.math.abs

const val EXTRA_TRACK_ID = "com.misuc.app.TRACK_ID"
const val ACTION_TOGGLE_LIKE = "com.misuc.app.action.TOGGLE_LIKE"

data class PlayerUiState(
    val queue: List<Track> = emptyList(),
    val index: Int = 0,
    val isPlaying: Boolean = false,
    val shuffle: Boolean = false,
    val repeat: Boolean = false,
) {
    val current: Track? get() = queue.getOrNull(index)
}

data class PlayerProgress(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
)

class PlayerController(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(Dispatchers.Main.immediate)
    private val pending = mutableListOf<(MediaController) -> Unit>()
    private var controller: MediaController? = null
    private var ticker: Job? = null
    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state
    private val _progress = MutableStateFlow(PlayerProgress())
    val progress: StateFlow<PlayerProgress> = _progress

    private var urlResolver: (Track) -> String = { "" }
    private var fallbackResolver: (Track) -> String = { "" }
    private var lastStartedUrl: String = ""
    private var heldSeekPosition: Long? = null
    private var heldSeekUntilElapsed = 0L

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
                        publish()
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        val queue = _state.value.queue
                        if (mediaController.mediaItemCount == 1 && queue.size > 1) {
                            publish()
                            return
                        }
                        val index = mediaController.currentMediaItemIndex
                        if (index in queue.indices && index != _state.value.index) {
                            _state.value = _state.value.copy(index = index)
                        }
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
                delay(100)
            }
        }
    }

    fun playQueue(tracks: List<Track>, startIndex: Int, urlFor: (Track) -> String) {
        if (tracks.isEmpty()) return
        urlResolver = urlFor
        val index = startIndex.coerceIn(0, tracks.lastIndex)
        _state.value = _state.value.copy(queue = tracks, index = index, isPlaying = true)
        lastStartedUrl = urlFor(tracks[index])
        heldSeekPosition = null
        withController { player ->
            player.setMediaItem(mediaItem(tracks[index], lastStartedUrl, withArtwork = true), 0L)
            player.prepare()
            player.play()
            publish()
        }
        if (tracks.size > 1) {
            withController { player ->
                if (player.currentMediaItem?.mediaId != tracks[index].id) return@withController
                val before = tracks.take(index).map { track ->
                    mediaItem(track, urlFor(track), withArtwork = false)
                }
                val after = tracks.drop(index + 1).map { track ->
                    mediaItem(track, urlFor(track), withArtwork = false)
                }
                if (after.isNotEmpty()) player.addMediaItems(after)
                if (before.isNotEmpty()) player.addMediaItems(0, before)
                publish()
            }
        }
    }

    fun pause() {
        withController { player ->
            if (player.isPlaying) player.pause()
            publish()
        }
    }

    fun toggle() {
        withController { player ->
            if (player.isPlaying) player.pause() else player.play()
            publish()
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        heldSeekPosition = clamped
        heldSeekUntilElapsed = SystemClock.elapsedRealtime() + 600L
        _progress.value = _progress.value.copy(positionMs = clamped)
        withController { player ->
            player.seekTo(clamped)
            val duration = player.duration.takeIf { it > 0 } ?: _progress.value.durationMs
            _progress.value = PlayerProgress(positionMs = clamped, durationMs = duration)
            val nextState = _state.value.copy(isPlaying = player.isPlaying)
            if (nextState != _state.value) {
                _state.value = nextState
            }
        }
    }

    fun playNext(track: Track, urlFor: (Track) -> String) {
        insertIntoQueue(track, urlFor, afterCurrent = true)
    }

    fun addToQueue(track: Track, urlFor: (Track) -> String) {
        insertIntoQueue(track, urlFor, afterCurrent = false)
    }

    private fun insertIntoQueue(track: Track, urlFor: (Track) -> String, afterCurrent: Boolean) {
        urlResolver = urlFor
        val state = _state.value
        if (state.queue.isEmpty() || state.current == null) {
            playQueue(listOf(track), 0, urlFor)
            return
        }
        val insertAt = if (afterCurrent) {
            (state.index + 1).coerceAtMost(state.queue.size)
        } else {
            state.queue.size
        }
        val newQueue = state.queue.toMutableList().also { it.add(insertAt, track) }
        _state.value = state.copy(queue = newQueue)
        withController { player ->
            val item = mediaItem(track, urlFor(track), withArtwork = false)
            if (player.mediaItemCount == state.queue.size) {
                player.addMediaItem(insertAt.coerceAtMost(player.mediaItemCount), item)
            } else {
                val position = player.currentPosition.coerceAtLeast(0L)
                val playing = player.isPlaying
                val items = newQueue.mapIndexed { index, queued ->
                    mediaItem(queued, urlFor(queued), withArtwork = index == state.index)
                }
                player.setMediaItems(items, state.index, position)
                player.prepare()
                if (playing) player.play()
            }
            publish()
        }
    }

    fun next() {
        withController { player ->
            if (player.mediaItemCount == 0) return@withController
            if (player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
            } else {
                player.seekTo(0, 0L)
            }
            publish()
        }
    }

    fun previous() {
        withController { player ->
            if (player.mediaItemCount == 0) return@withController
            if (player.currentPosition > 3_000) {
                player.seekTo(0)
            } else if (player.hasPreviousMediaItem()) {
                player.seekToPreviousMediaItem()
            } else {
                player.seekTo(player.mediaItemCount - 1, 0L)
            }
            publish()
        }
    }

    fun toggleShuffle() {
        val enabled = !_state.value.shuffle
        withController { player -> player.shuffleModeEnabled = enabled }
        _state.value = _state.value.copy(shuffle = enabled)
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
        val item = mediaItem(track, url)
        withController { player ->
            val index = player.currentMediaItemIndex
            if (player.mediaItemCount > 0 && index >= 0) {
                player.replaceMediaItem(index, item)
            } else {
                player.setMediaItem(item)
            }
            player.prepare()
            player.play()
            publish()
        }
    }

    private fun mediaItem(track: Track?, url: String, withArtwork: Boolean = true): MediaItem {
        val seed = track?.id ?: url
        val extras = Bundle().apply { putString(EXTRA_TRACK_ID, track?.id) }
        val metadata = MediaMetadata.Builder()
            .setTitle(track?.title ?: "MISUC")
            .setArtist(track?.artistName ?: "")
            .setDisplayTitle(track?.title ?: "MISUC")
            .setExtras(extras)
        if (withArtwork) {
            metadata.setArtworkData(CoverArtwork.artwork(seed), MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        }
        return MediaItem.Builder()
            .setUri(url)
            .setMediaId(track?.id ?: url)
            .setMediaMetadata(metadata.build())
            .build()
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
        val rawPosition = player.currentPosition.coerceAtLeast(0L)
        val held = heldSeekPosition
        val position = if (held != null && SystemClock.elapsedRealtime() < heldSeekUntilElapsed && abs(rawPosition - held) > 400L) {
            held
        } else {
            if (held != null && abs(rawPosition - held) <= 400L) {
                heldSeekPosition = null
            }
            rawPosition
        }
        val nextProgress = PlayerProgress(
            positionMs = position,
            durationMs = duration,
        )
        if (nextProgress != _progress.value) {
            _progress.value = nextProgress
        }
        val nextState = _state.value.copy(isPlaying = player.isPlaying)
        if (nextState != _state.value) {
            _state.value = nextState
        }
    }
}
