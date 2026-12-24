package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.core.model.UserPlaylist
import com.luxiaozhouljt.hifimusic.ui.components.CoverArtwork
import com.luxiaozhouljt.hifimusic.ui.components.KipAmbientBackdrop
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState
import java.util.Locale

/**
 * Exact KIP Profile Screen:
 * Top-right olive-lime ambient radiance over matte carbon black, circular avatar/library header,
 * and crisp stacked dark full-width menu cards with right chevrons + separated bottom Settings card.
 */
@Composable
fun MineScreen(
    uiState: MusicUiState,
    resolvePlaylistTracks: (UserPlaylist) -> List<Track>,
    onOpenLibrary: () -> Unit,
    onOpenLibraryAlbums: () -> Unit,
    onOpenLibraryArtists: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenRecents: () -> Unit,
    onOpenOfflineCached: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onOpenPlaylist: (UserPlaylist) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onOpenImportDialog: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var renamingPlaylist by remember { mutableStateOf<UserPlaylist?>(null) }

    val avatarCover = remember(uiState.currentTrack, uiState.albums) {
        uiState.currentTrack?.artworkUri ?: uiState.albums.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri
    }

    val offlineStatusText = remember(uiState.preCacheProgress, uiState.cachedTrackKeys.size, uiState.cacheStats.audioCacheBytes) {
        if (uiState.preCacheProgress.active) {
            "下载中 ${uiState.preCacheProgress.overallPercent}%"
        } else if (uiState.cachedTrackKeys.isNotEmpty() && uiState.cacheStats.audioCacheBytes > 0L) {
            "${uiState.cachedTrackKeys.size} 首 · ${formatCacheMb(uiState.cacheStats.audioCacheBytes)}"
        } else {
            "${uiState.cachedTrackKeys.size} 首"
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        KipAmbientBackdrop(modifier = Modifier.fillMaxSize(), glowStrength = 0.48f)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Exact KIP Profile Header Block (Circular Avatar + Bold Title + Compact Subtitle)
            item(key = "kip_profile_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(VinylColors.ElevatedCard)
                            .border(1.2.dp, VinylColors.AcidLime.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!avatarCover.isNullOrBlank()) {
                            CoverArtwork(
                                artworkUri = avatarCover,
                                contentDescription = "星弦",
                                size = 58.dp,
                                cornerRadius = 29.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Album,
                                contentDescription = null,
                                tint = VinylColors.AcidLime,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "星弦",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = VinylColors.MistText
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${uiState.allTracks.size} 首歌曲 · ${uiState.albums.size} 张专辑 · ${uiState.artists.size} 位歌手",
                            style = MaterialTheme.typography.labelMedium,
                            color = VinylColors.MutedSlateText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Exact KIP Stacked Full-Width Dark Menu Cards
            item(key = "kip_menu_library") {
                KipProfileMenuCard(
                    title = "全部曲库",
                    trailingValue = "${uiState.allTracks.size} 首",
                    onClick = onOpenLibrary
                )
            }
            item(key = "kip_menu_favorites") {
                KipProfileMenuCard(
                    title = "我喜欢的",
                    trailingValue = "${uiState.favoriteTracks.size} 首",
                    onClick = onOpenFavorites
                )
            }
            item(key = "kip_menu_recents") {
                KipProfileMenuCard(
                    title = "最近播放",
                    trailingValue = "${uiState.recentTracks.size} 首",
                    onClick = onOpenRecents
                )
            }
            item(key = "kip_menu_offline") {
                KipProfileMenuCard(
                    title = "离线缓存",
                    trailingValue = offlineStatusText,
                    highlightTrailing = uiState.preCacheProgress.active,
                    onClick = onOpenOfflineCached
                )
            }
            item(key = "kip_menu_albums") {
                KipProfileMenuCard(
                    title = "我的专辑",
                    trailingValue = "${uiState.albums.size} 张",
                    onClick = onOpenLibraryAlbums
                )
            }
            item(key = "kip_menu_artists") {
                KipProfileMenuCard(
                    title = "歌手列表",
                    trailingValue = "${uiState.artists.size} 位",
                    onClick = onOpenLibraryArtists
                )
            }

            // Playlists Section Header
            item(key = "kip_playlists_hdr") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (uiState.playlists.isEmpty()) "歌单" else "歌单 · ${uiState.playlists.size}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = VinylColors.MutedSlateText,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = VinylColors.SlateCard,
                        border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onOpenImportDialog)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = VinylColors.MutedSlateText, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("导入", style = MaterialTheme.typography.labelMedium, color = VinylColors.MistText)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = VinylColors.AcidLime,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { showCreateDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = VinylColors.OnAcidLime, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("新建", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = VinylColors.OnAcidLime)
                        }
                    }
                }
            }

            if (uiState.playlists.isNotEmpty()) {
                items(items = uiState.playlists, key = { "mine_pl_${it.id}" }) { pl ->
                    val tracks = resolvePlaylistTracks(pl)
                    val coverUri = tracks.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri
                    var menuOpen by remember(pl.id) { mutableStateOf(false) }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = VinylColors.SlateCard,
                        border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenPlaylist(pl) }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!coverUri.isNullOrBlank()) {
                                CoverArtwork(
                                    artworkUri = coverUri,
                                    contentDescription = pl.name,
                                    size = 44.dp,
                                    cornerRadius = 9.dp
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(VinylColors.ElevatedCard),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.QueueMusic,
                                        contentDescription = null,
                                        tint = VinylColors.AcidLime,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pl.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                    color = VinylColors.MistText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${tracks.size} 首",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VinylColors.MutedSlateText
                                )
                            }

                            if (tracks.isNotEmpty()) {
                                IconButton(
                                    onClick = { onPlayTracks(tracks, 0) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.PlayArrow,
                                        contentDescription = "播放歌单",
                                        tint = VinylColors.AcidLime,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }

                            Box {
                                IconButton(
                                    onClick = { menuOpen = true },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.MoreVert,
                                        contentDescription = "更多",
                                        tint = VinylColors.DimText,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false },
                                    containerColor = VinylColors.ElevatedCard
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("重命名", color = VinylColors.MistText) },
                                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, tint = VinylColors.MutedSlateText) },
                                        onClick = {
                                            menuOpen = false
                                            renamingPlaylist = pl
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("删除", color = VinylColors.ErrorCrimson) },
                                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = VinylColors.ErrorCrimson) },
                                        onClick = {
                                            menuOpen = false
                                            onDeletePlaylist(pl.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Separated Bottom Settings Card (exact KIP bottom Logout card silhouette)
            item(key = "kip_menu_settings") {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = VinylColors.SlateCard,
                    border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenSettings)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "设置",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = VinylColors.MistText,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "设置",
                            tint = VinylColors.AcidLime,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            item(key = "mine_bottom") { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    if (showCreateDialog) {
        SimplePlaylistNameDialog(
            title = "新建歌单",
            initialName = "",
            confirmLabel = "创建",
            onDismiss = { showCreateDialog = false },
            onConfirm = {
                onCreatePlaylist(it)
                showCreateDialog = false
            }
        )
    }

    renamingPlaylist?.let { target ->
        SimplePlaylistNameDialog(
            title = "重命名歌单",
            initialName = target.name,
            confirmLabel = "保存",
            onDismiss = { renamingPlaylist = null },
            onConfirm = {
                onRenamePlaylist(target.id, it)
                renamingPlaylist = null
            }
        )
    }
}

@Composable
private fun KipProfileMenuCard(
    title: String,
    trailingValue: String,
    highlightTrailing: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = VinylColors.SlateCard,
        border = BorderStroke(0.8.dp, if (highlightTrailing) VinylColors.AcidLime.copy(alpha = 0.55f) else VinylColors.HairlineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = VinylColors.MistText,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = trailingValue,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (highlightTrailing) FontWeight.Bold else FontWeight.Normal
                ),
                color = if (highlightTrailing) VinylColors.AcidLime else VinylColors.MutedSlateText
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = VinylColors.DimText,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

private fun formatCacheMb(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 100.0) {
        String.format(Locale.US, "%.0f MB", mb)
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}

@Composable
private fun SimplePlaylistNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VinylColors.ElevatedCard,
        title = { Text(title, color = VinylColors.MistText) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                placeholder = { Text("输入歌单名称", color = VinylColors.DimText) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VinylColors.AcidLime,
                    unfocusedBorderColor = VinylColors.HairlineBorder,
                    focusedTextColor = VinylColors.MistText,
                    unfocusedTextColor = VinylColors.MistText
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text) },
                enabled = text.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VinylColors.AcidLime,
                    contentColor = VinylColors.OnAcidLime
                )
            ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = VinylColors.MutedSlateText)
            }
        }
    )
}
