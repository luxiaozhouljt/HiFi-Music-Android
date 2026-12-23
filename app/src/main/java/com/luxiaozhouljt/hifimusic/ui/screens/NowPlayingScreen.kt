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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxiaozhouljt.hifimusic.core.lyrics.LrcParser
import com.luxiaozhouljt.hifimusic.core.model.LyricLine
import com.luxiaozhouljt.hifimusic.core.model.PlaybackMode
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.ui.components.FluidCoverBackdrop
import com.luxiaozhouljt.hifimusic.ui.components.MidnightOrbitalDisc
import com.luxiaozhouljt.hifimusic.ui.components.MidnightWaveformBar
import com.luxiaozhouljt.hifimusic.ui.components.QualityBadgePill
import com.luxiaozhouljt.hifimusic.ui.components.rememberCoverAmbientColor
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState
import com.luxiaozhouljt.hifimusic.viewmodel.PlaybackErrorUi
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class PlayerStageTab(val label: String) {
    DISC("唱片"),
    LYRICS("歌词")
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
    onAddToPlaylist: (Track) -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenPlaybackSpeed: () -> Unit,
    onImportLyrics: () -> Unit,
    onCacheCurrentTrack: (Track) -> Unit,
    onRetryError: () -> Unit
) {
    val track = uiState.currentTrack ?: return
    val haptic = LocalHapticFeedback.current
    var stageTab by rememberSaveable { mutableStateOf(PlayerStageTab.DISC) }
    var showAudioInfo by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    val ambientColor = rememberCoverAmbientColor(track.artworkUri)
    val effectiveDuration = uiState.durationMs.coerceAtLeast(track.durationMs).coerceAtLeast(1L)
    var isSeeking by remember { mutableStateOf(false) }
    var sliderPos by remember { mutableFloatStateOf(0f) }
    val displayPosMs = if (isSeeking) sliderPos.toLong() else uiState.positionMs.coerceIn(0L, effectiveDuration)
    val progress = (displayPosMs.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f)

    var dismissDragY by remember { mutableFloatStateOf(0f) }
    val animatedOffsetY by animateFloatAsState(
        targetValue = dismissDragY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "npDismissY"
    )

    val isFav = track.stableKey in uiState.favoriteKeys
    val favScale by animateFloatAsState(
        targetValue = if (isFav) 1.15f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "favPop"
    )
    val isCached = track.stableKey in uiState.cachedTrackKeys
    val isCachingNow = uiState.preCacheProgress.active

    // Consume ALL background touches so clicks can NEVER pass through to underlying screens!
    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, animatedOffsetY.roundToInt().coerceAtLeast(0)) }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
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
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Minimal Midnight Echo Top Bar (swipe down to collapse)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dismissDragY > 140f) onCollapse()
                                dismissDragY = 0f
                            },
                            onDragCancel = { dismissDragY = 0f },
                            onVerticalDrag = { _, delta ->
                                dismissDragY = (dismissDragY + delta).coerceAtLeast(0f)
                            }
                        )
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(3.5.dp)
                        .clip(CircleShape)
                        .background(VinylColors.ChampagneGold.copy(alpha = 0.25f))
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onCollapse, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "收起",
                            tint = VinylColors.MistText.copy(alpha = 0.88f),
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(VinylColors.SlateCard.copy(alpha = 0.72f))
                                .border(0.7.dp, VinylColors.HairlineBorder, RoundedCornerShape(18.dp))
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            PlayerStageTab.entries.forEach { tab ->
                                val active = stageTab == tab
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(if (active) VinylColors.AmberContainer else Color.Transparent)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            stageTab = tab
                                        }
                                        .padding(horizontal = 16.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) VinylColors.ChampagneGold else VinylColors.MutedSlateText
                                    )
                                }
                            }
                        }
                    }

                    Box {
                        IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.size(38.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "更多",
                                tint = VinylColors.MistText.copy(alpha = 0.88f)
                            )
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            containerColor = VinylColors.ElevatedCard
                        ) {
                            DropdownMenuItem(
                                text = { Text("播放倍速 (${String.format(Locale.US, "%.2gx", uiState.playbackSpeed)})", color = VinylColors.MistText) },
                                leadingIcon = { Icon(Icons.Rounded.Speed, contentDescription = null, tint = VinylColors.ChampagneGold) },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenPlaybackSpeed()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("睡眠定时", color = VinylColors.MistText) },
                                leadingIcon = { Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = VinylColors.ChampagneGold) },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenSleepTimer()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("导入 .lrc 歌词", color = VinylColors.MistText) },
                                leadingIcon = { Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = VinylColors.MutedSlateText) },
                                onClick = {
                                    showMoreMenu = false
                                    onImportLyrics()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("音频信息", color = VinylColors.MistText) },
                                leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null, tint = VinylColors.MutedSlateText) },
                                onClick = {
                                    showMoreMenu = false
                                    showAudioInfo = true
                                }
                            )
                        }
                    }
                }
            }

            // Center Stage: Midnight Echo Orbital Luminous Disc OR Depth-Faded Lyrics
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
                AnimatedContent(targetState = stageTab, label = "npStage") { tab ->
                    when (tab) {
                        PlayerStageTab.DISC -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(swipeSkipModifier),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                MidnightOrbitalDisc(
                                    artworkUri = track.artworkUri,
                                    progress = progress,
                                    isPlaying = uiState.isPlaying,
                                    modifier = Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        stageTab = PlayerStageTab.LYRICS
                                    }
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${Track.formatDuration(displayPosMs)} / ${Track.formatDuration(effectiveDuration)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VinylColors.MutedSlateText
                                )
                            }
                        }

                        PlayerStageTab.LYRICS -> {
                            MinimalLyricsView(
                                lines = uiState.currentLyrics.lines,
                                positionMs = displayPosMs,
                                isLoading = uiState.isLoadingLyrics,
                                onSeekTo = { target ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSeekTo(target)
                                },
                                onTapSwitchBack = { stageTab = PlayerStageTab.DISC },
                                onImportLyrics = onImportLyrics
                            )
                        }
                    }
                }
            }

            // Granular Error Recovery Banner
            AnimatedVisibility(visible = uiState.playbackError != null, enter = fadeIn(), exit = fadeOut()) {
                uiState.playbackError?.let { error ->
                    CompactErrorBar(error = error, onRetry = onRetryError, onSkipNext = onSkipNext)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Track Title + Artist + Quality Badge + Favorite Heart
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = VinylColors.MistText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showAudioInfo = true }
                    ) {
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = VinylColors.MutedSlateText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        QualityBadgePill(quality = track.qualityInfo)
                        if (isCached) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = null,
                                tint = VinylColors.LosslessEmerald,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        if (uiState.isBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.6.dp,
                                color = VinylColors.CyanSpark
                            )
                            val speed = formatTransferSpeed(uiState.networkBytesPerSec)
                            if (speed != null) {
                                Text(speed, style = MaterialTheme.typography.labelSmall, color = VinylColors.ChampagneGold)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleFavorite(track)
                    }
                ) {
                    Icon(
                        imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "收藏",
                        tint = if (isFav) VinylColors.VioletBright else VinylColors.MutedSlateText,
                        modifier = Modifier
                            .scale(favScale)
                            .size(25.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Signature Midnight Echo Glowing Waveform Visualizer (above scrubber)
            MidnightWaveformBar(
                progress = progress,
                telemetry = uiState.audioTelemetry,
                isPlaying = uiState.isPlaying,
                seedKey = track.stableKey.hashCode(),
                height = 30.dp
            )

            // Violet-Cyan Scrubber
            Slider(
                value = displayPosMs.toFloat().coerceIn(0f, effectiveDuration.toFloat()),
                onValueChange = {
                    isSeeking = true
                    sliderPos = it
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
                    inactiveTrackColor = Color(0xFF232A46)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = Track.formatDuration(displayPosMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = VinylColors.MutedSlateText
                )
                Text(
                    text = Track.formatDuration(effectiveDuration),
                    style = MaterialTheme.typography.labelSmall,
                    color = VinylColors.MutedSlateText
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Midnight Echo 5-Button Transport Controls (Glowing Violet Center Orb)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Playback Mode button (triggers immediate top floating toast)
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(VinylColors.SlateCard.copy(alpha = 0.72f))
                        .border(0.7.dp, VinylColors.HairlineBorder, CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCycleMode()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val (modeIcon, modeColor) = when (uiState.queueState.mode) {
                        PlaybackMode.SEQUENTIAL -> Icons.Rounded.ViewAgenda to VinylColors.MutedSlateText
                        PlaybackMode.REPEAT_ALL -> Icons.Rounded.Repeat to VinylColors.ChampagneGold
                        PlaybackMode.REPEAT_ONE -> Icons.Rounded.RepeatOne to VinylColors.CyanSpark
                        PlaybackMode.SHUFFLE -> Icons.Rounded.Shuffle to VinylColors.ChampagneGold
                    }
                    Icon(modeIcon, contentDescription = "播放模式", tint = modeColor, modifier = Modifier.size(20.dp))
                }

                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(VinylColors.SlateCard.copy(alpha = 0.85f))
                        .border(0.8.dp, VinylColors.HairlineBorder, CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSkipPrevious()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "上一首", tint = VinylColors.MistText, modifier = Modifier.size(26.dp))
                }

                // Glowing Electric Violet Center Play/Pause Orb
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .shadow(20.dp, CircleShape, ambientColor = VinylColors.AmberGold, spotColor = VinylColors.AmberGold)
                        .clip(CircleShape)
                        .background(VinylColors.PlayOrbGradient)
                        .border(1.2.dp, VinylColors.ChampagneGold.copy(alpha = 0.55f), CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onTogglePlayPause()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (uiState.isPlaying) "暂停" else "播放",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(VinylColors.SlateCard.copy(alpha = 0.85f))
                        .border(0.8.dp, VinylColors.HairlineBorder, CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSkipNext()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "下一首", tint = VinylColors.MistText, modifier = Modifier.size(26.dp))
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(VinylColors.SlateCard.copy(alpha = 0.72f))
                        .border(0.7.dp, VinylColors.HairlineBorder, CircleShape)
                        .clickable(onClick = onOpenQueue),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "播放队列",
                        tint = VinylColors.MutedSlateText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Signature Midnight Echo Bottom Frosted Glass Action Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlayerGlassActionPill(
                    icon = Icons.Rounded.PlaylistAdd,
                    label = "歌单",
                    active = false,
                    onClick = { onAddToPlaylist(track) },
                    modifier = Modifier.weight(1f)
                )
                PlayerGlassActionPill(
                    icon = Icons.Rounded.Lyrics,
                    label = "歌词",
                    active = stageTab == PlayerStageTab.LYRICS,
                    onClick = {
                        stageTab = if (stageTab == PlayerStageTab.LYRICS) PlayerStageTab.DISC else PlayerStageTab.LYRICS
                    },
                    modifier = Modifier.weight(1f)
                )
                PlayerGlassActionPill(
                    icon = Icons.Rounded.GraphicEq,
                    label = "音效",
                    active = uiState.equalizer.enabled || uiState.equalizer.bassBoostEnabled,
                    onClick = onOpenEqualizer,
                    modifier = Modifier.weight(1f)
                )
                if (track.isRemoteStream) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            isCached -> VinylColors.LosslessEmerald.copy(alpha = 0.14f)
                            isCachingNow -> VinylColors.AmberContainer
                            else -> VinylColors.SlateCard.copy(alpha = 0.78f)
                        },
                        border = BorderStroke(
                            0.8.dp,
                            when {
                                isCached -> VinylColors.LosslessEmerald.copy(alpha = 0.45f)
                                isCachingNow -> VinylColors.AmberGold.copy(alpha = 0.5f)
                                else -> VinylColors.HairlineBorder
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !isCachingNow) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onCacheCurrentTrack(track)
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            if (isCachingNow) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 1.8.dp,
                                    color = VinylColors.CyanSpark
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("缓存中", style = MaterialTheme.typography.labelMedium, color = VinylColors.ChampagneGold, maxLines = 1)
                            } else {
                                Icon(
                                    imageVector = if (isCached) Icons.Rounded.CloudDone else Icons.Rounded.CloudDownload,
                                    contentDescription = "离线缓存",
                                    tint = if (isCached) VinylColors.LosslessEmerald else VinylColors.MutedSlateText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isCached) "已缓存" else "缓存",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isCached) VinylColors.LosslessEmerald else VinylColors.MistText,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                } else {
                    PlayerGlassActionPill(
                        icon = Icons.Rounded.Bedtime,
                        label = "定时",
                        active = uiState.sleepTimer.isActive,
                        onClick = onOpenSleepTimer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showAudioInfo) {
        AudioSpecBottomSheet(
            track = track,
            uiState = uiState,
            isCached = isCached,
            onDismiss = { showAudioInfo = false }
        )
    }
}

@Composable
private fun PlayerGlassActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (active) VinylColors.AmberContainer else VinylColors.SlateCard.copy(alpha = 0.78f),
        border = BorderStroke(
            0.8.dp,
            if (active) VinylColors.AmberGold.copy(alpha = 0.55f) else VinylColors.HairlineBorder
        ),
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) VinylColors.ChampagneGold else VinylColors.MutedSlateText,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) VinylColors.ChampagneGold else VinylColors.MistText,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MinimalLyricsView(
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
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTapSwitchBack
                ),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("暂无歌词", style = MaterialTheme.typography.titleMedium, color = VinylColors.MutedSlateText)
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = VinylColors.SlateCard,
                border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onImportLyrics)
            ) {
                Text(
                    text = "导入 .lrc",
                    style = MaterialTheme.typography.labelMedium,
                    color = VinylColors.ChampagneGold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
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
            contentPadding = PaddingValues(vertical = (halfHeight - 44.dp).coerceAtLeast(52.dp)),
            verticalArrangement = Arrangement.spacedBy(22.dp)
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
                    distance == 1 -> 0.48f
                    distance == 2 -> 0.30f
                    else -> 0.20f
                }
                val animAlpha by animateFloatAsState(targetValue = targetAlpha, label = "lrcA")

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(animAlpha)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            isPreviewMode = false
                            onSeekTo(line.timeMs)
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = line.primaryText,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = if (isCurrent) 22.sp else 18.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                            lineHeight = 30.sp
                        ),
                        color = if (isCurrent) VinylColors.MistText else VinylColors.MistText.copy(alpha = 0.85f)
                    )
                    if (!line.secondaryText.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = line.secondaryText!!,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = if (isCurrent) 14.sp else 13.sp),
                            color = VinylColors.MutedSlateText
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isPreviewMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            val previewLine = lines.getOrNull(previewLineIndex)
            if (previewLine != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = Track.formatDuration(previewLine.timeMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = VinylColors.ChampagneGold
                    )
                    HorizontalDivider(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp),
                        color = VinylColors.HairlineBorder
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
                        Text(
                            text = "跳转",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AudioSpecBottomSheet(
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("音频信息", style = MaterialTheme.typography.titleLarge, color = VinylColors.MistText)
            SpecLine("格式", buildHonestAudioSpecText(track, uiState))
            SpecLine("来源", track.sourceLabel)
            SpecLine(
                "缓存",
                when {
                    !track.isRemoteStream -> "本机文件"
                    isCached -> "已离线缓存"
                    else -> "在线流式"
                }
            )
            SpecLine(
                "均衡器",
                if (uiState.equalizer.enabled) {
                    uiState.equalizer.presets.getOrElse(uiState.equalizer.selectedPresetIndex) { "自定义" }
                } else {
                    "关闭"
                }
            )
        }
    }
}

@Composable
private fun SpecLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = VinylColors.MutedSlateText)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = VinylColors.MistText)
    }
}

@Composable
private fun CompactErrorBar(
    error: PlaybackErrorUi,
    onRetry: () -> Unit,
    onSkipNext: () -> Unit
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
                color = VinylColors.MistText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = VinylColors.AmberGold, contentColor = Color.White),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
            ) {
                Text("重试", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
            TextButton(onClick = onSkipNext) {
                Text("下一首", color = VinylColors.MistText, style = MaterialTheme.typography.labelMedium)
            }
        }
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
            val khz = if (effectiveSr % 1000 == 0) "${effectiveSr / 1000} kHz"
            else String.format(Locale.US, "%.1f kHz", effectiveSr / 1000.0)
            add(khz)
        }
        if (effectiveBr > 0) add("${effectiveBr} kbps")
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
