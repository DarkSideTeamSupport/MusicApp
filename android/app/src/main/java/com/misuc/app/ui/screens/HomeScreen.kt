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
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.data.model.Album
import com.misuc.app.data.model.Artist
import com.misuc.app.data.model.Genre
import com.misuc.app.data.model.Track
import com.misuc.app.ui.CatalogState
import com.misuc.app.ui.components.CoverArt
import com.misuc.app.ui.components.MisucChip
import com.misuc.app.ui.components.TrackRow
import com.misuc.app.ui.theme.MisucColors

@Composable
fun HomeScreen(
    state: CatalogState,
    onPlayWave: () -> Unit,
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
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MisucColors.Ink),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item { WaveHeader(state, onUpload, onSearch, onAuth) }
        item { WaveHero(trackCount = tracks.size, onPlayWave = onPlayWave) }
        if (genres.isNotEmpty()) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(genres, key = { it.id }) { genre ->
                        MisucChip(text = genre.name, selected = false, onClick = { onGenre(genre) })
                    }
                }
            }
        }
        if (trending.isNotEmpty()) {
            item { SectionTitle("В тренде") }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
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
            item { SectionTitle("Артисты") }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(artists) { artist -> ArtistTile(artist) { onArtist(artist.id) } }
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
                    items(albums) { album -> AlbumTile(album) { onAlbum(album.id) } }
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

@Composable
private fun WaveHeader(
    state: CatalogState,
    onUpload: () -> Unit,
    onSearch: () -> Unit,
    onAuth: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Волна", color = MisucColors.Text, fontWeight = FontWeight.Black, fontSize = 28.sp)
            Text("Поток под твой вкус", color = MisucColors.Muted, fontSize = 12.sp)
        }
        IconButton(onClick = onUpload) {
            Icon(Icons.Filled.CloudUpload, contentDescription = "Загрузить", tint = MisucColors.Teal)
        }
        IconButton(onClick = onSearch) {
            Icon(Icons.Filled.Search, contentDescription = "Поиск", tint = MisucColors.Text)
        }
        Text(
            text = state.userName ?: "Войти",
            color = MisucColors.Teal,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(MisucColors.Teal.copy(alpha = 0.10f))
                .clickable(onClick = onAuth)
                .padding(horizontal = 10.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun WaveHero(trackCount: Int, onPlayWave: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .height(176.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(MisucColors.InkElevated)
            .border(1.dp, MisucColors.Hairline, RoundedCornerShape(28.dp))
            .clickable(onClick = onPlayWave),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = MisucColors.Teal.copy(alpha = 0.12f),
                radius = size.minDimension * 0.62f,
                center = Offset(size.width * 0.95f, size.height * 0.05f),
            )
            drawCircle(
                color = MisucColors.Gold.copy(alpha = 0.10f),
                radius = size.minDimension * 0.45f,
                center = Offset(size.width * 0.82f, size.height * 1.0f),
            )
            val bars = floatArrayOf(0.35f, 0.7f, 0.5f, 0.95f, 0.6f, 1f, 0.45f, 0.75f, 0.3f)
            val barWidth = 4.dp.toPx()
            val gap = 5.dp.toPx()
            val baseY = size.height * 0.86f
            val maxHeight = size.height * 0.5f
            bars.forEachIndexed { index, fraction ->
                val barHeight = maxHeight * fraction
                drawRoundRect(
                    color = MisucColors.Teal.copy(alpha = 0.55f),
                    topLeft = Offset(barWidth * 2 + index * (barWidth + gap), baseY - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f),
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                "МОЯ ВОЛНА",
                color = MisucColors.Teal,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text("Персональный поток", color = MisucColors.Text, fontSize = 24.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(6.dp))
            Text("$trackCount треков в каталоге", color = MisucColors.Muted, fontSize = 13.sp)
            Spacer(Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(MisucColors.Teal)
                    .clickable(onClick = onPlayWave)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = MisucColors.Ink,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("Слушать", color = MisucColors.Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}


@Composable
private fun TrendingCard(track: Track, rank: Int, onPlay: () -> Unit) {
    Column(modifier = Modifier.width(136.dp).clickable(onClick = onPlay)) {
        Box {
            CoverArt(seed = track.id, size = 136.dp, radius = 20.dp)
            Text(
                text = rank.toString(),
                color = MisucColors.Ink,
                fontWeight = FontWeight.Black,
                fontSize = 13.sp,
                modifier = Modifier
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(MisucColors.Gold)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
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
        modifier = Modifier.width(96.dp).clickable(onClick = onClick),
    ) {
        CoverArt(seed = artist.id, size = 92.dp, radius = 46.dp)
        Text(
            artist.name,
            color = MisucColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
            fontSize = 13.sp,
        )
    }
}

