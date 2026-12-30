package com.misuc.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.data.model.Album
import com.misuc.app.data.model.Artist
import com.misuc.app.data.model.ImportJobUi
import com.misuc.app.data.model.Playlist
import com.misuc.app.data.model.Track
import com.misuc.app.ui.CatalogState
import com.misuc.app.ui.components.CoverArt
import com.misuc.app.ui.components.MisucField
import com.misuc.app.ui.components.MisucPrimaryButton
import com.misuc.app.ui.components.TrackRow
import com.misuc.app.ui.theme.MisucColors

@Composable
fun CollectionScreen(
    state: CatalogState,
    onLikes: () -> Unit,
    onDislikes: () -> Unit,
    onPlayWave: () -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onLike: (Track) -> Unit,
    onMore: (Track) -> Unit,
    onDownload: (Track) -> Unit,
    onArtist: (String) -> Unit,
    onAlbum: (String) -> Unit,
    onSearch: () -> Unit,
    onAuth: () -> Unit,
    onUpload: () -> Unit,
    onImportUrl: (String) -> Unit = {},
    onImportStart: () -> Unit = {},
    onImportDismiss: () -> Unit = {},
    onImportDismissJob: (String) -> Unit = {},
    onPlaylistTitle: (String) -> Unit = {},
    onCreatePlaylist: () -> Unit = {},
    onPlayPlaylist: (Playlist) -> Unit = {},
) {
    val tracks = state.feed?.tracks.orEmpty()
    val albums = state.feed?.albums.orEmpty()
    val likedPreview = state.likedTracks.take(3)
    val favoriteArtists = remember(state.likedTracks, state.feed?.artists) {
        val fromLikes = state.likedTracks
            .groupBy { it.artistId to it.artistName }
            .entries
            .sortedByDescending { it.value.size }
            .map { (key, list) -> Artist(key.first, key.second) to list.size }
        if (fromLikes.isNotEmpty()) fromLikes.take(8)
        else state.feed?.artists.orEmpty().take(8).map { it to 0 }
    }
    val downloadedTracks = remember(tracks, state.likedTracks, state.downloadedIds) {
        (state.likedTracks + tracks).distinctBy { it.id }.filter { it.id in state.downloadedIds }
    }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var awaitingCreate by remember { mutableStateOf(false) }
    var showAlbums by remember { mutableStateOf(false) }
    var showDownloaded by remember { mutableStateOf(false) }
    val titleFocus = remember { FocusRequester() }

    LaunchedEffect(state.playlistBusy, state.collectionPlaylistTitle, awaitingCreate) {
        if (awaitingCreate && !state.playlistBusy && state.collectionPlaylistTitle.isEmpty()) {
            showCreatePlaylist = false
            awaitingCreate = false
        }
        if (awaitingCreate && !state.playlistBusy && state.collectionPlaylistTitle.isNotEmpty()) {
            awaitingCreate = false
        }
    }

    fun playCollectionWave() {
        when {
            state.likedTracks.isNotEmpty() -> onPlay(state.likedTracks, 0)
            tracks.isNotEmpty() -> onPlay(tracks, 0)
            else -> onPlayWave()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MisucColors.Ink),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Коллекция",
                    color = MisucColors.Text,
                    fontWeight = FontWeight.Black,
                    fontSize = 30.sp,
                    modifier = Modifier.padding(start = 8.dp).weight(1f),
                )
                IconButton(onClick = {
                    showCreatePlaylist = true
                }) {
                    Icon(Icons.Filled.Add, contentDescription = "Создать плейлист", tint = MisucColors.Text)
                }
                IconButton(onClick = onAuth) {
                    Icon(Icons.Filled.Person, contentDescription = "Профиль", tint = MisucColors.Text)
                }
                IconButton(onClick = onSearch) {
                    Icon(Icons.Filled.Search, contentDescription = "Поиск", tint = MisucColors.Text)
                }
            }
        }
        item {
            Row(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MisucColors.Card)
                    .clickable {
                        showCreatePlaylist = true
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MisucColors.Gold),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = MisucColors.Ink, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Создать плейлист", color = MisucColors.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Соберите свои треки в один список", color = MisucColors.Muted, fontSize = 12.sp)
                }
            }
        }
        if (showCreatePlaylist) {
            item {
                CreatePlaylistCard(
                    title = state.collectionPlaylistTitle,
                    busy = state.playlistBusy,
                    loggedIn = state.loggedIn,
                    message = state.playlistMessage,
                    focusRequester = titleFocus,
                    onTitle = onPlaylistTitle,
                    onCreate = {
                        awaitingCreate = true
                        onCreatePlaylist()
                    },
                    onAuth = onAuth,
                    onClose = {
                        showCreatePlaylist = false
                        awaitingCreate = false
                    },
                )
            }
        }
        item {
            CollectionWaveBanner(onPlay = { playCollectionWave() })
        }
        item {
            LikesHeader(
                count = state.likedTracks.size,
                onClick = onLikes,
            )
        }
        items(likedPreview, key = { "like-${it.id}" }) { track ->
            TrackRow(
                track = track,
                liked = true,
                showLike = false,
                downloaded = track.id in state.downloadedIds,
                downloading = track.id in state.downloadingIds,
                onPlay = { onPlay(state.likedTracks, state.likedTracks.indexOf(track).coerceAtLeast(0)) },
                onLike = { onLike(track) },
                onArtist = { onArtist(track.artistId) },
                onMore = { onMore(track) },
                onDownload = { onDownload(track) },
            )
        }
        item {
            YearRecapRow(
                onClick = {
                    val queue = state.likedTracks.ifEmpty { tracks }
                    if (queue.isNotEmpty()) onPlay(queue, 0)
                },
            )
        }
        if (favoriteArtists.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { favoriteArtists.firstOrNull()?.first?.id?.let(onArtist) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Любимые исполнители",
                        color = MisucColors.Text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MisucColors.Muted)
                }
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    items(favoriteArtists, key = { it.first.id }) { (artist, count) ->
                        FavoriteArtistTile(
                            artist = artist,
                            rank = favoriteArtists.indexOfFirst { it.first.id == artist.id } + 1,
                            subtitle = if (count > 0) "$count треков" else "артист",
                            onClick = { onArtist(artist.id) },
                        )
                    }
                }
            }
        }
        item {
            Text(
                "Ещё у вас в Коллекции",
                color = MisucColors.Text,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            )
        }
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                    CollectionTile(
                        title = "Плейлисты",
                        subtitle = playlistSubtitle(state.playlists),
                        seed = state.playlists.firstOrNull()?.id ?: "playlists",
                        modifier = Modifier.weight(1f),
                        onClick = { showCreatePlaylist = true },
                    )
                    CollectionTile(
                        title = "Альбомы",
                        subtitle = albums.firstOrNull()?.title ?: "Пока пусто",
                        seed = albums.firstOrNull()?.id ?: "albums",
                        modifier = Modifier.weight(1f),
                        onClick = { showAlbums = !showAlbums },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                    CollectionTile(
                        title = "Скачанное",
                        subtitle = if (downloadedTracks.isEmpty()) "Пока пусто" else "${downloadedTracks.size} треков",
                        seed = downloadedTracks.firstOrNull()?.id ?: "downloads",
                        modifier = Modifier.weight(1f),
                        onClick = { showDownloaded = !showDownloaded },
                    )
                    CollectionTile(
                        title = "Моя волна",
                        subtitle = "по коллекции",
                        seed = "collection-wave",
                        modifier = Modifier.weight(1f),
                        onClick = { playCollectionWave() },
                    )
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Плейлисты", color = MisucColors.Text, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.weight(1f))
                Text(
                    if (showCreatePlaylist) "Закрыть" else "Создать",
                    color = MisucColors.Gold,
                    modifier = Modifier.clickable { showCreatePlaylist = !showCreatePlaylist },
                )
            }
        }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "create") {
                    CreatePlaylistTile(
                        active = showCreatePlaylist,
                        onClick = { showCreatePlaylist = !showCreatePlaylist },
                    )
                }
                items(state.playlists, key = { it.id }) { playlist ->
                    Column(
                        modifier = Modifier.width(132.dp).clickable { onPlayPlaylist(playlist) },
                    ) {
                        CoverArt(seed = playlist.id, size = 132.dp, radius = 18.dp)
                        Text(
                            playlist.title,
                            color = MisucColors.Text,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        Text("${playlist.trackCount} треков", color = MisucColors.Muted, fontSize = 12.sp)
                    }
                }
            }
        }
        if (!showCreatePlaylist && !state.playlistMessage.isNullOrBlank()) {
            item {
                Text(
                    state.playlistMessage.orEmpty(),
                    color = MisucColors.Gold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
        }
        if (showAlbums) {
            item { SectionTitle("Альбомы") }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(albums, key = { it.id }) { album ->
                        AlbumCollectionTile(album = album, onClick = { onAlbum(album.id) })
                    }
                }
            }
        }
        if (showDownloaded) {
            item { SectionTitle("Скачанное") }
            items(downloadedTracks, key = { "dl-${it.id}" }) { track ->
                TrackRow(
                    track = track,
                    liked = track.id in state.likedIds,
                    downloaded = true,
                    onPlay = { onPlay(downloadedTracks, downloadedTracks.indexOf(track).coerceAtLeast(0)) },
                    onLike = { onLike(track) },
                    onArtist = { onArtist(track.artistId) },
                    onMore = { onMore(track) },
                    onDownload = { onDownload(track) },
                )
            }
            if (downloadedTracks.isEmpty()) {
                item {
                    Text(
                        "Скачанных треков пока нет",
                        color = MisucColors.Muted,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onDislikes)
                    .padding(horizontal = 16.dp, vertical = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Ваши дизлайки",
                    color = MisucColors.Text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    modifier = Modifier.weight(1f),
                )
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MisucColors.Muted)
            }
        }
        item {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MisucColors.Card)
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Link, contentDescription = null, tint = MisucColors.Gold)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Импорт по ссылке", color = MisucColors.Text, fontWeight = FontWeight.Bold)
                        Text("Spotify · Яндекс Музыка", color = MisucColors.Muted, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                MisucField(
                    value = state.importUrl,
                    onValueChange = onImportUrl,
                    placeholder = "https://open.spotify.com/playlist/…",
                )
                Spacer(Modifier.height(10.dp))
                MisucPrimaryButton(
                    text = if (state.importBusy) "Проверяем ссылку…" else "Импортировать",
                    onClick = onImportStart,
                    enabled = !state.importBusy && state.importUrl.isNotBlank(),
                )
                state.imports.forEach { job ->
                    ImportJobRow(job = job, onDismiss = { onImportDismissJob(job.id) })
                }
                state.importMessage?.let { message ->
                    Text(message, color = MisucColors.Gold, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                }
                if (state.imports.isNotEmpty()) {
                    TextButton(onClick = onImportDismiss) {
                        Text("Скрыть все", color = MisucColors.Teal)
                    }
                }
            }
        }
        item {
            Text(
                "Загрузить трек",
                color = MisucColors.Gold,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clickable(onClick = onUpload),
            )
        }
    }
}

private fun playlistSubtitle(playlists: List<Playlist>): String {
    if (playlists.isEmpty()) return "Пока пусто"
    return playlists.take(2).joinToString(", ") { it.title }
}

@Composable
private fun CollectionWaveBanner(onPlay: () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFFB6FF3B), Color(0xFF7CFF4A), Color(0xFFD4FF6A)),
                    ),
                )
                .clickable(onClick = onPlay),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.18f),
                    radius = size.minDimension * 0.7f,
                    center = Offset(size.width * 0.82f, size.height * 0.2f),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Моя волна по коллекции", color = Color(0xFF163000), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color(0xFF102000), modifier = Modifier.size(22.dp))
                    Text("Коллекция", color = Color(0xFF102000), fontWeight = FontWeight.Black, fontSize = 22.sp)
                }
            }
        }
        Text(
            "У вашей музыки есть цвет",
            color = MisucColors.Muted,
            fontSize = 13.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp, bottom = 8.dp),
        )
    }
}

@Composable
private fun LikesHeader(count: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HeartMark()
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Мне нравится", color = MisucColors.Text, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MisucColors.Muted)
            }
            Text("$count треков", color = MisucColors.Muted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun HeartMark() {
    Canvas(modifier = Modifier.size(56.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.5f, size.height * 0.82f)
            cubicTo(size.width * 0.12f, size.height * 0.58f, size.width * 0.08f, size.height * 0.28f, size.width * 0.32f, size.height * 0.22f)
            cubicTo(size.width * 0.44f, size.height * 0.18f, size.width * 0.5f, size.height * 0.32f, size.width * 0.5f, size.height * 0.38f)
            cubicTo(size.width * 0.5f, size.height * 0.32f, size.width * 0.56f, size.height * 0.18f, size.width * 0.68f, size.height * 0.22f)
            cubicTo(size.width * 0.92f, size.height * 0.28f, size.width * 0.88f, size.height * 0.58f, size.width * 0.5f, size.height * 0.82f)
            close()
        }
        drawPath(path = path, brush = Brush.linearGradient(listOf(Color(0xFFFF8A9A), Color(0xFFFF4D6A), Color(0xFFB01E3A))))
    }
}

@Composable
private fun YearRecapRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF6A3CFF), Color(0xFFFF4FA3), Color(0xFFFFC107)))),
            contentAlignment = Alignment.Center,
        ) {
            Text("2026", color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Мой 2026", color = MisucColors.Text, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MisucColors.Muted)
            }
            Text("Это всё — музыка вашего года", color = MisucColors.Muted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun FavoriteArtistTile(
    artist: Artist,
    rank: Int,
    subtitle: String,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(132.dp).clickable(onClick = onClick),
    ) {
        CoverArt(seed = artist.id, size = 124.dp, radius = 62.dp)
        Text(
            "$rank",
            color = MisucColors.Text,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(artist.name, color = MisucColors.Text, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, color = MisucColors.Muted, fontSize = 12.sp)
    }
}

@Composable
private fun CollectionTile(
    title: String,
    subtitle: String,
    seed: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier.clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(seed = seed, size = 56.dp, radius = 12.dp)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = MisucColors.Text, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = MisucColors.Muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AlbumCollectionTile(album: Album, onClick: () -> Unit) {
    Column(modifier = Modifier.width(132.dp).clickable(onClick = onClick)) {
        CoverArt(seed = album.id, size = 132.dp, radius = 18.dp)
        Text(
            album.title,
            color = MisucColors.Text,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(album.artistName, color = MisucColors.Muted, maxLines = 1, fontSize = 12.sp)
    }
}

@Composable
private fun CreatePlaylistTile(
    active: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(112.dp)
            .height(148.dp)
            .clip(RoundedCornerShape(20.dp))
            .border(
                width = 1.dp,
                color = if (active) MisucColors.Gold.copy(alpha = 0.7f) else MisucColors.Hairline,
                shape = RoundedCornerShape(20.dp),
            )
            .background(if (active) MisucColors.Gold.copy(alpha = 0.10f) else MisucColors.Card)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (active) MisucColors.Gold else MisucColors.InkElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (active) Icons.Filled.Close else Icons.Filled.Add,
                contentDescription = null,
                tint = if (active) MisucColors.Ink else MisucColors.Text,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            if (active) "Закрыть" else "Создать\nплейлист",
            color = MisucColors.Text,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun CreatePlaylistCard(
    title: String,
    busy: Boolean,
    loggedIn: Boolean,
    message: String?,
    focusRequester: FocusRequester,
    onTitle: (String) -> Unit,
    onCreate: () -> Unit,
    onAuth: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MisucColors.Card)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Новый плейлист", color = MisucColors.Text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Дайте ему имя и сохраните", color = MisucColors.Muted, fontSize = 12.sp)
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Закрыть", tint = MisucColors.Muted)
            }
        }
        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
        }
        Spacer(Modifier.height(12.dp))
        MisucField(
            value = title,
            onValueChange = onTitle,
            placeholder = "Название плейлиста",
            modifier = Modifier.focusRequester(focusRequester),
        )
        Spacer(Modifier.height(10.dp))
        MisucPrimaryButton(
            text = if (busy) "Создаём…" else "Создать плейлист",
            onClick = onCreate,
            enabled = !busy && title.trim().isNotEmpty(),
        )
        if (!loggedIn) {
            Text(
                "Чтобы сохранять плейлисты, войдите в аккаунт",
                color = MisucColors.Muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp).clickable(onClick = onAuth),
            )
        }
        if (!message.isNullOrBlank()) {
            Text(message, color = MisucColors.Gold, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun ImportJobRow(job: ImportJobUi, onDismiss: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (job.running) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = MisucColors.Gold,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    imageVector = if (job.jobFailed) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = if (job.jobFailed) MisucColors.Heart else MisucColors.Gold,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = job.title.ifBlank { "Плейлист" },
                    color = MisucColors.Text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = importStatusText(job),
                    color = MisucColors.Muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = "Скрыть", tint = MisucColors.Muted)
            }
        }
        if (job.running && job.total > 0) {
            LinearProgressIndicator(
                progress = { (job.done.toFloat() / job.total).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(4.dp),
                color = MisucColors.Gold,
                trackColor = MisucColors.InkElevated,
            )
            job.current?.takeIf { it.isNotBlank() }?.let { current ->
                Text(
                    text = current,
                    color = MisucColors.Muted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

private fun importStatusText(job: ImportJobUi): String {
    val source = if (job.sourceLabel.isNotBlank()) " · ${job.sourceLabel}" else ""
    return when {
        job.pending -> "Проверяем ссылку…"
        job.running -> "Скачиваем ${job.done} из ${job.total}$source"
        job.jobFailed -> "Импорт не удался"
        else -> buildString {
            append("Готово: добавлено ${job.added} из ${job.total}")
            if (job.skipped > 0) append(", уже были: ${job.skipped}")
            if (job.failed > 0) append(", не найдено: ${job.failed}")
        }
    }
}
