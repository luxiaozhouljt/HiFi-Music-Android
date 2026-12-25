package com.luxiaozhouljt.hifimusic.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.core.model.UserPlaylist
import com.luxiaozhouljt.hifimusic.ui.components.CoverArtwork
import com.luxiaozhouljt.hifimusic.ui.components.HeadphoneStar
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState

@Composable
fun MineScreen(
    uiState: MusicUiState,
    resolvePlaylistTracks: (UserPlaylist) -> List<Track>,
    onOpenLibraryTab: (LibraryViewTab) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenOfflineCached: () -> Unit,
    onOpenRecents: () -> Unit,
    onOpenPlaylist: (UserPlaylist) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onOpenImportDialog: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var renameId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val library = uiState.allTracks
    val favoriteCount = uiState.favoriteTracks.size
    val recentCount = uiState.recentTracks.size
    val offlineStatus = if (uiState.preCacheProgress.active) {
        "${uiState.preCacheProgress.overallPercent}%"
    } else {
        "${uiState.cachedTrackKeys.size} 首"
    }

    MainTabPage(
        title = "我的",
        action = {
            IconButton(onClick = onOpenSettings, modifier = Modifier.background(VinylColors.Panel, CircleShape)) {
                Icon(Icons.Outlined.Settings, contentDescription = "设置", tint = VinylColors.Ink)
            }
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
        ) {
            item(key = "library") {
                // Plan A Hero Card: All Library + 4 direct jump pills (Songs / Albums / Artists / Folders)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFFEAD7FF), Color(0xFFC59BF9))))
                        .clickable(role = Role.Button, onClick = { onOpenLibraryTab(LibraryViewTab.SONGS) })
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("全部曲库", style = MaterialTheme.typography.titleMedium, color = VinylColors.TileInk)
                            Text("${library.size} 首", style = MaterialTheme.typography.headlineMedium, color = VinylColors.TileInk)
                        }
                        HeadphoneStar(Modifier.size(82.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LibraryQuickPill("歌曲", Modifier.weight(1f)) { onOpenLibraryTab(LibraryViewTab.SONGS) }
                        LibraryQuickPill("专辑 ${uiState.albums.size}", Modifier.weight(1.15f)) { onOpenLibraryTab(LibraryViewTab.ALBUMS) }
                        LibraryQuickPill("歌手 ${uiState.artists.size}", Modifier.weight(1.15f)) { onOpenLibraryTab(LibraryViewTab.ARTISTS) }
                        LibraryQuickPill("目录", Modifier.weight(0.9f)) { onOpenLibraryTab(LibraryViewTab.FOLDERS) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                // Plan A 3-Column Personal Asset Row: Favorites · Offline · Recents
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    CollectionCard(
                        Modifier.weight(1f), Icons.Outlined.FavoriteBorder, "我喜欢", "$favoriteCount 首",
                        Color(0xFFFFDBE9), VinylColors.Rose, onOpenFavorites
                    )
                    CollectionCard(
                        Modifier.weight(1f), Icons.Outlined.SaveAlt, "离线存储", offlineStatus,
                        Color(0xFFD8EDFF), Color(0xFF89BCFF), onOpenOfflineCached
                    )
                    CollectionCard(
                        Modifier.weight(1f), Icons.Outlined.History, "最近播放", "$recentCount 首",
                        Color(0xFFFFE4B8), Color(0xFFFFA342), onOpenRecents
                    )
                }
            }

            item(key = "playlist_header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "我的歌单",
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = FontFamily.Serif,
                        color = VinylColors.Ink,
                        modifier = Modifier.weight(1f).semantics { heading() }
                    )
                    TextButton(onClick = onOpenImportDialog, contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("导入")
                    }
                    TextButton(onClick = { showCreateDialog = true }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("新建")
                    }
                }
            }

            if (uiState.playlists.isEmpty()) {
                item {
                    Text(
                        "还没有歌单。新建歌单，或导入 M3U、M3U8 和 JSON 文件。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VinylColors.SecondaryInk,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
            }
            items(uiState.playlists, key = { "playlist_${it.id}" }) { playlist ->
                val tracks = remember(playlist, uiState.trackByKey) { resolvePlaylistTracks(playlist) }
                PlaylistRow(
                    playlist = playlist,
                    tracks = tracks,
                    onOpen = { onOpenPlaylist(playlist) },
                    onRename = { renameId = playlist.id },
                    onDelete = { deleteId = playlist.id }
                )
            }
        }
    }

    if (showCreateDialog) {
        PlaylistNameDialog(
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
    uiState.playlists.firstOrNull { it.id == renameId }?.let { target ->
        PlaylistNameDialog(
            title = "重命名歌单",
            initialName = target.name,
            confirmLabel = "保存",
            onDismiss = { renameId = null },
            onConfirm = {
                onRenamePlaylist(target.id, it)
                renameId = null
            }
        )
    }
    uiState.playlists.firstOrNull { it.id == deleteId }?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text("删除歌单？") },
            text = { Text("将删除「${target.name}」，原始音乐文件会保留。") },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePlaylist(target.id)
                    deleteId = null
                }) {
                    Text("删除", color = VinylColors.ErrorCrimson)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteId = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun LibraryQuickPill(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.72f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = VinylColors.TileInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CollectionCard(
    modifier: Modifier,
    icon: ImageVector,
    title: String,
    value: String,
    start: Color,
    end: Color,
    onClick: () -> Unit
) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(start, end)))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, null, tint = VinylColors.TileInk, modifier = Modifier.size(19.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                color = VinylColors.TileInk.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                value,
                color = VinylColors.TileInk,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PlaylistRow(
    playlist: UserPlaylist,
    tracks: List<Track>,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember(playlist.id) { mutableStateOf(false) }
    val artwork = remember(tracks) {
        tracks.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(20.dp)).background(VinylColors.Tile)
            .clickable(role = Role.Button, onClick = onOpen)
            .heightIn(min = 66.dp)
            .padding(start = 11.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverArtwork(artwork, contentDescription = null, size = 44.dp, cornerRadius = 13.dp)
        Text(
            text = playlist.name,
            style = MaterialTheme.typography.bodyLarge,
            color = VinylColors.TileInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
        )
        Text(
            text = "${tracks.size} 首",
            style = MaterialTheme.typography.bodyMedium,
            color = VinylColors.TileSecondary
        )
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = "管理歌单「${playlist.name}」",
                    modifier = Modifier.size(19.dp),
                    tint = VinylColors.TileSecondary
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = VinylColors.ElevatedCard
            ) {
                DropdownMenuItem(
                    text = { Text("重命名") },
                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        onRename()
                    }
                )
                DropdownMenuItem(
                    text = { Text("删除", color = VinylColors.ErrorCrimson) },
                    leadingIcon = {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = VinylColors.ErrorCrimson)
                    },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun PlaylistNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by rememberSaveable(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                placeholder = { Text("输入歌单名称") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(text.trim()) }, enabled = text.isNotBlank()) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
