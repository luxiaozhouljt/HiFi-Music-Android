package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxiaozhouljt.hifimusic.core.model.PlaybackMode
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.core.model.TrackSourceType
import com.luxiaozhouljt.hifimusic.player.SleepTimerMode
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState
import com.luxiaozhouljt.hifimusic.viewmodel.PlaybackErrorUi
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun NowPlayingScreen(
    uiState: MusicUiState,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onCycleMode: () -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenPlaybackSpeed: () -> Unit,
    onImportLyrics: () -> Unit,
    onCacheCurrentTrack: (Track) -> Unit,
    onRetryError: () -> Unit,
    onQualityChange: (Int?, Int, Int) -> Unit
) {
    val track = uiState.currentTrack ?: return
    val key = remember(track) { track.stableKey }
    val haptic = LocalHapticFeedback.current
    var lyricsVisible by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = lyricsVisible) { lyricsVisible = false }
    var showQuality by rememberSaveable(key) { mutableStateOf(false) }
    val isCached = key in uiState.cachedTrackKeys
    val canChooseQuality = track.sourceType == TrackSourceType.NAVIDROME_SUBSONIC && !isCached
    val duration = uiState.durationMs.coerceAtLeast(track.durationMs).coerceAtLeast(1L)
    var scrubbing by remember(key) { mutableStateOf<Float?>(null) }
    val position = scrubbing?.let { (it * duration).toLong() }
        ?: uiState.positionMs.coerceIn(0L, duration)
    val spec = remember(
        track, uiState.liveDecodedMeta, uiState.playbackQualityKbps, uiState.isOnWifi,
        uiState.wifiQualityKbps, uiState.cellularQualityKbps, isCached
    ) { audioSpec(track, uiState, canChooseQuality) }

    var dragY by remember { mutableFloatStateOf(0f) }
    val offsetY by animateFloatAsState(
        targetValue = dragY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "collapse"
    )

    val swipePage = Modifier.pointerInput(lyricsVisible) {
        var dx = 0f
        val threshold = 40.dp.toPx()
        detectHorizontalDragGestures(
            onDragStart = { dx = 0f },
            onHorizontalDrag = { _, delta -> dx += delta },
            onDragEnd = {
                if ((!lyricsVisible && dx < -threshold) || (lyricsVisible && dx > threshold)) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    lyricsVisible = dx < 0f
                }
            }
        )
    }
    val stage: @Composable (Modifier) -> Unit = { modifier ->
        BoxWithConstraints(modifier.then(swipePage), contentAlignment = Alignment.Center) {
            val diameter = minOf(maxWidth * 0.88f, maxHeight * 0.97f, 402.dp)
            RecordPlayer(track.artworkUri, uiState.isPlaying, diameter)
        }
    }
    val playback: @Composable () -> Unit = {
        PlaybackTimeline(
            position = position,
            duration = duration,
            onScrub = { scrubbing = it },
            onCommit = {
                scrubbing?.let { onSeekTo((duration * it).toLong()) }
                scrubbing = null
            }
        )
        Transport(
            mode = uiState.queueState.mode,
            playing = uiState.isPlaying,
            onCycleMode = onCycleMode,
            onSkipPrevious = onSkipPrevious,
            onTogglePlayPause = onTogglePlayPause,
            onSkipNext = onSkipNext,
            onOpenQueue = onOpenQueue
        )
    }
    val controls: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            uiState.playbackError?.let { error ->
                CompactErrorBar(error, onRetryError)
            }

            SongDetails(
                track = track,
                isFavorite = key in uiState.favoriteKeys,
                isBuffering = uiState.isBuffering,
                bytesPerSecond = uiState.networkBytesPerSec,
                onFavorite = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleFavorite(track)
                }
            )
            TextButton(
                onClick = { showQuality = true },
                colors = ButtonDefaults.textButtonColors(containerColor = VinylColors.AccentContainer),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    if (canChooseQuality) "音质" else "音频信息",
                    fontWeight = FontWeight.SemiBold,
                    color = VinylColors.Accent
                )
                if (spec.summary.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        spec.summary,
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = VinylColors.Accent
                    )
                }
                Icon(
                    Icons.Rounded.KeyboardArrowDown, contentDescription = null,
                    modifier = Modifier.size(18.dp), tint = VinylColors.Accent
                )
            }
            playback()
            PlayerTools(
                track = track,
                trackKey = key,
                uiState = uiState,
                isCached = isCached,
                onAddToPlaylist = { onAddToPlaylist(track) },
                onOpenEqualizer = onOpenEqualizer,
                onOpenPlaybackSpeed = onOpenPlaybackSpeed,
                onOpenSleepTimer = onOpenSleepTimer,
                onCache = { onCacheCurrentTrack(track) }
            )
        }
    }

    // Keep the header reachable when larger type or a short window requires scrolling.
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, offsetY.roundToInt().coerceAtLeast(0)) },
        color = VinylColors.Background,
        contentColor = VinylColors.Ink
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PlayerHeader(
                lyricsVisible = lyricsVisible,
                onCollapse = onCollapse,
                onSelectPage = { lyricsVisible = it },
                modifier = Modifier.pointerInput(Unit) {
                    val threshold = 64.dp.toPx()
                    detectVerticalDragGestures(
                        onVerticalDrag = { _, dy -> dragY = (dragY + dy).coerceAtLeast(0f) },
                        onDragCancel = { dragY = 0f },
                        onDragEnd = {
                            if (dragY > threshold) onCollapse()
                            dragY = 0f
                        }
                    )
                }
            )
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (lyricsVisible) {
                    LyricsPage(
                        track = track,
                        lines = uiState.currentLyrics.lines,
                        positionMs = position,
                        isLoading = uiState.isLoadingLyrics,
                        onSeekTo = onSeekTo,
                        onImportLyrics = onImportLyrics,
                        modifier = swipePage,
                        hasError = uiState.playbackError != null
                    ) {
                        uiState.playbackError?.let { CompactErrorBar(it, onRetryError) }
                        playback()
                    }
                } else if (maxWidth >= 600.dp && maxWidth > maxHeight) {
                    Row(
                        Modifier.widthIn(max = 1000.dp).fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        stage(Modifier.weight(0.47f).fillMaxHeight())
                        Column(
                            modifier = Modifier.weight(0.53f).verticalScroll(rememberScrollState())
                        ) {
                            controls()
                        }
                    }
                } else {
                    val errorHeight = if (uiState.playbackError == null) 0.dp else 76.dp
                    val bufferingHeight = if (uiState.isBuffering) 22.dp else 0.dp
                    val extraTextHeight = 120.dp * (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f)
                    val available = maxHeight - 378.dp - errorHeight - bufferingHeight - extraTextHeight
                    val stageHeight = available.coerceIn(140.dp, (maxWidth * 0.92f).coerceIn(140.dp, 418.dp))
                    Column(
                        modifier = Modifier
                            .widthIn(max = 530.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .heightIn(min = maxHeight),
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        stage(Modifier.fillMaxWidth().height(stageHeight))
                        controls()
                    }
                }
            }
        }
    }

    if (showQuality) {
        AudioSpecBottomSheet(
            track = track,
            uiState = uiState,
            spec = spec,
            canChooseQuality = canChooseQuality,
            isCached = isCached,
            onQualityChange = onQualityChange,
            onDismiss = { showQuality = false }
        )
    }
}

@Composable
private fun PlayerHeader(
    lyricsVisible: Boolean,
    onCollapse: () -> Unit,
    onSelectPage: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier.widthIn(max = 1000.dp).fillMaxWidth().padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        IconButton(onClick = onCollapse, modifier = Modifier.align(Alignment.CenterStart).background(VinylColors.Panel, CircleShape)) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "收起", modifier = Modifier.size(28.dp))
        }
        Row(
            modifier = Modifier.padding(horizontal = 48.dp)
                .width(148.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.5f))
                .background(VinylColors.Panel, CircleShape).padding(4.dp)
                .selectableGroup()
        ) {
            PlayerTab("唱片", selected = !lyricsVisible) { onSelectPage(false) }
            PlayerTab("歌词", selected = lyricsVisible) { onSelectPage(true) }
        }
    }
}

@Composable
private fun RowScope.PlayerTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.weight(1f).clip(CircleShape)
            .then(if (selected) Modifier.background(VinylColors.Tile) else Modifier)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .heightIn(min = 44.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label, style = MaterialTheme.typography.titleMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) VinylColors.TileInk else VinylColors.SecondaryInk, maxLines = 1
        )
    }
}

@Composable
private fun SongDetails(
    track: Track,
    isFavorite: Boolean,
    isBuffering: Boolean,
    bytesPerSecond: Long,
    onFavorite: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                track.title,
                style = MaterialTheme.typography.headlineMedium,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                listOf(track.artist, track.album).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = VinylColors.SecondaryInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onFavorite, modifier = Modifier.align(Alignment.CenterEnd).background(VinylColors.Panel, CircleShape)) {
            Icon(
                if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isFavorite) "取消喜欢" else "我喜欢",
                tint = if (isFavorite) VinylColors.Rose else VinylColors.Ink
            )
        }
    }
    if (isBuffering) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CircularProgressIndicator(Modifier.size(14.dp), color = VinylColors.Accent, strokeWidth = 2.dp)
            Text(formatTransferSpeed(bytesPerSecond) ?: "缓冲中", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaybackTimeline(
    position: Long,
    duration: Long,
    onScrub: (Float) -> Unit,
    onCommit: () -> Unit
) {
    val slider = remember { SliderState() }
    val fraction = (position.toFloat() / duration).coerceIn(0f, 1f)
    SideEffect { slider.value = fraction }
    Slider(
        state = slider,
        onValueChange = onScrub,
        onValueChangeFinished = onCommit,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "播放进度" },
        thumb = {
            Box(Modifier.size(13.dp).background(VinylColors.Ink, CircleShape))
        },
        track = { state ->
            Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(VinylColors.HairlineBorder)) {
                Box(
                    Modifier.fillMaxWidth(state.value.coerceIn(0f, 1f))
                        .fillMaxHeight().background(Brush.horizontalGradient(listOf(VinylColors.Accent, VinylColors.Rose)))
                )
            }
        }
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(Track.formatDuration(position), style = MaterialTheme.typography.labelMedium, color = VinylColors.SecondaryInk)
        Text(Track.formatDuration(duration), style = MaterialTheme.typography.labelMedium, color = VinylColors.SecondaryInk)
    }
}

@Composable
private fun Transport(
    mode: PlaybackMode,
    playing: Boolean,
    onCycleMode: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenQueue: () -> Unit
) {
    val (modeIcon, label) = when (mode) {
        PlaybackMode.SEQUENTIAL -> Icons.Rounded.ViewAgenda to "顺序播放"
        PlaybackMode.REPEAT_ALL -> Icons.Rounded.Repeat to "列表循环"
        PlaybackMode.REPEAT_ONE -> Icons.Rounded.RepeatOne to "单曲循环"
        PlaybackMode.SHUFFLE -> Icons.Rounded.Shuffle to "随机播放"
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onCycleMode) {
            Icon(modeIcon, contentDescription = "播放模式，$label")
        }
        IconButton(onClick = onSkipPrevious) {
            Icon(Icons.Rounded.SkipPrevious, contentDescription = "上一首", modifier = Modifier.size(34.dp))
        }
        IconButton(
            onClick = onTogglePlayPause,
            modifier = Modifier.size(68.dp).background(
                Brush.verticalGradient(listOf(Color(0xFFFFE3BA), Color(0xFFFFA342))), CircleShape
            )
        ) {
            Icon(
                if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (playing) "暂停" else "播放",
                tint = VinylColors.TileInk,
                modifier = Modifier.size(36.dp)
            )
        }
        IconButton(onClick = onSkipNext) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "下一首", modifier = Modifier.size(34.dp))
        }
        IconButton(onClick = onOpenQueue) {
            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "播放队列")
        }
    }
}

@Composable
private fun PlayerTools(
    track: Track,
    trackKey: String,
    uiState: MusicUiState,
    isCached: Boolean,
    onAddToPlaylist: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenPlaybackSpeed: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onCache: () -> Unit
) {
    val timer = uiState.sleepTimer
    val timerLabel = when (timer.mode) {
        SleepTimerMode.OFF -> "定时"
        SleepTimerMode.STOP_AFTER_TRACK -> "本首停"
        SleepTimerMode.COUNTDOWN -> "${(timer.remainingSeconds + 59) / 60} 分"
    }
    val progress = uiState.preCacheProgress
    val caching = progress.active && trackKey == progress.currentTrackKey
    val pending = remember(progress.active, progress.pendingTracks, trackKey) {
        progress.active && progress.pendingTracks.any { it.stableKey == trackKey }
    }
    val cacheLabel = when {
        !track.isRemoteStream -> "本机"
        isCached -> "已缓存"
        caching -> "${progress.currentTrackPercent}%"
        pending -> "排队中"
        else -> "缓存"
    }
    val canCache = track.isRemoteStream && !isCached && !caching && !pending
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(24.dp))
            .background(VinylColors.Panel).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlayerTool(
            label = "加歌单",
            icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
            active = false,
            onClick = onAddToPlaylist
        )
        PlayerTool(
            label = "均衡器",
            icon = Icons.Rounded.Tune,
            active = uiState.equalizer.enabled || uiState.equalizer.bassBoostEnabled,
            onClick = onOpenEqualizer
        )
        PlayerTool(
            label = "倍速",
            topText = "${uiState.playbackSpeed}×",
            active = uiState.playbackSpeed != 1f,
            onClick = onOpenPlaybackSpeed
        )
        PlayerTool(
            label = timerLabel,
            icon = Icons.Rounded.Timer,
            active = timer.isActive,
            onClick = onOpenSleepTimer
        )
        PlayerTool(
            label = cacheLabel,
            icon = when {
                !track.isRemoteStream -> Icons.Rounded.PhoneAndroid
                isCached -> Icons.Rounded.CheckCircleOutline
                else -> Icons.Rounded.FileDownload
            },
            active = isCached || caching || pending,
            onClick = if (canCache) onCache else null
        )
    }
}

@Composable
private fun RowScope.PlayerTool(
    label: String,
    active: Boolean,
    onClick: (() -> Unit)?,
    icon: ImageVector? = null,
    topText: String = ""
) {
    val color = if (active) VinylColors.Accent else VinylColors.SecondaryInk
    Column(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(20.dp))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(21.dp))
        } else {
            Text(
                topText, color = color, fontSize = 14.sp, lineHeight = 21.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1
            )
        }
        Text(
            label, color = color, style = MaterialTheme.typography.labelMedium,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactErrorBar(
    error: PlaybackErrorUi,
    onRetry: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = VinylColors.ErrorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = VinylColors.ErrorCrimson, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = error.title,
                style = MaterialTheme.typography.bodyMedium,
                color = VinylColors.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VinylColors.Accent,
                    contentColor = VinylColors.OnAccent
                ),
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
            ) {
                Text("重试", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun formatTransferSpeed(bytesPerSec: Long): String? {
    if (bytesPerSec <= 0L) return null
    return if (bytesPerSec >= 1024L * 1024L) {
        String.format(Locale.US, "%.1f MB/s", bytesPerSec / (1024.0 * 1024.0))
    } else {
        "${(bytesPerSec / 1024L).coerceAtLeast(1L)} KB/s"
    }
}
