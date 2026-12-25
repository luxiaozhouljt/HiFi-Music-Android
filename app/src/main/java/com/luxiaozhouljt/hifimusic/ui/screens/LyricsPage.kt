package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxiaozhouljt.hifimusic.core.lyrics.LrcParser
import com.luxiaozhouljt.hifimusic.core.model.LyricLine
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import kotlin.math.abs
import kotlinx.coroutines.delay

@Composable
internal fun LyricsPage(
    track: Track,
    lines: List<LyricLine>,
    positionMs: Long,
    isLoading: Boolean,
    onSeekTo: (Long) -> Unit,
    onImportLyrics: () -> Unit,
    hasError: Boolean,
    modifier: Modifier = Modifier,
    playback: @Composable () -> Unit
) {
    val lyrics: @Composable (Modifier) -> Unit = { bounds ->
        key(track.stableKey) {
            Column(
                modifier = bounds.then(modifier).padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val caption = listOf(track.title, track.artist).filter { it.isNotBlank() }.joinToString(" · ")
                if (lines.isNotEmpty()) {
                    SyncedLyrics(caption, lines, positionMs, onSeekTo)
                } else {
                    LyricsCaption(caption)
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (isLoading) {
                            CircularProgressIndicator(color = VinylColors.Accent, strokeWidth = 2.dp)
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("暂无歌词", style = MaterialTheme.typography.titleMedium, color = VinylColors.SecondaryInk)
                                TextButton(onClick = onImportLyrics) { Text("导入 LRC 歌词") }
                            }
                        }
                    }
                }
            }
        }
    }
    BoxWithConstraints(Modifier.widthIn(max = 1000.dp).fillMaxSize(), contentAlignment = Alignment.Center) {
        if (maxWidth >= 600.dp && maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                lyrics(Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                    playback()
                }
            }
        } else {
            // The lyrics take all remaining height. Only very short windows need an outer scroll.
            val minHeight = if (hasError) 444.dp else 368.dp
            Column(
                Modifier.widthIn(max = 530.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState()).height(maxHeight.coerceAtLeast(minHeight))
            ) {
                lyrics(Modifier.weight(1f).fillMaxWidth())
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    HorizontalDivider(color = VinylColors.HairlineBorder)
                    playback()
                }
            }
        }
    }
}

@Composable
private fun LyricsCaption(caption: String, preview: LyricLine? = null, onJump: () -> Unit = {}) {
    // Keep the preview time and seek action above the text, never across the highlighted line.
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
        if (preview == null) {
            Text(
                text = caption, style = MaterialTheme.typography.bodyLarge, color = VinylColors.SecondaryInk,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        } else {
            TextButton(onClick = onJump) { Text("跳转至 ${Track.formatDuration(preview.timeMs)}") }
        }
    }
    HorizontalDivider(color = VinylColors.HairlineBorder)
}

@Composable
private fun SyncedLyrics(
    caption: String,
    lines: List<LyricLine>,
    positionMs: Long,
    onSeekTo: (Long) -> Unit
) {
    val activeIndex = LrcParser.findActiveLineIndex(lines, positionMs)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = activeIndex.coerceAtLeast(0))
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    var previewing by remember { mutableStateOf(false) }
    LaunchedEffect(isDragged, listState.isScrollInProgress) {
        if (isDragged) {
            previewing = true
        } else if (previewing && !listState.isScrollInProgress) {
            delay(3_500L)
            previewing = false
        }
    }
    val previewIndex by remember(listState) {
        derivedStateOf {
            val layout = listState.layoutInfo
            val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
            layout.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - center) }?.index ?: -1
        }
    }
    fun seek(line: LyricLine) {
        previewing = false
        onSeekTo(line.timeMs)
    }
    val preview = if (previewing) lines.getOrNull(previewIndex) else null
    LyricsCaption(caption, preview) { preview?.let { seek(it) } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val viewport = with(density) { maxHeight.roundToPx() }
        LaunchedEffect(activeIndex, previewing, maxWidth, viewport, density.fontScale) {
            if (!previewing) listState.centerLyric(activeIndex.coerceAtLeast(0), viewport)
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = maxHeight / 2),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(lines, key = { index, line -> "${index}_${line.timeMs}" }) { index, line ->
                val active = index == activeIndex
                val selected = previewing && index == previewIndex
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClickLabel = "从这句播放") { seek(line) }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        line.primaryText,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.headlineMedium,
                        fontSize = if (active) 22.sp else 18.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        lineHeight = 31.sp,
                        color = when {
                            active -> VinylColors.Accent
                            selected || abs(index - activeIndex) == 1 -> VinylColors.Ink
                            else -> VinylColors.SecondaryInk
                        }
                    )
                    line.secondaryText?.takeIf { it.isNotBlank() }?.let { translation ->
                        Text(
                            translation, textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium, lineHeight = 21.sp,
                            color = VinylColors.SecondaryInk
                        )
                    }
                }
            }
        }
    }
}

private suspend fun LazyListState.centerLyric(index: Int, viewport: Int) {
    // The leading padding puts the start of an item at mid-screen. Measure the actual row
    // before centering it so wrapping and translations get their full share of space.
    if (layoutInfo.visibleItemsInfo.none { it.index == index }) scrollToItem(index)
    val row = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return
    animateScrollToItem(index, row.size.coerceAtMost(viewport) / 2)
}
