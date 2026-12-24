package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxiaozhouljt.hifimusic.core.library.TrackLibraryEngine
import com.luxiaozhouljt.hifimusic.core.model.AlbumGroup
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.ui.components.ArtistCircleCard
import com.luxiaozhouljt.hifimusic.ui.components.KipCircularIconButton
import com.luxiaozhouljt.hifimusic.ui.components.TrackRowItem
import com.luxiaozhouljt.hifimusic.ui.components.VinylAlbumSleeveCard
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState

private enum class SourceFilter(val label: String) {
    ALL("全部"),
    LOCAL("本地"),
    REMOTE("远程")
}

enum class LibraryViewTab(val label: String, val headline: String) {
    SONGS("歌曲", "探索歌曲"),
    ALBUMS("专辑", "探索专辑"),
    ARTISTS("歌手", "探索歌手"),
    FOLDERS("目录", "目录浏览")
}

/**
 * Exact KIP Explore Library Screen:
 * Bold Acid-Lime (#D8F86A) rounded-bottom header card with crisp pure black typography & outlined circular buttons,
 * followed by solid-white / dark-charcoal count-badged filter pills and 2-column KIP grids.
 */
@Composable
fun LibraryScreen(
    uiState: MusicUiState,
    initialTab: LibraryViewTab = LibraryViewTab.SONGS,
    onBack: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onEnqueueNext: (Track) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onCacheTracksOffline: (String, List<Track>) -> Unit,
    onOpenAlbum: (AlbumGroup) -> Unit,
    onRequestLocalPermission: () -> Unit,
    onScanLocal: () -> Unit,
    onSyncRemote: () -> Unit,
    onOpenScanFilters: () -> Unit,
    onGoRemoteServers: () -> Unit
) {
    var sourceFilter by rememberSaveable { mutableStateOf(SourceFilter.ALL) }
    var viewTab by rememberSaveable(initialTab) { mutableStateOf(initialTab) }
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
    val scopedFolders = remember(scopedTracks) {
        scopedTracks.groupBy { it.folderName.ifBlank { "默认目录" } }.entries
            .sortedBy { it.key.lowercase() }
    }

    val displayedTracks = remember(scopedTracks, drillKind, drillTitle) {
        when {
            drillTitle == null -> scopedTracks
            drillKind == "ARTIST" -> {
                val target = drillTitle!!.trim().lowercase()
                scopedTracks.filter { it.artist.trim().lowercase() == target }
            }
            drillKind == "FOLDER" -> {
                val target = drillTitle!!.trim().lowercase()
                scopedTracks.filter { it.folderName.ifBlank { "默认目录" }.trim().lowercase() == target }
            }
            else -> scopedTracks
        }
    }

    BackHandler(enabled = drillTitle != null) {
        drillTitle = null
        drillKind = null
    }

    fun triggerRefresh() {
        when (sourceFilter) {
            SourceFilter.LOCAL -> {
                if (uiState.hasLocalPermission) onScanLocal() else onRequestLocalPermission()
            }
            SourceFilter.REMOTE -> {
                if (uiState.remoteServers.any { it.enabled }) onSyncRemote() else onGoRemoteServers()
            }
            SourceFilter.ALL -> {
                val hasRemote = uiState.remoteServers.any { it.enabled }
                if (hasRemote) onSyncRemote()
                if (uiState.hasLocalPermission) {
                    onScanLocal()
                } else if (!hasRemote) {
                    onRequestLocalPermission()
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VinylColors.ObsidianBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        // Exact KIP Acid-Lime Rounded-Bottom Top Header Block
        Surface(
            shape = RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp),
            color = VinylColors.AcidLime,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 10.dp, end = 18.dp, top = 8.dp, bottom = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (drillTitle != null) {
                                drillTitle = null
                                drillKind = null
                            } else {
                                onBack()
                            }
                        }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                            tint = VinylColors.OnAcidLime
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KipCircularIconButton(
                            icon = Icons.Rounded.FilterList,
                            contentDescription = "过滤",
                            onClick = onOpenScanFilters,
                            onLightSurface = true,
                            size = 36.dp
                        )
                        KipCircularIconButton(
                            icon = Icons.Rounded.Dns,
                            contentDescription = "远程曲库",
                            onClick = onGoRemoteServers,
                            onLightSurface = true,
                            size = 36.dp
                        )
                        KipCircularIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "刷新曲库",
                            onClick = ::triggerRefresh,
                            onLightSurface = true,
                            size = 36.dp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Column(modifier = Modifier.padding(horizontal = 10.dp)) {
                    Text(
                        text = drillTitle ?: viewTab.headline,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 25.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = VinylColors.OnAcidLime,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = if (drillTitle != null) {
                            "${displayedTracks.size} 首曲目"
                        } else {
                            "${scopedTracks.size} 首歌曲 · ${scopedAlbums.size} 张专辑 · ${scopedArtists.size} 位歌手"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = VinylColors.OnAcidLime.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (uiState.isScanningLocal || uiState.syncingServerIds.isNotEmpty()) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = VinylColors.AcidLime,
                trackColor = Color.Transparent
            )
        }

        if (drillTitle == null) {
            // Exact KIP Count-Badged Filter Pills Row (Selected = Solid White + Black Dot; Unselected = Dark Charcoal)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(LibraryViewTab.entries, key = { "vt_${it.name}" }) { vt ->
                    val active = vt == viewTab
                    val count = when (vt) {
                        LibraryViewTab.SONGS -> scopedTracks.size
                        LibraryViewTab.ALBUMS -> scopedAlbums.size
                        LibraryViewTab.ARTISTS -> scopedArtists.size
                        LibraryViewTab.FOLDERS -> scopedFolders.size
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) Color.White else VinylColors.SlateCard,
                        border = if (active) null else BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { viewTab = vt }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = vt.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) VinylColors.OnAcidLime else VinylColors.MistText
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) VinylColors.OnAcidLime else VinylColors.ElevatedCard)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$count",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) Color.White else VinylColors.MutedSlateText
                                )
                            }
                        }
                    }
                }
            }

            // Compact Source Scope Toggle (全部 / 本地 / 远程)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SourceFilter.entries.forEach { sf ->
                    val active = sf == sourceFilter
                    Text(
                        text = sf.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                        ),
                        color = if (active) VinylColors.AcidLime else VinylColors.DimText,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { sourceFilter = sf }
                            .padding(vertical = 2.dp, horizontal = 2.dp)
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }

        when {
            drillTitle != null -> {
                LibraryTrackList(
                    tracks = displayedTracks,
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
                SimpleEmptyAction(
                    message = "需要访问本机音频权限",
                    actionLabel = "授权并扫描",
                    onAction = onRequestLocalPermission
                )
            }

            sourceFilter == SourceFilter.REMOTE && uiState.remoteTracks.isEmpty() -> {
                SimpleEmptyAction(
                    message = "暂无远程曲目",
                    actionLabel = "配置远程曲库",
                    onAction = onGoRemoteServers
                )
            }

            scopedTracks.isEmpty() -> {
                SimpleEmptyAction(
                    message = "暂无曲目",
                    actionLabel = if (uiState.hasLocalPermission) "扫描本地" else "授权扫描",
                    onAction = { if (uiState.hasLocalPermission) onScanLocal() else onRequestLocalPermission() }
                )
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

            viewTab == LibraryViewTab.ALBUMS -> {
                val pairs = scopedAlbums.chunked(2)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    items(items = pairs, key = { p -> "lib_alb_${p.first().key}" }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            VinylAlbumSleeveCard(
                                album = pair[0],
                                onClick = { onOpenAlbum(pair[0]) },
                                onQuickPlay = { onPlayTracks(pair[0].tracks, 0) },
                                modifier = Modifier.weight(1f)
                            )
                            if (pair.size > 1) {
                                VinylAlbumSleeveCard(
                                    album = pair[1],
                                    onClick = { onOpenAlbum(pair[1]) },
                                    onQuickPlay = { onPlayTracks(pair[1].tracks, 0) },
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
                val rows = scopedArtists.chunked(2)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(items = rows, key = { r -> "lib_art_${r.first().key}" }) { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            ArtistCircleCard(
                                artist = row[0],
                                onClick = {
                                    drillKind = "ARTIST"
                                    drillTitle = row[0].name
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (row.size > 1) {
                                ArtistCircleCard(
                                    artist = row[1],
                                    onClick = {
                                        drillKind = "ARTIST"
                                        drillTitle = row[1].name
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            viewTab == LibraryViewTab.FOLDERS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(items = scopedFolders, key = { idx, e -> "fld_${idx}_${e.key}" }) { _, entry ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = VinylColors.SlateCard,
                            border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    drillKind = "FOLDER"
                                    drillTitle = entry.key
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = VinylColors.AcidLime)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.key, style = MaterialTheme.typography.titleMedium, color = VinylColors.MistText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${entry.value.size} 首", style = MaterialTheme.typography.labelMedium, color = VinylColors.MutedSlateText)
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
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
    ) {
        if (tracks.isNotEmpty()) {
            item(key = "${keyPrefix}_play") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = VinylColors.AcidLime,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onPlayTracks(tracks, 0) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = VinylColors.OnAcidLime, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("播放全部", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = VinylColors.OnAcidLime)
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
private fun SimpleEmptyAction(
    message: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = VinylColors.MutedSlateText)
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VinylColors.AcidLime,
                    contentColor = VinylColors.OnAcidLime
                ),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(actionLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}
