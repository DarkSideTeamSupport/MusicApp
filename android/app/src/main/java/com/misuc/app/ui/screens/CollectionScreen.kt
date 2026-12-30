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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    onPlayWave: () -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onLike: (Track) -> Unit,
    onMore: (Track) -> Unit,
    onArtist: (String) -> Unit,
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
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var awaitingCreate by remember { mutableStateOf(false) }
    val titleFocus = remember { FocusRequester() }

    LaunchedEffect(showCreatePlaylist) {
        if (showCreatePlaylist) titleFocus.requestFocus()
    }
    LaunchedEffect(state.playlistBusy, state.collectionPlaylistTitle, awaitingCreate) {
        if (awaitingCreate && !state.playlistBusy && state.collectionPlaylistTitle.isEmpty()) {
            showCreatePlaylist = false
            awaitingCreate = false
        }
        if (awaitingCreate && !state.playlistBusy && state.collectionPlaylistTitle.isNotEmpty()) {
            awaitingCreate = false
        }
    }

    fun playMyMusic() {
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
                IconButton(onClick = onSearch) {
                    Icon(Icons.Filled.Search, contentDescription = "Поиск", tint = MisucColors.Text)
                }
                IconButton(onClick = onAuth) {
                    Icon(Icons.Filled.Person, contentDescription = "Профиль", tint = MisucColors.Text)
                }
            }
        }
        item {
            MyMusicHero(
                likedCount = state.likedTracks.size,
                playlistCount = state.playlists.size,
                onPlay = { playMyMusic() },
            )
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Плейлисты", color = MisucColors.Text, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.weight(1f))
                Text(
                    "${state.playlists.size}",
                    color = MisucColors.Muted,
                    fontSize = 13.sp,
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
        } else if (!state.playlistMessage.isNullOrBlank()) {
            item {
                Text(
                    state.playlistMessage.orEmpty(),
                    color = MisucColors.Gold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
        }
        item {
            Row(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MisucColors.Card)
                    .clickable(onClick = onLikes)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MisucColors.Heart.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Favorite, contentDescription = null, tint = MisucColors.Heart)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Мне нравится", color = MisucColors.Text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("${state.likedTracks.size} треков", color = MisucColors.Muted, fontSize = 13.sp)
                }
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
        item { SectionTitle("Каталог") }
        items(tracks, key = { it.id }) { track ->
            TrackRow(
                track = track,
                liked = track.id in state.likedIds,
                onPlay = { onPlay(tracks, tracks.indexOf(track)) },
                onLike = { onLike(track) },
                onArtist = { onArtist(track.artistId) },
                onMore = { onMore(track) },
            )
        }
    }
}

@Composable
private fun MyMusicHero(
    likedCount: Int,
    playlistCount: Int,
    onPlay: () -> Unit,
) {
    val subtitle = when {
        likedCount > 0 || playlistCount > 0 -> "$likedCount любимых · $playlistCount плейлистов"
        else -> "в одном месте"
    }
    Box(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .height(168.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF141416), Color(0xFF0A1218), Color(0xFF1A120C))))
            .clickable(onClick = onPlay),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val planetCenter = Offset(size.width * 0.86f, size.height * 0.42f)
            val planetRadius = size.minDimension * 0.62f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF2A2418), Color(0xFF0B0B0D), Color(0xFF050505)),
                    center = Offset(planetCenter.x - planetRadius * 0.2f, planetCenter.y - planetRadius * 0.15f),
                    radius = planetRadius,
                ),
                radius = planetRadius,
                center = planetCenter,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, MisucColors.Gold.copy(alpha = 0.55f), Color.Transparent),
                    center = planetCenter,
                    radius = planetRadius * 1.08f,
                ),
                radius = planetRadius * 1.02f,
                center = planetCenter,
                style = Stroke(width = 10.dp.toPx()),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.10f),
                radius = planetRadius * 0.72f,
                center = Offset(planetCenter.x - planetRadius * 0.18f, planetCenter.y - planetRadius * 0.22f),
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0xCC000000)),
                    startY = size.height * 0.45f,
                    endY = size.height,
                ),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 18.dp, end = 88.dp),
        ) {
            Text("Моя музыка", color = MisucColors.Text, fontWeight = FontWeight.Bold, fontSize = 24.sp)
            Text(subtitle, color = MisucColors.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, bottom = 16.dp)
                .size(48.dp)
                .clip(CircleShape)
                .background(MisucColors.Gold)
                .clickable(onClick = onPlay),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = "Слушать", tint = MisucColors.Ink)
        }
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
