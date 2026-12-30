package com.misuc.app.data.wave

import com.misuc.app.data.model.Track
import com.misuc.app.data.model.WaveSettings

object WaveTrackFilter {
    private val instrumentalMarkers = listOf(
        "instrumental", "karaoke", "minus", "минус", "без слов", "без вокала", "no vocal", "piano",
    )
    private val calmMarkers = listOf("тих", "спокой", "медлен", "ноч", "сон", "chill", "slow", "calm")
    private val sadMarkers = listOf("груст", "печал", "слез", "боль", "sad", "lonely")
    private val energyMarkers = listOf("энерг", "огон", "бит", "club", "dance", "party", "run")
    private val cheerMarkers = listOf("весел", "солнц", "улыб", "happy", "summer", "love")

    fun apply(
        tracks: List<Track>,
        likedIds: Set<String>,
        settings: WaveSettings,
    ): List<Track> {
        if (!settings.active) return tracks
        val popularCut = popularCutoff(tracks)
        return tracks.filter { track -> matches(track, likedIds, settings, popularCut) }
            .let { filtered ->
                when (settings.character) {
                    "popular" -> filtered.sortedByDescending { it.playsCount }
                    else -> filtered
                }
            }
    }

    private fun matches(
        track: Track,
        likedIds: Set<String>,
        settings: WaveSettings,
        popularCut: Int,
    ): Boolean {
        val text = "${track.title} ${track.artistName}".lowercase()
        val language = detectLanguage(text)
        val instrumental = instrumentalMarkers.any { it in text }
        when (settings.character) {
            "favorite" -> if (track.id !in likedIds) return false
            "unknown" -> if (track.id in likedIds) return false
            "popular" -> if (track.playsCount < popularCut) return false
        }
        when (settings.language) {
            "ru" -> if (language != "ru") return false
            "foreign" -> if (language != "foreign") return false
            "instrumental" -> if (!instrumental) return false
        }
        val mood = detectMood(track, text)
        if (settings.mood != null && mood != settings.mood) return false
        when (settings.occupation) {
            "waking" -> if (mood != "calm" && mood != "cheerful") return false
            "road" -> if (mood != "energetic" && mood != "cheerful") return false
            "work" -> if (!instrumental && mood != "calm") return false
        }
        return true
    }

    private fun detectLanguage(text: String): String {
        val cyr = text.count { it in 'а'..'я' || it in 'А'..'Я' || it == 'ё' || it == 'Ё' }
        val lat = text.count { it in 'a'..'z' || it in 'A'..'Z' }
        val letters = cyr + lat
        if (letters == 0) return "unknown"
        return if (cyr.toFloat() / letters >= 0.35f) "ru" else "foreign"
    }

    private fun detectMood(track: Track, text: String): String {
        return when {
            calmMarkers.any { it in text } || track.durationSec >= 240 -> "calm"
            sadMarkers.any { it in text } -> "sad"
            energyMarkers.any { it in text } || track.durationSec in 1..180 -> "energetic"
            cheerMarkers.any { it in text } -> "cheerful"
            track.durationSec >= 220 -> "calm"
            else -> "cheerful"
        }
    }

    private fun popularCutoff(tracks: List<Track>): Int {
        if (tracks.isEmpty()) return 0
        val ordered = tracks.map { it.playsCount }.sorted()
        val index = ((ordered.size - 1) * 0.7).toInt().coerceIn(0, ordered.lastIndex)
        return ordered[index]
    }
}
