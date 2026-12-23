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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luxiaozhouljt.hifimusic.BuildConfig
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.core.model.UserPlaylist
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState

@Composable
fun MineScreen(
    uiState: MusicUiState,
    resolvePlaylistTracks: (UserPlaylist) -> List<Track>,
    onOpenLibrary: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenRecents: () -> Unit,
    onOpenOfflineCached: () -> Unit,
    onOpenPlaylist: (UserPlaylist) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onOpenImportDialog: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRemoteServers: () -> Unit,
    onOpenAbout: () -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var renamingPlaylist by remember { mutableStateOf<UserPlaylist?>(null) }

    val onlineCount = uiState.serverStatuses.values.count { it.ok }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(VinylColors.ObsidianBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Minimal Header
        item(key = "mine_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "我的",
                    style = MaterialTheme.typography.headlineMedium,
                    color = VinylColors.MistText,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "设置",
                        tint = VinylColors.MutedSlateText
                    )
                }
            }
        }

        // 2x2 Clean Tonal Bento Grid: 曲库 / 我喜欢的 / 最近播放 / 离线缓存
        item(key = "mine_bento_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MineBentoTile(
                        icon = Icons.Rounded.LibraryMusic,
                        iconTint = VinylColors.AmberGold,
                        title = "全部曲库",
                        count = "${uiState.allTracks.size} 首",
                        onClick = onOpenLibrary,
                        modifier = Modifier.weight(1f)
                    )
                    MineBentoTile(
                        icon = Icons.Rounded.Favorite,
                        iconTint = Color(0xFFE86475),
                        title = "我喜欢的",
                        count = "${uiState.favoriteTracks.size} 首",
                        onClick = onOpenFavorites,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MineBentoTile(
                        icon = Icons.Rounded.History,
                        iconTint = VinylColors.ChampagneGold,
                        title = "最近播放",
                        count = "${uiState.recentTracks.size} 首",
                        onClick = onOpenRecents,
                        modifier = Modifier.weight(1f)
                    )
                    MineBentoTile(
                        icon = Icons.Rounded.CloudDone,
                        iconTint = VinylColors.LosslessEmerald,
                        title = "离线缓存",
                        count = "${uiState.cachedTrackKeys.size} 首",
                        onClick = onOpenOfflineCached,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Playlists Section
        item(key = "mine_playlists_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "歌单",
                    style = MaterialTheme.typography.titleLarge,
                    color = VinylColors.MistText,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onOpenImportDialog, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Rounded.FileOpen,
                        contentDescription = "导入歌单",
                        tint = VinylColors.MutedSlateText,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = { showCreateDialog = true }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = "新建歌单",
                        tint = VinylColors.AmberGold,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        if (uiState.playlists.isEmpty()) {
            item(key = "mine_playlists_empty") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VinylColors.SlateCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { showCreateDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            tint = VinylColors.AmberGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "新建歌单或导入 M3U / JSON",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VinylColors.MutedSlateText
                        )
                    }
                }
            }
        } else {
            items(items = uiState.playlists, key = { "mine_pl_${it.id}" }) { pl ->
                val count = resolvePlaylistTracks(pl).size
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = VinylColors.SlateCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenPlaylist(pl) }
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(VinylColors.ElevatedCard),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = null,
                                tint = VinylColors.AmberGold,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pl.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = VinylColors.MistText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$count 首",
                                style = MaterialTheme.typography.labelMedium,
                                color = VinylColors.MutedSlateText
                            )
                        }
                        IconButton(onClick = { renamingPlaylist = pl }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = "重命名",
                                tint = VinylColors.DimText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { onDeletePlaylist(pl.id) }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "删除",
                                tint = VinylColors.DimText,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }

        // Clean Grouped Settings & About Entries
        item(key = "mine_settings_group") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = VinylColors.SlateCard,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    MineMenuRow(
                        icon = Icons.Rounded.Dns,
                        title = "远程曲库",
                        trailing = when {
                            onlineCount > 0 -> "$onlineCount 台在线"
                            uiState.remoteServers.isNotEmpty() -> "${uiState.remoteServers.size} 台已配置"
                            else -> "Navidrome · WebDAV"
                        },
                        onClick = onOpenRemoteServers
                    )
                    HorizontalDivider(color = VinylColors.SubtleDivider, modifier = Modifier.padding(horizontal = 16.dp))
                    MineMenuRow(
                        icon = Icons.Rounded.Settings,
                        title = "设置",
                        trailing = "音效 · 定时 · 缓存 · 扫描",
                        onClick = onOpenSettings
                    )
                    HorizontalDivider(color = VinylColors.SubtleDivider, modifier = Modifier.padding(horizontal = 16.dp))
                    MineMenuRow(
                        icon = Icons.Rounded.Info,
                        title = "关于与开源协议",
                        trailing = "v${BuildConfig.VERSION_NAME}",
                        onClick = onOpenAbout
                    )
                }
            }
        }

        item(key = "mine_bottom") { Spacer(modifier = Modifier.height(12.dp)) }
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
private fun MineBentoTile(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    count: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = VinylColors.SlateCard
    ) {
        Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 14.dp)) {
            Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = VinylColors.MistText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = count,
                style = MaterialTheme.typography.labelMedium,
                color = VinylColors.MutedSlateText
            )
        }
    }
}

@Composable
private fun MineMenuRow(
    icon: ImageVector,
    title: String,
    trailing: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = VinylColors.AmberGold, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = VinylColors.MistText,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = trailing,
            style = MaterialTheme.typography.labelMedium,
            color = VinylColors.DimText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = VinylColors.DimText,
            modifier = Modifier.size(18.dp)
        )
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
                    focusedBorderColor = VinylColors.AmberGold,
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
                    containerColor = VinylColors.AmberGold,
                    contentColor = VinylColors.ObsidianBg
                )
            ) {
                Text(confirmLabel, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = VinylColors.MutedSlateText)
            }
        }
    )
}
