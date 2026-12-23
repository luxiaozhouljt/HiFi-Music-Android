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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.ui.components.CoverArtwork
import com.luxiaozhouljt.hifimusic.ui.components.QualityBadgePill
import com.luxiaozhouljt.hifimusic.ui.components.TrackRowItem
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState

@Composable
fun HomeScreen(
    uiState: MusicUiState,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onEnqueueNext: (Track) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenAudioTools: () -> Unit,
    onGoScanLocal: () -> Unit,
    onOpenImportPlaylist: () -> Unit
) {
    val heroTrack = uiState.currentTrack ?: uiState.builtInTracks.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(VinylColors.ObsidianBg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "home_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "VinylHiFi",
                        style = MaterialTheme.typography.headlineMedium,
                        color = VinylColors.MistText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "纯净无损黑胶聆听空间",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VinylColors.MutedSlateText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onOpenAudioTools) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "均衡器与音效设置",
                        tint = if (uiState.equalizer.enabled || uiState.sleepTimer.isActive) {
                            VinylColors.AmberGold
                        } else {
                            VinylColors.MutedSlateText
                        }
                    )
                }
            }
        }

        if (heroTrack != null) {
            item(key = "home_hero_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = VinylColors.SlateCard,
                    border = BorderStroke(1.dp, VinylColors.AmberGold.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (uiState.currentTrack != null) {
                                onOpenNowPlaying()
                            } else {
                                onPlayTracks(uiState.builtInTracks, 0)
                            }
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        VinylColors.AmberContainer.copy(alpha = 0.55f),
                                        VinylColors.SlateCard
                                    )
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CoverArtwork(
                                artworkUri = heroTrack.artworkUri,
                                contentDescription = heroTrack.title,
                                size = 76.dp,
                                cornerRadius = 14.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (uiState.isPlaying) "正在播放" else "继续聆听",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = VinylColors.AmberGold
                                    )
                                    QualityBadgePill(quality = heroTrack.qualityInfo)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = heroTrack.title,
                                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp),
                                    color = VinylColors.MistText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = heroTrack.artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VinylColors.MutedSlateText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Surface(
                                shape = CircleShape,
                                color = VinylColors.AmberGold,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clickable {
                                        if (uiState.currentTrack != null) {
                                            onOpenNowPlaying()
                                        } else {
                                            onPlayTracks(uiState.builtInTracks, 0)
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "播放",
                                        tint = VinylColors.ObsidianBg,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "home_quick_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.FolderOpen,
                    title = "本地曲库",
                    subtitle = "${uiState.localTracks.size} 首已扫",
                    onClick = onGoScanLocal,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.PlaylistAdd,
                    title = "导入歌单",
                    subtitle = "M3U / JSON",
                    onClick = onOpenImportPlaylist,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.GraphicEq,
                    title = "音效工具",
                    subtitle = if (uiState.equalizer.enabled) "EQ 已开启" else "EQ / 定时",
                    onClick = onOpenAudioTools,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (uiState.favoriteTracks.isNotEmpty()) {
            item(key = "home_favorites_header") {
                Text(
                    text = "我的收藏",
                    style = MaterialTheme.typography.titleLarge,
                    color = VinylColors.MistText
                )
            }
            item(key = "home_favorites_row") {
                val favs = uiState.favoriteTracks
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(items = favs, key = { "fav_${it.stableKey}" }) { track ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = VinylColors.SlateCard,
                            border = BorderStroke(0.75.dp, VinylColors.HairlineBorder),
                            modifier = Modifier
                                .width(136.dp)
                                .clickable {
                                    val idx = favs.indexOfFirst { it.stableKey == track.stableKey }.coerceAtLeast(0)
                                    onPlayTracks(favs, idx)
                                }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                CoverArtwork(
                                    artworkUri = track.artworkUri,
                                    contentDescription = track.title,
                                    size = 116.dp,
                                    cornerRadius = 10.dp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.sp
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

        item(key = "home_builtin_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "臻选典藏曲库",
                        style = MaterialTheme.typography.titleLarge,
                        color = VinylColors.MistText
                    )
                    Text(
                        text = "公版古典母带与离线试音 · 内置双语同步歌词",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VinylColors.MutedSlateText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onPlayTracks(uiState.builtInTracks, 0) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VinylColors.AmberContainer,
                        contentColor = VinylColors.ChampagneGold
                    ),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("全部播放", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        itemsIndexed(
            items = uiState.builtInTracks,
            key = { _, track -> "home_${track.stableKey}" }
        ) { index, track ->
            TrackRowItem(
                track = track,
                isCurrentTrack = uiState.currentTrack?.stableKey == track.stableKey,
                isPlaying = uiState.isPlaying,
                isFavorite = track.stableKey in uiState.favoriteKeys,
                onClick = { onPlayTracks(uiState.builtInTracks, index) },
                onEnqueueNext = { onEnqueueNext(track) },
                onToggleFavorite = { onToggleFavorite(track) },
                onAddToPlaylist = { onAddToPlaylist(track) }
            )
        }

        item(key = "home_bottom_spacer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = VinylColors.SlateCard,
        border = BorderStroke(0.75.dp, VinylColors.HairlineBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = VinylColors.AmberGold,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, fontSize = 13.sp),
                color = VinylColors.MistText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = VinylColors.MutedSlateText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
