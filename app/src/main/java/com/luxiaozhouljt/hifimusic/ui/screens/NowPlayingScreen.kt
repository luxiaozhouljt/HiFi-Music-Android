package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.luxiaozhouljt.hifimusic.core.lyrics.LrcParser
import com.luxiaozhouljt.hifimusic.core.model.LyricLine
import com.luxiaozhouljt.hifimusic.core.model.PlaybackMode
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.ui.components.FluidCoverBackdrop
import com.luxiaozhouljt.hifimusic.ui.components.rememberCoverAmbientColor
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState
import com.luxiaozhouljt.hifimusic.viewmodel.PlaybackErrorUi
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class PlayerStageTab {
    COVER,
    LYRICS
}

/**
 * Exact KIP Playing Screen:
 * Matte carbon black + top-right olive-lime ambient radiance, large crisp rounded-square artwork
 * (tap to flip seamlessly to synced LRC lyrics), left-aligned title & artist, horizontal dark pill tags
 * with Queue pill, crisp white linear scrubber, and 5-button transport row with signature olive-lime halo Play/Pause orb.
 */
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
    var stageTab by rememberSaveable { mutableStateOf(PlayerStageTab.COVER) }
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
        label = "kipDismissY"
    )

    val isFav = track.stableKey in uiState.favoriteKeys
    val favScale by animateFloatAsState(
        targetValue = if (isFav) 1.15f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "favPop"
    )
    val isCached = track.stableKey in uiState.cachedTrackKeys
    val isCachingNow = uiState.preCacheProgress.active && track.stableKey in uiState.preCacheProgress.trackKeys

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
            // Exact KIP Minimal Top Bar: < / Down chevron on left, Heart + More on right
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
                        .background(Color.White.copy(alpha = 0.22f))
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onCollapse, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "收起",
                            tint = VinylColors.MistText,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleFavorite(track)
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "收藏",
                            tint = if (isFav) VinylColors.AcidLime else VinylColors.MistText,
                            modifier = Modifier
                                .scale(favScale)
                                .size(23.dp)
                        )
                    }

                    Box {
                        IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "更多",
                                tint = VinylColors.MistText
                            )
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            containerColor = VinylColors.ElevatedCard
                        ) {
                            DropdownMenuItem(
                                text = { Text("播放倍速 (${String.format(Locale.US, "%.2gx", uiState.playbackSpeed)})", color = VinylColors.MistText) },
                                leadingIcon = { Icon(Icons.Rounded.Speed, contentDescription = null, tint = VinylColors.AcidLime) },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenPlaybackSpeed()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("睡眠定时", color = VinylColors.MistText) },
                                leadingIcon = { Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = VinylColors.AcidLime) },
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

            // Center Stage: Exact KIP Large Rounded-Square Cover Artwork OR Synced LRC Lyrics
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
                AnimatedContent(targetState = stageTab, label = "kipStage") { tab ->
                    when (tab) {
                        PlayerStageTab.COVER -> {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(swipeSkipModifier),
                                contentAlignment = Alignment.Center
                            ) {
                                val coverSize = minOf(maxWidth, maxHeight - 16.dp).coerceIn(200.dp, 328.dp)
                                Box(
                                    modifier = Modifier
                                        .size(coverSize)
                                        .shadow(28.dp, RoundedCornerShape(20.dp))
                                        .clip(RoundedCornerShape(20.dp))
                                        .border(0.9.dp, VinylColors.HairlineBorder, RoundedCornerShape(20.dp))
                                        .background(VinylColors.ElevatedCard)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            stageTab = PlayerStageTab.LYRICS
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Album,
                                        contentDescription = null,
                                        tint = VinylColors.AcidLime.copy(alpha = 0.28f),
                                        modifier = Modifier.size(76.dp)
                                    )
                                    if (!track.artworkUri.isNullOrBlank()) {
                                        AsyncImage(
                                            model = track.artworkUri,
                                            contentDescription = track.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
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
                                onTapSwitchBack = { stageTab = PlayerStageTab.COVER },
                                onImportLyrics = onImportLyrics
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = uiState.playbackError != null, enter = fadeIn(), exit = fadeOut()) {
                uiState.playbackError?.let { error ->
                    CompactErrorBar(error = error, onRetry = onRetryError, onSkipNext = onSkipNext)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Exact KIP Left-Aligned Track Title & Artist
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = VinylColors.MistText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (uiState.isBuffering) {
                        Spacer(modifier = Modifier.width(8.dp))
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 1.8.dp,
                            color = VinylColors.AcidLime
                        )
                        val speed = formatTransferSpeed(uiState.networkBytesPerSec)
                        if (speed != null) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(speed, style = MaterialTheme.typography.labelSmall, color = VinylColors.AcidLime)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                    color = VinylColors.MutedSlateText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Exact KIP Signature Horizontal Dark Metadata & Action Pill Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "pill_quality") {
                        KipPlayerPill(
                            label = track.qualityInfo.badgeText,
                            active = false,
                            onClick = { showAudioInfo = true }
                        )
                    }
                    item(key = "pill_lyrics") {
                        KipPlayerPill(
                            label = "歌词",
                            icon = Icons.Rounded.Lyrics,
                            active = stageTab == PlayerStageTab.LYRICS,
                            onClick = {
                                stageTab = if (stageTab == PlayerStageTab.LYRICS) PlayerStageTab.COVER else PlayerStageTab.LYRICS
                            }
                        )
                    }
                    item(key = "pill_eq") {
                        KipPlayerPill(
                            label = "音效",
                            icon = Icons.Rounded.GraphicEq,
                            active = uiState.equalizer.enabled || uiState.equalizer.bassBoostEnabled,
                            onClick = onOpenEqualizer
                        )
                    }
                    item(key = "pill_playlist") {
                        KipPlayerPill(
                            label = "歌单",
                            icon = Icons.Rounded.PlaylistAdd,
                            active = false,
                            onClick = { onAddToPlaylist(track) }
                        )
                    }
                    if (track.isRemoteStream) {
                        item(key = "pill_cache") {
                            val cacheLabel = when {
                                isCachingNow -> "缓存 ${uiState.preCacheProgress.currentTrackPercent}%"
                                isCached -> "已缓存"
                                else -> "离线缓存"
                            }
                            KipPlayerPill(
                                label = cacheLabel,
                                icon = if (isCached) Icons.Rounded.CloudDone else Icons.Rounded.CloudDownload,
                                active = isCached || isCachingNow,
                                onClick = {
                                    if (!isCachingNow) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onCacheCurrentTrack(track)
                                    }
                                }
                            )
                        }
                    }
                }

                // Right-pinned KIP Queue Pill
                KipPlayerPill(
                    label = "队列",
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    active = false,
                    onClick = onOpenQueue
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Exact KIP Clean White Scrubber (36dp touch target, crisp white fill + white orb thumb)
            KipWhiteScrubber(
                progress = progress,
                onSeekFraction = { frac ->
                    isSeeking = true
                    sliderPos = frac * effectiveDuration.toFloat()
                },
                onSeekFinished = { frac ->
                    isSeeking = false
                    onSeekTo((frac * effectiveDuration.toFloat()).toLong())
                }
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

            Spacer(modifier = Modifier.height(16.dp))

            // Exact KIP 5-Button Transport Row (Shuffle/Mode | Prev | Olive-Lime Halo Play/Pause | Next | Repeat/Queue)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCycleMode()
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    val (modeIcon, modeColor) = when (uiState.queueState.mode) {
                        PlaybackMode.SEQUENTIAL -> Icons.Rounded.ViewAgenda to VinylColors.MutedSlateText
                        PlaybackMode.REPEAT_ALL -> Icons.Rounded.Repeat to VinylColors.AcidLime
                        PlaybackMode.REPEAT_ONE -> Icons.Rounded.RepeatOne to VinylColors.AcidLime
                        PlaybackMode.SHUFFLE -> Icons.Rounded.Shuffle to VinylColors.AcidLime
                    }
                    Icon(modeIcon, contentDescription = "播放模式", tint = modeColor, modifier = Modifier.size(22.dp))
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSkipPrevious()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "上一首", tint = VinylColors.MistText, modifier = Modifier.size(30.dp))
                }

                // Exact KIP Playing Screen Hero Button: Olive-Lime translucent orb + luminous Acid-Lime Play/Pause icon
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(VinylColors.AcidLime.copy(alpha = 0.22f))
                        .border(1.2.dp, VinylColors.AcidLime.copy(alpha = 0.55f), CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onTogglePlayPause()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (uiState.isPlaying) "暂停" else "播放",
                        tint = VinylColors.AcidLime,
                        modifier = Modifier.size(36.dp)
                    )
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSkipNext()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "下一首", tint = VinylColors.MistText, modifier = Modifier.size(30.dp))
                }

                IconButton(
                    onClick = onOpenQueue,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "播放队列",
                        tint = VinylColors.MistText,
                        modifier = Modifier.size(22.dp)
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
private fun KipPlayerPill(
    label: String,
    icon: ImageVector? = null,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (active) VinylColors.AmberContainer else VinylColors.SlateCard,
        border = BorderStroke(
            0.8.dp,
            if (active) VinylColors.AcidLime.copy(alpha = 0.65f) else VinylColors.HairlineBorder
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) VinylColors.AcidLime else VinylColors.MutedSlateText,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (active) VinylColors.AcidLime else VinylColors.MistText,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun KipWhiteScrubber(
    progress: Float,
    onSeekFraction: (Float) -> Unit,
    onSeekFinished: (Float) -> Unit
) {
    var latestDragFraction by remember { mutableFloatStateOf(progress) }
    val clamped = progress.coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onSeekFinished(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        latestDragFraction = frac
                        onSeekFraction(frac)
                    },
                    onDragEnd = { onSeekFinished(latestDragFraction) },
                    onDragCancel = { onSeekFinished(latestDragFraction) },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        latestDragFraction = frac
                        onSeekFraction(frac)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
        ) {
            val cy = size.height / 2f
            val trackH = 3.dp.toPx()
            val fillW = size.width * clamped

            // Recessed subtle gray rail
            drawRoundRect(
                color = Color.White.copy(alpha = 0.16f),
                topLeft = Offset(0f, cy - trackH / 2f),
                size = Size(size.width, trackH),
                cornerRadius = CornerRadius(trackH, trackH)
            )

            // Crisp pure white active bar (exact KIP Playing Screen scrubber)
            if (fillW > 1f) {
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(fillW, trackH),
                    cornerRadius = CornerRadius(trackH, trackH)
                )
            }

            // Crisp solid white circular thumb
            val thumbR = 6.dp.toPx()
            val thumbX = fillW.coerceIn(thumbR, size.width - thumbR)
            drawCircle(
                color = Color.White,
                radius = thumbR,
                center = Offset(thumbX, cy)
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
            CircularProgressIndicator(color = VinylColors.AcidLime, strokeWidth = 2.dp)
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
                shape = RoundedCornerShape(999.dp),
                color = VinylColors.SlateCard,
                border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onImportLyrics)
            ) {
                Text(
                    text = "导入 .lrc",
                    style = MaterialTheme.typography.labelMedium,
                    color = VinylColors.AcidLime,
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
                        color = if (isCurrent) VinylColors.AcidLime else VinylColors.MistText.copy(alpha = 0.85f)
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
                        color = VinylColors.AcidLime
                    )
                    HorizontalDivider(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp),
                        color = VinylColors.HairlineBorder
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = VinylColors.AcidLime,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                isPreviewMode = false
                                onSeekTo(previewLine.timeMs)
                            }
                    ) {
                        Text(
                            text = "跳转",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = VinylColors.OnAcidLime,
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
                colors = ButtonDefaults.buttonColors(
                    containerColor = VinylColors.AcidLime,
                    contentColor = VinylColors.OnAcidLime
                ),
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
            ) {
                Text("重试", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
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
