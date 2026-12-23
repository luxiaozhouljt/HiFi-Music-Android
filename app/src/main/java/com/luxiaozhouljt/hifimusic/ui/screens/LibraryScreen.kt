package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luxiaozhouljt.hifimusic.core.library.TrackLibraryEngine
import com.luxiaozhouljt.hifimusic.core.model.AlbumGroup
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.ui.components.ArtistCircleCard
import com.luxiaozhouljt.hifimusic.ui.components.TrackRowItem
import com.luxiaozhouljt.hifimusic.ui.components.VinylAlbumSleeveCard
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState

private enum class SourceFilter(val label: String) {
    ALL("全部来源"),
    LOCAL("本机音乐"),
    REMOTE("电脑曲库")
}

private enum class LibraryViewTab(val label: String) {
    ALBUMS("专辑墙"),
    ARTISTS("歌手墙"),
    SONGS("全部歌曲"),
    FOLDERS("目录")
}

@Composable
fun LibraryScreen(
    uiState: MusicUiState,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onEnqueueNext: (Track) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onCacheTracksOffline: (String, List<Track>) -> Unit,
    onOpenAlbum: (AlbumGroup) -> Unit,
    onRequestLocalPermission: () -> Unit,
    onScanLocal: () -> Unit,
    onOpenScanFilters: () -> Unit,
    onGoRemoteServers: () -> Unit
) {
    var sourceFilter by rememberSaveable { mutableStateOf(SourceFilter.ALL) }
    var viewTab by rememberSaveable { mutableStateOf(LibraryViewTab.ALBUMS) }
    var drillTitle by rememberSaveable { mutableStateOf<String?>(null) }
    var drillKind by rememberSaveable { mutableStateOf<String?>(null) }

    val scopedTracks = remember(uiState.allTracks, uiState.localTracks, uiState.remoteTracks, sourceFilter) {
        when (sourceFilter) {
            SourceFilter.ALL -> uiState.allTracks
            SourceFilter.LOCAL -> uiState.localTracks
            SourceFilter.REMOTE -> uiState.remoteTracks
        }
    }

    val scopedAlbums = remember(scopedTracks) { TrackLibraryEngine.groupAlbums(scopedTracks) }
    val scopedArtists = remember(scopedTracks) { TrackLibraryEngine.groupArtists(scopedTracks) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VinylColors.ObsidianBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (drillTitle != null) {
                IconButton(
                    onClick = {
                        drillTitle = null
                        drillKind = null
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = VinylColors.MistText)
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = drillTitle ?: "音乐曲库",
                    style = MaterialTheme.typography.headlineMedium,
                    color = VinylColors.MistText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "共 ${uiState.allTracks.size} 首 · 本地 ${uiState.localTracks.size} · 电脑 ${uiState.remoteTracks.size}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VinylColors.MutedSlateText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onOpenScanFilters) {
                Icon(Icons.Rounded.FilterList, contentDescription = "本地过滤", tint = VinylColors.MutedSlateText)
            }
            IconButton(
                onClick = {
                    if (uiState.hasLocalPermission) onScanLocal() else onRequestLocalPermission()
                }
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "扫描本地", tint = VinylColors.AmberGold)
            }
        }

        if (uiState.isScanningLocal || uiState.syncingServerIds.isNotEmpty()) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = VinylColors.AmberGold,
                trackColor = VinylColors.SlateCard
            )
        }

        if (drillTitle == null) {
            // Source Filter Pills
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(SourceFilter.entries, key = { "src_${it.name}" }) { sf ->
                    val active = sf == sourceFilter
                    FilterChip(
                        selected = active,
                        onClick = { sourceFilter = sf },
                        label = { Text(sf.label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VinylColors.AmberContainer,
                            selectedLabelColor = VinylColors.ChampagneGold,
                            containerColor = VinylColors.SlateCard,
                            labelColor = VinylColors.MutedSlateText
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = active,
                            borderColor = VinylColors.HairlineBorder,
                            selectedBorderColor = VinylColors.AmberGold.copy(alpha = 0.55f)
                        )
                    )
                }
            }

            // View Mode Tabs
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(LibraryViewTab.entries, key = { "vt_${it.name}" }) { vt ->
                    val active = vt == viewTab
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) VinylColors.ElevatedCard else VinylColors.ObsidianBg,
                        border = BorderStroke(
                            0.8.dp,
                            if (active) VinylColors.AmberGold.copy(alpha = 0.48f) else VinylColors.HairlineBorder
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { viewTab = vt }
                    ) {
                        Text(
                            text = vt.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) VinylColors.ChampagneGold else VinylColors.MutedSlateText,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        when {
            drillTitle != null -> {
                val filtered = remember(scopedTracks, drillKind, drillTitle) {
                    when (drillKind) {
                        "ARTIST" -> scopedTracks.filter { it.artist == drillTitle }
                        "FOLDER" -> scopedTracks.filter { it.folderName == drillTitle }
                        else -> scopedTracks
                    }
                }
                LibraryTrackList(
                    tracks = filtered,
                    keyPrefix = "drill_${drillKind}_${drillTitle}",
                    uiState = uiState,
                    onPlayTracks = onPlayTracks,
                    onEnqueueNext = onEnqueueNext,
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylist = onAddToPlaylist,
                    onCacheTracksOffline = onCacheTracksOffline
                )
            }

            sourceFilter == SourceFilter.LOCAL && !uiState.hasLocalPermission -> {
                LibraryEmptyPrompt(
                    icon = Icons.Rounded.Folder,
                    title = "授予本地音频权限",
                    subtitle = "仅用于读取本机无损/MP3 音频与内嵌封面标签，不收集任何个人数据。",
                    actionLabel = "授权并扫描",
                    onAction = onRequestLocalPermission
                )
            }

            sourceFilter == SourceFilter.REMOTE && uiState.remoteTracks.isEmpty() -> {
                LibraryEmptyPrompt(
                    icon = Icons.Rounded.Dns,
                    title = "尚未同步电脑曲库",
                    subtitle = "前往「远程」页添加 Navidrome 或 WebDAV 服务器，同步后即可在此浏览整套专辑封面墙。",
                    actionLabel = "前往配置电脑服务器",
                    onAction = onGoRemoteServers
                )
            }

            scopedTracks.isEmpty() -> {
                LibraryEmptyPrompt(
                    icon = Icons.Rounded.Folder,
                    title = "当前分类暂无曲目",
                    subtitle = "可以点击右上角扫描手机本地音乐，或前往「远程」页连接电脑 Navidrome / WebDAV。",
                    actionLabel = if (uiState.hasLocalPermission) "重新扫描本地" else "授予本地权限",
                    onAction = { if (uiState.hasLocalPermission) onScanLocal() else onRequestLocalPermission() }
                )
            }

            viewTab == LibraryViewTab.ALBUMS -> {
                val pairs = scopedAlbums.chunked(2)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(items = pairs, key = { p -> "lib_alb_${p.first().key}" }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VinylAlbumSleeveCard(
                                album = pair[0],
                                onClick = { onOpenAlbum(pair[0]) },
                                modifier = Modifier.weight(1f)
                            )
                            if (pair.size > 1) {
                                VinylAlbumSleeveCard(
                                    album = pair[1],
                                    onClick = { onOpenAlbum(pair[1]) },
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            viewTab == LibraryViewTab.ARTISTS -> {
                val rows = scopedArtists.chunked(3)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(items = rows, key = { r -> "lib_art_${r.first().key}" }) { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { artist ->
                                ArtistCircleCard(
                                    artist = artist,
                                    onClick = {
                                        drillKind = "ARTIST"
                                        drillTitle = artist.name
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(3 - row.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            viewTab == LibraryViewTab.SONGS -> {
                LibraryTrackList(
                    tracks = scopedTracks,
                    keyPrefix = "lib_songs_${sourceFilter.name}",
                    uiState = uiState,
                    onPlayTracks = onPlayTracks,
                    onEnqueueNext = onEnqueueNext,
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylist = onAddToPlaylist,
                    onCacheTracksOffline = onCacheTracksOffline
                )
            }

            viewTab == LibraryViewTab.FOLDERS -> {
                val folders = remember(scopedTracks) {
                    scopedTracks.groupBy { it.folderName.ifBlank { "默认目录" } }.entries
                        .sortedBy { it.key.lowercase() }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        items = folders,
                        key = { idx, entry -> "fld_${idx}_${entry.key}" }
                    ) { _, entry ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = VinylColors.GlassCard,
                            border = BorderStroke(0.75.dp, VinylColors.GlassBorderBrush),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    drillKind = "FOLDER"
                                    drillTitle = entry.key
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(VinylColors.ElevatedCard),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = VinylColors.AmberGold)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.key,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = VinylColors.MistText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${entry.value.size} 首曲目",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = VinylColors.MutedSlateText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryTrackList(
    tracks: List<Track>,
    keyPrefix: String,
    uiState: MusicUiState,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onEnqueueNext: (Track) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onCacheTracksOffline: (String, List<Track>) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (tracks.isNotEmpty()) {
            item(key = "${keyPrefix}_hdr") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${tracks.size} 首音轨",
                        style = MaterialTheme.typography.labelMedium,
                        color = VinylColors.MutedSlateText,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = VinylColors.AmberContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onPlayTracks(tracks, 0) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = VinylColors.ChampagneGold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("播放全部", style = MaterialTheme.typography.labelMedium, color = VinylColors.ChampagneGold)
                        }
                    }
                }
            }
        }
        itemsIndexed(
            items = tracks,
            key = { index, track -> "${keyPrefix}_${track.stableKey}_$index" }
        ) { index, track ->
            TrackRowItem(
                track = track,
                isCurrentTrack = uiState.currentTrack?.stableKey == track.stableKey,
                isPlaying = uiState.isPlaying,
                isFavorite = track.stableKey in uiState.favoriteKeys,
                isCachedOffline = track.stableKey in uiState.cachedTrackKeys,
                onClick = { onPlayTracks(tracks, index) },
                onEnqueueNext = { onEnqueueNext(track) },
                onToggleFavorite = { onToggleFavorite(track) },
                onAddToPlaylist = { onAddToPlaylist(track) },
                onCacheOffline = { onCacheTracksOffline(track.title, listOf(track)) }
            )
        }
    }
}

@Composable
private fun LibraryEmptyPrompt(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = VinylColors.GlassCard,
            border = BorderStroke(0.85.dp, VinylColors.GlassBorderBrush)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = VinylColors.AmberGold, modifier = Modifier.size(42.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Text(title, style = MaterialTheme.typography.titleLarge, color = VinylColors.MistText)
                Spacer(modifier = Modifier.height(8.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = VinylColors.MutedSlateText)
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VinylColors.AmberGold,
                        contentColor = VinylColors.ObsidianBg
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(actionLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
