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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.History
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxiaozhouljt.hifimusic.core.model.AlbumGroup
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.core.model.UserPlaylist
import com.luxiaozhouljt.hifimusic.ui.components.CoverArtwork
import com.luxiaozhouljt.hifimusic.ui.components.rememberCoverAmbientColor
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState
import java.util.Locale

@Composable
fun MineScreen(
    uiState: MusicUiState,
    resolvePlaylistTracks: (UserPlaylist) -> List<Track>,
    onOpenLibrary: () -> Unit,
    onOpenLibraryAlbums: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenRecents: () -> Unit,
    onOpenOfflineCached: () -> Unit,
    onOpenAlbum: (AlbumGroup) -> Unit,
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

    val collageCovers = remember(uiState.albums, uiState.allTracks) {
        val fromAlbums = uiState.albums.mapNotNull { it.artworkUri }.distinct()
        if (fromAlbums.size >= 4) fromAlbums.take(4)
        else (fromAlbums + uiState.allTracks.mapNotNull { it.artworkUri }).distinct().take(4)
    }
    val heroArtUri = uiState.currentTrack?.artworkUri
        ?: uiState.recentTracks.firstOrNull()?.artworkUri
        ?: collageCovers.firstOrNull()
    val heroAmbient = rememberCoverAmbientColor(heroArtUri)

    val latestFavArt = uiState.favoriteTracks.firstOrNull()?.artworkUri
    val latestRecentArt = uiState.recentTracks.firstOrNull()?.artworkUri

    val sourceBreakdown = remember(uiState.localTracks.size, uiState.remoteTracks.size) {
        buildList {
            if (uiState.localTracks.isNotEmpty()) add("本地 ${uiState.localTracks.size}")
            if (uiState.remoteTracks.isNotEmpty()) add("远程 ${uiState.remoteTracks.size}")
        }.joinToString(" · ")
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(VinylColors.ObsidianBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Header
        item(key = "mine_header") {
            Text(
                text = "我的",
                style = MaterialTheme.typography.headlineMedium,
                color = VinylColors.MistText
            )
        }

        // 1. Lush Cover-Collage Library Hero Card
        item(key = "mine_library_hero") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = VinylColors.SlateCard,
                border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onOpenLibrary)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    VinylColors.AmberGold.copy(alpha = 0.24f),
                                    heroAmbient.copy(alpha = 0.16f),
                                    VinylColors.SlateCard
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AlbumCollageThumb(covers = collageCovers)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "全部曲库",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = VinylColors.MistText,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = VinylColors.MutedSlateText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                LibraryStatCounter("${uiState.allTracks.size}", "歌曲")
                                LibraryStatCounter("${uiState.albums.size}", "专辑")
                                LibraryStatCounter("${uiState.artists.size}", "歌手")
                            }

                            if (sourceBreakdown.isNotEmpty()) {
                                Text(
                                    text = sourceBreakdown,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VinylColors.ChampagneGold.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Asymmetric 1 + 2 Visual Bento Section (Favorites Hero + Recents & Offline Cache)
        item(key = "mine_asymmetric_bento") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Left Tall Visual Card: 我喜欢的
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = VinylColors.SlateCard,
                    border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onOpenFavorites)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF2E1842),
                                        Color(0xFF1B1533),
                                        VinylColors.SlateCard
                                    )
                                )
                            )
                            .padding(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                if (!latestFavArt.isNullOrBlank()) {
                                    CoverArtwork(
                                        artworkUri = latestFavArt,
                                        contentDescription = "我喜欢的",
                                        size = 50.dp,
                                        cornerRadius = 12.dp
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0x33E86475)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Favorite,
                                            contentDescription = null,
                                            tint = Color(0xFFFF7A8A),
                                            modifier = Modifier.size(23.dp)
                                        )
                                    }
                                }

                                if (uiState.favoriteTracks.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(VinylColors.PlayOrbGradient)
                                            .clickable { onPlayTracks(uiState.favoriteTracks, 0) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "播放我喜欢的",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            Column {
                                Text(
                                    text = "我喜欢的",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = VinylColors.MistText
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${uiState.favoriteTracks.size} 首",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFD8A0AA)
                                )
                            }
                        }
                    }
                }

                // Right Stacked Cards: 最近播放 & 离线缓存
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Top Right: 最近播放
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = VinylColors.SlateCard,
                        border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onOpenRecents)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color(0xFF1A1E3B), VinylColors.SlateCard)
                                    )
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!latestRecentArt.isNullOrBlank()) {
                                CoverArtwork(
                                    artworkUri = latestRecentArt,
                                    contentDescription = "最近播放",
                                    size = 44.dp,
                                    cornerRadius = 10.dp
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(VinylColors.AmberContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = VinylColors.ChampagneGold,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "最近播放",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = VinylColors.MistText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${uiState.recentTracks.size} 首",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VinylColors.MutedSlateText
                                )
                            }
                        }
                    }

                    // Bottom Right: 离线缓存
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = VinylColors.SlateCard,
                        border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onOpenOfflineCached)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color(0xFF102432), VinylColors.SlateCard)
                                    )
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(VinylColors.LosslessEmerald.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = null,
                                    tint = VinylColors.LosslessEmerald,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "离线缓存",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = VinylColors.MistText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (uiState.cacheStats.audioCacheBytes > 0L) {
                                        "${uiState.cachedTrackKeys.size} 首 · ${formatCacheMb(uiState.cacheStats.audioCacheBytes)}"
                                    } else {
                                        "${uiState.cachedTrackKeys.size} 首"
                                    },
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

        // 3. Horizontal Album Art Shelf (gives lush visual presence right on Mine)
        if (uiState.albums.isNotEmpty()) {
            item(key = "mine_albums_shelf") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "我的专辑",
                            style = MaterialTheme.typography.titleLarge,
                            color = VinylColors.MistText,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "全部",
                            style = MaterialTheme.typography.labelMedium,
                            color = VinylColors.AmberGold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenLibraryAlbums)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(
                            items = uiState.albums.take(10),
                            key = { "mine_alb_${it.key}" }
                        ) { album ->
                            Column(
                                modifier = Modifier
                                    .width(106.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenAlbum(album) }
                            ) {
                                CoverArtwork(
                                    artworkUri = album.artworkUri,
                                    contentDescription = album.name,
                                    size = 106.dp,
                                    cornerRadius = 12.dp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = album.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = VinylColors.MistText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = album.artist,
                                    style = MaterialTheme.typography.labelSmall,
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

        // 4. Playlists Section (header pills only appear once playlists exist; empty state uses the two cards below)
        item(key = "mine_playlists_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (uiState.playlists.isEmpty()) "歌单" else "歌单 · ${uiState.playlists.size}",
                    style = MaterialTheme.typography.titleLarge,
                    color = VinylColors.MistText,
                    modifier = Modifier.weight(1f)
                )
                if (uiState.playlists.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = VinylColors.SlateCard,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onOpenImportDialog)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = VinylColors.MutedSlateText, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("导入", style = MaterialTheme.typography.labelMedium, color = VinylColors.MutedSlateText)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = VinylColors.AmberContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showCreateDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = VinylColors.AmberGold, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("新建", style = MaterialTheme.typography.labelMedium, color = VinylColors.ChampagneGold)
                        }
                    }
                }
            }
        }

        if (uiState.playlists.isEmpty()) {
            item(key = "mine_playlists_empty") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = VinylColors.SlateCard,
                        border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showCreateDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(VinylColors.AmberContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = VinylColors.AmberGold, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("新建歌单", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = VinylColors.MistText)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = VinylColors.SlateCard,
                        border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onOpenImportDialog)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.06f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = VinylColors.MutedSlateText, modifier = Modifier.size(17.dp))
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("导入歌单", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = VinylColors.MistText)
                        }
                    }
                }
            }
        } else {
            items(items = uiState.playlists, key = { "mine_pl_${it.id}" }) { pl ->
                val tracks = resolvePlaylistTracks(pl)
                val coverUri = tracks.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri
                var menuOpen by remember(pl.id) { mutableStateOf(false) }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VinylColors.SlateCard,
                    border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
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
                                size = 50.dp,
                                cornerRadius = 11.dp
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(11.dp))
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
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pl.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = VinylColors.MistText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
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
                                    tint = VinylColors.AmberGold,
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

        // 5. Single Clean Settings Card
        item(key = "mine_settings_entry") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = VinylColors.SlateCard,
                border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenSettings)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(VinylColors.AmberContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = VinylColors.AmberGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "设置",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = VinylColors.MistText,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = VinylColors.DimText,
                        modifier = Modifier.size(19.dp)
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
private fun AlbumCollageThumb(covers: List<String>) {
    val boxSize = 84.dp
    when {
        covers.size >= 4 -> {
            Column(
                modifier = Modifier
                    .size(boxSize)
                    .clip(RoundedCornerShape(14.dp)),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    CoverArtwork(covers[0], null, size = 41.dp, cornerRadius = 0.dp, modifier = Modifier.weight(1f))
                    CoverArtwork(covers[1], null, size = 41.dp, cornerRadius = 0.dp, modifier = Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    CoverArtwork(covers[2], null, size = 41.dp, cornerRadius = 0.dp, modifier = Modifier.weight(1f))
                    CoverArtwork(covers[3], null, size = 41.dp, cornerRadius = 0.dp, modifier = Modifier.weight(1f))
                }
            }
        }

        covers.isNotEmpty() -> {
            CoverArtwork(
                artworkUri = covers.first(),
                contentDescription = "曲库封面",
                size = boxSize,
                cornerRadius = 14.dp
            )
        }

        else -> {
            Box(
                modifier = Modifier
                    .size(boxSize)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF231F48), Color(0xFF14182C))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Album,
                    contentDescription = null,
                    tint = VinylColors.ChampagneGold.copy(alpha = 0.78f),
                    modifier = Modifier.size(38.dp)
                )
            }
        }
    }
}

@Composable
private fun LibraryStatCounter(value: String, label: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            ),
            color = VinylColors.MistText
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = VinylColors.MutedSlateText
        )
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
                    contentColor = Color.White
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
