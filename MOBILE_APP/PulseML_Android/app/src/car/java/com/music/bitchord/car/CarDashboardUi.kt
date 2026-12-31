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
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OndemandVideo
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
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
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.download.DownloadState
import com.music.bitchord.playback.PlayerState
import com.music.bitchord.ui.theme.SFProDisplay
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class CarTab(val label: String) {
    HOME("Home"),
    DEVOTIONAL("Devotional"),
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
    val muted: Color = Color(0xFFAEAEB6),
    val borderTop: Color = Color.White.copy(alpha = 0.24f),
    val borderBottom: Color = Color.White.copy(alpha = 0.06f),
)

private fun carPaletteFor(themeStyle: String): CarPalette = when (themeStyle) {
    "crimson_royal" -> CarPalette(
        bgTop = Color(0xFF1E080F),
        bgBottom = Color(0xFF080305),
        glass = Color.White.copy(alpha = 0.07f),
        glassHigh = Color.White.copy(alpha = 0.13f),
        accent = Color(0xFFFF375F),
        accentDeep = Color(0xFFD91440),
    )
    "midnight_gold" -> CarPalette(
        bgTop = Color(0xFF14110B),
        bgBottom = Color(0xFF060503),
        glass = Color.White.copy(alpha = 0.065f),
        glassHigh = Color.White.copy(alpha = 0.12f),
        accent = Color(0xFFF5C96B),
        accentDeep = Color(0xFFC9962B),
    )
    else -> CarPalette(
        bgTop = Color(0xFF120C10),
        bgBottom = Color(0xFF050507),
        glass = Color.White.copy(alpha = 0.07f),
        glassHigh = Color.White.copy(alpha = 0.12f),
        accent = Color(0xFFFF375F),
        accentDeep = Color(0xFFE11D48),
    )
}

private fun glassModifier(palette: CarPalette, radius: Int = 24, active: Boolean = false): Modifier =
    Modifier
        .clip(RoundedCornerShape(radius.dp))
        .background(if (active) palette.accent.copy(alpha = 0.20f) else palette.glass)
        .border(
            width = if (active) 1.1.dp else 0.8.dp,
            brush = Brush.verticalGradient(
                if (active) listOf(palette.accent.copy(alpha = 0.78f), palette.accent.copy(alpha = 0.22f))
                else listOf(palette.borderTop, palette.borderBottom),
            ),
            shape = RoundedCornerShape(radius.dp),
        )

@Composable
fun CarDashboardScreen(
    activeTab: CarTab,
    onSelectTab: (CarTab) -> Unit,
    isOnline: Boolean,
    playerState: PlayerState,
    voiceStatus: CarVoiceStatus,
    shelves: Map<String, List<Song>>,
    shelvesLoading: Boolean,
    devotionalShelves: Map<String, List<Song>>,
    devotionalLoading: Boolean,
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
    onRefreshDownloads: () -> Unit,
    onPlayFromList: (List<Song>, Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onDownloadBulk: (List<Song>, String) -> Unit,
    onDeleteDownload: (Song) -> Unit,
    onOpenVideo: () -> Unit,
    onOpenMaps: () -> Unit,
    onRequestMicAndStartVoice: () -> Unit,
    onTriggerVoiceNow: () -> Unit,
    onToggleVoicePause: () -> Unit,
    hasMicPermission: Boolean,
    wakePhrase: String,
    allowBareHello: Boolean,
    alwaysListen: Boolean,
    ttsReply: Boolean,
    autoOffline: Boolean,
    duckForVoice: Boolean,
    allowTelugu: Boolean,
    leftStripPadDp: Int,
    nightDimmer: Float,
    eqPreset: String,
    themeStyle: String,
    onSaveWakePhrase: (String) -> Unit,
    onToggleAllowBareHello: (Boolean) -> Unit,
    onToggleAlwaysListen: (Boolean) -> Unit,
    onToggleTtsReply: (Boolean) -> Unit,
    onToggleAutoOffline: (Boolean) -> Unit,
    onToggleDuckForVoice: (Boolean) -> Unit,
    onToggleAllowTelugu: (Boolean) -> Unit,
    onChangeLeftStripPad: (Int) -> Unit,
    onChangeNightDimmer: (Float) -> Unit,
    onChangeEqPreset: (String) -> Unit,
    onChangeThemeStyle: (String) -> Unit,
) {
    val context = LocalContext.current
    val palette = remember(themeStyle) { carPaletteFor(themeStyle) }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volPercent by remember {
        mutableIntStateOf((audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / maxVol).toInt())
    }
    var confirmDeleteSong by remember { mutableStateOf<Song?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            volPercent = (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / maxVol).toInt()
            delay(450L)
        }
    }

    fun setVolumePct(pct: Int) {
        val clamped = pct.coerceIn(0, 100)
        val idx = (maxVol * (clamped / 100f)).roundToInt()
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, idx, 0)
        volPercent = (idx * 100f / maxVol).toInt()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.bgTop, palette.bgBottom))),
    ) {
        // Dynamic ambient artwork-matched Liquid-Glass backdrop wash (zero dots, pure studio glow!)
        playerState.song?.thumbnailUrl?.let { artUrl ->
            AsyncImage(
                model = artUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(46.dp)
                    .alpha(0.24f),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.56f),
                            palette.bgBottom.copy(alpha = 0.72f),
                        ),
                    ),
                ),
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = leftStripPadDp.dp, top = 12.dp, bottom = 12.dp, end = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // ---- 1. Left Frosted Liquid-Glass Rail ("LM CAR", Devotional, Google Maps Pin) ----
            CarNavRail(
                palette = palette,
                activeTab = activeTab,
                downloadsCount = downloads.size,
                isOnline = isOnline,
                onSelectTab = onSelectTab,
                onOpenMaps = onOpenMaps,
                modifier = Modifier
                    .width(92.dp)
                    .fillMaxHeight(),
            )

            // ---- 2. Center Content Pane ----
            Box(
                modifier = Modifier
                    .weight(1.36f)
                    .fillMaxHeight()
                    .padding(horizontal = 2.dp, vertical = 2.dp),
            ) {
                when (activeTab) {
                    CarTab.HOME -> CarShelvesPane(
                        palette = palette,
                        headerTitle = "LM Royal Home",
                        headerSubtitle = "Evergreen Tamil · 80s · 90s · 2000s · Say \"$wakePhrase\"",
                        chips = CarTamilCatalog.QUICK_VOICE_CHIPS,
                        specs = CarTamilCatalog.SHELVES,
                        shelves = shelves,
                        loading = shelvesLoading,
                        isOnline = isOnline,
                        currentSongId = playerState.song?.videoId,
                        savedIds = savedIds,
                        activeDownloads = activeDownloads,
                        isDevotional = false,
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
                        headerTitle = "Devotional · தமிழ் பக்தி",
                        headerSubtitle = "Murugan · Vinayagar · Venkatesa Perumal · Amman · Shiva",
                        chips = CarTamilCatalog.DEVOTIONAL_QUICK_CHIPS,
                        specs = CarTamilCatalog.DEVOTIONAL_SHELVES,
                        shelves = devotionalShelves,
                        loading = devotionalLoading,
                        isOnline = isOnline,
                        currentSongId = playerState.song?.videoId,
                        savedIds = savedIds,
                        activeDownloads = activeDownloads,
                        isDevotional = true,
                        onRefresh = onRefreshDevotional,
                        onJumpDownloads = { onSelectTab(CarTab.DOWNLOADS) },
                        onPlayFromList = onPlayFromList,
                        onDownload = onDownloadSong,
                        onDownloadBulk = onDownloadBulk,
                        onChipTap = { chip ->
                            val q = "$chip tamil devotional songs"
                            onSearchQueryChange(q)
                            onRunSearch(q)
                            onSelectTab(CarTab.SEARCH)
                        },
                    )
                    CarTab.DOWNLOADS -> CarDownloadsPane(
                        palette = palette,
                        downloads = downloads,
                        currentSong = playerState.song,
                        wakePhrase = wakePhrase,
                        isOnline = isOnline,
                        onRefresh = onRefreshDownloads,
                        onPlayFromList = onPlayFromList,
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
                        onVoiceTap = {
                            if (hasMicPermission) onTriggerVoiceNow() else onRequestMicAndStartVoice()
                        },
                        onPlayFromList = onPlayFromList,
                        onDownload = onDownloadSong,
                    )
                    CarTab.SETTINGS -> CarSettingsPane(
                        palette = palette,
                        hasMicPermission = hasMicPermission,
                        voiceStatus = voiceStatus,
                        isOnline = isOnline,
                        wakePhrase = wakePhrase,
                        allowBareHello = allowBareHello,
                        alwaysListen = alwaysListen,
                        ttsReply = ttsReply,
                        autoOffline = autoOffline,
                        duckForVoice = duckForVoice,
                        allowTelugu = allowTelugu,
                        leftStripPadDp = leftStripPadDp,
                        nightDimmer = nightDimmer,
                        eqPreset = eqPreset,
                        themeStyle = themeStyle,
                        onSaveWakePhrase = onSaveWakePhrase,
                        onToggleAllowBareHello = onToggleAllowBareHello,
                        onToggleAlwaysListen = onToggleAlwaysListen,
                        onToggleTtsReply = onToggleTtsReply,
                        onToggleAutoOffline = onToggleAutoOffline,
                        onToggleDuckForVoice = onToggleDuckForVoice,
                        onToggleAllowTelugu = onToggleAllowTelugu,
                        onChangeLeftStripPad = onChangeLeftStripPad,
                        onChangeNightDimmer = onChangeNightDimmer,
                        onChangeEqPreset = onChangeEqPreset,
                        onChangeThemeStyle = onChangeThemeStyle,
                        onGrantMic = onRequestMicAndStartVoice,
                        onTestMic = onTriggerVoiceNow,
                    )
                }
            }

            // ---- 3. Persistent Right Liquid-Glass Now-Playing Deck ----
            CarNowPlayingDeck(
                palette = palette,
                playerState = playerState,
                isOnline = isOnline,
                voiceStatus = voiceStatus,
                hasMicPermission = hasMicPermission,
                wakePhrase = wakePhrase,
                savedIds = savedIds,
                activeDownloads = activeDownloads,
                volumePercent = volPercent,
                onTogglePlayPause = onTogglePlayPause,
                onNext = onNext,
                onPrevious = onPrevious,
                onSeekTo = onSeekTo,
                onDownloadCurrent = { playerState.song?.let(onDownloadSong) },
                onOpenVideo = onOpenVideo,
                onVolumeChange = ::setVolumePct,
                onVolumeStep = { delta -> setVolumePct(volPercent + delta) },
                onMicTap = {
                    if (!hasMicPermission) onRequestMicAndStartVoice()
                    else if (voiceStatus.pausedByUser) onToggleVoicePause()
                    else onTriggerVoiceNow()
                },
                onToggleVoicePause = {
                    if (hasMicPermission) onToggleVoicePause()
                },
                modifier = Modifier
                    .weight(1.02f)
                    .fillMaxHeight(),
            )
        }

        // Optional Night-Driving Screen Dimmer (protects eyes on dark highways!)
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
            title = {
                Text("Remove offline song?", fontFamily = SFProDisplay, color = palette.text, fontWeight = FontWeight.Bold)
            },
            text = {
                Text("Delete \"${song.title}\" from Saved?", fontFamily = SFProDisplay, color = palette.muted)
            },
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
    activeTab: CarTab,
    downloadsCount: Int,
    isOnline: Boolean,
    onSelectTab: (CarTab) -> Unit,
    onOpenMaps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .then(glassModifier(palette, radius = 26))
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Brand mark: "LM CAR" cleanly underneath white note mark
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(R.drawable.isaiml_white_note),
                contentDescription = "LM CAR",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(32.dp),
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "LM CAR",
                fontFamily = SFProDisplay,
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.W800,
                letterSpacing = 1.2.sp,
            )
        }

        // Primary Tabs (with dedicated golden Devotional tab right beside Home!)
        Column(verticalArrangement = Arrangement.spacedBy(5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            CarTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val bg by animateColorAsState(
                    targetValue = when {
                        selected && tab == CarTab.DEVOTIONAL -> palette.gold.copy(alpha = 0.24f)
                        selected -> palette.accent.copy(alpha = 0.88f)
                        else -> Color.Transparent
                    },
                    label = "tabBg",
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(bg)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 8.dp),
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
                            CarTab.DOWNLOADS -> Icons.Rounded.DownloadDone
                            CarTab.SEARCH -> Icons.Rounded.Search
                            CarTab.SETTINGS -> Icons.Rounded.Settings
                            CarTab.DEVOTIONAL -> Icons.Rounded.Home
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.label,
                            tint = if (selected) Color.White else palette.muted,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (tab == CarTab.DOWNLOADS && downloadsCount > 0) "$downloadsCount Saved" else tab.label,
                        fontFamily = SFProDisplay,
                        color = when {
                            selected && tab == CarTab.DEVOTIONAL -> palette.gold
                            selected -> Color.White
                            else -> palette.muted
                        },
                        fontSize = 9.5.sp,
                        fontWeight = if (selected) FontWeight.W700 else FontWeight.W500,
                        maxLines = 1,
                    )
                }
            }
        }

        // Authentic 2026/2027 Google Maps 4-color teardrop Pin icon + subtle Wi-Fi dot
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenMaps)
                    .padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_google_maps_pin),
                    contentDescription = "Google Maps",
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Maps",
                    fontFamily = SFProDisplay,
                    color = Color.White,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.W600,
                )
            }
            Icon(
                imageVector = if (isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                contentDescription = if (isOnline) "Online" else "Offline",
                tint = if (isOnline) Color.White.copy(alpha = 0.80f) else palette.amber,
                modifier = Modifier.size(16.dp),
            )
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
    isOnline: Boolean,
    currentSongId: String?,
    savedIds: Set<String>,
    activeDownloads: Map<String, DownloadState>,
    isDevotional: Boolean,
    onRefresh: () -> Unit,
    onJumpDownloads: () -> Unit,
    onPlayFromList: (List<Song>, Int) -> Unit,
    onDownload: (Song) -> Unit,
    onDownloadBulk: (List<Song>, String) -> Unit,
    onChipTap: (String) -> Unit,
) {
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
                    fontSize = 23.sp,
                    fontWeight = FontWeight.W800,
                    letterSpacing = (-0.5).sp,
                )
                Text(
                    text = headerSubtitle,
                    fontFamily = SFProDisplay,
                    color = palette.muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.size(44.dp).then(glassModifier(palette, radius = 22)),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = palette.text, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            chips.forEach { chip ->
                Box(
                    modifier = glassModifier(palette, radius = 999)
                        .clickable { onChipTap(chip) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = chip,
                        fontFamily = SFProDisplay,
                        color = if (isDevotional) palette.gold else palette.text,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.W600,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        if (!isOnline) {
            OfflineCalloutCard(palette = palette, onJumpDownloads = onJumpDownloads)
            return@Column
        }

        if (loading && shelves.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = if (isDevotional) palette.gold else palette.accent)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (isDevotional) "Loading Tamil Devotional Songs…" else "Loading Tamil Evergreen Classics…",
                        fontFamily = SFProDisplay,
                        color = palette.muted,
                        fontSize = 14.sp,
                    )
                }
            }
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            items(specs, key = { it.id }) { spec ->
                val tracks = shelves[spec.id].orEmpty()
                if (tracks.isNotEmpty()) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = spec.title,
                                    fontFamily = SFProDisplay,
                                    color = palette.text,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.W700,
                                )
                                Text(
                                    text = spec.subtitle,
                                    fontFamily = SFProDisplay,
                                    color = palette.muted,
                                    fontSize = 11.5.sp,
                                )
                            }
                            // One-tap Bulk Download All for highway trips!
                            Row(
                                modifier = glassModifier(palette, radius = 999)
                                    .clickable { onDownloadBulk(tracks, spec.title) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Download, null, tint = palette.text, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Save All",
                                    fontFamily = SFProDisplay,
                                    color = palette.text,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.W600,
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(tracks, key = { idx, s -> "${spec.id}_${s.videoId}_$idx" }) { idx, song ->
                                CarSongCard(
                                    palette = palette,
                                    song = song,
                                    isCurrent = song.videoId == currentSongId,
                                    isSaved = song.videoId in savedIds,
                                    downloadState = activeDownloads[song.videoId],
                                    onPlay = { onPlayFromList(tracks, idx) },
                                    onDownload = { onDownload(song) },
                                )
                            }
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
    downloadState: DownloadState?,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(156.dp)
            .then(glassModifier(palette, radius = 20, active = isCurrent))
            .clickable(onClick = onPlay)
            .padding(9.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(palette.glassHigh),
        ) {
            AsyncImage(
                model = song.thumbnailUrl,
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.62f))
                    .border(0.6.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                    .clickable(enabled = !isSaved && downloadState !is DownloadState.Running) { onDownload() },
                contentAlignment = Alignment.Center,
            ) {
                when {
                    isSaved -> Icon(Icons.Rounded.CheckCircle, null, tint = palette.green, modifier = Modifier.size(18.dp))
                    downloadState is DownloadState.Running -> CircularProgressIndicator(
                        progress = { downloadState.fraction.coerceIn(0.05f, 1f) },
                        color = palette.accent,
                        strokeWidth = 2.4.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    downloadState is DownloadState.Queued -> CircularProgressIndicator(
                        color = palette.amber,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                    else -> Icon(Icons.Rounded.Download, null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = song.title,
            fontFamily = SFProDisplay,
            color = palette.text,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.W700,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = song.artist,
            fontFamily = SFProDisplay,
            color = palette.muted,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CarDownloadsPane(
    palette: CarPalette,
    downloads: List<Song>,
    currentSong: Song?,
    wakePhrase: String,
    isOnline: Boolean,
    onRefresh: () -> Unit,
    onPlayFromList: (List<Song>, Int) -> Unit,
    onRequestDelete: (Song) -> Unit,
) {
    var filter by remember { mutableStateOf("") }
    val filtered = remember(downloads, filter) {
        if (filter.isBlank()) downloads
        else downloads.filter {
            it.title.contains(filter, ignoreCase = true) ||
                it.artist.contains(filter, ignoreCase = true)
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
                    text = if (isOnline) "Saved Offline (${downloads.size})" else "Offline Mode · Saved (${downloads.size})",
                    fontFamily = SFProDisplay,
                    color = palette.text,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.W800,
                )
                Text(
                    text = "Say \"$wakePhrase\" + song name for instant offline playback",
                    fontFamily = SFProDisplay,
                    color = if (isOnline) palette.muted else palette.amber,
                    fontSize = 12.sp,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (downloads.isNotEmpty()) {
                    Button(
                        onClick = { onPlayFromList(downloads, 0) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play All", fontFamily = SFProDisplay, fontWeight = FontWeight.W700)
                    }
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(44.dp).then(glassModifier(palette, radius = 22)),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = palette.text)
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = filter,
            onValueChange = { filter = it },
            placeholder = { Text("Filter saved songs…", fontFamily = SFProDisplay, color = palette.muted) },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = palette.muted) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = palette.borderBottom,
                focusedTextColor = palette.text,
                unfocusedTextColor = palette.text,
                focusedContainerColor = palette.glass,
                unfocusedContainerColor = palette.glass,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.MusicNote, null, tint = palette.muted, modifier = Modifier.size(54.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (downloads.isEmpty()) "No offline songs saved yet" else "No matching songs",
                        fontFamily = SFProDisplay,
                        color = palette.text,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.W700,
                    )
                    Text(
                        text = "Tap Download on any song or \"Save All\" on any Tamil shelf.",
                        fontFamily = SFProDisplay,
                        color = palette.muted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            itemsIndexed(filtered, key = { idx, s -> "${s.localUri ?: s.videoId}_$idx" }) { idx, song ->
                val isCurrent = currentSong != null &&
                    ((song.localUri != null && song.localUri == currentSong.localUri) || song.videoId == currentSong.videoId)
                CarSongRow(
                    palette = palette,
                    song = song,
                    isCurrent = isCurrent,
                    isSaved = true,
                    downloadState = null,
                    showDelete = song.localUri != null && !song.videoId.startsWith("local:"),
                    onPlay = { onPlayFromList(filtered, idx) },
                    onDownload = {},
                    onDelete = { onRequestDelete(song) },
                )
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        if (isOnline) "Search Tamil / Telugu on request…" else "Search saved offline songs…",
                        fontFamily = SFProDisplay,
                        color = palette.muted,
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = palette.accent) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.borderBottom,
                    focusedTextColor = palette.text,
                    unfocusedTextColor = palette.text,
                    focusedContainerColor = palette.glass,
                    unfocusedContainerColor = palette.glass,
                ),
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = { onSearch(query) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                modifier = Modifier.height(52.dp),
            ) {
                Text("Go", fontFamily = SFProDisplay, fontWeight = FontWeight.W700, fontSize = 15.sp)
            }
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .then(glassModifier(palette, radius = 26, active = true))
                    .clickable(onClick = onVoiceTap),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = "Voice", tint = palette.accent, modifier = Modifier.size(26.dp))
            }
        }
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CarTamilCatalog.QUICK_VOICE_CHIPS.forEach { chip ->
                    Box(
                        modifier = glassModifier(palette, radius = 999)
                            .clickable {
                                onQueryChange(chip)
                                onSearch(chip)
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(chip, fontFamily = SFProDisplay, color = palette.text, fontSize = 12.sp, fontWeight = FontWeight.W600)
                    }
                }
            }
            if (results.isNotEmpty() && isOnline) {
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = glassModifier(palette, radius = 999)
                        .clickable(onClick = onDownloadAll)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Download, null, tint = palette.text, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save All", fontFamily = SFProDisplay, color = palette.text, fontSize = 11.5.sp, fontWeight = FontWeight.W600)
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.accent)
            }
            return@Column
        }
        if (results.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (query.isBlank()) "Say \"Hello ML\" or tap any Tamil chip above"
                    else "No Tamil/Telugu matches for \"$query\"",
                    fontFamily = SFProDisplay,
                    color = palette.muted,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                )
            }
            return@Column
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            itemsIndexed(results, key = { idx, s -> "${s.videoId}_$idx" }) { idx, song ->
                CarSongRow(
                    palette = palette,
                    song = song,
                    isCurrent = song.videoId == currentSongId,
                    isSaved = song.videoId in savedIds,
                    downloadState = activeDownloads[song.videoId],
                    showDelete = false,
                    onPlay = { onPlayFromList(results, idx) },
                    onDownload = { onDownload(song) },
                    onDelete = {},
                )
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
            .then(glassModifier(palette, radius = 18, active = isCurrent))
            .clickable(onClick = onPlay)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = song.thumbnailUrl,
            contentDescription = song.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(palette.glassHigh),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = song.title,
                fontFamily = SFProDisplay,
                color = if (isCurrent) Color.White else palette.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.W700,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist,
                fontFamily = SFProDisplay,
                color = palette.muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isSaved) {
            Icon(Icons.Rounded.CloudDone, contentDescription = "Saved", tint = palette.green, modifier = Modifier.size(21.dp))
            Spacer(Modifier.width(8.dp))
        } else {
            IconButton(
                onClick = onDownload,
                enabled = downloadState !is DownloadState.Running,
                modifier = Modifier.size(46.dp).then(glassModifier(palette, radius = 23)),
            ) {
                when (downloadState) {
                    is DownloadState.Running -> CircularProgressIndicator(
                        progress = { downloadState.fraction.coerceIn(0.05f, 1f) },
                        color = palette.accent,
                        strokeWidth = 2.4.dp,
                        modifier = Modifier.size(20.dp),
                    )
                    is DownloadState.Queued -> CircularProgressIndicator(
                        color = palette.amber,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    else -> Icon(Icons.Rounded.Download, contentDescription = "Download", tint = palette.text)
                }
            }
            Spacer(Modifier.width(6.dp))
        }
        if (showDelete) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f)),
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = palette.accent)
            }
        }
    }
}

@Composable
private fun CarNowPlayingDeck(
    palette: CarPalette,
    playerState: PlayerState,
    isOnline: Boolean,
    voiceStatus: CarVoiceStatus,
    hasMicPermission: Boolean,
    wakePhrase: String,
    savedIds: Set<String>,
    activeDownloads: Map<String, DownloadState>,
    volumePercent: Int,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onDownloadCurrent: () -> Unit,
    onOpenVideo: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onVolumeStep: (Int) -> Unit,
    onMicTap: () -> Unit,
    onToggleVoicePause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val song = playerState.song
    val isSaved = song != null && (song.localUri != null || song.videoId in savedIds)
    val dlState = song?.videoId?.let { activeDownloads[it] }

    var scrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }
    val posMs = playerState.position.positionMs
    val durMs = playerState.durationMs.coerceAtLeast(1L)
    val sliderPos = if (scrubbing) scrubValue else (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)

    // Swipe Thumbnail Left/Right -> Next / Previous Song!
    val scope = rememberCoroutineScope()
    val dragX = remember { Animatable(0f) }

    val inf = rememberInfiniteTransition(label = "micOrb")
    val micPulse by inf.animateFloat(
        initialValue = 1f,
        targetValue = 1.10f,
        animationSpec = infiniteRepeatable(tween(750, easing = LinearEasing), RepeatMode.Reverse),
        label = "scale",
    )

    Column(
        modifier = modifier
            .then(glassModifier(palette, radius = 30))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Top Row: Minimal authentic Wi-Fi pill + BIG prominent Mic Button!
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.09f))
                    .border(0.7.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                    contentDescription = null,
                    tint = if (isOnline) Color.White else palette.amber,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isOnline) "Online" else "Offline",
                    fontFamily = SFProDisplay,
                    color = if (isOnline) Color.White.copy(alpha = 0.90f) else palette.amber,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.W600,
                )
            }

            // BIG Drive-Safe Prominent Mic Pill ("Enable Mic" / "Hello ML" / Listening!)
            Row(
                modifier = Modifier
                    .scale(if (voiceStatus.awakeListening) micPulse else 1f)
                    .clip(CircleShape)
                    .background(
                        if (voiceStatus.awakeListening) Brush.horizontalGradient(listOf(palette.accent, palette.accentDeep))
                        else Brush.horizontalGradient(listOf(palette.accent.copy(alpha = 0.28f), Color.White.copy(alpha = 0.14f))),
                    )
                    .border(1.dp, palette.accent.copy(alpha = 0.78f), CircleShape)
                    .clickable(onClick = onMicTap)
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (voiceStatus.pausedByUser || !hasMicPermission) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = "Voice Mic",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = when {
                        !hasMicPermission -> "Enable Mic"
                        voiceStatus.pausedByUser -> "Tap to Speak"
                        voiceStatus.awakeListening -> "Listening…"
                        else -> "Speak"
                    },
                    fontFamily = SFProDisplay,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.W700,
                )
            }
        }

        // Swipeable Album Artwork (Swipe Left = Next, Swipe Right = Previous!)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(152.dp)
                    .offset { IntOffset(dragX.value.roundToInt(), 0) }
                    .graphicsLayer { rotationZ = (dragX.value / 28f).coerceIn(-6f, 6f) }
                    .clip(RoundedCornerShape(26.dp))
                    .background(palette.glassHigh)
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(26.dp))
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                val dx = dragX.value
                                if (dx < -95f) onNext()
                                else if (dx > 95f) onPrevious()
                                scope.launch { dragX.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
                            },
                            onDragCancel = {
                                scope.launch { dragX.animateTo(0f, spring()) }
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                scope.launch { dragX.snapTo((dragX.value + dragAmount).coerceIn(-160f, 160f)) }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (song?.thumbnailUrl != null) {
                    AsyncImage(
                        model = song.thumbnailUrl,
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Image(
                        painter = painterResource(R.drawable.isaiml_note_mark),
                        contentDescription = "LM Royal Home",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(86.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = song?.title ?: "LM Royal Home",
                fontFamily = SFProDisplay,
                color = palette.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.W800,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = song?.artist ?: "Swipe art to skip · Say \"$wakePhrase\"",
                fontFamily = SFProDisplay,
                color = palette.muted,
                fontSize = 12.5.sp,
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
                onValueChangeFinished = {
                    scrubbing = false
                    onSeekTo((scrubValue * durMs).toLong())
                },
                enabled = song != null && durMs > 1L,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = palette.accent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.20f),
                ),
                modifier = Modifier.height(24.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatMs(if (scrubbing) (scrubValue * durMs).toLong() else posMs), fontFamily = SFProDisplay, color = palette.muted, fontSize = 11.sp)
                Text(formatMs(playerState.durationMs), fontFamily = SFProDisplay, color = palette.muted, fontSize = 11.sp)
            }
        }

        // Mobile-Quality Drive-Safe Transport Row + Easy 1-Tap Save + Full-Screen HD Video!
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            // 1-Tap Download Song Button RIGHT inside Now Playing!
            IconButton(
                onClick = onDownloadCurrent,
                enabled = song != null && !isSaved && dlState !is DownloadState.Running,
                modifier = Modifier.size(46.dp).then(glassModifier(palette, radius = 23)),
            ) {
                when {
                    isSaved -> Icon(Icons.Rounded.CheckCircle, "Saved", tint = palette.green, modifier = Modifier.size(22.dp))
                    dlState is DownloadState.Running -> CircularProgressIndicator(
                        progress = { dlState.fraction.coerceIn(0.05f, 1f) },
                        color = palette.accent,
                        strokeWidth = 2.4.dp,
                        modifier = Modifier.size(20.dp),
                    )
                    else -> Icon(Icons.Rounded.Download, "Download", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }

            IconButton(
                onClick = onPrevious,
                modifier = Modifier.size(56.dp).then(glassModifier(palette, radius = 28)),
            ) {
                Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
            }

            Box(
                modifier = Modifier
                    .size(70.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(palette.accent, palette.accentDeep)))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                    .clickable(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center,
            ) {
                if (playerState.isLoading) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                } else {
                    Icon(
                        if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play or Pause",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp),
                    )
                }
            }

            IconButton(
                onClick = onNext,
                modifier = Modifier.size(56.dp).then(glassModifier(palette, radius = 28)),
            ) {
                Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(34.dp))
            }

            // Full-Screen HD Video Button RIGHT inside Now Playing!
            IconButton(
                onClick = onOpenVideo,
                enabled = song != null && isOnline,
                modifier = Modifier.size(46.dp).then(glassModifier(palette, radius = 23)),
            ) {
                Icon(
                    Icons.Rounded.OndemandVideo,
                    contentDescription = "Play HD Video",
                    tint = if (song != null && isOnline) Color.White else palette.muted.copy(alpha = 0.45f),
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        // Mobile-Style Frosted Volume Capsule with live %
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .border(0.7.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { onVolumeStep(-12) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.AutoMirrored.Rounded.VolumeDown, "Volume Down", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Slider(
                value = volumePercent / 100f,
                onValueChange = { onVolumeChange((it * 100f).toInt()) },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = palette.accent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.20f),
                ),
                modifier = Modifier.weight(1f).height(22.dp),
            )
            IconButton(onClick = { onVolumeStep(+12) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.AutoMirrored.Rounded.VolumeUp, "Volume Up", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Text(
                text = "$volumePercent%",
                fontFamily = SFProDisplay,
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 11.sp,
                fontWeight = FontWeight.W700,
                modifier = Modifier.width(34.dp),
                textAlign = TextAlign.End,
            )
        }

        // Live Voice Feedback Strip (tap to pause/resume background listener)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.30f))
                .clickable(onClick = onToggleVoicePause)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = voiceStatus.statusText,
                fontFamily = SFProDisplay,
                color = if (voiceStatus.awakeListening) palette.accent else palette.muted,
                fontSize = 11.5.sp,
                fontWeight = if (voiceStatus.awakeListening) FontWeight.W700 else FontWeight.W500,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CarSettingsPane(
    palette: CarPalette,
    hasMicPermission: Boolean,
    voiceStatus: CarVoiceStatus,
    isOnline: Boolean,
    wakePhrase: String,
    allowBareHello: Boolean,
    alwaysListen: Boolean,
    ttsReply: Boolean,
    autoOffline: Boolean,
    duckForVoice: Boolean,
    allowTelugu: Boolean,
    leftStripPadDp: Int,
    nightDimmer: Float,
    eqPreset: String,
    themeStyle: String,
    onSaveWakePhrase: (String) -> Unit,
    onToggleAllowBareHello: (Boolean) -> Unit,
    onToggleAlwaysListen: (Boolean) -> Unit,
    onToggleTtsReply: (Boolean) -> Unit,
    onToggleAutoOffline: (Boolean) -> Unit,
    onToggleDuckForVoice: (Boolean) -> Unit,
    onToggleAllowTelugu: (Boolean) -> Unit,
    onChangeLeftStripPad: (Int) -> Unit,
    onChangeNightDimmer: (Float) -> Unit,
    onChangeEqPreset: (String) -> Unit,
    onChangeThemeStyle: (String) -> Unit,
    onGrantMic: () -> Unit,
    onTestMic: () -> Unit,
) {
    var wakeDraft by remember(wakePhrase) { mutableStateOf(wakePhrase) }
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("LM Royal Home Settings", fontFamily = SFProDisplay, color = palette.text, fontSize = 22.sp, fontWeight = FontWeight.W800)
        Text("myTVS Smart Track AP-92 · Full Car Customization", fontFamily = SFProDisplay, color = palette.muted, fontSize = 12.sp)

        // Wake Word Card
        Column(modifier = glassModifier(palette, radius = 22).fillMaxWidth().padding(14.dp)) {
            Text("Voice Wake Word", fontFamily = SFProDisplay, color = palette.text, fontSize = 15.sp, fontWeight = FontWeight.W700)
            Text("Works inside Home, Devotional, Saved, AND over Google Maps.", fontFamily = SFProDisplay, color = palette.muted, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = wakeDraft,
                    onValueChange = { wakeDraft = it },
                    placeholder = { Text("hello ml") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.borderBottom,
                        focusedTextColor = palette.text,
                        unfocusedTextColor = palette.text,
                        focusedContainerColor = Color.Black.copy(alpha = 0.25f),
                        unfocusedContainerColor = Color.Black.copy(alpha = 0.25f),
                    ),
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        onSaveWakePhrase(wakeDraft)
                        Toast.makeText(context, "Wake word saved!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(50.dp),
                ) { Text("Save", fontFamily = SFProDisplay, fontWeight = FontWeight.W700) }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!hasMicPermission) {
                    Button(
                        onClick = onGrantMic,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                    ) { Text("Allow Microphone", fontFamily = SFProDisplay, fontWeight = FontWeight.W700) }
                } else {
                    OutlinedButton(onClick = onTestMic) {
                        Icon(Icons.Rounded.Mic, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Test Voice", fontFamily = SFProDisplay, color = palette.text)
                    }
                }
                Text(
                    text = if (voiceStatus.onDeviceOfflineAvailable) "Offline Speech Ready" else "Download Google Offline Speech Pack for offline voice",
                    fontFamily = SFProDisplay,
                    color = if (voiceStatus.onDeviceOfflineAvailable) palette.green else palette.amber,
                    fontSize = 11.sp,
                )
            }
        }

        // Studio Car EQ Presets (connected live to EqualizerProcessor!)
        Column(modifier = glassModifier(palette, radius = 22).fillMaxWidth().padding(14.dp)) {
            Text("Studio Car Audio EQ", fontFamily = SFProDisplay, color = palette.text, fontSize = 15.sp, fontWeight = FontWeight.W700)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "BASS_BOOST" to "Deep Bass",
                    "VOCAL" to "Vocal Clear",
                    "LOUDNESS" to "Loudness",
                    "ACOUSTIC" to "Warm Highway",
                    "LATE_NIGHT" to "Night Soft",
                    "FLAT" to "Studio Flat",
                ).forEach { (key, label) ->
                    val active = eqPreset == key
                    Box(
                        modifier = glassModifier(palette, radius = 999, active = active)
                            .clickable { onChangeEqPreset(key) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(label, fontFamily = SFProDisplay, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.W600)
                    }
                }
            }
        }

        // Liquid-Glass Theme Style Picker
        Column(modifier = glassModifier(palette, radius = 22).fillMaxWidth().padding(14.dp)) {
            Text("Dashboard Glass Theme", fontFamily = SFProDisplay, color = palette.text, fontSize = 15.sp, fontWeight = FontWeight.W700)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "obsidian_glass" to "Obsidian Glass",
                    "crimson_royal" to "Crimson Royal",
                    "midnight_gold" to "Midnight Gold",
                ).forEach { (key, label) ->
                    val active = themeStyle == key
                    Box(
                        modifier = glassModifier(palette, radius = 999, active = active)
                            .clickable { onChangeThemeStyle(key) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(label, fontFamily = SFProDisplay, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.W600)
                    }
                }
            }
        }

        CarSettingToggle(palette, "Wake with bare \"Hello\"", "Opens mic when you say \"Hello\" OR \"$wakePhrase\".", allowBareHello, onToggleAllowBareHello)
        CarSettingToggle(palette, "Always-On Background Voice", "Listens smoothly over Google Maps with Anti-Stutter Audio Guard.", alwaysListen, onToggleAlwaysListen)
        CarSettingToggle(palette, "Allow Telugu Only on Request", "Default is strictly Tamil. Plays Telugu only when you ask for Telugu. Zero Hindi/English.", allowTelugu, onToggleAllowTelugu)
        CarSettingToggle(palette, "Auto-Open Saved Offline", "Opens straight to Saved songs when there is no internet.", autoOffline, onToggleAutoOffline)
        CarSettingToggle(palette, "Duck Music While Speaking", "Gently lowers volume while listening to commands.", duckForVoice, onToggleDuckForVoice)
        CarSettingToggle(palette, "Voice Reply Confirmation", "Speaks brief confirmation (\"Playing\", \"Volume 40%\").", ttsReply, onToggleTtsReply)

        // Left Bezel Pad + Night Dimmer Sliders
        Column(modifier = glassModifier(palette, radius = 22).fillMaxWidth().padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Left Bezel Safe Space (myTVS Strip)", fontFamily = SFProDisplay, color = palette.text, fontSize = 14.sp, fontWeight = FontWeight.W600)
                Text("${leftStripPadDp}dp", fontFamily = SFProDisplay, color = palette.accent, fontWeight = FontWeight.W700)
            }
            Slider(
                value = leftStripPadDp.toFloat(),
                onValueChange = { onChangeLeftStripPad(it.toInt()) },
                valueRange = 0f..48f,
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = palette.accent),
            )
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Night Driving Screen Dimmer", fontFamily = SFProDisplay, color = palette.text, fontSize = 14.sp, fontWeight = FontWeight.W600)
                Text("${(nightDimmer * 100).roundToInt()}%", fontFamily = SFProDisplay, color = palette.accent, fontWeight = FontWeight.W700)
            }
            Slider(
                value = nightDimmer,
                onValueChange = onChangeNightDimmer,
                valueRange = 0f..0.45f,
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = palette.accent),
            )
        }

        Column(modifier = glassModifier(palette, radius = 22).fillMaxWidth().padding(14.dp)) {
            Text("Audio & Language Locks", fontFamily = SFProDisplay, color = palette.gold, fontSize = 14.sp, fontWeight = FontWeight.W700)
            Spacer(Modifier.height(4.dp))
            Text("• Tamil Strict Lock: ON (Zero Hindi / English / Malayalam / Kannada)", fontFamily = SFProDisplay, color = palette.text, fontSize = 12.sp)
            Text("• Quality: LOSSLESS / Highest Studio Audio + Live EQ", fontFamily = SFProDisplay, color = palette.text, fontSize = 12.sp)
            Text("• Anti-Stutter Voice Guard & Google Maps 18% Ducking: ACTIVE", fontFamily = SFProDisplay, color = palette.text, fontSize = 12.sp)
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun CarSettingToggle(
    palette: CarPalette,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = glassModifier(palette, radius = 18)
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontFamily = SFProDisplay, color = palette.text, fontSize = 14.sp, fontWeight = FontWeight.W700)
            Text(subtitle, fontFamily = SFProDisplay, color = palette.muted, fontSize = 11.5.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accent),
        )
    }
}

@Composable
private fun OfflineCalloutCard(
    palette: CarPalette,
    onJumpDownloads: () -> Unit,
) {
    Box(
        modifier = glassModifier(palette, radius = 26).fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.WifiOff, null, tint = palette.amber, modifier = Modifier.size(54.dp))
            Spacer(Modifier.height(12.dp))
            Text("No Internet Connection", fontFamily = SFProDisplay, color = palette.text, fontSize = 22.sp, fontWeight = FontWeight.W800)
            Spacer(Modifier.height(6.dp))
            Text(
                "All your saved Tamil songs play cleanly offline without interruption.",
                fontFamily = SFProDisplay,
                color = palette.muted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onJumpDownloads,
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
            ) {
                Text("Open Saved Songs", fontFamily = SFProDisplay, fontSize = 15.sp, fontWeight = FontWeight.W700)
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L)
    return "${total / 60L}:${(total % 60L).toString().padStart(2, '0')}"
}
