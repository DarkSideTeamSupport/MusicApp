package com.misuc.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.data.model.ExternalCandidate
import com.misuc.app.data.model.Playlist
import com.misuc.app.data.model.Track
import com.misuc.app.ui.CatalogState
import com.misuc.app.ui.components.CoverArt
import com.misuc.app.ui.components.MisucChip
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
    onExternalSearch: () -> Unit = {},
    onExternalDownload: (ExternalCandidate) -> Unit = {},
    onSearchGenre: (String?) -> Unit = {},
    onPlayPlaylist: (Playlist) -> Unit = {},
) {
    val popular = remember(state.feed) { state.feed?.tracks.orEmpty().take(8) }
    val genres = remember(state.feed) { state.feed?.genres.orEmpty() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MisucColors.Ink),
    ) {
        MisucField(
            value = state.searchQuery,
            onValueChange = onQuery,
            placeholder = "Трек, артист, альбом…",
            leading = { Icon(Icons.Filled.Search, contentDescription = null, tint = MisucColors.Muted) },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 8.dp),
        ) {
            item(key = "genre-all") {
                MisucChip(
                    text = "Все",
                    selected = state.searchGenreId == null,
                    onClick = { onSearchGenre(null) },
                )
            }
            items(genres, key = { it.id }) { genre ->
                MisucChip(
                    text = genre.name,
                    selected = state.searchGenreId == genre.id,
                    onClick = { onSearchGenre(genre.id) },
                )
            }
        }
        if (state.searchQuery.trim().length < 2) {
            LazyColumn {
                item { SectionTitle("Популярное сейчас") }
                items(popular, key = { it.id }) { track ->
                    TrackRow(
                        track = track,
                        liked = track.id in state.likedIds,
                        onPlay = { onPlay(popular, popular.indexOf(track).coerceAtLeast(0)) },
                        onLike = { onLike(track) },
                        onArtist = { onArtist(track.artistId) },
                        onMore = { onMore(track) },
                    )
                }
                item { ExternalBlock(state, onExternalSearch, onExternalDownload) }
                if (state.playlists.isNotEmpty()) {
                    item { SectionTitle("Плейлисты") }
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(state.playlists, key = { it.id }) { playlist ->
                                Column(
                                    modifier = Modifier
                                        .width(132.dp)
                                        .clickable { onPlayPlaylist(playlist) },
                                ) {
                                    CoverArt(seed = playlist.id, size = 132.dp, radius = 18.dp)
                                    Text(
                                        playlist.title,
                                        color = MisucColors.Text,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        modifier = Modifier.padding(top = 8.dp),
                                    )
                                    Text(
                                        "${playlist.trackCount} треков",
                                        color = MisucColors.Muted,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val hits = state.searchHits
            val nothingFound = hits.tracks.isEmpty() && hits.artists.isEmpty() && hits.albums.isEmpty()
            LazyColumn {
                if (state.searchBusy) {
                    item {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MisucColors.Gold,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Ищем…", color = MisucColors.Muted, fontSize = 13.sp)
                        }
                    }
                }
                if (nothingFound && !state.searchBusy) {
                    item {
                        Text(
                            "В каталоге ничего не найдено",
                            color = MisucColors.Muted,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                } else if (!nothingFound) {
                    item { SectionTitle("Треки") }
                    items(hits.tracks, key = { it.id }) { track ->
                        val list = hits.tracks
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
                    items(hits.artists, key = { it.id }) { artist ->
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
                    items(hits.albums, key = { it.id }) { album ->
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
                item { ExternalBlock(state, onExternalSearch, onExternalDownload) }
            }
        }
    }
}

@Composable
private fun ExternalBlock(
    state: CatalogState,
    onExternalSearch: () -> Unit,
    onExternalDownload: (ExternalCandidate) -> Unit,
) {
    val downloadingIds = state.externalDownloadingIds
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        if (state.externalBusy) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MisucColors.Teal,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(10.dp))
                Text("Ищем в интернете…", color = MisucColors.Muted, fontSize = 13.sp)
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MisucColors.Card)
                    .clickable(onClick = onExternalSearch)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Public, contentDescription = null, tint = MisucColors.Teal)
                Spacer(Modifier.width(10.dp))
                Text("Найти в интернете", color = MisucColors.Text, fontWeight = FontWeight.SemiBold)
            }
        }
        state.externalMessage?.let { message ->
            Spacer(Modifier.height(10.dp))
            Text(message, color = MisucColors.Muted, fontSize = 13.sp)
        }
        state.externalCandidates.forEach { candidate ->
            val isDownloading = candidate.remoteId in downloadingIds
            val done = candidate.remoteId in state.externalDownloadedIds
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isDownloading && !done) { onExternalDownload(candidate) }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(seed = candidate.remoteId, size = 52.dp, radius = 12.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(candidate.title, color = MisucColors.Text, fontWeight = FontWeight.SemiBold)
                    Text(
                        candidate.artist + " · " + candidate.providerLabel,
                        color = MisucColors.Muted,
                        fontSize = 13.sp,
                    )
                }
                when {
                    isDownloading -> Text("Скачивается…", color = MisucColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    done -> Text("Добавлено", color = MisucColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    else -> Text("Скачать", color = MisucColors.Teal, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
