package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.ui.components.KipAmbientBackdrop
import com.luxiaozhouljt.hifimusic.ui.components.KipCircularIconButton
import com.luxiaozhouljt.hifimusic.ui.components.TrackRowItem
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState
import java.util.Locale

/**
 * Dedicated Offline Cache screen showing:
 * 1. Real-time active download progress card (track name, byte progress, overall count, cancel button, queue preview)
 * 2. Explicitly cached offline tracks with play-all, single-track removal, and clear-all actions.
 */
@Composable
fun OfflineCacheScreen(
    uiState: MusicUiState,
    onBack: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onEnqueueNext: (Track) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onCacheTracksOffline: (String, List<Track>) -> Unit,
    onCancelPreCache: () -> Unit,
    onRemoveCachedTrack: (Track) -> Unit,
    onClearAllCaches: () -> Unit
) {
    val cachedTracks = remember(uiState.allTracks, uiState.cachedTrackKeys) {
        uiState.allTracks.filter { it.stableKey in uiState.cachedTrackKeys }
    }
    val progress = uiState.preCacheProgress

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        KipAmbientBackdrop(modifier = Modifier.fillMaxSize(), glowStrength = 0.35f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                KipCircularIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    onClick = onBack,
                    size = 38.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "离线缓存",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = VinylColors.MistText
                    )
                    Text(
                        text = "${cachedTracks.size} 首 · ${formatBytesMb(uiState.cacheStats.audioCacheBytes)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = VinylColors.MutedSlateText
                    )
                }
                if (cachedTracks.isNotEmpty()) {
                    KipCircularIconButton(
                        icon = Icons.Rounded.DeleteSweep,
                        contentDescription = "清空缓存",
                        onClick = onClearAllCaches,
                        size = 38.dp
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Live Active Download Task Card
                if (progress.active) {
                    item(key = "offline_active_task") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = VinylColors.SlateCard,
                            border = BorderStroke(1.dp, VinylColors.AcidLime.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(VinylColors.AmberContainer)
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "正在离线缓存",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = VinylColors.AcidLime
                                        )
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                    Text(
                                        text = "${progress.overallPercent}%",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = VinylColors.AcidLime
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    TextButton(
                                        onClick = onCancelPreCache,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "取消",
                                            tint = VinylColors.MutedSlateText,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text("取消", style = MaterialTheme.typography.labelMedium, color = VinylColors.MutedSlateText)
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = progress.currentTrackTitle.ifBlank { progress.label },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = VinylColors.MistText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (progress.currentTrackArtist.isNotBlank()) {
                                        Text(
                                            text = progress.currentTrackArtist,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = VinylColors.MutedSlateText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (progress.totalBytes > 0L || progress.total > 1) {
                                    LinearProgressIndicator(
                                        progress = { (progress.overallPercent / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(999.dp)),
                                        color = VinylColors.AcidLime,
                                        trackColor = VinylColors.SurfaceHighlight
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(999.dp)),
                                        color = VinylColors.AcidLime,
                                        trackColor = VinylColors.SurfaceHighlight
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val countLabel = if (progress.total > 1) {
                                        "第 ${(progress.completed + 1).coerceAtMost(progress.total)} / ${progress.total} 首 · 当前 ${progress.currentTrackPercent}%"
                                    } else {
                                        "当前进度 ${progress.currentTrackPercent}%"
                                    }
                                    Text(
                                        text = countLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = VinylColors.MutedSlateText
                                    )
                                    if (progress.totalBytes > 0L) {
                                        Text(
                                            text = "${formatBytesMb(progress.bytesCached)} / ${formatBytesMb(progress.totalBytes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VinylColors.ChampagneGold
                                        )
                                    } else if (progress.bytesCached > 0L) {
                                        Text(
                                            text = formatBytesMb(progress.bytesCached),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VinylColors.ChampagneGold
                                        )
                                    }
                                }

                                // Show remaining queued items when batch caching an album/playlist
                                if (progress.pendingTracks.size > 1) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(VinylColors.ObsidianBg.copy(alpha = 0.55f))
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "等待缓存 (${progress.pendingTracks.size - 1} 首)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VinylColors.DimText
                                        )
                                        progress.pendingTracks.drop(1).take(4).forEach { queued ->
                                            Text(
                                                text = "· ${queued.title} - ${queued.artist}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = VinylColors.MutedSlateText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (progress.pendingTracks.size > 5) {
                                            Text(
                                                text = "等还有 ${progress.pendingTracks.size - 5} 首…",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VinylColors.DimText
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Completed Offline Tracks Section
                if (cachedTracks.isEmpty() && !progress.active) {
                    item(key = "offline_empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 120.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDownload,
                                    contentDescription = null,
                                    tint = VinylColors.DimText,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = "暂无离线缓存",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VinylColors.MistText
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "仅保存你手动点击「离线缓存」的曲目",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VinylColors.DimText
                                )
                            }
                        }
                    }
                } else if (cachedTracks.isNotEmpty()) {
                    item(key = "offline_completed_hdr") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = null,
                                tint = VinylColors.LosslessEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "已缓存曲目 (${cachedTracks.size})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = VinylColors.MistText,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = VinylColors.AcidLime,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onPlayTracks(cachedTracks, 0) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = VinylColors.OnAcidLime, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("播放全部", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = VinylColors.OnAcidLime)
                                }
                            }
                        }
                    }

                    itemsIndexed(
                        items = cachedTracks,
                        key = { idx, track -> "off_${track.stableKey}_$idx" }
                    ) { idx, track ->
                        TrackRowItem(
                            track = track,
                            isCurrentTrack = uiState.currentTrack?.stableKey == track.stableKey,
                            isPlaying = uiState.isPlaying,
                            isFavorite = track.stableKey in uiState.favoriteKeys,
                            isCachedOffline = true,
                            onClick = { onPlayTracks(cachedTracks, idx) },
                            onEnqueueNext = { onEnqueueNext(track) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            onCacheOffline = { onCacheTracksOffline(track.title, listOf(track)) },
                            extraMenuActionLabel = "删除离线缓存",
                            onExtraMenuAction = { onRemoveCachedTrack(track) }
                        )
                    }
                }
            }
        }
    }
}

private fun formatBytesMb(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}
