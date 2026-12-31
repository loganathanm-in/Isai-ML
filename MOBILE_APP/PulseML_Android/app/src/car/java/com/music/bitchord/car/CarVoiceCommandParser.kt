package com.music.bitchord.car

import java.util.Locale

sealed interface CarVoiceCommand {
    data class PlaySong(val query: String, val rawHeard: String) : CarVoiceCommand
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
    data object OpenMaps : CarVoiceCommand
    data object WakeOnly : CarVoiceCommand
}

/**
 * Understands natural Tamil, Tanglish, North-Chennai colloquial & English
 * driving commands spoken after the customizable wake word (default "Hello ML").
 */
object CarVoiceCommandParser {

    /**
     * Built-in phonetic mishearings of "Hello ML" by Android SpeechRecognizer
     * in noisy car cabins (Indian English & Tamil accents).
     */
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
        "ஹலோ எம்எல்",
        "ஹலோ எம் எல்",
        "ஹலோ இசை",
        "ஹலோ இசை எம்எல்",
        "ஹே எம்எல்",
    )

    private fun buildWakePhrases(customWake: String): List<String> {
        val custom = customWake.trim().lowercase(Locale.ROOT)
        return buildList {
            if (custom.isNotEmpty()) add(custom)
            // Always also keep compact version without spaces (e.g. "helloml")
            val compact = custom.replace(" ", "")
            if (compact.length >= 4 && compact != custom) add(compact)
            // If user left default, allow phonetic aliases so driving recognition feels effortless!
            if (custom.isEmpty() || custom == CarPreferences.DEFAULT_WAKE_PHRASE || custom == "hello isai") {
                addAll(DEFAULT_WAKE_ALIASES)
            }
        }.distinct().sortedByDescending { it.length }
    }

    /**
     * Returns null if [rawText] does NOT contain the wake phrase.
     * Otherwise returns the remainder command string after the wake phrase
     * (empty string if Dad just said "Hello ML" to wake the mic).
     */
    fun stripWakePhrase(rawText: String, customWake: String): String? {
        val lower = rawText.lowercase(Locale.ROOT)
            .replace(Regex("[.,!?]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        for (phrase in buildWakePhrases(customWake)) {
            val idx = lower.indexOf(phrase)
            if (idx >= 0) {
                return lower.substring(idx + phrase.length).trim()
            }
        }
        return null
    }

    /** Parses a spoken command (after wake phrase is stripped) into a concrete Car action. */
    fun parseCommand(rawCommand: String): CarVoiceCommand {
        val clean = rawCommand.lowercase(Locale.ROOT)
            .replace(Regex("[.,!?]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (clean.isEmpty()) return CarVoiceCommand.WakeOnly

        // 1. Explicit numeric volume (e.g. "volume 40", "sound 60 percent")
        val volNum = Regex("(?:volume|sound|satham|சவுண்ட்|வால்யூம்)\\s*(?:to|la|ku)?\\s*(\\d{1,3})")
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

        // 3. Volume Down (Tamil + Tanglish + North-Chennai colloquial + English)
        if (hasAny(
                clean,
                "volume down", "volume low", "volume kammi", "kammi pannu", "kammi vai", "kami pannu",
                "kami vai", "kami", "kammi", "sound kammi", "sound kami", "sound down", "sound low",
                "sound korai", "korai", "kora", "kurai", "kammia", "satham kammi", "satham korai",
                "quiet", "softer", "lower", "decrease", "reduce volume", "கம்மி", "குறை", "குறைக்கவும்",
            )
        ) {
            return CarVoiceCommand.VolumeDown(if (clean.contains("konjam") || clean.contains("கொஞ்சம்")) 12 else 20)
        }

        // 4. Volume Up (Tamil + Tanglish + North-Chennai colloquial + English)
        if (hasAny(
                clean,
                "volume up", "volume high", "volume athigam", "volume adhigam", "athigam", "adhigam",
                "athika", "adhika", "jasti", "jasthi", "jaasti", "sound up", "sound high", "sound ethu",
                "sound yetthu", "ethu", "yethu", "satham jasthi", "satham athigam", "louder", "loud",
                "increase", "boost volume", "high pannu", "அதிகம்", "அதிகப்படு", "ஏத்து", "ஜாஸ்தி",
            )
        ) {
            return CarVoiceCommand.VolumeUp(if (clean.contains("konjam") || clean.contains("கொஞ்சம்")) 12 else 20)
        }

        // 5. Download current track for offline trips
        if (hasAny(
                clean,
                "download", "save song", "save pannu", "save this", "offline save", "டவுன்லோட்", "சேவ் பண்ணு",
            ) && !hasAny(clean, "open download", "my download", "show download")
        ) {
            return CarVoiceCommand.DownloadCurrent
        }

        // 6. Open Downloads / Offline library
        if (hasAny(
                clean,
                "open download", "my download", "show download", "offline song", "downloaded song",
                "டவுன்லோட்ஸ்", "ஆஃப்லைன் பாட்டு",
            )
        ) {
            return CarVoiceCommand.OpenDownloads
        }

        // 7. Launch Google Maps
        if (hasAny(
                clean,
                "open map", "google map", "show map", "launch map", "vazhi", "direction",
                "மேப்", "கூகுள் மேப்", "வழி காட்டு",
            )
        ) {
            return CarVoiceCommand.OpenMaps
        }

        // 8. Next Track
        if (hasAny(
                clean,
                "next", "skip", "adutha", "aduthu", "vera paattu", "vera paatu", "vera pattu",
                "vera song", "change song", "song change", "maathu", "mathu", "another song",
                "அடுத்த", "வேற பாட்டு", "மாத்து",
            )
        ) {
            return CarVoiceCommand.Next
        }

        // 9. Previous Track
        if (hasAny(
                clean,
                "previous", "prev", "munnadi", "pinnadi", "palaya paattu", "old one",
                "last song", "go back", "thirumba", "முன்னாடி", "பழைய பாட்டு",
            )
        ) {
            return CarVoiceCommand.Previous
        }

        // 10. Pause / Stop
        if (hasAny(clean, "pause", "stop", "niruthu", "wait", "off pannu", "நிறுத்து", "பாஸ்", "ஆஃப்")) {
            return CarVoiceCommand.Pause
        }

        // 11. Resume (only when it's a bare resume phrase without a song name!)
        val strippedForResume = clean.replace(
            Regex("\\b(song|songs|music|paattu|paatu|pattu|panu|pannu|please|on|again)\\b"),
            "",
        ).replace(Regex("\\s+"), " ").trim()
        if (strippedForResume in setOf("play", "resume", "continue", "start", "thodaru", "ok play", "ப்ளே", "தொடரு", "")) {
            return if (strippedForResume.isEmpty()) CarVoiceCommand.WakeOnly else CarVoiceCommand.Resume
        }

        // 12. Song request! Strip conversational Tamil/Tanglish/North-Chennai filler words
        val query = cleanQueryForSong(rawCommand)
        return if (query.length >= 2) {
            CarVoiceCommand.PlaySong(query = query, rawHeard = rawCommand.trim())
        } else {
            CarVoiceCommand.WakeOnly
        }
    }

    fun cleanQueryForSong(raw: String): String {
        val filler = Regex(
            "(?i)\\b(play|put|vai|vaiye|vaiyee|vaiya|podu|podunga|podungalen|poda|kudu|kudunga|" +
                "enaku|enakku|yenaku|intha|antha|oru|konjam|machan|machi|boss|anna|sir|please|" +
                "kekanum|ketkanum|venum|the|from|song|songs|music|track|paattu|paatu|pattu|" +
                "padu|padal|nanba|thala|bro|hey|ok|yeah|uh|um|want|listen|to|can|you)\\b",
        )
        return raw
            .replace(filler, " ")
            .replace(Regex("(பாட்டு|பாடல்|வை|போடு|எனக்கு|இந்த|அந்த|ஒரு|கொஞ்சம்|வேணும்|கேட்கணும்|ப்ளே)"), " ")
            .replace(Regex("[.,!?]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun hasAny(text: String, vararg phrases: String): Boolean =
        phrases.any { text.contains(it) }
}
