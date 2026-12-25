package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luxiaozhouljt.hifimusic.core.model.AudioQualityTier
import com.luxiaozhouljt.hifimusic.core.model.PlaybackMode
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.core.model.TrackSourceType
import com.luxiaozhouljt.hifimusic.player.SleepTimerMode
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState
import com.luxiaozhouljt.hifimusic.viewmodel.PlaybackErrorUi
import com.luxiaozhouljt.hifimusic.viewmodel.PlaybackProgressState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.StateFlow

@Composable
fun NowPlayingScreen(
    uiState: MusicUiState,
    playbackProgress: StateFlow<PlaybackProgressState>,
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
    val progressState by playbackProgress.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    var lyricsVisible by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = lyricsVisible) { lyricsVisible = false }
    var showQuality by rememberSaveable(key) { mutableStateOf(false) }
    val isCached = key in uiState.cachedTrackKeys
    val canChooseQuality = track.sourceType == TrackSourceType.NAVIDROME_SUBSONIC && !isCached
    val duration = progressState.durationMs.coerceAtLeast(track.durationMs).coerceAtLeast(1L)
    var scrubbing by remember(key) { mutableStateOf<Float?>(null) }
    val position = scrubbing?.let { (it * duration).toLong() }
        ?: progressState.positionMs.coerceIn(0L, duration)
    val spec = remember(
        track, uiState.liveDecodedMeta, uiState.playbackQualityKbps, uiState.isOnWifi,
        uiState.wifiQualityKbps, uiState.cellularQualityKbps, isCached
    ) { audioSpec(track, uiState, canChooseQuality) }
    val qualityPillLabel = remember(track, spec, uiState.playbackQualityKbps, uiState.isOnWifi, uiState.wifiQualityKbps, uiState.cellularQualityKbps, canChooseQuality) {
        compactQualityBadge(track, spec, uiState, canChooseQuality)
    }

    var dragY by remember { mutableFloatStateOf(0f) }
    val offsetY by animateFloatAsState(
        targetValue = dragY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "collapse"
    )

    val lyricsSwipe = Modifier.pointerInput(lyricsVisible) {
        var dx = 0f
        val threshold = 40.dp.toPx()
        detectHorizontalDragGestures(
            onDragStart = { dx = 0f },
            onHorizontalDrag = { _, delta -> dx += delta },
            onDragEnd = {
                if (lyricsVisible && dx > threshold) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    lyricsVisible = false
                }
            }
        )
    }

    // Combined axis-locked gesture on the vinyl stage: swipe left -> lyrics, swipe down -> collapse player.
    val stageGesture = Modifier.pointerInput(lyricsVisible) {
        var dx = 0f
        var dy = 0f
        var axis = 0 // 0 = undecided, 1 = horizontal, 2 = vertical
        val horizThreshold = 42.dp.toPx()
        val collapseThreshold = 78.dp.toPx()
        val slop = 10.dp.toPx()
        detectDragGestures(
            onDragStart = {
                dx = 0f
                dy = 0f
                axis = 0
            },
            onDragCancel = {
                dragY = 0f
            },
            onDragEnd = {
                if (axis == 1 && !lyricsVisible && dx < -horizThreshold) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    lyricsVisible = true
                } else if (axis == 2 && dragY > collapseThreshold) {
                    onCollapse()
                }
                dragY = 0f
            },
            onDrag = { _, dragAmount ->
                dx += dragAmount.x
                dy += dragAmount.y
                if (axis == 0 && (abs(dx) > slop || abs(dy) > slop)) {
                    axis = if (abs(dx) > abs(dy)) 1 else 2
                }
                if (axis == 2) {
                    dragY = (dragY + dragAmount.y).coerceAtLeast(0f)
                }
            }
        )
    }

    val stage: @Composable (Modifier) -> Unit = { modifier ->
        BoxWithConstraints(modifier.then(stageGesture), contentAlignment = Alignment.Center) {
            val diameter = minOf(maxWidth * 0.90f, maxHeight * 0.98f, 412.dp)
            Box(
                modifier = Modifier
                    .size(diameter)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClickLabel = "查看歌词",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            lyricsVisible = true
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                RecordPlayer(track.artworkUri, uiState.isPlaying, diameter)
            }
        }
    }
    val playback: @Composable () -> Unit = {
        PlaybackTimeline(
            position = position,
            duration = duration,
            isScrubbing = scrubbing != null,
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            uiState.playbackError?.let { error ->
                CompactErrorBar(
                    error = error,
                    onRetry = onRetryError,
                    onSkipNext = onSkipNext
                )
            }

            // Plan A: Editorial left-aligned title + paired Favorite & Add-to-Playlist actions
            SongDetails(
                track = track,
                isFavorite = key in uiState.favoriteKeys,
                isBuffering = uiState.isBuffering,
                bytesPerSecond = progressState.networkBytesPerSec,
                onFavorite = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleFavorite(track)
                },
                onAddToPlaylist = { onAddToPlaylist(track) }
            )
            Spacer(Modifier.height(4.dp))
            playback()
            // Plan A: Minimal borderless 4-icon tool bar
            PlayerTools(
                track = track,
                trackKey = key,
                uiState = uiState,
                isCached = isCached,
                onOpenEqualizer = onOpenEqualizer,
                onOpenPlaybackSpeed = onOpenPlaybackSpeed,
                onOpenSleepTimer = onOpenSleepTimer,
                onCache = { onCacheCurrentTrack(track) }
            )
        }
    }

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
            // Plan A Balanced Header: Collapse left | [唱片|歌词] center | Quality pill right
            PlayerHeader(
                lyricsVisible = lyricsVisible,
                qualityLabel = qualityPillLabel,
                onCollapse = onCollapse,
                onSelectPage = { lyricsVisible = it },
                onOpenQuality = { showQuality = true },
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
                        modifier = lyricsSwipe,
                        hasError = uiState.playbackError != null
                    ) {
                        uiState.playbackError?.let {
                            CompactErrorBar(error = it, onRetry = onRetryError, onSkipNext = onSkipNext)
                        }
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
                    val errorHeight = if (uiState.playbackError == null) 0.dp else 92.dp
                    val bufferingHeight = if (uiState.isBuffering) 22.dp else 0.dp
                    val extraTextHeight = 108.dp * (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f)
                    val available = maxHeight - 322.dp - errorHeight - bufferingHeight - extraTextHeight
                    val stageHeight = available.coerceIn(160.dp, (maxWidth * 0.94f).coerceIn(160.dp, 424.dp))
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
    qualityLabel: String,
    onCollapse: () -> Unit,
    onSelectPage: (Boolean) -> Unit,
    onOpenQuality: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier.widthIn(max = 1000.dp).fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        IconButton(
            onClick = onCollapse,
            modifier = Modifier.align(Alignment.CenterStart).background(VinylColors.Panel, CircleShape)
        ) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "收起", modifier = Modifier.size(26.dp))
        }
        Row(
            modifier = Modifier
                .width(136.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.45f))
                .background(VinylColors.Panel, CircleShape)
                .padding(4.dp)
                .selectableGroup()
        ) {
            PlayerTab("唱片", selected = !lyricsVisible) { onSelectPage(false) }
            PlayerTab("歌词", selected = lyricsVisible) { onSelectPage(true) }
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .heightIn(min = 38.dp)
                .clip(CircleShape)
                .background(VinylColors.AccentContainer)
                .clickable(role = Role.Button, onClickLabel = "音质与音频信息", onClick = onOpenQuality)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = qualityLabel,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = VinylColors.Accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RowScope.PlayerTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.weight(1f).clip(CircleShape)
            .then(if (selected) Modifier.background(VinylColors.Tile) else Modifier)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .heightIn(min = 40.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) VinylColors.TileInk else VinylColors.SecondaryInk,
            maxLines = 1
        )
    }
}

@Composable
private fun SongDetails(
    track: Track,
    isFavorite: Boolean,
    isBuffering: Boolean,
    bytesPerSecond: Long,
    onFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    track.title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    listOf(track.artist, track.album).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = VinylColors.SecondaryInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                IconButton(
                    onClick = onFavorite,
                    modifier = Modifier.size(42.dp).background(VinylColors.Panel, CircleShape)
                ) {
                    Icon(
                        if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isFavorite) "取消喜欢" else "我喜欢",
                        tint = if (isFavorite) VinylColors.Rose else VinylColors.Ink,
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(
                    onClick = onAddToPlaylist,
                    modifier = Modifier.size(42.dp).background(VinylColors.Panel, CircleShape)
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = "加入歌单",
                        tint = VinylColors.Ink,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
        if (isBuffering) {
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CircularProgressIndicator(Modifier.size(13.dp), color = VinylColors.Accent, strokeWidth = 2.dp)
                Text(
                    formatTransferSpeed(bytesPerSecond) ?: "缓冲中",
                    style = MaterialTheme.typography.labelMedium,
                    color = VinylColors.SecondaryInk
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaybackTimeline(
    position: Long,
    duration: Long,
    isScrubbing: Boolean,
    onScrub: (Float) -> Unit,
    onCommit: () -> Unit
) {
    val slider = remember { SliderState() }
    val fraction = (position.toFloat() / duration).coerceIn(0f, 1f)
    LaunchedEffect(fraction, isScrubbing) {
        if (!isScrubbing) slider.value = fraction
    }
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
                        .fillMaxHeight()
                        .background(Brush.horizontalGradient(listOf(VinylColors.Accent, VinylColors.Rose)))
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
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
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
            modifier = Modifier.size(66.dp).background(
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

/** Plan A minimal borderless 4-icon bottom utility bar. */
@Composable
private fun PlayerTools(
    track: Track,
    trackKey: String,
    uiState: MusicUiState,
    isCached: Boolean,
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
    val cacheColor = when {
        isCached -> VinylColors.LosslessEmerald
        caching || pending -> VinylColors.Accent
        else -> VinylColors.SecondaryInk
    }

    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlayerTool(
            label = "均衡器",
            icon = Icons.Rounded.Tune,
            tint = if (uiState.equalizer.enabled || uiState.equalizer.bassBoostEnabled) VinylColors.Accent else VinylColors.SecondaryInk,
            onClick = onOpenEqualizer
        )
        PlayerTool(
            label = "倍速",
            topText = "${uiState.playbackSpeed}×",
            tint = if (uiState.playbackSpeed != 1f) VinylColors.Accent else VinylColors.SecondaryInk,
            onClick = onOpenPlaybackSpeed
        )
        PlayerTool(
            label = timerLabel,
            icon = Icons.Rounded.Timer,
            tint = if (timer.isActive) VinylColors.Accent else VinylColors.SecondaryInk,
            onClick = onOpenSleepTimer
        )
        PlayerTool(
            label = cacheLabel,
            icon = when {
                !track.isRemoteStream -> Icons.Rounded.PhoneAndroid
                isCached -> Icons.Rounded.CheckCircleOutline
                else -> Icons.Rounded.FileDownload
            },
            tint = cacheColor,
            onClick = if (canCache) onCache else null
        )
    }
}

@Composable
private fun RowScope.PlayerTool(
    label: String,
    tint: Color,
    onClick: (() -> Unit)?,
    icon: ImageVector? = null,
    topText: String = ""
) {
    Column(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
        } else {
            Text(
                topText,
                color = tint,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
        Text(
            label,
            color = tint,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactErrorBar(
    error: PlaybackErrorUi,
    onRetry: () -> Unit,
    onSkipNext: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = VinylColors.ErrorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = VinylColors.ErrorCrimson, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = error.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = VinylColors.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (error.detail.isNotBlank()) {
                    Text(
                        text = error.detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = VinylColors.SecondaryInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            TextButton(
                onClick = onSkipNext,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text("下一首", style = MaterialTheme.typography.labelMedium, color = VinylColors.Ink)
            }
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

private fun compactQualityBadge(
    track: Track,
    spec: PlaybackAudioSpec,
    uiState: MusicUiState,
    canChooseQuality: Boolean
): String {
    if (canChooseQuality) {
        val rate = uiState.playbackQualityKbps ?: if (uiState.isOnWifi) uiState.wifiQualityKbps else uiState.cellularQualityKbps
        if (rate > 0) return "${rate}k"
    }
    if (track.qualityInfo.tier == AudioQualityTier.HI_RES) return "Hi-Res"
    val fmt = spec.summary.substringBefore(" ·").trim()
    return when {
        fmt in setOf("FLAC", "WAV", "ALAC", "AAC", "MP3", "OGG", "OPUS", "DSD") -> fmt
        track.qualityInfo.formatLabel != "AUDIO" -> track.qualityInfo.formatLabel
        canChooseQuality -> "音质"
        else -> "音频"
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
