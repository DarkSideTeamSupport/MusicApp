package com.misuc.app.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.data.model.Album
import com.misuc.app.data.model.Artist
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
    onGenre: (String) -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onLike: (Track) -> Unit,
    onMore: (Track) -> Unit,
    onArtist: (String) -> Unit,
    onAlbum: (String) -> Unit,
) {
    val feed = state.feed
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MisucColors.Ink),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Misuc", color = MisucColors.Gold, fontWeight = FontWeight.Black, fontSize = 26.sp)
                Spacer(Modifier.weight(1f))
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
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onAuth)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
        }
        item { WaveHero(onPlayWave) }
        if (!feed?.genres.isNullOrEmpty()) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(feed?.genres.orEmpty()) { genre ->
                        MisucChip(text = genre.name, selected = false, onClick = { onGenre(genre.name) })
                    }
                }
            }
        }
        item { SectionTitle("Подборки музыки") }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val albums = feed?.albums.orEmpty()
                if (albums.isNotEmpty()) {
                    items(albums) { album -> AlbumTile(album) { onAlbum(album.id) } }
                } else {
                    items(feed?.tracks.orEmpty().take(8), key = { it.id }) { track ->
                        val list = feed?.tracks.orEmpty()
                        Column(
                            modifier = Modifier
                                .width(132.dp)
                                .clickable { onPlay(list, list.indexOf(track).coerceAtLeast(0)) },
                        ) {
                            CoverArt(seed = track.id, size = 132.dp, radius = 18.dp)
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
                }
            }
        }
        item { SectionTitle("Артисты") }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(feed?.artists.orEmpty()) { artist -> ArtistTile(artist) { onArtist(artist.id) } }
            }
        }
        item { SectionTitle("Новые треки") }
        items(feed?.tracks.orEmpty(), key = { it.id }) { track ->
            val list = feed?.tracks.orEmpty()
            TrackRow(
                track = track,
                liked = track.id in state.likedIds,
                onPlay = { onPlay(list, list.indexOf(track)) },
                onLike = { onLike(track) },
                onArtist = { onArtist(track.artistId) },
                onMore = { onMore(track) },
            )
        }
    }
}

@Composable
private fun WaveHero(onPlayWave: () -> Unit) {
    val pulse = rememberInfiniteTransition(label = "wave")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    Box(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .height(248.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(
                Brush.verticalGradient(
                    listOf(MisucColors.WaveStart, MisucColors.WaveMid, MisucColors.WaveEnd),
                ),
            )
            .clickable(onClick = onPlayWave),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Моя волна", color = MisucColors.Text, fontSize = 42.sp, fontWeight = FontWeight.Black)
            Text("Слушать поток", color = MisucColors.Text.copy(alpha = 0.78f), modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(22.dp))
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .scale(scale)
                    .clip(CircleShape)
                    .background(MisucColors.Gold)
                    .clickable(onClick = onPlayWave),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Слушать", tint = MisucColors.Ink, modifier = Modifier.size(44.dp))
            }
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text = text,
        color = MisucColors.Text,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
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

