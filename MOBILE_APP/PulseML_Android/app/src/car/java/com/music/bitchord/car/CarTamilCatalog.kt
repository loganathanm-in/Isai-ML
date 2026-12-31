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

    val VIDEO_SHELVES: List<CarShelfSpec> = listOf(
        CarShelfSpec("vid_80s", "80s Ilaiyaraaja Video Hits", "Classic Visual Nostalgia", "ilaiyaraaja 80s tamil video songs hd"),
        CarShelfSpec("vid_90s", "90s Evergreen Videos", "Mani Ratnam · Rahman · Deva", "90s tamil hit video songs hd"),
        CarShelfSpec("vid_2000s", "2000s Melody Videos", "Harris · Yuvan · Vidyasagar", "2000s tamil melody video songs hd"),
        CarShelfSpec("vid_dev", "Tamil Devotional Videos", "Murugan · Amman · Perumal", "murugan amman tamil devotional video songs"),
    )

    /** Endless rotating strictly-Tamil Video shelves (scroll 100+ times smoothly!). */
    val ENDLESS_VIDEO_POOL: List<CarShelfSpec> = listOf(
        CarShelfSpec("ev_arr", "A.R. Rahman Classic Videos", "Timeless HD Visuals", "ar rahman tamil hit video songs hd"),
        CarShelfSpec("ev_harris", "Harris Jayaraj HD Videos", "2000s Highway Gold", "harris jayaraj tamil melody video songs hd"),
        CarShelfSpec("ev_yuvan", "Yuvan Soul Video Hits", "Unforgettable Scenes", "yuvan shankar raja tamil video songs hd"),
        CarShelfSpec("ev_deva", "Deva 90s Video Songs", "Retro Beats & Folk", "deva 90s tamil video songs hd"),
        CarShelfSpec("ev_vidyasagar", "Vidyasagar Melody Videos", "Feel-Good Classics", "vidyasagar tamil melody video songs hd"),
        CarShelfSpec("ev_spb", "SPB Golden Video Hits", "Evergreen Maestro", "spb tamil classic video songs hd"),
        CarShelfSpec("ev_rajini", "Rajinikanth Retro Videos", "80s & 90s Superstar", "rajinikanth 80s 90s tamil video songs hd"),
        CarShelfSpec("ev_kamal", "Kamal Haasan HD Videos", "Art & Cinema Gold", "kamal haasan 80s 90s tamil video songs hd"),
        CarShelfSpec("ev_vijay", "Vijay Classic Videos", "90s & 2000s Melodies", "vijay 90s 2000s tamil melody video songs"),
        CarShelfSpec("ev_ajith", "Ajith Evergreen Videos", "Smooth Classics", "ajith tamil melody video songs hd"),
        CarShelfSpec("ev_suriya", "Suriya & Vikram Videos", "2000s Visual Favorites", "suriya vikram tamil video songs hd"),
        CarShelfSpec("ev_murugan", "Murugan Devotional Videos", "Temple Classics HD", "lord murugan tamil devotional video songs"),
        CarShelfSpec("ev_amman", "Amman & Mariamman Videos", "Sacred Melodies", "amman mariamman tamil devotional video songs"),
        CarShelfSpec("ev_maniratnam", "Mani Ratnam Visual Magic", "Roja · Bombay · Alaipayuthey", "mani ratnam tamil classic video songs hd"),
        CarShelfSpec("ev_rain", "Rainy Tamil Video Melodies", "Smooth Drive Visuals", "tamil rain melody video songs hd"),
        CarShelfSpec("ev_duets", "80s & 90s Duet Videos", "Janaki · Chithra · SPB", "80s 90s tamil duet melody video songs hd"),
    )

    /** Endless rotating Tamil Devotional shelves (strictly devotional, zero clutter!). */
    val ENDLESS_DEVOTIONAL_POOL: List<CarShelfSpec> = listOf(
        CarShelfSpec("ed_kandha", "Kandha Sashti Kavacham", "Sacred Protection", "kandha sashti kavacham murugan tamil devotional"),
        CarShelfSpec("ed_thiruppugazh", "Thiruppugazh Hits", "Arunagirinathar Hymns", "thiruppugazh tamil murugan devotional songs"),
        CarShelfSpec("ed_suprabhatam", "Morning Suprabhatam", "Peaceful Dawn Chants", "venkateswara suprabhatam tamil devotional songs"),
        CarShelfSpec("ed_tms", "T.M. Soundararajan Bhakti", "Golden Murugan Classics", "tm soundararajan tamil devotional murugan songs"),
        CarShelfSpec("ed_eswari", "L.R. Eswari Amman Gold", "Classic Mariamman Hits", "lr eswari amman tamil devotional songs"),
        CarShelfSpec("ed_veeramani", "Veeramani Ayyappan", "Sabarimala Favorites", "veeramani dasan ayyappan tamil devotional songs"),
        CarShelfSpec("ed_vinayagar_m", "Pillaiyar Morning Blessings", "Vinayagar Classics", "pillaiyar vinayagar tamil devotional classic songs"),
        CarShelfSpec("ed_abirami", "Abirami Anthathi", "Divine Shakti Chants", "abirami anthathi tamil devotional songs"),
        CarShelfSpec("ed_thiruvasagam", "Thiruvasagam Classics", "Shiva Devotional", "thiruvasagam shiva tamil devotional songs"),
        CarShelfSpec("ed_perumal_g", "Govinda & Tirupati Hits", "Perumal Classics", "tirupati perumal tamil devotional songs"),
        CarShelfSpec("ed_vel", "Vel Maaral & Kavadi", "Vibrant Murugan Chants", "vel maaral kavadi sindhu murugan tamil songs"),
        CarShelfSpec("ed_meena", "Meenakshi & Karpagam", "Temple Morning Melodies", "madurai meenakshi karpagam amman tamil songs"),
    )

    /** Endless rotating strictly-Tamil shelves so Home can scroll 100+ times seamlessly! */
    val ENDLESS_HOME_POOL: List<CarShelfSpec> = listOf(
        CarShelfSpec("end_raaja_duets", "Ilaiyaraaja Night Duets", "Warm 80s Melodies", "ilaiyaraaja tamil night duet melody songs"),
        CarShelfSpec("end_spb_solo", "SPB Golden Solos", "Evergreen Voice", "spb solo hit tamil songs 80s 90s"),
        CarShelfSpec("end_janaki", "S. Janaki Classics", "Pure Emotion", "s janaki tamil evergreen melody songs"),
        CarShelfSpec("end_chithra", "K.S. Chithra Hits", "Nightingale of South", "ks chithra tamil melody hit songs"),
        CarShelfSpec("end_maniratnam", "Mani Ratnam Cinema", "Roja · Thalapathi · Mouna Ragam", "mani ratnam tamil classic hit songs"),
        CarShelfSpec("end_deva", "Deva 90s Super Hits", "Timeless Folk & Melody", "deva 90s tamil hit songs"),
        CarShelfSpec("end_vidyasagar", "Vidyasagar Magic", "Feel-Good Classics", "vidyasagar tamil melody hit songs"),
        CarShelfSpec("end_harris", "Harris Jayaraj Breeze", "2000s Highway Gold", "harris jayaraj tamil melody hit songs"),
        CarShelfSpec("end_yuvan", "Yuvan Soul Hits", "Late Night Favorites", "yuvan shankar raja tamil melody songs"),
        CarShelfSpec("end_rajini", "Rajinikanth Evergreen", "Mass & Style Classics", "rajinikanth 80s 90s tamil hit songs"),
        CarShelfSpec("end_kamal", "Kamal Haasan Gold", "Art & Melody", "kamal haasan 80s 90s tamil hit songs"),
        CarShelfSpec("end_mohan", "Mic Mohan 80s Hits", "Silver Jubilee Hits", "mohan 80s tamil super hit songs"),
        CarShelfSpec("end_arr_2000", "A.R. Rahman 2000s", "Timeless Soundtracks", "ar rahman 2000s tamil hit songs"),
        CarShelfSpec("end_rainy", "Rainy Evening Tamil", "Cozy Drive Classics", "tamil rain melody songs 90s 2000s"),
        CarShelfSpec("end_msv", "M.S. Viswanathan Legends", "Golden Era Foundations", "ms viswanathan tamil evergreen songs"),
        CarShelfSpec("end_vijay_2000", "Vijay 90s & 2000s Melodies", "Classic Hits", "vijay 90s 2000s tamil melody hit songs"),
        CarShelfSpec("end_ajith_2000", "Ajith Evergreen Hits", "Smooth Classics", "ajith 90s 2000s tamil melody songs"),
        CarShelfSpec("end_suriya", "Suriya & Vikram Classics", "2000s Favorites", "suriya vikram tamil melody hit songs"),
        CarShelfSpec("end_sad_gold", "Soulful Sad Melodies", "Deep 80s & 90s", "ilaiyaraaja tamil sad melody classic songs"),
        CarShelfSpec("end_folk", "Tamil Village Folk Gold", "Rooted & Joyful", "tamil village folk classic hit songs ilaiyaraaja"),
        CarShelfSpec("end_jesudas", "K.J. Yesudas Classics", "Serene Voices", "kj yesudas tamil evergreen melody songs"),
        CarShelfSpec("end_arr_love", "Rahman Romantic Gold", "Long Drive Duets", "ar rahman romantic tamil duet songs"),
        CarShelfSpec("end_sa_rajkumar", "S.A. Rajkumar Hits", "Sweet 90s Melodies", "sa rajkumar tamil hit melody songs"),
        CarShelfSpec("end_bharadwaj", "Bharadwaj Classics", "Unforgettable 2000s", "bharadwaj tamil melody hit songs"),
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
