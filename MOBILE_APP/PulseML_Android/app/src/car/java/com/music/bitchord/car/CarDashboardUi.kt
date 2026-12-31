package com.music.bitchord.car

import android.content.Context
import android.media.AudioManager
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.download.DownloadState
import com.music.bitchord.playback.PlayerState
import com.music.bitchord.ui.components.IsaiMLSiriOrbIcon
import com.music.bitchord.ui.theme.SFProDisplay
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class CarTab(val label: String) {
    HOME("Home"),
    DEVOTIONAL("Devotional"),
    VIDEOS("Videos"),
    DOWNLOADS("Saved"),
    SEARCH("Search"),
    SETTINGS("Settings"),
}

private data class CarPalette(
    val bgTop: Color,
    val bgBottom: Color,
    val glass: Color,
    val glassHigh: Color,
    val accent: Color,
    val accentDeep: Color,
    val gold: Color = Color(0xFFF5C96B),
    val green: Color = Color(0xFF34C759),
    val amber: Color = Color(0xFFFFB340),
    val text: Color = Color(0xFFFBFBFD),
    val muted: Color = Color(0xFFB3B3BC),
    val borderTop: Color = Color.White.copy(alpha = 0.25f),
    val borderBottom: Color = Color.White.copy(alpha = 0.06f),
)

private fun carPaletteFor(themeStyle: String): CarPalette = when (themeStyle) {
    "crimson_royal" -> CarPalette(
        bgTop = Color(0xFF200810),
        bgBottom = Color(0xFF070305),
        glass = Color.White.copy(alpha = 0.075f),
        glassHigh = Color.White.copy(alpha = 0.14f),
        accent = Color(0xFFFF375F),
        accentDeep = Color(0xFFD91440),
    )
    "midnight_gold" -> CarPalette(
        bgTop = Color(0xFF17130B),
        bgBottom = Color(0xFF060503),
        glass = Color.White.copy(alpha = 0.07f),
        glassHigh = Color.White.copy(alpha = 0.13f),
        accent = Color(0xFFF5C96B),
        accentDeep = Color(0xFFC9962B),
    )
    else -> CarPalette(
        bgTop = Color(0xFF130D11),
        bgBottom = Color(0xFF060608),
        glass = Color.White.copy(alpha = 0.075f),
        glassHigh = Color.White.copy(alpha = 0.13f),
        accent = Color(0xFFFF375F),
        accentDeep = Color(0xFFE11D48),
    )
}

private fun glassModifier(
    palette: CarPalette,
    radius: Int = 22,
    active: Boolean = false,
    tint: Color = Color.Transparent,
): Modifier {
    val bgBrush = if (active) {
        Brush.verticalGradient(
            listOf(palette.accent.copy(alpha = 0.34f), palette.accent.copy(alpha = 0.16f)),
        )
    } else if (tint != Color.Transparent) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.11f),
                tint.copy(alpha = 0.16f),
                Color.White.copy(alpha = 0.055f),
            ),
        )
    } else {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.11f), Color.White.copy(alpha = 0.055f)),
        )
    }
    return Modifier
        .clip(RoundedCornerShape(radius.dp))
        .background(bgBrush)
        .border(
            width = if (active) 1.15.dp else 0.85.dp,
            brush = Brush.verticalGradient(
                if (active) listOf(palette.accent.copy(alpha = 0.85f), palette.accent.copy(alpha = 0.25f))
                else listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.07f)),
            ),
            shape = RoundedCornerShape(radius.dp),
        )
}

@Composable
fun CarDashboardScreen(
    activeTab: CarTab,
    onSelectTab: (CarTab) -> Unit,
    isOnline: Boolean,
    dominantColor: Color,
    playerState: PlayerState,
    voiceStatus: CarVoiceStatus,
    homeOrder: List<CarShelfSpec>,
    shelves: Map<String, List<Song>>,
    shelvesLoading: Boolean,
    loadingMoreHome: Boolean,
    onLoadMoreHome: () -> Unit,
    devotionalOrder: List<CarShelfSpec>,
    devotionalShelves: Map<String, List<Song>>,
    devotionalLoading: Boolean,
    loadingMoreDevotional: Boolean,
    onLoadMoreDevotional: () -> Unit,
    devotionalQuery: String,
    devotionalSearchResults: List<Song>,
    devotionalSearchLoading: Boolean,
    onDevotionalQueryChange: (String) -> Unit,
    onRunDevotionalSearch: (String) -> Unit,
    onClearDevotionalSearch: () -> Unit,
    videoOrder: List<CarShelfSpec>,
    videoShelves: Map<String, List<Song>>,
    videoLoading: Boolean,
    loadingMoreVideos: Boolean,
    onLoadMoreVideos: () -> Unit,
    videoQuery: String,
    videoSearchResults: List<Song>,
    videoSearchLoading: Boolean,
    onVideoQueryChange: (String) -> Unit,
    onRunVideoSearch: (String) -> Unit,
    onClearVideoSearch: () -> Unit,
    downloads: List<Song>,
    savedIds: Set<String>,
    activeDownloads: Map<String, DownloadState>,
    searchQuery: String,
    searchResults: List<Song>,
    searchLoading: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onRunSearch: (String) -> Unit,
    onRefreshHome: () -> Unit,
    onRefreshDevotional: () -> Unit,
    onRefreshVideos: () -> Unit,
    onRefreshDownloads: () -> Unit,
    onPlayFromList: (List<Song>, Int) -> Unit,
    onPlayVideoFromList: (List<Song>, Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onDownloadBulk: (List<Song>, String) -> Unit,
    onDeleteDownload: (Song) -> Unit,
    onOpenFullPlayer: (FullPlayerRightMode) -> Unit,
    onOpenVideo: () -> Unit,
    onOpenMaps: () -> Unit,
    onManualVoiceAsk: () -> Unit,
    onScopedVoiceAsk: ((String?) -> Unit) -> Unit,
    onSystemVoiceFallback: () -> Unit,
    onToggleVoicePause: () -> Unit,
    hasMicPermission: Boolean,
    hasOverlayPermission: Boolean,
    mapsOverlayEnabled: Boolean,
    autoResumeLastSong: Boolean,
    wakePhrase: String,
    allowBareHello: Boolean,
    alwaysListen: Boolean,
    ttsReply: Boolean,
    autoOffline: Boolean,
    duckForVoice: Boolean,
    allowTelugu: Boolean,
    leftStripPadDp: Int,
    bottomBarClearanceDp: Int,
    nightDimmer: Float,
    eqPreset: String,
    themeStyle: String,
    appIconColor: String,
    onSaveWakePhrase: (String) -> Unit,
    onToggleAllowBareHello: (Boolean) -> Unit,
    onToggleAlwaysListen: (Boolean) -> Unit,
    onToggleTtsReply: (Boolean) -> Unit,
    onToggleAutoOffline: (Boolean) -> Unit,
    onToggleDuckForVoice: (Boolean) -> Unit,
    onToggleAllowTelugu: (Boolean) -> Unit,
    onToggleAutoResumeLast: (Boolean) -> Unit,
    onToggleMapsOverlay: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onChangeLeftStripPad: (Int) -> Unit,
    onChangeBottomBarClearance: (Int) -> Unit,
    onChangeNightDimmer: (Float) -> Unit,
    onChangeEqPreset: (String) -> Unit,
    onChangeThemeStyle: (String) -> Unit,
    onChangeAppIconColor: (String) -> Unit,
) {
    val context = LocalContext.current
    val palette = remember(themeStyle) { carPaletteFor(themeStyle) }
    var confirmDeleteSong by remember { mutableStateOf<Song?>(null) }

    // 60fps ZERO-BLUR dynamic ambient gradient extracted via Palette (replaces laggy Modifier.blur(46.dp)!)
    val ambientTop = Color(
        red = (dominantColor.red * 0.42f + palette.bgTop.red * 0.58f).coerceIn(0f, 1f),
        green = (dominantColor.green * 0.42f + palette.bgTop.green * 0.58f).coerceIn(0f, 1f),
        blue = (dominantColor.blue * 0.42f + palette.bgTop.blue * 0.58f).coerceIn(0f, 1f),
        alpha = 1f,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(ambientTop, palette.bgBottom, palette.bgTop),
                ),
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                // Clears myTVS bottom bar + leaves room for our floating draggable Liquid Glass bottom pill!
                .padding(
                    start = leftStripPadDp.dp + 12.dp,
                    top = 10.dp,
                    bottom = bottomBarClearanceDp.dp + 72.dp,
                    end = 12.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ---- 1. Wide Center Browser Pane (way more breathing room with floating bottom nav!) ----
            Box(
                modifier = Modifier
                    .weight(1.44f)
                    .fillMaxHeight(),
            ) {
                when (activeTab) {
                    CarTab.HOME -> CarShelvesPane(
                        palette = palette,
                        headerTitle = "ML Royal Home",
                        headerSubtitle = "Endless Tamil 80s · 90s · 2000s · Auto-Resume ON",
                        chips = CarTamilCatalog.QUICK_VOICE_CHIPS,
                        specs = homeOrder,
                        shelves = shelves,
                        loading = shelvesLoading,
                        loadingMore = loadingMoreHome,
                        onLoadMore = onLoadMoreHome,
                        isOnline = isOnline,
                        currentSongId = playerState.song?.videoId,
                        savedIds = savedIds,
                        activeDownloads = activeDownloads,
                        isDevotional = false,
                        isVideoTab = false,
                        inlineQuery = "",
                        inlinePlaceholder = "",
                        inlineResults = emptyList(),
                        inlineLoading = false,
                        onInlineQueryChange = null,
                        onInlineSearch = null,
                        onInlineClear = null,
                        onInlineVoiceTap = null,
                        onRefresh = onRefreshHome,
                        onJumpDownloads = { onSelectTab(CarTab.DOWNLOADS) },
                        onPlayFromList = onPlayFromList,
                        onDownload = onDownloadSong,
                        onDownloadBulk = onDownloadBulk,
                        onChipTap = { chip ->
                            onSearchQueryChange(chip)
                            onRunSearch(chip)
                            onSelectTab(CarTab.SEARCH)
                        },
                    )
                    CarTab.DEVOTIONAL -> CarShelvesPane(
                        palette = palette,
                        headerTitle = "Devotional · பக்தி",
                        headerSubtitle = "Endless Murugan · Vinayagar · Perumal · Amman · Shiva",
                        chips = CarTamilCatalog.DEVOTIONAL_QUICK_CHIPS,
                        specs = devotionalOrder,
                        shelves = devotionalShelves,
                        loading = devotionalLoading,
                        loadingMore = loadingMoreDevotional,
                        onLoadMore = onLoadMoreDevotional,
                        isOnline = isOnline,
                        currentSongId = playerState.song?.videoId,
                        savedIds = savedIds,
                        activeDownloads = activeDownloads,
                        isDevotional = true,
                        isVideoTab = false,
                        inlineQuery = devotionalQuery,
                        inlinePlaceholder = "Search devotional songs only…",
                        inlineResults = devotionalSearchResults,
                        inlineLoading = devotionalSearchLoading,
                        onInlineQueryChange = onDevotionalQueryChange,
                        onInlineSearch = onRunDevotionalSearch,
                        onInlineClear = onClearDevotionalSearch,
                        onInlineVoiceTap = {
                            onScopedVoiceAsk { spoken ->
                                if (!spoken.isNullOrBlank()) {
                                    onDevotionalQueryChange(spoken)
                                    onRunDevotionalSearch(spoken)
                                }
                            }
                        },
                        onRefresh = onRefreshDevotional,
                        onJumpDownloads = { onSelectTab(CarTab.DOWNLOADS) },
                        onPlayFromList = onPlayFromList,
                        onDownload = onDownloadSong,
                        onDownloadBulk = onDownloadBulk,
                        onChipTap = { chip ->
                            onDevotionalQueryChange(chip)
                            onRunDevotionalSearch(chip)
                        },
                    )
                    CarTab.VIDEOS -> CarShelvesPane(
                        palette = palette,
                        headerTitle = "Tamil HD Videos",
                        headerSubtitle = "Endless Tamil HD videos · Tap any to watch full-screen",
                        chips = listOf("80s Videos", "90s Videos", "Rahman Videos", "Devotional Videos", "Harris Videos"),
                        specs = videoOrder,
                        shelves = videoShelves,
                        loading = videoLoading,
                        loadingMore = loadingMoreVideos,
                        onLoadMore = onLoadMoreVideos,
                        isOnline = isOnline,
                        currentSongId = playerState.song?.videoId,
                        savedIds = savedIds,
                        activeDownloads = activeDownloads,
                        isDevotional = false,
                        isVideoTab = true,
                        inlineQuery = videoQuery,
                        inlinePlaceholder = "Search Tamil HD videos only…",
                        inlineResults = videoSearchResults,
                        inlineLoading = videoSearchLoading,
                        onInlineQueryChange = onVideoQueryChange,
                        onInlineSearch = onRunVideoSearch,
                        onInlineClear = onClearVideoSearch,
                        onInlineVoiceTap = {
                            onScopedVoiceAsk { spoken ->
                                if (!spoken.isNullOrBlank()) {
                                    onVideoQueryChange(spoken)
                                    onRunVideoSearch(spoken)
                                }
                            }
                        },
                        onRefresh = onRefreshVideos,
                        onJumpDownloads = { onSelectTab(CarTab.DOWNLOADS) },
                        onPlayFromList = onPlayVideoFromList,
                        onDownload = onDownloadSong,
                        onDownloadBulk = onDownloadBulk,
                        onChipTap = { chip ->
                            onVideoQueryChange(chip)
                            onRunVideoSearch(chip)
                        },
                    )
                    CarTab.DOWNLOADS -> CarDownloadsPane(
                        palette = palette,
                        downloads = downloads,
                        currentSong = playerState.song,
                        isOnline = isOnline,
                        onRefresh = onRefreshDownloads,
                        onPlayFromList = onPlayFromList,
                        onVoiceFilter = { cb -> onScopedVoiceAsk(cb) },
                        onRequestDelete = { confirmDeleteSong = it },
                    )
                    CarTab.SEARCH -> CarSearchPane(
                        palette = palette,
                        isOnline = isOnline,
                        query = searchQuery,
                        results = searchResults,
                        loading = searchLoading,
                        savedIds = savedIds,
                        activeDownloads = activeDownloads,
                        currentSongId = playerState.song?.videoId,
                        onQueryChange = onSearchQueryChange,
                        onSearch = onRunSearch,
                        onDownloadAll = { onDownloadBulk(searchResults, "Search Results") },
                        onVoiceTap = onManualVoiceAsk,
                        onPlayFromList = onPlayFromList,
                        onDownload = onDownloadSong,
                    )
                    CarTab.SETTINGS -> CarSettingsPane(
                        palette = palette,
                        hasMicPermission = hasMicPermission,
                        hasOverlayPermission = hasOverlayPermission,
                        mapsOverlayEnabled = mapsOverlayEnabled,
                        autoResumeLastSong = autoResumeLastSong,
                        voiceStatus = voiceStatus,
                        wakePhrase = wakePhrase,
                        allowBareHello = allowBareHello,
                        alwaysListen = alwaysListen,
                        ttsReply = ttsReply,
                        autoOffline = autoOffline,
                        duckForVoice = duckForVoice,
                        allowTelugu = allowTelugu,
                        leftStripPadDp = leftStripPadDp,
                        bottomBarClearanceDp = bottomBarClearanceDp,
                        nightDimmer = nightDimmer,
                        eqPreset = eqPreset,
                        themeStyle = themeStyle,
                        appIconColor = appIconColor,
                        onSaveWakePhrase = onSaveWakePhrase,
                        onToggleAllowBareHello = onToggleAllowBareHello,
                        onToggleAlwaysListen = onToggleAlwaysListen,
                        onToggleTtsReply = onToggleTtsReply,
                        onToggleAutoOffline = onToggleAutoOffline,
                        onToggleDuckForVoice = onToggleDuckForVoice,
                        onToggleAllowTelugu = onToggleAllowTelugu,
                        onToggleAutoResumeLast = onToggleAutoResumeLast,
                        onToggleMapsOverlay = onToggleMapsOverlay,
                        onRequestOverlayPermission = onRequestOverlayPermission,
                        onChangeLeftStripPad = onChangeLeftStripPad,
                        onChangeBottomBarClearance = onChangeBottomBarClearance,
                        onChangeNightDimmer = onChangeNightDimmer,
                        onChangeEqPreset = onChangeEqPreset,
                        onChangeThemeStyle = onChangeThemeStyle,
                        onChangeAppIconColor = onChangeAppIconColor,
                        onTestInlineMic = onManualVoiceAsk,
                        onTestSystemMic = onSystemVoiceFallback,
                    )
                }
            }

            // ---- 2. Persistent Right Now-Playing Liquid-Glass Deck (Drag UP / Pinch to Full Screen!) ----
            CarNowPlayingDeck(
                palette = palette,
                dominantColor = dominantColor,
                playerState = playerState,
                isOnline = isOnline,
                voiceStatus = voiceStatus,
                hasMicPermission = hasMicPermission,
                savedIds = savedIds,
                activeDownloads = activeDownloads,
                onTogglePlayPause = onTogglePlayPause,
                onNext = onNext,
                onPrevious = onPrevious,
                onSeekTo = onSeekTo,
                onDownloadCurrent = { playerState.song?.let(onDownloadSong) },
                onOpenFullPlayer = onOpenFullPlayer,
                onMicTap = onManualVoiceAsk,
                modifier = Modifier
                    .weight(0.94f)
                    .fillMaxHeight(),
            )
        }

        // ---- 3. Authentic Draggable Apple iOS 26 / IsaiML.apk Liquid Glass Floating Bottom Bar! ----
        CarFloatingLiquidNavBar(
            activeTab = activeTab,
            downloadsCount = downloads.size,
            dominantColor = dominantColor,
            mapsOverlayReady = hasOverlayPermission && mapsOverlayEnabled,
            onSelectTab = onSelectTab,
            onOpenMaps = onOpenMaps,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    start = leftStripPadDp.dp + 14.dp,
                    end = 14.dp,
                    bottom = bottomBarClearanceDp.dp + 8.dp,
                ),
        )

        if (nightDimmer > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = nightDimmer)),
            )
        }
    }

    confirmDeleteSong?.let { song ->
        AlertDialog(
            onDismissRequest = { confirmDeleteSong = null },
            containerColor = Color(0xFF1A1418),
            title = { Text("Remove saved song?", fontFamily = SFProDisplay, color = palette.text, fontWeight = FontWeight.Bold) },
            text = { Text("Delete \"${song.title}\" from Saved?", fontFamily = SFProDisplay, color = palette.muted) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteSong = null
                        onDeleteDownload(song)
                        Toast.makeText(context, "Removed from Saved", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                ) { Text("Delete", fontFamily = SFProDisplay) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteSong = null }) {
                    Text("Cancel", fontFamily = SFProDisplay, color = palette.muted)
                }
            },
        )
    }
}

@Composable
private fun CarNavRail(
    palette: CarPalette,
    dominantColor: Color,
    activeTab: CarTab,
    downloadsCount: Int,
    mapsOverlayReady: Boolean,
    onSelectTab: (CarTab) -> Unit,
    onOpenMaps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .then(glassModifier(palette, radius = 26, tint = dominantColor))
            .padding(vertical = 8.dp, horizontal = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Brand Header: "ML CAR"
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 4.dp)) {
            Image(
                painter = painterResource(R.drawable.isaiml_white_note),
                contentDescription = "ML CAR",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(28.dp),
            )
            Text(
                text = "ML CAR",
                fontFamily = SFProDisplay,
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.W800,
                letterSpacing = 1.2.sp,
            )
        }

        // Smooth scrollable tab stack so ALL 6 bold buttons stay crisp on ANY screen height!
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CarTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val bg by animateColorAsState(
                    targetValue = when {
                        selected && tab == CarTab.DEVOTIONAL -> palette.gold.copy(alpha = 0.28f)
                        selected -> palette.accent.copy(alpha = 0.90f)
                        else -> Color.Transparent
                    },
                    label = "railBg",
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(15.dp))
                        .background(bg)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (tab == CarTab.DEVOTIONAL) {
                        Image(
                            painter = painterResource(R.drawable.ic_devotional_temple),
                            contentDescription = "Devotional",
                            modifier = Modifier.size(24.dp),
                        )
                    } else {
                        val icon: ImageVector = when (tab) {
                            CarTab.HOME -> Icons.Rounded.Home
                            CarTab.VIDEOS -> Icons.Rounded.OndemandVideo
                            CarTab.DOWNLOADS -> Icons.Rounded.DownloadDone
                            CarTab.SEARCH -> Icons.Rounded.Search
                            CarTab.SETTINGS -> Icons.Rounded.Settings
                            CarTab.DEVOTIONAL -> Icons.Rounded.Home
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.label,
                            tint = if (selected) Color.White else palette.muted,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = if (tab == CarTab.DOWNLOADS && downloadsCount > 0) "$downloadsCount Saved" else tab.label,
                        fontFamily = SFProDisplay,
                        color = when {
                            selected && tab == CarTab.DEVOTIONAL -> palette.gold
                            selected -> Color.White
                            else -> palette.muted
                        },
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.W800 else FontWeight.W600,
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        // Pinned BIGGER authentic Google Maps button (with live green dot when floating bubble is ready!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.08f))))
                .border(0.9.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenMaps)
                .padding(vertical = 8.dp, horizontal = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (mapsOverlayReady) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(palette.green),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(R.drawable.ic_google_maps_pin),
                    contentDescription = "Google Maps",
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.height(2.dp))
                Text("Maps", fontFamily = SFProDisplay, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.W800)
            }
        }
    }
}

@Composable
private fun CarShelvesPane(
    palette: CarPalette,
    headerTitle: String,
    headerSubtitle: String,
    chips: List<String>,
    specs: List<CarShelfSpec>,
    shelves: Map<String, List<Song>>,
    loading: Boolean,
    loadingMore: Boolean,
    onLoadMore: (() -> Unit)?,
    isOnline: Boolean,
    currentSongId: String?,
    savedIds: Set<String>,
    activeDownloads: Map<String, DownloadState>,
    isDevotional: Boolean,
    isVideoTab: Boolean,
    inlineQuery: String,
    inlinePlaceholder: String,
    inlineResults: List<Song>,
    inlineLoading: Boolean,
    onInlineQueryChange: ((String) -> Unit)?,
    onInlineSearch: ((String) -> Unit)?,
    onInlineClear: (() -> Unit)?,
    onInlineVoiceTap: (() -> Unit)?,
    onRefresh: () -> Unit,
    onJumpDownloads: () -> Unit,
    onPlayFromList: (List<Song>, Int) -> Unit,
    onDownload: (Song) -> Unit,
    onDownloadBulk: (List<Song>, String) -> Unit,
    onChipTap: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    // Endless Scroll trigger: load next batch of Tamil shelves when within 2 rows of bottom!
    val nearEnd by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && last >= total - 2
        }
    }
    LaunchedEffect(nearEnd, isOnline, loadingMore, onLoadMore) {
        if (nearEnd && isOnline && !loadingMore && onLoadMore != null) {
            onLoadMore()
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = headerTitle,
                    fontFamily = SFProDisplay,
                    color = if (isDevotional) palette.gold else palette.text,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.W800,
                    letterSpacing = (-0.4).sp,
                )
                Text(
                    text = headerSubtitle,
                    fontFamily = SFProDisplay,
                    color = palette.muted,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.size(40.dp).then(glassModifier(palette, radius = 20)),
            ) {
                Icon(Icons.Rounded.Refresh, "Refresh", tint = palette.text, modifier = Modifier.size(19.dp))
            }
        }
        // Optional Inline Scoped Search + Mic Bar (Devotional & Videos tabs!)
        if (onInlineQueryChange != null && onInlineSearch != null && onInlineVoiceTap != null) {
            Spacer(Modifier.height(7.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                OutlinedTextField(
                    value = inlineQuery,
                    onValueChange = onInlineQueryChange,
                    placeholder = { Text(inlinePlaceholder, fontFamily = SFProDisplay, color = palette.muted, fontSize = 12.5.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = if (isDevotional) palette.gold else palette.accent, modifier = Modifier.size(19.dp)) },
                    trailingIcon = {
                        if (inlineQuery.isNotBlank() && onInlineClear != null) {
                            IconButton(onClick = onInlineClear, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Close, "Clear", tint = palette.muted, modifier = Modifier.size(17.dp))
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onInlineSearch(inlineQuery) }),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (isDevotional) palette.gold else palette.accent,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                        focusedTextColor = palette.text,
                        unfocusedTextColor = palette.text,
                        focusedContainerColor = Color.White.copy(alpha = 0.08f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.06f),
                    ),
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(if (isDevotional) palette.gold else palette.accent, if (isDevotional) Color(0xFFC9962B) else palette.accentDeep)))
                        .border(0.9.dp, Color.White.copy(alpha = 0.34f), CircleShape)
                        .clickable(onClick = onInlineVoiceTap),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Mic, "Search Voice", tint = if (isDevotional) Color.Black else Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            chips.forEach { chip ->
                Box(
                    modifier = glassModifier(palette, radius = 999)
                        .clickable { onChipTap(chip) }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = chip,
                        fontFamily = SFProDisplay,
                        color = if (isDevotional) palette.gold else palette.text,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.W600,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        if (!isOnline) {
            OfflineCalloutCard(palette = palette, onJumpDownloads = onJumpDownloads)
            return@Column
        }

        // Inline scoped search results mode (Devotional-only OR Videos-only!)
        if (onInlineQueryChange != null && inlineQuery.isNotBlank() && (inlineLoading || inlineResults.isNotEmpty())) {
            if (inlineLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = if (isDevotional) palette.gold else palette.accent)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    itemsIndexed(inlineResults, key = { idx, s -> "inl_${s.videoId}_$idx" }) { idx, song ->
                        CarSongRow(
                            palette = palette,
                            song = song,
                            isCurrent = song.videoId == currentSongId,
                            isSaved = song.videoId in savedIds,
                            downloadState = activeDownloads[song.videoId],
                            showDelete = false,
                            onPlay = { onPlayFromList(inlineResults, idx) },
                            onDownload = { onDownload(song) },
                            onDelete = {},
                        )
                    }
                }
            }
            return@Column
        }

        if (loading && shelves.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = if (isDevotional) palette.gold else palette.accent)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = when {
                            isDevotional -> "Loading Tamil Devotional Songs…"
                            isVideoTab -> "Loading Tamil HD Videos…"
                            else -> "Loading Tamil Classics…"
                        },
                        fontFamily = SFProDisplay,
                        color = palette.muted,
                        fontSize = 13.5.sp,
                    )
                }
            }
            return@Column
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            items(specs, key = { it.id }, contentType = { "shelf" }) { spec ->
                val tracks = shelves[spec.id].orEmpty()
                if (tracks.isNotEmpty()) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(spec.title, fontFamily = SFProDisplay, color = palette.text, fontSize = 16.sp, fontWeight = FontWeight.W700)
                                Text(spec.subtitle, fontFamily = SFProDisplay, color = palette.muted, fontSize = 11.sp)
                            }
                            if (!isVideoTab) {
                                Row(
                                    modifier = glassModifier(palette, radius = 999)
                                        .clickable { onDownloadBulk(tracks, spec.title) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.Download, null, tint = palette.text, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Save All", fontFamily = SFProDisplay, color = palette.text, fontSize = 10.5.sp, fontWeight = FontWeight.W600)
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsIndexed(
                                tracks,
                                key = { idx, s -> "${spec.id}_${s.videoId}_$idx" },
                                contentType = { _, _ -> "card" },
                            ) { idx, song ->
                                CarSongCard(
                                    palette = palette,
                                    song = song,
                                    isCurrent = song.videoId == currentSongId,
                                    isSaved = song.videoId in savedIds,
                                    isVideo = isVideoTab,
                                    downloadState = activeDownloads[song.videoId],
                                    onPlay = { onPlayFromList(tracks, idx) },
                                    onDownload = { onDownload(song) },
                                )
                            }
                        }
                    }
                }
            }
            if (loadingMore) {
                item(key = "loading_more") {
                    Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(color = palette.accent, strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Loading more Tamil hits…", fontFamily = SFProDisplay, color = palette.muted, fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CarSongCard(
    palette: CarPalette,
    song: Song,
    isCurrent: Boolean,
    isSaved: Boolean,
    isVideo: Boolean,
    downloadState: DownloadState?,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(if (isVideo) 180.dp else 148.dp)
            .then(glassModifier(palette, radius = 18, active = isCurrent))
            .clickable(onClick = onPlay)
            .padding(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(98.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.glassHigh),
        ) {
            val ctx = LocalContext.current
            val req = remember(song.thumbnailUrl) {
                ImageRequest.Builder(ctx)
                    .data(song.thumbnailUrl)
                    .size(240, 240)
                    .crossfade(100)
                    .build()
            }
            AsyncImage(
                model = req,
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (isVideo) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(24.dp))
                }
            } else {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.66f))
                        .clickable(enabled = !isSaved && downloadState !is DownloadState.Running) { onDownload() },
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        isSaved -> Icon(Icons.Rounded.CheckCircle, null, tint = palette.green, modifier = Modifier.size(17.dp))
                        downloadState is DownloadState.Running -> CircularProgressIndicator(
                            progress = { downloadState.fraction.coerceIn(0.05f, 1f) },
                            color = palette.accent,
                            strokeWidth = 2.2.dp,
                            modifier = Modifier.size(17.dp),
                        )
                        else -> Icon(Icons.Rounded.Download, null, tint = Color.White, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(song.title, fontFamily = SFProDisplay, color = palette.text, fontSize = 13.sp, fontWeight = FontWeight.W700, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(song.artist, fontFamily = SFProDisplay, color = palette.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CarNowPlayingDeck(
    palette: CarPalette,
    dominantColor: Color,
    playerState: PlayerState,
    isOnline: Boolean,
    voiceStatus: CarVoiceStatus,
    hasMicPermission: Boolean,
    savedIds: Set<String>,
    activeDownloads: Map<String, DownloadState>,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onDownloadCurrent: () -> Unit,
    onOpenFullPlayer: (FullPlayerRightMode) -> Unit,
    onMicTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val song = playerState.song
    val isSaved = song != null && (song.localUri != null || song.videoId in savedIds)
    val dlState = song?.videoId?.let { activeDownloads[it] }

    var scrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }
    var upDrag by remember { mutableFloatStateOf(0f) }
    val posMs = playerState.position.positionMs
    val durMs = playerState.durationMs.coerceAtLeast(1L)
    val sliderPos = if (scrubbing) scrubValue else (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)

    val scope = rememberCoroutineScope()
    val dragX = remember { Animatable(0f) }
    val dragY = remember { Animatable(0f) }

    Column(
        modifier = modifier
            .offset { IntOffset(0, dragY.value.roundToInt()) }
            .then(glassModifier(palette, radius = 26, tint = dominantColor))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Tactile Drag-Up Handle (drag UP anywhere here or on artwork -> Full Screen Player!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(song?.videoId) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dragY.value < -65f && song != null) {
                                onOpenFullPlayer(FullPlayerRightMode.CONTROLS)
                            }
                            scope.launch { dragY.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
                        },
                        onDragCancel = { scope.launch { dragY.animateTo(0f, spring()) } },
                        onVerticalDrag = { _, d ->
                            val next = (dragY.value + d).coerceIn(-120f, 18f)
                            scope.launch { dragY.snapTo(next) }
                        },
                    )
                }
                .padding(bottom = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.36f)),
            )
        }

        // Clean Top Bar: Online pill + Expand button + Animated IsaiMLSiriOrbIcon Voice Button!
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.26f), CircleShape)
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff, null, tint = if (isOnline) Color.White else palette.amber, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (isOnline) "Online" else "Offline", fontFamily = SFProDisplay, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.W700)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onOpenFullPlayer(FullPlayerRightMode.CONTROLS) },
                    enabled = song != null,
                    modifier = Modifier.size(40.dp).then(glassModifier(palette, radius = 20)),
                ) {
                    Icon(Icons.Rounded.OpenInFull, "Full Player", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                // Authentic animated Siri-style Voice Orb (shows spinning glow instantly when listening!)
                Box(
                    modifier = Modifier
                        .clickable(onClick = onMicTap),
                    contentAlignment = Alignment.Center,
                ) {
                    IsaiMLSiriOrbIcon(
                        active = voiceStatus.awakeListening,
                        size = 46.dp,
                    )
                }
            }
        }

        // Drag-Up / Swipe-Left-Right / Pinch-to-Zoom Artwork Thumbnail!
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .pointerInput(song?.videoId) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dragY.value < -65f && song != null) {
                                onOpenFullPlayer(FullPlayerRightMode.CONTROLS)
                            }
                            scope.launch { dragY.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
                        },
                        onDragCancel = { scope.launch { dragY.animateTo(0f, spring()) } },
                        onVerticalDrag = { _, d ->
                            val next = (dragY.value + d).coerceIn(-120f, 18f)
                            scope.launch { dragY.snapTo(next) }
                        },
                    )
                },
        ) {
            Box(
                modifier = Modifier
                    .size(134.dp)
                    .offset { IntOffset(dragX.value.roundToInt(), 0) }
                    .graphicsLayer { rotationZ = (dragX.value / 26f).coerceIn(-6f, 6f) }
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.glassHigh)
                    .border(0.95.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
                    .pointerInput(song?.videoId) {
                        detectTransformGestures { _, _, zoom, _ ->
                            if (zoom > 1.12f && song != null) {
                                onOpenFullPlayer(FullPlayerRightMode.CONTROLS)
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (dragX.value < -85f) onNext()
                                else if (dragX.value > 85f) onPrevious()
                                scope.launch { dragX.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
                            },
                            onDragCancel = { scope.launch { dragX.animateTo(0f, spring()) } },
                            onHorizontalDrag = { _, d -> scope.launch { dragX.snapTo((dragX.value + d).coerceIn(-140f, 140f)) } },
                        )
                    }
                    .clickable(enabled = song != null) { onOpenFullPlayer(FullPlayerRightMode.CONTROLS) },
                contentAlignment = Alignment.Center,
            ) {
                if (song?.thumbnailUrl != null) {
                    AsyncImage(model = song.thumbnailUrl, contentDescription = song.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Image(painter = painterResource(R.drawable.isaiml_note_mark), contentDescription = "ML Royal Home", modifier = Modifier.size(76.dp))
                }
            }
            Spacer(Modifier.height(9.dp))
            Text(
                text = song?.title ?: "ML Royal Home",
                fontFamily = SFProDisplay,
                color = palette.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.W800,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = song?.artist ?: "Tap or swipe up for full screen",
                fontFamily = SFProDisplay,
                color = palette.muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }

        // Scrubber
        Column(Modifier.fillMaxWidth()) {
            Slider(
                value = sliderPos,
                onValueChange = { scrubbing = true; scrubValue = it },
                onValueChangeFinished = { scrubbing = false; onSeekTo((scrubValue * durMs).toLong()) },
                enabled = song != null && durMs > 1L,
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.22f)),
                modifier = Modifier.height(22.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatMs(if (scrubbing) (scrubValue * durMs).toLong() else posMs), fontFamily = SFProDisplay, color = palette.muted, fontSize = 10.5.sp)
                Text(formatMs(playerState.durationMs), fontFamily = SFProDisplay, color = palette.muted, fontSize = 10.5.sp)
            }
        }

        // Clean Transport Controls: Download · Prev · Play/Pause · Next · Lyrics
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            IconButton(
                onClick = onDownloadCurrent,
                enabled = song != null && !isSaved && dlState !is DownloadState.Running,
                modifier = Modifier.size(42.dp).then(glassModifier(palette, radius = 21)),
            ) {
                when {
                    isSaved -> Icon(Icons.Rounded.CheckCircle, "Saved", tint = palette.green, modifier = Modifier.size(20.dp))
                    dlState is DownloadState.Running -> CircularProgressIndicator(progress = { dlState.fraction.coerceIn(0.05f, 1f) }, color = palette.accent, strokeWidth = 2.2.dp, modifier = Modifier.size(18.dp))
                    else -> Icon(Icons.Rounded.Download, "Download", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
            IconButton(
                onClick = onPrevious,
                modifier = Modifier.size(52.dp).then(glassModifier(palette, radius = 26)),
            ) { Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(31.dp)) }

            Box(
                modifier = Modifier
                    .size(66.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(palette.accent, palette.accentDeep)))
                    .border(1.dp, Color.White.copy(alpha = 0.40f), CircleShape)
                    .clickable(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center,
            ) {
                if (playerState.isLoading) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.6.dp, modifier = Modifier.size(26.dp))
                } else {
                    Icon(if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", tint = Color.White, modifier = Modifier.size(38.dp))
                }
            }

            IconButton(
                onClick = onNext,
                modifier = Modifier.size(52.dp).then(glassModifier(palette, radius = 26)),
            ) { Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(31.dp)) }

            IconButton(
                onClick = { onOpenFullPlayer(FullPlayerRightMode.LYRICS) },
                enabled = song != null,
                modifier = Modifier.size(42.dp).then(glassModifier(palette, radius = 21)),
            ) { Icon(Icons.Rounded.Lyrics, "Lyrics", tint = Color.White, modifier = Modifier.size(20.dp)) }
        }

        // Sleek Tap-to-Show Volume Pill (auto-hides slider after 3s — ZERO permanent clutter!)
        CarVolumeCapsule(palette = palette)
    }
}

/** Isolated tap-to-show Liquid-Glass volume pill so adjusting volume never lags Home shelves! */
@Composable
private fun CarVolumeCapsule(palette: CarPalette) {
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volPercent by remember {
        mutableIntStateOf((audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / maxVol).toInt())
    }
    var expanded by remember { mutableStateOf(false) }
    var lastTouchMs by remember { mutableStateOf(0L) }

    LaunchedEffect(Unit) {
        while (true) {
            volPercent = (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / maxVol).toInt()
            delay(700L)
        }
    }
    LaunchedEffect(expanded, lastTouchMs) {
        if (expanded) {
            delay(3_200L)
            if (System.currentTimeMillis() - lastTouchMs >= 3_000L) {
                expanded = false
            }
        }
    }
    fun setPct(pct: Int) {
        lastTouchMs = System.currentTimeMillis()
        val idx = (maxVol * (pct.coerceIn(0, 100) / 100f)).roundToInt()
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, idx, 0)
        volPercent = (idx * 100f / maxVol).toInt()
    }

    if (expanded) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f))
                .border(0.8.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { setPct(volPercent - 12) }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.AutoMirrored.Rounded.VolumeDown, "Vol Down", tint = Color.White, modifier = Modifier.size(19.dp))
            }
            Slider(
                value = volPercent / 100f,
                onValueChange = { setPct((it * 100f).toInt()) },
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.24f)),
                modifier = Modifier.weight(1f).height(20.dp),
            )
            IconButton(onClick = { setPct(volPercent + 12) }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.AutoMirrored.Rounded.VolumeUp, "Vol Up", tint = Color.White, modifier = Modifier.size(19.dp))
            }
            Text("$volPercent%", fontFamily = SFProDisplay, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.W800, modifier = Modifier.width(34.dp), textAlign = TextAlign.End)
        }
    } else {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f))
                .border(0.8.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                .clickable {
                    expanded = true
                    lastTouchMs = System.currentTimeMillis()
                }
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Rounded.VolumeUp, "Volume", tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Volume · $volPercent%", fontFamily = SFProDisplay, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.W700)
        }
    }
}

@Composable
private fun CarDownloadsPane(
    palette: CarPalette,
    downloads: List<Song>,
    currentSong: Song?,
    isOnline: Boolean,
    onRefresh: () -> Unit,
    onPlayFromList: (List<Song>, Int) -> Unit,
    onVoiceFilter: ((String?) -> Unit) -> Unit,
    onRequestDelete: (Song) -> Unit,
) {
    var filter by remember { mutableStateOf("") }
    val filtered = remember(downloads, filter) {
        if (filter.isBlank()) downloads
        else downloads.filter { it.title.contains(filter, ignoreCase = true) || it.artist.contains(filter, ignoreCase = true) }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(if (isOnline) "Saved Offline (${downloads.size})" else "Offline Mode · Saved (${downloads.size})", fontFamily = SFProDisplay, color = palette.text, fontSize = 21.sp, fontWeight = FontWeight.W800)
                Text("100% offline audio playback — zero internet needed", fontFamily = SFProDisplay, color = if (isOnline) palette.muted else palette.amber, fontSize = 11.5.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (downloads.isNotEmpty()) {
                    Button(
                        onClick = { onPlayFromList(downloads, 0) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play All", fontFamily = SFProDisplay, fontWeight = FontWeight.W700)
                    }
                }
                IconButton(onClick = onRefresh, modifier = Modifier.size(40.dp).then(glassModifier(palette, radius = 20))) {
                    Icon(Icons.Rounded.Refresh, "Reload", tint = palette.text)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                placeholder = { Text("Search saved offline songs…", fontFamily = SFProDisplay, color = palette.muted, fontSize = 12.5.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = palette.muted, modifier = Modifier.size(19.dp)) },
                trailingIcon = {
                    if (filter.isNotBlank()) {
                        IconButton(onClick = { filter = "" }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, "Clear", tint = palette.muted, modifier = Modifier.size(17.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                    focusedTextColor = palette.text,
                    unfocusedTextColor = palette.text,
                    focusedContainerColor = Color.White.copy(alpha = 0.08f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.06f),
                ),
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(palette.accent, palette.accentDeep)))
                    .border(0.9.dp, Color.White.copy(alpha = 0.34f), CircleShape)
                    .clickable {
                        onVoiceFilter { spoken ->
                            if (!spoken.isNullOrBlank()) filter = spoken
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Mic, "Search Saved by Voice", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.MusicNote, null, tint = palette.muted, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("No saved songs found", fontFamily = SFProDisplay, color = palette.text, fontSize = 17.sp, fontWeight = FontWeight.W700)
                }
            }
            return@Column
        }
        LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
            itemsIndexed(filtered, key = { idx, s -> "${s.localUri ?: s.videoId}_$idx" }) { idx, song ->
                val isCurrent = currentSong != null && ((song.localUri != null && song.localUri == currentSong.localUri) || song.videoId == currentSong.videoId)
                CarSongRow(palette, song, isCurrent, true, null, song.localUri != null && !song.videoId.startsWith("local:"), { onPlayFromList(filtered, idx) }, {}, { onRequestDelete(song) })
            }
        }
    }
}

@Composable
private fun CarSearchPane(
    palette: CarPalette,
    isOnline: Boolean,
    query: String,
    results: List<Song>,
    loading: Boolean,
    savedIds: Set<String>,
    activeDownloads: Map<String, DownloadState>,
    currentSongId: String?,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onDownloadAll: () -> Unit,
    onVoiceTap: () -> Unit,
    onPlayFromList: (List<Song>, Int) -> Unit,
    onDownload: (Song) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text(if (isOnline) "Search Tamil / Telugu on request…" else "Search saved offline…", fontFamily = SFProDisplay, color = palette.muted) },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = palette.accent) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.borderBottom, focusedTextColor = palette.text, unfocusedTextColor = palette.text, focusedContainerColor = palette.glass, unfocusedContainerColor = palette.glass),
                modifier = Modifier.weight(1f),
            )
            Button(onClick = { onSearch(query) }, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White), modifier = Modifier.height(50.dp)) {
                Text("Go", fontFamily = SFProDisplay, fontWeight = FontWeight.W700)
            }
            Box(modifier = Modifier.size(50.dp).then(glassModifier(palette, radius = 25, active = true)).clickable(onClick = onVoiceTap), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Mic, "Voice", tint = palette.accent, modifier = Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CarTamilCatalog.QUICK_VOICE_CHIPS.forEach { chip ->
                    Box(modifier = glassModifier(palette, radius = 999).clickable { onQueryChange(chip); onSearch(chip) }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Text(chip, fontFamily = SFProDisplay, color = palette.text, fontSize = 11.5.sp, fontWeight = FontWeight.W600)
                    }
                }
            }
            if (results.isNotEmpty() && isOnline) {
                Spacer(Modifier.width(8.dp))
                Row(modifier = glassModifier(palette, radius = 999).clickable(onClick = onDownloadAll).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Download, null, tint = palette.text, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save All", fontFamily = SFProDisplay, color = palette.text, fontSize = 11.sp, fontWeight = FontWeight.W600)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = palette.accent) }
            return@Column
        }
        if (results.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (query.isBlank()) "Tap Mic or pick a Tamil chip above" else "No Tamil/Telugu matches for \"$query\"", fontFamily = SFProDisplay, color = palette.muted, fontSize = 14.sp)
            }
            return@Column
        }
        LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
            itemsIndexed(results, key = { idx, s -> "${s.videoId}_$idx" }) { idx, song ->
                CarSongRow(palette, song, song.videoId == currentSongId, song.videoId in savedIds, activeDownloads[song.videoId], false, { onPlayFromList(results, idx) }, { onDownload(song) }, {})
            }
        }
    }
}

@Composable
private fun CarSongRow(
    palette: CarPalette,
    song: Song,
    isCurrent: Boolean,
    isSaved: Boolean,
    downloadState: DownloadState?,
    showDelete: Boolean,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(glassModifier(palette, radius = 16, active = isCurrent))
            .clickable(onClick = onPlay)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(model = song.thumbnailUrl, contentDescription = song.title, contentScale = ContentScale.Crop, modifier = Modifier.size(50.dp).clip(RoundedCornerShape(10.dp)).background(palette.glassHigh))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, fontFamily = SFProDisplay, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.W700, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, fontFamily = SFProDisplay, color = palette.muted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (isSaved) {
            Icon(Icons.Rounded.CloudDone, "Saved", tint = palette.green, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        } else {
            IconButton(onClick = onDownload, enabled = downloadState !is DownloadState.Running, modifier = Modifier.size(42.dp).then(glassModifier(palette, radius = 21))) {
                when (downloadState) {
                    is DownloadState.Running -> CircularProgressIndicator(progress = { downloadState.fraction.coerceIn(0.05f, 1f) }, color = palette.accent, strokeWidth = 2.2.dp, modifier = Modifier.size(18.dp))
                    else -> Icon(Icons.Rounded.Download, "Save", tint = palette.text, modifier = Modifier.size(19.dp))
                }
            }
            Spacer(Modifier.width(4.dp))
        }
        if (showDelete) {
            IconButton(onClick = onDelete, modifier = Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f))) {
                Icon(Icons.Rounded.DeleteOutline, "Delete", tint = palette.accent, modifier = Modifier.size(19.dp))
            }
        }
    }
}

@Composable
private fun CarSettingsPane(
    palette: CarPalette,
    hasMicPermission: Boolean,
    hasOverlayPermission: Boolean,
    mapsOverlayEnabled: Boolean,
    autoResumeLastSong: Boolean,
    voiceStatus: CarVoiceStatus,
    wakePhrase: String,
    allowBareHello: Boolean,
    alwaysListen: Boolean,
    ttsReply: Boolean,
    autoOffline: Boolean,
    duckForVoice: Boolean,
    allowTelugu: Boolean,
    leftStripPadDp: Int,
    bottomBarClearanceDp: Int,
    nightDimmer: Float,
    eqPreset: String,
    themeStyle: String,
    appIconColor: String,
    onSaveWakePhrase: (String) -> Unit,
    onToggleAllowBareHello: (Boolean) -> Unit,
    onToggleAlwaysListen: (Boolean) -> Unit,
    onToggleTtsReply: (Boolean) -> Unit,
    onToggleAutoOffline: (Boolean) -> Unit,
    onToggleDuckForVoice: (Boolean) -> Unit,
    onToggleAllowTelugu: (Boolean) -> Unit,
    onToggleAutoResumeLast: (Boolean) -> Unit,
    onToggleMapsOverlay: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onChangeLeftStripPad: (Int) -> Unit,
    onChangeBottomBarClearance: (Int) -> Unit,
    onChangeNightDimmer: (Float) -> Unit,
    onChangeEqPreset: (String) -> Unit,
    onChangeThemeStyle: (String) -> Unit,
    onChangeAppIconColor: (String) -> Unit,
    onTestInlineMic: () -> Unit,
    onTestSystemMic: () -> Unit,
) {
    var wakeDraft by remember(wakePhrase) { mutableStateOf(wakePhrase) }
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("ML Royal Home Settings", fontFamily = SFProDisplay, color = palette.text, fontSize = 21.sp, fontWeight = FontWeight.W800)
        Text("myTVS Smart Track AP-92 · Full Customization", fontFamily = SFProDisplay, color = palette.muted, fontSize = 11.5.sp)

        // Colored App Icon Picker (changes real home-screen launcher icon immediately!)
        Column(modifier = glassModifier(palette, radius = 20).fillMaxWidth().padding(13.dp)) {
            Text("App Icon Color", fontFamily = SFProDisplay, color = palette.text, fontSize = 14.5.sp, fontWeight = FontWeight.W700)
            Text("Changes the Isai ML Car icon on your myTVS home screen immediately.", fontFamily = SFProDisplay, color = palette.muted, fontSize = 11.5.sp)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    "red" to Color(0xFFFF375F),
                    "black" to Color(0xFF1C1C22),
                    "white" to Color(0xFFF5F5F7),
                    "purple" to Color(0xFFA855F7),
                    "blue" to Color(0xFF2563EB),
                    "gold" to Color(0xFFF5C96B),
                ).forEach { (key, swatch) ->
                    val selected = appIconColor == key
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable {
                            onChangeAppIconColor(key)
                            Toast.makeText(context, "App icon switched to ${key.uppercase()}!", Toast.LENGTH_SHORT).show()
                        },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(swatch)
                                .border(if (selected) 2.5.dp else 1.dp, if (selected) Color.White else Color.White.copy(alpha = 0.28f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = if (key == "white" || key == "gold") Color.Black else Color.White, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(key.replaceFirstChar { it.uppercase() }, fontFamily = SFProDisplay, color = Color.White, fontSize = 10.sp)
                    }
                }
            }
        }

        // Voice Wake Word & Diagnostic buttons
        Column(modifier = glassModifier(palette, radius = 20).fillMaxWidth().padding(13.dp)) {
            Text("Voice Control & Wake Word", fontFamily = SFProDisplay, color = palette.text, fontSize = 14.5.sp, fontWeight = FontWeight.W700)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = wakeDraft,
                    onValueChange = { wakeDraft = it },
                    placeholder = { Text("hello ml") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.borderBottom, focusedTextColor = palette.text, unfocusedTextColor = palette.text),
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { onSaveWakePhrase(wakeDraft); Toast.makeText(context, "Saved!", Toast.LENGTH_SHORT).show() }, colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White), modifier = Modifier.height(48.dp)) {
                    Text("Save", fontFamily = SFProDisplay, fontWeight = FontWeight.W700)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onTestInlineMic, colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White)) {
                    Text("Test Mic", fontFamily = SFProDisplay, fontWeight = FontWeight.W700)
                }
                OutlinedButton(onClick = onTestSystemMic) {
                    Text("Google Voice Dialog", fontFamily = SFProDisplay, color = Color.White)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(voiceStatus.statusText, fontFamily = SFProDisplay, color = if (voiceStatus.onDeviceOfflineAvailable) palette.green else palette.amber, fontSize = 11.sp)
        }

        // Studio Car EQ
        Column(modifier = glassModifier(palette, radius = 20).fillMaxWidth().padding(13.dp)) {
            Text("Studio Car Audio EQ", fontFamily = SFProDisplay, color = palette.text, fontSize = 14.5.sp, fontWeight = FontWeight.W700)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("BASS_BOOST" to "Deep Bass", "VOCAL" to "Vocal Clear", "LOUDNESS" to "Loudness", "ACOUSTIC" to "Warm Highway", "LATE_NIGHT" to "Night Soft", "FLAT" to "Studio Flat").forEach { (key, label) ->
                    Box(modifier = glassModifier(palette, radius = 999, active = eqPreset == key).clickable { onChangeEqPreset(key) }.padding(horizontal = 13.dp, vertical = 7.dp)) {
                        Text(label, fontFamily = SFProDisplay, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.W600)
                    }
                }
            }
        }

        // Theme Picker
        Column(modifier = glassModifier(palette, radius = 20).fillMaxWidth().padding(13.dp)) {
            Text("Dashboard Glass Theme", fontFamily = SFProDisplay, color = palette.text, fontSize = 14.5.sp, fontWeight = FontWeight.W700)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("obsidian_glass" to "Obsidian Glass", "crimson_royal" to "Crimson Royal", "midnight_gold" to "Midnight Gold").forEach { (key, label) ->
                    Box(modifier = glassModifier(palette, radius = 999, active = themeStyle == key).clickable { onChangeThemeStyle(key) }.padding(horizontal = 13.dp, vertical = 7.dp)) {
                        Text(label, fontFamily = SFProDisplay, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.W600)
                    }
                }
            }
        }

        // myTVS AP-92 Screen Safe Margin Sliders!
        Column(modifier = glassModifier(palette, radius = 20).fillMaxWidth().padding(13.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Bottom Bar Clearance (myTVS Power/Home Bar)", fontFamily = SFProDisplay, color = palette.text, fontSize = 13.sp, fontWeight = FontWeight.W600)
                Text("${bottomBarClearanceDp}dp", fontFamily = SFProDisplay, color = palette.accent, fontWeight = FontWeight.W700)
            }
            Slider(value = bottomBarClearanceDp.toFloat(), onValueChange = { onChangeBottomBarClearance(it.toInt()) }, valueRange = 0f..96f, colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = palette.accent))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Left Bezel Safe Space", fontFamily = SFProDisplay, color = palette.text, fontSize = 13.sp, fontWeight = FontWeight.W600)
                Text("${leftStripPadDp}dp", fontFamily = SFProDisplay, color = palette.accent, fontWeight = FontWeight.W700)
            }
            Slider(value = leftStripPadDp.toFloat(), onValueChange = { onChangeLeftStripPad(it.toInt()) }, valueRange = 0f..48f, colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = palette.accent))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Night Driving Dimmer", fontFamily = SFProDisplay, color = palette.text, fontSize = 13.sp, fontWeight = FontWeight.W600)
                Text("${(nightDimmer * 100).roundToInt()}%", fontFamily = SFProDisplay, color = palette.accent, fontWeight = FontWeight.W700)
            }
            Slider(value = nightDimmer, onValueChange = onChangeNightDimmer, valueRange = 0f..0.45f, colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = palette.accent))
        }

        // Floating Control Over Google Maps!
        Column(modifier = glassModifier(palette, radius = 20).fillMaxWidth().padding(13.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Layers, null, tint = if (hasOverlayPermission) palette.green else palette.amber, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Floating Bubble Over Google Maps", fontFamily = SFProDisplay, color = palette.text, fontSize = 14.5.sp, fontWeight = FontWeight.W700)
                        Text(
                            if (hasOverlayPermission) "Ready — draggable ML pill appears over Maps!"
                            else "Tap button below once to allow floating pill over Maps.",
                            fontFamily = SFProDisplay,
                            color = if (hasOverlayPermission) palette.green else palette.amber,
                            fontSize = 11.sp,
                        )
                    }
                }
                if (!hasOverlayPermission) {
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onRequestOverlayPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                        shape = CircleShape,
                    ) { Text("Allow", fontFamily = SFProDisplay, fontWeight = FontWeight.W700) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth().clickable { onToggleMapsOverlay(!mapsOverlayEnabled) }, verticalAlignment = Alignment.CenterVertically) {
                Text("Show floating ML Car bubble when leaving app", fontFamily = SFProDisplay, color = palette.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Switch(checked = mapsOverlayEnabled, onCheckedChange = onToggleMapsOverlay, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accent))
            }
        }

        CarSettingToggle(palette, "Auto-Resume Last Song on Launch", "Automatically continues your last song when car starts.", autoResumeLastSong, onToggleAutoResumeLast)
        CarSettingToggle(palette, "Allow Telugu Only on Request", "Default strictly Tamil. Zero Hindi / English ever.", allowTelugu, onToggleAllowTelugu)
        CarSettingToggle(palette, "Auto-Open Saved When Offline", "Opens Saved songs immediately without internet.", autoOffline, onToggleAutoOffline)
        CarSettingToggle(palette, "Hands-Free Wake Word (Optional)", "OFF by default (Manual top-right Mic ONLY, zero beeps!).", alwaysListen, onToggleAlwaysListen)
        CarSettingToggle(palette, "Wake with bare \"Hello\"", "Used only if Hands-Free Wake Word is turned ON.", allowBareHello, onToggleAllowBareHello)
        CarSettingToggle(palette, "Duck Music While Listening", "Lowers music gently during voice commands.", duckForVoice, onToggleDuckForVoice)
        CarSettingToggle(palette, "Voice Reply Confirmation", "Brief spoken reply after commands (OFF by default).", ttsReply, onToggleTtsReply)
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun CarSettingToggle(palette: CarPalette, title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = glassModifier(palette, radius = 16).fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(horizontal = 13.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontFamily = SFProDisplay, color = palette.text, fontSize = 13.5.sp, fontWeight = FontWeight.W700)
            Text(subtitle, fontFamily = SFProDisplay, color = palette.muted, fontSize = 11.sp)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accent))
    }
}

@Composable
private fun OfflineCalloutCard(palette: CarPalette, onJumpDownloads: () -> Unit) {
    Box(modifier = glassModifier(palette, radius = 24).fillMaxSize().padding(22.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.WifiOff, null, tint = palette.amber, modifier = Modifier.size(50.dp))
            Spacer(Modifier.height(10.dp))
            Text("No Internet Connection", fontFamily = SFProDisplay, color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.W800)
            Spacer(Modifier.height(6.dp))
            Text("All saved Tamil songs are ready to play offline.", fontFamily = SFProDisplay, color = palette.muted, fontSize = 13.5.sp)
            Spacer(Modifier.height(14.dp))
            Button(onClick = onJumpDownloads, colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White), shape = CircleShape) {
                Text("Open Saved Songs", fontFamily = SFProDisplay, fontWeight = FontWeight.W700)
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L)
    return "${total / 60L}:${(total % 60L).toString().padStart(2, '0')}"
}
