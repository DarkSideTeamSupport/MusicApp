package com.misuc.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.data.model.Track
import com.misuc.app.ui.CatalogState
import com.misuc.app.ui.components.CoverArt
import com.misuc.app.ui.components.MisucField
import com.misuc.app.ui.components.TrackRow
import com.misuc.app.ui.theme.MisucColors

@Composable
fun SearchScreen(
    state: CatalogState,
    onQuery: (String) -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onLike: (Track) -> Unit,
    onMore: (Track) -> Unit,
    onArtist: (String) -> Unit,
    onAlbum: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MisucColors.Ink),
    ) {
        Text(
            "Поиск",
            color = MisucColors.Text,
            fontWeight = FontWeight.Black,
            fontSize = 30.sp,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp),
        )
        MisucField(
            value = state.searchQuery,
            onValueChange = onQuery,
            placeholder = "Трек, артист, альбом",
            leading = { Icon(Icons.Filled.Search, contentDescription = null, tint = MisucColors.Muted) },
            modifier = Modifier.padding(16.dp),
        )
        if (state.searchQuery.trim().length < 2) {
            LazyColumn {
                item {
                    Text(
                        "Популярное сейчас",
                        color = MisucColors.Text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
                items(state.feed?.tracks.orEmpty().take(8), key = { it.id }) { track ->
                    val list = state.feed?.tracks.orEmpty()
                    TrackRow(
                        track = track,
                        liked = track.id in state.likedIds,
                        onPlay = { onPlay(list, list.indexOf(track).coerceAtLeast(0)) },
                        onLike = { onLike(track) },
                        onArtist = { onArtist(track.artistId) },
                        onMore = { onMore(track) },
                    )
                }
            }
        } else {
            LazyColumn {
                item { SectionTitle("Треки") }
                items(state.searchHits.tracks, key = { it.id }) { track ->
                    val list = state.searchHits.tracks
                    TrackRow(
                        track = track,
                        liked = track.id in state.likedIds,
                        onPlay = { onPlay(list, list.indexOf(track)) },
                        onLike = { onLike(track) },
                        onArtist = { onArtist(track.artistId) },
                        onMore = { onMore(track) },
                    )
                }
                item { SectionTitle("Артисты") }
                items(state.searchHits.artists, key = { it.id }) { artist ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onArtist(artist.id) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CoverArt(seed = artist.id, size = 52.dp, radius = 26.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(artist.name, color = MisucColors.Text, fontWeight = FontWeight.SemiBold)
                    }
                }
                item { SectionTitle("Альбомы") }
                items(state.searchHits.albums, key = { it.id }) { album ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAlbum(album.id) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CoverArt(seed = album.id, size = 52.dp, radius = 12.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(album.title, color = MisucColors.Text, fontWeight = FontWeight.SemiBold)
                            Text(album.artistName, color = MisucColors.Muted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

