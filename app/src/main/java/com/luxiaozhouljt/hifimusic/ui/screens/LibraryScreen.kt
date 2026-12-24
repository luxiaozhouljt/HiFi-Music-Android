package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.ui.graphics.Color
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
    ALL("全部"),
    LOCAL("本地"),
    REMOTE("远程")
}

enum class LibraryViewTab(val label: String) {
    SONGS("歌曲"),
    ALBUMS("专辑"),
    ARTISTS("歌手"),
    FOLDERS("目录")
}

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VinylColors.ObsidianBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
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
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = VinylColors.MistText)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = drillTitle ?: "全部曲库",
                    style = MaterialTheme.typography.titleLarge,
                    color = VinylColors.MistText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${displayedTracks.size} 首",
                    style = MaterialTheme.typography.labelMedium,
                    color = VinylColors.MutedSlateText
                )
            }
            IconButton(onClick = onOpenScanFilters) {
                Icon(Icons.Rounded.FilterList, contentDescription = "过滤", tint = VinylColors.MutedSlateText)
            }
            IconButton(
                onClick = {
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
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "刷新曲库", tint = VinylColors.AmberGold)
            }
        }

        if (uiState.isScanningLocal || uiState.syncingServerIds.isNotEmpty()) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp),
                color = VinylColors.AmberGold,
                trackColor = Color.Transparent
            )
        }

        if (drillTitle == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SourceFilter.entries.forEach { sf ->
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
                        border = null
                    )
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(LibraryViewTab.entries, key = { "vt_${it.name}" }) { vt ->
                    val active = vt == viewTab
                    Text(
                        text = vt.label,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (active) VinylColors.MistText else VinylColors.DimText,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { viewTab = vt }
                            .padding(vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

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
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(items = pairs, key = { p -> "lib_alb_${p.first().key}" }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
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
                            repeat(3 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                        }
                    }
                }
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
                    itemsIndexed(items = folders, key = { idx, e -> "fld_${idx}_${e.key}" }) { _, entry ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = VinylColors.SlateCard,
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
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = VinylColors.AmberGold)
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
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (tracks.isNotEmpty()) {
            item(key = "${keyPrefix}_play") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = VinylColors.SlateCard,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onPlayTracks(tracks, 0) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = VinylColors.AmberGold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("播放全部", style = MaterialTheme.typography.labelMedium, color = VinylColors.MistText)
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
                colors = ButtonDefaults.buttonColors(containerColor = VinylColors.AmberGold, contentColor = Color.White),
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(actionLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
