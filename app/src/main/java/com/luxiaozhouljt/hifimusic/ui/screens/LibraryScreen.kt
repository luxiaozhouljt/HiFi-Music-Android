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
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.ui.components.TrackRowItem
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState

private enum class LibraryTab(val label: String) {
    ALL("全部曲目"),
    LOCAL("本地扫描"),
    ALBUMS("专辑"),
    ARTISTS("歌手"),
    FOLDERS("目录")
}

@Composable
fun LibraryScreen(
    uiState: MusicUiState,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onEnqueueNext: (Track) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onRequestLocalPermission: () -> Unit,
    onScanLocal: () -> Unit,
    onOpenScanFilters: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableStateOf(LibraryTab.ALL) }
    var selectedGroupName by rememberSaveable { mutableStateOf<String?>(null) }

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
            if (selectedGroupName != null) {
                IconButton(
                    onClick = { selectedGroupName = null },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        tint = VinylColors.MistText
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = selectedGroupName ?: "音乐曲库",
                    style = MaterialTheme.typography.headlineMedium,
                    color = VinylColors.MistText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "共 ${uiState.allTracks.size} 首 · 本地 ${uiState.localTracks.size} 首",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VinylColors.MutedSlateText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onOpenScanFilters) {
                Icon(
                    imageVector = Icons.Rounded.FilterList,
                    contentDescription = "本地过滤设置",
                    tint = VinylColors.MutedSlateText
                )
            }
            IconButton(
                onClick = {
                    if (uiState.hasLocalPermission) onScanLocal() else onRequestLocalPermission()
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "重新扫描本地音乐",
                    tint = VinylColors.AmberGold
                )
            }
        }

        if (uiState.isScanningLocal) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = VinylColors.AmberGold,
                trackColor = VinylColors.SlateCard
            )
        }

        if (selectedGroupName == null) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(LibraryTab.entries, key = { it.name }) { tab ->
                    val active = tab == selectedTab
                    FilterChip(
                        selected = active,
                        onClick = {
                            selectedTab = tab
                            selectedGroupName = null
                        },
                        label = { Text(tab.label) },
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
        }

        Spacer(modifier = Modifier.height(6.dp))

        when {
            selectedGroupName != null -> {
                val groupTracks = remember(uiState.allTracks, selectedTab, selectedGroupName) {
                    when (selectedTab) {
                        LibraryTab.ALBUMS -> uiState.allTracks.filter { it.album == selectedGroupName }
                        LibraryTab.ARTISTS -> uiState.allTracks.filter { it.artist == selectedGroupName }
                        LibraryTab.FOLDERS -> uiState.allTracks.filter { it.folderName == selectedGroupName }
                        else -> uiState.allTracks
                    }
                }
                TrackListContent(
                    tracks = groupTracks,
                    keyPrefix = "grp_${selectedTab.name}_${selectedGroupName}",
                    uiState = uiState,
                    onPlayTracks = onPlayTracks,
                    onEnqueueNext = onEnqueueNext,
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylist = onAddToPlaylist
                )
            }

            selectedTab == LibraryTab.ALL -> {
                TrackListContent(
                    tracks = uiState.allTracks,
                    keyPrefix = "lib_all",
                    uiState = uiState,
                    onPlayTracks = onPlayTracks,
                    onEnqueueNext = onEnqueueNext,
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylist = onAddToPlaylist
                )
            }

            selectedTab == LibraryTab.LOCAL -> {
                if (!uiState.hasLocalPermission) {
                    LocalPermissionCard(onRequestPermission = onRequestLocalPermission)
                } else if (uiState.localTracks.isEmpty() && !uiState.isScanningLocal) {
                    EmptyLibraryCard(
                        title = "未发现符合条件的本地音乐",
                        subtitle = "当前已自动过滤短于 ${uiState.localMinDurationMs / 1000} 秒的提示音，可在右上角调整过滤规则或重新扫描。",
                        actionLabel = "立即扫描",
                        onAction = onScanLocal
                    )
                } else {
                    TrackListContent(
                        tracks = uiState.localTracks,
                        keyPrefix = "lib_local",
                        uiState = uiState,
                        onPlayTracks = onPlayTracks,
                        onEnqueueNext = onEnqueueNext,
                        onToggleFavorite = onToggleFavorite,
                        onAddToPlaylist = onAddToPlaylist
                    )
                }
            }

            selectedTab == LibraryTab.ALBUMS -> {
                val albums = remember(uiState.allTracks) {
                    uiState.allTracks.groupBy { it.album.ifBlank { "未知专辑" } }.entries
                        .sortedBy { it.key.lowercase() }
                }
                GroupListContent(
                    entries = albums,
                    keyPrefix = "album",
                    icon = Icons.Rounded.Album,
                    onSelect = { selectedGroupName = it }
                )
            }

            selectedTab == LibraryTab.ARTISTS -> {
                val artists = remember(uiState.allTracks) {
                    uiState.allTracks.groupBy { it.artist.ifBlank { "未知艺术家" } }.entries
                        .sortedBy { it.key.lowercase() }
                }
                GroupListContent(
                    entries = artists,
                    keyPrefix = "artist",
                    icon = Icons.Rounded.Person,
                    onSelect = { selectedGroupName = it }
                )
            }

            selectedTab == LibraryTab.FOLDERS -> {
                val folders = remember(uiState.allTracks) {
                    uiState.allTracks.groupBy { it.folderName.ifBlank { "默认目录" } }.entries
                        .sortedBy { it.key.lowercase() }
                }
                GroupListContent(
                    entries = folders,
                    keyPrefix = "folder",
                    icon = Icons.Rounded.Folder,
                    onSelect = { selectedGroupName = it }
                )
            }
        }
    }
}

@Composable
private fun TrackListContent(
    tracks: List<Track>,
    keyPrefix: String,
    uiState: MusicUiState,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onEnqueueNext: (Track) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (tracks.isNotEmpty()) {
            item(key = "${keyPrefix}_play_all") {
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
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = VinylColors.ChampagneGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "播放全部",
                                style = MaterialTheme.typography.labelMedium,
                                color = VinylColors.ChampagneGold
                            )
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
                onClick = { onPlayTracks(tracks, index) },
                onEnqueueNext = { onEnqueueNext(track) },
                onToggleFavorite = { onToggleFavorite(track) },
                onAddToPlaylist = { onAddToPlaylist(track) }
            )
        }
    }
}

@Composable
private fun GroupListContent(
    entries: List<Map.Entry<String, List<Track>>>,
    keyPrefix: String,
    icon: ImageVector,
    onSelect: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(
            items = entries,
            key = { idx, entry -> "${keyPrefix}_${idx}_${entry.key}" }
        ) { _, entry ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VinylColors.SlateCard,
                border = BorderStroke(0.75.dp, VinylColors.HairlineBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelect(entry.key) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(VinylColors.ElevatedCard),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = VinylColors.AmberGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.key,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = VinylColors.MistText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${entry.value.size} 首曲目",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VinylColors.MutedSlateText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalPermissionCard(onRequestPermission: () -> Unit) {
    EmptyLibraryCard(
        title = "授予本地音频读取权限",
        subtitle = "仅用于通过系统 MediaStore 扫描本机音乐文件及内嵌封面标签，不收集或上传任何隐私数据。",
        actionLabel = "授权并扫描本地音乐",
        onAction = onRequestPermission
    )
}

@Composable
private fun EmptyLibraryCard(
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
            shape = RoundedCornerShape(18.dp),
            color = VinylColors.SlateCard,
            border = BorderStroke(0.8.dp, VinylColors.HairlineBorder)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = VinylColors.AmberGold,
                    modifier = Modifier.size(42.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = VinylColors.MistText
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = VinylColors.MutedSlateText
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VinylColors.AmberGold,
                        contentColor = VinylColors.ObsidianBg
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(actionLabel, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
