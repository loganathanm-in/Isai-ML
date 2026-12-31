package com.music.bitchord.data

import com.music.bitchord.BuildConfig
import com.music.bitchord.data.CarAudioFocusBridge
import com.music.bitchord.data.model.Song
import java.util.Locale

enum class MusicLang(val label: String) {
    TAMIL("Tamil"),
    TELUGU("Telugu"),
    HINDI("Hindi"),
    MALAYALAM("Malayalam"),
    KANNADA("Kannada"),
    ENGLISH("English"),
    UNKNOWN("Mixed"),
}

/**
 * Strict language & era smart radio/search engine for Isai ML.
 * Ensures playing or searching Tamil stays Tamil (and 90s stays 90s,
 * Telugu stays Telugu, Hindi stays Hindi, etc.), while providing endless
 * YouTube-style continuation queries for Home and Search.
 */
object IsaiMLSmartRadio {

    private val TAMIL_KW = setOf(
        "tamil", "kollywood", "tamizh", "ilaiyaraaja", "ilayaraja", "isaignani",
        "anirudh", "yuvan", "u1", "harris jayaraj", "gv prakash", "g.v. prakash",
        "santhosh narayanan", "sana", "vidyasagar", "deva", "d. imman", "imman",
        "hiphop tamizha", "sai abhyankkar", "leon james", "sean roldan", "vijay",
        "ajith", "rajini", "rajinikanth", "kamal", "surya", "suriya", "dhanush",
        "sivakarthikeyan", "simbu", "str", "maniratnam", "mani ratnam", "spb",
        "s. p. balasubrahmanyam", "s. janaki", "janaki", "p. susheela", "susheela",
        "k.s. chithra", "chithra", "karthik", "haricharan", "pradeep kumar",
        "shweta mohan", "chinmayi", "jonita", "vijay antony", "thala", "thalapathy",
        "kuthu", "melody tamil", "gaana", "kadhal", "nee", "naan", "ennai", "unna",
        "uyire", "poongatru", "munbe", "vazhkai", "vaaranam", "alaipayuthey",
        "mouna ragam", "thalapathi", "roja", "bombay", "kathakali", "chennai",
        "sun music", "sony music south", "think music", "saregama tamil",
    )

    private val TELUGU_KW = setOf(
        "telugu", "tollywood", "thaman", "s.s. thaman", "dsp", "devi sri prasad",
        "keeravani", "m.m. keeravani", "mani sharma", "mickey j meyer", "hesham",
        "anup rubens", "koti", "prabhas", "mahesh babu", "allu arjun", "ntr",
        "ram charan", "pawan kalyan", "chiranjeevi", "nani", "vijay deverakonda",
        "hyderabad", "aditya music", "t-series telugu", "lahari telugu", "mango music",
        "geetha arts", "prema", "gundello", "manasu", "nenunnanu", "butta bomma",
        "oo antava", "naatu naatu", "intha", "nuvvu",
    )

    private val HINDI_KW = setOf(
        "hindi", "bollywood", "arijit", "arijit singh", "pritam", "shreya ghoshal",
        "sonu nigam", "kumar sanu", "alka yagnik", "udit narayan", "kishore kumar",
        "lata mangeshkar", "mohammed rafi", "kk", "atif aslam", "vishal dadlani",
        "shekhar", "shankar ehsaan loy", "amit trivedi", "mithoon", "sachin jigar",
        "tanishk", "badshah", "honey singh", "diljit", "punjabi", "t-series",
        "yrf", "zee music", "tips", "pyar", "ishq", "dil", "teri", "meri", "tum",
        "hum", "mohabbat", "zindagi", "sanam", "aashiqui", "kabir singh", "tu hi",
        "raanjhana", "khamoshiyan",
    )

    private val MALAYALAM_KW = setOf(
        "malayalam", "mollywood", "sushin shyam", "jakes bejoy", "shaan rahman",
        "gopi sundar", "alphons", "rex vijayan", "vineeth sreenivasan", "k.j. yesudas",
        "yesudas", "m.g. sreekumar", "sujatha", "mohanlal", "mammootty", "dulquer",
        "fahadh", "prithviraj", "kerala", "manorama music", "muzik247", "mazhavil",
    )

    private val KANNADA_KW = setOf(
        "kannada", "sandalwood", "arjun janya", "hamsalekha", "ravi basrur",
        "charan raj", "b. ajaneesh", "ajaneesh loknath", "puneeth", "yash", "kgf",
        "kantara", "sudeep", "darshan", "bengaluru", "anand audio", "lahari kannada",
    )

    private val ENGLISH_KW = setOf(
        "english", "taylor swift", "the weeknd", "weeknd", "drake", "ed sheeran",
        "billie eilish", "dua lipa", "bruno mars", "coldplay", "imagine dragons",
        "justin bieber", "ariana grande", "post malone", "eminem", "travis scott",
        "kendrick", "lana del rey", "sabrina carpenter", "olivia rodrigo", "pop",
        "hip hop", "r&b", "rock", "edm", "vevo", "official music video",
    )

    private val ERA_REGEX = mapOf(
        "80s" to Regex("\\b(80s|198\\d|eighties)\\b"),
        "90s" to Regex("\\b(90s|199\\d|nineties)\\b"),
        "2000s" to Regex("\\b(2000s|2k|200\\d|early 2000)\\b"),
        "2010s" to Regex("\\b(2010s|201\\d)\\b"),
        "latest" to Regex("\\b(2024|2025|2026|latest|new|trending)\\b"),
    )

    fun detectLanguage(text: String): MusicLang {
        if (text.isBlank()) return MusicLang.UNKNOWN
        // 1. Unicode script detection (100% reliable!)
        var ta = 0; var te = 0; var hi = 0; var ml = 0; var kn = 0
        for (ch in text) {
            when (ch.code) {
                in 0x0B80..0x0BFF -> ta++
                in 0x0C00..0x0C7F -> te++
                in 0x0900..0x097F -> hi++
                in 0x0D00..0x0D7F -> ml++
                in 0x0C80..0x0CFF -> kn++
            }
        }
        val scriptScores = listOf(
            MusicLang.TAMIL to ta,
            MusicLang.TELUGU to te,
            MusicLang.HINDI to hi,
            MusicLang.MALAYALAM to ml,
            MusicLang.KANNADA to kn,
        )
        val topScript = scriptScores.maxByOrNull { it.second }
        if (topScript != null && topScript.second >= 2) return topScript.first

        // 2. Romanized / artist / keyword scoring
        val lower = text.lowercase(Locale.ROOT)
        fun score(words: Set<String>): Int {
            var s = 0
            for (w in words) {
                if (w.length <= 3) {
                    if (Regex("\\b${Regex.escape(w)}\\b").containsMatchIn(lower)) s += 2
                } else if (lower.contains(w)) {
                    s += if (w.contains(" ")) 4 else 2
                }
            }
            return s
        }
        val scores = listOf(
            MusicLang.TAMIL to score(TAMIL_KW),
            MusicLang.TELUGU to score(TELUGU_KW),
            MusicLang.HINDI to score(HINDI_KW),
            MusicLang.MALAYALAM to score(MALAYALAM_KW),
            MusicLang.KANNADA to score(KANNADA_KW),
            MusicLang.ENGLISH to score(ENGLISH_KW),
        ).sortedByDescending { it.second }

        val best = scores.first()
        return if (best.second >= 2) best.first else MusicLang.UNKNOWN
    }

    fun detectLanguage(song: Song): MusicLang =
        detectLanguage("${song.title} ${song.artist} ${song.albumName.orEmpty()} ${song.playbackSource.orEmpty()}")

    fun detectEra(text: String): String? {
        val lower = text.lowercase(Locale.ROOT)
        return ERA_REGEX.entries.firstOrNull { it.value.containsMatchIn(lower) }?.key
    }

    /**
     * Filters radio candidates strictly to [targetLang] when known.
     * Drops mismatched languages (e.g. Hindi/English inside a Tamil session!).
     */
    fun filterAndRank(
        seedSong: Song,
        candidates: List<Song>,
    ): List<Song> {
        val seedText = "${seedSong.title} ${seedSong.artist} ${seedSong.albumName.orEmpty()} ${seedSong.playbackSource.orEmpty()}"
        val detected = detectLanguage(seedText)
        val targetLang = when {
            detected == MusicLang.TAMIL -> MusicLang.TAMIL
            detected == MusicLang.TELUGU && BuildConfig.IS_CAR_EDITION -> MusicLang.TELUGU
            BuildConfig.IS_CAR_EDITION -> MusicLang.TAMIL // Car Edition: strictly Tamil (or explicit Telugu) — zero Hindi/English!
            else -> detected
        }
        val targetEra = detectEra(seedText)
        if (targetLang == MusicLang.UNKNOWN) return candidates

        val matched = mutableListOf<Song>()
        val neutral = mutableListOf<Song>()
        for (song in candidates) {
            val lang = detectLanguage(song)
            when (lang) {
                targetLang -> matched += song
                MusicLang.UNKNOWN -> neutral += song
                else -> Unit // Strictly exclude other languages!
            }
        }

        // Prefer era-matching songs first when era is known
        val rankedMatched = if (targetEra != null) {
            matched.sortedByDescending { c ->
                val era = detectEra("${c.title} ${c.artist} ${c.albumName.orEmpty()}")
                if (era == targetEra) 1 else 0
            }
        } else {
            matched
        }
        return if (rankedMatched.size >= 4) rankedMatched else (rankedMatched + neutral)
    }

    /** Builds language- & era-pure fallback queries when radio needs more tracks. */
    fun fallbackRadioQueries(seedSong: Song): List<String> {
        val text = "${seedSong.title} ${seedSong.artist} ${seedSong.albumName.orEmpty()} ${seedSong.playbackSource.orEmpty()}"
        val detected = detectLanguage(text)
        val lang = when {
            detected == MusicLang.TAMIL -> MusicLang.TAMIL
            detected == MusicLang.TELUGU && BuildConfig.IS_CAR_EDITION -> MusicLang.TELUGU
            BuildConfig.IS_CAR_EDITION -> MusicLang.TAMIL
            else -> detected
        }
        val era = detectEra(text)
        val primaryArtist = seedSong.artist.split(",", "&", "·", "•").firstOrNull()?.trim().orEmpty()
        val langName = if (lang != MusicLang.UNKNOWN) lang.label else ""
        return buildList {
            if (primaryArtist.length >= 3 && langName.isNotBlank()) {
                add("$primaryArtist $langName hit songs")
            }
            if (langName.isNotBlank() && era != null) {
                add("$era $langName hit songs")
                add("$era $langName melody classics")
            }
            if (langName.isNotBlank()) {
                add("$langName super hit songs")
                add("$langName melody songs")
                add("best $langName songs")
            } else if (primaryArtist.length >= 3) {
                add("$primaryArtist top songs")
            }
        }.distinct()
    }

    /** Endless YouTube-style search query expansions for pagination. */
    fun expandSearchQuery(baseQuery: String, pageIndex: Int): String? {
        val clean = baseQuery.trim()
        if (clean.isEmpty()) return null
        val lang = detectLanguage(clean)
        val variants = if (lang != MusicLang.UNKNOWN) {
            listOf(
                "$clean latest hits",
                "$clean melody classics",
                "$clean evergreen hits",
                "90s ${lang.label} hit songs",
                "80s ${lang.label} classics",
                "2000s ${lang.label} hits",
                "${lang.label} love songs",
                "${lang.label} trending songs",
                "${lang.label} kuthu dance hits",
                "${lang.label} acoustic unplugged",
                "${lang.label} night drive chill",
                "${lang.label} best albums",
            )
        } else {
            listOf(
                "$clean hits",
                "$clean best songs",
                "$clean top tracks",
                "$clean acoustic",
                "$clean live",
                "$clean chill mix",
            )
        }
        return variants.getOrNull(pageIndex % variants.size)
    }

    /** Endless personalized Home feed shelves rotating across language, era & mood. */
    fun homeShelfQueries(topMood: String?, lang: MusicLang): List<String> {
        val activeLang = if (lang != MusicLang.UNKNOWN) lang.label else "Tamil"
        return buildList {
            if (!topMood.isNullOrBlank()) add(topMood)
            add("$activeLang Latest Hits")
            add("90s $activeLang Classics")
            add("$activeLang Melody Vibes")
            add("2000s $activeLang Nostalgia")
            add("$activeLang Night Drive")
            add("80s $activeLang Gold")
            add("$activeLang Party Energy")
            add("$activeLang Acoustic Unplugged")
            add("$activeLang Romance Essentials")
            add("$activeLang Workout Beats")
            add("$activeLang Chill Lofi")
            add("$activeLang Evergreen Legends")
        }.distinct()
    }
}
