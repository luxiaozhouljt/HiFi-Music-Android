package com.starchord.app.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.starchord.app.core.model.CellularBitratePolicy
import com.starchord.app.core.model.OfflineCacheLimitPolicy
import com.starchord.app.core.model.Track
import com.starchord.app.ui.components.RoundIconButton
import com.starchord.app.ui.components.TrackRowItem
import com.starchord.app.ui.theme.VinylColors
import com.starchord.app.viewmodel.MusicUiState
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
    onSelectTrack: (List<Track>, Int) -> Unit,
    onPlayAll: (List<Track>) -> Unit,
    onEnqueueNext: (Track) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onSelectOfflineQuality: (CellularBitratePolicy) -> Unit,
    onSelectOfflineLimit: (OfflineCacheLimitPolicy) -> Unit,
    onClearCovers: () -> Unit,
    onCancelPreCache: () -> Unit,
    onRemoveCachedTrack: (Track) -> Unit,
    onClearAllCaches: () -> Unit
) {
    val cachedTracks = remember(uiState.allTracks, uiState.cachedTrackKeys) {
        uiState.allTracks.filter { it.stableKey in uiState.cachedTrackKeys }
    }
    val progress = uiState.preCacheProgress
    var confirmClearAll by remember { mutableStateOf(false) }
    var confirmCovers by remember { mutableStateOf(false) }
    if (confirmClearAll || confirmCovers) {
        fun dismiss() { confirmClearAll = false; confirmCovers = false }
        AlertDialog(
            onDismissRequest = ::dismiss,
            title = { Text(if (confirmClearAll) "清空全部缓存？" else "清理封面缓存？") },
            text = {
                Text(if (confirmClearAll) "将移除 ${cachedTracks.size} 首离线歌曲和封面图片。服务器和本机的原文件会保留。"
                     else "只清理封面图片，保留所有离线歌曲。")
            },
            confirmButton = {
                TextButton(
                    enabled = !uiState.isClearingCache && (!confirmClearAll || !progress.active),
                    onClick = {
                        if (confirmClearAll) onClearAllCaches() else onClearCovers()
                        dismiss()
                    }
                ) { Text("清理", color = VinylColors.ErrorCrimson) }
            },
            dismissButton = { TextButton(onClick = ::dismiss) { Text("取消") } }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VinylColors.Background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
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
                RoundIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    onClick = onBack,
                    size = 40.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "离线与存储",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        fontFamily = FontFamily.Serif,
                        color = VinylColors.Ink
                    )
                    val limitText = if (uiState.offlineCacheLimit == OfflineCacheLimitPolicy.UNLIMITED) {
                        "上限不限"
                    } else {
                        "上限 ${uiState.offlineCacheLimit.label}"
                    }
                    Text(
                        text = "${cachedTracks.size} 首 · ${formatBytesMb(uiState.cacheStats.audioCacheBytes)} · $limitText",
                        style = MaterialTheme.typography.labelMedium,
                        color = VinylColors.SecondaryInk
                    )
                }
                if (cachedTracks.isNotEmpty() && !progress.active && !uiState.isClearingCache) {
                    RoundIconButton(
                        icon = Icons.Rounded.DeleteSweep,
                        contentDescription = "清空全部缓存",
                        onClick = { confirmClearAll = true },
                        size = 40.dp
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "offline_quality_setting") {
                    val selectedPolicy = uiState.offlineCacheQuality
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(VinylColors.Panel)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "缓存音质",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = VinylColors.Ink
                            )
                            Text(
                                text = if (selectedPolicy == CellularBitratePolicy.RAW_LOSSLESS) "原始音质" else "${selectedPolicy.bitrateKbps} kbps",
                                style = MaterialTheme.typography.labelMedium,
                                color = VinylColors.Accent
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CellularBitratePolicy.entries.forEach { policy ->
                                val active = policy == selectedPolicy
                                val chipLabel = when (policy) {
                                    CellularBitratePolicy.RAW_LOSSLESS -> "原始音质"
                                    CellularBitratePolicy.HIGH_320 -> "320k"
                                    CellularBitratePolicy.BALANCED_192 -> "192k"
                                    CellularBitratePolicy.SAVER_128 -> "128k"
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(if (policy == CellularBitratePolicy.RAW_LOSSLESS) 1.3f else 1f)
                                        .clip(CircleShape)
                                        .background(if (active) VinylColors.Accent else VinylColors.ElevatedCard)
                                        .clickable { onSelectOfflineQuality(policy) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = chipLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (active) VinylColors.OnAccent else VinylColors.SecondaryInk,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (selectedPolicy == CellularBitratePolicy.RAW_LOSSLESS) {
                                "下载远程曲库原始无损文件，对后续新缓存生效"
                            } else {
                                "按 ${selectedPolicy.bitrateKbps} kbps 转码缓存以节省空间，对后续新缓存生效"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = VinylColors.SecondaryInk
                        )

                        HorizontalDivider(color = VinylColors.SubtleDivider, thickness = 0.6.dp)

                        val selectedLimit = uiState.offlineCacheLimit
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "缓存容量上限",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = VinylColors.Ink
                            )
                            Text(
                                text = selectedLimit.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = VinylColors.Accent
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OfflineCacheLimitPolicy.entries.forEach { limitPolicy ->
                                val active = limitPolicy == selectedLimit
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(if (active) VinylColors.Accent else VinylColors.ElevatedCard)
                                        .clickable { onSelectOfflineLimit(limitPolicy) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = limitPolicy.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (active) VinylColors.OnAccent else VinylColors.SecondaryInk,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (selectedLimit == OfflineCacheLimitPolicy.UNLIMITED) {
                                "不自动清理已手动缓存的离线歌曲，适合囤无损专辑"
                            } else {
                                "超过 ${selectedLimit.label} 后，新缓存时自动释放最早的离线曲目"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = VinylColors.SecondaryInk
                        )
                    }
                }
                item(key = "cover_storage") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(VinylColors.Panel)
                            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("封面缓存", modifier = Modifier.weight(1f), color = VinylColors.Ink, style = MaterialTheme.typography.bodyLarge)
                        Text(formatBytesMb(uiState.cacheStats.imageCacheBytes), color = VinylColors.SecondaryInk, style = MaterialTheme.typography.bodyMedium)
                        TextButton(
                            enabled = !uiState.isClearingCache && uiState.cacheStats.imageCacheBytes > 0,
                            onClick = { confirmCovers = true }
                        ) { Text("清理") }
                    }
                }
                if (progress.active) {
                    item(key = "offline_active_task") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = VinylColors.Panel,
                            border = BorderStroke(1.dp, VinylColors.Accent.copy(alpha = 0.65f)),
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
                                            .background(VinylColors.AccentContainer)
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "正在离线缓存",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = VinylColors.Accent
                                        )
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                    Text(
                                        text = "${progress.overallPercent}%",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = VinylColors.Accent
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    TextButton(
                                        onClick = onCancelPreCache,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "取消",
                                            tint = VinylColors.SecondaryInk,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text("取消", style = MaterialTheme.typography.labelMedium, color = VinylColors.SecondaryInk)
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = progress.currentTrackTitle.ifBlank { progress.label },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = VinylColors.Ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (progress.currentTrackArtist.isNotBlank()) {
                                        Text(
                                            text = progress.currentTrackArtist,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = VinylColors.SecondaryInk,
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
                                        color = VinylColors.Accent,
                                        trackColor = VinylColors.SurfaceHighlight
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(999.dp)),
                                        color = VinylColors.Accent,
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
                                        color = VinylColors.SecondaryInk
                                    )
                                    if (progress.totalBytes > 0L) {
                                        Text(
                                            text = "${formatBytesMb(progress.bytesCached)} / ${formatBytesMb(progress.totalBytes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VinylColors.DeepAccent
                                        )
                                    } else if (progress.bytesCached > 0L) {
                                        Text(
                                            text = formatBytesMb(progress.bytesCached),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VinylColors.DeepAccent
                                        )
                                    }
                                }

                                // Show remaining queued items when batch caching an album/playlist
                                if (progress.pendingTracks.size > 1) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(VinylColors.Background.copy(alpha = 0.55f))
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
                                                color = VinylColors.SecondaryInk,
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
                                    color = VinylColors.Ink
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "在播放页点「缓存」，也可以在专辑页缓存整张专辑",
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
                                color = VinylColors.Ink,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = VinylColors.Accent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onPlayAll(cachedTracks) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = VinylColors.OnAccent, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("播放全部", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = VinylColors.OnAccent)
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
                            onClick = { onSelectTrack(cachedTracks, idx) },
                            onEnqueueNext = { onEnqueueNext(track) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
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
