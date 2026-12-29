package com.music.bitchord.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Tracks each listener's real musical taste (top artists, eras, languages) locally
 * so Home / Discover / Radio automatically surface more of what they love
 * (e.g., 90s Tamil / Ilaiyaraaja / English / Anirudh) as they play and search!
 */
object IsaiMLTaste {
    private const val PREFS = "isaiml_taste"
    private val json = Json { ignoreUnknownKeys = true }

    fun recordPlay(context: Context, title: String, artist: String) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val artists = readMap(p.getString("artists", null)).toMutableMap()
        val cleanArtist = artist.split(",", "&", "•", "·").firstOrNull()?.trim().orEmpty()
        if (cleanArtist.length >= 2) {
            artists[cleanArtist] = (artists[cleanArtist] ?: 0) + 1
        }
        val total = p.getInt("total_plays", 0) + 1
        p.edit()
            .putString("artists", json.encodeToString(artists))
            .putInt("total_plays", total)
            .apply()
        detectTag(context, "$title $artist")
    }

    fun recordSearch(context: Context, query: String) {
        val q = query.trim()
        if (q.length < 2) return
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val searches = readMap(p.getString("searches", null)).toMutableMap()
        searches[q] = (searches[q] ?: 0) + 1
        p.edit().putString("searches", json.encodeToString(searches)).apply()
        detectTag(context, q)
    }

    private fun detectTag(context: Context, text: String) {
        val lower = text.lowercase()
        val tags = listOf("tamil", "english", "hindi", "telugu", "malayalam", "90s", "80s", "ilaiyaraaja", "ar rahman", "anirudh", "melody", "phonk", "lofi")
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val saved = readMap(p.getString("tags", null)).toMutableMap()
        tags.forEach { t ->
            if (lower.contains(t)) saved[t] = (saved[t] ?: 0) + 1
        }
        p.edit().putString("tags", json.encodeToString(saved)).apply()
    }

    fun topArtists(context: Context, limit: Int = 5): List<Pair<String, Int>> {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return readMap(p.getString("artists", null)).entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key to it.value }
    }

    fun topMoodQuery(context: Context): String? {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val topArtist = topArtists(context, 1).firstOrNull()?.first
        val topTag = readMap(p.getString("tags", null)).entries.maxByOrNull { it.value }?.key
        return when {
            topArtist != null && topTag != null -> "$topArtist $topTag hits"
            topArtist != null -> "$topArtist songs"
            topTag != null -> "$topTag hit songs"
            else -> null
        }
    }

    fun totalPlays(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("total_plays", 0)

    private fun readMap(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<String, Int>>(raw) }.getOrDefault(emptyMap())
    }
}
