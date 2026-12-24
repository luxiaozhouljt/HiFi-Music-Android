package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxiaozhouljt.hifimusic.core.model.AlbumGroup
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.ui.components.ArtistCircleCard
import com.luxiaozhouljt.hifimusic.ui.components.CoverArtwork
import com.luxiaozhouljt.hifimusic.ui.components.KipAmbientBackdrop
import com.luxiaozhouljt.hifimusic.ui.components.KipCircularIconButton
import com.luxiaozhouljt.hifimusic.ui.components.TrackRowItem
import com.luxiaozhouljt.hifimusic.ui.components.VinylAlbumSleeveCard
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
    onOpenFavorites: () -> Unit,
    onOpenAllAlbums: () -> Unit,
    onOpenAllSongs: () -> Unit,
    onOpenAllArtists: () -> Unit,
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

    LaunchedEffect(searchActive) {
        if (searchActive) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        KipAmbientBackdrop(modifier = Modifier.fillMaxSize(), glowStrength = 0.44f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Exact KIP Home Header: Acid-Lime Brand Wordmark + 3 Outlined Circular Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 14.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "星弦",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 27.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.6).sp
                    ),
                    color = VinylColors.AcidLime,
                    modifier = Modifier.weight(1f)
                )

                if (showingSearch) {
                    Text(
                        text = "取消",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = VinylColors.AcidLime,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                searchActive = false
                                onQueryChange("")
                                focusManager.clearFocus()
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KipCircularIconButton(
                            icon = Icons.Rounded.FavoriteBorder,
                            contentDescription = "我喜欢的",
                            onClick = onOpenFavorites
                        )
                        KipCircularIconButton(
                            icon = Icons.Rounded.Search,
                            contentDescription = "搜索",
                            onClick = { searchActive = true }
                        )
                        KipCircularIconButton(
                            icon = Icons.Rounded.Shuffle,
                            contentDescription = "随机漫游",
                            onClick = onShuffleRadio
                        )
                    }
                }
            }

            // Inline Search Mode (opened cleanly via the circular search button)
            if (showingSearch) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = VinylColors.SlateCard,
                    border = BorderStroke(1.dp, VinylColors.AcidLime.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .height(46.dp)
                        .clickable { runCatching { searchFocusRequester.requestFocus() } }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "搜索",
                            tint = VinylColors.AcidLime,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (uiState.searchQuery.isEmpty()) {
                                Text(
                                    text = "搜索歌曲、歌手、专辑或格式",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VinylColors.DimText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = uiState.searchQuery,
                                onValueChange = { onQueryChange(it) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = VinylColors.MistText),
                                cursorBrush = SolidColor(VinylColors.AcidLime),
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

                if (uiState.isSearching) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .height(1.5.dp),
                        color = VinylColors.AcidLime,
                        trackColor = Color.Transparent
                    )
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(SearchQuickTags, key = { "sq_$it" }) { tag ->
                        val selected = uiState.searchQuery.equals(tag, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) Color.White else VinylColors.SlateCard,
                            border = if (selected) null else BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { onQueryChange(if (selected) "" else tag) }
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) VinylColors.OnAcidLime else VinylColors.MutedSlateText,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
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
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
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

            // Empty Discover State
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
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(VinylColors.SlateCard)
                                .border(1.dp, VinylColors.HairlineBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Album,
                                contentDescription = null,
                                tint = VinylColors.AcidLime,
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
                                    containerColor = VinylColors.AcidLime,
                                    contentColor = VinylColors.OnAcidLime
                                ),
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 0.dp),
                                modifier = Modifier.height(44.dp)
                            ) {
                                Text("扫描本地", fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = onGoRemoteServers,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VinylColors.ElevatedCard,
                                    contentColor = VinylColors.MistText
                                ),
                                shape = RoundedCornerShape(999.dp),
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

            // Populated Exact KIP Discover Feed
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(26.dp)
            ) {
                // Section 1: Featured Albums (exact KIP "Featured Sets" horizontal peeking carousel)
                if (uiState.albums.isNotEmpty()) {
                    item(key = "kip_featured_sets") {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            KipSectionHeader(
                                title = "精选专辑",
                                actionLabel = "更多",
                                onAction = onOpenAllAlbums
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(
                                    items = uiState.albums.take(12),
                                    key = { "feat_alb_${it.key}" }
                                ) { album ->
                                    KipFeaturedAlbumCard(
                                        album = album,
                                        onClick = { onOpenAlbum(album) },
                                        onQuickPlay = { onPlayTracks(album.tracks, 0) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Section 2: Recent or Newest Tracks (exact KIP "Newest Tracks" horizontal square carousel)
                val shelfTracks = if (uiState.recentTracks.isNotEmpty()) uiState.recentTracks else uiState.allTracks.take(15)
                val shelfTitle = if (uiState.recentTracks.isNotEmpty()) "最近聆听" else "曲库单曲"
                if (shelfTracks.isNotEmpty()) {
                    item(key = "kip_newest_tracks") {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            KipSectionHeader(
                                title = shelfTitle,
                                actionLabel = "更多",
                                onAction = onOpenAllSongs
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                itemsIndexed(
                                    items = shelfTracks,
                                    key = { idx, t -> "kip_trk_${t.stableKey}_$idx" }
                                ) { idx, track ->
                                    KipSquareTrackCard(
                                        track = track,
                                        onClick = { onPlayTracks(shelfTracks, idx) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Section 3: Explore Artists (exact KIP square portrait cards)
                if (uiState.artists.isNotEmpty()) {
                    item(key = "kip_artists_row") {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            KipSectionHeader(
                                title = "常听歌手",
                                actionLabel = "更多",
                                onAction = onOpenAllArtists
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(
                                    items = uiState.artists.take(10),
                                    key = { "kip_art_${it.key}" }
                                ) { artist ->
                                    Box(modifier = Modifier.width(126.dp)) {
                                        ArtistCircleCard(
                                            artist = artist,
                                            onClick = { onPlayTracks(artist.tracks, 0) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Section 4: 2-Column Editorial Album Wall
                if (uiState.albums.size > 4) {
                    item(key = "kip_wall_hdr") {
                        KipSectionHeader(
                            title = "探索更多",
                            actionLabel = "全部",
                            onAction = onOpenAllAlbums
                        )
                    }

                    val wallPairs = uiState.albums.drop(4).take(16).chunked(2)
                    items(items = wallPairs, key = { pair -> "kwall_${pair.first().key}" }) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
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
        }
    }
}

@Composable
private fun KipSectionHeader(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
            color = VinylColors.MistText,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = actionLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = VinylColors.MutedSlateText,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onAction)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun KipFeaturedAlbumCard(
    album: AlbumGroup,
    onClick: () -> Unit,
    onQuickPlay: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(196.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(196.dp)
                .shadow(14.dp, RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp))
                .border(0.8.dp, VinylColors.HairlineBorder, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            CoverArtwork(
                artworkUri = album.artworkUri,
                contentDescription = album.name,
                size = 196.dp,
                cornerRadius = 18.dp
            )
            // Signature KIP centered solid WHITE circular Play button
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .shadow(10.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.95f))
                    .clickable(onClick = onQuickPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "播放专辑",
                    tint = VinylColors.ObsidianBg,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = album.artist,
            style = MaterialTheme.typography.labelMedium,
            color = VinylColors.MutedSlateText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            color = VinylColors.MistText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun KipSquareTrackCard(
    track: Track,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(156.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(156.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(0.8.dp, VinylColors.HairlineBorder, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            CoverArtwork(
                artworkUri = track.artworkUri,
                contentDescription = track.title,
                size = 156.dp,
                cornerRadius = 16.dp
            )
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.94f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "播放",
                    tint = VinylColors.ObsidianBg,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = track.artist,
            style = MaterialTheme.typography.labelMedium,
            color = VinylColors.MutedSlateText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = track.title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = VinylColors.MistText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
