package com.misuc.app.data.demo

import com.misuc.app.data.model.Album
import com.misuc.app.data.model.Artist
import com.misuc.app.data.model.Genre
import com.misuc.app.data.model.HomeFeed
import com.misuc.app.data.model.SearchHits
import com.misuc.app.data.model.Track

object DemoCatalog {
    val artists = listOf(
        Artist("a1", "Nord Lane", "Ночной электро-поп с холодным вокалом."),
        Artist("a2", "Mira Sol", "Тёплые синты и мягкий грув."),
        Artist("a3", "Kite Room", "Инди с плотным басом."),
        Artist("a4", "Vela", "Медленные треки для позднего вечера."),
    )

    val albums = listOf(
        Album("al1", "Polar Draft", "a1", "Nord Lane"),
        Album("al2", "Soft Current", "a2", "Mira Sol"),
        Album("al3", "Open Window", "a3", "Kite Room"),
        Album("al4", "Late Gold", "a4", "Vela"),
    )

    val tracks = listOf(
        Track("t1", "Северный свет", "a1", "Nord Lane", "al1", 214, 128, 2400),
        Track("t2", "Тихий ток", "a1", "Nord Lane", "al1", 198, 96, 1800),
        Track("t3", "Линия горизонта", "a2", "Mira Sol", "al2", 241, 210, 4100),
        Track("t4", "Мята", "a2", "Mira Sol", "al2", 187, 77, 980),
        Track("t5", "Комната ветра", "a3", "Kite Room", "al3", 226, 154, 2700),
        Track("t6", "После полуночи", "a4", "Vela", "al4", 255, 188, 3300),
        Track("t7", "Стеклянный город", "a3", "Kite Room", "al3", 203, 64, 860),
        Track("t8", "Золотая пыль", "a4", "Vela", "al4", 232, 141, 1900),
    )

    val genres = listOf(
        Genre("g1", "Электро", "electro"),
        Genre("g2", "Инди", "indie"),
        Genre("g3", "Поп", "pop"),
        Genre("g4", "Вечер", "evening"),
        Genre("g5", "Бодрое", "energy"),
    )

    fun home() = HomeFeed(tracks, artists, albums, genres, fromDemo = true)

    fun search(query: String): SearchHits {
        val q = query.trim().lowercase()
        if (q.length < 2) return SearchHits()
        return SearchHits(
            tracks = tracks.filter { it.title.lowercase().contains(q) || it.artistName.lowercase().contains(q) },
            artists = artists.filter { it.name.lowercase().contains(q) },
            albums = albums.filter { it.title.lowercase().contains(q) || it.artistName.lowercase().contains(q) },
        )
    }

    fun artist(id: String) = artists.firstOrNull { it.id == id }

    fun album(id: String) = albums.firstOrNull { it.id == id }

    fun tracksByArtist(id: String) = tracks.filter { it.artistId == id }

    fun tracksByAlbum(id: String) = tracks.filter { it.albumId == id }

    fun streamUrl(trackId: String): String {
        val index = (tracks.indexOfFirst { it.id == trackId }.takeIf { it >= 0 } ?: 0) % 8 + 1
        return "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-$index.mp3"
    }
}
