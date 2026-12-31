package com.music.bitchord.car

import java.util.Locale

sealed interface CarVoiceCommand {
    data class PlaySong(val query: String, val rawHeard: String, val allowTelugu: Boolean = false) : CarVoiceCommand
    data class VolumeDown(val stepPercent: Int = 18) : CarVoiceCommand
    data class VolumeUp(val stepPercent: Int = 18) : CarVoiceCommand
    data class VolumeSet(val percent: Int) : CarVoiceCommand
    data object Mute : CarVoiceCommand
    data object Unmute : CarVoiceCommand
    data object Next : CarVoiceCommand
    data object Previous : CarVoiceCommand
    data object Pause : CarVoiceCommand
    data object Resume : CarVoiceCommand
    data object DownloadCurrent : CarVoiceCommand
    data object OpenDownloads : CarVoiceCommand
    data object OpenDevotional : CarVoiceCommand
    data object OpenMaps : CarVoiceCommand
    data object OpenVideo : CarVoiceCommand
    data object CloseVideo : CarVoiceCommand
    data object WakeOnly : CarVoiceCommand
}

/**
 * Understands natural Tamil, Tanglish, North-Chennai colloquial & English
 * driving commands spoken after "Hello ML", bare "Hello", or a custom wake word.
 */
object CarVoiceCommandParser {

    private val DEFAULT_WAKE_ALIASES = listOf(
        "hello ml",
        "hello m l",
        "hello email",
        "hello amul",
        "hello emil",
        "hello iml",
        "hello isai",
        "hello isaiml",
        "hello isai ml",
        "hey ml",
        "hey m l",
        "hey isai",
        "halo ml",
        "halo isai",
        "hallo ml",
        "hi ml",
        "hi isai",
        "alexa",
        "hey alexa",
        "lm car",
        "hello lm",
        "ஹலோ எம்எல்",
        "ஹலோ எம் எல்",
        "ஹலோ இசை",
        "ஹலோ இசை எம்எல்",
        "ஹே எம்எல்",
    )

    private val BARE_HELLO_ALIASES = listOf(
        "hello",
        "halo",
        "hallo",
        "ஹலோ",
    )

    private fun buildWakePhrases(customWake: String, allowBareHello: Boolean): List<String> {
        val custom = customWake.trim().lowercase(Locale.ROOT)
        return buildList {
            if (custom.isNotEmpty()) add(custom)
            val compact = custom.replace(" ", "")
            if (compact.length >= 4 && compact != custom) add(compact)
            addAll(DEFAULT_WAKE_ALIASES)
            if (allowBareHello) addAll(BARE_HELLO_ALIASES)
        }.distinct().sortedByDescending { it.length }
    }

    /**
     * Returns null if [rawText] does NOT contain the wake phrase.
     * Otherwise returns the remainder command string after the wake phrase
     * (empty string if user just said "Hello ML" or "Hello" to open the mic).
     */
    fun stripWakePhrase(
        rawText: String,
        customWake: String,
        allowBareHello: Boolean = true,
    ): String? {
        val lower = rawText.lowercase(Locale.ROOT)
            .replace(Regex("[.,!?]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (lower.isEmpty()) return null
        for (phrase in buildWakePhrases(customWake, allowBareHello)) {
            val isBareHello = phrase in BARE_HELLO_ALIASES
            if (isBareHello) {
                // Match bare "hello" ONLY at the start of the utterance (avoids random mid-sentence noise)
                val regex = Regex("^${Regex.escape(phrase)}(?:\\s+|$)")
                val m = regex.find(lower)
                if (m != null) {
                    return lower.substring(m.range.last + 1).trim()
                }
            } else {
                val idx = lower.indexOf(phrase)
                if (idx >= 0) {
                    return lower.substring(idx + phrase.length).trim()
                }
            }
        }
        return null
    }

    fun parseCommand(rawCommand: String, allowTeluguOnRequest: Boolean = true): CarVoiceCommand {
        val clean = rawCommand.lowercase(Locale.ROOT)
            .replace(Regex("[.,!?]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (clean.isEmpty()) return CarVoiceCommand.WakeOnly

        // 1. Explicit numeric volume ("volume 40", "sound 60 percent")
        val volNum = Regex("(?:volume|sound|satham|சவுண்ட்|வால்யூம்)\\s*(?:to|la|ku|set)?\\s*(\\d{1,3})")
            .find(clean)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (volNum != null) {
            return CarVoiceCommand.VolumeSet(volNum.coerceIn(0, 100))
        }

        // 2. Mute / Unmute
        if (hasAny(clean, "unmute", "sound on", "volume on", "satham on")) {
            return CarVoiceCommand.Unmute
        }
        if (hasAny(clean, "mute", "sound off", "volume off", "silent", "சத்தம் நிறுத்து", "மியூட்")) {
            return CarVoiceCommand.Mute
        }

        // 3. Volume Down (Tamil + Tanglish + North-Chennai + English)
        if (hasAny(
                clean,
                "reduce the volume", "reduce volume", "lower the volume", "lower volume",
                "turn down", "volume down", "volume low", "volume kammi", "kammi pannu",
                "kammi panu", "kammi vai", "kami pannu", "kami panu", "kami vai",
                "kami", "kammi", "sound kammi", "sound kami", "sound down", "sound low",
                "sound korai", "korai", "kora", "kurai", "kammia", "satham kammi",
                "satham korai", "quiet", "softer", "decrease", "கம்மி", "குறை", "குறைக்கவும்",
            )
        ) {
            return CarVoiceCommand.VolumeDown(if (clean.contains("konjam") || clean.contains("கொஞ்சம்")) 12 else 20)
        }

        // 4. Volume Up (Tamil + Tanglish + North-Chennai + English)
        if (hasAny(
                clean,
                "increase the volume", "increase volume", "raise the volume", "turn up",
                "volume up", "volume high", "volume athigam", "volume adhigam", "athigam",
                "adhigam", "athika", "adhika", "jasti", "jasthi", "jaasti", "sound up",
                "sound high", "sound ethu", "sound yetthu", "ethu", "yethu", "satham jasthi",
                "satham athigam", "louder", "loud", "boost volume", "high pannu", "அதிகம்",
                "அதிகப்படு", "ஏத்து", "ஜாஸ்தி",
            )
        ) {
            return CarVoiceCommand.VolumeUp(if (clean.contains("konjam") || clean.contains("கொஞ்சம்")) 12 else 20)
        }

        // 5. Video mode open / close
        if (hasAny(clean, "close video", "audio mode", "exit video", "stop video", "back to audio", "வீடியோ க்ளோஸ்", "ஆடியோ மோடு")) {
            return CarVoiceCommand.CloseVideo
        }
        if (hasAny(clean, "play video", "video mode", "open video", "full screen video", "fullscreen video", "video song", "வீடியோ சாங்", "வீடியோ போடு")) {
            return CarVoiceCommand.OpenVideo
        }

        // 6. Download current track
        if (hasAny(clean, "download", "save song", "save pannu", "save this", "offline save", "டவுன்லோட்", "சேவ் பண்ணு") &&
            !hasAny(clean, "open download", "my download", "show download")
        ) {
            return CarVoiceCommand.DownloadCurrent
        }

        // 7. Open Downloads / Devotional / Maps
        if (hasAny(clean, "open download", "my download", "show download", "offline song", "downloaded song", "டவுன்லோட்ஸ்", "ஆஃப்லைன் பாட்டு")) {
            return CarVoiceCommand.OpenDownloads
        }
        if (hasAny(clean, "open map", "google map", "show map", "launch map", "vazhi", "direction", "மேப்", "கூகுள் மேப்", "வழி காட்டு")) {
            return CarVoiceCommand.OpenMaps
        }
        val bareDevotional = hasAny(clean, "devotional", "saami paattu", "saami song", "sami song", "god song", "bhakti", "பக்தி", "சாமி பாட்டு")
        val hasGodName = hasAny(clean, "murugan", "vinayagar", "pillaiyar", "ganapathy", "perumal", "venkatesa", "balaji", "amman", "mariamman", "ayyappan", "shiva", "sivan", "kandha sashti", "முருகன்", "விநாயகர்", "பெருமாள்", "அம்மன்", "ஐயப்பன்", "சிவன்")
        if (bareDevotional && !hasGodName) {
            return CarVoiceCommand.OpenDevotional
        }

        // 8. Next Track (all North-Chennai & Tamil variants!)
        if (hasAny(
                clean,
                "next song play", "next song vai", "next paattu vai", "next pattu vai",
                "next paatu vai", "next song", "next paattu", "next pattu", "next track",
                "next video", "adutha paattu", "adutha pattu", "adutha song", "adutha",
                "aduthu", "vera paattu", "vera paatu", "vera pattu", "vera song",
                "change song", "song change", "maathu", "mathu", "another song", "skip",
                "next", "அடுத்த", "வேற பாட்டு", "மாத்து",
            )
        ) {
            return CarVoiceCommand.Next
        }

        // 9. Previous Track
        if (hasAny(clean, "previous", "prev", "munnadi", "pinnadi", "palaya paattu", "old one", "last song", "go back", "thirumba", "முன்னாடி", "பழைய பாட்டு")) {
            return CarVoiceCommand.Previous
        }

        // 10. Pause / Stop
        if (hasAny(clean, "pause", "stop", "niruthu", "wait", "off pannu", "நிறுத்து", "பாஸ்", "ஆஃப்")) {
            return CarVoiceCommand.Pause
        }

        // 11. Bare Resume
        val strippedForResume = clean.replace(
            Regex("\\b(song|songs|music|paattu|paatu|pattu|panu|pannu|please|on|again)\\b"),
            "",
        ).replace(Regex("\\s+"), " ").trim()
        if (strippedForResume in setOf("play", "resume", "continue", "start", "thodaru", "ok play", "ப்ளே", "தொடரு", "")) {
            return if (strippedForResume.isEmpty()) CarVoiceCommand.WakeOnly else CarVoiceCommand.Resume
        }

        // 12. Song request! Check if driver explicitly requested Telugu
        val requestedTelugu = allowTeluguOnRequest && CarTamilCatalog.isExplicitlyTelugu(rawCommand)
        val query = cleanQueryForSong(rawCommand)
        return if (query.length >= 2) {
            CarVoiceCommand.PlaySong(query = query, rawHeard = rawCommand.trim(), allowTelugu = requestedTelugu)
        } else {
            CarVoiceCommand.WakeOnly
        }
    }

    fun cleanQueryForSong(raw: String): String {
        val filler = Regex(
            "(?i)\\b(play|put|vai|vaiye|vaiyee|vaiya|podu|podunga|podungalen|poda|kudu|kudunga|" +
                "enaku|enakku|yenaku|intha|antha|oru|konjam|machan|machi|boss|anna|sir|please|" +
                "kekanum|ketkanum|venum|the|from|song|songs|music|track|paattu|paatu|pattu|" +
                "padu|padal|nanba|thala|bro|hey|ok|yeah|uh|um|want|listen|to|can|you|pannu|panu|la)\\b",
        )
        return raw
            .replace(filler, " ")
            .replace(Regex("(பாட்டு|பாடல்|வை|போடு|எனக்கு|இந்த|அந்த|ஒரு|கொஞ்சம்|வேணும்|கேட்கணும்|ப்ளே|பண்ணு)"), " ")
            .replace(Regex("[.,!?]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun hasAny(text: String, vararg phrases: String): Boolean =
        phrases.any { text.contains(it) }
}
