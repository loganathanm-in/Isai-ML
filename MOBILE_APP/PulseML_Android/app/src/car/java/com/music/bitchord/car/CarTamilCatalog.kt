package com.music.bitchord.car

import com.music.bitchord.data.IsaiMLSmartRadio
import com.music.bitchord.data.MusicLang
import com.music.bitchord.data.model.Song
import java.util.Locale
import kotlin.math.min

data class CarShelfSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val query: String,
)

/**
 * Curated 1985-generation Tamil music & Devotional catalog.
 * Strictly TAMIL ONLY (zero Hindi, zero English, zero Malayalam/Kannada).
 * Telugu is allowed ONLY when explicitly requested by the driver.
 */
object CarTamilCatalog {

    val SHELVES: List<CarShelfSpec> = listOf(
        CarShelfSpec(
            id = "raaja_80s",
            title = "Ilaiyaraaja 80s Gold",
            subtitle = "Timeless Maestro Classics",
            query = "ilaiyaraaja 80s tamil super hit melody songs",
        ),
        CarShelfSpec(
            id = "evergreen_90s",
            title = "90s Tamil Evergreen",
            subtitle = "Golden Era Memories",
            query = "90s tamil evergreen melody hit songs",
        ),
        CarShelfSpec(
            id = "arr_classics",
            title = "A.R. Rahman Magic",
            subtitle = "Roja · Bombay · Alaipayuthey",
            query = "ar rahman 90s 2000s tamil hit songs",
        ),
        CarShelfSpec(
            id = "spb_janaki",
            title = "SPB · Janaki · Chithra",
            subtitle = "Unforgettable Duets",
            query = "spb s janaki ks chithra tamil classic melody songs",
        ),
        CarShelfSpec(
            id = "melody_2000s",
            title = "2000s Tamil Melody",
            subtitle = "Harris Jayaraj · Yuvan · Vidyasagar",
            query = "2000s tamil melody hit songs harris jayaraj yuvan vidyasagar",
        ),
        CarShelfSpec(
            id = "highway_drive",
            title = "Highway Night Drive",
            subtitle = "Smooth Long-Road Tamil",
            query = "tamil night drive highway melody songs 90s 2000s",
        ),
        CarShelfSpec(
            id = "morning_calm",
            title = "Morning Pleasant Tamil",
            subtitle = "Fresh Start for the Road",
            query = "tamil morning feel good pleasant melody songs",
        ),
        CarShelfSpec(
            id = "peppy_retro",
            title = "90s & 2000s Mass Hits",
            subtitle = "Deva · Rajini · Kamal · Vijay",
            query = "90s tamil mass hit songs deva rajinikanth",
        ),
    )

    val DEVOTIONAL_SHELVES: List<CarShelfSpec> = listOf(
        CarShelfSpec(
            id = "dev_murugan",
            title = "Murugan Songs",
            subtitle = "Kandha Sashti · Vel Maaral · T.M. Soundararajan",
            query = "lord murugan tamil devotional hit songs",
        ),
        CarShelfSpec(
            id = "dev_vinayagar",
            title = "Vinayagar Songs",
            subtitle = "Pillaiyar · Ganapathy Morning Blessings",
            query = "vinayagar ganapathy tamil devotional songs",
        ),
        CarShelfSpec(
            id = "dev_perumal",
            title = "Venkatesa Perumal",
            subtitle = "Suprabhatam · Govinda · Balaji Classics",
            query = "venkatesa perumal balaji tamil devotional songs",
        ),
        CarShelfSpec(
            id = "dev_amman",
            title = "Amman Songs",
            subtitle = "Mariamman · Sakthi · L.R. Eswari",
            query = "amman mariamman tamil devotional songs",
        ),
        CarShelfSpec(
            id = "dev_shiva_ayyappan",
            title = "Shiva & Ayyappan",
            subtitle = "Harivarasanam · Thiruvasagam · Peaceful Chants",
            query = "lord shiva ayyappan tamil devotional songs",
        ),
    )

    val QUICK_VOICE_CHIPS: List<String> = listOf(
        "Muthumani",
        "Ilaiyaraaja 80s",
        "90s Tamil Melody",
        "A.R. Rahman",
        "SPB Hits",
        "Vidyasagar",
        "Harris Jayaraj",
        "Deva Hits",
    )

    val DEVOTIONAL_QUICK_CHIPS: List<String> = listOf(
        "Murugan",
        "Vinayagar",
        "Venkatesa Perumal",
        "Amman",
        "Ayyappan",
        "Shiva",
        "Kandha Sashti",
        "L.R. Eswari",
    )

    private val NON_TAMIL_NON_TELUGU_BLOCK = listOf(
        "bollywood", "hindi", "punjabi", "arijit", "pritam", "kumar sanu", "alka yagnik",
        "udit narayan", "kishore kumar", "lata mangeshkar", "mohammed rafi", "sonu nigam",
        "neha kakkar", "badshah", "honey singh", "diljit", "atif aslam", "yrf", "zee music",
        "tips official", "t-series hindi", "bhojpuri", "gujarati", "marathi", "bengali",
        "malayalam", "mollywood", "manorama music", "muzik247", "kannada", "sandalwood",
        "anand audio", "english song", "taylor swift", "justin bieber", "ed sheeran",
        "drake", "billie eilish", "dua lipa", "weeknd", "eminem", "coldplay",
        "imagine dragons", "bruno mars", "official vevo", "kpop", "bts", "pyar",
        "ishq", "dil ", "meri", "teri", "tum ", "mohabbat", "zindagi", "sanam",
        "aashiqui", "khamoshiyan", "kabir singh", "tu hi", "raanjhana", "english",
    )

    private val TELUGU_ONLY_BLOCK = listOf(
        "telugu", "tollywood", "aditya music", "mango music", "geetha arts",
        "thaman", "devi sri prasad", "keeravani", "nuvvu", "gundello", "prema",
    )

    private val TAMIL_STRONG_MARKERS = listOf(
        "tamil", "tamizh", "kollywood", "ilaiyaraaja", "ilayaraja", "isaignani",
        "rahman", "a.r. rahman", "spb", "balasubrahmanyam", "janaki", "chithra",
        "susheela", "deva", "vidyasagar", "harris jayaraj", "yuvan", "anirudh",
        "gv prakash", "imman", "santhosh narayanan", "rajini", "kamal", "vijay",
        "ajith", "suriya", "vikram", "mani ratnam", "sun music", "sony music south",
        "think music", "saregama tamil", "lahari tamil", "murugan", "vinayagar",
        "perumal", "amman", "mariamman", "ayyappan", "thiruvasagam", "kandha sashti",
        "muthumani", "kanmani", "vaseegara", "munbe", "malargale", "roja", "thalapathi",
        "alaipayuthey", "minnale", "vaaranam", "l.r. eswari", "tms", "soundararajan",
    )

    fun isExplicitlyTelugu(rawText: String): Boolean {
        val lower = rawText.lowercase(Locale.ROOT)
        if (rawText.any { it.code in 0x0C00..0x0C7F }) return true
        return Regex("\\b(telugu|tollywood|తెలుగు)\\b").containsMatchIn(lower)
    }

    /**
     * Strictly allows TAMIL only (default), OR TELUGU only when [allowTelugu] is true
     * AND the user explicitly asked for Telugu. Hindi, English, Malayalam, Kannada
     * are ALWAYS rejected!
     */
    fun isAllowedLanguage(song: Song, allowTelugu: Boolean): Boolean {
        val text = "${song.title} ${song.artist} ${song.albumName.orEmpty()} ${song.playbackSource.orEmpty()}"
        var hasTamil = false
        var hasTelugu = false
        for (ch in text) {
            when (ch.code) {
                in 0x0B80..0x0BFF -> hasTamil = true
                in 0x0C00..0x0C7F -> hasTelugu = true
                in 0x0900..0x097F, // Hindi / Devanagari -> ALWAYS BLOCK
                in 0x0D00..0x0D7F, // Malayalam -> ALWAYS BLOCK
                in 0x0C80..0x0CFF -> return false // Kannada -> ALWAYS BLOCK
            }
        }
        if (hasTamil) return true
        if (hasTelugu) return allowTelugu

        val lower = text.lowercase(Locale.ROOT)
        val hasStrongTamil = TAMIL_STRONG_MARKERS.any { lower.contains(it) }
        val lang = IsaiMLSmartRadio.detectLanguage(text)

        return when (lang) {
            MusicLang.TAMIL -> true
            MusicLang.TELUGU -> allowTelugu
            MusicLang.HINDI, MusicLang.ENGLISH, MusicLang.MALAYALAM, MusicLang.KANNADA -> false
            MusicLang.UNKNOWN -> {
                if (NON_TAMIL_NON_TELUGU_BLOCK.any { lower.contains(it) } && !hasStrongTamil) return false
                if (!allowTelugu && TELUGU_ONLY_BLOCK.any { lower.contains(it) } && !hasStrongTamil) return false
                true
            }
        }
    }

    fun filterTamilOnly(songs: List<Song>): List<Song> =
        songs.filter { isAllowedLanguage(it, allowTelugu = false) }.distinctBy { it.videoId }

    fun filterAllowed(songs: List<Song>, allowTelugu: Boolean): List<Song> =
        songs.filter { isAllowedLanguage(it, allowTelugu = allowTelugu) }.distinctBy { it.videoId }

    fun localizeQuery(rawQuery: String, allowTelugu: Boolean): String {
        val q = rawQuery.trim()
        if (q.isEmpty()) return "90s tamil evergreen hit songs"
        val lower = q.lowercase(Locale.ROOT)
        if (allowTelugu && isExplicitlyTelugu(q)) return q
        val hasTamil = lower.contains("tamil") || lower.contains("tamizh") || lower.contains("தமிழ்")
        return if (hasTamil) q else "$q tamil song"
    }

    // ---- Fuzzy Offline Song Matcher ----

    private val FILLER_TOKENS = setOf(
        "song", "songs", "paattu", "paatu", "pattu", "padu", "padal", "music", "audio",
        "video", "official", "lyric", "lyrics", "lyrical", "hd", "4k", "hq", "full",
        "play", "vai", "vaiye", "vaiyee", "podu", "podunga", "kudu", "enaku", "enakku",
        "intha", "antha", "oru", "please", "anna", "machan", "boss", "from", "the",
        "movie", "film", "tamil", "tamizh", "download", "downloaded", "offline", "telugu",
    )

    private fun normalizePhonetic(raw: String): String {
        var s = raw.lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        s = s.replace("oo", "u")
            .replace("ee", "i")
            .replace("aa", "a")
            .replace("th", "t")
            .replace("dh", "d")
            .replace("zh", "l")
            .replace("ph", "f")
            .replace("sh", "s")
        return s
    }

    private fun keyTokens(raw: String): List<String> =
        normalizePhonetic(raw)
            .split(" ")
            .map { it.trim() }
            .filter { it.length >= 2 && it !in FILLER_TOKENS }

    fun findBestOfflineMatch(query: String, library: List<Song>): Song? {
        if (library.isEmpty()) return null
        val qNorm = normalizePhonetic(query).replace(" ", "")
        val qTokens = keyTokens(query)
        if (qNorm.length < 2 && qTokens.isEmpty()) return null

        var bestSong: Song? = null
        var bestScore = 0.0

        for (song in library) {
            val titleNorm = normalizePhonetic(song.title)
            val artistNorm = normalizePhonetic(song.artist)
            val fullCompact = "$titleNorm $artistNorm".replace(" ", "")
            val titleCompact = titleNorm.replace(" ", "")
            val sTokens = keyTokens("${song.title} ${song.artist}")

            var score = 0.0
            val qCompactTokens = qTokens.joinToString("")
            if (qCompactTokens.length >= 3 && titleCompact.contains(qCompactTokens)) {
                score += 120.0
            } else if (qCompactTokens.length >= 3 && fullCompact.contains(qCompactTokens)) {
                score += 95.0
            }
            if (qTokens.isNotEmpty()) {
                var matchedWeight = 0.0
                for (qt in qTokens) {
                    if (titleNorm.contains(qt)) {
                        matchedWeight += 1.0
                    } else if (artistNorm.contains(qt)) {
                        matchedWeight += 0.75
                    } else {
                        val bestSim = sTokens.maxOfOrNull { st -> similarity(qt, st) } ?: 0.0
                        if (bestSim >= 0.72) matchedWeight += bestSim
                    }
                }
                score += (matchedWeight / qTokens.size) * 80.0
            }
            if (qCompactTokens.length >= 4 && titleCompact.isNotEmpty()) {
                val head = titleCompact.take(min(titleCompact.length, qCompactTokens.length + 4))
                score += similarity(qCompactTokens, head) * 35.0
            }
            if (score > bestScore) {
                bestScore = score
                bestSong = song
            }
        }
        return if (bestScore >= 50.0) bestSong else null
    }

    private fun similarity(a: String, b: String): Double {
        if (a == b) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val maxLen = maxOf(a.length, b.length)
        return 1.0 - levenshtein(a, b).toDouble() / maxLen.toDouble()
    }

    private fun levenshtein(a: String, b: String): Int {
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in a.indices) {
            curr[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                curr[j + 1] = minOf(curr[j] + 1, prev[j + 1] + 1, prev[j] + cost)
            }
            curr.copyInto(prev)
        }
        return prev[b.length]
    }
}
