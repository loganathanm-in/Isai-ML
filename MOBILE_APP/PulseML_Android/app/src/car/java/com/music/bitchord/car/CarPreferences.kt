package com.music.bitchord.car

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persistent preferences for ML Royal Home · Isai ML Car Edition (myTVS AP-92).
 */
object CarPreferences {
    private const val PREFS = "isaiml_car_prefs"
    private const val KEY_WAKE_PHRASE = "wake_phrase"
    private const val KEY_ALLOW_BARE_HELLO = "allow_bare_hello"
    private const val KEY_ALWAYS_LISTEN = "always_listen"
    private const val KEY_TTS_REPLY = "tts_reply"
    private const val KEY_AUTO_OFFLINE = "auto_offline_downloads"
    private const val KEY_DUCK_FOR_VOICE = "duck_for_voice"
    private const val KEY_ALLOW_TELUGU = "allow_telugu_on_request"
    private const val KEY_LEFT_STRIP_PAD = "left_strip_pad_dp"
    private const val KEY_BOTTOM_BAR_CLEARANCE = "bottom_bar_clearance_dp"
    private const val KEY_NIGHT_DIMMER = "night_dimmer_alpha"
    private const val KEY_EQ_PRESET = "car_eq_preset"
    private const val KEY_THEME_STYLE = "car_theme_style"
    private const val KEY_APP_ICON = "car_app_icon_color"

    const val DEFAULT_WAKE_PHRASE = "hello ml"

    val ICON_ALIASES = mapOf(
        "red" to "com.music.bitchord.CarIconRed",
        "black" to "com.music.bitchord.CarIconBlack",
        "white" to "com.music.bitchord.CarIconWhite",
        "purple" to "com.music.bitchord.CarIconPurple",
        "blue" to "com.music.bitchord.CarIconBlue",
        "gold" to "com.music.bitchord.CarIconGold",
    )

    private var initialized = false

    private val _wakePhrase = MutableStateFlow(DEFAULT_WAKE_PHRASE)
    val wakePhrase: StateFlow<String> = _wakePhrase.asStateFlow()

    private val _allowBareHello = MutableStateFlow(true)
    val allowBareHello: StateFlow<Boolean> = _allowBareHello.asStateFlow()

    private val _alwaysListen = MutableStateFlow(true)
    val alwaysListen: StateFlow<Boolean> = _alwaysListen.asStateFlow()

    private val _ttsReply = MutableStateFlow(true)
    val ttsReply: StateFlow<Boolean> = _ttsReply.asStateFlow()

    private val _autoOfflineDownloads = MutableStateFlow(true)
    val autoOfflineDownloads: StateFlow<Boolean> = _autoOfflineDownloads.asStateFlow()

    private val _duckForVoice = MutableStateFlow(true)
    val duckForVoice: StateFlow<Boolean> = _duckForVoice.asStateFlow()

    private val _allowTeluguOnRequest = MutableStateFlow(true)
    val allowTeluguOnRequest: StateFlow<Boolean> = _allowTeluguOnRequest.asStateFlow()

    // myTVS AP-92 has its capacitive strip on the BOTTOM (~60dp), not left!
    private val _leftStripPadDp = MutableStateFlow(6)
    val leftStripPadDp: StateFlow<Int> = _leftStripPadDp.asStateFlow()

    private val _bottomBarClearanceDp = MutableStateFlow(62)
    val bottomBarClearanceDp: StateFlow<Int> = _bottomBarClearanceDp.asStateFlow()

    private val _nightDimmer = MutableStateFlow(0f)
    val nightDimmer: StateFlow<Float> = _nightDimmer.asStateFlow()

    private val _eqPreset = MutableStateFlow("BASS_BOOST")
    val eqPreset: StateFlow<String> = _eqPreset.asStateFlow()

    private val _themeStyle = MutableStateFlow("obsidian_glass")
    val themeStyle: StateFlow<String> = _themeStyle.asStateFlow()

    private val _appIconColor = MutableStateFlow("red")
    val appIconColor: StateFlow<String> = _appIconColor.asStateFlow()

    fun init(context: Context) {
        if (initialized) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _wakePhrase.value = prefs.getString(KEY_WAKE_PHRASE, DEFAULT_WAKE_PHRASE)
            ?.trim()?.ifBlank { DEFAULT_WAKE_PHRASE } ?: DEFAULT_WAKE_PHRASE
        _allowBareHello.value = prefs.getBoolean(KEY_ALLOW_BARE_HELLO, true)
        _alwaysListen.value = prefs.getBoolean(KEY_ALWAYS_LISTEN, true)
        _ttsReply.value = prefs.getBoolean(KEY_TTS_REPLY, true)
        _autoOfflineDownloads.value = prefs.getBoolean(KEY_AUTO_OFFLINE, true)
        _duckForVoice.value = prefs.getBoolean(KEY_DUCK_FOR_VOICE, true)
        _allowTeluguOnRequest.value = prefs.getBoolean(KEY_ALLOW_TELUGU, true)
        _leftStripPadDp.value = prefs.getInt(KEY_LEFT_STRIP_PAD, 6).coerceIn(0, 48)
        _bottomBarClearanceDp.value = prefs.getInt(KEY_BOTTOM_BAR_CLEARANCE, 62).coerceIn(0, 96)
        _nightDimmer.value = prefs.getFloat(KEY_NIGHT_DIMMER, 0f).coerceIn(0f, 0.45f)
        _eqPreset.value = prefs.getString(KEY_EQ_PRESET, "BASS_BOOST") ?: "BASS_BOOST"
        _themeStyle.value = prefs.getString(KEY_THEME_STYLE, "obsidian_glass") ?: "obsidian_glass"
        _appIconColor.value = prefs.getString(KEY_APP_ICON, "red") ?: "red"
        initialized = true
    }

    private fun edit(context: Context, block: android.content.SharedPreferences.Editor.() -> Unit) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply(block).apply()
    }

    fun setWakePhrase(context: Context, value: String) {
        val clean = value.trim().lowercase().ifBlank { DEFAULT_WAKE_PHRASE }
        _wakePhrase.value = clean
        edit(context) { putString(KEY_WAKE_PHRASE, clean) }
    }

    fun setAllowBareHello(context: Context, enabled: Boolean) {
        _allowBareHello.value = enabled
        edit(context) { putBoolean(KEY_ALLOW_BARE_HELLO, enabled) }
    }

    fun setAlwaysListen(context: Context, enabled: Boolean) {
        _alwaysListen.value = enabled
        edit(context) { putBoolean(KEY_ALWAYS_LISTEN, enabled) }
    }

    fun setTtsReply(context: Context, enabled: Boolean) {
        _ttsReply.value = enabled
        edit(context) { putBoolean(KEY_TTS_REPLY, enabled) }
    }

    fun setAutoOfflineDownloads(context: Context, enabled: Boolean) {
        _autoOfflineDownloads.value = enabled
        edit(context) { putBoolean(KEY_AUTO_OFFLINE, enabled) }
    }

    fun setDuckForVoice(context: Context, enabled: Boolean) {
        _duckForVoice.value = enabled
        edit(context) { putBoolean(KEY_DUCK_FOR_VOICE, enabled) }
    }

    fun setAllowTeluguOnRequest(context: Context, enabled: Boolean) {
        _allowTeluguOnRequest.value = enabled
        edit(context) { putBoolean(KEY_ALLOW_TELUGU, enabled) }
    }

    fun setLeftStripPadDp(context: Context, dp: Int) {
        val clamped = dp.coerceIn(0, 48)
        _leftStripPadDp.value = clamped
        edit(context) { putInt(KEY_LEFT_STRIP_PAD, clamped) }
    }

    fun setBottomBarClearanceDp(context: Context, dp: Int) {
        val clamped = dp.coerceIn(0, 96)
        _bottomBarClearanceDp.value = clamped
        edit(context) { putInt(KEY_BOTTOM_BAR_CLEARANCE, clamped) }
    }

    fun setNightDimmer(context: Context, alpha: Float) {
        val clamped = alpha.coerceIn(0f, 0.45f)
        _nightDimmer.value = clamped
        edit(context) { putFloat(KEY_NIGHT_DIMMER, clamped) }
    }

    fun setEqPreset(context: Context, preset: String) {
        _eqPreset.value = preset
        edit(context) { putString(KEY_EQ_PRESET, preset) }
    }

    fun setThemeStyle(context: Context, style: String) {
        _themeStyle.value = style
        edit(context) { putString(KEY_THEME_STYLE, style) }
    }

    /** Switches the real Android home-screen launcher icon immediately! */
    fun setAppIconColor(context: Context, colorKey: String) {
        val key = if (colorKey in ICON_ALIASES) colorKey else "red"
        _appIconColor.value = key
        edit(context) { putString(KEY_APP_ICON, key) }
        val pm = context.applicationContext.packageManager
        val pkg = context.applicationContext.packageName
        ICON_ALIASES.forEach { (k, cls) ->
            val state = if (k == key) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            runCatching {
                pm.setComponentEnabledSetting(
                    ComponentName(pkg, cls),
                    state,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }
}
