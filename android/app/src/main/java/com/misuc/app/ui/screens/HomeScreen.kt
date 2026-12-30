package com.misuc.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.data.model.Album
import com.misuc.app.data.model.Artist
import com.misuc.app.data.model.Track
import com.misuc.app.data.model.WaveSettings
import com.misuc.app.player.PlayerUiState
import com.misuc.app.ui.CatalogState
import com.misuc.app.ui.components.CoverArt
import com.misuc.app.ui.components.TrackRow
import com.misuc.app.ui.components.WaveSettingsSheet
import com.misuc.app.ui.theme.MisucColors

@Composable
fun HomeScreen(
    state: CatalogState,
    player: PlayerUiState,
    onPlayWave: () -> Unit,
    onTogglePlay: () -> Unit,
    onWaveSettings: (WaveSettings) -> Unit,
    onSearch: () -> Unit,
    onAuth: () -> Unit,
    onUpload: () -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onLike: (Track) -> Unit,
    onMore: (Track) -> Unit,
    onArtist: (String) -> Unit,
    onAlbum: (String) -> Unit,
) {
    val feed = state.feed
    val tracks = feed?.tracks.orEmpty()
    val albums = feed?.albums.orEmpty()
    val artists = feed?.artists.orEmpty()
    val trending = remember(tracks) { tracks.sortedByDescending { it.playsCount }.take(10) }
    val waveIds = remember(state.waveTracks) { state.waveTracks.map { it.id }.toSet() }
    val waveActive = player.current?.id in waveIds && state.waveTracks.isNotEmpty()
    val preview = when {
        waveActive -> player.current
        state.waveTracks.isNotEmpty() -> state.waveTracks.first()
        else -> tracks.firstOrNull()
    }
    var showWaveSettings by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        WaveBackdrop(playing = waveActive, seed = preview?.artistId ?: preview?.id ?: "wave")
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            item {
                WaveHeader(
                    state = state,
                    onSearch = onSearch,
                    onAuth = onAuth,
                    onUpload = onUpload,
                    onWaveSettings = { showWaveSettings = true },
                )
            }
            item {
                WaveHero(
                    waveBusy = state.waveBusy,
                    waveActive = waveActive,
                    isPlaying = player.isPlaying,
                    preview = preview,
                    liked = preview?.id in state.likedIds,
                    onPlayWave = onPlayWave,
                    onTogglePlay = onTogglePlay,
                    onLike = { preview?.let(onLike) },
                )
            }
            state.waveMessage?.let { message ->
                item {
                    Text(
                        message,
                        color = MisucColors.Gold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                }
            }
            if (trending.isNotEmpty()) {
                item { SectionHeader("В тренде", "Смотреть все", onSearch) }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(trending, key = { it.id }) { track ->
                            TrendingCard(
                                track = track,
                                rank = trending.indexOf(track) + 1,
                                onPlay = { onPlay(tracks, tracks.indexOf(track).coerceAtLeast(0)) },
                            )
                        }
                    }
                }
            }
            if (artists.isNotEmpty()) {
                item { SectionTitle("Популярные артисты") }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(artists, key = { it.id }) { artist -> ArtistTile(artist) { onArtist(artist.id) } }
                    }
                }
            }
            if (albums.isNotEmpty()) {
                item { SectionTitle("Альбомы") }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(albums, key = { it.id }) { album -> AlbumTile(album) { onAlbum(album.id) } }
                    }
                }
            }
            item { SectionTitle("Новинки") }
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
    if (showWaveSettings) {
        WaveSettingsSheet(
            settings = state.waveSettings,
            onChange = onWaveSettings,
            onDismiss = { showWaveSettings = false },
        )
    }
}

@Composable
private fun WaveBackdrop(playing: Boolean, seed: String) {
    val hash = remember(seed) { seed.hashCode() }
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(Color.Black)
        if (playing) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF7A3CFF), Color(0xFF3A1478), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.22f),
                    radius = size.minDimension * 0.95f,
                ),
                radius = size.minDimension * 0.95f,
                center = Offset(size.width * 0.5f, size.height * 0.22f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFB44CFF).copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(size.width * 0.18f, size.height * 0.38f),
                    radius = size.minDimension * 0.55f,
                ),
                radius = size.minDimension * 0.55f,
                center = Offset(size.width * 0.18f, size.height * 0.38f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF4A1C9A).copy(alpha = 0.7f), Color.Transparent),
                    center = Offset(size.width * 0.86f, size.height * 0.30f),
                    radius = size.minDimension * 0.5f,
                ),
                radius = size.minDimension * 0.5f,
                center = Offset(size.width * 0.86f, size.height * 0.30f),
            )
        } else {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFC107), Color(0xFFFF7A18), Color.Transparent),
                    center = Offset(size.width * 0.52f, size.height * 0.20f),
                    radius = size.minDimension * 0.72f,
                ),
                radius = size.minDimension * 0.72f,
                center = Offset(size.width * 0.52f, size.height * 0.20f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFF2D8A), Color(0xFFB01060).copy(alpha = 0.4f), Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * 0.16f),
                    radius = size.minDimension * 0.62f,
                ),
                radius = size.minDimension * 0.62f,
                center = Offset(size.width * 0.12f, size.height * 0.16f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFF4D2E), Color.Transparent),
                    center = Offset(size.width * 0.92f, size.height * 0.18f),
                    radius = size.minDimension * 0.58f,
                ),
                radius = size.minDimension * 0.58f,
                center = Offset(size.width * 0.92f, size.height * 0.18f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFE066).copy(alpha = 0.85f), Color.Transparent),
                    center = Offset(size.width * (0.42f + (hash % 7) * 0.02f), size.height * 0.28f),
                    radius = size.minDimension * 0.38f,
                ),
                radius = size.minDimension * 0.38f,
                center = Offset(size.width * 0.48f, size.height * 0.28f),
            )
        }
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f), Color.Black),
                startY = size.height * 0.34f,
                endY = size.height * 0.72f,
            ),
        )
    }
}

@Composable
private fun WaveHeader(
    state: CatalogState,
    onSearch: () -> Unit,
    onAuth: () -> Unit,
    onUpload: () -> Unit,
    onWaveSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFFFF4FA3), Color(0xFFFFC107))))
                .clickable(onClick = onAuth),
            contentAlignment = Alignment.Center,
        ) {
            Text("M", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
        }
        Text(
            "Моя волна",
            color = Color(0xFFFFE14A),
            fontWeight = FontWeight.Black,
            fontSize = 22.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onWaveSettings) {
            Icon(Icons.Filled.Tune, contentDescription = "Настроить волну", tint = MisucColors.Text)
        }
        IconButton(onClick = onSearch) {
            Icon(Icons.Filled.Search, contentDescription = "Поиск", tint = MisucColors.Text)
        }
        Text(
            text = state.userName ?: "Войти",
            color = MisucColors.Text,
            fontSize = 13.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onAuth)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .clickable(onClick = onUpload),
            contentAlignment = Alignment.Center,
        ) {
            CoverArt(seed = state.userName ?: "upload", size = 28.dp, radius = 14.dp)
        }
    }
}

@Composable
private fun WaveHero(
    waveBusy: Boolean,
    waveActive: Boolean,
    isPlaying: Boolean,
    preview: Track?,
    liked: Boolean,
    onPlayWave: () -> Unit,
    onTogglePlay: () -> Unit,
    onLike: () -> Unit,
) {
    val action = {
        if (waveActive) onTogglePlay() else onPlayWave()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (waveActive && preview != null) {
            Text(
                preview.artistName.uppercase(),
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = 34.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp, bottom = 18.dp),
            )
            CoverArt(seed = preview.id, size = 168.dp, radius = 18.dp)
        } else {
            Spacer(Modifier.height(36.dp))
            Text(
                "Моя волна",
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = 44.sp,
                textAlign = TextAlign.Center,
            )
        }
        Box(
            modifier = Modifier
                .padding(top = 22.dp)
                .size(84.dp)
                .clip(CircleShape)
                .background(if (waveActive) Color.White.copy(alpha = 0.18f) else Color(0xFFFFE14A))
                .clickable(enabled = !waveBusy, onClick = action),
            contentAlignment = Alignment.Center,
        ) {
            when {
                waveBusy -> CircularProgressIndicator(
                    modifier = Modifier.size(32.dp),
                    color = if (waveActive) Color.White else MisucColors.Ink,
                    strokeWidth = 3.dp,
                )
                waveActive && isPlaying -> Icon(
                    Icons.Filled.Pause,
                    contentDescription = "Пауза",
                    tint = Color.White,
                    modifier = Modifier.size(40.dp),
                )
                else -> Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = "Слушать волну",
                    tint = if (waveActive) Color.White else MisucColors.Ink,
                    modifier = Modifier.size(42.dp),
                )
            }
        }
        if (preview != null) {
            Row(
                modifier = Modifier
                    .padding(top = 22.dp, bottom = 8.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        preview.artistName.uppercase(),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        preview.title.uppercase(),
                        color = Color.White.copy(alpha = 0.86f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onLike) {
                    Icon(
                        imageVector = if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Нравится",
                        tint = if (liked) MisucColors.Heart else Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, action: String, onAction: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = MisucColors.Text, fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.weight(1f))
        Text(action, color = MisucColors.Muted, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onAction))
    }
}

@Composable
private fun TrendingCard(track: Track, rank: Int, onPlay: () -> Unit) {
    Column(modifier = Modifier.width(132.dp).clickable(onClick = onPlay)) {
        Box {
            CoverArt(seed = track.id, size = 132.dp, radius = 18.dp)
            Text(
                text = rank.toString(),
                color = MisucColors.Text,
                fontWeight = FontWeight.Black,
                fontSize = 22.sp,
                modifier = Modifier.padding(10.dp),
            )
        }
        Text(
            track.title,
            color = MisucColors.Text,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
            fontSize = 14.sp,
        )
        Text(track.artistName, color = MisucColors.Muted, maxLines = 1, fontSize = 12.sp)
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text = text,
        color = MisucColors.Text,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

@Composable
private fun AlbumTile(album: Album, onClick: () -> Unit) {
    Column(modifier = Modifier.width(132.dp).clickable(onClick = onClick)) {
        CoverArt(seed = album.id, size = 132.dp, radius = 18.dp)
        Text(
            album.title,
            color = MisucColors.Text,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
            fontSize = 14.sp,
        )
        Text(album.artistName, color = MisucColors.Muted, maxLines = 1, fontSize = 12.sp)
    }
}

@Composable
private fun ArtistTile(artist: Artist, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(78.dp).clickable(onClick = onClick),
    ) {
        CoverArt(seed = artist.id, size = 72.dp, radius = 36.dp)
        Text(
            artist.name,
            color = MisucColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
            fontSize = 12.sp,
        )
    }
}
