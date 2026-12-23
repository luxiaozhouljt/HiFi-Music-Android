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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxiaozhouljt.hifimusic.core.model.AlbumGroup
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.ui.components.CoverArtwork
import com.luxiaozhouljt.hifimusic.ui.components.QualityBadgePill
import com.luxiaozhouljt.hifimusic.ui.components.VinylAlbumSleeveCard
import com.luxiaozhouljt.hifimusic.ui.components.rememberCoverAmbientColor
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState

@Composable
fun HomeScreen(
    uiState: MusicUiState,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onShuffleRadio: () -> Unit,
    onOpenAlbum: (AlbumGroup) -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenAudioTools: () -> Unit,
    onGoScanLocal: () -> Unit,
    onGoRemoteServers: () -> Unit,
    onOpenImportPlaylist: () -> Unit
) {
    val onlineServerCount = uiState.serverStatuses.values.count { it.ok }
    val firstOnlineStatus = uiState.serverStatuses.values.firstOrNull { it.ok }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(VinylColors.ObsidianBg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Luxury Header with live PC server status indicator
        item(key = "home_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "VinylHiFi",
                        style = MaterialTheme.typography.headlineMedium,
                        color = VinylColors.MistText
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = VinylColors.SlateCard,
                        border = BorderStroke(
                            0.75.dp,
                            if (onlineServerCount > 0) VinylColors.OnlineGreen.copy(alpha = 0.45f) else VinylColors.HairlineBorder
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onGoRemoteServers)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (onlineServerCount > 0) VinylColors.OnlineGreen else VinylColors.AmberGold
                                    )
                            )
                            Text(
                                text = when {
                                    firstOnlineStatus != null -> "电脑曲库 ${firstOnlineStatus.summary}"
                                    uiState.remoteServers.isNotEmpty() -> "已配置 ${uiState.remoteServers.size} 台远程曲库"
                                    else -> "连接电脑 Navidrome / WebDAV"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = VinylColors.MutedSlateText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                IconButton(onClick = onOpenAudioTools) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "声学引擎与均衡器",
                        tint = if (uiState.equalizer.enabled || uiState.sleepTimer.isActive) {
                            VinylColors.AmberGold
                        } else {
                            VinylColors.MutedSlateText
                        }
                    )
                }
            }
        }

        // Clean luxury onboarding when user has no local or remote tracks yet
        if (uiState.allTracks.isEmpty()) {
            item(key = "home_empty_onboarding") {
                EmptyVinylOnboarding(
                    onGoRemoteServers = onGoRemoteServers,
                    onGoScanLocal = onGoScanLocal,
                    onOpenImportPlaylist = onOpenImportPlaylist
                )
            }
            return@LazyColumn
        }

        // Blurred-Glow Hero Console Card
        item(key = "home_hero_console") {
            val heroTrack = uiState.currentTrack ?: uiState.recentTracks.firstOrNull() ?: uiState.allTracks.first()
            val ambient = rememberCoverAmbientColor(heroTrack.artworkUri)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = VinylColors.GlassCard,
                border = BorderStroke(1.dp, ambient.copy(alpha = 0.50f)),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable {
                        if (uiState.currentTrack != null) {
                            onOpenNowPlaying()
                        } else {
                            onPlayTracks(uiState.allTracks, 0)
                        }
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    ambient.copy(alpha = 0.36f),
                                    VinylColors.SlateCard.copy(alpha = 0.94f)
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CoverArtwork(
                                artworkUri = heroTrack.artworkUri,
                                contentDescription = heroTrack.title,
                                size = 78.dp,
                                cornerRadius = 15.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Text(
                                        text = if (uiState.isPlaying) "正在旋转" else "继续聆听",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = VinylColors.ChampagneGold
                                    )
                                    QualityBadgePill(quality = heroTrack.qualityInfo)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = heroTrack.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = VinylColors.MistText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${heroTrack.artist} · ${heroTrack.album}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VinylColors.MutedSlateText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (uiState.currentTrack != null) {
                                        onOpenNowPlaying()
                                    } else {
                                        onPlayTracks(uiState.allTracks, 0)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VinylColors.AmberGold,
                                    contentColor = VinylColors.ObsidianBg
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    if (uiState.isPlaying) "进入黑胶唱机" else "继续播放",
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = VinylColors.ElevatedCard.copy(alpha = 0.88f),
                                border = BorderStroke(0.8.dp, VinylColors.GlassBorderBrush),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onShuffleRadio)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.Shuffle,
                                        contentDescription = null,
                                        tint = VinylColors.ChampagneGold,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("漫游", style = MaterialTheme.typography.labelMedium, color = VinylColors.MistText)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recently Played Cover Strip
        if (uiState.recentTracks.isNotEmpty()) {
            item(key = "home_recent_header") {
                Text("最近播放", style = MaterialTheme.typography.titleLarge, color = VinylColors.MistText)
            }
            item(key = "home_recent_row") {
                val recents = uiState.recentTracks
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(items = recents, key = { "recent_${it.stableKey}" }) { track ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = VinylColors.GlassCard,
                            border = BorderStroke(0.75.dp, VinylColors.GlassBorderBrush),
                            modifier = Modifier
                                .width(136.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    val idx = recents.indexOfFirst { it.stableKey == track.stableKey }.coerceAtLeast(0)
                                    onPlayTracks(recents, idx)
                                }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                CoverArtwork(
                                    artworkUri = track.artworkUri,
                                    contentDescription = track.title,
                                    size = 116.dp,
                                    cornerRadius = 11.dp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = VinylColors.MistText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VinylColors.MutedSlateText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2-Column Luxury Vinyl Sleeve Album Wall
        if (uiState.albums.isNotEmpty()) {
            item(key = "home_album_wall_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("黑胶专辑墙", style = MaterialTheme.typography.titleLarge, color = VinylColors.MistText)
                        Text(
                            text = "共 ${uiState.albums.size} 张专辑 · ${uiState.allTracks.size} 首曲目",
                            style = MaterialTheme.typography.labelMedium,
                            color = VinylColors.MutedSlateText
                        )
                    }
                }
            }

            val albumPairs = uiState.albums.take(12).chunked(2)
            items(items = albumPairs, key = { pair -> "alb_row_${pair.first().key}" }) { pair ->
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

        item(key = "home_bottom_space") {
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun EmptyVinylOnboarding(
    onGoRemoteServers: () -> Unit,
    onGoScanLocal: () -> Unit,
    onOpenImportPlaylist: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = VinylColors.GlassCard,
            border = BorderStroke(1.dp, VinylColors.AmberGold.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                VinylColors.AmberContainer.copy(alpha = 0.55f),
                                VinylColors.SlateCard
                            )
                        )
                    )
                    .padding(22.dp)
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(VinylColors.AmberGold.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Album,
                            contentDescription = null,
                            tint = VinylColors.AmberGold,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "构建你的私人无损黑胶馆",
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp),
                        color = VinylColors.MistText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "纯净无广告，不预置无效演示外链。立即接入你电脑上的 Navidrome / WebDAV 音乐库，或扫描本机无损曲目。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VinylColors.MutedSlateText
                    )
                }
            }
        }

        OnboardingActionCard(
            icon = Icons.Rounded.Dns,
            title = "连接电脑远程音乐库（推荐）",
            subtitle = "原生支持 Navidrome / OpenSubsonic 与 WebDAV，搭配 Tailscale 出门随时畅听家里电脑的无损音乐并一键离线缓存。",
            highlighted = true,
            onClick = onGoRemoteServers
        )
        OnboardingActionCard(
            icon = Icons.Rounded.FolderOpen,
            title = "扫描手机本地音乐",
            subtitle = "通过系统 MediaStore 扫描本机 FLAC / WAV / MP3 / M4A，自动读取内嵌封面、按时长与目录过滤。",
            highlighted = false,
            onClick = onGoScanLocal
        )
        OnboardingActionCard(
            icon = Icons.Rounded.PlaylistAdd,
            title = "导入 M3U / JSON 外部歌单",
            subtitle = "支持从手机文件或粘贴文本一键导入自定义流媒体歌单，持久落盘立即生效。",
            highlighted = false,
            onClick = onOpenImportPlaylist
        )
    }
}

@Composable
private fun OnboardingActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (highlighted) VinylColors.AmberContainer.copy(alpha = 0.55f) else VinylColors.SlateCard,
        border = BorderStroke(
            width = if (highlighted) 1.dp else 0.8.dp,
            color = if (highlighted) VinylColors.AmberGold.copy(alpha = 0.60f) else VinylColors.HairlineBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (highlighted) VinylColors.AmberGold else VinylColors.ElevatedCard),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlighted) VinylColors.ObsidianBg else VinylColors.AmberGold,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (highlighted) VinylColors.ChampagneGold else VinylColors.MistText
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = VinylColors.MutedSlateText
                )
            }
        }
    }
}
