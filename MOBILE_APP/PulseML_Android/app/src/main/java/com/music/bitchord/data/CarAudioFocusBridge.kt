package com.music.bitchord.data

/**
 * Lightweight coordination bridge between HelloMLVoiceService (car flavor)
 * and PlaybackService so standby speech recognition never pauses music while
 * Google Maps turn-by-turn directions still duck music cleanly to 18%.
 */
object CarAudioFocusBridge {
    @Volatile
    var voiceStandbyActive: Boolean = false

    @Volatile
    var voiceAwakeCommand: Boolean = false

    @Volatile
    var lastVoiceStartMs: Long = 0L

    @Volatile
    var manualVideoActive: Boolean = false
}
