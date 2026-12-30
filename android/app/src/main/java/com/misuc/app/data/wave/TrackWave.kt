package com.misuc.app.data.wave

import com.misuc.app.data.model.Track
import kotlin.math.abs

object TrackWave {
    fun build(seed: Track, catalog: List<Track>, limit: Int = 30): List<Track> {
        val similar = catalog
            .filter { it.id != seed.id }
            .sortedWith(compareByDescending<Track> { score(seed, it) }.thenByDescending { it.playsCount })
            .take((limit - 1).coerceAtLeast(0))
        return listOf(seed) + similar
    }

    private fun score(seed: Track, other: Track): Int {
        var value = 0
        if (seed.artistId.isNotBlank() && seed.artistId == other.artistId) value += 40
        if (!seed.albumId.isNullOrBlank() && seed.albumId == other.albumId) value += 24
        if (language(seed) == language(other)) value += 10
        if (mood(seed) == mood(other)) value += 8
        val durationGap = abs(seed.durationSec - other.durationSec)
        value += (16 - durationGap / 15).coerceAtLeast(0)
        return value
    }

    private fun language(track: Track): String {
        val text = "${track.title} ${track.artistName}"
        val cyr = text.count { it in 'а'..'я' || it in 'А'..'Я' || it == 'ё' || it == 'Ё' }
        val lat = text.count { it in 'a'..'z' || it in 'A'..'Z' }
        val letters = cyr + lat
        if (letters == 0) return "unknown"
        return if (cyr.toFloat() / letters >= 0.35f) "ru" else "foreign"
    }

    private fun mood(track: Track): String {
        val text = "${track.title} ${track.artistName}".lowercase()
        return when {
            listOf("тих", "спокой", "ноч", "chill", "slow", "calm").any { it in text } || track.durationSec >= 240 -> "calm"
            listOf("груст", "печал", "sad").any { it in text } -> "sad"
            listOf("энерг", "бит", "dance", "party", "run").any { it in text } || track.durationSec in 1..180 -> "energetic"
            else -> "cheerful"
        }
    }
}
