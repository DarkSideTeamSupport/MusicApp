package com.misuc.app.ui

import android.widget.Toast
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.misuc.app.ui.components.MiniPlayer
import com.misuc.app.ui.components.MisucBottomBar
import com.misuc.app.ui.components.TabDest
import com.misuc.app.ui.components.TrackMenu
import com.misuc.app.ui.components.UpdateDialog
import com.misuc.app.ui.components.PlaylistPicker
import com.misuc.app.ui.screens.AlbumScreen
import com.misuc.app.ui.screens.ArtistScreen
import com.misuc.app.ui.screens.AuthScreen
import com.misuc.app.ui.screens.CollectionScreen
import com.misuc.app.ui.screens.DislikesScreen
import com.misuc.app.ui.screens.HomeScreen
import com.misuc.app.ui.screens.LikesScreen
import com.misuc.app.ui.screens.NowPlayingScreen
import com.misuc.app.ui.screens.ProfileScreen
import com.misuc.app.ui.screens.SearchScreen
import com.misuc.app.ui.screens.UploadScreen
import com.misuc.app.ui.theme.MisucColors

@Composable
fun MisucRoot(viewModel: MisucViewModel, onUpdate: (String) -> Unit = {}) {
    val nav = rememberNavController()
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val hideChrome = route == "player" || route == "auth" || route == "upload"

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MisucColors.Ink,
        bottomBar = {
            if (!hideChrome) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    MiniPlayerHost(
                        viewModel = viewModel,
                        likedIds = catalog.likedIds,
                        onOpen = { nav.navigate("player") },
                        onArtist = { nav.navigate("artist/$it") },
                    )
                    MisucBottomBar(current = selectedTab(route)) { tab ->
                        openTab(nav, tab)
                    }
                }
            }
        },
    ) { padding ->
        val hostPadding = if (route == "player") PaddingValues(0.dp) else padding
        NavHost(
            navController = nav,
            startDestination = TabDest.Wave.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(hostPadding),
            enterTransition = { fadeIn(tween(180)) },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(180)) },
            popExitTransition = { fadeOut(tween(160)) },
        ) {
            composable(TabDest.Wave.route) {
                val player by viewModel.playerState.collectAsStateWithLifecycle()
                HomeScreen(
                    state = catalog,
                    player = player,
                    onPlayWave = viewModel::playWave,
                    onTogglePlay = viewModel::togglePlay,
                    onWaveSettings = viewModel::setWaveSettings,
                    onSearch = { nav.navigate(TabDest.Search.route) },
                    onAuth = { nav.navigate("profile") },
                    onUpload = { nav.navigate("upload") },
                    onPlay = viewModel::play,
                    onLike = viewModel::toggleLike,
                    onMore = viewModel::openMenu,
                    onArtist = { nav.navigate("artist/$it") },
                    onAlbum = { nav.navigate("album/$it") },
                )
            }
            composable(TabDest.Search.route) {
                SearchScreen(
                    state = catalog,
                    onQuery = viewModel::search,
                    onPlay = viewModel::play,
                    onLike = viewModel::toggleLike,
                    onMore = viewModel::openMenu,
                    onArtist = { nav.navigate("artist/$it") },
                    onAlbum = { nav.navigate("album/$it") },
                    onExternalSearch = viewModel::searchExternal,
                    onExternalDownload = viewModel::downloadExternal,
                    onSearchGenre = viewModel::setSearchGenre,
                    onPlayPlaylist = viewModel::playPlaylist,
                )
            }
            composable(TabDest.Collection.route) {
                CollectionScreen(
                    state = catalog,
                    onLikes = { nav.navigate(TabDest.Likes.route) },
                    onDislikes = { nav.navigate("dislikes") },
                    onPlayWave = viewModel::playWave,
                    onPlay = viewModel::play,
                    onLike = viewModel::toggleLike,
                    onMore = viewModel::openMenu,
                    onDownload = viewModel::downloadTrack,
                    onArtist = { nav.navigate("artist/$it") },
                    onAlbum = { nav.navigate("album/$it") },
                    onSearch = { nav.navigate(TabDest.Search.route) },
                    onAuth = { nav.navigate("profile") },
                    onUpload = { nav.navigate("upload") },
                    onImportUrl = viewModel::setImportUrl,
                    onImportStart = viewModel::startPlaylistImport,
                    onImportDismiss = viewModel::dismissPlaylistImport,
                    onImportDismissJob = viewModel::dismissImportJob,
                    onPlaylistTitle = viewModel::setCollectionPlaylistTitle,
                    onCreatePlaylist = viewModel::createNamedPlaylist,
                    onPlayPlaylist = viewModel::playPlaylist,
                )
            }
            composable(TabDest.Likes.route) {
                LikesScreen(
                    state = catalog,
                    onBack = { nav.popBackStack() },
                    onPlay = viewModel::play,
                    onLike = viewModel::toggleLike,
                    onMore = viewModel::openMenu,
                    onArtist = { nav.navigate("artist/$it") },
                )
            }
            composable("dislikes") {
                DislikesScreen(
                    state = catalog,
                    onBack = { nav.popBackStack() },
                    onPlay = viewModel::play,
                    onLike = viewModel::toggleLike,
                    onMore = viewModel::openMenu,
                    onArtist = { nav.navigate("artist/$it") },
                    onUndislike = viewModel::undislikeTrack,
                )
            }
            composable("artist/{id}") { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                ArtistScreen(
                    artistId = id,
                    state = catalog,
                    loadArtist = viewModel::artist,
                    tracks = viewModel.tracksByArtist(id),
                    onBack = { nav.popBackStack() },
                    onPlay = viewModel::play,
                    onLike = viewModel::toggleLike,
                    onLikeArtist = viewModel::likeArtist,
                    onMore = viewModel::openMenu,
                )
            }
            composable("album/{id}") { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                AlbumScreen(
                    albumId = id,
                    state = catalog,
                    loadAlbum = viewModel::album,
                    tracks = viewModel.tracksByAlbum(id),
                    onBack = { nav.popBackStack() },
                    onPlay = viewModel::play,
                    onLike = viewModel::toggleLike,
                    onMore = viewModel::openMenu,
                    onArtist = { nav.navigate("artist/$it") },
                )
            }
            composable(
                route = "player",
                enterTransition = { slideInVertically(tween(260)) { it / 3 } + fadeIn(tween(180)) },
                exitTransition = { slideOutVertically(tween(240)) { it / 3 } + fadeOut(tween(160)) },
                popEnterTransition = { fadeIn(tween(180)) },
                popExitTransition = { slideOutVertically(tween(240)) { it / 3 } + fadeOut(tween(160)) },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MisucColors.Ink),
                )
            }
            composable("profile") {
                ProfileScreen(
                    state = catalog,
                    onBack = { nav.popBackStack() },
                    onLogin = { nav.navigate("auth") },
                    onLogout = viewModel::logout,
                    onAutoDownload = viewModel::setAutoDownloadLikes,
                    onWifiOnly = viewModel::setDownloadWifiOnly,
                    onClearDownloads = viewModel::clearDownloads,
                    onCheckUpdate = viewModel::checkUpdateNow,
                    onInstallUpdate = {
                        catalog.updateApkUrl?.takeIf { it.isNotBlank() }?.let(onUpdate)
                    },
                )
            }
            composable("auth") {
                AuthScreen(
                    onBack = { nav.popBackStack() },
                    onLogin = viewModel::login,
                    onRegister = viewModel::register,
                )
            }
            composable("upload") {
                UploadScreen(
                    state = catalog,
                    fileTitle = viewModel::fileTitle,
                    onBack = { nav.popBackStack() },
                    onAuth = { nav.navigate("auth") },
                    onUpload = viewModel::upload,
                )
            }
        }
    }
        if (route == "player") {
            val player by viewModel.playerState.collectAsStateWithLifecycle()
            val sleepTimer by viewModel.sleepTimer.collectAsStateWithLifecycle()
            val track = player.current
            val albumTitle = catalog.feed?.albums?.firstOrNull { it.id == track?.albumId }?.title
            val headerTitle = if (track != null && catalog.waveTracks.any { it.id == track.id }) {
                "Моя волна"
            } else {
                "Сейчас играет"
            }
            NowPlayingScreen(
                player = player,
                progress = viewModel.playerProgress,
                liked = track?.id in catalog.likedIds,
                albumTitle = albumTitle,
                headerTitle = headerTitle,
                downloaded = track?.id in catalog.downloadedIds || track?.id?.let(viewModel::isDownloaded) == true,
                downloading = track?.id in catalog.downloadingIds,
                sleepTimer = sleepTimer,
                onClose = { nav.popBackStack() },
                onToggle = viewModel::togglePlay,
                onNext = viewModel::next,
                onPrev = viewModel::previous,
                onSeek = viewModel::seek,
                onLike = { track?.let(viewModel::toggleLike) },
                onDislike = viewModel::dislikeCurrent,
                onRepeat = viewModel::toggleRepeat,
                onArtist = { track?.artistId?.let { nav.navigate("artist/$it") } },
                onAlbum = track?.albumId?.let { albumId -> { nav.navigate("album/$albumId") } },
                onMore = { track?.let(viewModel::openMenu) },
                onPlayQueueIndex = { index -> viewModel.play(player.queue, index) },
                onDownload = viewModel::downloadCurrentTrack,
                onSleepEndOfTrack = viewModel::setSleepEndOfTrack,
                onStartSleep = viewModel::startSleepTimer,
                onStopSleep = viewModel::stopSleepTimer,
            )
        }
        val updateVersion = catalog.updateVersionName
        if (updateVersion != null) {
            UpdateDialog(
                versionName = updateVersion,
                message = catalog.updateMessage.orEmpty(),
                onUpdate = {
                    catalog.updateApkUrl?.takeIf { it.isNotBlank() }?.let(onUpdate)
                    viewModel.dismissUpdate()
                },
                onDismiss = viewModel::dismissUpdate,
            )
        }
        TrackMenu(
            track = catalog.menuTrack,
            liked = catalog.menuTrack?.id in catalog.likedIds,
            downloaded = catalog.menuTrack?.id in catalog.downloadedIds,
            downloading = catalog.menuTrack?.id in catalog.downloadingIds,
            disliked = catalog.menuTrack?.id in catalog.dislikedIds,
            albumTitle = catalog.feed?.albums?.firstOrNull { it.id == catalog.menuTrack?.albumId }?.title,
            onDismiss = viewModel::closeMenu,
            onPlay = {
                catalog.menuTrack?.let { track ->
                    val queue = catalog.feed?.tracks.orEmpty().ifEmpty { listOf(track) }
                    viewModel.play(queue, queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0))
                }
                viewModel.closeMenu()
            },
            onLike = {
                catalog.menuTrack?.let(viewModel::toggleLike)
                viewModel.closeMenu()
            },
            onArtist = {
                catalog.menuTrack?.artistId?.let { nav.navigate("artist/$it") }
                viewModel.closeMenu()
            },
            onAlbum = catalog.menuTrack?.albumId?.let { albumId ->
                {
                    nav.navigate("album/$albumId")
                    viewModel.closeMenu()
                }
            },
            onAddToPlaylist = {
                catalog.menuTrack?.let { track ->
                    viewModel.closeMenu()
                    viewModel.openPlaylistPicker(track)
                }
            },
            onWave = {
                catalog.menuTrack?.let(viewModel::playWaveFromTrack)
                viewModel.closeMenu()
            },
            onDownload = {
                catalog.menuTrack?.let(viewModel::downloadTrack)
            },
            onPlayNext = {
                catalog.menuTrack?.let(viewModel::playNext)
                viewModel.closeMenu()
            },
            onAddToQueue = {
                catalog.menuTrack?.let(viewModel::addToQueue)
                viewModel.closeMenu()
            },
            onDislike = {
                catalog.menuTrack?.let { track ->
                    if (track.id in catalog.dislikedIds) {
                        viewModel.undislikeTrack(track)
                    } else {
                        viewModel.dislikeTrack(track)
                    }
                }
                viewModel.closeMenu()
            },
        )
        catalog.playlistPickerTrack?.let { pickerTrack ->
            PlaylistPicker(
                trackTitle = pickerTrack.title,
                playlists = catalog.playlists,
                busy = catalog.playlistBusy,
                newTitle = catalog.playlistNewTitle,
                onNewTitle = viewModel::setPlaylistNewTitle,
                onCreate = viewModel::createPlaylistAndAdd,
                onSelect = viewModel::addToPlaylist,
                onDismiss = viewModel::closePlaylistPicker,
            )
        }
        val context = LocalContext.current
        LaunchedEffect(catalog.playlistMessage) {
            val message = catalog.playlistMessage ?: return@LaunchedEffect
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.dismissPlaylistMessage()
        }
    }
}

@Composable
private fun MiniPlayerHost(
    viewModel: MisucViewModel,
    likedIds: Set<String>,
    onOpen: () -> Unit,
    onArtist: (String) -> Unit,
) {
    val player by viewModel.playerState.collectAsStateWithLifecycle()
    MiniPlayer(
        state = player,
        liked = player.current?.id in likedIds,
        progress = viewModel.playerProgress,
        onOpen = onOpen,
        onToggle = viewModel::togglePlay,
        onLike = { player.current?.let(viewModel::toggleLike) },
        onArtist = { player.current?.artistId?.let(onArtist) },
    )
}


private fun selectedTab(route: String?): String? {
    return when {
        route == null -> TabDest.Wave.route
        route == TabDest.Wave.route -> TabDest.Wave.route
        route.startsWith("artist/") || route.startsWith("album/") -> TabDest.Wave.route
        route == "profile" || route == "dislikes" || route == TabDest.Likes.route -> TabDest.Collection.route
        else -> route
    }
}

private fun openTab(nav: NavHostController, tab: TabDest) {
    if (tab == TabDest.Wave) {
        val restored = nav.popBackStack(TabDest.Wave.route, inclusive = false)
        if (!restored) {
            nav.navigate(TabDest.Wave.route) {
                launchSingleTop = true
            }
        }
        return
    }
    nav.navigate(tab.route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}


