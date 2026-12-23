package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxiaozhouljt.hifimusic.core.lyrics.LrcParser
import com.luxiaozhouljt.hifimusic.core.model.LyricLine
import com.luxiaozhouljt.hifimusic.core.model.PlaybackMode
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.player.SleepTimerMode
import com.luxiaozhouljt.hifimusic.ui.components.CoverArtwork
import com.luxiaozhouljt.hifimusic.ui.components.DualAnalogVuMeter
import com.luxiaozhouljt.hifimusic.ui.components.FluidCoverBackdrop
import com.luxiaozhouljt.hifimusic.ui.components.HiFiSpectrumBars
import com.luxiaozhouljt.hifimusic.ui.components.LuxuryVinylTurntable
import com.luxiaozhouljt.hifimusic.ui.components.QualityBadgePill
import com.luxiaozhouljt.hifimusic.ui.components.rememberCoverAmbientColor
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState
import com.luxiaozhouljt.hifimusic.viewmodel.PlaybackErrorUi
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class StageMode(val label: String) {
    VINYL("黑胶唱机"),
    MASTER("母带仪表"),
    LYRICS("沉浸歌词")
}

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
    onOpenQueue: () -> Unit,
    onOpenAudioTools: () -> Unit,
    onImportLyrics: () -> Unit,
    onCacheCurrentTrack: (Track) -> Unit,
    onRetryError: () -> Unit
) {
    val track = uiState.currentTrack ?: return
    val haptic = LocalHapticFeedback.current
    var stageMode by rememberSaveable { mutableStateOf(StageMode.VINYL) }
    var useVuMeter by rememberSaveable { mutableStateOf(true) }
    var showSignalChain by remember { mutableStateOf(false) }

    val ambientColor = rememberCoverAmbientColor(track.artworkUri)
    val effectiveDuration = uiState.durationMs.coerceAtLeast(track.durationMs).coerceAtLeast(1L)
    var isSeeking by remember { mutableStateOf(false) }
    var sliderPos by remember { mutableFloatStateOf(0f) }
    val displayPosMs = if (isSeeking) sliderPos.toLong() else uiState.positionMs.coerceIn(0L, effectiveDuration)

    // Interactive swipe-down dismiss offset on header
    var dismissDragY by remember { mutableFloatStateOf(0f) }
    val animatedOffsetY by animateFloatAsState(
        targetValue = dismissDragY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dismissY"
    )

    val isFav = track.stableKey in uiState.favoriteKeys
    val favScale by animateFloatAsState(
        targetValue = if (isFav) 1.15f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "favPop"
    )
    val isCached = track.stableKey in uiState.cachedTrackKeys

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, animatedOffsetY.roundToInt().coerceAtLeast(0)) }
    ) {
        FluidCoverBackdrop(
            artworkUri = track.artworkUri,
            ambientColor = ambientColor,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Drag-down dismissable Top Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dismissDragY > 150f) {
                                    onCollapse()
                                }
                                dismissDragY = 0f
                            },
                            onDragCancel = { dismissDragY = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                dismissDragY = (dismissDragY + dragAmount).coerceAtLeast(0f)
                            }
                        )
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.24f))
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onCollapse) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "收起播放页",
                            tint = VinylColors.MistText,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            ),
                            color = VinylColors.MistText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${track.artist} · ${track.album}",
                            style = MaterialTheme.typography.labelMedium,
                            color = VinylColors.MutedSlateText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onOpenAudioTools) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "声学工具",
                            tint = if (uiState.equalizer.enabled || uiState.sleepTimer.isActive) {
                                VinylColors.AmberGold
                            } else {
                                VinylColors.MistText
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Frosted Mode Segmented Switcher
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = VinylColors.GlassCard,
                border = BorderStroke(0.8.dp, VinylColors.GlassBorderBrush)
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    StageMode.entries.forEach { mode ->
                        val active = stageMode == mode
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (active) VinylColors.AmberContainer else Color.Transparent,
                            border = if (active) BorderStroke(0.75.dp, VinylColors.AmberGold.copy(alpha = 0.55f)) else null,
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    stageMode = mode
                                }
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) VinylColors.ChampagneGold else VinylColors.MutedSlateText,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Interactive Central Stage (Swipe left/right to skip in Vinyl & Master modes)
            var stageDragX by remember { mutableFloatStateOf(0f) }
            val swipeSkipModifier = Modifier.pointerInput(track.stableKey) {
                detectHorizontalDragGestures(
                    onDragStart = { stageDragX = 0f },
                    onDragEnd = {
                        if (stageDragX < -95f) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSkipNext()
                        } else if (stageDragX > 95f) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSkipPrevious()
                        }
                        stageDragX = 0f
                    },
                    onDragCancel = { stageDragX = 0f },
                    onHorizontalDrag = { _, delta -> stageDragX += delta }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = stageMode,
                    label = "stageContent"
                ) { mode ->
                    when (mode) {
                        StageMode.VINYL -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(swipeSkipModifier),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .clickable { stageMode = StageMode.LYRICS },
                                    contentAlignment = Alignment.Center
                                ) {
                                    LuxuryVinylTurntable(
                                        artworkUri = track.artworkUri,
                                        isPlaying = uiState.isPlaying
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                // Subtle live real-time PCM spectrum strip under turntable
                                HiFiSpectrumBars(
                                    telemetry = uiState.audioTelemetry,
                                    isPlaying = uiState.isPlaying,
                                    height = 30.dp,
                                    modifier = Modifier.padding(horizontal = 18.dp)
                                )
                            }
                        }

                        StageMode.MASTER -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(swipeSkipModifier),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CoverArtwork(
                                    artworkUri = track.artworkUri,
                                    contentDescription = track.title,
                                    size = 240.dp,
                                    cornerRadius = 22.dp,
                                    modifier = Modifier
                                        .fillMaxWidth(0.68f)
                                        .aspectRatio(1f)
                                        .shadow(20.dp, RoundedCornerShape(22.dp))
                                        .clickable { stageMode = StageMode.LYRICS }
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                // Toggle between vintage Dual Analog VU Meter and 16-Band Spectrum
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            useVuMeter = !useVuMeter
                                        }
                                ) {
                                    if (useVuMeter) {
                                        DualAnalogVuMeter(
                                            telemetry = uiState.audioTelemetry,
                                            isPlaying = uiState.isPlaying
                                        )
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = VinylColors.GlassCard,
                                            border = BorderStroke(0.8.dp, VinylColors.GlassBorderBrush)
                                        ) {
                                            HiFiSpectrumBars(
                                                telemetry = uiState.audioTelemetry,
                                                isPlaying = uiState.isPlaying,
                                                height = 70.dp,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        StageMode.LYRICS -> {
                            AppleStyleLyricsStage(
                                lines = uiState.currentLyrics.lines,
                                positionMs = displayPosMs,
                                isLoading = uiState.isLoadingLyrics,
                                onSeekTo = { target ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSeekTo(target)
                                },
                                onTapSwitchBack = { stageMode = StageMode.VINYL },
                                onImportLyrics = onImportLyrics
                            )
                        }
                    }
                }
            }

            // Granular Playback Error Banner
            AnimatedVisibility(
                visible = uiState.playbackError != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                uiState.playbackError?.let { error ->
                    PlaybackErrorBanner(
                        error = error,
                        onRetry = onRetryError,
                        onSkipNext = onSkipNext
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Clickable Hi-Fi Signal Chain Pill + Live Buffering / Speed
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = VinylColors.GlassCard,
                border = BorderStroke(0.75.dp, VinylColors.GlassBorderBrush),
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { showSignalChain = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    QualityBadgePill(quality = track.qualityInfo)
                    Text(
                        text = buildHonestAudioSpecText(track, uiState),
                        style = MaterialTheme.typography.labelMedium,
                        color = VinylColors.MutedSlateText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isCached) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDone,
                            contentDescription = "已离线缓存",
                            tint = VinylColors.LosslessEmerald,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (uiState.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 1.8.dp,
                            color = VinylColors.AmberGold
                        )
                        val speedText = formatTransferSpeed(uiState.networkBytesPerSec)
                        if (speedText != null) {
                            Text(
                                text = speedText,
                                style = MaterialTheme.typography.labelSmall,
                                color = VinylColors.ChampagneGold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Floating timestamp bubble while scrubbing
            AnimatedVisibility(visible = isSeeking) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VinylColors.AmberGold,
                    modifier = Modifier.padding(bottom = 2.dp)
                ) {
                    Text(
                        text = "${Track.formatDuration(displayPosMs)} / ${Track.formatDuration(effectiveDuration)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = VinylColors.ObsidianBg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }

            // Seek Slider
            Slider(
                value = displayPosMs.toFloat().coerceIn(0f, effectiveDuration.toFloat()),
                onValueChange = { value ->
                    isSeeking = true
                    sliderPos = value
                },
                onValueChangeFinished = {
                    val target = sliderPos.toLong()
                    isSeeking = false
                    onSeekTo(target)
                },
                valueRange = 0f..effectiveDuration.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = VinylColors.ChampagneGold,
                    activeTrackColor = VinylColors.AmberGold,
                    inactiveTrackColor = VinylColors.HairlineBorder.copy(alpha = 0.7f)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = Track.formatDuration(displayPosMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = VinylColors.MutedSlateText
                )
                Text(
                    text = Track.formatDuration(effectiveDuration),
                    style = MaterialTheme.typography.labelMedium,
                    color = VinylColors.MutedSlateText
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Main Transport Controls with Tactile Haptic Feedback
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCycleMode()
                }) {
                    val (modeIcon, modeColor) = when (uiState.queueState.mode) {
                        PlaybackMode.SEQUENTIAL -> Icons.Rounded.ViewAgenda to VinylColors.MutedSlateText
                        PlaybackMode.REPEAT_ALL -> Icons.Rounded.Repeat to VinylColors.AmberGold
                        PlaybackMode.REPEAT_ONE -> Icons.Rounded.RepeatOne to VinylColors.AmberGold
                        PlaybackMode.SHUFFLE -> Icons.Rounded.Shuffle to VinylColors.AmberGold
                    }
                    Icon(
                        imageVector = modeIcon,
                        contentDescription = "切换播放模式",
                        tint = modeColor,
                        modifier = Modifier.size(24.dp)
                    )
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSkipPrevious()
                    },
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "上一首",
                        tint = VinylColors.MistText,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = VinylColors.AmberGold,
                    shadowElevation = 14.dp,
                    modifier = Modifier
                        .size(70.dp)
                        .clip(CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onTogglePlayPause()
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (uiState.isPlaying) "暂停" else "播放",
                            tint = VinylColors.ObsidianBg,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSkipNext()
                    },
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "下一首",
                        tint = VinylColors.MistText,
                        modifier = Modifier.size(36.dp)
                    )
                }

                IconButton(onClick = onOpenQueue) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "播放队列",
                        tint = VinylColors.MistText,
                        modifier = Modifier.size(25.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Secondary Luxury Tools Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickControlChip(
                    icon = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    label = if (isFav) "已收藏" else "收藏",
                    highlighted = isFav,
                    iconModifier = Modifier.scale(favScale),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleFavorite(track)
                    }
                )
                if (track.isRemoteStream) {
                    QuickControlChip(
                        icon = if (isCached) Icons.Rounded.CloudDone else Icons.Rounded.CloudDownload,
                        label = if (isCached) "已缓存" else "离线缓存",
                        highlighted = isCached,
                        onClick = { onCacheCurrentTrack(track) }
                    )
                } else {
                    QuickControlChip(
                        icon = Icons.Rounded.Speed,
                        label = String.format(Locale.US, "%.2gx", uiState.playbackSpeed),
                        highlighted = uiState.playbackSpeed != 1.0f,
                        onClick = onOpenAudioTools
                    )
                }
                val sleepLabel = when (uiState.sleepTimer.mode) {
                    SleepTimerMode.OFF -> "定时"
                    SleepTimerMode.STOP_AFTER_TRACK -> "本首停"
                    SleepTimerMode.COUNTDOWN -> {
                        val min = uiState.sleepTimer.remainingSeconds / 60
                        val sec = uiState.sleepTimer.remainingSeconds % 60
                        String.format(Locale.US, "%02d:%02d", min, sec)
                    }
                }
                QuickControlChip(
                    icon = Icons.Rounded.Bedtime,
                    label = sleepLabel,
                    highlighted = uiState.sleepTimer.isActive,
                    onClick = onOpenAudioTools
                )
                QuickControlChip(
                    icon = Icons.Rounded.GraphicEq,
                    label = if (uiState.equalizer.enabled) "EQ 开" else "EQ",
                    highlighted = uiState.equalizer.enabled,
                    onClick = onOpenAudioTools
                )
                QuickControlChip(
                    icon = Icons.Rounded.Subtitles,
                    label = "载入LRC",
                    highlighted = false,
                    onClick = onImportLyrics
                )
            }
        }
    }

    if (showSignalChain) {
        SignalChainBottomSheet(
            track = track,
            uiState = uiState,
            isCached = isCached,
            onDismiss = { showSignalChain = false }
        )
    }
}

@Composable
private fun AppleStyleLyricsStage(
    lines: List<LyricLine>,
    positionMs: Long,
    isLoading: Boolean,
    onSeekTo: (Long) -> Unit,
    onTapSwitchBack: () -> Unit,
    onImportLyrics: () -> Unit
) {
    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = VinylColors.AmberGold, strokeWidth = 2.dp)
        }
        return
    }

    if (lines.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onTapSwitchBack),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.Lyrics,
                contentDescription = null,
                tint = VinylColors.DimText,
                modifier = Modifier.size(46.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "当前曲目暂无同步歌词",
                style = MaterialTheme.typography.titleMedium,
                color = VinylColors.MutedSlateText
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "支持 Navidrome 同步歌词、WebDAV 同目录 .lrc 或手动导入",
                style = MaterialTheme.typography.labelMedium,
                color = VinylColors.DimText,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(
                onClick = onImportLyrics,
                border = BorderStroke(0.9.dp, VinylColors.AmberGold.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("导入本地 .lrc 歌词文件", color = VinylColors.ChampagneGold)
            }
        }
        return
    }

    val listState = rememberLazyListState()
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    var isPreviewMode by remember { mutableStateOf(false) }

    val activeIndex = remember(lines, positionMs) {
        LrcParser.findActiveLineIndex(lines, positionMs)
    }

    LaunchedEffect(isDragged, listState.isScrollInProgress) {
        if (isDragged) {
            isPreviewMode = true
        } else if (isPreviewMode && !listState.isScrollInProgress) {
            delay(3_500L)
            isPreviewMode = false
        }
    }

    val previewLineIndex by remember(lines) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
            val closest = layoutInfo.visibleItemsInfo.minByOrNull { item ->
                abs((item.offset + item.size / 2) - viewportCenter)
            }
            (closest?.index ?: activeIndex.coerceAtLeast(0)).coerceIn(0, lines.lastIndex)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val halfHeight = maxHeight / 2
        val halfHeightPx = with(LocalDensity.current) { halfHeight.roundToPx() }

        LaunchedEffect(activeIndex, isPreviewMode) {
            if (!isPreviewMode && activeIndex in lines.indices) {
                runCatching {
                    listState.animateScrollToItem(
                        index = activeIndex,
                        scrollOffset = -(halfHeightPx / 3)
                    )
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = (halfHeight - 40.dp).coerceAtLeast(52.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            itemsIndexed(
                items = lines,
                key = { idx, line -> "lrc_${idx}_${line.timeMs}" }
            ) { idx, line ->
                val isCurrent = idx == activeIndex
                val distance = if (activeIndex >= 0) abs(idx - activeIndex) else 2
                val targetAlpha = when {
                    isPreviewMode && idx == previewLineIndex -> 0.96f
                    isCurrent -> 1.0f
                    distance == 1 -> 0.52f
                    distance == 2 -> 0.34f
                    else -> 0.22f
                }
                val animAlpha by animateFloatAsState(targetValue = targetAlpha, label = "lrcAlpha")
                val animScale by animateFloatAsState(
                    targetValue = if (isCurrent) 1.05f else 0.96f,
                    animationSpec = spring(stiffness = Spring.StiffnessLow),
                    label = "lrcScale"
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .scale(animScale)
                        .alpha(animAlpha)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            isPreviewMode = false
                            onSeekTo(line.timeMs)
                        }
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = line.primaryText,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = if (isCurrent) 20.sp else 16.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            lineHeight = 27.sp
                        ),
                        color = if (isCurrent) VinylColors.ChampagneGold else VinylColors.MistText,
                        textAlign = TextAlign.Center
                    )
                    if (!line.secondaryText.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = line.secondaryText!!,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = if (isCurrent) 14.sp else 12.sp
                            ),
                            color = if (isCurrent) VinylColors.MistText else VinylColors.MutedSlateText,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Frosted Glass Timeline Preview Bar on Drag
        AnimatedVisibility(
            visible = isPreviewMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            val previewLine = lines.getOrNull(previewLineIndex)
            if (previewLine != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VinylColors.GlassCard,
                        border = BorderStroke(0.8.dp, VinylColors.AmberGold.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = Track.formatDuration(previewLine.timeMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = VinylColors.ChampagneGold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                        color = VinylColors.AmberGold.copy(alpha = 0.42f)
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = VinylColors.AmberGold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                isPreviewMode = false
                                onSeekTo(previewLine.timeMs)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = "跳转到此处",
                                tint = VinylColors.ObsidianBg,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "跳转",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = VinylColors.ObsidianBg
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SignalChainBottomSheet(
    track: Track,
    uiState: MusicUiState,
    isCached: Boolean,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = VinylColors.SlateCard,
        contentColor = VinylColors.MistText
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Hi-Fi 音频信号链路", style = MaterialTheme.typography.titleLarge, color = VinylColors.MistText)
            SignalChainRow("1. 音源位置", "${track.sourceLabel} · ${track.folderName.ifBlank { track.album }}")
            SignalChainRow(
                "2. 传输与缓存",
                when {
                    !track.isRemoteStream -> "本机存储直读（零网络开销）"
                    isCached -> "SimpleCache 离线缓存命中（无网可播）"
                    uiState.isOnWifi -> "Wi-Fi 实时流式传输 + 边播边存"
                    else -> "移动网络实时流式传输 + 边播边存"
                }
            )
            SignalChainRow("3. 解码轨道参数", buildHonestAudioSpecText(track, uiState))
            SignalChainRow(
                "4. DSP 硬件音效",
                if (uiState.equalizer.enabled) {
                    "硬件 AudioFX 均衡器已启用（${uiState.equalizer.presets.getOrElse(uiState.equalizer.selectedPresetIndex) { "自定义" }}）"
                } else {
                    "直通模式（Bit-Perfect 旁路均衡器）"
                }
            )
            SignalChainRow("5. 倍速与输出", "${String.format(Locale.US, "%.2gx", uiState.playbackSpeed)} · Media3 ExoPlayer AudioTrack")
        }
    }
}

@Composable
private fun SignalChainRow(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = VinylColors.ElevatedCard,
        border = BorderStroke(0.75.dp, VinylColors.HairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = VinylColors.AmberGold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.bodyMedium, color = VinylColors.MistText)
        }
    }
}

@Composable
private fun PlaybackErrorBanner(
    error: PlaybackErrorUi,
    onRetry: () -> Unit,
    onSkipNext: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = VinylColors.ErrorContainer,
        border = BorderStroke(0.9.dp, VinylColors.ErrorCrimson.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = VinylColors.ErrorCrimson,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = error.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                    color = VinylColors.MistText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = error.detail,
                style = MaterialTheme.typography.labelMedium,
                color = VinylColors.MutedSlateText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VinylColors.AmberGold,
                        contentColor = VinylColors.ObsidianBg
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Text("重试", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                }
                OutlinedButton(
                    onClick = onSkipNext,
                    border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Text("下一首", color = VinylColors.MistText, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun QuickControlChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlighted: Boolean,
    iconModifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (highlighted) VinylColors.AmberGold else VinylColors.MutedSlateText,
            modifier = iconModifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlighted) VinylColors.ChampagneGold else VinylColors.MutedSlateText,
            maxLines = 1
        )
    }
}

private fun buildHonestAudioSpecText(track: Track, uiState: MusicUiState): String {
    val live = uiState.liveDecodedMeta
    val effectiveSr = if (live.sampleRateHz > 0) live.sampleRateHz else track.sampleRateHz
    val effectiveBr = if (live.bitrateKbps > 0) live.bitrateKbps else track.bitrateKbps
    val parts = buildList {
        add(track.qualityInfo.formatLabel)
        if (track.bitDepth > 0 && (track.qualityInfo.formatLabel == "FLAC" || track.qualityInfo.formatLabel == "WAV")) {
            add("${track.bitDepth}-bit")
        }
        if (effectiveSr > 0) {
            val khz = if (effectiveSr % 1000 == 0) {
                "${effectiveSr / 1000} kHz"
            } else {
                String.format(Locale.US, "%.1f kHz", effectiveSr / 1000.0)
            }
            add(khz)
        }
        if (effectiveBr > 0) add("${effectiveBr} kbps")
        add(track.sourceLabel)
    }
    return parts.joinToString(" · ")
}

private fun formatTransferSpeed(bytesPerSec: Long): String? {
    if (bytesPerSec <= 0L) return null
    return if (bytesPerSec >= 1024L * 1024L) {
        String.format(Locale.US, "%.1f MB/s", bytesPerSec / (1024.0 * 1024.0))
    } else {
        "${(bytesPerSec / 1024L).coerceAtLeast(1L)} KB/s"
    }
}
