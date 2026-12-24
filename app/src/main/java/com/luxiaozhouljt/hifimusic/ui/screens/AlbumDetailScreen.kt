package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.luxiaozhouljt.hifimusic.core.model.AlbumGroup
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.ui.components.KipCircularIconButton
import com.luxiaozhouljt.hifimusic.ui.components.TrackRowItem
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState

/**
 * Exact KIP Details Screen:
 * Full-bleed atmospheric top hero artwork dissolving into carbon black,
 * bold left-aligned title & stats, paired with circular dark Shuffle + bold Acid-Lime circular Play button.
 */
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
    val hasRemoteTracks = album.tracks.any { it.isRemoteStream }
    val allAlbumCached = hasRemoteTracks && album.tracks.filter { it.isRemoteStream }
        .all { it.stableKey in uiState.cachedTrackKeys }
    val isCachingThisAlbum = uiState.preCacheProgress.active &&
        album.tracks.any { it.stableKey in uiState.preCacheProgress.trackKeys }

    val totalDurationText = remember(album.tracks) {
        val totalSec = album.tracks.sumOf { it.durationMs } / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        if (mins > 0L) "${mins}分${secs}秒" else ""
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VinylColors.ObsidianBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            // Exact KIP Full-Bleed Hero Header + Editorial Overlay
            item(key = "kip_album_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                ) {
                    // Full-bleed album cover
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(VinylColors.ElevatedCard),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Album,
                            contentDescription = null,
                            tint = VinylColors.AcidLime.copy(alpha = 0.25f),
                            modifier = Modifier.size(84.dp)
                        )
                        if (!album.artworkUri.isNullOrBlank()) {
                            AsyncImage(
                                model = album.artworkUri,
                                contentDescription = album.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // Smooth dark fade into pure carbon black at bottom
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to VinylColors.ObsidianBg.copy(alpha = 0.55f),
                                        0.35f to Color.Transparent,
                                        0.72f to VinylColors.ObsidianBg.copy(alpha = 0.85f),
                                        1.0f to VinylColors.ObsidianBg
                                    )
                                )
                            )
                    )

                    // Top Navigation Row (< Back left, Offline Cache right)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        KipCircularIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                            onClick = onBack,
                            size = 40.dp
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        if (hasRemoteTracks) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(VinylColors.ObsidianBg.copy(alpha = 0.55f))
                                    .border(
                                        1.dp,
                                        if (allAlbumCached) VinylColors.LosslessEmerald else Color.White.copy(alpha = 0.25f),
                                        CircleShape
                                    )
                                    .clickable(enabled = !uiState.preCacheProgress.active) {
                                        onCacheTracksOffline(album.name, album.tracks)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isCachingThisAlbum) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = VinylColors.AcidLime
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (allAlbumCached) Icons.Rounded.CloudDone else Icons.Rounded.CloudDownload,
                                        contentDescription = "离线缓存整张专辑",
                                        tint = if (allAlbumCached) VinylColors.LosslessEmerald else VinylColors.MistText,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Bottom-Anchored KIP Title, Metadata & Shuffle + Acid-Lime Play Controls
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = album.name,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 27.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = VinylColors.MistText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = buildString {
                                append(album.artist)
                                if (album.year > 0) append(" · ${album.year}")
                                append(" · ${album.sourceLabel}")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = VinylColors.MutedSlateText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = buildString {
                                    append("${album.tracks.size} 首")
                                    if (totalDurationText.isNotEmpty()) append(" · $totalDurationText")
                                    if (isCachingThisAlbum) append(" · 缓存 ${uiState.preCacheProgress.overallPercent}%")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isCachingThisAlbum) VinylColors.AcidLime else VinylColors.MutedSlateText,
                                modifier = Modifier.weight(1f)
                            )

                            // Circular dark Shuffle button
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.10f))
                                    .border(0.8.dp, VinylColors.HairlineBorder, CircleShape)
                                    .clickable {
                                        val shuffled = album.tracks.shuffled()
                                        onPlayTracks(shuffled, 0)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Shuffle,
                                    contentDescription = "随机播放",
                                    tint = VinylColors.MistText,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            // Exact KIP Acid-Lime Solid Circular Play Button
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(VinylColors.AcidLime)
                                    .clickable { onPlayTracks(album.tracks, 0) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    contentDescription = "播放全部",
                                    tint = VinylColors.OnAcidLime,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "kip_album_gap") { Spacer(modifier = Modifier.height(8.dp)) }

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
