package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxiaozhouljt.hifimusic.core.lyrics.LrcParser
import com.luxiaozhouljt.hifimusic.core.model.LyricLine
import com.luxiaozhouljt.hifimusic.core.model.PlaybackMode
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.player.SleepTimerMode
import com.luxiaozhouljt.hifimusic.ui.components.CoverArtwork
import com.luxiaozhouljt.hifimusic.ui.components.QualityBadgePill
import com.luxiaozhouljt.hifimusic.ui.components.VinylDiscVisualizer
import com.luxiaozhouljt.hifimusic.ui.components.rememberCoverAmbientColor
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState
import com.luxiaozhouljt.hifimusic.viewmodel.PlaybackErrorUi
import kotlinx.coroutines.delay
import java.util.Locale

private enum class StageMode(val label: String) {
    VINYL("黑胶"),
    COVER("封面"),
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
    onOpenQueue: () -> Unit,
    onOpenAudioTools: () -> Unit,
    onImportLyrics: () -> Unit,
    onRetryError: () -> Unit
) {
    val track = uiState.currentTrack ?: return
    var stageMode by rememberSaveable { mutableStateOf(StageMode.VINYL) }

    val rawAmbient = rememberCoverAmbientColor(track.artworkUri)
    val animatedAmbient by animateColorAsState(
        targetValue = rawAmbient,
        animationSpec = tween(durationMillis = 700),
        label = "ambientColor"
    )

    val effectiveDuration = uiState.durationMs.coerceAtLeast(track.durationMs).coerceAtLeast(1L)
    var isSeeking by remember { mutableStateOf(false) }
    var sliderPos by remember { mutableFloatStateOf(0f) }
    val displayPosMs = if (isSeeking) sliderPos.toLong() else uiState.positionMs.coerceIn(0L, effectiveDuration)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VinylColors.ObsidianBg)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to animatedAmbient.copy(alpha = 0.42f),
                        0.45f to animatedAmbient.copy(alpha = 0.14f),
                        0.82f to VinylColors.ObsidianBg,
                        1.0f to VinylColors.ObsidianBg
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar with strict ellipsize so buttons are never squeezed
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
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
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
                        contentDescription = "音效与定时工具",
                        tint = if (uiState.equalizer.enabled || uiState.sleepTimer.isActive) {
                            VinylColors.AmberGold
                        } else {
                            VinylColors.MistText
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Compact mode selector: Vinyl / Cover / Lyrics
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = VinylColors.SlateCard.copy(alpha = 0.85f),
                border = BorderStroke(0.75.dp, VinylColors.HairlineBorder)
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    StageMode.entries.forEach { mode ->
                        val active = stageMode == mode
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (active) VinylColors.AmberContainer else Color.Transparent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { stageMode = mode }
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) VinylColors.ChampagneGold else VinylColors.MutedSlateText,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Central Visual Stage (Vinyl / High-Res Cover / Interactive LRC Lyrics)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = stageMode,
                    label = "stageTransition"
                ) { mode ->
                    when (mode) {
                        StageMode.VINYL -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable { stageMode = StageMode.LYRICS },
                                contentAlignment = Alignment.Center
                            ) {
                                VinylDiscVisualizer(
                                    artworkUri = track.artworkUri,
                                    isPlaying = uiState.isPlaying
                                )
                            }
                        }

                        StageMode.COVER -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable { stageMode = StageMode.LYRICS },
                                contentAlignment = Alignment.Center
                            ) {
                                CoverArtwork(
                                    artworkUri = track.artworkUri,
                                    contentDescription = track.title,
                                    size = 270.dp,
                                    cornerRadius = 22.dp,
                                    modifier = Modifier
                                        .fillMaxWidth(0.78f)
                                        .aspectRatio(1f)
                                )
                            }
                        }

                        StageMode.LYRICS -> {
                            InteractiveLyricsStage(
                                lines = uiState.currentLyrics.lines,
                                positionMs = displayPosMs,
                                isLoading = uiState.isLoadingLyrics,
                                onSeekTo = onSeekTo,
                                onTapSwitchBack = { stageMode = StageMode.VINYL },
                                onImportLyrics = onImportLyrics
                            )
                        }
                    }
                }
            }

            // Granular Playback Error Card (only when playback actually fails)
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

            // Honest real format metadata + conditional buffering/network speed badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                QualityBadgePill(quality = track.qualityInfo)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = buildHonestAudioSpecText(track, uiState),
                    style = MaterialTheme.typography.labelMedium,
                    color = VinylColors.MutedSlateText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (uiState.isBuffering) {
                    Spacer(modifier = Modifier.width(10.dp))
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 1.8.dp,
                        color = VinylColors.AmberGold
                    )
                    val speedText = formatTransferSpeed(uiState.networkBytesPerSec)
                    if (speedText != null) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = speedText,
                            style = MaterialTheme.typography.labelSmall,
                            color = VinylColors.ChampagneGold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Seek Slider & Timestamps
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
                    inactiveTrackColor = VinylColors.HairlineBorder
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

            Spacer(modifier = Modifier.height(10.dp))

            // Main Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onCycleMode) {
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
                    onClick = onSkipPrevious,
                    modifier = Modifier.size(50.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "上一首",
                        tint = VinylColors.MistText,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = VinylColors.AmberGold,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (uiState.isPlaying) "暂停" else "播放",
                            tint = VinylColors.ObsidianBg,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.size(50.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "下一首",
                        tint = VinylColors.MistText,
                        modifier = Modifier.size(34.dp)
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

            Spacer(modifier = Modifier.height(12.dp))

            // Secondary Quick Tools Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isFav = track.stableKey in uiState.favoriteKeys
                QuickControlChip(
                    icon = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    label = if (isFav) "已收藏" else "收藏",
                    highlighted = isFav,
                    onClick = { onToggleFavorite(track) }
                )
                QuickControlChip(
                    icon = Icons.Rounded.Speed,
                    label = String.format(Locale.US, "%.2gx", uiState.playbackSpeed),
                    highlighted = uiState.playbackSpeed != 1.0f,
                    onClick = onOpenAudioTools
                )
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
}

@Composable
private fun InteractiveLyricsStage(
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
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "当前曲目暂无内嵌或同目录歌词",
                style = MaterialTheme.typography.bodyLarge,
                color = VinylColors.MutedSlateText
            )
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedButton(
                onClick = onImportLyrics,
                border = BorderStroke(0.9.dp, VinylColors.AmberGold.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("导入本地 .lrc 歌词", color = VinylColors.ChampagneGold)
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

    // Enter preview mode on user drag; auto-resume auto-follow 3.5s after user stops scrolling.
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
                kotlin.math.abs((item.offset + item.size / 2) - viewportCenter)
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
            contentPadding = PaddingValues(vertical = (halfHeight - 36.dp).coerceAtLeast(48.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            itemsIndexed(
                items = lines,
                key = { idx, line -> "lrc_${idx}_${line.timeMs}" }
            ) { idx, line ->
                val isCurrent = idx == activeIndex
                val isPreviewTarget = isPreviewMode && idx == previewLineIndex
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            isPreviewMode = false
                            onSeekTo(line.timeMs)
                        }
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = line.primaryText,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = if (isCurrent) 18.sp else 15.sp,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            lineHeight = 25.sp
                        ),
                        color = when {
                            isCurrent -> VinylColors.ChampagneGold
                            isPreviewTarget -> VinylColors.MistText
                            else -> VinylColors.MutedSlateText.copy(alpha = 0.62f)
                        },
                        textAlign = TextAlign.Center
                    )
                    if (!line.secondaryText.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = line.secondaryText!!,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = if (isCurrent) 14.sp else 12.sp
                            ),
                            color = if (isCurrent) {
                                VinylColors.MistText.copy(alpha = 0.90f)
                            } else {
                                VinylColors.DimText.copy(alpha = 0.72f)
                            },
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Center timeline preview overlay when user scrolls manually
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
                        color = VinylColors.ElevatedCard.copy(alpha = 0.92f),
                        border = BorderStroke(0.75.dp, VinylColors.AmberGold.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = Track.formatDuration(previewLine.timeMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = VinylColors.ChampagneGold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                        color = VinylColors.AmberGold.copy(alpha = 0.35f)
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
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = VinylColors.ObsidianBg
                            )
                        }
                    }
                }
            }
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
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (highlighted) VinylColors.AmberGold else VinylColors.MutedSlateText,
            modifier = Modifier.size(20.dp)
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
