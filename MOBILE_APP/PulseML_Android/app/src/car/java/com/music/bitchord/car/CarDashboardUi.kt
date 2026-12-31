package com.music.bitchord.car

import android.content.Context
import android.media.AudioManager
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.download.DownloadState
import com.music.bitchord.playback.PlayerState
import kotlinx.coroutines.delay

enum class CarTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    DOWNLOADS("Downloads", Icons.Rounded.DownloadDone),
    SEARCH("Search", Icons.Rounded.Search),
    SETTINGS("Settings", Icons.Rounded.Settings),
}

// OLED night-drive crimson-rose & obsidian palette (matches new Isai ML red/pink identity)
private val CarBg = Color(0xFF070406)
private val CarRailBg = Color(0xFF0E080B)
private val CarSurface = Color(0xFF170D12)
private val CarSurfaceHigh = Color(0xFF22131A)
private val CarAccent = Color(0xFFFF375F)
private val CarAccentDeep = Color(0xFFE11D48)
private val CarGreen = Color(0xFF30D158)
private val CarAmber = Color(0xFFFFB020)
private val CarText = Color(0xFFFDF8F9)
private val CarMuted = Color(0xFFB5A3AA)
private val CarLine = Color(0x1FFFFFFF)

@Composable
fun CarDashboardScreen(
    activeTab: CarTab,
    onSelectTab: (CarTab) -> Unit,
    isOnline: Boolean,
    playerState: PlayerState,
    voiceStatus: CarVoiceStatus,
    shelves: Map<String, List<Song>>,
    shelvesLoading: Boolean,
    downloads: List<Song>,
    savedIds: Set<String>,
    activeDownloads: Map<String, DownloadState>,
    searchQuery: String,
    searchResults: List<Song>,
    searchLoading: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onRunSearch: (String) -> Unit,
    onRefreshHome: () -> Unit,
    onRefreshDownloads: () -> Unit,
    onPlayFromList: (List<Song>, Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onDeleteDownload: (Song) -> Unit,
    onOpenMaps: () -> Unit,
    onRequestMicAndStartVoice: () -> Unit,
    onTriggerVoiceNow: () -> Unit,
    onToggleVoicePause: () -> Unit,
    hasMicPermission: Boolean,
    wakePhrase: String,
    alwaysListen: Boolean,
    ttsReply: Boolean,
    autoOffline: Boolean,
    duckForVoice: Boolean,
    leftStripPadDp: Int,
    onSaveWakePhrase: (String) -> Unit,
    onToggleAlwaysListen: (Boolean) -> Unit,
    onToggleTtsReply: (Boolean) -> Unit,
    onToggleAutoOffline: (Boolean) -> Unit,
    onToggleDuckForVoice: (Boolean) -> Unit,
    onChangeLeftStripPad: (Int) -> Unit,
) {
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volPercent by remember {
        mutableIntStateOf((audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / maxVol).toInt())
    }
    var confirmDeleteSong by remember { mutableStateOf<Song?>(null) }

    // Keep volume readout synced with steering wheel controls / voice commands / myTVS side strip!
    LaunchedEffect(Unit) {
        while (true) {
            volPercent = (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / maxVol).toInt()
            delay(450L)
        }
    }

    fun setVolumePct(pct: Int) {
        val clamped = pct.coerceIn(0, 100)
        val idx = kotlin.math.round(maxVol * (clamped / 100f)).toInt()
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, idx, 0)
        volPercent = (idx * 100f / maxVol).toInt()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF14070D), CarBg, Color(0xFF0A0508)),
                ),
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                // Safe margin away from myTVS AP-92 left capacitive button bar!
                .padding(start = leftStripPadDp.dp),
        ) {
            // ---- 1. Left Driving Navigation Rail (huge touch targets) ----
            CarNavRail(
                activeTab = activeTab,
                downloadsCount = downloads.size,
                isOnline = isOnline,
                onSelectTab = onSelectTab,
                onOpenMaps = onOpenMaps,
                modifier = Modifier
                    .width(92.dp)
                    .fillMaxHeight(),
            )

            // ---- 2. Main Center Browser Pane (58% width) ----
            Box(
                modifier = Modifier
                    .weight(1.38f)
                    .fillMaxHeight()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                when (activeTab) {
                    CarTab.HOME -> CarHomePane(
                        isOnline = isOnline,
                        shelves = shelves,
                        loading = shelvesLoading,
                        currentSongId = playerState.song?.videoId,
                        savedIds = savedIds,
                        activeDownloads = activeDownloads,
                        wakePhrase = wakePhrase,
                        onRefresh = onRefreshHome,
                        onJumpDownloads = { onSelectTab(CarTab.DOWNLOADS) },
                        onPlayFromList = onPlayFromList,
                        onDownload = onDownloadSong,
                        onQuickVoiceSearch = { chip ->
                            onSearchQueryChange(chip)
                            onRunSearch(chip)
                            onSelectTab(CarTab.SEARCH)
                        },
                    )
                    CarTab.DOWNLOADS -> CarDownloadsPane(
                        downloads = downloads,
                        currentSong = playerState.song,
                        wakePhrase = wakePhrase,
                        isOnline = isOnline,
                        onRefresh = onRefreshDownloads,
                        onPlayFromList = onPlayFromList,
                        onRequestDelete = { confirmDeleteSong = it },
                    )
                    CarTab.SEARCH -> CarSearchPane(
                        isOnline = isOnline,
                        query = searchQuery,
                        results = searchResults,
                        loading = searchLoading,
                        savedIds = savedIds,
                        activeDownloads = activeDownloads,
                        currentSongId = playerState.song?.videoId,
                        onQueryChange = onSearchQueryChange,
                        onSearch = onRunSearch,
                        onVoiceTap = {
                            if (hasMicPermission) onTriggerVoiceNow() else onRequestMicAndStartVoice()
                        },
                        onPlayFromList = onPlayFromList,
                        onDownload = onDownloadSong,
                    )
                    CarTab.SETTINGS -> CarSettingsPane(
                        hasMicPermission = hasMicPermission,
                        voiceStatus = voiceStatus,
                        isOnline = isOnline,
                        wakePhrase = wakePhrase,
                        alwaysListen = alwaysListen,
                        ttsReply = ttsReply,
                        autoOffline = autoOffline,
                        duckForVoice = duckForVoice,
                        leftStripPadDp = leftStripPadDp,
                        onSaveWakePhrase = onSaveWakePhrase,
                        onToggleAlwaysListen = onToggleAlwaysListen,
                        onToggleTtsReply = onToggleTtsReply,
                        onToggleAutoOffline = onToggleAutoOffline,
                        onToggleDuckForVoice = onToggleDuckForVoice,
                        onChangeLeftStripPad = onChangeLeftStripPad,
                        onGrantMic = onRequestMicAndStartVoice,
                        onTestMic = onTriggerVoiceNow,
                    )
                }
            }

            // ---- 3. Persistent Right Now-Playing Hero Deck (42% width) ----
            CarNowPlayingDeck(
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
                onVolumeChange = ::setVolumePct,
                onVolumeStep = { delta -> setVolumePct(volPercent + delta) },
                onMicTap = {
                    if (!hasMicPermission) onRequestMicAndStartVoice()
                    else if (voiceStatus.pausedByUser) onToggleVoicePause()
                    else onTriggerVoiceNow()
                },
                onMicLongPressHint = {
                    if (hasMicPermission) onToggleVoicePause()
                },
                onOpenMaps = onOpenMaps,
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxHeight()
                    .padding(top = 14.dp, end = 16.dp, bottom = 14.dp),
            )
        }
    }

    confirmDeleteSong?.let { song ->
        AlertDialog(
            onDismissRequest = { confirmDeleteSong = null },
            containerColor = CarSurfaceHigh,
            title = { Text("Remove offline song?", color = CarText, fontWeight = FontWeight.Bold) },
            text = { Text("Delete \"${song.title}\" from Downloads?", color = CarMuted) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteSong = null
                        onDeleteDownload(song)
                        Toast.makeText(context, "Removed from Downloads", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CarAccent, contentColor = Color.White),
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteSong = null }) {
                    Text("Cancel", color = CarMuted)
                }
            },
        )
    }
}

@Composable
private fun CarNavRail(
    activeTab: CarTab,
    downloadsCount: Int,
    isOnline: Boolean,
    onSelectTab: (CarTab) -> Unit,
    onOpenMaps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(CarRailBg)
            .border(width = 1.dp, color = CarLine)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(R.drawable.isaiml_white_note),
                contentDescription = "Isai ML Car",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(34.dp),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "CAR",
                color = CarAccent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.4.sp,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            CarTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val bg by animateColorAsState(if (selected) CarAccent else Color.Transparent, label = "railBg")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(bg)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (selected) Color.White else CarMuted,
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (tab == CarTab.DOWNLOADS && downloadsCount > 0) "$downloadsCount Saved" else tab.label,
                        color = if (selected) Color.White else CarMuted,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }

        // One-tap Google Maps launcher (music stays playing in background with turn-by-turn ducking!)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF163024))
                    .border(1.dp, CarGreen.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenMaps)
                    .padding(vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Rounded.Map, contentDescription = "Open Google Maps", tint = CarGreen, modifier = Modifier.size(24.dp))
                Text("Maps", color = CarGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Icon(
                imageVector = if (isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                contentDescription = null,
                tint = if (isOnline) CarGreen else CarAmber,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun CarHomePane(
    isOnline: Boolean,
    shelves: Map<String, List<Song>>,
    loading: Boolean,
    currentSongId: String?,
    savedIds: Set<String>,
    activeDownloads: Map<String, DownloadState>,
    wakePhrase: String,
    onRefresh: () -> Unit,
    onJumpDownloads: () -> Unit,
    onPlayFromList: (List<Song>, Int) -> Unit,
    onDownload: (Song) -> Unit,
    onQuickVoiceSearch: (String) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "Tamil Evergreen · 80s · 90s · 2000s",
                    color = CarText,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Say \"$wakePhrase\" + song name, \"next\", or \"volume kammi\"",
                    color = CarMuted,
                    fontSize = 12.sp,
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.size(48.dp).clip(CircleShape).background(CarSurfaceHigh),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = CarText)
            }
        }
        Spacer(Modifier.height(10.dp))

        // Big quick-filter chips for effortless 1-tap browsing
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CarTamilCatalog.QUICK_VOICE_CHIPS.forEach { chip ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(CarSurfaceHigh)
                        .border(1.dp, CarLine, CircleShape)
                        .clickable { onQuickVoiceSearch(chip) }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                ) {
                    Text(chip, color = CarText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        if (!isOnline) {
            OfflineCalloutCard(onJumpDownloads = onJumpDownloads)
            return@Column
        }

        if (loading && shelves.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = CarAccent)
                    Spacer(Modifier.height(12.dp))
                    Text("Loading Tamil 80s / 90s / 2000s classics…", color = CarMuted, fontSize = 14.sp)
                }
            }
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            items(CarTamilCatalog.SHELVES, key = { it.id }) { spec ->
                val tracks = shelves[spec.id].orEmpty()
                if (tracks.isNotEmpty()) {
                    Column {
                        Text(spec.title, color = CarText, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                        Text(spec.subtitle, color = CarMuted, fontSize = 12.sp)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(tracks, key = { idx, s -> "${spec.id}_${s.videoId}_$idx" }) { idx, song ->
                                CarSongCard(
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
    song: Song,
    isCurrent: Boolean,
    isSaved: Boolean,
    downloadState: DownloadState?,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(154.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (isCurrent) CarAccent.copy(alpha = 0.22f) else CarSurface)
            .border(1.2.dp, if (isCurrent) CarAccent else CarLine, RoundedCornerShape(18.dp))
            .clickable(onClick = onPlay)
            .padding(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(CarSurfaceHigh),
        ) {
            AsyncImage(
                model = song.thumbnailUrl,
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            // Giant easy 1-tap Download badge on every song card!
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable(enabled = !isSaved && downloadState !is DownloadState.Running) { onDownload() },
                contentAlignment = Alignment.Center,
            ) {
                when {
                    isSaved -> Icon(Icons.Rounded.CheckCircle, null, tint = CarGreen, modifier = Modifier.size(20.dp))
                    downloadState is DownloadState.Running -> CircularProgressIndicator(
                        progress = { downloadState.fraction.coerceIn(0.05f, 1f) },
                        color = CarAccent,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp),
                    )
                    downloadState is DownloadState.Queued -> CircularProgressIndicator(
                        color = CarAmber,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    else -> Icon(Icons.Rounded.Download, null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = song.title,
            color = CarText,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = song.artist,
            color = CarMuted,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CarDownloadsPane(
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
            Column {
                Text(
                    text = if (isOnline) "My Downloads (${downloads.size})" else "Offline Mode · My Downloads (${downloads.size})",
                    color = CarText,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Say \"$wakePhrase\" + song name to auto-play offline songs",
                    color = if (isOnline) CarMuted else CarAmber,
                    fontSize = 12.sp,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (downloads.isNotEmpty()) {
                    Button(
                        onClick = { onPlayFromList(downloads, 0) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = CarAccent, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play All", fontWeight = FontWeight.Bold)
                    }
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(46.dp).clip(CircleShape).background(CarSurfaceHigh),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = CarText)
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = filter,
            onValueChange = { filter = it },
            placeholder = { Text("Filter downloaded songs…", color = CarMuted) },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = CarMuted) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CarAccent,
                unfocusedBorderColor = CarLine,
                focusedTextColor = CarText,
                unfocusedTextColor = CarText,
                focusedContainerColor = CarSurface,
                unfocusedContainerColor = CarSurface,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.MusicNote, null, tint = CarMuted, modifier = Modifier.size(54.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (downloads.isEmpty()) "No offline songs saved yet" else "No matching offline songs",
                        color = CarText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Connect Wi-Fi / hotspot once and tap Download on any Tamil song.",
                        color = CarMuted,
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
    isOnline: Boolean,
    query: String,
    results: List<Song>,
    loading: Boolean,
    savedIds: Set<String>,
    activeDownloads: Map<String, DownloadState>,
    currentSongId: String?,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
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
                        if (isOnline) "Search Tamil 80s / 90s / 2000s song…" else "Search offline Downloads…",
                        color = CarMuted,
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = CarAccent) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CarAccent,
                    unfocusedBorderColor = CarLine,
                    focusedTextColor = CarText,
                    unfocusedTextColor = CarText,
                    focusedContainerColor = CarSurface,
                    unfocusedContainerColor = CarSurface,
                ),
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = { onSearch(query) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CarAccent, contentColor = Color.White),
                modifier = Modifier.height(54.dp),
            ) {
                Text("Go", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            IconButton(
                onClick = onVoiceTap,
                modifier = Modifier.size(54.dp).clip(CircleShape).background(CarSurfaceHigh).border(1.5.dp, CarAccent, CircleShape),
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = "Voice Search", tint = CarAccent, modifier = Modifier.size(28.dp))
            }
        }
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CarTamilCatalog.QUICK_VOICE_CHIPS.forEach { chip ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(CarSurfaceHigh)
                        .clickable {
                            onQueryChange(chip)
                            onSearch(chip)
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(chip, color = CarText, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CarAccent)
            }
            return@Column
        }

        if (results.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (query.isBlank()) "Tap a chip or say \"Hello ML\" to search Tamil songs"
                    else "No Tamil matches found for \"$query\"",
                    color = CarMuted,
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
            .clip(RoundedCornerShape(18.dp))
            .background(if (isCurrent) CarAccent.copy(alpha = 0.22f) else CarSurface)
            .border(1.dp, if (isCurrent) CarAccent else CarLine, RoundedCornerShape(18.dp))
            .clickable(onClick = onPlay)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = song.thumbnailUrl,
            contentDescription = song.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(58.dp).clip(RoundedCornerShape(12.dp)).background(CarSurfaceHigh),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = if (isCurrent) Color.White else CarText,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist,
                color = CarMuted,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isSaved) {
            Icon(Icons.Rounded.CloudDone, contentDescription = "Saved", tint = CarGreen, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
        } else {
            IconButton(
                onClick = onDownload,
                enabled = downloadState !is DownloadState.Running,
                modifier = Modifier.size(48.dp).clip(CircleShape).background(CarSurfaceHigh),
            ) {
                when (downloadState) {
                    is DownloadState.Running -> CircularProgressIndicator(
                        progress = { downloadState.fraction.coerceIn(0.05f, 1f) },
                        color = CarAccent,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp),
                    )
                    is DownloadState.Queued -> CircularProgressIndicator(
                        color = CarAmber,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                    else -> Icon(Icons.Rounded.Download, contentDescription = "Download", tint = CarText)
                }
            }
            Spacer(Modifier.width(6.dp))
        }
        if (showDelete) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(46.dp).clip(CircleShape).background(Color(0xFF281219)),
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = CarAccent)
            }
        }
    }
}

@Composable
private fun CarSettingsPane(
    hasMicPermission: Boolean,
    voiceStatus: CarVoiceStatus,
    isOnline: Boolean,
    wakePhrase: String,
    alwaysListen: Boolean,
    ttsReply: Boolean,
    autoOffline: Boolean,
    duckForVoice: Boolean,
    leftStripPadDp: Int,
    onSaveWakePhrase: (String) -> Unit,
    onToggleAlwaysListen: (Boolean) -> Unit,
    onToggleTtsReply: (Boolean) -> Unit,
    onToggleAutoOffline: (Boolean) -> Unit,
    onToggleDuckForVoice: (Boolean) -> Unit,
    onChangeLeftStripPad: (Int) -> Unit,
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
        Text("Isai ML Car Settings · myTVS AP-92", color = CarText, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
        Text(
            "Tailored for 1985 Tamil classics · Strict Tamil-Only Lock · High/Lossless Audio",
            color = CarMuted,
            fontSize = 12.sp,
        )

        // Customizable Wake Phrase ("Hello ML")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(CarSurface)
                .border(1.dp, CarLine, RoundedCornerShape(20.dp))
                .padding(14.dp),
        ) {
            Text("Voice Wake Word", color = CarText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(
                "Say this phrase anytime — inside Home, Downloads, or even while Google Maps is open.",
                color = CarMuted,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = wakeDraft,
                    onValueChange = { wakeDraft = it },
                    placeholder = { Text("hello ml") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CarAccent,
                        unfocusedBorderColor = CarLine,
                        focusedTextColor = CarText,
                        unfocusedTextColor = CarText,
                        focusedContainerColor = CarBg,
                        unfocusedContainerColor = CarBg,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        onSaveWakePhrase(wakeDraft)
                        Toast.makeText(context, "Wake word saved: \"${wakeDraft.trim().ifBlank { "hello ml" }}\"", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CarAccent, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(52.dp),
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!hasMicPermission) {
                    Button(
                        onClick = onGrantMic,
                        colors = ButtonDefaults.buttonColors(containerColor = CarGreen, contentColor = Color.Black),
                    ) { Text("Allow Microphone & Start", fontWeight = FontWeight.Bold) }
                } else {
                    OutlinedButton(onClick = onTestMic) {
                        Icon(Icons.Rounded.Mic, null, tint = CarAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Test Voice Now", color = CarText)
                    }
                }
                Text(
                    text = buildString {
                        append(if (isOnline) "Online" else "Offline")
                        append(" · ")
                        append(if (voiceStatus.onDeviceOfflineAvailable) "Offline Speech Ready" else "Download Google Offline Speech Pack for offline voice")
                    },
                    color = if (voiceStatus.onDeviceOfflineAvailable) CarGreen else CarAmber,
                    fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
        }

        CarSettingToggle(
            title = "Always-On \"$wakePhrase\" Listener",
            subtitle = "Runs quietly in background over Google Maps and responds hands-free.",
            checked = alwaysListen,
            onCheckedChange = onToggleAlwaysListen,
        )
        CarSettingToggle(
            title = "Auto-Open Downloads When Offline",
            subtitle = "Opens straight to My Downloads with no internet spinner when starting the car.",
            checked = autoOffline,
            onCheckedChange = onToggleAutoOffline,
        )
        CarSettingToggle(
            title = "Duck Music While Listening",
            subtitle = "Smoothly lowers song volume when speaking commands (restores immediately).",
            checked = duckForVoice,
            onCheckedChange = onToggleDuckForVoice,
        )
        CarSettingToggle(
            title = "Voice Reply Confirmation",
            subtitle = "Brief spoken confirmation (\"Next song\", \"Volume 40%\").",
            checked = ttsReply,
            onCheckedChange = onToggleTtsReply,
        )

        // Left Edge Capacitive Bar Spacing Slider (myTVS AP-92 specific!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(CarSurface)
                .border(1.dp, CarLine, RoundedCornerShape(20.dp))
                .padding(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Left Bezel Safe Space (myTVS Strip)", color = CarText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("${leftStripPadDp}dp", color = CarAccent, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = leftStripPadDp.toFloat(),
                onValueChange = { onChangeLeftStripPad(it.toInt()) },
                valueRange = 0f..48f,
                colors = SliderDefaults.colors(thumbColor = CarAccent, activeTrackColor = CarAccent),
            )
        }

        // Fixed Quality & Language Status Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF14211A))
                .border(1.dp, CarGreen.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                .padding(14.dp),
        ) {
            Text("Audio & Language Engine", color = CarGreen, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(4.dp))
            Text("• Tamil-Only Strict Filter: ON (Zero Hindi / English suggestions)", color = CarText, fontSize = 12.5.sp)
            Text("• Audio Quality: LOSSLESS / Highest Bitrate on Wi-Fi, Hotspot & Downloads", color = CarText, fontSize = 12.5.sp)
            Text("• Google Maps Ducking: ON (Auto-lowers music during turn directions)", color = CarText, fontSize = 12.5.sp)
            Text("• Steering Wheel Controls (SWC) & Reverse Focus: Native Media3 Session", color = CarText, fontSize = 12.5.sp)
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun CarSettingToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CarSurface)
            .border(1.dp, CarLine, RoundedCornerShape(18.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = CarText, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = CarMuted, fontSize = 11.5.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = CarAccent,
            ),
        )
    }
}

@Composable
private fun CarNowPlayingDeck(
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
    onVolumeChange: (Int) -> Unit,
    onVolumeStep: (Int) -> Unit,
    onMicTap: () -> Unit,
    onMicLongPressHint: () -> Unit,
    onOpenMaps: () -> Unit,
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

    // Pulsing ring when "Hello ML" is actively listening!
    val inf = rememberInfiniteTransition(label = "micPulse")
    val micPulse by inf.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(720, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulseScale",
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF230E17), Color(0xFF12080D)),
                ),
            )
            .border(1.2.dp, CarAccent.copy(alpha = if (voiceStatus.awakeListening) 0.85f else 0.25f), RoundedCornerShape(28.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Top Status Bar: Online/Offline pill + Hands-Free Voice Mic Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background((if (isOnline) CarGreen else CarAmber).copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (isOnline) Icons.Rounded.Wifi else Icons.Rounded.CloudOff,
                    null,
                    tint = if (isOnline) CarGreen else CarAmber,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (isOnline) "ONLINE · TAMIL" else "OFFLINE MODE",
                    color = if (isOnline) CarGreen else CarAmber,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            Row(
                modifier = Modifier
                    .scale(if (voiceStatus.awakeListening) micPulse else 1f)
                    .clip(CircleShape)
                    .background(
                        when {
                            voiceStatus.awakeListening -> CarAccent
                            voiceStatus.pausedByUser || !hasMicPermission -> CarSurfaceHigh
                            else -> CarAccent.copy(alpha = 0.20f)
                        },
                    )
                    .border(1.dp, CarAccent.copy(alpha = 0.65f), CircleShape)
                    .clickable(onClick = onMicTap)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (voiceStatus.pausedByUser || !hasMicPermission) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = "Hello ML Voice",
                    tint = if (voiceStatus.awakeListening) Color.White else CarAccent,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = when {
                        !hasMicPermission -> "Enable Mic"
                        voiceStatus.pausedByUser -> "Mic Off"
                        voiceStatus.awakeListening -> "Listening…"
                        else -> wakePhrase.replaceFirstChar { it.uppercase() }
                    },
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Giant Artwork + Title + Artist
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(148.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(CarSurfaceHigh),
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
                        contentDescription = "Isai ML",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(86.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = song?.title ?: "Ready for Your Drive",
                color = CarText,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = song?.artist ?: "Pick a Tamil classic or say \"$wakePhrase\"",
                color = CarMuted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }

        // Scrubber
        Column(Modifier.fillMaxWidth()) {
            Slider(
                value = sliderPos,
                onValueChange = {
                    scrubbing = true
                    scrubValue = it
                },
                onValueChangeFinished = {
                    scrubbing = false
                    onSeekTo((scrubValue * durMs).toLong())
                },
                enabled = song != null && durMs > 1L,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = CarAccent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.18f),
                ),
                modifier = Modifier.height(26.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatMs(if (scrubbing) (scrubValue * durMs).toLong() else posMs), color = CarMuted, fontSize = 11.sp)
                Text(formatMs(playerState.durationMs), color = CarMuted, fontSize = 11.sp)
            }
        }

        // GIANT Glove / Drive-Safe Transport Controls (64-74dp!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            IconButton(
                onClick = onPrevious,
                modifier = Modifier.size(62.dp).clip(CircleShape).background(CarSurfaceHigh),
            ) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = CarText, modifier = Modifier.size(36.dp))
            }
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(CarAccent, CarAccentDeep)))
                    .clickable(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center,
            ) {
                if (playerState.isLoading) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(30.dp))
                } else {
                    Icon(
                        if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play or Pause",
                        tint = Color.White,
                        modifier = Modifier.size(42.dp),
                    )
                }
            }
            IconButton(
                onClick = onNext,
                modifier = Modifier.size(62.dp).clip(CircleShape).background(CarSurfaceHigh),
            ) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = CarText, modifier = Modifier.size(36.dp))
            }
        }

        // 1-Tap Save + Giant Volume Capsule Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = onDownloadCurrent,
                enabled = song != null && !isSaved && dlState !is DownloadState.Running,
                modifier = Modifier.size(44.dp).clip(CircleShape).background(CarSurfaceHigh),
            ) {
                when {
                    isSaved -> Icon(Icons.Rounded.CheckCircle, "Saved", tint = CarGreen, modifier = Modifier.size(22.dp))
                    dlState is DownloadState.Running -> CircularProgressIndicator(
                        progress = { dlState.fraction.coerceIn(0.05f, 1f) },
                        color = CarAccent,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp),
                    )
                    else -> Icon(Icons.Rounded.Download, "Download", tint = CarText, modifier = Modifier.size(22.dp))
                }
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(CarSurfaceHigh)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { onVolumeStep(-12) }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeDown, "Volume Down", tint = CarText, modifier = Modifier.size(22.dp))
                }
                Slider(
                    value = volumePercent / 100f,
                    onValueChange = { onVolumeChange((it * 100f).toInt()) },
                    colors = SliderDefaults.colors(
                        thumbColor = CarAccent,
                        activeTrackColor = CarAccent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.2f),
                    ),
                    modifier = Modifier.weight(1f).height(24.dp),
                )
                IconButton(onClick = { onVolumeStep(+12) }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, "Volume Up", tint = CarText, modifier = Modifier.size(22.dp))
                }
                Text(
                    text = "$volumePercent%",
                    color = CarText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(34.dp),
                    textAlign = TextAlign.End,
                )
            }
        }

        // Subtle live voice feedback caption
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.35f))
                .clickable(onClick = onMicLongPressHint)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = voiceStatus.statusText,
                color = if (voiceStatus.awakeListening) CarAccent else CarMuted,
                fontSize = 11.5.sp,
                fontWeight = if (voiceStatus.awakeListening) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun OfflineCalloutCard(onJumpDownloads: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(24.dp))
            .background(CarSurface)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.CloudOff, null, tint = CarAmber, modifier = Modifier.size(54.dp))
            Spacer(Modifier.height(12.dp))
            Text("No Internet Connection", color = CarText, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "All your downloaded Tamil songs are ready to play offline.",
                color = CarMuted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onJumpDownloads,
                colors = ButtonDefaults.buttonColors(containerColor = CarAccent, contentColor = Color.White),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
            ) {
                Text("Open My Downloads", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L)
    val m = total / 60L
    val s = total % 60L
    return "$m:${s.toString().padStart(2, '0')}"
}
