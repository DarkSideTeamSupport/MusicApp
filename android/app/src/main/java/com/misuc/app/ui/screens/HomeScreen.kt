package com.misuc.app.ui.screens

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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.data.model.Album
import com.misuc.app.data.model.Artist
import com.misuc.app.data.model.Genre
import com.misuc.app.data.model.Track
import com.misuc.app.data.model.WaveSettings
import com.misuc.app.ui.CatalogState
import com.misuc.app.ui.components.CoverArt
import com.misuc.app.ui.components.MisucChip
import com.misuc.app.ui.components.TrackRow
import com.misuc.app.ui.components.WaveSettingsSheet
import com.misuc.app.ui.components.VinylArt
import com.misuc.app.ui.theme.MisucColors

@Composable
fun HomeScreen(
    state: CatalogState,
    onPlayWave: () -> Unit,
    onWaveSettings: (WaveSettings) -> Unit,
    onSearch: () -> Unit,
    onAuth: () -> Unit,
    onUpload: () -> Unit,
    onGenre: (Genre) -> Unit,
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
    val genres = feed?.genres.orEmpty()
    val trending = remember(tracks) { tracks.sortedByDescending { it.playsCount }.take(10) }
    var showWaveSettings by remember { mutableStateOf(false) }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MisucColors.Ink),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item { WaveHeader(state, onUpload, onAuth, onWaveSettings = { showWaveSettings = true }) }
        item { WaveHero(waveBusy = state.waveBusy, onPlayWave = onPlayWave) }
        state.waveMessage?.let { message ->
            item {
                Text(message, color = MisucColors.Gold, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            }
        }
        if (genres.isNotEmpty()) {
            item { SectionTitle("Жанры") }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(genres, key = { it.id }) { genre ->
                        MisucChip(text = genre.name, selected = false, onClick = { onGenre(genre) })
                    }
                }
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
    if (showWaveSettings) {
        WaveSettingsSheet(
            settings = state.waveSettings,
            onChange = onWaveSettings,
            onDismiss = { showWaveSettings = false },
        )
    }
}

@Composable
private fun WaveHeader(
    state: CatalogState,
    onUpload: () -> Unit,
    onAuth: () -> Unit,
    onWaveSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "MISUC",
            color = MisucColors.Text,
            fontWeight = FontWeight.Black,
            fontSize = 18.sp,
            letterSpacing = 1.4.sp,
            modifier = Modifier.weight(1f).clickable(onClick = onAuth),
        )
        IconButton(onClick = onWaveSettings) {
            Icon(Icons.Filled.Tune, contentDescription = "Настроить волну", tint = MisucColors.Text)
        }
        Text(
            text = state.userName ?: "Войти",
            color = MisucColors.Muted,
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
            VinylArt(size = 28.dp)
        }
    }
}

@Composable
private fun WaveHero(waveBusy: Boolean, onPlayWave: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp)
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        VinylArt(
            size = 230.dp,
            spinning = waveBusy,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(end = 120.dp),
        ) {
            Text("Волна", color = MisucColors.Text, fontWeight = FontWeight.Black, fontSize = 40.sp)
            Text(
                "Поток музыки\nдля твоего настроения",
                color = MisucColors.Muted,
                fontSize = 15.sp,
                modifier = Modifier.padding(top = 8.dp, bottom = 18.dp),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(28.dp))
                    .background(MisucColors.Gold)
                    .clickable(onClick = onPlayWave)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MisucColors.Ink, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (waveBusy) "Запускаем…" else "Слушать волну",
                    color = MisucColors.Ink,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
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
