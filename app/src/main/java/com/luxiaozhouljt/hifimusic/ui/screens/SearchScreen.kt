package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.ui.components.TrackRowItem
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState

private val QuickFilterTokens = listOf("Hi-Res", "FLAC", "WAV", "320kbps", "MP3", "Navidrome", "WebDAV", "本地音乐")

@Composable
fun SearchScreen(
    uiState: MusicUiState,
    onQueryChange: (String) -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onEnqueueNext: (Track) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onCacheTracksOffline: (String, List<Track>) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VinylColors.ObsidianBg)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = "全库检索",
                style = MaterialTheme.typography.headlineMedium,
                color = VinylColors.MistText
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = {
                    Text(
                        text = "歌名、歌手、专辑、音质 (FLAC/Hi-Res) 或来源",
                        color = VinylColors.DimText,
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = VinylColors.AmberGold)
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "清除", tint = VinylColors.MutedSlateText)
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = VinylColors.SlateCard,
                    unfocusedContainerColor = VinylColors.SlateCard,
                    focusedBorderColor = VinylColors.AmberGold,
                    unfocusedBorderColor = VinylColors.HairlineBorder,
                    focusedTextColor = VinylColors.MistText,
                    unfocusedTextColor = VinylColors.MistText
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (uiState.isSearching) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = VinylColors.AmberGold,
                trackColor = VinylColors.SlateCard
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(QuickFilterTokens, key = { "chip_$it" }) { token ->
                val selected = uiState.searchQuery.equals(token, ignoreCase = true)
                FilterChip(
                    selected = selected,
                    onClick = { onQueryChange(if (selected) "" else token) },
                    label = { Text(token) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VinylColors.AmberContainer,
                        selectedLabelColor = VinylColors.ChampagneGold,
                        containerColor = VinylColors.SlateCard,
                        labelColor = VinylColors.MutedSlateText
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = VinylColors.HairlineBorder,
                        selectedBorderColor = VinylColors.AmberGold.copy(alpha = 0.55f)
                    )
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
                    text = if (uiState.allTracks.isEmpty()) {
                        "曲库为空，请先扫描本地音乐或连接电脑曲库"
                    } else {
                        "没有匹配「${uiState.searchQuery}」的音轨"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = VinylColors.MutedSlateText
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item(key = "search_count") {
                    Text(
                        text = "匹配结果：${results.size} 首",
                        style = MaterialTheme.typography.labelMedium,
                        color = VinylColors.MutedSlateText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                itemsIndexed(
                    items = results,
                    key = { idx, track -> "search_${track.stableKey}_$idx" }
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
    }
}
