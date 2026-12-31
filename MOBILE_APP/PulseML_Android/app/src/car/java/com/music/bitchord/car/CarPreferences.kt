package com.music.bitchord.car

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.music.bitchord.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class LastPlayedRecord(
    val song: Song,
    val positionMs: Long,
)

/**
 * Persistent preferences for ML Royal Home · Isai ML Car Edition v4 (myTVS AP-92).
 *
 * Key v4 defaults:
 *  - alwaysListen = FALSE (manual top-right Mic ONLY by default — ZERO auto-mic, ZERO tidin-tidin chimes!)
 *  - autoResumeLastSong = TRUE (remembers & auto-resumes last song immediately on launch!)
 *  - mapsOverlayEnabled = TRUE (draggable floating ML Car bubble over Google Maps once permitted!)
 */
object CarPreferences {
    private const val PREFS = "isaiml_car_prefs"
    private const val KEY_WAKE_PHRASE = "wake_phrase"
    private const val KEY_ALLOW_BARE_HELLO = "allow_bare_hello"
    private const val KEY_ALWAYS_LISTEN = "always_listen_v4"
    private const val KEY_TTS_REPLY = "tts_reply"
    private const val KEY_AUTO_OFFLINE = "auto_offline_downloads"
    private const val KEY_DUCK_FOR_VOICE = "duck_for_voice"
    private const val KEY_ALLOW_TELUGU = "allow_telugu_on_request"
    private const val KEY_AUTO_RESUME_LAST = "auto_resume_last_song"
    private const val KEY_MAPS_OVERLAY = "maps_floating_overlay"
    private const val KEY_LEFT_STRIP_PAD = "left_strip_pad_dp"
    private const val KEY_BOTTOM_BAR_CLEARANCE = "bottom_bar_clearance_dp"
    private const val KEY_NIGHT_DIMMER = "night_dimmer_alpha"
    private const val KEY_EQ_PRESET = "car_eq_preset"
    private const val KEY_THEME_STYLE = "car_theme_style"
    private const val KEY_APP_ICON = "car_app_icon_color"

    private const val KEY_LAST_VIDEO_ID = "last_video_id"
    private const val KEY_LAST_TITLE = "last_title"
    private const val KEY_LAST_ARTIST = "last_artist"
    private const val KEY_LAST_THUMB = "last_thumb"
    private const val KEY_LAST_ALBUM = "last_album"
    private const val KEY_LAST_LOCAL_URI = "last_local_uri"
    private const val KEY_LAST_DURATION_TEXT = "last_duration_text"
    private const val KEY_LAST_IS_VIDEO = "last_is_video"
    private const val KEY_LAST_POSITION_MS = "last_position_ms"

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

    // v4: STRICTLY manual mic by default (zero automatic mic triggers, zero tidin-tidin chimes!)
    private val _alwaysListen = MutableStateFlow(false)
    val alwaysListen: StateFlow<Boolean> = _alwaysListen.asStateFlow()

    private val _ttsReply = MutableStateFlow(false)
    val ttsReply: StateFlow<Boolean> = _ttsReply.asStateFlow()

    private val _autoOfflineDownloads = MutableStateFlow(true)
    val autoOfflineDownloads: StateFlow<Boolean> = _autoOfflineDownloads.asStateFlow()

    private val _duckForVoice = MutableStateFlow(true)
    val duckForVoice: StateFlow<Boolean> = _duckForVoice.asStateFlow()

    private val _allowTeluguOnRequest = MutableStateFlow(true)
    val allowTeluguOnRequest: StateFlow<Boolean> = _allowTeluguOnRequest.asStateFlow()

    private val _autoResumeLastSong = MutableStateFlow(true)
    val autoResumeLastSong: StateFlow<Boolean> = _autoResumeLastSong.asStateFlow()

    private val _mapsOverlayEnabled = MutableStateFlow(true)
    val mapsOverlayEnabled: StateFlow<Boolean> = _mapsOverlayEnabled.asStateFlow()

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
        _alwaysListen.value = prefs.getBoolean(KEY_ALWAYS_LISTEN, false)
        _ttsReply.value = prefs.getBoolean(KEY_TTS_REPLY, false)
        _autoOfflineDownloads.value = prefs.getBoolean(KEY_AUTO_OFFLINE, true)
        _duckForVoice.value = prefs.getBoolean(KEY_DUCK_FOR_VOICE, true)
        _allowTeluguOnRequest.value = prefs.getBoolean(KEY_ALLOW_TELUGU, true)
        _autoResumeLastSong.value = prefs.getBoolean(KEY_AUTO_RESUME_LAST, true)
        _mapsOverlayEnabled.value = prefs.getBoolean(KEY_MAPS_OVERLAY, true)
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

    fun saveLastSong(context: Context, song: Song, positionMs: Long) {
        edit(context) {
            putString(KEY_LAST_VIDEO_ID, song.videoId)
            putString(KEY_LAST_TITLE, song.title)
            putString(KEY_LAST_ARTIST, song.artist)
            putString(KEY_LAST_THUMB, song.thumbnailUrl)
            putString(KEY_LAST_ALBUM, song.albumName)
            putString(KEY_LAST_LOCAL_URI, song.localUri)
            putString(KEY_LAST_DURATION_TEXT, song.durationText)
            putBoolean(KEY_LAST_IS_VIDEO, song.isVideo)
            putLong(KEY_LAST_POSITION_MS, positionMs.coerceAtLeast(0L))
        }
    }

    fun getLastSong(context: Context): LastPlayedRecord? {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val vid = p.getString(KEY_LAST_VIDEO_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        val title = p.getString(KEY_LAST_TITLE, null)?.takeIf { it.isNotBlank() } ?: return null
        val artist = p.getString(KEY_LAST_ARTIST, "") ?: ""
        val thumb = p.getString(KEY_LAST_THUMB, null)
        val album = p.getString(KEY_LAST_ALBUM, null)
        val localUri = p.getString(KEY_LAST_LOCAL_URI, null)
        val durationText = p.getString(KEY_LAST_DURATION_TEXT, null)
        val isVideo = p.getBoolean(KEY_LAST_IS_VIDEO, false)
        val posMs = p.getLong(KEY_LAST_POSITION_MS, 0L).coerceAtLeast(0L)
        return LastPlayedRecord(
            song = Song(
                videoId = vid,
                title = title,
                artist = artist,
                thumbnailUrl = thumb,
                durationText = durationText,
                albumName = album,
                isVideo = isVideo,
                localUri = localUri,
            ),
            positionMs = posMs,
        )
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

    fun setAutoResumeLastSong(context: Context, enabled: Boolean) {
        _autoResumeLastSong.value = enabled
        edit(context) { putBoolean(KEY_AUTO_RESUME_LAST, enabled) }
    }

    fun setMapsOverlayEnabled(context: Context, enabled: Boolean) {
        _mapsOverlayEnabled.value = enabled
        edit(context) { putBoolean(KEY_MAPS_OVERLAY, enabled) }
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

    /** Persists a compact offline snapshot of car shelves so the dashboard paints instantly on launch. */
    fun saveShelfCache(
        context: Context,
        key: String,
        specs: List<CarShelfSpec>,
        shelves: Map<String, List<Song>>,
    ) {
        runCatching {
            val root = JSONArray()
            specs.take(10).forEach { spec ->
                val tracks = shelves[spec.id].orEmpty().take(12)
                if (tracks.isEmpty()) return@forEach
                val obj = JSONObject()
                obj.put("id", spec.id)
                obj.put("title", spec.title)
                obj.put("subtitle", spec.subtitle)
                obj.put("query", spec.query)
                val arr = JSONArray()
                tracks.forEach { s ->
                    arr.put(
                        JSONObject().apply {
                            put("v", s.videoId)
                            put("t", s.title)
                            put("a", s.artist)
                            s.thumbnailUrl?.let { put("u", it) }
                            s.durationText?.let { put("d", it) }
                            s.albumName?.let { put("al", it) }
                            if (s.isVideo) put("iv", true)
                        },
                    )
                }
                obj.put("tracks", arr)
                root.put(obj)
            }
            if (root.length() > 0) {
                context.applicationContext
                    .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString("shelf_cache_$key", root.toString())
                    .apply()
            }
        }
    }

    /** Restores cached shelves immediately on cold start (zero blank/stuck screen!). */
    fun loadShelfCache(
        context: Context,
        key: String,
    ): Pair<List<CarShelfSpec>, Map<String, List<Song>>>? {
        return runCatching {
            val raw = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString("shelf_cache_$key", null)
                ?.takeIf { it.isNotBlank() } ?: return null
            val root = JSONArray(raw)
            val specs = mutableListOf<CarShelfSpec>()
            val map = mutableMapOf<String, List<Song>>()
            for (i in 0 until root.length()) {
                val obj = root.getJSONObject(i)
                val spec = CarShelfSpec(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    subtitle = obj.optString("subtitle", ""),
                    query = obj.optString("query", ""),
                )
                val arr = obj.getJSONArray("tracks")
                val tracks = mutableListOf<Song>()
                for (j in 0 until arr.length()) {
                    val item = arr.getJSONObject(j)
                    tracks += Song(
                        videoId = item.getString("v"),
                        title = item.getString("t"),
                        artist = item.optString("a", ""),
                        thumbnailUrl = item.optString("u").takeIf { it.isNotBlank() },
                        durationText = item.optString("d").takeIf { it.isNotBlank() },
                        albumName = item.optString("al").takeIf { it.isNotBlank() },
                        isVideo = item.optBoolean("iv", false),
                    )
                }
                if (tracks.isNotEmpty()) {
                    specs += spec
                    map[spec.id] = tracks
                }
            }
            if (specs.isEmpty()) null else specs to map
        }.getOrNull()
    }

    /** Switches the real Android home-screen launcher icon immediately (adaptive + legacy!). */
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
