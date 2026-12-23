package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luxiaozhouljt.hifimusic.core.model.AlbumGroup
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.ui.components.CoverArtwork
import com.luxiaozhouljt.hifimusic.ui.components.FluidCoverBackdrop
import com.luxiaozhouljt.hifimusic.ui.components.TrackRowItem
import com.luxiaozhouljt.hifimusic.ui.components.rememberCoverAmbientColor
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState

@Composable
fun AlbumDetailScreen(
    album: AlbumGroup,
    uiState: MusicUiState,
    onBack: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onEnqueueNext: (Track) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onCacheTracksOffline: (String, List<Track>) -> Unit
) {
    val ambient = rememberCoverAmbientColor(album.artworkUri)
    val hasRemoteTracks = album.tracks.any { it.isRemoteStream }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        FluidCoverBackdrop(
            artworkUri = album.artworkUri,
            ambientColor = ambient,
            modifier = Modifier.fillMaxSize()
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item(key = "album_top_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                            tint = VinylColors.MistText
                        )
                    }
                    Text(
                        text = "专辑详情",
                        style = MaterialTheme.typography.titleMedium,
                        color = VinylColors.MutedSlateText
                    )
                }
            }

            item(key = "album_hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CoverArtwork(
                        artworkUri = album.artworkUri,
                        contentDescription = album.name,
                        size = 208.dp,
                        cornerRadius = 20.dp,
                        modifier = Modifier.shadow(20.dp, RoundedCornerShape(20.dp))
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = album.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = VinylColors.MistText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append(album.artist)
                            if (album.year > 0) append(" · ${album.year}")
                            append(" · ${album.tracks.size} 首 · ${album.sourceLabel}")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = VinylColors.MutedSlateText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onPlayTracks(album.tracks, 0) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VinylColors.AmberGold,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("播放全部", fontWeight = FontWeight.Bold)
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.10f),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    val shuffled = album.tracks.shuffled()
                                    onPlayTracks(shuffled, 0)
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = VinylColors.MistText, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("随机播放", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = VinylColors.MistText)
                            }
                        }
                    }

                    if (hasRemoteTracks) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = VinylColors.LosslessEmerald.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = !uiState.preCacheProgress.active) {
                                    onCacheTracksOffline(album.name, album.tracks)
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Rounded.CloudDownload,
                                    contentDescription = null,
                                    tint = VinylColors.LosslessEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("离线缓存", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = VinylColors.LosslessEmerald)
                            }
                        }
                    }
                }
            }

            item(key = "album_tracks_divider") {
                Spacer(modifier = Modifier.height(8.dp))
            }

            itemsIndexed(
                items = album.tracks,
                key = { idx, track -> "albdet_${album.key}_${track.stableKey}_$idx" }
            ) { idx, track ->
                Box(modifier = Modifier.padding(horizontal = 10.dp)) {
                    TrackRowItem(
                        track = track,
                        isCurrentTrack = uiState.currentTrack?.stableKey == track.stableKey,
                        isPlaying = uiState.isPlaying,
                        isFavorite = track.stableKey in uiState.favoriteKeys,
                        isCachedOffline = track.stableKey in uiState.cachedTrackKeys,
                        onClick = { onPlayTracks(album.tracks, idx) },
                        onEnqueueNext = { onEnqueueNext(track) },
                        onToggleFavorite = { onToggleFavorite(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onCacheOffline = { onCacheTracksOffline(track.title, listOf(track)) }
                    )
                }
            }
        }
    }
}
