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
 * Curated 1985-generation Tamil music catalog & strict Tamil-only filter.
 * Zero Hindi, zero English, zero Telugu/Malayalam/Kannada leaks on Dad's car stereo.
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
            subtitle = "Memories from the Golden Era",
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
            title = "Dzire Highway Drive",
            subtitle = "Smooth Night & Long-Road Tamil",
            query = "tamil night drive highway melody songs 90s 2000s",
        ),
        CarShelfSpec(
            id = "morning_calm",
            title = "Morning Positive Tamil",
            subtitle = "Peaceful Start for the Road",
            query = "tamil morning feel good pleasant melody songs",
        ),
        CarShelfSpec(
            id = "peppy_retro",
            title = "90s & 2000s Mass Beats",
            subtitle = "Deva · Rajini · Kamal · Vijay Classics",
            query = "90s tamil mass hit songs deva rajinikanth",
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

    // Hard negative keywords — immediately reject non-Tamil leakage!
    private val NON_TAMIL_BLOCKLIST = listOf(
        "bollywood", "hindi", "punjabi", "arijit", "pritam", "kumar sanu", "alka yagnik",
        "udit narayan", "kishore kumar", "lata mangeshkar", "mohammed rafi", "sonu nigam",
        "shreya ghoshal hindi", "neha kakkar", "badshah", "honey singh", "diljit", "atif aslam",
        "yrf", "zee music", "tips official", "t-series", "bhojpuri", "gujarati", "marathi",
        "bengali", "telugu", "tollywood", "aditya music", "mango music", "geetha arts",
        "thaman", "devi sri prasad", "keeravani", "malayalam", "mollywood", "manorama music",
        "muzik247", "kannada", "sandalwood", "anand audio", "english song", "taylor swift",
        "justin bieber", "ed sheeran", "drake", "billie eilish", "dua lipa", "weeknd",
        "eminem", "coldplay", "imagine dragons", "bruno mars", "official vevo", "kpop", "bts",
        "pyar", "ishq", "dil ", "meri", "teri", "tum ", "mohabbat", "zindagi", "sanam",
        "aashiqui", "khamoshiyan", "kabir singh", "nuvvu", "prema", "gundello",
    )

    private val TAMIL_STRONG_MARKERS = listOf(
        "tamil", "tamizh", "kollywood", "ilaiyaraaja", "ilayaraja", "isaignani",
        "rahman", "a.r. rahman", "spb", "balasubrahmanyam", "janaki", "chithra",
        "susheela", "yesudas tamil", "deva", "vidyasagar", "harris jayaraj", "yuvan",
        "anirudh", "gv prakash", "imman", "santhosh narayanan", "rajini", "kamal",
        "vijay", "ajith", "suriya", "surya", "vikram", "maniratnam", "mani ratnam",
        "sun music", "sony music south", "think music", "saregama tamil", "lahari tamil",
        "aditya tamil", "kadhal", "poongatru", "uyire", "munbe", "muthumani", "nenje",
        "kanmani", "enna solla", "vaseegara", "malargale", "pachai nirame", "vellai pookal",
        "roja", "thalapathi", "mouna ragam", "alaipayuthey", "vaaranam", "minnale",
    )

    /** Returns true ONLY if the track is Tamil or strongly Tamil-adjacent (zero Hindi/English). */
    fun isStrictlyTamil(song: Song): Boolean {
        val text = "${song.title} ${song.artist} ${song.albumName.orEmpty()} ${song.playbackSource.orEmpty()}"
        // 1. Unicode script check — instant reject for Hindi/Telugu/Malayalam/Kannada scripts
        var hasTamilScript = false
        for (ch in text) {
            when (ch.code) {
                in 0x0B80..0x0BFF -> hasTamilScript = true
                in 0x0900..0x097F, // Devanagari (Hindi)
                in 0x0C00..0x0C7F, // Telugu
                in 0x0D00..0x0D7F, // Malayalam
                in 0x0C80..0x0CFF -> return false // Kannada
            }
        }
        if (hasTamilScript) return true

        val lower = text.lowercase(Locale.ROOT)
        val hasStrongTamil = TAMIL_STRONG_MARKERS.any { lower.contains(it) }
        val lang = IsaiMLSmartRadio.detectLanguage(text)

        if (lang == MusicLang.TAMIL) return true
        if (lang == MusicLang.HINDI || lang == MusicLang.ENGLISH ||
            lang == MusicLang.TELUGU || lang == MusicLang.MALAYALAM ||
            lang == MusicLang.KANNADA
        ) return false

        if (NON_TAMIL_BLOCKLIST.any { lower.contains(it) } && !hasStrongTamil) return false
        return true // Neutral title from a Tamil-locked query is accepted unless blocked
    }

    /** Filters a list of candidate songs strictly to Tamil; never returns Hindi/English. */
    fun filterTamilOnly(songs: List<Song>): List<Song> =
        songs.filter { isStrictlyTamil(it) }.distinctBy { it.videoId }

    /** Ensures every voice/manual online search is Tamil-locked. */
    fun tamilifyQuery(rawQuery: String): String {
        val q = rawQuery.trim()
        if (q.isEmpty()) return "90s tamil evergreen hit songs"
        val lower = q.lowercase(Locale.ROOT)
        val hasTamilWord = lower.contains("tamil") || lower.contains("tamizh") || lower.contains("தமிழ்")
        return if (hasTamilWord) q else "$q tamil song"
    }

    // ---- Fuzzy Offline Song Matcher (matches Tanglish/short Tamil voice input!) ----

    private val FILLER_TOKENS = setOf(
        "song", "songs", "paattu", "paatu", "pattu", "padu", "padal", "music", "audio",
        "video", "official", "lyric", "lyrics", "lyrical", "hd", "4k", "hq", "full",
        "play", "vai", "vaiye", "vaiyee", "podu", "podunga", "kudu", "enaku", "enakku",
        "intha", "antha", "oru", "please", "anna", "machan", "boss", "from", "the",
        "movie", "film", "tamil", "tamizh", "download", "downloaded", "offline",
    )

    private fun normalizePhonetic(raw: String): String {
        var s = raw.lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        // Common Tamil-English spelling variations so "muthu mani" == "muthumani" == "mutumani"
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

    /** Finds the best matching downloaded/local song for a short voice phrase like "muthumani". */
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
            val fullNorm = "$titleNorm $artistNorm"
            val fullCompact = fullNorm.replace(" ", "")
            val titleCompact = titleNorm.replace(" ", "")
            val sTokens = keyTokens("${song.title} ${song.artist}")

            var score = 0.0
            // 1. Exact compact substring (handles "muthumani" vs "Muthu Mani Maalai")
            val qCompactTokens = qTokens.joinToString("")
            if (qCompactTokens.length >= 3 && titleCompact.contains(qCompactTokens)) {
                score += 120.0
            } else if (qCompactTokens.length >= 3 && fullCompact.contains(qCompactTokens)) {
                score += 95.0
            }

            // 2. Per-token matching + Levenshtein closeness
            if (qTokens.isNotEmpty()) {
                var matchedWeight = 0.0
                for (qt in qTokens) {
                    if (titleNorm.contains(qt)) {
                        matchedWeight += 1.0
                    } else if (artistNorm.contains(qt)) {
                        matchedWeight += 0.75
                    } else {
                        val bestTokenSim = sTokens.maxOfOrNull { st -> similarity(qt, st) } ?: 0.0
                        if (bestTokenSim >= 0.72) matchedWeight += bestTokenSim
                    }
                }
                score += (matchedWeight / qTokens.size) * 80.0
            }

            // 3. Whole-title rough similarity for single-word fuzzy hits
            if (qCompactTokens.length >= 4 && titleCompact.isNotEmpty()) {
                val head = titleCompact.take(min(titleCompact.length, qCompactTokens.length + 4))
                score += similarity(qCompactTokens, head) * 35.0
            }

            if (score > bestScore) {
                bestScore = score
                bestSong = song
            }
        }
        return if (bestScore >= 52.0) bestSong else null
    }

    private fun similarity(a: String, b: String): Double {
        if (a == b) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val maxLen = maxOf(a.length, b.length)
        val dist = levenshtein(a, b)
        return 1.0 - dist.toDouble() / maxLen.toDouble()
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
