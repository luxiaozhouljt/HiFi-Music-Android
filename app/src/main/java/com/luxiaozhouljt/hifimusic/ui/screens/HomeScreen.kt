package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxiaozhouljt.hifimusic.core.model.AlbumGroup
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.ui.components.CoverArtwork
import com.luxiaozhouljt.hifimusic.ui.components.QualityBadgePill
import com.luxiaozhouljt.hifimusic.ui.components.TrackRowItem
import com.luxiaozhouljt.hifimusic.ui.components.VinylAlbumSleeveCard
import com.luxiaozhouljt.hifimusic.ui.components.rememberCoverAmbientColor
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState

private val SearchQuickTags = listOf("Hi-Res", "FLAC", "WAV", "320kbps", "MP3", "Navidrome", "WebDAV")

@Composable
fun HomeScreen(
    uiState: MusicUiState,
    onQueryChange: (String) -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onEnqueueNext: (Track) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onCacheTracksOffline: (String, List<Track>) -> Unit,
    onShuffleRadio: () -> Unit,
    onOpenAlbum: (AlbumGroup) -> Unit,
    onOpenNowPlaying: () -> Unit,
    onGoScanLocal: () -> Unit,
    onGoRemoteServers: () -> Unit
) {
    var searchActive by rememberSaveable { mutableStateOf(false) }
    val showingSearch = searchActive || uiState.searchQuery.isNotBlank()
    val searchFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    BackHandler(enabled = showingSearch) {
        searchActive = false
        onQueryChange("")
        focusManager.clearFocus()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VinylColors.ObsidianBg)
            .statusBarsPadding()
    ) {
        // Clean Top Bar + Embedded Search Capsule
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 14.dp, bottom = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "星弦",
                    style = MaterialTheme.typography.headlineMedium,
                    color = VinylColors.MistText,
                    modifier = Modifier.weight(1f)
                )
                if (showingSearch) {
                    Text(
                        text = "取消",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VinylColors.AmberGold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                searchActive = false
                                onQueryChange("")
                                focusManager.clearFocus()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Sleek Midnight Echo Glass Search Capsule
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = VinylColors.SlateCard,
                border = BorderStroke(0.8.dp, if (showingSearch) VinylColors.AmberGold.copy(alpha = 0.6f) else VinylColors.HairlineBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clickable {
                        searchActive = true
                        runCatching { searchFocusRequester.requestFocus() }
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "搜索",
                        tint = if (showingSearch) VinylColors.AmberGold else VinylColors.DimText,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (uiState.searchQuery.isEmpty()) {
                            Text(
                                text = "搜索歌曲、歌手或专辑",
                                style = MaterialTheme.typography.bodyMedium,
                                color = VinylColors.DimText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = uiState.searchQuery,
                            onValueChange = {
                                searchActive = true
                                onQueryChange(it)
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = VinylColors.MistText),
                            cursorBrush = SolidColor(VinylColors.AmberGold),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocusRequester)
                        )
                    }
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "清除",
                                tint = VinylColors.MutedSlateText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        if (showingSearch) {
            // Inline Search Mode inside Discover
            if (uiState.isSearching) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.5.dp),
                    color = VinylColors.AmberGold,
                    trackColor = Color.Transparent
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(SearchQuickTags, key = { "sq_$it" }) { tag ->
                    val selected = uiState.searchQuery.equals(tag, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onQueryChange(if (selected) "" else tag) },
                        label = { Text(tag, style = MaterialTheme.typography.labelMedium) },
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

            val results = uiState.searchResults
            if (results.isEmpty() && !uiState.isSearching) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (uiState.allTracks.isEmpty()) "暂无曲目" else "未找到匹配曲目",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VinylColors.DimText
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    itemsIndexed(
                        items = results,
                        key = { idx, track -> "dsearch_${track.stableKey}_$idx" }
                    ) { idx, track ->
                        TrackRowItem(
                            track = track,
                            isCurrentTrack = uiState.currentTrack?.stableKey == track.stableKey,
                            isPlaying = uiState.isPlaying,
                            isFavorite = track.stableKey in uiState.favoriteKeys,
                            isCachedOffline = track.stableKey in uiState.cachedTrackKeys,
                            onClick = { onPlayTracks(results, idx) },
                            onEnqueueNext = { onEnqueueNext(track) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            onCacheOffline = { onCacheTracksOffline(track.title, listOf(track)) }
                        )
                    }
                }
            }
            return
        }

        // Empty Discover State — poised, minimalist, zero verbose text
        if (uiState.allTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(VinylColors.SlateCard),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Album,
                            contentDescription = null,
                            tint = VinylColors.AmberGold.copy(alpha = 0.78f),
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "暂无曲目",
                        style = MaterialTheme.typography.titleLarge,
                        color = VinylColors.MistText
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onGoScanLocal,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VinylColors.AmberGold,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(22.dp),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 0.dp),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Text("扫描本地", fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = onGoRemoteServers,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VinylColors.ElevatedCard,
                                contentColor = VinylColors.MistText
                            ),
                            shape = RoundedCornerShape(22.dp),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 0.dp),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Text("远程曲库", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            return
        }

        // Populated Discover Feed
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Subtle Cover-Tinted Hero Continue Card
            item(key = "discover_hero") {
                val heroTrack = uiState.currentTrack ?: uiState.recentTracks.firstOrNull() ?: uiState.allTracks.first()
                val ambient = rememberCoverAmbientColor(heroTrack.artworkUri)
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = VinylColors.SlateCard,
                    border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable {
                            if (uiState.currentTrack != null) onOpenNowPlaying()
                            else onPlayTracks(uiState.allTracks, 0)
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        ambient.copy(alpha = 0.34f),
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
                                size = 72.dp,
                                cornerRadius = 13.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (uiState.isPlaying) "正在播放" else "继续聆听",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = VinylColors.AmberGold
                                    )
                                    QualityBadgePill(quality = heroTrack.qualityInfo)
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = heroTrack.title,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = VinylColors.MistText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = heroTrack.artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VinylColors.MutedSlateText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(
                                onClick = onShuffleRadio,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.07f))
                            ) {
                                Icon(
                                    Icons.Rounded.Shuffle,
                                    contentDescription = "随机漫游",
                                    tint = VinylColors.MistText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(VinylColors.PlayOrbGradient)
                                    .clickable {
                                        if (uiState.currentTrack != null) onOpenNowPlaying()
                                        else onPlayTracks(uiState.allTracks, 0)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    contentDescription = "播放",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Recent Horizontal Shelf
            if (uiState.recentTracks.isNotEmpty()) {
                item(key = "discover_recent_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("最近播放", style = MaterialTheme.typography.titleLarge, color = VinylColors.MistText)
                        val recents = uiState.recentTracks
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            items(items = recents, key = { "rec_${it.stableKey}" }) { track ->
                                Column(
                                    modifier = Modifier
                                        .width(122.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            val idx = recents.indexOfFirst { it.stableKey == track.stableKey }.coerceAtLeast(0)
                                            onPlayTracks(recents, idx)
                                        }
                                ) {
                                    CoverArtwork(
                                        artworkUri = track.artworkUri,
                                        contentDescription = track.title,
                                        size = 122.dp,
                                        cornerRadius = 12.dp
                                    )
                                    Spacer(modifier = Modifier.height(7.dp))
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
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

            // 2-Column Editorial Vinyl Album Wall
            if (uiState.albums.isNotEmpty()) {
                item(key = "discover_albums_hdr") {
                    Text("专辑", style = MaterialTheme.typography.titleLarge, color = VinylColors.MistText)
                }

                val albumPairs = uiState.albums.chunked(2)
                items(items = albumPairs, key = { pair -> "dalb_${pair.first().key}" }) { pair ->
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

            item(key = "discover_bottom") { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}
