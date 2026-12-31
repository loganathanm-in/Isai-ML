package com.music.bitchord.car

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persistent preferences for Isai ML Car Edition (myTVS Smart Track AP-92).
 * Built for hands-free Tamil 1985-era driving with offline/online auto-routing.
 */
object CarPreferences {
    private const val PREFS = "isaiml_car_prefs"
    private const val KEY_WAKE_PHRASE = "wake_phrase"
    private const val KEY_ALWAYS_LISTEN = "always_listen"
    private const val KEY_TTS_REPLY = "tts_reply"
    private const val KEY_AUTO_OFFLINE = "auto_offline_downloads"
    private const val KEY_DUCK_FOR_VOICE = "duck_for_voice"
    private const val KEY_LEFT_STRIP_PAD = "left_strip_pad_dp"

    const val DEFAULT_WAKE_PHRASE = "hello ml"

    private var initialized = false

    private val _wakePhrase = MutableStateFlow(DEFAULT_WAKE_PHRASE)
    val wakePhrase: StateFlow<String> = _wakePhrase.asStateFlow()

    private val _alwaysListen = MutableStateFlow(true)
    val alwaysListen: StateFlow<Boolean> = _alwaysListen.asStateFlow()

    private val _ttsReply = MutableStateFlow(true)
    val ttsReply: StateFlow<Boolean> = _ttsReply.asStateFlow()

    private val _autoOfflineDownloads = MutableStateFlow(true)
    val autoOfflineDownloads: StateFlow<Boolean> = _autoOfflineDownloads.asStateFlow()

    private val _duckForVoice = MutableStateFlow(true)
    val duckForVoice: StateFlow<Boolean> = _duckForVoice.asStateFlow()

    private val _leftStripPadDp = MutableStateFlow(20)
    val leftStripPadDp: StateFlow<Int> = _leftStripPadDp.asStateFlow()

    fun init(context: Context) {
        if (initialized) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _wakePhrase.value = prefs.getString(KEY_WAKE_PHRASE, DEFAULT_WAKE_PHRASE)
            ?.trim()?.ifBlank { DEFAULT_WAKE_PHRASE } ?: DEFAULT_WAKE_PHRASE
        _alwaysListen.value = prefs.getBoolean(KEY_ALWAYS_LISTEN, true)
        _ttsReply.value = prefs.getBoolean(KEY_TTS_REPLY, true)
        _autoOfflineDownloads.value = prefs.getBoolean(KEY_AUTO_OFFLINE, true)
        _duckForVoice.value = prefs.getBoolean(KEY_DUCK_FOR_VOICE, true)
        _leftStripPadDp.value = prefs.getInt(KEY_LEFT_STRIP_PAD, 20).coerceIn(0, 48)
        initialized = true
    }

    fun setWakePhrase(context: Context, value: String) {
        val clean = value.trim().lowercase().ifBlank { DEFAULT_WAKE_PHRASE }
        _wakePhrase.value = clean
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_WAKE_PHRASE, clean).apply()
    }

    fun setAlwaysListen(context: Context, enabled: Boolean) {
        _alwaysListen.value = enabled
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ALWAYS_LISTEN, enabled).apply()
    }

    fun setTtsReply(context: Context, enabled: Boolean) {
        _ttsReply.value = enabled
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_TTS_REPLY, enabled).apply()
    }

    fun setAutoOfflineDownloads(context: Context, enabled: Boolean) {
        _autoOfflineDownloads.value = enabled
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTO_OFFLINE, enabled).apply()
    }

    fun setDuckForVoice(context: Context, enabled: Boolean) {
        _duckForVoice.value = enabled
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DUCK_FOR_VOICE, enabled).apply()
    }

    fun setLeftStripPadDp(context: Context, dp: Int) {
        val clamped = dp.coerceIn(0, 48)
        _leftStripPadDp.value = clamped
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY_LEFT_STRIP_PAD, clamped).apply()
    }
}
